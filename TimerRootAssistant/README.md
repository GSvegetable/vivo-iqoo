# TimerRoot Assistant 0.2.0

独立 Android 原生诊断工具，当前提供设备信息采集、目标型号线索提示、现有 Root 状态检查和诊断报告分享。

## 当前功能
- 读取 Android 设备公开属性、构建指纹、安全补丁与内核版本。
- 检查现有 `su -c id` 是否能返回 UID 0，最多等待 8 秒。
- 分享本地诊断报告。
- 不包含漏洞利用代码，不下载或执行远程二进制，不修改系统。

## 构建 APK
仓库根目录的 `.github/workflows/timerroot-assistant-android.yml` 会在推送此分支时自动构建 APK：
1. 打开仓库 Actions。
2. 选择 **Build TimerRoot Assistant APK**。
3. 打开对应运行记录。
4. 在 Artifacts 下载 `TimerRootAssistant-debug-apk`。
5. 解压得到 `app-debug.apk`。

该 APK 使用 Android debug 签名，仅适合测试，不是正式发行签名包。

## 重要说明
“su 返回 UID 0”仅说明当前调用获得 UID 0；不能单独证明完整 Linux capability、KernelSU 集成或重启持久化。设备适配结论需要结合真机日志、完整构建指纹和内核信息核验。
