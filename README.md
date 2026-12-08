# vivo / iQOO Android 内核适配研究档案

本仓库用于归档 Android 内核适配研究、设备差异分析、源码谱系、实验记录及验证证据。当前重点设备为 vivo iQOO Pad 2（iPA2453 / DPD2345），研究主题包括 CVE-2026-98260 相关 TimerRoot 适配与设备端验证。

| 项目 | 当前记录 |
|---|---|
| 研究状态 | 研究与验证阶段 |
| 目标设备 | vivo iQOO Pad 2（iPA2453 / DPD2345） |
| 历史环境记录 | OriginOS 16.2.11.5.W10、Android 16、SDK 36、内核 6.1.172-android14-11-maybe-dirty |
| 基础权限路线 | 来源仓库报告 V19.1 曾取得临时 UID 0 shell |
| 完整 capability 路线 | V20–V26，尚无可复核的成功证据 |
| 最新来源版本 | TimerRoot-vivo V26（2026-12-08） |

上述设备环境来自历史档案，不代表当前连接设备的实时状态。每轮实验均须重新记录设备型号、系统构建指纹、Android 版本、SDK、内核完整版本及样本哈希。

## 1. 项目状态

截至 2026-12-08，配套开发仓库 `GSvegetable/TimerRoot-vivo` 的 main 分支已更新至 V26。来源仓库提交记录将 V19.1 标记为在目标设备取得临时 UID 0 shell 的验证版本；V20–V26 则属于后续完整 capability 实验路线。

本仓库尚未收录 V19.1 对应轮次的完整原始设备日志、设备构建指纹及样本哈希证据包，因此该结果在本档案中的证据等级为“来源仓库报告已验证”，尚未完成独立复核。V26 是当前最新开发版本，但本次同步未发现可复核的 V26 真机成功记录。

项目状态统一表述为：

> **研究与验证阶段。来源仓库报告 V19.1 已取得临时 UID 0 shell；V20–V26 完整 capability 路线尚未验证。**

必须区分以下概念：临时 UID 0 shell、完整 Linux capability、KernelSU 等管理器集成、其他应用获得 Root 权限，以及设备重启后的权限持久化。任一项均不能由另一项自动推定。

## 2. 研究范围

主要研究内容：

- 分析 CVE-2026-98260 相关内核路径及 Android 环境适配条件。
- 比较 vivo / iQOO 厂商内核与通用 Android GKI 及其他设备内核的差异。
- 建立固件、内核符号、BTF、结构布局、分配器信息和设备配置之间的可追溯关系。
- 维护不同源码路线、诊断版本、二进制样本与设备测试记录之间的对应关系。
- 评估临时权限获取路线及后续管理器集成的可行性。

当前资料不支持将本项目描述为稳定、持久化 Root 方案。源码存在、编译成功、静态检查通过、捕获内核事件或观察到凭据字段变化，均不能单独作为 Root 成功证据。

## 3. 设备环境记录

| 项目 | 历史档案值 |
|---|---|
| 设备 | vivo iQOO Pad 2 |
| 设备代号 | iPA2453 / DPD2345 |
| 系统版本 | OriginOS 16.2.11.5.W10 |
| Android 版本 | Android 16 |
| SDK | 36 |
| 内核版本 | 6.1.172-android14-11-maybe-dirty |
| 研究对象 | CVE-2026-98260 / POSIX CPU timer 相关内核路径 |

以上参数仅用于标识历史研究环境。仅凭内核主版本或相似的 release 字符串，不能证明设备配置与样本兼容。

## 4. 版本与源码路线

本仓库保存的历史资料并非一条连续、完整的正式发行序列。版本编号必须以源码快照、提交 SHA、二进制 SHA-256、构建信息及测试记录为依据，不得仅根据文件名或提交时间推断继承关系。

### 4.1 历史多设备源码

`src/snapshots/timer_vivo-multidevice-port.c` 是多设备移植研究快照，包含 Pixel 目标声明、vivo 适配痕迹及 Samsung 专用分支。该文件不应被视为 iPA2453 专用源码的正式旧版本。

### 4.2 iPA2453 早期研究记录

