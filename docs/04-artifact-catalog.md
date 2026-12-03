# 文件目录、来源与映射状态

Git blob ID 是 Git 对象标识，不是 SHA-256 文件校验和。文件大小为仓库记录值。

## 实验配置

| 当前路径 | Git blob ID | 大小 |
| --- | --- | ---: |
| `profiles/experimental/iPA2453/dpd2345_A16_vivo_timer.conf` | `6018e3dee5298c8b933770b0d0129f51cd59e8b0` | 1,083 B |
| `profiles/experimental/iPA2453/dpd2345_A16_vivo_timer_swap.conf` | `919906be9af1fc3f805ce0854e727e39bc3cb875` | 1,083 B |
| `profiles/experimental/iPA2453/timer.conf` | `5985280d8095012196e91ea71738fd7033134656` | 1,143 B |

## 源码快照

| 当前路径 | 原始路径 | Git blob ID | 大小 |
| --- | --- | --- | ---: |
| `src/snapshots/timer_vivo-multidevice-port.c` | `timer_vivo.c` | `34f496a2e7bb8eb0de00e868c1347351f477136d` | 175,457 B |

源码只有一个版本快照。历史记录中提到的其他 .c 文件、偏移工具和构建脚本并未出现在当前仓库中。

## 二进制样本

以下样本均位于 `artifacts/binaries/unmapped/`。只能确认其 Git blob ID 和大小；尚未通过二进制解析、构建记录或哈希对照确认架构、版本、来源或对应源码。

| 文件 | Git blob ID | 大小 |
| --- | --- | ---: |
| `timer_vivo` | `76fa4987977e70cb9bcf1aa4d3d32ca28a630a24` | 1,939,568 B |
| `timer_vivo-1` | `46876240ca17063cbde52773e0c58df17da122ba` | 1,942,120 B |
| `timer_vivo10-1` | `e7c3788481e7ad91d87bd639749c3cdbf82ceb9a` | 1,524,920 B |
| `timer_vivo3` | `374a2f3769bc93a12de0d736fc22bf44481a3626` | 1,493,936 B |
| `timer_vivo4-1` | `f65da01c21e783b540e7ed0a64c58697a3090593` | 1,495,272 B |
| `timer_vivo5` | `53d4bc75065791c25de016cc6c3fb88cb7912f1c` | 1,522,128 B |
| `timer_vivo7` | `e66bcadca631111b772802abf831cf3c298de590` | 1,522,768 B |
| `timer_vivo9` | `ecc7067cbffae9670008d303ed66059337cf6081` | 1,520,088 B |

不要把文件名数字直接解释成严格版本顺序。历史记录里出现过 v2、v4、v8、v9、v10 等标签，但没有完整的“文件哈希—源码 commit—构建命令—设备目标”映射。

## 原始研究记录

| 当前路径 | 原始文件名 | Git blob ID | Git 记录大小 |
| --- | --- | --- | ---: |
| `research/raw-notes/analysis-session.md` | `分析` | `3743289b546d3a6982641936f2b4fe6016468c75` | 159,599 B |
| `research/raw-notes/analysis-session-previous.md` | `分析.bak` | `1dfc5d74c3839f622ac8bf89a12f7543e336c087` | 134,233 B |

两份记录内容不同，但有大量相同段落和重复时间线，不能简单视为两个独立实验。

## 已识别的精确重复文件

| 原根目录文件 | 对应样本 | 处理 |
| --- | --- | --- |
| `timer-1.conf` | `timer.conf` | blob 相同，当前树只保留一份 |
| `timer_vivo-3.c` | `timer_vivo.c` | blob 相同，当前树只保留一份 |
| `timer_vivo4-2` | `timer_vivo4-1` | blob 相同，当前树只保留一份 |

去重仅影响当前目录树，旧提交和备份分支仍保留原始上传记录。
