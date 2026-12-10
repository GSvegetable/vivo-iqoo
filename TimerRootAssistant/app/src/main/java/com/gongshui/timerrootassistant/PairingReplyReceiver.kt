package com.gongshui.timerrootassistant

import android.app.BroadcastReceiver
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.app.RemoteInput
import com.gongshui.timerrootassistant.adb.AdbKey
import com.gongshui.timerrootassistant.adb.AdbPairingClient
import com.gongshui.timerrootassistant.adb.PreferenceAdbKeyStore

class PairingReplyReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val port = intent.getIntExtra(EXTRA_PORT, -1)
        val code = RemoteInput.getResultsFromIntent(intent)
            ?.getCharSequence(EXTRA_CODE)
            ?.toString()
            ?.trim()
        val pending = goAsync()
        Thread {
            val result = runCatching {
                require(port in 1..65535) { "配对端口无效" }
                require(code?.matches(Regex("[0-9]{6}")) == true) { "请输入 6 位数字配对码" }
                val keyStore = PreferenceAdbKeyStore(
                    context.getSharedPreferences("adb_pairing_keys", Context.MODE_PRIVATE)
                )
                val key = AdbKey(keyStore, "GsRoot")
                AdbPairingClient("127.0.0.1", port, code!!, key).use { client ->
                    check(client.start()) { "ADB pairing protocol did not complete" }
                }
            }
            val message = if (result.isSuccess) {
                "无线调试配对成功。下一步还需要使用无线调试主页面的连接端口启动 Shizuku。"
            } else {
                val error = result.exceptionOrNull()
                when (error) {
                    is com.gongshui.timerrootassistant.adb.AdbInvalidPairingCodeException -> "配对码不正确，请重新打开系统配对页面后再试。"
                    is java.net.ConnectException -> "无法连接本机配对端口，请确认系统配对窗口仍打开。"
                    is java.net.SocketTimeoutException -> "配对超时，请确认系统配对窗口仍在等待。"
                    else -> "配对失败：${error?.message ?: error?.javaClass?.simpleName ?: "未知错误"}"
                }
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channelId = "gsroot_pairing"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                manager.createNotificationChannel(
                    NotificationChannel(channelId, "GsRoot 无线调试配对", NotificationManager.IMPORTANCE_DEFAULT)
                )
            }
            val notification = Notification.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
                .setContentTitle(if (result.isSuccess) "GsRoot 配对完成" else "GsRoot 配对结果")
                .setContentText(message)
                .setStyle(Notification.BigTextStyle().bigText(message))
                .setAutoCancel(true)
                .build()
            manager.notify(NOTIFICATION_ID, notification)
            pending.finish()
        }.start()
    }

    companion object {
        const val ACTION_REPLY = "com.gongshui.timerrootassistant.action.PAIRING_REPLY"
        const val EXTRA_PORT = "pairing_port"
        const val EXTRA_CODE = "pairing_code"
        const val NOTIFICATION_ID = 5206
        const val CHANNEL_ID = "gsroot_pairing"
    }
}