早期 v1–v5 资料涉及设备参数核对、trace 观测、cred 分配记录识别及凭据字段诊断。现有档案未建立所有源码、二进制、构建参数与设备日志之间的一一对应关系。相关结果应按历史记录处理，不得继承为后续版本的验证结论。

### 4.3 当前 iPA2453 候选资料

`src/ipa2453/timer_ipa2453.c`、根目录二进制、设备 profile、主机端与设备端脚本，以及 `tests/host/test_credlayout.c` 构成当前 iPA2453 适配候选资料组。该资料组尚缺完整的可复现构建记录和设备验证证据。

### 4.4 TimerRoot-vivo V12–V26

V12–V26 的连续开发记录位于独立仓库 [GSvegetable/TimerRoot-vivo](https://github.com/GSvegetable/TimerRoot-vivo)。V19.1 是来源仓库报告的临时 UID 0 shell 验证回退点；V20–V26 属于完整 capability 后续实验路线。详细版本关系、来源提交及验证边界见 [docs/12-timerroot-v12-v26-sync.md](docs/12-timerroot-v12-v26-sync.md)。

## 5. 仓库结构

```text
vivo-iqoo/
├── README.md
├── docs/
│   ├── 00-project-map.md
│   ├── 01-source-lineage.md
│   ├── 02-device-evidence.md
│   ├── 03-profile-review.md
│   ├── 04-artifact-catalog.md
│   ├── 05-session-timeline.md
│   ├── 06-validation-gaps.md
│   ├── 07-screenshot-session-analysis.md
│   ├── 08-iqoo-pad2-timerroot-followup.md
│   ├── 09-ipa2453-port-handover.md
│   ├── 10-timerroot-distribution-sync.md
│   ├── 11-root-drop-integration-review.md
│   └── 12-timerroot-v12-v26-sync.md
├── src/
│   ├── ipa2453/
│   └── snapshots/
├── tests/host/
├── profiles/experimental/iPA2453/
├── artifacts/binaries/unmapped/
├── research/raw-notes/
└── 设备端候选源码、配置、脚本及二进制
```

## 6. 证据分级

| 等级 | 类型 | 证明范围 |
|---|---|---|
| E0 | 档案事实 | 文件、提交、哈希及其内容存在 |
| E1 | 静态审阅 | 源码、配置或脚本中存在特定逻辑或假设 |
| E2 | 离线模型测试 | 指定模型及断言在测试环境中成立 |
| E3 | 设备观测 | 具备设备身份、版本、时间和完整原始日志的单轮测试 |
| E4 | 重复验证 | 相同条件下多轮独立测试结果一致 |
| E5 | 完整权限验证 | 同一轮测试中完成身份、能力、SELinux、进程状态及实际权限核验 |

当前仓库的源码和脚本主要属于 E0/E1，主机端布局测试属于 E2。历史对话和截图转述不能自动提升为 E3。现有资料不足以支持本仓库独立确认 E5。

## 7. 主要验证缺口

- 缺少完整构建命令、工具链版本及可复现构建结果。
- 缺少源码提交、编译参数、二进制哈希之间的完整映射。
- 部分 profile 参数尚缺对应设备构建和原始来源证据。
- 缺少 V19.1 完整设备日志、设备指纹及样本哈希证据包。
- V20–V26 缺少可复核的完整 capability 成功记录。
- 来源仓库 README 与 V26 说明中的 BTF / cred 布局数据存在差异，尚待同一设备构建证据核对。
- 历史二进制样本尚未全部完成来源映射与审计。

详见 [docs/06-validation-gaps.md](docs/06-validation-gaps.md)。

## 8. 资料维护原则

1. 区分来源仓库陈述、历史对话转述、原始设备观测和独立复核结论。
2. 不将不同版本、不同轮次的日志合并为同一次测试。
3. 不将 UID 字段变化、模型测试通过或程序输出中的成功标记单独认定为 Root 成功。
4. 每轮设备测试均应关联设备指纹、内核版本、源码提交、二进制哈希、配置版本及完整原始日志。
5. 本仓库仅维护研究档案、来源索引和证据状态；配套仓库中的二进制、脚本及设备运行文件不在本次同步范围内。
