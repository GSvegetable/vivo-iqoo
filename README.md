# vivo-iqoo

**宫水的 vivo / iQOO Android 内核研究资料库**

本仓库用于保存设备信息、内核研究记录、配置样本与历史实验产物。当前内容处于**资料归档与待验证阶段**，不代表已获得 root，也不代表任何配置或二进制已在目标设备上验证成功。

## 研究对象与当前线索

- 配置文件将设备标注为 **vivo iQOO Pad 2（iPA2453）**。
- 配置记录的内核标识为 `6.1.172-android14-11-maybe-dirty`，KMI 为 `android14-6.1`。
- 留存的 C 源文件头部却标注 Google Pixel 设备，并提到从 PLZ110 版本移植而来。它与仓库的 vivo/iQOO 目标并不完全一致，不能据此认定已完成 iQOO 适配。
- 当前没有足够的设备侧日志、构建记录或可复核测试结果，证明这些参数和产物在 iPA2453 上有效。

## 目录说明

| 目录 | 内容 |
| --- | --- |
| [docs/](docs/) | 项目概览、设备线索、配置差异、文件清单与验证记录 |
| [configs/profiles/](configs/profiles/) | 原始配置样本；保留差异，不默认指定可用配置 |
| [quarantine/source/](quarantine/source/) | 未审查源码的原样归档 |
| [quarantine/binaries/](quarantine/binaries/) | 未审查二进制的原样归档 |

## 阅读顺序

1. [项目概览](docs/00-project-overview.md)
2. [设备与内核线索](docs/01-device-and-kernel.md)
3. [配置差异审计](docs/02-config-audit.md)
4. [产物清单与重复项](docs/03-artifact-inventory.md)
5. [验证记录](docs/04-validation-log.md)

## 重要说明

归档文件仅作为研究证据保存。不要在主力设备或包含个人数据的设备上运行未经审查的二进制，也不要把文件名、配置注释或单一内核版本当作兼容性证明。使用前应先确认设备型号、完整内核构建标识、补丁状态、来源与文件哈希，并优先采用厂商或上游已修复的内核。

本次整理只调整目录和说明文档；归档的源码、二进制与配置内容不作功能性修改。
