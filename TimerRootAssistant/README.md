# TimerRoot Assistant 0.3.0

独立 Android 原生诊断工具。0.3.0 增加 Shizuku 手动连接引导、用户授权状态与服务 UID 核验。

## 当前功能

- 读取 Android 公开设备属性、构建指纹、安全补丁与内核版本。
- 引导用户安装并手动启动 Shizuku。
- 检查 Shizuku Binder 是否在线、本应用是否获得用户授权，以及服务 UID。
- 区分 UID 0（Root 后端）与 UID 2000（ADB Shell 后端）。
- 检查设备上已经存在的 `su -c id` 通道，最多等待 8 秒。
- 分享本地诊断报告。

## 方案 B：用户需要做什么

1. 安装 Shizuku：<https://shizuku.rikka.app/download/>
2. 在 Android 11 及以上设备打开开发者选项中的“无线调试”。
3. 在 Shizuku 中选择“通过无线调试启动”，按 Shizuku 自身界面提示完成配对码确认并启动服务。
4. 返回 TimerRoot Assistant，点击“检测 Shizuku 连接”。
5. 点击“请求本应用的 Shizuku 授权”，并在 Shizuku 弹窗中由用户明确允许。
6. 查看显示的运行 UID。

不同厂商系统的设置入口名称可能不同；如果按钮无法跳转，请在系统设置中搜索“无线调试”。

## 权限结果如何理解

- UID 2000：Shizuku 由 ADB Shell 身份启动。它比普通应用权限高，但不是 Root。
- UID 0：Shizuku 服务当前由 Root 身份运行。仍需结合 SELinux、Linux capabilities 等信息判断实际能力。
- 服务未启动：本应用不会自行启动或提权；请回到 Shizuku 按其界面操作。
- 本应用未获授权：不会调用 Shizuku 特权接口。

## 安全边界

- 不包含漏洞利用代码，不下载或执行远程二进制。
- 不执行内核写入、分区刷写、启动项修改或自动重启。
- Shizuku 授权只允许本应用使用 Shizuku API；本版本仅读取服务身份和状态，不提供任意 Shell 命令执行器。
- UID 2000 不等于 V19.1 的 UID 0 效果。Shizuku 本身不能把 ADB Shell 自动变成 Root。
- UID 0 也不自动证明完整 Linux capability、KernelSU 集成或重启持久化。

## 构建 APK

仓库根目录的 `.github/workflows/timerroot-assistant-android.yml` 会在推送此分支时自动构建 APK：

1. 打开仓库 Actions。
2. 选择 **Build TimerRoot Assistant APK**。
3. 打开对应运行记录。
4. 在 Artifacts 下载 `TimerRootAssistant-debug-apk`。
5. 解压得到 `app-debug.apk`。

该 APK 使用 Android debug 签名，仅适合测试，不是正式发行签名包。
