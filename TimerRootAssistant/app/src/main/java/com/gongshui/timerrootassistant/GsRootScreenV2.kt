package com.gongshui.timerrootassistant

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.selection.SelectionContainer
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.GlassOptics
import dev.chrisbanes.haze.glass.OpticalSizeValue
import dev.chrisbanes.haze.glass.hazeGlass

@Composable
internal fun GsRootScreenV2(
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
    onStartRoot: () -> Unit,
    darkTheme: Boolean,
    onToggleTheme: () -> Unit
) {
    var showShizukuPage by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    val connected = status.contains("服务在线") || status.contains("已连接")
    val bg = if (darkTheme) Color(0xFF090A0D) else Color(0xFFF4F5F7)
    val panel = if (darkTheme) Color(0xFF17191F) else Color.White
    val panelAlt = if (darkTheme) Color(0xFF20232B) else Color(0xFFF0F2F5)
    val ink = if (darkTheme) Color(0xFFF5F6F8) else Color(0xFF17191D)
    val muted = if (darkTheme) Color(0xFF9A9FAA) else Color(0xFF737985)
    val line = if (darkTheme) Color(0xFF2A2D35) else Color(0xFFE5E7EB)
    val blue = if (darkTheme) Color(0xFF78B7FF) else Color(0xFF087BEE)
    val green = Color(0xFF30B56B)
    val amber = Color(0xFFE6A23C)
    val scroll = rememberScrollState()
    val hazeState = rememberHazeState()
    val glassStyle = remember {
        GlassStyle.clear.then {
            shape(CircleShape)
            optics(GlassOptics.clear.copy(
                blurRadius = OpticalSizeValue.Fixed(2.dp),
                refractionStrength = .92f,
                refractionDisplacement = 13.dp
            ))
            specularIntensity(.32f)
            edgeOutline(Color.Transparent, 0.dp)
            rimHighlight(.38f, .7.dp, .24f)
            chromaticAberrationStrength(.025f)
        }
    }

    Box(Modifier.fillMaxSize().background(bg).hazeSource(hazeState)) {
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            Spacer(Modifier.height(4.dp))
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 22.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("GsRoot", color = ink, fontSize = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.1).sp)
                    Text(if (showShizukuPage) "连接与授权" else "设备管理中心", color = muted, fontSize = 12.sp, letterSpacing = .25.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircleAction(
                        label = if (darkTheme) "☼" else "☾",
                        tint = ink,
                        surface = panelAlt,
                        modifier = Modifier.hazeGlass(input = HazeInput.Sources(hazeState), style = glassStyle, performanceMode = HazePerformanceMode.Quality),
                        onClick = onToggleTheme
                    )
                    Box(
                        Modifier.height(42.dp).widthIn(min = 78.dp, max = 126.dp)
                            .clip(CircleShape)
                            .hazeGlass(input = HazeInput.Sources(hazeState), style = glassStyle, performanceMode = HazePerformanceMode.Quality)
                            .clickable(onClick = onDiagnostics)
                            .padding(horizontal = 13.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(Build.MODEL, color = ink, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Box {
                        CircleAction(
                            label = "···",
                            tint = ink,
                            surface = panelAlt,
                            modifier = Modifier.hazeGlass(input = HazeInput.Sources(hazeState), style = glassStyle, performanceMode = HazePerformanceMode.Quality),
                            onClick = { menuExpanded = true }
                        )
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            DropdownMenuItem(text = { Text("无线调试与 Shizuku") }, onClick = { menuExpanded = false; showShizukuPage = true })
                            DropdownMenuItem(text = { Text("设备信息检测") }, onClick = { menuExpanded = false; onDiagnostics() })
                            DropdownMenuItem(text = { Text("检查 Root 通道") }, onClick = { menuExpanded = false; onRootCheck() })
                            DropdownMenuItem(text = { Text("分享诊断报告") }, onClick = { menuExpanded = false; onShare() })
                        }
                    }
                }
            }

            AnimatedVisibility(visible = showShizukuPage, enter = fadeIn(tween(180)), exit = fadeOut(tween(140))) {
                Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("连接与授权", color = ink, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        TextButton(onClick = { showShizukuPage = false }) { Text("完成") }
                    }
                    StatusPanel(
                        title = "Shizuku 服务",
                        value = if (connected) "已连接" else "尚未连接",
                        detail = status,
                        active = connected,
                        panel = panel,
                        ink = ink,
                        muted = muted,
                        line = line,
                        onAction = onRefresh
                    )
                    SectionLabel("连接流程", muted)
                    Column(
                        Modifier.clip(RoundedCornerShape(22.dp)).background(panel).padding(horizontal = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        ActionRow("01", "打开无线调试", "前往系统开发者选项", blue, ink, muted, line, onOpenWireless)
                        DividerLine(line)
                        ActionRow("02", "配对本机设备", "输入系统显示的配对端口和配对码", blue, ink, muted, line, onPair)
                        DividerLine(line)
                        ActionRow("03", "启动内置服务", "使用无线调试连接端口启动 Shizuku", blue, ink, muted, line, onStart)
                        DividerLine(line)
                        ActionRow("04", "申请应用授权", "由你确认是否授予 GsRoot 权限", blue, ink, muted, line, onGrant)
                    }
                    Text("配对端口与连接端口不是同一个端口。GsRoot 仅连接本机 127.0.0.1，不会连接外部主机。", color = muted, fontSize = 12.sp, lineHeight = 18.sp)
                }
            }

            AnimatedVisibility(visible = !showShizukuPage, enter = fadeIn(tween(180)), exit = fadeOut(tween(120))) {
                Column(
                    Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("你好，", color = muted, fontSize = 15.sp)
                        Text("设备状态一览。", color = ink, fontSize = 25.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-.55).sp)
                        Text("${Build.MANUFACTURER} ${Build.MODEL}  ·  Android ${Build.VERSION.RELEASE}", color = muted, fontSize = 12.sp)
                    }

                    // Primary system status: quiet typography, one clear action.
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                            .background(Brush.linearGradient(if (darkTheme) listOf(Color(0xFF202A39), Color(0xFF151A24)) else listOf(Color(0xFFE8F2FF), Color(0xFFF8FBFF))))
                            .border(1.dp, if (darkTheme) Color(0xFF34445A) else Color(0xFFD7E7FA), RoundedCornerShape(28.dp))
                            .padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("ROOT 环境", color = if (darkTheme) Color(0xFFB6CBE3) else Color(0xFF57718E), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                Text(if (rootTitle.isNotBlank()) rootTitle else "等待设备检查", color = ink, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                            }
                            StateDot(active = rootTitle.contains("成功") || rootTitle.contains("完成"), tint = green)
                        }
                        Text(
                            if (rootDetail.isNotBlank()) rootDetail else "仅在确认设备型号与内核兼容后执行。Root 操作需要你明确确认。",
                            color = muted, fontSize = 13.sp, lineHeight = 19.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            MiniTag("目标设备专用", panelAlt, ink)
                            MiniTag("临时权限", panelAlt, ink)
                            MiniTag("重启后失效", panelAlt, ink)
                        }
                        Button(
                            onClick = onStartRoot,
                            enabled = !rootBusy,
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(17.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = blue, contentColor = Color.White)
                        ) {
                            Text(if (rootBusy) "正在执行…" else "开始 Root 流程", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        }
                    }

                    SectionLabel("连接与服务", muted)
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(panel)) {
                        Row(
                            Modifier.fillMaxWidth().clickable { showShizukuPage = true }.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusGlyph("S", if (connected) green else amber)
                            Column(Modifier.weight(1f).padding(start = 13.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Shizuku", color = ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                Text(if (connected) "服务在线 · 查看授权与运行身份" else "尚未连接 · 完成无线调试设置", color = muted, fontSize = 12.sp)
                            }
                            StateDot(connected, if (connected) green else amber)
                            Text("›", color = muted, fontSize = 25.sp, modifier = Modifier.padding(start = 10.dp))
                        }
                        DividerLine(line)
                        Row(
                            Modifier.fillMaxWidth().clickable(onClick = onRefresh).padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusGlyph("↻", blue)
                            Column(Modifier.weight(1f).padding(start = 13.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("刷新连接状态", color = ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                Text("重新读取 Shizuku Binder 与授权状态", color = muted, fontSize = 12.sp)
                            }
                            Text("›", color = muted, fontSize = 25.sp)
                        }
                    }

                    SectionLabel("设备工具", muted)
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(panel)) {
                        ActionRow("⌕", "设备信息检测", "读取设备型号、系统版本与内核信息", blue, ink, muted, line, onDiagnostics)
                        DividerLine(line)
                        ActionRow("✓", "检查现有 Root", "只读检查当前是否存在 su 通道", green, ink, muted, line, onRootCheck)
                        DividerLine(line)
                        ActionRow("▤", "诊断报告", "查看并分享最近一次检测结果", blue, ink, muted, line, onShare)
                    }

                    if (report.isNotBlank()) {
                        SectionLabel("最近的诊断结果", muted)
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(panel).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("检测记录", color = ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                TextButton(onClick = onShare) { Text("分享") }
                            }
                            SelectionContainer {
                                Text(report, color = muted, fontSize = 12.sp, lineHeight = 18.sp, maxLines = 10, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    Text("GSROOT  ·  0.5.6 DEV", color = muted.copy(alpha = .72f), fontSize = 10.sp, letterSpacing = 1.4.sp, modifier = Modifier.fillMaxWidth().padding(bottom = 26.dp))
                }
            }
        }
    }
}

@Composable
private fun CircleAction(label: String, tint: Color, surface: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.size(42.dp).clip(CircleShape).background(surface).border(1.dp, tint.copy(alpha = .07f), CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(label, color = tint, fontSize = if (label == "···") 20.sp else 16.sp, fontWeight = FontWeight.Medium) }
}

@Composable
private fun SectionLabel(text: String, color: Color) {
    Text(text.uppercase(), color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.1.sp)
}

@Composable
private fun DividerLine(color: Color) { HorizontalDivider(color = color, thickness = .7.dp, modifier = Modifier.padding(start = 18.dp)) }

@Composable
private fun StateDot(active: Boolean, tint: Color) {
    Box(Modifier.size(9.dp).clip(CircleShape).background(if (active) tint else tint.copy(alpha = .65f)))
}

@Composable
private fun MiniTag(text: String, bg: Color, ink: Color) {
    Text(text, Modifier.clip(CircleShape).background(bg).padding(horizontal = 9.dp, vertical = 6.dp), color = ink, fontSize = 10.sp)
}

@Composable
private fun StatusGlyph(text: String, tint: Color) {
    Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(tint.copy(alpha = .12f)), contentAlignment = Alignment.Center) {
        Text(text, color = tint, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ActionRow(
    symbol: String,
    title: String,
    detail: String,
    accent: Color,
    ink: Color,
    muted: Color,
    line: Color,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).animateContentSize().padding(horizontal = 17.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StatusGlyph(symbol, accent)
        Column(Modifier.weight(1f).padding(start = 13.dp, end = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(detail, color = muted, fontSize = 11.sp, lineHeight = 16.sp)
        }
        Text("›", color = muted, fontSize = 24.sp)
    }
}

@Composable
private fun StatusPanel(
    title: String,
    value: String,
    detail: String,
    active: Boolean,
    panel: Color,
    ink: Color,
    muted: Color,
    line: Color,
    onAction: () -> Unit
) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(panel).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            StateDot(active, if (active) Color(0xFF30B56B) else Color(0xFFE6A23C))
            Text(value, color = if (active) Color(0xFF30B56B) else muted, fontSize = 12.sp, modifier = Modifier.padding(start = 7.dp))
        }
        Text(detail, color = muted, fontSize = 12.sp, lineHeight = 18.sp)
        OutlinedButton(onClick = onAction, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) { Text("刷新状态") }
    }
}
