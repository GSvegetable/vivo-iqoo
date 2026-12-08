package com.gongshui.timerrootassistant

import android.app.Activity
import android.app.AlertDialog
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuApiConstants

/**
 * Explicit, user-mediated confirmation UI for Shizuku client permission requests.
 * The activity is protected by INTERACT_ACROSS_USERS_FULL so ordinary apps cannot
 * launch the manager flow themselves.
 */
class PermissionRequestActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val uid = intent.getIntExtra("uid", -1)
        val pid = intent.getIntExtra("pid", -1)
        val requestCode = intent.getIntExtra("requestCode", -1)
        @Suppress("DEPRECATION")
        val applicationInfo = if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra("applicationInfo", ApplicationInfo::class.java)
        } else {
            intent.getParcelableExtra("applicationInfo")
        }

        if (uid < 0 || pid < 0 || requestCode < 0 || applicationInfo == null) {
            finish()
            return
        }

        if (!Shizuku.pingBinder()) {
            finish()
            return
        }

        val canGrantRuntimePermissions = try {
            Shizuku.checkRemotePermission("android.permission.GRANT_RUNTIME_PERMISSIONS") ==
                PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            false
        }

        if (!canGrantRuntimePermissions) {
            AlertDialog.Builder(this)
                .setTitle("无法完成授权")
                .setMessage("当前 Shizuku 后端没有授予运行时权限的系统能力。本次请求将被拒绝，不会尝试绕过系统限制。")
                .setCancelable(false)
                .setPositiveButton("知道了") { _, _ -> reply(uid, pid, requestCode, false, true) }
                .show()
            return
        }

        val appLabel = try {
            applicationInfo.loadLabel(packageManager).toString()
        } catch (_: Throwable) {
            applicationInfo.packageName
        }

        AlertDialog.Builder(this)
            .setTitle("Shizuku 权限请求")
            .setMessage("$appLabel 请求使用 Shizuku 服务。\n\n包名：${applicationInfo.packageName}\nUID：$uid\nPID：$pid\n\n只有在你确认信任该应用时才允许。")
            .setCancelable(false)
            .setPositiveButton("始终允许") { _, _ ->
                reply(uid, pid, requestCode, true, false)
            }
            .setNeutralButton("仅本次允许") { _, _ ->
                reply(uid, pid, requestCode, true, true)
            }
            .setNegativeButton("拒绝") { _, _ ->
                reply(uid, pid, requestCode, false, true)
            }
            .show()
    }

    private fun reply(uid: Int, pid: Int, requestCode: Int, allowed: Boolean, oneTime: Boolean) {
        val data = Bundle().apply {
            putBoolean(ShizukuApiConstants.REQUEST_PERMISSION_REPLY_ALLOWED, allowed)
            putBoolean(ShizukuApiConstants.REQUEST_PERMISSION_REPLY_IS_ONETIME, oneTime)
        }
        try {
            Shizuku.dispatchPermissionConfirmationResult(uid, pid, requestCode, data)
        } catch (_: Throwable) {
            // Fail closed: do not perform any privileged action if the reply cannot be sent.
        } finally {
            finish()
        }
    }
}
