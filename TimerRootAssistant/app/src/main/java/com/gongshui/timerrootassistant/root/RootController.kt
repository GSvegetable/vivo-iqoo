package com.gongshui.timerrootassistant.root

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.gongshui.timerrootassistant.adb.AdbKey
import com.gongshui.timerrootassistant.adb.AdbShellSession
import com.gongshui.timerrootassistant.adb.PreferenceAdbKeyStore
import java.util.Base64
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Drives the whole root flow inside the app.
 *
 * The flow never talks to the kernel directly: every device side action runs
 * as the ADB shell user (uid 2000) over the wireless debugging channel that
 * the app already pairs with, and the exploit itself is the same v19.1 build
 * that was verified on the target tablet.
 */
class RootController(private val context: Context) {

    enum class Phase { IDLE, CHECK, DEPLOY, SELFCHECK, EXPLOIT, ROOTED, FAILED }

    var phase by mutableStateOf(Phase.IDLE)
    var phaseTitle by mutableStateOf("尚未开始")
    var phaseDetail by mutableStateOf("点击「开始获取 Root」，按引导完成设备自检、载荷部署与利用。")
    var rootReady by mutableStateOf(false)
    var sessionLive by mutableStateOf(false)
    var needsReboot by mutableStateOf(false)
    var terminalText by mutableStateOf("")
    var report by mutableStateOf("")
    var busy by mutableStateOf(false)

    private val main = Handler(Looper.getMainLooper())
    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
    private var deploySession: AdbShellSession? = null
    private var deployShell: RemoteShell? = null
    private var exploitSession: AdbShellSession? = null
    private var exploitShell: RemoteShell? = null
    private var bootstrapSent = false
    private val reportBuilder = StringBuilder()
    private val terminalBuilder = StringBuilder()

    fun reset() {
        phase = Phase.IDLE
        phaseTitle = "尚未开始"
        phaseDetail = "点击「开始获取 Root」，按引导完成设备自检、载荷部署与利用。"
        rootReady = false
        sessionLive = false
        needsReboot = false
        terminalBuilder.setLength(0)
        terminalText = ""
        reportBuilder.setLength(0)
        report = ""
        bootstrapSent = false
    }

    /** Remembers the wireless debugging port so the flow survives a restart. */
    fun setPort(port: Int) {
        currentPort = port
    }

    /** Starts the full flow. [port] is the local wireless debugging port. */
    fun start(port: Int) {
        if (busy || rootReady || sessionLive) return
        if (needsReboot) {
            phaseDetail = "上次运行留下了需要重启清理的内核状态。请先重启设备，再重新尝试。"
            return
        }
        busy = true
        reset()
        executor.execute {
            try {
                runFlow(port)
            } catch (t: Throwable) {
                fail("流程中断：${t.message?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName}")
            }
        }
    }

    /** Sends a line to the live root shell. */
    fun sendInput(line: String) {
        val shell = exploitShell ?: return
        executor.execute {
            try {
                shell.send(line + "\n")
            } catch (t: Throwable) {
                post { appendTerminal("\n[gsroot] 发送失败：${t.message}\n") }
            }
        }
    }

    /** Closes the root session. The root shell dies with it. */
    fun stopSession() {
        executor.execute {
            try {
                exploitShell?.send("exit\n")
                Thread.sleep(400)
            } catch (_: Throwable) {
                // The session may already be gone.
            }
            exploitSession?.close()
            exploitSession = null
            exploitShell = null
            post {
                sessionLive = false
                appendTerminal("\n[gsroot] root 会话已结束。内存态的 root 已随之失效；重启可彻底清理。\n")
            }
        }
    }

    /** Reboots the tablet through the ADB channel. */
    fun rebootDevice() {
        executor.execute {
            try {
                if (currentPort <= 0) {
                    post { appendTerminal("\n[gsroot] 还没有可用的无线调试端口，无法下发重启指令。\n") }
                    return@execute
                }
                val shell = deployShell ?: openDeployShell(currentPort)
                shell.run("reboot", 10_000)
            } catch (t: Throwable) {
                post { appendTerminal("\n[gsroot] 重启指令失败：${t.message}\n") }
            }
        }
    }

