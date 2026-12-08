# TimerRoot Assistant 0.4.0-dev1

独立 Android 原生诊断工具。当前为开发预览版，不是可供普通用户使用的完整 Shizuku 单 APK 发行版。

## 已完成

- 读取 Android 公开设备属性、构建指纹、安全补丁与内核版本。
- 将固定版本的 Shizuku Server、Starter、API 与 Provider 源码模块纳入同一个 APK。
- 将 Server / Provider 的管理器包名和权限标识适配为 TimerRoot Assistant 自己的 applicationId 与权限名。
- 增加由 TimerRoot Assistant 自己显示的明确授权确认界面，支持始终允许、仅本次允许和拒绝。
- 检查 Binder 在线状态、授权状态与服务 UID；区分 UID 0（Root）和 UID 2000（ADB Shell）。
- 只读检查设备上已经存在的 `su -c id` 通道，最多等待 8 秒。
- 分享本地诊断报告。

## 尚未完成（重要）

- 内置无线调试 ADB 配对流程尚未接入。
- APK 尚未包含 `libadb.so`，因此不能在应用内完成无线调试配对。
- 安全的 Server 启动入口尚未接入；APK 当前不能自行启动内置 Server。
- 因此，当前开发版不能宣称已实现“无需外部 Shizuku Manager 即可完整启动服务”的最终目标。

界面不再引导安装外部 Shizuku Manager，也不会把尚未接通的配对/启动能力伪装成已完成。

## 权限结果如何理解

- UID 2000：Shizuku 由 ADB Shell 身份启动。它比普通应用权限高，但不是 Root。
- UID 0：Shizuku 服务当前由 Root 身份运行。仍需结合 SELinux、Linux capabilities 等信息判断实际能力。
- 服务未启动：当前开发版不会自动启动或提权。
- 本应用未获授权：不会调用 Shizuku 特权接口。

## 安全边界

- 不包含漏洞利用代码，不下载或执行远程二进制。
- 不执行内核写入、分区刷写、启动项修改或自动重启。
- 不包含任意 Shell 命令执行器。
- 现有 Root 检查仅运行只读的 `su -c id`；不会尝试获取 Root。
- UID 2000 不等于 V19.1 的 UID 0 效果。Shizuku 本身不能把 ADB Shell 自动变成 Root。
- UID 0 也不自动证明完整 Linux capability、KernelSU 集成或重启持久化。

## 上游源码与许可

Shizuku 上游源码以固定 Git commit 纳入 `third_party/Shizuku`，其 API 仓库由上游 Git submodule 固定到对应 gitlink revision。源码修改通过 `TimerRootAssistant/scripts/apply-shizuku-identity.sh` 在构建时应用。分发时必须保留并遵守上游 Apache-2.0 与 API 子仓库 MIT 许可及相关 NOTICE；不得把 TimerRoot Assistant 冒充为 Shizuku 官方应用。

## 构建 APK

仓库根目录的 `.github/workflows/timerroot-assistant-android.yml` 会在推送此分支时自动构建 APK：

1. 打开仓库 Actions。
2. 选择 **Build TimerRoot Assistant APK**。
3. 打开对应运行记录。
4. 在 Artifacts 下载 `TimerRootAssistant-debug-apk`。
5. 解压得到 `app-debug.apk`。

该 APK 使用 Android debug 签名，仅适合测试，不是正式发行签名包。当前未完成真机安装和运行验证。
