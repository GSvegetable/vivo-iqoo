# 文件清单与重复项

本页记录仓库当前归档结构及本轮整理前的根目录新增样本。Git blob ID 是 Git 对象标识，不是 SHA-256 文件校验和。

## 配置样本

| 文件 | Git blob ID | 大小 |
| --- | --- | ---: |
| `configs/profiles/dpd2345_A16_vivo_timer.conf` | `6018e3dee5298c8b933770b0d0129f51cd59e8b0` | 1,083 B |
| `configs/profiles/dpd2345_A16_vivo_timer_swap.conf` | `919906be9af1fc3f805ce0854e727e39bc3cb875` | 1,083 B |
| `configs/profiles/timer.conf` | `5985280d8095012196e91ea71738fd7033134656` | 1,143 B |

新增根目录文件 `timer-1.conf` 与 `configs/profiles/timer.conf` 的 blob ID 完全相同，因此没有再存一份副本；上传记录仍在 Git 历史中。

## 源码样本

| 文件 | Git blob ID | 大小 |
| --- | --- | ---: |
| `quarantine/source/timer_vivo.c` | `34f496a2e7bb8eb0de00e868c1347351f477136d` | 175,457 B |

新增的 `timer_vivo-3.c` 与归档源码 blob ID 完全相同，作为重复副本从当前目录树移除，原始上传提交仍保留。

## 二进制样本

| 文件 | Git blob ID | 大小 |
| --- | --- | ---: |
| `quarantine/binaries/timer_vivo` | `76fa4987977e70cb9bcf1aa4d3d32ca28a630a24` | 1,939,568 B |
| `quarantine/binaries/timer_vivo-1` | `46876240ca17063cbde52773e0c58df17da122ba` | 1,942,120 B |
| `quarantine/binaries/timer_vivo10-1` | `e7c3788481e7ad91d87bd639749c3cdbf82ceb9a` | 1,524,920 B |
| `quarantine/binaries/timer_vivo3` | `374a2f3769bc93a12de0d736fc22bf44481a3626` | 1,493,936 B |
| `quarantine/binaries/timer_vivo4-1` | `f65da01c21e783b540e7ed0a64c58697a3090593` | 1,495,272 B |
| `quarantine/binaries/timer_vivo5` | `53d4bc75065791c25de016cc6c3fb88cb7912f1c` | 1,522,128 B |
| `quarantine/binaries/timer_vivo7` | `e66bcadca631111b772802abf831cf3c298de590` | 1,522,768 B |
| `quarantine/binaries/timer_vivo9` | `ecc7067cbffae9670008d303ed66059337cf6081` | 1,520,088 B |

新增 `timer_vivo4-2` 与 `timer_vivo4-1` 的 blob ID 完全相同，因此不重复存储。新增的 5、7、9 三个二进制均为独立内容，原样归档。当前只掌握 Git 对象 ID 和文件大小，不能据此断言其架构、编译来源、版本顺序或设备兼容性。

## 原始研究记录

| 归档路径 | 原始文件名 | Git blob ID | Git 记录大小 |
| --- | --- | --- | ---: |
| `research/notes/analysis-session.md` | `分析` | `3743289b546d3a6982641936f2b4fe6016468c75` | 159,599 B |
| `research/notes/analysis-session-previous.md` | `分析.bak` | `1dfc5d74c3839f622ac8bf89a12f7543e336c087` | 134,233 B |

两份记录内容不同，均原样保留。它们是过程记录，不是经过独立复核的技术报告；其中出现的“根因”“成功”“可用”等表述需要回到设备日志、源码版本和可重复测试核实。

## 重复项处理摘要

| 新增根目录文件 | 对应已有文件 | 处理 |
| --- | --- | --- |
| `timer-1.conf` | `configs/profiles/timer.conf` | 内容对象完全相同，不重复保留 |
| `timer_vivo-3.c` | `quarantine/source/timer_vivo.c` | 内容对象完全相同，不重复保留 |
| `timer_vivo4-2` | `quarantine/binaries/timer_vivo4-1` | 内容对象完全相同，不重复保留 |

上述重复项只从当前目录树去重；上传它们的历史提交不会被改写。