    /** Runs a command through the persistent root channel created by the bootstrap. */
    fun runRootCommand(command: String, callback: (String) -> Unit) {
        executor.execute {
            try {
                if (currentPort <= 0) {
                    post { callback("错误：还没有可用的无线调试端口。") }
                    return@execute
                }
                val shell = deployShell ?: openDeployShell(currentPort)
                val offset = shell.run("wc -c < ${RootPayload.CHANNEL_OUT} 2>/dev/null || echo 0")
                    .output.trim().lines().lastOrNull()?.trim()?.toIntOrNull() ?: 0
                if (command.length > MAX_COMMAND) {
                    post { callback("错误：命令过长（${command.length} 字符），控制通道最多接受 $MAX_COMMAND 字符。") }
                    return@execute
                }
                val quoted = shell.quote(command)
                // The command is staged in a file first, so the FIFO write is
                // a plain redirect instead of a quoting problem.  The write
                // itself is bounded by timeout: opening a FIFO for writing
                // blocks forever when the root side is gone.
                shell.run("printf '%s\\n' $quoted > ${RootPayload.CHANNEL_DIR}/cmd.txt", 15_000)
                // The FIFO write runs in the background: opening a FIFO for
                // writing blocks until the root side reads it, and that must
                // not block the control channel.
                shell.runBlock(
                    "( cat ${RootPayload.CHANNEL_DIR}/cmd.txt > ${RootPayload.CHANNEL_IN} ) >/dev/null 2>&1 &\n",
                    20_000,
                )
                var size = offset
                val deadline = System.currentTimeMillis() + 15_000
                while (System.currentTimeMillis() < deadline) {
                    Thread.sleep(250)
                    val current = shell.run("wc -c < ${RootPayload.CHANNEL_OUT} 2>/dev/null || echo 0")
                        .output.trim().lines().lastOrNull()?.trim()?.toIntOrNull() ?: 0
                    if (current > size) {
                        size = current
                        break
                    }
                }
                val full = shell.run("cat ${RootPayload.CHANNEL_OUT} 2>/dev/null")
                val body = if (full.output.length > offset) full.output.substring(offset) else full.output
                post { callback(body) }
            } catch (t: Throwable) {
                post {
                    callback("错误：${t.message?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName}")
                }
            }
        }
    }

    // ---------------------------------------------------------------- flow

    private var currentPort = 0

    private fun runFlow(port: Int) {
        currentPort = port
        appendReport("GsRoot Root 流程")
        appendReport("时间：${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", java.util.Locale.US).format(java.util.Date())}")
        appendReport("载荷：timer_vivo19 (v19.1, md5 ${RootPayload.BINARY_MD5})")
        appendReport("profile：${RootPayload.TARGET_KERNEL} / protocol ${RootPayload.APP_PROTOCOL}")
        appendReport("")

        setPhase(Phase.CHECK, "环境自检", "正在通过无线调试读取设备身份。")
        val shell = openDeployShell(port)

        val kernel = lastValue(shell.run("uname -r"))
        val model = lastValue(shell.run("getprop ro.product.model"))
        val deviceProp = lastValue(shell.run("getprop ro.product.device"))
        val sdk = lastValue(shell.run("getprop ro.build.version.sdk"))
        val fingerprint = lastValue(shell.run("getprop ro.build.fingerprint"))
        val uid = lastValue(shell.run("id -u"))
        val enforcing = lastValue(shell.run("getenforce 2>/dev/null || echo unknown"))
        val tracefs = lastValue(
            shell.run("ls -ld /sys/kernel/tracing 2>/dev/null || ls -ld /sys/kernel/debug/tracing 2>/dev/null || echo missing")
        )

        appendReport("[设备]")
        appendReport("型号：$model")
        appendReport("代号：$deviceProp")
        appendReport("内核：$kernel")
        appendReport("SDK：$sdk")
        appendReport("指纹：$fingerprint")
        appendReport("ADB shell uid：$uid")
        appendReport("SELinux：$enforcing")
        appendReport("tracefs：$tracefs")
        appendReport("")

