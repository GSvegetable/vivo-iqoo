# vivo / iQOO Android 内核适配研究档案

本仓库用于归档 Android 内核适配研究、设备差异分析、源码谱系、实验记录及验证证据。研究主题为 vivo iQOO Pad 2（iPA2453）上的 CVE-2026-98260 相关适配与设备端验证。

> **公开范围声明**：本仓库是公开版，只保留研究档案、方法论与证据管理。设备适配源码、二进制、profile、运行脚本以及设备专属参数**不在公开版内**，集中保存在配套的私有分发仓库。公开范围、移出清单与处理方式见 [docs/13-public-scope.md](docs/13-public-scope.md)。

| 项目 | 当前记录 |
|---|---|
| 研究状态 | 研究与验证阶段 |
| 目标设备 | vivo iQOO Pad 2（iPA2453） |
| 历史环境记录 | Android 16 / SDK 36 / 内核 6.1.172-android14-11 线（精确构建标识不在公开版保留） |
| 基础权限路线 | 来源仓库报告 V19.1 曾取得临时 UID 0 shell |
| 完整 capability 路线 | V20–V26，尚无可复核的成功证据 |
| 最新来源版本 | V26（2026-12-08） |

上述设备环境来自历史档案，不代表当前连接设备的实时状态。每轮实验均须重新记录设备型号、系统构建指纹、Android 版本、SDK、内核完整版本及样本哈希。

## 1. 公开版包含什么

| 内容 | 位置 |
|---|---|
| 项目定位与资料分层 | [docs/00-project-map.md](docs/00-project-map.md) |
| 源码来源与版本谱系 | [docs/01-source-lineage.md](docs/01-source-lineage.md) |
| 设备与内核证据边界 | [docs/02-device-evidence.md](docs/02-device-evidence.md) |
| 配置审阅结论 | [docs/03-profile-review.md](docs/03-profile-review.md) |
| 样本与资料目录说明 | [docs/04-artifact-catalog.md](docs/04-artifact-catalog.md) |
| 研究时间线与阶段结论 | [docs/05-session-timeline.md](docs/05-session-timeline.md) |
| 验证缺口与证据要求 | [docs/06-validation-gaps.md](docs/06-validation-gaps.md) |
| 研究截图的文字归档 | [docs/07-screenshot-session-analysis.md](docs/07-screenshot-session-analysis.md) |
| 后续研究记录 | [docs/08-iqoo-pad2-timerroot-followup.md](docs/08-iqoo-pad2-timerroot-followup.md) |
| 接手结论与移植记录 | [docs/09-ipa2453-port-handover.md](docs/09-ipa2453-port-handover.md) |
| 分发仓库对照 | [docs/10-timerroot-distribution-sync.md](docs/10-timerroot-distribution-sync.md) |
| 资料整合审阅 | [docs/11-root-drop-integration-review.md](docs/11-root-drop-integration-review.md) |
| 版本线记录 | [docs/12-timerroot-v12-v26-sync.md](docs/12-timerroot-v12-v26-sync.md) |
| 公开范围与脱敏说明 | [docs/13-public-scope.md](docs/13-public-scope.md) |
| 脱敏后的研究摘要 | [research/raw-notes/](research/raw-notes/) |

## 2. 公开版不包含什么

以下内容已移出公开版，集中保存在配套私有分发仓库：

- 设备适配源码与历史源码快照；
- 编译产物与历史二进制样本；
- 设备 profile 与实验配置；
- 主机端 / 设备端运行脚本与主机端布局测试；
- 结构偏移、内核地址、KASLR slide 取值、精确固件与内核构建标识；
- 固件与临时文件的下载地址、设备端操作命令；
- 原始对话式研究记录（只保留脱敏摘要）。

公开版不提供可直接复现内核提权的操作细节。字段名、方法论、证据分级与研究结论属于通用研究性质，予以保留；与具体内核构建绑定的取值则一并下沉。

## 3. 仓库结构

```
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
│   ├── 12-timerroot-v12-v26-sync.md
│   └── 13-public-scope.md
├── research/raw-notes/
│   ├── analysis-session.md
│   └── analysis-session-previous.md
└── IMG_20261211_003552_790.jpg
```

## 4. 研究范围

主要研究内容：

- 分析 CVE-2026-98260 相关内核路径及 Android 环境适配条件。
- 比较 vivo / iQOO 厂商内核与通用 Android GKI 及其他设备内核的差异。
- 建立固件、内核符号、BTF、结构布局、分配器信息和设备配置之间的可追溯关系。
- 维护不同源码路线、诊断版本、二进制样本与设备测试记录之间的对应关系。
- 评估临时权限获取路线及后续管理器集成的可行性。

当前资料不支持将本项目描述为稳定、持久化 Root 方案。源码存在、编译成功、静态检查通过、捕获内核事件或观察到凭据字段变化，均不能单独作为 Root 成功证据。

## 5. 证据分级

| 等级 | 类型 | 证明范围 |
|---|---|---|
| E0 | 档案事实 | 文件、提交、哈希及其内容存在 |
| E1 | 静态审阅 | 源码、配置或脚本中存在特定逻辑或假设 |
| E2 | 离线模型测试 | 指定模型及断言在测试环境中成立 |
| E3 | 设备观测 | 具备设备身份、版本、时间和完整原始日志的单轮测试 |
| E4 | 重复验证 | 相同条件下多轮独立测试结果一致 |
| E5 | 完整权限验证 | 同一轮测试中完成身份、能力、SELinux、进程状态及实际权限核验 |

当前公开版的文档主要属于 E0/E1。历史对话和截图转述不能自动提升为 E3。现有资料不足以支持独立确认 E5。

## 6. 主要验证缺口

- 缺少完整构建命令、工具链版本及可复现构建结果。
- 缺少源码提交、编译参数、二进制哈希之间的完整映射。
- 部分 profile 参数尚缺对应设备构建和原始来源证据。
- 缺少 V19.1 完整设备日志、设备指纹及样本哈希证据包。
- V20–V26 缺少可复核的完整 capability 成功记录。
- 来源仓库 README 与 V26 说明中的 BTF / cred 布局数据存在差异，尚待同一设备构建证据核对。

详见 [docs/06-validation-gaps.md](docs/06-validation-gaps.md)。

## 7. 资料维护原则

1. 区分来源仓库陈述、历史对话转述、原始设备观测和独立复核结论。
2. 不将不同版本、不同轮次的日志合并为同一次测试。
3. 不将 UID 字段变化、模型测试通过或程序输出中的成功标记单独认定为 Root 成功。
4. 每轮设备测试均应关联设备指纹、内核版本、源码提交、二进制哈希、配置版本及完整原始日志。
5. 公开版只维护研究档案、来源索引和证据状态；可执行材料与设备专属参数保存在配套私有分发仓库。
6. 新增任何文件或参数前，须先按 [docs/13-public-scope.md](docs/13-public-scope.md) 的标准单独评估公开范围。
