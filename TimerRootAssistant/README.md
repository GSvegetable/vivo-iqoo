# GsRoot 0.5.0-dev1

GsRoot 把已经验证过的 V19.1 内核利用链接进了一个 Android 应用：使用者只需要在
应用里完成无线调试配对，然后点一次按钮，就能看到利用过程，并在成功后直接使用
应用内的 uid 0 终端。不需要 PC、Termux 或 adb 命令行。

## 已实现

- **内置 Shizuku**：Shizuku Server、Starter、API 与 Provider 源码打包进同一个 APK，
  包名与权限身份改为 GsRoot，授权界面由本应用自己呈现。
- **无线调试配对**：使用固定版本的 ADB pairing 客户端与原生 SPAKE2/BoringSSL 实现，
  只连接 127.0.0.1，密钥加密后存在应用私有目录并由 Android Keystore 保护。
- **应用内 Root 流程**（0.5.0 新增）：
  1. 身份门禁——机型、内核版本、SDK 与 shell uid 全部匹配后才继续，此时尚未写入设备；
  2. 载荷部署——APK 内置的 `timer_vivo19`（V19.1）、kernel profile 与引导脚本被推到
     `/data/local/tmp`，二进制在设备端再次做 md5 校验；
  3. profile 只读自检——`target` 与 `selfcheck` 通过后才执行利用；
  4. 利用执行——独占一条 ADB `shell:` 流，应用内终端显示真实输出；
  5. Root 会话——利用成功后终端即 uid 0 的交互式 shell，另有一条持久 root 命令通道。
- **诊断报告**：设备身份、自检输出、载荷校验、设备端日志尾部与终端输出可一键分享。

## 适用范围与限制

- 利用链**只适配** vivo iQOO Pad 2（iPA2453 / DPD2345，内核
  `6.1.172-android14-11-maybe-dirty`）。其它机型会被门禁直接拒绝。
- 成功结果是**内存态的临时 root**：uid 0，但 capability 只有 bounding set，SELinux 域
  仍是 `u:r:shell:s0`（permissive）。完整 capability、KernelSU 集成与重启持久化都不在
  本版范围内，重启即失效。
- 利用会把 SELinux 切到 permissive 并停用 vivo 的反 root 探针，重启后恢复。
- 如果内核没有抢到页，利用会失败并留下失效节点，必须重启设备；不要连续重复执行。
- 无线调试端口在设备重启后会变化，需要重新读取并重新配对。
- 目前只产出 debug APK，尚未使用发布密钥签名。
- **本轮没有真机端到端验证**：CI 只证明编译与打包内容，不证明 vivo 机型上的配对、
  利用与终端链路可用。

## 固定版本来源

- Shizuku: `b844bc491f1790c72328e1a8e5b2349f8978f0ea`
- Shizuku-API: `a27f6e4151ba7b39965ca47edb2bf0aeed7102e5`
- 利用载荷: `GSvegetable/TimerRoot-vivo` 的 `ipa2453/timer_vivo19`（V19.1）

分发时请保留上游 Apache-2.0 许可与声明，以及 API 子模块的许可。
