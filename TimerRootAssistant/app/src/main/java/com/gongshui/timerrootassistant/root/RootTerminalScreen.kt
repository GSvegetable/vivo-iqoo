package com.gongshui.timerrootassistant.root

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun RootTerminalScreen(
    controller: RootController,
    onBack: () -> Unit,
    onShareReport: () -> Unit,
) {
    val listState = rememberLazyListState()
    val lines = remember(controller.terminalText) { controller.terminalText.lines() }
    var input by remember { mutableStateOf("") }
    var pendingShellInput by remember { mutableStateOf<String?>(null) }
    var showCommandDialog by remember { mutableStateOf(false) }
    var pendingRootCommand by remember { mutableStateOf<String?>(null) }
    var rootCommandResult by remember { mutableStateOf<String?>(null) }
    var showRebootConfirm by remember { mutableStateOf(false) }
    val ready = controller.rootReady
    val ink = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val panel = MaterialTheme.colorScheme.surface
    val line = MaterialTheme.colorScheme.outlineVariant

    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) listState.animateScrollToItem(lines.size - 1)
    }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 8.dp)) { Text("‹ 返回") }
            Column(Modifier.weight(1f).padding(start = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Root 终端", color = ink, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                Text("实时会话", color = muted, fontSize = 11.sp, letterSpacing = .4.sp)
            }
            TextButton(onClick = onShareReport, modifier = Modifier.heightIn(min = 48.dp)) { Text("分享报告") }
        }

        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(panel)
                .border(1.dp, line.copy(alpha = .55f), RoundedCornerShape(22.dp)).padding(17.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(controller.phaseTitle, color = ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Box(Modifier.size(8.dp).clip(CircleShape).background(if (ready) Color(0xFF30B56B) else Color(0xFFE3A13C)))
                Text(if (ready) "运行中" else "准备中", color = muted, fontSize = 11.sp, modifier = Modifier.padding(start = 7.dp))
            }
            Text(controller.phaseDetail, color = muted, fontSize = 12.sp, lineHeight = 18.sp)
            if (controller.needsReboot) {
                Text("检测到失效节点。请重启设备后再尝试，不要连续重复执行。", color = MaterialTheme.colorScheme.error, fontSize = 12.sp, lineHeight = 18.sp)
            }
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("会话输出", color = ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text("${lines.size} 行", color = muted, fontSize = 11.sp)
        }
        Box(
            Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF090D13)).border(1.dp, Color(0xFF202A36), RoundedCornerShape(20.dp))
        ) {
            if (lines.isEmpty()) {
                Text("等待终端输出…", Modifier.align(Alignment.Center), color = Color(0xFF718096), fontSize = 12.sp, fontFamily = FontFamily.Monospace)
            }
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 13.dp)) {
                items(lines) { entry ->
                    SelectionContainer {
                        Text(entry, color = Color(0xFFD6E2F0), fontSize = 11.sp, lineHeight = 16.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text(if (ready) "输入 Root 命令" else "Root Shell 就绪后可输入") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            )
            Button(
                onClick = {
                    val command = input.trim()
                    if (command.isNotBlank() && ready) {
                        pendingShellInput = command
                    }
                },
                enabled = input.isNotBlank() && ready,
                modifier = Modifier.height(54.dp),
                shape = RoundedCornerShape(16.dp)
            ) { Text("发送") }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { showCommandDialog = true }, modifier = Modifier.weight(1f).heightIn(min = 48.dp), shape = RoundedCornerShape(14.dp)) { Text("Root 命令通道") }
            OutlinedButton(onClick = { showRebootConfirm = true }, modifier = Modifier.weight(1f).heightIn(min = 48.dp), shape = RoundedCornerShape(14.dp)) { Text("重启设备") }
            OutlinedButton(onClick = { controller.stopSession() }, modifier = Modifier.weight(1f).heightIn(min = 48.dp), shape = RoundedCornerShape(14.dp)) { Text("结束") }
        }
        Text("命令会直接作用于当前设备。执行前请确认命令内容。", color = muted, fontSize = 10.sp, modifier = Modifier.fillMaxWidth().padding(bottom = 5.dp))
    }

    if (pendingShellInput != null) {
        val commandToSend = pendingShellInput.orEmpty()
        AlertDialog(
            onDismissRequest = { pendingShellInput = null },
            title = { Text("确认发送到 Root Shell？") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("这条命令将发送到当前设备的 uid 0 Shell 并立即执行。请检查命令内容及其影响。")
                    SelectionContainer {
                        Text(commandToSend, color = ink, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    controller.sendInput(commandToSend)
                    input = ""
                    pendingShellInput = null
                }) { Text("确认发送", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingShellInput = null }) { Text("取消") }
            }
        )
    }

    if (pendingRootCommand != null) {
        val commandToRun = pendingRootCommand.orEmpty()
        AlertDialog(
            onDismissRequest = { pendingRootCommand = null },
            title = { Text("确认执行 Root 命令？") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("以下内容将通过 Root 通道直接作用于当前设备。请确认命令来源、目标路径和参数；错误命令可能造成数据丢失或系统异常。")
                    SelectionContainer {
                        Text(
                            commandToRun,
                            color = ink,
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingRootCommand = null
                    rootCommandResult = "执行中…"
                    controller.runRootCommand(commandToRun) { output ->
                        rootCommandResult = output
                    }
                }) { Text("确认执行", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRootCommand = null }) { Text("取消") }
            }
        )
    }

    if (rootCommandResult != null) {
        AlertDialog(
            onDismissRequest = { rootCommandResult = null },
            title = { Text("Root 命令结果") },
            text = {
                SelectionContainer {
                    Text(
                        rootCommandResult.orEmpty().takeLast(4000),
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { rootCommandResult = null }) { Text("关闭") }
            }
        )
    }

    if (showRebootConfirm) {
        AlertDialog(
            onDismissRequest = { showRebootConfirm = false },
            title = { Text("确认重启设备？") },
            text = { Text("设备将立即重启。请先保存其他应用中的工作，并确认当前没有正在进行的重要操作。") },
            confirmButton = {
                TextButton(onClick = {
                    showRebootConfirm = false
                    controller.rebootDevice()
                }) { Text("确认重启", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showRebootConfirm = false }) { Text("取消") }
            }
        )
    }

    if (showCommandDialog) {
        var command by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCommandDialog = false },
            title = { Text("Root 命令通道") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("该通道由 Root 侧脚本维持，会话关闭后仍可使用，直到设备重启。", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = command, onValueChange = { command = it }, label = { Text("命令") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (command.isNotBlank()) {
                        pendingRootCommand = command.trim()
                        showCommandDialog = false
                    }
                }) { Text("执行") }
            },
            dismissButton = { TextButton(onClick = { showCommandDialog = false }) { Text("关闭") } }
        )
    }
}
