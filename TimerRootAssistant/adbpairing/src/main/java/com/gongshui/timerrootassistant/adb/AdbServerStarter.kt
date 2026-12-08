package com.gongshui.timerrootassistant.adb

import android.content.Context
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

/**
 * Fixed-purpose Shizuku bootstrap over the paired local ADB TLS endpoint.
 * This intentionally exposes no arbitrary shell-command parameter.
 */
class AdbServerStarter(context: Context) {
    private val appContext = context.applicationContext

    fun start(port: Int): String {
        check(android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            "Wireless debugging pairing requires Android 11 or later"
        }
        require(port in 1..65535) { "ADB port is out of range" }

        val key = AdbKey(
            PreferenceAdbKeyStore(
                appContext.getSharedPreferences("adb_pairing_keys", Context.MODE_PRIVATE)
            ),
            "TimerRoot Assistant"
        )
        val starter = File(appContext.applicationInfo.nativeLibraryDir, "libshizuku.so")
        check(starter.isFile && starter.canExecute()) {
            "Bundled Shizuku starter executable is missing or not executable"
        }
        val apkPath = appContext.applicationInfo.sourceDir
        check(apkPath.isNotBlank()) { "Installed APK path is unavailable" }

        AdbClient("127.0.0.1", port, key).use { client ->
            client.connect()

            val identity = runShell(client, "id")
            val uid = Regex("uid=([0-9]+)").find(identity)?.groupValues?.getOrNull(1)?.toIntOrNull()
            check(uid == 2000) {
                "ADB endpoint did not report UID 2000; refusing to start the server"
            }

            val fixedCommand = "${shellQuote(starter.absolutePath)} --apk=${shellQuote(apkPath)}"
            val output = runShell(client, fixedCommand)
            check(output.contains("info: shizuku_starter exit with 0")) {
                "Shizuku starter did not confirm a successful launch"
            }
            return output
        }
    }

    private fun runShell(client: AdbClient, command: String): String {
        val output = ByteArrayOutputStream()
        client.shellCommand(command) { chunk ->
            if (output.size() + chunk.size > MAX_OUTPUT_BYTES) {
                throw IOException("ADB shell output exceeded the safety limit")
            }
            output.write(chunk)
        }
        return output.toString(Charsets.UTF_8.name())
    }

    private fun shellQuote(value: String): String =
        "'" + value.replace("'", "'\\''") + "'"

    private companion object {
        const val MAX_OUTPUT_BYTES = 32 * 1024
    }
}
