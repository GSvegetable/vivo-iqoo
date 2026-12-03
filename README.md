# vivo-iqoo

**宫水的 vivo / iQOO Android 内核研究资料库**

本仓库集中保存设备信息、配置样本、二进制样本和研究过程记录。当前状态是**资料归档与待验证**，不代表已获得 root，也不代表任何配置或样本已在目标设备上验证成功。

## 研究对象与线索

- 配置记录指向 iQOO Pad 2（iPA2453）。
- 用户此前提供的设备信息为 Android 16 / OriginOS 6，内核标识 `6.1.172-android14-11-maybe-dirty`；设备具体构建和补丁状态仍需以设备侧信息核实。
- 部分源码和历史记录包含其他设备、内核分支的移植线索，不能仅凭内核版本相似就认定兼容。
- 历史记录中包含实验推断、失败现象和未经复核的结论，请勿直接把它们当成操作指南。

## 目录导航

| 目录 | 内容 |
| --- | --- |
| [docs/](docs/) | 项目概览、设备线索、配置审计、文件清单和验证记录 |
| [configs/profiles/](configs/profiles/) | 配置原始样本，保留差异，不指定默认可用配置 |
| [quarantine/source/](quarantine/source/) | 未审查源码归档 |
| [quarantine/binaries/](quarantine/binaries/) | 未审查二进制归档 |
| [research/notes/](research/notes/) | 原始研究过程记录，保留原文，不代表结论已验证 |

## 建议阅读顺序

1. [项目概览](docs/00-project-overview.md)
2. [设备与内核线索](docs/01-device-and-kernel.md)
3. [配置差异审计](docs/02-config-audit.md)
4. [产物清单与重复项](docs/03-artifact-inventory.md)
5. [验证记录](docs/04-validation-log.md)
6. [研究过程记录](research/notes/README.md)

## 归档原则

原始配置、源码、二进制和过程记录尽量保持内容不变。重复文件按 Git blob ID 去重，并在清单中记录。未经来源确认和设备侧验证的二进制不应在主力设备或含个人数据的设备上运行；文件名、聊天记录中的推测、相近内核版本均不能作为兼容性证明。
