package com.gongshui.timerrootassistant.root

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The live root terminal.
 *
 * Everything below the input field is the real output of the exploit process
 * running on the device as the ADB shell user.  When the exploit lands, the
 * terminal turns into an interactive uid 0 shell.
 */
@Composable
fun RootTerminalScreen(
    controller: RootController,
    onBack: () -> Unit,
    onShareReport: () -> Unit,
) {
    val listState = rememberLazyListState()
    val lines = remember(controller.terminalText) { controller.terminalText.lines() }
    var input by remember { mutableStateOf("") }
    var showCommandDialog by remember { mutableStateOf(false) }

    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) {
            listState.animateScrollToItem(lines.size - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextButton(onClick = onBack) { Text("返回") }
            Text(
                "GsRoot · Root 终端",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onShareReport) { Text("报告") }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = if (controller.rootReady) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
            ),
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(controller.phaseTitle, style = MaterialTheme.typography.titleSmall)
                Text(
                    controller.phaseDetail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (controller.needsReboot) {
                    Text(
                        "内核仍持有失效节点，请重启设备后再试。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFF0B0F14), RoundedCornerShape(12.dp)),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
            ) {
                items(lines) { line ->
                    Text(
                        line,
                        color = Color(0xFFD6E2F0),
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                label = { Text("root 命令") },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            )
            Button(
                onClick = {
                    val text = input
                    if (text.isNotBlank()) {
                        controller.sendInput(text)
                        input = ""
                    }
                },
            ) { Text("发送") }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = { showCommandDialog = true },
                modifier = Modifier.weight(1f),
            ) { Text("Root 命令通道") }
            OutlinedButton(
                onClick = { controller.rebootDevice() },
                modifier = Modifier.weight(1f),
            ) { Text("重启设备") }
            OutlinedButton(
                onClick = { controller.stopSession() },
                modifier = Modifier.weight(1f),
            ) { Text("结束会话") }
        }
    }

    if (showCommandDialog) {
        var command by remember { mutableStateOf("") }
        var result by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showCommandDialog = false },
            title = { Text("Root 命令通道") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "该通道由 root 侧脚本维持，会话关闭后仍可使用（直到设备重启）。",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = command,
                        onValueChange = { command = it },
                        label = { Text("命令") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    val output = result
                    if (output != null) {
                        Text(
                            output.takeLast(2000),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.heightIn(max = 220.dp),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (command.isNotBlank()) {
                            result = "执行中…"
                            controller.runRootCommand(command) { text -> result = text }
                        }
                    },
                ) { Text("执行") }
            },
            dismissButton = {
                TextButton(onClick = { showCommandDialog = false }) { Text("关闭") }
            },
        )
    }
}
