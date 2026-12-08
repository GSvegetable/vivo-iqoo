package com.gongshui.timerrootassistant

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import rikka.shizuku.Shizuku
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class MainActivity : Activity() {
    private lateinit var output: TextView
    private lateinit var shizukuStatus: TextView
    private val report = StringBuilder()
    private val permissionRequestCode = 1001

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        runOnUiThread { refreshShizukuStatus() }
    }
    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        runOnUiThread { refreshShizukuStatus() }
    }
    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == permissionRequestCode) {
                runOnUiThread {
                    appendReportLine(
                        if (grantResult == PackageManager.PERMISSION_GRANTED)
                            "Shizuku 授权：用户已允许 TimerRoot Assistant。"
                        else
                            "Shizuku 授权：用户未允许，未执行任何特权操作。"
                    )
                    refreshShizukuStatus()
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 28, 24, 24)
        }
        val title = TextView(this).apply {
            text = "TimerRoot Assistant"
            textSize = 24f
        }
        val subtitle = TextView(this).apply {
            text = "手动授权 · 权限核验 · 设备诊断 · 0.3.0"
            textSize = 14f
            setPadding(0, 8, 0, 16)
        }
        val guide = TextView(this).apply {
            text = "方案 B：只需手动完成 Shizuku 的启动与配对。返回本应用后，可以检查服务是否在线、是否已授权，以及服务实际运行于 UID 2000（ADB Shell）还是 UID 0（Root）。"
            textSize = 14f
            setPadding(0, 0, 0, 12)
        }
        shizukuStatus = TextView(this).apply {
            textSize = 15f
            setPadding(0, 8, 0, 12)
            text = "Shizuku：尚未检测"
        }
        val installShizuku = Button(this).apply {
            text = "打开 Shizuku 官方下载页"
            setOnClickListener {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/")))
            }
        }
        val openShizuku = Button(this).apply {
            text = "打开 Shizuku"
            setOnClickListener { launchShizuku() }
        }
        val openWirelessSettings = Button(this).apply {
            text = "打开无线调试设置"
            setOnClickListener { openWirelessDebuggingSettings() }
        }
        val refresh = Button(this).apply {
            text = "检测 Shizuku 连接"
            setOnClickListener { refreshShizukuStatus() }
        }
        val grant = Button(this).apply {
            text = "请求本应用的 Shizuku 授权"
            setOnClickListener { requestShizukuPermission() }
        }
        val scan = Button(this).apply {
            text = "检测设备信息"
            setOnClickListener { runDiagnostics() }
        }
        val verify = Button(this).apply {
            text = "检查现有 Root 通道"
            setOnClickListener { confirmRootCheck() }
        }
        val export = Button(this).apply {
            text = "分享诊断报告"
            setOnClickListener { shareReport() }
        }
        output = TextView(this).apply {
            textSize = 13f
            setTextIsSelectable(true)
            text = "尚未检测。"
        }
        val scroll = ScrollView(this).apply { addView(output) }

        root.addView(title)
        root.addView(subtitle)
        root.addView(guide)
        root.addView(shizukuStatus)
        root.addView(installShizuku)
        root.addView(openShizuku)
        root.addView(openWirelessSettings)
        root.addView(refresh)
        root.addView(grant)
        root.addView(scan)
        root.addView(verify)
        root.addView(export)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)

        Shizuku.addBinderReceivedListener(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(permissionResultListener)
        refreshShizukuStatus()
    }

    override fun onResume() {
        super.onResume()
        refreshShizukuStatus()
    }

    override fun onDestroy() {
        Shizuku.removeBinderReceivedListener(binderReceivedListener)
        Shizuku.removeBinderDeadListener(binderDeadListener)
        Shizuku.removeRequestPermissionResultListener(permissionResultListener)
        super.onDestroy()
    }

    private fun appendReportLine(line: String) {
        report.append(line).append('\n')
        output.text = report.toString()
    }

    private fun refreshShizukuStatus() {
        val installed = isShizukuInstalled()
        if (!installed) {
            shizukuStatus.text = "Shizuku：未安装。请先从官方渠道安装 Shizuku。"
            return
        }
        if (!Shizuku.pingBinder()) {
            shizukuStatus.text = "Shizuku：已安装，但服务未启动或连接不可用。请在 Shizuku 中按系统提示完成配对并启动服务。"
            return
        }

        try {
            val permission = Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
            val identity = if (!permission) {
                "尚未授权，授权后再读取服务 UID"
            } else {
                when (val uid = Shizuku.getUid()) {
                    0 -> "UID 0（Root 后端）"
                    2000 -> "UID 2000（ADB Shell 后端）"
                    else -> "UID $uid（其他身份）"
                }
            }
            shizukuStatus.text = "Shizuku：服务在线\n运行身份：$identity\n本应用授权：${if (permission) "已授权" else "尚未授权"}"
        } catch (e: Exception) {
            shizukuStatus.text = "Shizuku：服务响应异常（${e.javaClass.simpleName}）。请重新打开 Shizuku 后再检测。"
        }
    }

    private fun isShizukuInstalled(): Boolean {
        return try {
            packageManager.getPackageInfo("moe.shizuku.privileged.api", 0)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun launchShizuku() {
        val intent = packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
        if (intent != null) {
            startActivity(intent)
        } else {
            showMessage("尚未安装 Shizuku", "请先通过 Shizuku 官方下载页安装。TimerRoot Assistant 不会替你下载或静默安装其他 APK。")
        }
    }

    private fun openWirelessDebuggingSettings() {
        val intents = listOf(
            Intent("android.settings.WIRELESS_DEBUGGING_SETTINGS"),
            Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
        )
        for (intent in intents) {
            try {
                startActivity(intent)
                return
            } catch (_: Exception) {
                // Try the next system settings entry.
            }
        }
        showMessage("无法直接打开设置", "请在系统设置中搜索“开发者选项”或“无线调试”。")
    }

    private fun requestShizukuPermission() {
        if (!Shizuku.pingBinder()) {
            showMessage("Shizuku 尚未连接", "请先在 Shizuku 中完成无线调试配对并启动服务，然后返回本应用。")
            return
        }
        try {
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                showMessage("已获得授权", "TimerRoot Assistant 已获得 Shizuku 授权。接下来只读取服务 UID，不会自动执行系统修改命令。")
            } else if (Shizuku.shouldShowRequestPermissionRationale()) {
                showMessage("需要重新授权", "你此前拒绝了授权请求。请在 Shizuku 管理界面检查 TimerRoot Assistant 的授权状态。")
            } else {
                Shizuku.requestPermission(permissionRequestCode)
            }
        } catch (e: Exception) {
            showMessage("授权请求失败", "Shizuku 当前不可用：${e.javaClass.simpleName}")
        }
    }

    private fun showMessage(title: String, message: String) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton("知道了", null)
            .show()
    }

    private fun runDiagnostics() {
        report.setLength(0)
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date())
        appendReportLine("TimerRoot Assistant 0.3.0")
        appendReportLine("检测时间：$stamp")
        appendReportLine("")
        appendReportLine("[设备]")
        appendReportLine("制造商：${Build.MANUFACTURER}")
        appendReportLine("品牌：${Build.BRAND}")
        appendReportLine("型号：${Build.MODEL}")
        appendReportLine("设备代号：${Build.DEVICE}")
        appendReportLine("产品：${Build.PRODUCT}")
        appendReportLine("硬件：${Build.HARDWARE}")
        appendReportLine("Android：${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        appendReportLine("构建指纹：${Build.FINGERPRINT}")
        appendReportLine("安全补丁：${Build.VERSION.SECURITY_PATCH}")
        appendReportLine("")
        appendReportLine("[内核]")
        appendReportLine("内核版本：${readProperty("os.version")}")
        appendReportLine("")
        appendReportLine("[Shizuku]")
        appendReportLine(shizukuStatus.text.toString())
        appendReportLine("注意：UID 2000 是 ADB Shell，不是 Root；UID 0 也不自动证明完整 capability 或重启持久化。")
        appendReportLine("")
        appendReportLine("[适配提示]")
        val target = listOf(Build.MODEL, Build.DEVICE, Build.PRODUCT, Build.FINGERPRINT)
            .any { it.contains("iPA2453", true) || it.contains("DPD2345", true) }
        appendReportLine(
            if (target) "设备标识中发现目标型号线索；仍需核对完整构建指纹与内核版本。"
            else "当前公开设备标识未直接匹配目标型号；不能据此判断是否兼容。"
        )
        appendReportLine("本检测只读取公开设备属性与 Shizuku 状态，不修改系统。")
    }

    private fun confirmRootCheck() {
        AlertDialog.Builder(this)
            .setTitle("检查现有 Root 状态")
            .setMessage(
                "接下来只会尝试运行只读命令「su -c id」，确认当前是否已有 UID 0 通道。\n\n" +
                    "这不会尝试获取 Root、修改系统文件、刷写分区或更改启动设置。" +
                    "如果设备上的 Root 管理器弹出授权请求，请由你自行决定是否允许；拒绝也不会影响设备。"
            )
            .setNegativeButton("取消", null)
            .setPositiveButton("继续检查") { _, _ -> checkRootStatus() }
            .show()
    }

    private fun checkRootStatus() {
        appendReportLine("")
        appendReportLine("[现有 Root 通道检查]")
        val result = try {
            val process = Runtime.getRuntime().exec(arrayOf("su", "-c", "id"))
            val finished = process.waitFor(8, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                appendReportLine("su 检查超时（8 秒），已停止本次检查。")
                false
            } else {
                val stdout = process.inputStream.bufferedReader().use { it.readText() }.trim()
                val stderr = process.errorStream.bufferedReader().use { it.readText() }.trim()
                val exitCode = process.exitValue()
                appendReportLine("su 退出码：$exitCode")
                if (stdout.isNotBlank()) appendReportLine("su 输出：$stdout")
                if (stderr.isNotBlank()) appendReportLine("su 错误：$stderr")
                exitCode == 0 && stdout.contains("uid=0")
            }
        } catch (e: Exception) {
            appendReportLine("无法调用 su：${e.javaClass.simpleName}: ${e.message ?: "未知错误"}")
            false
        }
        appendReportLine(
            if (result) "结论：检测到可用的 UID 0 su 通道。"
            else "结论：未确认可用的 UID 0 su 通道。"
        )
        appendReportLine("注意：这不等同于完整 Linux capability、KernelSU 集成或重启后持久化。")
        appendReportLine("本检查仅验证现有 su 通道，不会尝试获取 Root 权限。")
    }

    private fun readProperty(name: String): String =
        try { System.getProperty(name) ?: "不可用" } catch (_: Exception) { "不可用" }

    private fun shareReport() {
        val text = report.toString().ifBlank { "请先运行检测。" }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "TimerRoot Assistant 诊断报告")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(intent, "分享诊断报告"))
    }
}
