package com.gongshui.crashdoctor

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import rikka.shizuku.Shizuku
import java.io.BufferedWriter
import java.io.File
import java.io.InputStream
import java.io.OutputStreamWriter
import java.util.zip.ZipInputStream

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var reportView: TextView
    private var captureProcess: Process? = null
    private var captureThread: Thread? = null
    private var captureFile: File? = null
    private var latestReport: String = ""
    private val targetPackage = "com.gongshui.timerrootassistant"
    private val permissionRequestCode = 601

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        updateStatus()
    }

    override fun onDestroy() {
        stopCapture(false)
        super.onDestroy()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(22), dp(20), dp(20))
            setBackgroundColor(0xFFF5F6FA.toInt())
        }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val title = TextView(this).apply {
            text = "GsRoot Crash Doctor"
            textSize = 25f
            setTextColor(0xFF111827.toInt())
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        val subtitle = TextView(this).apply {
            text = "独立崩溃诊断工具 · 日志仅保存在本机"
            textSize = 14f
            setTextColor(0xFF667085.toInt())
            setPadding(0, dp(7), 0, dp(18))
        }
        status = TextView(this).apply {
            textSize = 14f
            setTextColor(0xFF344054.toInt())
            setPadding(dp(14), dp(14), dp(14), dp(14))
            setBackgroundColor(0xFFE8EDF5.toInt())
        }
        content.addView(title)
        content.addView(subtitle)
        content.addView(status, matchWrap())
        content.addView(actionButton("① 授权 Shizuku（推荐）") { requestShizukuPermission() })
        content.addView(actionButton("② 开始诊断并打开 GsRoot") { startCaptureAndLaunch() })
        content.addView(actionButton("停止采集并分析日志") { stopAndAnalyze() })
        content.addView(actionButton("导入 Android 错误报告 ZIP / Logcat TXT") { chooseLogFile() })
        content.addView(actionButton("导出诊断报告") { exportReport() })
        val privacy = TextView(this).apply {
            text = "说明：实时采集需要 Shizuku 已启动并授予本工具权限。普通应用不能绕过 Android 沙盒读取其他应用的完整日志。未授权时，可在系统“开发者选项 → 获取错误报告”后导入 ZIP。采集期间可能包含设备上的其他系统日志，请勿随意公开分享。"
            textSize = 12f
            setTextColor(0xFF667085.toInt())
            setPadding(0, dp(14), 0, dp(18))
        }
        content.addView(privacy)
        reportView = TextView(this).apply {
            text = "分析结果会显示在这里。"
            textSize = 13f
            setTextColor(0xFF1F2937.toInt())
            setPadding(dp(14), dp(14), dp(14), dp(14))
            setBackgroundColor(0xFFFFFFFF.toInt())
        }
        content.addView(reportView, matchWrap())
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun actionButton(label: String, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 14f
            setOnClickListener { action() }
            val p = LinearLayout.LayoutParams(-1, dp(54))
            p.topMargin = dp(9)
            layoutParams = p
        }

    private fun matchWrap() = LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT)
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun updateStatus(extra: String = "") {
        val shizuku = try {
            if (!Shizuku.pingBinder()) "未连接" else if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) "已授权" else "已连接，未授权"
        } catch (_: Throwable) { "不可用" }
        status.text = "目标应用：GsRoot (" + targetPackage + ")\n设备：" + Build.MANUFACTURER + " " + Build.MODEL +
            "\nAndroid：" + Build.VERSION.RELEASE + " / API " + Build.VERSION.SDK_INT +
            "\nShizuku：" + shizuku + "\n" +
            (if (captureProcess != null) "采集状态：正在采集" else "采集状态：未运行") +
            if (extra.isNotBlank()) "\n" + extra else ""
    }

    private fun requestShizukuPermission() {
        try {
            if (!Shizuku.pingBinder()) {
                updateStatus("请先启动 Shizuku 服务，再返回本工具。")
                return
            }
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                updateStatus("Shizuku 权限已经授予。")
            } else {
                Shizuku.requestPermission(permissionRequestCode)
                updateStatus("已发起授权请求，请在 Shizuku 弹窗中允许。")
            }
        } catch (e: Throwable) {
            updateStatus("Shizuku 初始化失败：" + e.javaClass.simpleName + ": " + e.message)
        }
    }

    private fun startCaptureAndLaunch() {
        if (captureProcess != null) {
            updateStatus("当前已经在采集。")
            return
        }
        try {
            if (!Shizuku.pingBinder()) {
                updateStatus("Shizuku 未连接。请先启动 Shizuku。")
                return
            }
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Shizuku.requestPermission(permissionRequestCode)
                updateStatus("请先在 Shizuku 弹窗中授予权限，然后再次点击开始诊断。")
                return
            }
            val stamp = System.currentTimeMillis()
            captureFile = File(filesDir, "gsroot-log-" + stamp + ".txt")
            // Shizuku API 13 keeps newProcess private while retaining it for compatibility.
            // Invoke this legacy API reflectively; the app remains pinned to the tested API revision.
            val processFactory = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            ).apply { isAccessible = true }
            val process = processFactory.invoke(
                null,
                arrayOf("logcat", "-b", "main", "-b", "system", "-b", "crash", "-v", "threadtime"),
                null,
                null
            ) as Process
            captureProcess = process
            val outputFile = captureFile!!
            captureThread = Thread {
                try {
                    BufferedWriter(OutputStreamWriter(outputFile.outputStream(), Charsets.UTF_8)).use { writer ->
                        var writtenBytes = 0L
                        process.inputStream.bufferedReader().useLines { lines ->
                            lines.forEach { line ->
                                val lineBytes = line.length.toLong() * 2L + 2L
                                if (writtenBytes < 12L * 1024L * 1024L) {
                                    writer.write(line)
                                    writer.newLine()
                                    writtenBytes += lineBytes
                                }
                            }
                        }
                    }
                } catch (e: Throwable) {
                    outputFile.appendText("\n[Crash Doctor capture error: " + e.javaClass.simpleName + ": " + e.message + "]\n")
                }
            }.apply { name = "CrashDoctor-Logcat"; isDaemon = true; start() }

            updateStatus("日志采集已启动。现在打开 GsRoot，复现闪退后返回本工具并点击“停止采集并分析日志”。")
            val launch = packageManager.getLaunchIntentForPackage(targetPackage)
            if (launch != null) startActivity(launch) else updateStatus("采集已启动，但未找到 GsRoot。请确认 GsRoot 已安装。")
        } catch (e: Throwable) {
            captureProcess?.destroy()
            captureProcess = null
            updateStatus("启动采集失败：" + e.javaClass.simpleName + ": " + e.message)
        }
    }

    private fun stopCapture(analyze: Boolean) {
        val process = captureProcess ?: return
        try { process.destroy() } catch (_: Throwable) {}
        captureProcess = null
        try { captureThread?.join(1200) } catch (_: InterruptedException) {}
        captureThread = null
        updateStatus("日志采集已停止。文件：" + (captureFile?.name ?: "无"))
        if (analyze) captureFile?.takeIf { it.exists() }?.let { analyzeText(it.readText()) }
    }

    private fun stopAndAnalyze() {
        if (captureProcess == null && captureFile == null) {
            updateStatus("没有正在采集的会话。")
            return
        }
        stopCapture(true)
    }

    private fun chooseLogFile() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/zip", "text/plain", "application/octet-stream"))
        }
        startActivityForResult(intent, 710)
    }

    @Deprecated("Deprecated by platform; retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 710 && resultCode == Activity.RESULT_OK) {
            data?.data?.let { uri ->
                try {
                    val text = readImported(uri)
                    analyzeText(text)
                    updateStatus("文件导入成功，已完成本地分析。")
                } catch (e: Throwable) {
                    reportView.text = "读取失败：" + e.javaClass.simpleName + ": " + e.message
                }
            }
        } else if (requestCode == 711 && resultCode == Activity.RESULT_OK) {
            data?.data?.let { uri ->
                try {
                    contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(latestReport) }
                    updateStatus("诊断报告已保存。")
                } catch (e: Throwable) { updateStatus("保存失败：" + e.message) }
            }
        }
    }

    private fun readImported(uri: Uri): String {
        val name = queryName(uri).lowercase()
        val input = contentResolver.openInputStream(uri) ?: error("无法打开文件")
        return input.use {
            if (name.endsWith(".zip") || contentResolver.getType(uri) == "application/zip") readZip(it)
            else it.readBytes().take(30 * 1024 * 1024).toByteArray().toString(Charsets.UTF_8)
        }
    }

    private fun readZip(input: InputStream): String {
        val output = StringBuilder()
        var total = 0
        ZipInputStream(input).use { zip ->
            var entry = zip.nextEntry
            while (entry != null && total < 30 * 1024 * 1024) {
                val name = entry.name.lowercase()
                if (!entry.isDirectory && (name.endsWith(".txt") || name.endsWith(".log") || name.endsWith(".logcat"))) {
                    output.append("\n\n===== ZIP ENTRY: " + entry.name + " =====\n")
                    val buffer = ByteArray(8192)
                    var count: Int
                    while (zip.read(buffer).also { count = it } > 0 && total < 30 * 1024 * 1024) {
                        output.append(String(buffer, 0, count, Charsets.UTF_8))
                        total += count
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        if (output.isEmpty()) error("ZIP 中没有找到可分析的 TXT / LOG 文件。")
        return output.toString()
    }

    private fun queryName(uri: Uri): String {
        var name = uri.lastPathSegment ?: "log.txt"
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) name = cursor.getString(index) ?: name
        }
        return name
    }

    private fun analyzeText(raw: String) {
        val text = raw.take(30 * 1024 * 1024)
        val lines = text.lines()
        val patterns = listOf(
            Regex("FATAL EXCEPTION", RegexOption.IGNORE_CASE),
            Regex("Fatal signal \\d+", RegexOption.IGNORE_CASE),
            Regex("Fatal signal: SIG[A-Z0-9]+", RegexOption.IGNORE_CASE),
            Regex("ANR in [^\\n]+", RegexOption.IGNORE_CASE),
            Regex("am_crash", RegexOption.IGNORE_CASE),
            Regex("tombstone", RegexOption.IGNORE_CASE),
            Regex("Process: " + Regex.escape(targetPackage), RegexOption.IGNORE_CASE)
        )
        val hits = lines.indices.filter { i -> patterns.any { it.containsMatchIn(lines[i]) } }
        val selected = linkedSetOf<Int>()
        hits.forEach { i -> for (n in (i - 5).coerceAtLeast(0)..(i + 35).coerceAtMost(lines.lastIndex)) selected.add(n) }
        val relevant = selected.sorted().joinToString("\n") { (it + 1).toString() + ": " + lines[it] }
        val gsrootMentions = lines.count { it.contains(targetPackage, true) }
        val report = buildString {
            appendLine("GsRoot Crash Doctor — 本地诊断报告")
            appendLine("生成时间：" + java.time.Instant.now())
            appendLine("设备：" + Build.MANUFACTURER + " " + Build.MODEL)
            appendLine("Android：" + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")")
            appendLine("目标包名：" + targetPackage)
            appendLine("日志行数：" + lines.size)
            appendLine("GsRoot 相关行数：" + gsrootMentions)
            appendLine("命中异常标记：" + hits.size)
            appendLine()
            if (hits.isEmpty()) {
                appendLine("没有识别到明确的 FATAL EXCEPTION / Native crash / ANR 标记。")
                appendLine("可能原因：日志没有覆盖崩溃发生时段、系统错误报告未包含对应缓冲区，或异常信息使用了其他格式。")
                appendLine("建议：重新开始实时采集，在采集状态下复现一次，然后立即停止并分析。")
            } else {
                appendLine("===== 自动提取的异常上下文 =====")
                appendLine(relevant)
            }
            appendLine()
            appendLine("===== 完整原始日志（截取上限 30 MB） =====")
            appendLine(text)
        }
        latestReport = report
        reportView.text = buildString {
            appendLine(if (hits.isEmpty()) "未发现明确崩溃标记" else "发现 " + hits.size + " 处异常线索")
            appendLine("GsRoot 相关日志：" + gsrootMentions + " 行")
            appendLine()
            if (hits.isEmpty()) append("建议重新采集并确保复现过程发生在采集期间。")
            else append(relevant.take(12000))
        }
    }

    private fun exportReport() {
        if (latestReport.isBlank()) {
            updateStatus("请先导入日志或完成一次采集分析。")
            return
        }
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "text/plain"
            putExtra(Intent.EXTRA_TITLE, "GsRoot-Crash-Report.txt")
        }
        startActivityForResult(intent, 711)
    }
}
