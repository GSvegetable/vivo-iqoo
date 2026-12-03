<div align="center">

# vivo-iqoo

**Android kernel research · vivo / iQOO**

[简体中文](#中文) · [English](#english)

</div>

---

## 中文

这是一个围绕 Android 内核问题及其在 vivo / iQOO 设备环境中移植研究的资料仓库。内容包括源码快照、实验配置记录、构建产物样本，以及从历史研究材料中整理出的技术说明。

当前资料尚不足以构成可独立重建的工程，也不足以证明目标设备已获得稳定、可重复的实验结果。仓库中的配置和二进制样本均不应被视为经过验证的发布版本。

### 内容

| 目录 | 说明 |
| --- | --- |
| [src/snapshots](src/snapshots/) | 多设备移植研究中的源码快照 |
| [profiles/experimental](profiles/experimental/) | 已脱敏的实验配置记录，不可直接加载 |
| [artifacts/binaries](artifacts/binaries/) | 尚未完成来源映射的二进制样本 |
| [research/raw-notes](research/raw-notes/) | 从历史记录整理的脱敏研究摘要 |
| [docs](docs/) | 项目结构、来源、设备证据、样本审阅与验证缺口 |

### 研究现状

- 现有源码包含多个设备平台的适配痕迹，不能视为 iQOO Pad 2 的专用正式版本。
- 配置文件曾包含设备相关的内核地址和结构偏移；公开副本已移除这些具体值，并且不再是可加载配置。
- 历史材料记录了多轮实验，但成功、失败和异常重启等描述并不一致。现有仓库缺少足以独立确认最终状态的原始证据。
- 二进制样本尚未建立与源码版本、构建环境及目标设备之间的可靠对应关系。

### 文档

- [项目结构与状态](docs/00-project-map.md)
- [源码来源与架构审阅](docs/01-source-lineage.md)
- [设备与内核证据](docs/02-device-evidence.md)
- [实验配置审阅](docs/03-profile-review.md)
- [文件与样本目录](docs/04-artifact-catalog.md)
- [研究时间线](docs/05-session-timeline.md)
- [验证缺口](docs/06-validation-gaps.md)

### 关于资料与安全

历史对话式记录和配置文件已做脱敏处理。需要特别说明：源码快照和二进制样本仍按原始归档内容保留，并未完成逐项安全脱敏；其中可能包含高风险内核实现细节、运行时地址或设备相关参数。若仓库面向公众开放，应将这两类材料视为受限研究资料，先完成独立审查再决定是否继续公开。

---

## English

This repository documents Android kernel research and porting work in vivo / iQOO device environments. It brings together source snapshots, experimental profile records, binary artifacts, and technical notes distilled from historical research material.

The available material does not yet form a reproducible build project, nor does it establish a stable and independently repeatable result on the target device. Configuration and binary samples in this repository are not verified release artifacts.

### Contents

| Directory | Description |
| --- | --- |
| [src/snapshots](src/snapshots/) | Source snapshots from multi-device porting research |
| [profiles/experimental](profiles/experimental/) | Redacted experimental profile records; not loadable |
| [artifacts/binaries](artifacts/binaries/) | Binary samples without verified source or build mapping |
| [research/raw-notes](research/raw-notes/) | Sanitized summaries derived from historical notes |
| [docs](docs/) | Project structure, provenance, device evidence, artifact review, and validation gaps |

### Research status

- The available source contains traces of support for multiple device platforms. It should not be described as an official iQOO Pad 2-specific implementation.
- The original profiles contained device-specific kernel addresses and structure offsets. Those values have been removed from the public copies; the files are no longer loadable configurations.
- Historical material describes multiple experiments, with conflicting accounts of success, failure, and unexpected reboots. The repository lacks primary evidence sufficient to independently establish the final device state.
- The binary samples have not been reliably mapped to source revisions, build environments, or target device builds.

### Documentation

- [Project structure and status](docs/00-project-map.md)
- [Source provenance and architecture review](docs/01-source-lineage.md)
- [Device and kernel evidence](docs/02-device-evidence.md)
- [Experimental profile review](docs/03-profile-review.md)
- [File and artifact catalog](docs/04-artifact-catalog.md)
- [Research timeline](docs/05-session-timeline.md)
- [Validation gaps](docs/06-validation-gaps.md)

### Data handling and security

Historical conversation-style notes and configuration files have been sanitized. The source snapshot and binary artifacts, however, remain unchanged from the original archive and have not undergone item-by-item security redaction. They may contain high-risk kernel implementation details, runtime addresses, or device-specific parameters. For a public repository, treat these artifacts as restricted research material until an independent review determines whether they should remain available.
