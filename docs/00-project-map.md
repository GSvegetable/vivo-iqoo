# 项目结构与状态

## 这是什么项目

这是一个研究档案仓库，主题是 Android POSIX CPU timer 内核问题及其在 vivo / iQOO 设备环境中的移植探索。当前仓库不具备完整的可重建工程条件：没有完整构建系统、应用端源码、设备内核镜像、符号文件、原始运行日志或构建产物映射。

## 目录为什么这样安排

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
│   └── 06-validation-gaps.md
├── profiles/
│   └── experimental/
│       └── iPA2453/
├── src/
│   └── snapshots/
│       └── timer_vivo-multidevice-port.c
├── artifacts/
│   └── binaries/
│       └── unmapped/
└── research/
    └── raw-notes/
```

### `src/snapshots/`

放置确实是源代码、但来源混合且尚未形成可维护工程的源码快照。当前 C 文件是一个约 5,000 行的单体文件，包含多设备逻辑和不同 endgame 分支。没有可靠构建环境和测试记录前，不把它拆成多个编译单元，避免制造一个看似模块化、实际上无法复现的工程。

### `profiles/experimental/iPA2453/`

三份配置都在注释中声明 iQOO Pad 2（iPA2453），因此按其声明的目标设备归组；“experimental”强调它们是实验参数，不是已验证可用的设备配置。文件名保留，以便和历史记录互相查找。

### `artifacts/binaries/unmapped/`

二进制属于构建产物，不应与源码混放。八个文件内容不同，但目前不能可靠映射到源码版本或设备构建，因此统一放在 unmapped，而不是按文件名数字强行排成版本序列。

### `research/raw-notes/`

只存放原始过程记录。它们包含对话片段、重复内容、实验假设、曾经的判断和操作说明。原文保留；经过审阅后的结论写在 docs 中，不直接改写原始记录。

## 当前审阅结论

- 源码：已通读，识别出多设备来源和主要逻辑区段；未修改源码。
- 配置：三份均已通读并逐字段比较；未修改配置。
- 研究记录：两份均已通读；发现历史重复、时间顺序交错以及成功/失败表述冲突。
- 二进制：已核对仓库对象、文件大小和重复关系；当前接口无法以文本方式解码二进制内容，故没有声称已完成反汇编或二进制内部审计。
- 设备适配：尚不能从仓库现有证据证明目标设备已经稳定获得预期权限状态。
