# 13 · GsRoot 应用内的 Root 流程（V19.1 集成）

> 记录对象：`assistant-app/0.5.0-root-flow` 分支上的 GsRoot 0.5.0-dev1。
> 该版本把 V19.1 利用链接进了应用本身，使用者不再需要 PC、Termux 或 adb 命令行。

## 1. 这一版解决了什么

0.4.x 的 GsRoot 只做三件事：配对无线调试、启动内置 Shizuku、读取设备信息并检查已有
的 root 通道。它明确不做提权，README 里也写明「不尝试 UID 0、不做利用」。

0.5.0 把已经验证过的 V19.1 利用链接了进来：应用自己完成兼容性判断、载荷部署、
profile 自检、利用执行，并把利用过程和利用成功后得到的 uid 0 shell 直接显示在应用内。

## 2. 执行通道

利用链不以应用自身身份运行，而是走应用已经配对好的无线调试通道，以 ADB Shell
（uid 2000）身份在设备上执行。这一层选择有三个理由：

1. V19.1 的利用链本来就要求 shell 域（`u:r:shell:s0`）作为起点。
2. vivo 的反 root 探针针对的是 uid 0 任务；V18/V19 已经验证过清空
   `__tracepoint_sys_exit.funcs` 之后子进程可以存活。
3. 应用不直接触碰任何分区、boot 镜像或内核对象，可回滚性由「重启」保证。

为此新增了 `AdbShellSession`：在已配对的本地 ADB TLS 端点上开一条 `shell:` 长连接。
选 `shell:` 而不是 `shell,v2,raw:` 是因为前者会在设备侧分配 pty，远端程序两侧都是
真终端——V19.1 的子进程只有在 stdin/stdout 是 tty 时才会保留交互式 shell。

## 3. 应用内流程

| 步骤 | 动作 | 失败时的行为 |
| --- | --- | --- |
| 1 身份门禁 | 读取 `uname -r`、`ro.product.model`、`ro.product.device`、构建指纹、`id -u` | 机型或内核不匹配时立即停止，此时尚未向设备写入任何东西 |
| 2 载荷部署 | 把 APK assets 里的二进制、kernel profile、引导脚本推到 `/data/local/tmp` | 推送分块进行，base64 按 76 字节折行（pty 行规程上限），设备端再校验 md5 |
| 3 profile 自检 | `timer_vivo19 ... target` 与 `... selfcheck`（均为只读） | 自检不通过则不执行利用 |
| 4 利用 | `timer_vivo19 --conf timer.conf --protocol 3 shell`，独占一条 ADB 流 | 失败时抓取设备端 `timer_last.log` 尾部并写进诊断报告 |
| 5 Root 会话 | 利用成功后，应用内终端接管该流，成为 uid 0 的交互式 shell | 另有引导脚本建立 `/data/local/tmp/rootsh` 通道，会话关闭后仍可下发 root 命令 |

第 1 步的门禁条件写在 `RootPayload` 里：内核必须是
`6.1.172-android14-11-maybe-dirty`（或它的 `-4k` 变体），机型必须命中
`iPA2453` / `DPD2345` / `iQOO Pad2` 之一。

## 4. 载荷与完整性

| 文件 | 来源 | 校验 |
| --- | --- | --- |
| `assets/payload/timer_vivo19` | `TimerRoot-vivo` 的 `ipa2453/timer_vivo19`，即 V19.1 | md5 `14cad18d7895ffc2cbf35c9b262288b9`；CI 在 APK 内复核一次，应用在设备端再复核一次 |
| `assets/payload/timer.conf` | 同上，`ipa2453/timer.conf` | md5 `253d615fb2b1b48b5359441663fe6cc4`；conf 自带 `release` 校验，内核不匹配时二进制自己拒绝加载 |
| `assets/payload/gsroot_bootstrap.sh` | 本轮新增 | 打印 root 证明并建立持久 root 命令通道 |

选择 V19.1 而不是 V20–V26 的理由与档案一致：V19.1 是唯一有实机成功记录的版本，
V20–V26 的完整 capability 路线尚无可复核证据。应用不打包未验证的样本。

## 5. 证据等级

| 项目 | 等级 | 说明 |
| --- | --- | --- |
| 应用编译与 APK 内容 | E0 | CI 断言了版本号、native 库、关键类与载荷 md5 |
| 流程逻辑与门禁条件 | E1 | 静态审阅：`RootController`、`RemoteShell`、`AdbShellSession` |
| 端到端真机提权 | 未验证 | 本轮没有 iQOO Pad 2 实机参与；应用尚未在真机上跑完整条链 |
| 利用链本身 | 来源仓库报告 | V19.1 的实机成功记录见 `TimerRoot-vivo` 的 `ipa2453/V19.md` |

CI 成功只证明编译与打包，不证明 vivo 机型上的配对、利用与终端链路可用。

## 6. 已知限制

- 成功结果是**内存态的临时 root**：uid 0、cap 集只有 bounding set、SELinux 域仍是
  `u:r:shell:s0`（permissive）。完整 capability、KernelSU 集成与重启持久化都不在
  0.5.0 的范围内。
- 利用链会把 SELinux 切到 permissive 并停用 vivo 的反 root 探针，两者都要重启才恢复。
- 利用失败且内核仍持有失效 timer 节点时，必须重启设备；应用会提示并提供「重启设备」。
- 无线调试端口在设备重启后会变化，应用保存的端口会失效，需要重新读取并重新配对。
- 目前的 CI 产物是 debug APK，尚未使用发布密钥签名；对外分发前需要走签名流程。

## 7. 代码位置

| 文件 | 作用 |
| --- | --- |
| `TimerRootAssistant/adbpairing/.../adb/AdbShellSession.kt` | ADB `shell:` 长连接（鉴权、TLS、读写 stdin/stdout） |
| `TimerRootAssistant/app/.../root/RootPayload.kt` | 载荷清单、目标机型与内核常量 |
| `TimerRootAssistant/app/.../root/RemoteShell.kt` | 带标记的远端命令执行（绕开 pty 回显与提示符） |
| `TimerRootAssistant/app/.../root/RootController.kt` | 流程编排与状态机 |
| `TimerRootAssistant/app/.../root/RootTerminalScreen.kt` | 应用内 Root 终端 |
