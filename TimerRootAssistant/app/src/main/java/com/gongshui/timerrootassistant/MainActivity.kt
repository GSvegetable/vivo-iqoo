package com.gongshui.timerrootassistant

import android.app.Activity
import android.app.AlertDialog
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class MainActivity : Activity() {
    private lateinit var output: TextView
    private val report = StringBuilder()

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
            text = "设备检测与状态验证 · 0.2.0"
            textSize = 14f
            setPadding(0, 8, 0, 20)
        }
        val scan = Button(this).apply {
            text = "检测设备"
            setOnClickListener { runDiagnostics() }
        }
        val verify = Button(this).apply {
            text = "检查 Root 状态"
            setOnClickListener { confirmRootCheck() }
        }
        val export = Button(this).apply {
            text = "分享诊断报告"
            setOnClickListener { shareReport() }
        }
        output = TextView(this).apply {
            textSize = 13f
            setTextIsSelectable(true)
            text = "尚未检测。点击「检测设备」开始。"
        }
        val scroll = ScrollView(this).apply { addView(output) }

        root.addView(title)
        root.addView(subtitle)
        root.addView(scan)
        root.addView(verify)
        root.addView(export)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun append(line: String) {
        report.append(line).append('\\n')
        output.text = report.toString()
    }

    private fun runDiagnostics() {
        report.setLength(0)
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date())
        append("TimerRoot Assistant 0.2.0")
        append("检测时间：$stamp")
        append("")
        append("[设备]")
        append("制造商：${Build.MANUFACTURER}")
        append("品牌：${Build.BRAND}")
        append("型号：${Build.MODEL}")
        append("设备代号：${Build.DEVICE}")
        append("产品：${Build.PRODUCT}")
        append("硬件：${Build.HARDWARE}")
        append("Android：${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        append("构建指纹：${Build.FINGERPRINT}")
        append("安全补丁：${Build.VERSION.SECURITY_PATCH}")
        append("")
        append("[内核]")
        append("内核版本：${readProperty("os.version")}")
        append("")
        append("[适配提示]")
        val target = listOf(Build.MODEL, Build.DEVICE, Build.PRODUCT, Build.FINGERPRINT)
            .any { it.contains("iPA2453", true) || it.contains("DPD2345", true) }
        append(if (target) "设备标识中发现目标型号线索；仍需核对完整构建指纹与内核版本。"
               else "当前公开设备标识未直接匹配目标型号；不能据此判断是否兼容。")
        append("本检测只读取系统公开属性，不执行提权或修改系统。")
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
        append("")
        append("[Root 状态检查]")
        val result = try {
            val process = Runtime.getRuntime().exec(arrayOf("su", "-c", "id"))
            val finished = process.waitFor(8, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                append("su 检查超时（8 秒），已停止本次检查。")
                false
            } else {
                val stdout = process.inputStream.bufferedReader().use { it.readText() }.trim()
                val stderr = process.errorStream.bufferedReader().use { it.readText() }.trim()
                val exitCode = process.exitValue()
                append("su 退出码：$exitCode")
                if (stdout.isNotBlank()) append("su 输出：$stdout")
                if (stderr.isNotBlank()) append("su 错误：$stderr")
                exitCode == 0 && stdout.contains("uid=0")
            }
        } catch (e: Exception) {
            append("无法调用 su：${e.javaClass.simpleName}: ${e.message ?: "未知错误"}")
            false
        }
        append(if (result) "结论：检测到可用的 UID 0 su 通道。"
               else "结论：未确认可用的 UID 0 su 通道。")
        append("注意：这不等同于完整 Linux capability、KernelSU 集成或重启后持久化。")
        append("本检查仅验证现有 su 通道，不会尝试获取 Root 权限。")
    }

    private fun readProperty(name: String): String =
        try { System.getProperty(name) ?: "不可用" } catch (_: Exception) { "不可用" }

    private fun shareReport() {
        val text = report.toString().ifBlank { "请先运行检测。" }
        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(android.content.Intent.EXTRA_SUBJECT, "TimerRoot Assistant 诊断报告")
            putExtra(android.content.Intent.EXTRA_TEXT, text)
        }
        startActivity(android.content.Intent.createChooser(intent, "分享诊断报告"))
    }
}