        if (uid.trim() != "2000") {
            fail("无线调试通道不是 ADB Shell（uid=$uid），已停止。利用链必须以 uid 2000 运行。")
            return
        }
        // The profile loader also accepts the 16k page variant of the
        // same kernel line, so the gate accepts it as well.
        val kernelHit = kernel == RootPayload.TARGET_KERNEL ||
            kernel == "${RootPayload.TARGET_KERNEL}-4k"
        if (!kernelHit) {
            fail("内核版本不匹配：设备是 $kernel，内置 profile 只覆盖 ${RootPayload.TARGET_KERNEL}。已停止，未写入任何东西。")
            return
        }
        val modelHit = RootPayload.TARGET_MODELS.any { model.contains(it, true) || deviceProp.contains(it, true) || fingerprint.contains(it, true) }
        if (!modelHit) {
            fail("设备标识未命中目标机型（$model / $deviceProp）。内置 profile 只覆盖 iQOO Pad 2（iPA2453 / DPD2345）。已停止。")
            return
        }

        setPhase(Phase.DEPLOY, "部署载荷", "正在推送 v19.1 二进制、kernel profile 与引导脚本。")
        shell.run("rm -f ${RootPayload.REMOTE_LOG} ${RootPayload.REMOTE_PROOF} ${RootPayload.REMOTE_STEP}")
        shell.run("echo 16384 > /sys/kernel/tracing/buffer_size_kb 2>/dev/null || echo 16384 > /sys/kernel/debug/tracing/buffer_size_kb 2>/dev/null || true")

        pushAsset(shell, RootPayload.BINARY_ASSET, "${RootPayload.REMOTE_DIR}/${RootPayload.BINARY_NAME}", RootPayload.BINARY_MODE)
        pushAsset(shell, RootPayload.CONF_ASSET, "${RootPayload.REMOTE_DIR}/${RootPayload.CONF_NAME}", RootPayload.TEXT_MODE)
        pushAsset(shell, RootPayload.BOOTSTRAP_ASSET, "${RootPayload.REMOTE_DIR}/${RootPayload.BOOTSTRAP_NAME}", RootPayload.BINARY_MODE)

        val digest = lastValue(shell.run("md5sum ${RootPayload.REMOTE_DIR}/${RootPayload.BINARY_NAME} 2>/dev/null | cut -d' ' -f1"))
        appendReport("[载荷校验]")
        appendReport("设备端 md5：$digest")
        appendReport("期望 md5：${RootPayload.BINARY_MD5}")
        appendReport("")
        if (!digest.equals(RootPayload.BINARY_MD5, ignoreCase = true)) {
            fail("设备端二进制校验失败（$digest），已停止，未执行利用。")
            return
        }

        setPhase(Phase.SELFCHECK, "Profile 自检", "只读检查内核 profile 与本机是否匹配。")
        val target = shell.run(
            "${RootPayload.REMOTE_DIR}/${RootPayload.BINARY_NAME} --conf ${RootPayload.REMOTE_DIR}/${RootPayload.CONF_NAME} --protocol ${RootPayload.APP_PROTOCOL} target"
        )
        val selfcheck = shell.run(
            "${RootPayload.REMOTE_DIR}/${RootPayload.BINARY_NAME} --conf ${RootPayload.REMOTE_DIR}/${RootPayload.CONF_NAME} --protocol ${RootPayload.APP_PROTOCOL} selfcheck"
        )
        appendReport("[只读自检]")
        appendReport(target.output.trim())
        appendReport(selfcheck.output.trim())
        appendReport("")
        val selfcheckFailed = selfcheck.exitCode != 0 ||
            selfcheck.output.isBlank() ||
            Regex("(?im)^.*\\b(FAIL|FAILED|ERROR|MISMATCH)\\b.*$").containsMatchIn(selfcheck.output)
        if (target.exitCode != 0 ||
            !target.output.contains("protocol=${RootPayload.APP_PROTOCOL}") ||
            selfcheckFailed
        ) {
            fail(
                "内核 profile 自检未通过（target=" + target.exitCode +
                    ", selfcheck=" + selfcheck.exitCode + "），未执行利用。请把报告发回。"
            )
            return
        }

