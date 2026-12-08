package com.gongshui.timerrootassistant

import androidx.activity.ComponentActivity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.gongshui.timerrootassistant.adb.AdbInvalidPairingCodeException
import com.gongshui.timerrootassistant.adb.AdbKey
import com.gongshui.timerrootassistant.adb.AdbPairingClient
import com.gongshui.timerrootassistant.adb.AdbServerStarter
import com.gongshui.timerrootassistant.adb.PreferenceAdbKeyStore
import com.gongshui.timerrootassistant.root.RootController
import com.gongshui.timerrootassistant.root.RootTerminalScreen
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.GlassOptics
import dev.chrisbanes.haze.glass.OpticalSizeValue
import dev.chrisbanes.haze.glass.hazeGlass
import rikka.shizuku.Shizuku
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.Executors
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : ComponentActivity() {
    private var reportText by mutableStateOf("尚未检测。")
    private var shizukuStatus by mutableStateOf("Shizuku：尚未检测")
    private val report = StringBuilder()
    private val permissionRequestCode = 1001
    private val pairingExecutor = Executors.newSingleThreadExecutor()
    private val pairingInProgress = AtomicBoolean(false)
    private val rootController by lazy { RootController(this) }
    private var showRootTerminal by mutableStateOf(false)
    private var adbPort by mutableStateOf<Int?>(null)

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
                            "Shizuku 授权：用户已允许 GsRoot。"
                        else
                            "Shizuku 授权：用户未允许，未执行任何特权操作。"
                    )
                    refreshShizukuStatus()
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Activity Context is not attached during property initialization.
        // Load preferences only after super.onCreate() to avoid launch-time crash.
        adbPort = loadAdbPort()
        setContent {
            val dark = isSystemInDarkTheme()
            val colors = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (dark) dynamicDarkColorScheme(this) else dynamicLightColorScheme(this)
            } else {
                if (dark) darkColorScheme() else lightColorScheme()
            }
            MaterialTheme(colorScheme = colors) {
                if (showRootTerminal) {
                    RootTerminalScreen(
                        controller = rootController,
                        onBack = { showRootTerminal = false },
                        onShareReport = { shareRootReport() },
                    )
                } else {
                    GsRootScreen(
                        status = shizukuStatus,
                        report = reportText,
                        rootTitle = rootController.phaseTitle,
                        rootDetail = rootController.phaseDetail,
                        rootBusy = rootController.busy,
                        onOpenWireless = { openWirelessDebuggingSettings() },
                        onPair = { showAdbPairingDialog() },
                        onStart = { showServerStartDialog() },
                        onRefresh = { refreshShizukuStatus() },
                        onGrant = { requestShizukuPermission() },
                        onDiagnostics = { runDiagnostics() },
                        onRootCheck = { confirmRootCheck() },
                        onShare = { shareReport() },
                        onStartRoot = { confirmRootFlow() }
                    )
                }
            }
        }
        adbPort?.let { rootController.setPort(it) }
        Shizuku.addBinderReceivedListener(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(permissionResultListener)
        refreshShizukuStatus()
    }

    @Composable
    private fun GsRootScreen(
        status: String,
        report: String,
        rootTitle: String,
        rootDetail: String,
        rootBusy: Boolean,
        onOpenWireless: () -> Unit,
        onPair: () -> Unit,
        onStart: () -> Unit,
        onRefresh: () -> Unit,
        onGrant: () -> Unit,
        onDiagnostics: () -> Unit,
        onRootCheck: () -> Unit,
        onShare: () -> Unit,
        onStartRoot: () -> Unit
    ) {
        val hazeState = rememberHazeState()
        // Tuned toward clear optical glass: less frosting and rim glare,
        // stronger edge lensing and visible spectral separation.
        val capsuleGlassStyle = remember {
            GlassStyle.clear.then {
                shape(RoundedCornerShape(percent = 50))
                optics(
                    GlassOptics.clear.copy(
                        blurRadius = OpticalSizeValue.Fixed(2.dp),
                        refractionStrength = 1f,
                        refractionDisplacement = 68.dp
                    )
                )
                specularIntensity(0.24f)
                edgeOutline(Color.Transparent, 0.dp)
                rimHighlight(0.27f, 0.72.dp, 0.24f)
                chromaticAberrationStrength(0.25f)
                chromaMultiplier(1.12f)
            }
        }
        val menuGlassStyle = remember {
            GlassStyle.clear.then {
                shape(RoundedCornerShape(28.dp))
                optics(
                    GlassOptics.clear.copy(
                        blurRadius = OpticalSizeValue.Fixed(3.dp),
                        refractionStrength = 0.95f,
                        refractionDisplacement = 58.dp
                    )
                )
                specularIntensity(0.22f)
                edgeOutline(Color.Transparent, 0.dp)
                rimHighlight(0.26f, 0.70.dp, 0.22f)
                chromaticAberrationStrength(0.23f)
                chromaMultiplier(1.10f)
            }
        }
        var menuExpanded by remember { mutableStateOf(false) }
        val dark = isSystemInDarkTheme()
        val base = MaterialTheme.colorScheme.background
        val accent = MaterialTheme.colorScheme.primary

        Box(Modifier.fillMaxSize()) {
            // The page itself is the backdrop source. The floating controls above it
            // sample this live layer instead of using a static translucent fill.
            Box(
                Modifier
                    .fillMaxSize()
                    .hazeSource(hazeState)
                    .background(
                        Brush.linearGradient(
                            if (dark) listOf(
                                Color(0xFF10151F),
                                Color(0xFF172333),
                                base
                            ) else listOf(
                                Color(0xFFEAF2FF),
                                Color(0xFFF6F8FC),
                                base
                            )
                        )
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Scrollable content begins beneath the floating glass, then moves
                    // behind it as the user scrolls so the glass can refract real text.
                    Spacer(Modifier.height(88.dp))
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("服务状态", style = MaterialTheme.typography.titleMedium)
                            Text(status, style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            OutlinedButton(onClick = onRefresh, modifier = Modifier.fillMaxWidth()) {
                                Text("刷新连接状态")
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Shizuku 服务", style = MaterialTheme.typography.titleMedium)
                        Text("先开启系统无线调试，再在应用内完成配对和启动。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(onClick = onOpenWireless, modifier = Modifier.fillMaxWidth()) {
                            Text("打开无线调试设置")
                        }
                        OutlinedButton(onClick = onPair, modifier = Modifier.fillMaxWidth()) {
                            Text("配对无线调试")
                        }
                        OutlinedButton(onClick = onStart, modifier = Modifier.fillMaxWidth()) {
                            Text("启动内置 Shizuku 服务")
                        }
                        OutlinedButton(onClick = onGrant, modifier = Modifier.fillMaxWidth()) {
                            Text("申请 GsRoot 授权")
                        }
                    }

                    HorizontalDivider()
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("获取 Root（iQOO Pad 2）", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "内置 V19.1 利用链，只适配 vivo iQOO Pad 2（iPA2453 / DPD2345，内核 6.1.172-android14-11）。" +
                                "机型或内核不匹配会在写入任何东西之前直接停止。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "执行方式：以无线调试的 ADB Shell（uid 2000）身份在设备上运行利用链。" +
                                "成功后得到的是内存态的临时 root，重启即失效。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onStartRoot,
                            enabled = !rootBusy,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (rootBusy) "正在执行…" else "开始获取 Root")
                        }
                        if (rootTitle.isNotBlank()) {
                            Text(rootTitle, style = MaterialTheme.typography.titleSmall)
                            Text(
                                rootDetail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    HorizontalDivider()
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("设备与权限检查", style = MaterialTheme.typography.titleMedium)
                        Text("以下检查以读取信息为主，不会自动修改系统。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedButton(onClick = onDiagnostics, modifier = Modifier.fillMaxWidth()) {
                            Text("检测设备信息")
                        }
                        OutlinedButton(onClick = onRootCheck, modifier = Modifier.fillMaxWidth()) {
                            Text("检查现有 Root 通道")
                        }
                    }

                    HorizontalDivider()
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("诊断报告", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = onShare) { Text("分享") }
                        }
                        Card(modifier = Modifier.fillMaxWidth()) {
                            SelectionContainer {
                                Text(report, modifier = Modifier.padding(14.dp),
                                    style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    Text("GsRoot 0.5.0-dev2 · Shizuku 身份以实际检测结果为准",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .hazeGlass(
                            input = HazeInput.Sources(hazeState),
                            style = capsuleGlassStyle,
                            performanceMode = HazePerformanceMode.Quality
                        ),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        "GsRoot",
                        modifier = Modifier.padding(start = 22.dp),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Box(modifier = Modifier.size(50.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .hazeGlass(
                                input = HazeInput.Sources(hazeState),
                                style = menuGlassStyle,
                                performanceMode = HazePerformanceMode.Quality
                            )
                            .clickable { menuExpanded = !menuExpanded },
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(Modifier.size(22.dp)) {
                            val stroke = 1.9.dp.toPx()
                            val left = size.width * 0.12f
                            val right = size.width * 0.88f
                            for (line in 0..2) {
                                val y = size.height * (0.22f + line * 0.28f)
                                drawLine(
                                    color = if (dark) Color.White else Color(0xFF202631),
                                    start = Offset(left, y),
                                    end = Offset(right, y),
                                    strokeWidth = stroke,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                    }

                }
            }

            // Keep the anchored glass menu as a sibling of the toolbar Row.
            // This avoids resolving the RowScope AnimatedVisibility overload
            // from inside the nested Box while preserving the live Haze backdrop.
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 66.dp, end = 18.dp)
            ) {
                AnimatedVisibility(
                    visible = menuExpanded,
                    enter = fadeIn() + scaleIn(
                        initialScale = 0.86f,
                        transformOrigin = TransformOrigin(0.92f, 0f),
                        animationSpec = spring(dampingRatio = 0.78f, stiffness = 520f)
                    ),
                    exit = fadeOut() + scaleOut(
                        targetScale = 0.94f,
                        transformOrigin = TransformOrigin(0.92f, 0f)
                    )
                ) {
                    Box(
                        modifier = Modifier
                            .width(276.dp)
                            .hazeGlass(
                                input = HazeInput.Sources(hazeState),
                                style = menuGlassStyle,
                                performanceMode = HazePerformanceMode.Quality
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            DropdownMenuItem(text = { Text("打开无线调试") }, onClick = { menuExpanded = false; onOpenWireless() })
                            DropdownMenuItem(text = { Text("配对无线调试") }, onClick = { menuExpanded = false; onPair() })
                            DropdownMenuItem(text = { Text("启动 Shizuku 服务") }, onClick = { menuExpanded = false; onStart() })
                            HorizontalDivider(Modifier.padding(horizontal = 14.dp, vertical = 4.dp))
                            DropdownMenuItem(text = { Text("获取 Root（iQOO Pad 2）") }, onClick = { menuExpanded = false; onStartRoot() })
                            DropdownMenuItem(text = { Text("检测设备信息") }, onClick = { menuExpanded = false; onDiagnostics() })
                            DropdownMenuItem(text = { Text("检查 Root 通道") }, onClick = { menuExpanded = false; onRootCheck() })
                            DropdownMenuItem(text = { Text("分享诊断报告") }, onClick = { menuExpanded = false; onShare() })
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshShizukuStatus()
    }

    override fun onDestroy() {
        Shizuku.removeBinderReceivedListener(binderReceivedListener)
        Shizuku.removeBinderDeadListener(binderDeadListener)
        Shizuku.removeRequestPermissionResultListener(permissionResultListener)
        pairingExecutor.shutdownNow()
        super.onDestroy()
    }

    private fun appendReportLine(line: String) {
        report.append(line).append('\n')
        reportText = report.toString()
    }

    private fun refreshShizukuStatus() {
        if (!Shizuku.pingBinder()) {
            shizukuStatus = "内置 Shizuku 服务：尚未启动或连接不可用。请先完成本应用的配对与启动步骤。"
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
            shizukuStatus = "Shizuku：服务在线\n运行身份：$identity\n本应用授权：${if (permission) "已授权" else "尚未授权"}"
        } catch (e: Exception) {
            shizukuStatus = "Shizuku：服务响应异常（${e.javaClass.simpleName}）。请检查服务状态后再检测。"
        }
    }


    private fun showAdbPairingDialog() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            showMessage("系统版本不支持", "Android 无线调试配对需要 Android 11（API 30）或更新版本。")
            return
        }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 8, 24, 0)
        }
        val instructions = TextView(this).apply {
            text = "先进入“开发者选项 → 无线调试 → 使用配对码配对设备”。将系统页面显示的配对端口和 6 位配对码填在这里。连接目标固定为本机 127.0.0.1，不会连接外部主机。"
            textSize = 14f
        }
        val portInput = EditText(this).apply {
            hint = "配对端口（例如 37123）"
            inputType = InputType.TYPE_CLASS_NUMBER
            setSingleLine(true)
        }
        val codeInput = EditText(this).apply {
            hint = "6 位配对码"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            setSingleLine(true)
        }
        panel.addView(instructions)
        panel.addView(portInput)
        panel.addView(codeInput)
        val dialog = AlertDialog.Builder(this)
            .setTitle("无线调试配对")
            .setView(panel)
            .setNegativeButton("取消", null)
            .setPositiveButton("开始配对", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val port = portInput.text.toString().toIntOrNull()
                val code = codeInput.text.toString()
                if (port == null || port !in 1..65535) {
                    portInput.error = "请输入 1–65535 之间的端口"
                    return@setOnClickListener
                }
                if (!code.matches(Regex("[0-9]{6}"))) {
                    codeInput.error = "请输入系统页面显示的 6 位数字配对码"
                    return@setOnClickListener
                }
                dialog.dismiss()
                rememberAdbPort(port)
                startAdbPairing(port, code)
            }
        }
        dialog.show()
    }

    private fun startAdbPairing(port: Int, code: String) {
        if (!pairingInProgress.compareAndSet(false, true)) {
            showMessage("正在配对", "请等待当前配对操作结束。")
            return
        }
        appendReportLine("开始无线调试配对：本机端口 $port。配对码不会写入诊断报告。")
        pairingExecutor.execute {
            val result = runCatching {
                val keyStore = PreferenceAdbKeyStore(
                    getSharedPreferences("adb_pairing_keys", MODE_PRIVATE)
                )
                val key = AdbKey(keyStore, "GsRoot")
                AdbPairingClient("127.0.0.1", port, code, key).use { client ->
                    check(client.start()) { "ADB pairing protocol did not complete" }
                }
            }
            runOnUiThread {
                pairingInProgress.set(false)
                if (isFinishing || isDestroyed) return@runOnUiThread
                val error = result.exceptionOrNull()
                if (result.isSuccess) {
                    val message = "Android 无线调试配对成功。注意：这只完成了 ADB 配对，不代表 Shizuku Server 已启动。"
                    appendReportLine(message)
                    showMessage("配对成功", message)
                } else {
                    val reason = when (error) {
                        is AdbInvalidPairingCodeException -> "配对码不正确，请返回系统页面重新确认。"
                        is java.net.ConnectException -> "无法连接本机配对端口，请确认配对页面仍打开且端口正确。"
                        is java.net.SocketTimeoutException -> "配对连接超时，请确认系统配对页面仍处于等待状态。"
                        else -> "配对失败（${error?.javaClass?.simpleName ?: "未知错误"}）。请确认端口和配对码后重试。"
                    }
                    appendReportLine("无线调试配对失败：$reason")
                    showMessage("配对未完成", reason)
                }
            }
        }
    }


    private fun showServerStartDialog() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            showMessage("系统版本不支持", "无线调试 TLS 连接需要 Android 11（API 30）或更新版本。")
            return
        }
        if (Shizuku.pingBinder()) {
            showMessage("Shizuku 已在线", "服务已经在线，无需重复启动。")
            return
        }
        val portInput = EditText(this).apply {
            hint = "无线调试页面中的 IP 地址和端口（只填写端口）"
            inputType = InputType.TYPE_CLASS_NUMBER
            setSingleLine(true)
        }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 8, 24, 0)
            addView(TextView(this@MainActivity).apply {
                text = "请返回“开发者选项 → 无线调试”主页面，读取“IP 地址和端口”中的端口。它与配对页面显示的配对端口不同。连接目标固定为本机 127.0.0.1。"
                textSize = 14f
            })
            addView(portInput)
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("连接无线调试")
            .setView(panel)
            .setNegativeButton("取消", null)
            .setPositiveButton("下一步", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val port = portInput.text.toString().toIntOrNull()
                if (port == null || port !in 1..65535) {
                    portInput.error = "请输入 1–65535 之间的端口"
                    return@setOnClickListener
                }
                dialog.dismiss()
                rememberAdbPort(port)
                AlertDialog.Builder(this)
                    .setTitle("确认启动 Shizuku")
                    .setMessage(
                        "将通过本机 ADB TLS 连接先核验远端身份必须为 UID 2000（ADB Shell），再执行 APK 内置的固定 Shizuku 启动器。启动器只会启动 Shizuku Server，并可能停止已有的同名 shizuku_server 进程。不会执行任意命令、不会尝试 UID 0、不会修改分区或启动设置。"
                    )
                    .setNegativeButton("取消", null)
                    .setPositiveButton("确认启动") { _, _ -> startShizukuServer(port) }
                    .show()
            }
        }
        dialog.show()
    }

    private fun startShizukuServer(port: Int) {
        if (!pairingInProgress.compareAndSet(false, true)) {
            showMessage("操作进行中", "请等待当前配对或启动操作结束。")
            return
        }
        val binderLatch = CountDownLatch(1)
        val binderListener = Shizuku.OnBinderReceivedListener { binderLatch.countDown() }
        Shizuku.addBinderReceivedListener(binderListener)
        appendReportLine("用户已确认通过本机 ADB TLS 连接启动 Shizuku；目标端口：$port。")
        pairingExecutor.execute {
            val result = runCatching {
                val output = AdbServerStarter(this).start(port)
                if (!Shizuku.pingBinder() && !binderLatch.await(20, TimeUnit.SECONDS)) {
                    throw java.util.concurrent.TimeoutException("Shizuku Binder was not received within 20 seconds")
                }
                check(Shizuku.pingBinder()) { "Shizuku Binder is not available" }
                output
            }
            runOnUiThread {
                pairingInProgress.set(false)
                Shizuku.removeBinderReceivedListener(binderListener)
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (result.isSuccess) {
                    appendReportLine("Shizuku Server 已通过 ADB Shell 启动，Binder 已连接。")
                    val outputText = result.getOrNull().orEmpty().trim()
                    if (outputText.isNotBlank()) appendReportLine(outputText)
                    refreshShizukuStatus()
                    showMessage("Shizuku 已启动", "内置 Shizuku Server 已启动，Binder 已成功连接。服务运行身份仍以检测结果为准。")
                } else {
                    val error = result.exceptionOrNull()
                    val detail = when (error) {
                        is java.net.ConnectException -> "无法连接本机无线调试端口。请确认无线调试已开启、端口正确且设备仍处于配对后的连接状态。"
                        is java.net.SocketTimeoutException -> "ADB TLS 连接或启动响应超时。请检查无线调试状态后重试。"
                        is java.util.concurrent.TimeoutException -> "启动器已执行，但没有收到 Shizuku Binder。请先检查连接状态，不要连续重复启动。"
                        else -> "启动失败（${error?.javaClass?.simpleName ?: "未知错误"}）。请检查端口、配对状态和诊断报告。"
                    }
                    appendReportLine("Shizuku 启动失败：$detail")
                    showMessage("启动未完成", detail)
                }
            }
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
            showMessage("Shizuku 尚未连接", "请先完成本应用的无线调试配对与服务启动，然后返回此处。")
            return
        }
        try {
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                showMessage("已获得授权", "GsRoot 已获得 Shizuku 授权。接下来只读取服务 UID，不会自动执行系统修改命令。")
            } else if (Shizuku.shouldShowRequestPermissionRationale()) {
                showMessage("需要重新授权", "你此前拒绝了授权请求。再次请求时会由 GsRoot 显示确认界面。")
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
        appendReportLine("GsRoot 0.5.0-dev2")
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
        appendReportLine(shizukuStatus)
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
        if (!pairingInProgress.compareAndSet(false, true)) {
            showMessage("操作进行中", "请等待当前配对或启动操作结束。")
            return
        }
        appendReportLine("")
        appendReportLine("[现有 Root 通道检查]")
        appendReportLine("正在进行只读检查；不会尝试获取 Root 或修改系统。")

        pairingExecutor.execute {
            val lines = runCatching {
                val process = Runtime.getRuntime().exec(arrayOf("su", "-c", "id"))
                val finished = process.waitFor(8, TimeUnit.SECONDS)
                if (!finished) {
                    process.destroyForcibly()
                    listOf(
                        "su 检查超时（8 秒），已停止本次检查。",
                        "结论：未确认可用的 UID 0 su 通道。"
                    )
                } else {
                    val stdout = process.inputStream.bufferedReader().use { it.readText() }.trim()
                    val stderr = process.errorStream.bufferedReader().use { it.readText() }.trim()
                    val exitCode = process.exitValue()
                    buildList {
                        add("su 退出码：$exitCode")
                        if (stdout.isNotBlank()) add("su 输出：$stdout")
                        if (stderr.isNotBlank()) add("su 错误：$stderr")
                        val rootAvailable = exitCode == 0 && Regex("(^|\\s)uid=0([(:]|\\s|$)").containsMatchIn(stdout)
                        add(if (rootAvailable) "结论：检测到可用的 UID 0 su 通道。" else "结论：未确认可用的 UID 0 su 通道。")
                    }
                }
            }.getOrElse {
                listOf(
                    "无法调用 su：${it.javaClass.simpleName}: ${it.message ?: "未知错误"}",
                    "结论：未确认可用的 UID 0 su 通道。"
                )
            }

            runOnUiThread {
                pairingInProgress.set(false)
                if (isFinishing || isDestroyed) return@runOnUiThread
                lines.forEach { appendReportLine(it) }
                appendReportLine("注意：这不等同于完整 Linux capability、KernelSU 集成或重启后持久化。")
                appendReportLine("本检查仅验证现有 su 通道，不会尝试获取 Root 权限。")
            }
        }
    }

    private fun readProperty(name: String): String =
        try { System.getProperty(name) ?: "不可用" } catch (_: Exception) { "不可用" }

    private fun shareReport() {
        val text = report.toString().ifBlank { "请先运行检测。" }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "GsRoot 诊断报告")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(intent, "分享诊断报告"))
    }

    private fun loadAdbPort(): Int? {
        val stored = getSharedPreferences(PREFS_NAME, MODE_PRIVATE).getInt("adb_port", -1)
        return if (stored in 1..65535) stored else null
    }

    private fun rememberAdbPort(port: Int) {
        adbPort = port
        rootController.setPort(port)
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit().putInt("adb_port", port).apply()
    }

    /**
     * The root chain touches the kernel, so it is never started silently: the
     * user has to confirm what is about to happen on their own device.
     */
    private fun confirmRootFlow() {
        val port = adbPort
        if (port == null) {
            showMessage(
                "缺少无线调试端口",
                "请先完成「配对无线调试」，然后在系统无线调试页面读取连接端口并填入端口输入框。" +
                    "GsRoot 需要这个端口来驱动设备上的利用链。"
            )
            return
        }
        AlertDialog.Builder(this)
            .setTitle("确认执行 Root 利用链")
            .setMessage(
                "接下来会在本机设备上运行内置的 V19.1 内核利用链，仅适配 iQOO Pad 2 / iPA2453。\n\n" +
                    "\u00b7 利用以 ADB Shell（uid 2000）身份执行，需要无线调试保持连接。\n" +
                    "\u00b7 利用链会把 SELinux 切到 permissive，并停用 vivo 的反 root 探针；重启后这两项自动恢复。\n" +
                    "\u00b7 成功后得到的是内存态的临时 root：完整 capability、KernelSU 集成与重启持久化都不在本次范围内。\n" +
                    "\u00b7 如果内核没有抢到页，利用会失败并留下失效节点，必须重启设备才能继续；不要连续重复执行。"
            )
            .setNegativeButton("取消", null)
            .setPositiveButton("开始执行") { _, _ ->
                showRootTerminal = true
                rootController.start(port)
            }
            .show()
    }

    private fun shareRootReport() {
        val text = buildString {
            append(rootController.report)
            appendLine()
            appendLine("----- 会话输出（尾部） -----")
            append(rootController.terminalText.takeLast(20000))
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "GsRoot Root 报告")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(intent, "分享 Root 报告"))
    }

    private companion object {
        const val PREFS_NAME = "gsroot_prefs"
    }
}
