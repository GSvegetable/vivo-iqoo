package com.gongshui.timerrootassistant

import androidx.activity.ComponentActivity
import io.github.robinpcrd.cupertino.CupertinoAlertDialog
import io.github.robinpcrd.cupertino.ExperimentalCupertinoApi
import io.github.robinpcrd.cupertino.cancel
import io.github.robinpcrd.cupertino.default
import io.github.robinpcrd.cupertino.theme.CupertinoTheme
import android.app.AlertDialog
import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.graphics.Bitmap
import android.graphics.RectF
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.view.View
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import java.io.BufferedReader
import java.io.InputStreamReader
import com.gongshui.timerrootassistant.adb.AdbInvalidPairingCodeException
import com.gongshui.timerrootassistant.adb.AdbKey
import com.gongshui.timerrootassistant.adb.AdbPairingClient
import com.gongshui.timerrootassistant.adb.AdbServerStarter
import com.gongshui.timerrootassistant.adb.PreferenceAdbKeyStore
import com.gongshui.timerrootassistant.root.RootController
import com.gongshui.timerrootassistant.root.RootTerminalScreen
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.IntSize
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
import kotlin.math.hypot

private data class CupertinoDialogRequest(
    val title: String, val message: String, val cancelLabel: String?,
    val confirmLabel: String, val onConfirm: () -> Unit,
)
class MainActivity : ComponentActivity() {
    private var cupertinoDialog by mutableStateOf<CupertinoDialogRequest?>(null)
    private var reportText by mutableStateOf("尚未检测。")
    private var crashLogsCollecting by mutableStateOf(false)
    private var shizukuStatus by mutableStateOf("Shizuku：尚未检测")
    private val report = StringBuilder()
    private val permissionRequestCode = 1001
    private val pairingExecutor = Executors.newSingleThreadExecutor()
    private val pairingInProgress = AtomicBoolean(false)
    private val rootController by lazy { RootController(this) }
    private var showRootTerminal by mutableStateOf(false)
    private var adbPort by mutableStateOf<Int?>(null)
    private var deviceName by mutableStateOf<String?>(null)
    private val deviceNamePermissionRequestCode = 1002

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
        // GsRoot uses a clean, game-like fullscreen top edge. Keeping the status bar
        // visible caused OEM status-bar icon/color redraws during the theme transition.
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        // Activity Context is not attached during property initialization.
        // Load preferences only after super.onCreate() to avoid launch-time crash.
        adbPort = loadAdbPort()
        deviceName = runCatching { resolveDisplayDeviceName() }.getOrNull()
        setContent {
            var darkTheme by remember {
                mutableStateOf(
                    getSharedPreferences("gsroot_preferences", MODE_PRIVATE)
                        .getBoolean("dark_theme", false)
                )
            }
            val colors = if (darkTheme) darkColorScheme(
                primary = Color(0xFF0A84FF),
                onPrimary = Color.White,
                background = Color(0xFF101014),
                onBackground = Color(0xFFF5F5F7),
                surface = Color(0xFF1C1C22),
                onSurface = Color(0xFFF5F5F7),
                onSurfaceVariant = Color(0xFFB0B0BA)
            ) else lightColorScheme(
                primary = Color(0xFF007AFF),
                onPrimary = Color.White,
                background = Color(0xFFF2F2F7),
                onBackground = Color(0xFF1C1C1E),
                surface = Color.White,
                onSurface = Color(0xFF1C1C1E),
                onSurfaceVariant = Color(0xFF6B6B73)
            )
            MaterialTheme(colorScheme = colors) {
                AnimatedContent(
                    targetState = showRootTerminal,
                    transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
                    label = "main-page-transition"
                ) { showTerminal ->
                if (showTerminal) {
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
                        onCopyReport = { copyReport() },
                        onCollectCrashLogs = { collectCrashLogs() },
                        crashLogsCollecting = crashLogsCollecting,
                        onStartRoot = { confirmRootFlow() },
                        darkTheme = darkTheme,
                        onToggleTheme = {
                            darkTheme = !darkTheme
                            getSharedPreferences("gsroot_preferences", MODE_PRIVATE)
                                .edit().putBoolean("dark_theme", darkTheme).apply()
                        }
                    )
                }
                }
                cupertinoDialog?.let { request ->
                    @OptIn(ExperimentalCupertinoApi::class)
                    CupertinoTheme {
                        CupertinoAlertDialog(
                            onDismissRequest = { cupertinoDialog = null },
                            title = { Text(request.title) },
                            message = { Text(request.message) },
                            buttons = {
                                request.cancelLabel?.let { label ->
                                    cancel(onClick = { cupertinoDialog = null }, title = { Text(label) })
                                }
                                default(
                                    onClick = { cupertinoDialog = null; request.onConfirm() },
                                    title = { Text(request.confirmLabel) },
                                )
                            },
                        )
                    }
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
        onCopyReport: () -> Unit,
        onCollectCrashLogs: () -> Unit,
        crashLogsCollecting: Boolean,
        onStartRoot: () -> Unit,
        darkTheme: Boolean,
        onToggleTheme: () -> Unit
    ) {
        val hazeState = rememberHazeState()
        var menuExpanded by remember { mutableStateOf(false) }
        var deviceExpanded by remember { mutableStateOf(false) }
        val homeScrollState = rememberScrollState()
        val density = LocalDensity.current
        val deviceDisplayName = remember {
            val rawModel = Build.MODEL.trim()
            when (rawModel.uppercase(Locale.ROOT)) {
                "IPA2453", "IPA2453A" -> "iQOO Pad 2"
                else -> {
                    val maker = when (Build.MANUFACTURER.lowercase(Locale.ROOT)) {
                        "oppo" -> "OPPO"
                        "xiaomi" -> "Xiaomi"
                        "redmi" -> "Redmi"
                        "vivo" -> "vivo"
                        "samsung" -> "Samsung"
                        "oneplus" -> "OnePlus"
                        "google" -> "Google"
                        "huawei" -> "HUAWEI"
                        "honor" -> "HONOR"
                        else -> Build.MANUFACTURER.replaceFirstChar { it.uppercase(Locale.ROOT) }
                    }
                    val model = rawModel.replace(Regex("^" + Regex.escape(Build.MANUFACTURER) + "\\s+", RegexOption.IGNORE_CASE), "").trim()
                    if (model.isBlank()) maker else if (model.startsWith(maker, ignoreCase = true)) model else "$maker $model"
                }
            }
        }
        val themeIconProgress by androidx.compose.animation.core.animateFloatAsState(
            targetValue = if (darkTheme) 1f else 0f,
            animationSpec = tween(520, easing = FastOutSlowInEasing),
            label = "theme-icon-morph"
        )
        val cutoutTopInset = WindowInsets.displayCutout.asPaddingValues().calculateTopPadding()
        var menuAnchorBounds by remember { mutableStateOf(Rect.Zero) }
        var deviceAnchorBounds by remember { mutableStateOf(Rect.Zero) }
        var themeButtonCenter by remember { mutableStateOf(Offset.Zero) }
        var themeRevealKey by remember { mutableIntStateOf(0) }
        var themeSnapshot by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
        var themeRevealTargetRadius by remember { mutableFloatStateOf(2400f) }
        // Compute the radius from the actual window dimensions so the wipe reaches every corner on tablets.
        // The captured pre-toggle frame stays above the new UI until the expanding circular mask completes.
        val themeRevealRadius = remember { Animatable(0f) }
        LaunchedEffect(themeRevealKey) {
            if (themeRevealKey > 0) {
                themeRevealRadius.snapTo(0f)
                themeRevealRadius.animateTo(themeRevealTargetRadius, animationSpec = tween(820, easing = FastOutSlowInEasing))
                themeSnapshot = null
                themeRevealRadius.snapTo(0f)
            }
        }
        val toggleThemeWithReveal: () -> Unit = {
            val decorView = window.decorView
            if (decorView.width > 0 && decorView.height > 0) {
                val snapshot = Bitmap.createBitmap(decorView.width, decorView.height, Bitmap.Config.ARGB_8888)
                decorView.draw(android.graphics.Canvas(snapshot))
                themeSnapshot = snapshot.asImageBitmap()
                themeRevealTargetRadius = hypot(decorView.width.toFloat(), decorView.height.toFloat())
            }
            themeRevealKey++
            onToggleTheme()
        }
        var showShizukuPage by remember { mutableStateOf(false) }
        var showSettingsPage by remember { mutableStateOf(false) }
        val connected = status.contains("服务在线") || status.contains("已连接")
        val displayDeviceName = this@MainActivity.deviceName.orEmpty()
        val pageBackground by animateColorAsState(
            if (darkTheme) Color(0xFF101014) else Color(0xFFF2F2F7),
            animationSpec = tween(620), label = "page-background"
        )
        val primaryBlue = if (darkTheme) Color(0xFF0A84FF) else Color(0xFF007AFF)
        val ink by animateColorAsState(
            if (darkTheme) Color(0xFFF5F5F7) else Color(0xFF1C1C1E),
            animationSpec = tween(620), label = "primary-text"
        )
        val secondaryText by animateColorAsState(
            if (darkTheme) Color(0xFFB0B0BA) else Color(0xFF6B6B73),
            animationSpec = tween(620), label = "secondary-text"
        )
        val cardSurface by animateColorAsState(
            if (darkTheme) Color(0xFF1C1C22) else Color.White,
            animationSpec = tween(620), label = "card-surface"
        )
        val menuGlassStyle = remember {
            GlassStyle.clear.then {
                shape(RoundedCornerShape(26.dp))
                optics(
                    GlassOptics.clear.copy(
                        blurRadius = OpticalSizeValue.Fixed(3.dp),
                        refractionStrength = 0.92f,
                        refractionDisplacement = 24.dp
                    )
                )
                specularIntensity(0.34f)
                edgeOutline(Color.Transparent, 0.dp)
                rimHighlight(0.42f, 0.9.dp, 0.28f)
                chromaticAberrationStrength(0.06f)
                chromaMultiplier(1.05f)
            }
        }

        val circleGlassStyle = remember {
            GlassStyle.clear.then {
                shape(CircleShape)
                optics(
                    GlassOptics.clear.copy(
                        blurRadius = OpticalSizeValue.Fixed(4.dp),
                        refractionStrength = 1.0f,
                        refractionDisplacement = 18.dp
                    )
                )
                specularIntensity(0.38f)
                edgeOutline(Color.Transparent, 0.dp)
                rimHighlight(0.52f, 0.9.dp, 0.32f)
                chromaticAberrationStrength(0.045f)
                chromaMultiplier(1.08f)
            }
        }

        val rootCardGlassStyle = remember {
            GlassStyle.clear.then {
                shape(RoundedCornerShape(24.dp))
                optics(
                    GlassOptics.clear.copy(
                        blurRadius = OpticalSizeValue.Fixed(12.dp),
                        refractionStrength = 1.0f, // Haze GlassOptics requires a value in 0f..1f.
                        refractionDisplacement = 42.dp
                    )
                )
                specularIntensity(0.56f)
                edgeOutline(Color.Transparent, 0.dp)
                rimHighlight(0.72f, 1.25.dp, 0.42f)
                chromaticAberrationStrength(0.035f)
                chromaMultiplier(1.04f)
            }
        }

        Box(
            Modifier
                .fillMaxSize()
                .background(pageBackground)
        ) {
                // A broad, restrained arc: reduce the center dip so the divider feels flatter.
                val headerSurface = Color(0xFF071B36)
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(cutoutTopInset + 240.dp)
                        // This is the actual backdrop visible behind the floating ROOT card.
                        .hazeSource(hazeState)
                        .graphicsLayer { translationY = -homeScrollState.value.toFloat() }
                        // Paint the header path directly; avoid clipping a child background,
                        // which caused the blue surface to disappear on some Compose renders.
                        .drawBehind {
                            val rise = 64.dp.toPx()
                            val arc = Path().apply {
                                moveTo(0f, 0f)
                                lineTo(size.width, 0f)
                                lineTo(size.width, size.height - rise)
                                quadraticTo(size.width / 2f, size.height, 0f, size.height - rise)
                                close()
                            }
                            drawPath(arc, headerSurface)
                            // Give the lens real spatial detail to refract instead of a flat navy field.
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFF4B9BFF).copy(alpha = 0.20f),
                                        Color(0xFF2874D5).copy(alpha = 0.07f),
                                        Color.Transparent
                                    ),
                                    center = Offset(size.width * 0.78f, size.height * 0.34f),
                                    radius = size.width * 0.62f
                                ),
                                radius = size.width * 0.62f,
                                center = Offset(size.width * 0.78f, size.height * 0.34f)
                            )
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFF79B8FF).copy(alpha = 0.12f),
                                        Color.Transparent
                                    ),
                                    center = Offset(size.width * 0.12f, size.height * 0.70f),
                                    radius = size.width * 0.42f
                                ),
                                radius = size.width * 0.42f,
                                center = Offset(size.width * 0.12f, size.height * 0.70f)
                            )
                        }
                )
            AnimatedContent(
                targetState = when {
                    showShizukuPage -> 1
                    showSettingsPage -> 2
                    else -> 0
                },
                transitionSpec = {
                    (fadeIn(tween(220)) + slideInVertically { it / 24 }) togetherWith
                        (fadeOut(tween(160)) + slideOutVertically { -it / 24 })
                },
                label = "section-page-transition"
            ) { page ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                when (page) {
                    1 -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                        .widthIn(max = 720.dp)
                        .align(Alignment.TopCenter)
                        .verticalScroll(rememberScrollState())
                        .padding(start = 20.dp, end = 20.dp, top = cutoutTopInset + 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { showShizukuPage = false }) {
                            Text("完成", color = primaryBlue, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "无线调试与 Shizuku",
                            color = ink,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "按照下面的步骤启动内置服务，完成后返回主界面。",
                            color = secondaryText,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = cardSurface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Column(
                            Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("服务状态", color = ink, fontWeight = FontWeight.SemiBold)
                                Surface(
                                    color = if (connected) {
                                        if (darkTheme) Color(0xFF173D2A) else Color(0xFFE4F7EA)
                                    } else {
                                        if (darkTheme) Color(0xFF3A2A18) else Color(0xFFFFF1DF)
                                    },
                                    shape = CircleShape
                                ) {
                                    Text(
                                        if (connected) "已连接" else "未连接",
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                        color = if (connected) {
                                            if (darkTheme) Color(0xFF7BE0A2) else Color(0xFF18864B)
                                        } else {
                                            if (darkTheme) Color(0xFFFFC36B) else Color(0xFF9A5B13)
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            Text(status, color = secondaryText, style = MaterialTheme.typography.bodySmall)
                            OutlinedButton(
                                onClick = onRefresh,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("刷新连接状态")
                            }
                        }
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = cardSurface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Column(
                            Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text("操作步骤", color = ink, fontWeight = FontWeight.SemiBold)
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text("1. 打开无线调试设置", color = ink, fontWeight = FontWeight.Medium)
                                Text("进入系统开发者选项，开启无线调试。", color = secondaryText, style = MaterialTheme.typography.bodySmall)
                                Button(
                                    onClick = onOpenWireless,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = primaryBlue)
                                ) { Text("打开无线调试设置") }
                            }
                            HorizontalDivider(color = Color(0xFFE9E9ED))
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text("2. 配对无线调试", color = ink, fontWeight = FontWeight.Medium)
                                Text("使用系统页面显示的配对端口和 6 位配对码。", color = secondaryText, style = MaterialTheme.typography.bodySmall)
                                OutlinedButton(
                                    onClick = onPair,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(14.dp)
                                ) { Text("配对无线调试") }
                            }
                            HorizontalDivider(color = Color(0xFFE9E9ED))
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text("3. 启动内置 Shizuku 服务", color = ink, fontWeight = FontWeight.Medium)
                                Text("输入无线调试主页面的连接端口，确认后启动服务。", color = secondaryText, style = MaterialTheme.typography.bodySmall)
                                OutlinedButton(
                                    onClick = onStart,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(14.dp)
                                ) { Text("启动内置 Shizuku 服务") }
                            }
                            HorizontalDivider(color = Color(0xFFE9E9ED))
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text("4. 申请 GsRoot 授权", color = ink, fontWeight = FontWeight.Medium)
                                Text("服务在线后申请授权；是否允许由你确认。", color = secondaryText, style = MaterialTheme.typography.bodySmall)
                                OutlinedButton(
                                    onClick = onGrant,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(14.dp)
                                ) { Text("申请 GsRoot 授权") }
                            }
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                }
                    }
                    2 -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                        .widthIn(max = 720.dp)
                        .align(Alignment.TopCenter)
                        .verticalScroll(rememberScrollState())
                        .padding(start = 20.dp, end = 20.dp, top = cutoutTopInset + 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().statusBarsPadding(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { showSettingsPage = false },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("‹ 返回", color = primaryBlue) }
                        Text(
                            "设置",
                            color = ink,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("偏好与安全", color = ink, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("调整 GsRoot 的显示方式，并查看关键操作的安全边界。", color = secondaryText, style = MaterialTheme.typography.bodyMedium)
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = cardSurface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("外观", color = ink, fontWeight = FontWeight.SemiBold)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("昼夜模式", color = ink, fontWeight = FontWeight.Medium)
                                    Text(if (darkTheme) "当前为深色外观" else "当前为浅色外观", color = secondaryText, style = MaterialTheme.typography.bodySmall)
                                }
                                OutlinedButton(
                                    onClick = toggleThemeWithReveal,
                                    modifier = Modifier.heightIn(min = 48.dp).onGloballyPositioned { coordinates ->
                                        val p = coordinates.positionInRoot()
                                        themeButtonCenter = Offset(
                                            p.x + coordinates.size.width / 2f,
                                            p.y + coordinates.size.height / 2f
                                        )
                                    },
                                    shape = RoundedCornerShape(14.dp)
                                ) { Text(if (darkTheme) "切换浅色" else "切换深色") }
                            }
                        }
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = cardSurface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("操作安全", color = ink, fontWeight = FontWeight.SemiBold)
                            Text("Root 流程", color = ink, fontWeight = FontWeight.Medium)
                            Text("仅针对已核验的目标设备与内核。启动前必须经过系统内确认；失败后如检测到失效节点，应按提示重启，不要连续重复执行。", color = secondaryText, style = MaterialTheme.typography.bodySmall)
                            HorizontalDivider(color = if (darkTheme) Color(0xFF343640) else Color(0xFFE9E9ED))
                            Text("Root 状态检查", color = ink, fontWeight = FontWeight.Medium)
                            Text("只读检查现有 su 通道，不会尝试获取 Root，也不会修改系统。", color = secondaryText, style = MaterialTheme.typography.bodySmall)
                            HorizontalDivider(color = if (darkTheme) Color(0xFF343640) else Color(0xFFE9E9ED))
                            Text("Shizuku 与无线调试", color = ink, fontWeight = FontWeight.Medium)
                            Text("连接目标固定为本机。启动内置服务前会再次显示操作说明并要求你确认；是否授予 Shizuku 权限由你决定。", color = secondaryText, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = cardSurface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("关于 GsRoot", color = ink, fontWeight = FontWeight.SemiBold)
                            Text("GsRoot 0.5.6-dev1", color = ink, style = MaterialTheme.typography.bodyMedium)
                            Text("Android ${Build.VERSION.RELEASE} · API ${Build.VERSION.SDK_INT}", color = secondaryText, style = MaterialTheme.typography.bodySmall)
                            Text("Root 能力、服务身份与设备兼容性均以实际检测结果为准。", color = secondaryText, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                }
                    else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                        .widthIn(max = 720.dp)
                        .align(Alignment.TopCenter)
                        .verticalScroll(homeScrollState)
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Reserve the header's natural space inside the scrolling page.
                    Spacer(Modifier.height(cutoutTopInset + 124.dp))

                    var rootCardHeightPx by remember { mutableStateOf(0f) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                // One three-dot glass control docks close to the top edge.
                                val baseOffset = rootCardHeightPx / 2f + with(density) { 32.dp.toPx() }
                                val baseTop = with(density) { (cutoutTopInset + 144.dp).toPx() }
                                val stickyTop = with(density) { (cutoutTopInset + 40.dp).toPx() }
                                translationY = maxOf(
                                    baseOffset,
                                    homeScrollState.value.toFloat() + stickyTop - baseTop
                                )
                            }
                            .padding(top = 8.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Keep only the three-dot menu trigger.
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .semantics {
                                    contentDescription = if (menuExpanded) "关闭主菜单" else "打开主菜单"
                                    role = Role.Button
                                }
                                .onGloballyPositioned { coordinates ->
                                    val p = coordinates.positionInRoot()
                                    menuAnchorBounds = Rect(
                                        p.x, p.y,
                                        p.x + coordinates.size.width,
                                        p.y + coordinates.size.height
                                    )
                                    themeButtonCenter = Offset(
                                        p.x + coordinates.size.width / 2f,
                                        p.y + coordinates.size.height / 2f
                                    )
                                }
                                .hazeGlass(
                                    input = HazeInput.Sources(hazeState),
                                    style = circleGlassStyle,
                                    performanceMode = HazePerformanceMode.Quality
                                )
                                .clickable { menuExpanded = !menuExpanded },
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(Modifier.size(21.dp)) {
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val stroke = 1.8.dp.toPx()
                                for (line in -1..1) {
                                    val y = center.y + line * 5.2.dp.toPx()
                                    drawLine(
                                        Color(0xFFF4F7FF),
                                        Offset(center.x - 7.dp.toPx(), y),
                                        Offset(center.x + 7.dp.toPx(), y),
                                        stroke,
                                        cap = StrokeCap.Round
                                    )
                                }
                            }
                        }
                    }

                    val rootCardBoundaryOffset = with(density) {
                        -(rootCardHeightPx / 2f + 56.dp.toPx())
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { translationY = rootCardBoundaryOffset }
                            .onGloballyPositioned { rootCardHeightPx = it.size.height.toFloat() }
                            .clip(RoundedCornerShape(24.dp))
                    ) {
                        Box(
                            Modifier
                                .matchParentSize()
                                .hazeGlass(
                                    input = HazeInput.Backdrop(HazeInput.Sources(hazeState)),
                                    style = rootCardGlassStyle,
                                    performanceMode = HazePerformanceMode.Quality
                                )
                        )
                        Canvas(Modifier.matchParentSize()) {
                            // One continuous translucent glass tint across the entire card.
                            // No opaque/dark left segment: backdrop refraction remains visible edge to edge.
                            drawRect(
                                brush = Brush.linearGradient(
                                    colorStops = arrayOf(
                                        0.0f to Color(0xFFB9D9FF).copy(alpha = 0.10f),
                                        0.48f to Color.White.copy(alpha = 0.075f),
                                        1.0f to Color(0xFFB9D9FF).copy(alpha = 0.12f)
                                    ),
                                    start = Offset.Zero,
                                    end = Offset(size.width, size.height)
                                )
                            )
                            // A subtle continuous specular highlight along the upper edge.
                            drawLine(
                                brush = Brush.horizontalGradient(
                                    0f to Color.White.copy(alpha = 0.12f),
                                    0.5f to Color.White.copy(alpha = 0.22f),
                                    1f to Color.White.copy(alpha = 0.16f)
                                ),
                                start = Offset(24.dp.toPx(), 1.dp.toPx()),
                                end = Offset(size.width - 24.dp.toPx(), 1.dp.toPx()),
                                strokeWidth = 1.dp.toPx()
                            )
                        }
                        Column(
                            Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                "CVE-2026-98260",
                                color = Color.White,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Button(
                                onClick = onStartRoot,
                                enabled = !rootBusy,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xE6101722),
                                    disabledContainerColor = Color(0xD9101722)
                                )
                            ) {
                                Text(if (rootBusy) "正在执行…" else "开始获取 Root", color = Color.White)
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { translationY = -24.dp.toPx() },
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = cardSurface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Column(
                            Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("无线调试与 Shizuku", color = ink, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (connected) "Shizuku 服务已连接。可查看运行身份和授权状态。"
                                else "先完成无线调试配对，再启动内置 Shizuku 服务。",
                                color = secondaryText,
                                style = MaterialTheme.typography.bodySmall
                            )
                            OutlinedButton(
                                onClick = { showShizukuPage = true },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) { Text("管理无线调试与 Shizuku") }
                        }
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = cardSurface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Column(
                            Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("设备与权限检查", color = ink, fontWeight = FontWeight.SemiBold)
                            Text(
                                "以下检查以读取信息为主，不会自动修改系统。",
                                color = secondaryText,
                                style = MaterialTheme.typography.bodySmall
                            )
                            OutlinedButton(
                                onClick = onDiagnostics,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) { Text("检测设备信息") }
                            OutlinedButton(
                                onClick = onCollectCrashLogs,
                                enabled = !crashLogsCollecting,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) { Text(if (crashLogsCollecting) "正在采集关键日志…" else "采集关键崩溃日志") }
                            OutlinedButton(
                                onClick = onRootCheck,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) { Text("检查现有 Root 通道") }
                        }
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = cardSurface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Column(
                            Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("诊断报告", color = ink, fontWeight = FontWeight.SemiBold)
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(onClick = onCopyReport) { Text("一键复制", color = primaryBlue) }
                                    TextButton(onClick = onShare) { Text("分享", color = primaryBlue) }
                                }
                            }
                            SelectionContainer {
                                Text(
                                    report.ifBlank { "尚未检测。运行上方的设备信息检测后，报告会显示在这里。" },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (darkTheme) Color(0xFF292930) else Color(0xFFF7F7F9), RoundedCornerShape(14.dp))
                                        .padding(14.dp),
                                    color = secondaryText,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }

                    Text(
                        "GsRoot 0.5.6-dev1 · Shizuku 身份以实际检测结果为准",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 18.dp),
                        color = secondaryText,
                        style = MaterialTheme.typography.labelSmall
                    )
                    }
                }
                }
                }
            }
        }


            // The brand title scrolls together with the blue header and page.
            if (!showShizukuPage && !showSettingsPage) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = cutoutTopInset + 16.dp)
                        .graphicsLayer { translationY = -homeScrollState.value.toFloat() }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            // Keep the title's layout size stable while the whole header scrolls.
                            .height(112.dp),
                        contentAlignment = Alignment.TopStart
                    ) {
                        // Keep the brand title fully visible; it moves with the header.
                        Column(
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                "GsRoot",
                                color = Color(0xFFF7F9FF),
                                style = MaterialTheme.typography.headlineMedium,
                                fontSize = 40.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.8).sp
                            )
                            Text(
                                "0.5.6 DEV",
                                color = Color(0xFFB8C9E2),
                                fontSize = 12.sp,
                                letterSpacing = 1.15.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                }
            }

            // Capture the bitmap for this composition. The reveal animation may clear
            // themeSnapshot while a previously scheduled draw pass is still running.
            // Reading the nullable state again inside the draw lambda can otherwise crash.
            val snapshotForReveal = themeSnapshot
            if (snapshotForReveal != null && themeRevealRadius.value > 0f && themeButtonCenter != Offset.Zero) {
                Canvas(Modifier.fillMaxSize()) {
                    val radius = themeRevealRadius.value
                    val revealPath = Path().apply {
                        addOval(
                            Rect(
                                left = themeButtonCenter.x - radius,
                                top = themeButtonCenter.y - radius,
                                right = themeButtonCenter.x + radius,
                                bottom = themeButtonCenter.y + radius
                            )
                        )
                    }
                    clipPath(revealPath, clipOp = ClipOp.Difference) {
                        drawImage(
                            snapshotForReveal,
                            dstSize = IntSize(size.width.toInt(), size.height.toInt())
                        )
                    }
                }
            } else if (themeRevealRadius.value > 0f && themeButtonCenter != Offset.Zero) {
                Canvas(Modifier.fillMaxSize()) {
                    val radius = themeRevealRadius.value
                    val waveColor = if (darkTheme) Color(0xFF70B7FF) else Color(0xFF8ABFFF)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.Transparent,
                                waveColor.copy(alpha = 0.16f),
                                Color.Transparent
                            ),
                            center = themeButtonCenter,
                            radius = radius.coerceAtLeast(1f)
                        ),
                        radius = radius,
                        center = themeButtonCenter
                    )
                    val progress = (radius / themeRevealTargetRadius).coerceIn(0f, 1f)
                    drawCircle(
                        color = waveColor.copy(alpha = 0.22f * (1f - progress)),
                        radius = radius,
                        center = themeButtonCenter,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
                    )
                }
            }

            if (!showShizukuPage && !showSettingsPage && deviceAnchorBounds != Rect.Zero &&
                menuAnchorBounds != Rect.Zero && Build.VERSION.SDK_INT >= 33) {
                AndroidView(
                    modifier=Modifier.fillMaxSize().zIndex(20f),
                    factory={ context -> com.gongshui.timerrootassistant.glassmenu.GlassMenuHostView(context) },
                    update={ glassMenu ->
                        glassMenu.configure(
                            RectF(),
                            RectF(menuAnchorBounds.left,menuAnchorBounds.top,menuAnchorBounds.right,menuAnchorBounds.bottom),
                            deviceName=displayDeviceName,
                            kernelVersion=readProperty("os.version"),
                            androidVersion="Android " + (Build.VERSION.RELEASE ?: "未知") + " (API " + Build.VERSION.SDK_INT + ")",
                            rootStatus=if(rootController.rootReady) "已获取" else "未获取",
                            shizukuStatus=if(Shizuku.pingBinder()) "已连接" else "未获取",
                            onDeviceSelect={ selected ->
                                if (selected == 3) showShizukuPage = true
                                else openDeviceSettings(selected)
                            },
                            open=menuExpanded,deviceOpen=deviceExpanded,dark=darkTheme,
                            onOpenChange={ menuExpanded=it; if(it) deviceExpanded=false },
                            onDeviceOpenChange={ deviceExpanded=it; if(it) menuExpanded=false },
                            onSelect={ selected ->
                                menuExpanded=false
                                when(selected) {
                                    0 -> showShizukuPage=true
                                    1 -> onDiagnostics()
                                    2 -> onRootCheck()
                                    3 -> onShare()
                                    4 -> showSettingsPage = true
                                    5 -> toggleThemeWithReveal()
                                }
                            }
                        )
                    }
                )
            }
            if (!showShizukuPage && !showSettingsPage && menuExpanded && Build.VERSION.SDK_INT < 33) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(top = 70.dp, end = 20.dp)
                ) {
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(text = { Text("无线调试与 Shizuku") }, onClick = { menuExpanded = false; showShizukuPage = true })
                        DropdownMenuItem(text = { Text("检测设备信息") }, onClick = { menuExpanded = false; onDiagnostics() })
                        DropdownMenuItem(text = { Text("检查 Root 通道") }, onClick = { menuExpanded = false; onRootCheck() })
                        DropdownMenuItem(text = { Text("分享诊断报告") }, onClick = { menuExpanded = false; onShare() })
                        DropdownMenuItem(text = { Text("设置") }, onClick = { menuExpanded = false; showSettingsPage = true })
                        DropdownMenuItem(
                            text = { Text(if (darkTheme) "切换到浅色模式" else "切换到深色模式") },
                            onClick = { menuExpanded = false; toggleThemeWithReveal() }
                        )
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

    private fun openDeviceSettings(index: Int) {
        when (index) {
            0, 1 -> {
                val opened = runCatching {
                    startActivity(Intent(Settings.ACTION_DEVICE_INFO_SETTINGS))
                }.isSuccess
                if (!opened) runCatching { startActivity(Intent(Settings.ACTION_SETTINGS)) }
            }
            2 -> {
                val rootManagers = listOf(
                    "com.topjohnwu.magisk",
                    "me.weishu.kernelsu",
                    "me.bmax.apatch",
                    "com.sukisu.ultra"
                )
                val managerIntent = rootManagers.firstNotNullOfOrNull { packageName ->
                    packageManager.getLaunchIntentForPackage(packageName)
                }
                if (managerIntent != null) {
                    runCatching { startActivity(managerIntent) }.onFailure {
                        showMessage("无法打开 Root 管理器", "请从桌面手动打开设备上已安装的 Root 管理器。")
                    }
                } else {
                    showMessage(
                        "Root 权限管理",
                        "Android 没有统一的 Root 权限设置页面。这里将打开系统安全设置；具体应用授权请在设备已安装的 Magisk、KernelSU 或 APatch 管理器中查看。"
                    )
                    runCatching { startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS)) }
                }
            }
            else -> openWirelessDebuggingSettings()
        }
    }

    private fun openWirelessDebuggingSettings() {
        // Prefer the OEM's dedicated wireless-debugging page. Android does not expose
        // a supported API for scrolling or tapping inside another app's Settings UI.
        val direct = Intent("android.settings.WIRELESS_DEBUGGING_SETTINGS")
        if (runCatching { startActivity(direct) }.isSuccess) return

        if (runCatching {
                startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
            }.isSuccess) {
            showMessage(
                "已打开开发者选项",
                "当前系统没有提供无线调试的独立跳转入口。请在开发者选项中向下找到“无线调试”；GsRoot 不会模拟点击或擅自修改系统设置。"
            )
            return
        }
        showMessage("无法直接打开设置", "请在系统设置中搜索“无线调试”或“开发者选项”。")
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

    private fun showCupertinoDialog(
        title: String, message: String, cancelLabel: String? = null,
        confirmLabel: String = "知道了", onConfirm: () -> Unit = {},
    ) {
        cupertinoDialog = CupertinoDialogRequest(title, message, cancelLabel, confirmLabel, onConfirm)
    }

    private fun showMessage(title: String, message: String) {
        showCupertinoDialog(title, message)
    }

    private fun runDiagnostics() {
        report.setLength(0)
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date())
        appendReportLine("GsRoot 0.5.6-dev1")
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

    private fun collectCrashLogs() {
        if (crashLogsCollecting) return
        crashLogsCollecting = true
        appendReportLine("")
        appendReportLine("[Crash Doctor · 关键崩溃日志]")
        appendReportLine("采集时间：${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())}")
        appendReportLine("设备：${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        appendReportLine("包名：$packageName")
        appendReportLine("正在读取最近 2500 行 AndroidRuntime 错误日志，并仅保留本应用崩溃…")
        Thread {
            val result = try {
                val process = ProcessBuilder("logcat", "-d", "-v", "threadtime", "-t", "2500", "AndroidRuntime:E", "*:S")
                    .redirectErrorStream(true).start()
                val output = process.inputStream.bufferedReader().use { it.readText() }
                val finished = process.waitFor()
                if (finished != 0) "日志读取失败（exit=$finished）：${output.take(1200)}" else extractAppCrashBlocks(output)
            } catch (e: Exception) {
                "日志读取失败：${e.javaClass.simpleName}: ${e.message ?: "未知错误"}"
            }
            runOnUiThread {
                appendReportLine(result)
                crashLogsCollecting = false
                android.widget.Toast.makeText(this, if (result.startsWith("未发现")) "没有找到近期崩溃记录" else "关键日志采集完成，可一键复制", android.widget.Toast.LENGTH_LONG).show()
            }
        }.start()
    }

    private fun extractAppCrashBlocks(raw: String): String {
        if (raw.isBlank()) return "未发现可读取的 AndroidRuntime 错误日志。若崩溃发生在较早时间，系统可能已清理记录。"
        val lines = raw.lineSequence().toList()
        val starts = lines.indices.filter { lines[it].contains("FATAL EXCEPTION") }
        val blocks = mutableListOf<String>()
        for (start in starts) {
            val end = (start + 1 until lines.size).firstOrNull { lines[it].contains("FATAL EXCEPTION") } ?: lines.size
            val block = lines.subList(start, end)
            if (block.any { it.contains("Process: $packageName") || it.contains(packageName) }) {
                val relevant = block.filter { line ->
                    line.contains("FATAL EXCEPTION") || line.contains("Process:") ||
                    line.contains("AndroidRuntime") || line.contains("Caused by:") ||
                    line.contains("at $packageName") || line.contains("Suppressed:") ||
                    line.contains("Exception") || line.contains("Error")
                }
                blocks.add(relevant.joinToString("\n"))
            }
        }
        if (blocks.isEmpty()) return "未发现本应用近期 FATAL EXCEPTION。系统日志已按 AndroidRuntime 错误级别过滤；普通系统警告、其他应用日志和无关传感器信息均未收录。\n提示：Android 限制普通应用读取其他进程日志，因此这里只能采集系统允许本应用读取的记录。"
        return blocks.distinct().takeLast(5).joinToString("\n\n----- 重复/不同崩溃记录 -----\n\n").takeLast(16000)
    }

    private fun copyReport() {
        val text = report.toString().ifBlank { "请先运行检测。" }
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("GsRoot 关键诊断报告", text))
        android.widget.Toast.makeText(this, "诊断报告已复制，可直接粘贴发送", android.widget.Toast.LENGTH_SHORT).show()
    }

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
        if (rootController.rootReady) {
            showMessage("无需重复执行", "已获得 Root 权限。")
            return
        }
        if (rootController.busy) {
            showMessage("操作进行中", "等待当前操作结束后再试。")
            return
        }
        if (rootController.needsReboot) {
            showMessage("先重启", "上次运行残留需重启清理的内核状态。重启后再试。")
            return
        }
        val port = adbPort
        if (port == null) {
            showMessage(
                "缺少无线调试端口",
                "先完成无线调试配对，读取连接端口并填入。GsRoot 需要该端口驱动利用链。"
            )
            return
        }
        showCupertinoDialog(
            title = "确认执行 Root 利用链",
            message = "· 适用目标：iQOO Pad 2（iPA2453）。\\n" +
                "· 以 ADB Shell（uid 2000）执行，无线调试需保持连接。\\n" +
                "· 将 SELinux 切至 permissive，停用 vivo 反 root 探针；重启后恢复。\\n" +
                "· 成功为内存态临时 Root，不含完整 capability、KernelSU 集成与重启持久化。\\n" +
                "· 失败可能残留失效节点或内核临时状态，需重启后继续；勿连续执行。",
            cancelLabel = "取消",
            confirmLabel = "开始执行",
            onConfirm = {
                showRootTerminal = true
                rootController.start(port)
            },
        )
    }
    private fun resolveDisplayDeviceName(): String? {
        // OEMs and newer Android releases may restrict individual Settings keys.
        // A denied optional device-name lookup must never prevent the Activity from launching.
        val candidates = mutableListOf<String?>()
        runCatching {
            Settings.Global.getString(contentResolver, Settings.Global.DEVICE_NAME)
        }.onSuccess(candidates::add)
        // bluetooth_name is restricted to legacy-target apps on recent Android versions.
        // Treat SecurityException (and OEM-specific failures) as an unavailable optional value.
        runCatching {
            Settings.Secure.getString(contentResolver, "bluetooth_name")
        }.onSuccess(candidates::add)

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) {
            runCatching { BluetoothAdapter.getDefaultAdapter()?.name }
                .onSuccess(candidates::add)
        }
        return candidates.firstNotNullOfOrNull { raw ->
            raw?.trim()?.takeIf { name ->
                name.isNotBlank() &&
                    !name.equals(Build.MODEL, ignoreCase = true) &&
                    !name.matches(Regex("^[A-Za-z0-9._-]{4,}$"))
            }?.take(24)
        }
    }

    private fun confirmDeviceNameAccess() {
        val current = deviceName
        if (!current.isNullOrBlank()) {
            showMessage("设备名称", "当前设备名称：$current")
            return
        }
        AlertDialog.Builder(this)
            .setTitle("读取真实设备名称")
            .setMessage("GsRoot 需要获得蓝牙连接权限，才能向系统读取你设置的设备名称。此操作不会扫描附近设备，也不会连接其他设备。是否继续？")
            .setNegativeButton("暂不授权", null)
            .setPositiveButton("继续") { _, _ ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), deviceNamePermissionRequestCode)
                } else {
                    deviceName = resolveDisplayDeviceName()
                    if (deviceName.isNullOrBlank()) showMessage("暂时无法读取", "系统没有向 GsRoot 提供可读取的自定义设备名称。")
                }
            }
            .show()
    }

    @Deprecated("Deprecated in Android 13; retained for Android 12 permission callback compatibility")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == deviceNamePermissionRequestCode) {
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
                deviceName = resolveDisplayDeviceName()
                if (deviceName.isNullOrBlank()) showMessage("暂时无法读取", "权限已允许，但系统没有提供自定义设备名称。")
            } else {
                showMessage("未获得授权", "你没有授权读取设备名称。GsRoot 不会显示虚构的设备名称。")
            }
        }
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