        setPhase(Phase.EXPLOIT, "正在执行利用链", "利用链正在运行，成功后会得到 uid 0 的交互式 shell。")
        val key = AdbKey(
            PreferenceAdbKeyStore(context.getSharedPreferences(KEY_PREFS, Context.MODE_PRIVATE)),
            KEY_ALIAS,
        )
        val command = "cd ${RootPayload.REMOTE_DIR} && ./${RootPayload.BINARY_NAME} " +
            "--conf ${RootPayload.CONF_NAME} --protocol ${RootPayload.APP_PROTOCOL} shell"
        val session = AdbShellSession("127.0.0.1", port, key, command)
        exploitSession = session
        val exploit = RemoteShell(session)
        exploitShell = exploit
        exploit.onText = { text -> post { appendTerminal(text) } }
        session.start(object : AdbShellSession.Listener {
            override fun onOpened() {
                post {
                    sessionLive = true
                    appendTerminal("[gsroot] 利用会话已建立，等待利用结果。\n")
                }
            }

            override fun onOutput(data: ByteArray) {
                exploit.onOutput(data)
            }

            override fun onClosed(reason: String) {
                post {
                    sessionLive = false
                    appendTerminal("\n[gsroot] 利用会话结束：$reason\n")
                }
            }
        })

        // The flow stays alive until the user closes the session; the state is
        // driven by the terminal content from here on.
        post {
            phaseTitle = if (rootReady) "已获得 Root" else "利用链运行中"
            phaseDetail = if (rootReady) {
                "root shell 已经建立，可以直接执行 root 命令。root 是内存态的，重启即失效。"
            } else {
                "利用链正在运行，请稍候；成功时下方会出现 uid=0(root) 提示符。"
            }
            busy = false
        }
    }

    private fun openDeployShell(port: Int): RemoteShell {
        val key = AdbKey(
            PreferenceAdbKeyStore(context.getSharedPreferences(KEY_PREFS, Context.MODE_PRIVATE)),
            KEY_ALIAS,
        )
        val session = AdbShellSession("127.0.0.1", port, key, "sh")
        val shell = RemoteShell(session)
        try {
            session.start(object : AdbShellSession.Listener {
                override fun onOutput(data: ByteArray) {
                    shell.onOutput(data)
                }

                override fun onClosed(reason: String) {
                    post { appendTerminal("\n[gsroot] 控制通道结束：$reason\n") }
                }
            })
        } catch (t: Throwable) {
            session.close()
            throw IllegalStateException(
                "无法连接无线调试端口 $port（${t.message?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName}）。" +
                    "请确认无线调试仍然开启、端口没有变化（重启设备后端口会变），并重新配对。",
                t,
            )
        }
        deploySession = session
        deployShell = shell
        return shell
    }

    private fun pushAsset(shell: RemoteShell, asset: String, remote: String, mode: String) {
        val bytes = context.assets.open(asset).use { it.readBytes() }
        val encoded = Base64.getEncoder().encodeToString(bytes)
        val b64 = "$remote.b64"
        shell.run("rm -f $b64")
        var offset = 0
        var chunkIndex = 0
        val total = (encoded.length + CHUNK - 1) / CHUNK
        while (offset < encoded.length) {
            val end = minOf(encoded.length, offset + CHUNK)
            // The remote side is a pty in canonical mode: a single line longer
            // than the line discipline buffer would be truncated.  The base64
            // text is therefore wrapped the way base64 files are.
            val wrapped = encoded.substring(offset, end).chunked(BASE64_LINE).joinToString("\n")
            val block = buildString {
                append("cat >> ").append(b64).append(" <<'").append(HEREDOC).append("'\n")
                append(wrapped).append('\n')
                append(HEREDOC).append('\n')
            }
            val result = shell.runBlock(block, 120_000)
            if (result.exitCode != 0) {
                throw IllegalStateException("推送 $asset 失败（远端退出码 ${result.exitCode}）")
            }
            offset = end
            chunkIndex++
            post {
                phaseDetail = "正在推送 ${asset.substringAfterLast('/')}：第 $chunkIndex/$total 块。"
            }
        }
        val decode = shell.run("base64 -d $b64 > $remote && chmod $mode $remote && rm -f $b64")
        if (decode.exitCode != 0) {
            throw IllegalStateException("解码 $asset 失败：${decode.output.trim()}")
        }
    }

    private fun lastValue(result: RemoteShell.Result): String {
        val lines = result.output.split('\n')
            .map { it.trim('\r', ' ', '\t') }
            .filter { it.isNotEmpty() }
        return lines.lastOrNull().orEmpty()
    }

    private fun setPhase(phase: Phase, title: String, detail: String) {
        post {
            this.phase = phase
            phaseTitle = title
            phaseDetail = detail
        }
    }

    private fun fail(message: String) {
        appendReport("[结果]")
        appendReport("失败：$message")
        val log = try {
            deployShell?.run("tail -40 ${RootPayload.REMOTE_LOG} 2>/dev/null")?.output?.trim().orEmpty()
        } catch (_: Throwable) {
            ""
        }
        if (log.isNotBlank()) {
            appendReport("")
            appendReport("[设备端日志尾部]")
            appendReport(log)
        }
        // A failed attempt must not leave stale ADB control or exploit streams
        // alive; the next attempt starts from a clean transport state.
        runCatching { exploitSession?.close() }
        runCatching { deploySession?.close() }
        exploitSession = null
        exploitShell = null
        deploySession = null
        deployShell = null
        post {
            phase = Phase.FAILED
            phaseTitle = "未完成"
            phaseDetail = message
            busy = false
        }
        post { appendTerminal("\n[gsroot] $message\n") }
    }

    private fun appendTerminal(text: String) {
        terminalBuilder.append(text)
        if (terminalBuilder.length > MAX_TERMINAL) {
            terminalBuilder.delete(0, terminalBuilder.length - MAX_TERMINAL)
        }
        terminalText = terminalBuilder.toString()
        inspect(text)
    }

    private fun inspect(text: String) {
        if (!rootReady && (text.contains("ROOT_SHELL_OK") || text.contains("child confirmed uid=0"))) {
            rootReady = true
            phase = Phase.ROOTED
            phaseTitle = "已获得 Root"
            phaseDetail = "root shell 已建立，可以直接执行 root 命令。root 是内存态的，重启即失效。"
            appendReport("[结果]")
            appendReport("已取得 uid 0 shell。")
            if (!bootstrapSent) {
                bootstrapSent = true
                main.postDelayed({ sendBootstrap() }, 1500)
            }
        }
        if (!needsReboot &&
            (text.contains("holding zombie") || text.contains("parking") || text.contains("reboot required"))
        ) {
            needsReboot = true
            phaseDetail = "内核仍持有失效的 timer 节点，必须重启设备才能继续下一次尝试。请使用「重启设备」。"
        }
    }

    private fun sendBootstrap() {
        val shell = exploitShell ?: return
        try {
            shell.send("sh ${RootPayload.REMOTE_DIR}/${RootPayload.BOOTSTRAP_NAME}\n")
        } catch (t: Throwable) {
            appendTerminal("\n[gsroot] 引导脚本发送失败：${t.message}\n")
        }
    }

    private fun appendReport(line: String) {
        reportBuilder.append(line).append('\n')
        val text = reportBuilder.toString()
        post { report = text }
    }

    private fun post(block: () -> Unit) {
        main.post(block)
    }

    companion object {
        const val KEY_PREFS = "adb_pairing_keys"
        const val KEY_ALIAS = "GsRoot"
        private const val CHUNK = 8192
        private const val BASE64_LINE = 76
        private const val MAX_COMMAND = 2000
        private const val HEREDOC = "GSROOT_EOF_MARKER"
        private const val MAX_TERMINAL = 128 * 1024
    }
}
