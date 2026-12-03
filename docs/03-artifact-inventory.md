# 文件清单与重复项

本页记录整理前的根目录快照。Git blob ID 用于追溯仓库对象；它不是 SHA-256 文件校验和。

## 配置样本

| 原路径 | Git blob ID | 大小 |
| --- | --- | ---: |
| `dpd2345_A16_vivo_timer.conf` | `6018e3dee5298c8b933770b0d0129f51cd59e8b0` | 1,083 B |
| `dpd2345_A16_vivo_timer_swap.conf` | `919906be9af1fc3f805ce0854e727e39bc3cb875` | 1,083 B |
| `timer.conf` | `5985280d8095012196e91ea71738fd7033134656` | 1,143 B |

## 源码样本

| 原路径 | Git blob ID | 大小 | 处理 |
| --- | --- | ---: | --- |
| `timer_vivo.c` | `34f496a2e7bb8eb0de00e868c1347351f477136d` | 175,457 B | 保留为归档副本 |
| `timer_vivo-1.c` | `34f496a2e7bb8eb0de00e868c1347351f477136d` | 175,457 B | 与上一文件 blob ID 相同，从当前目录树移除 |

两个源码路径指向完全相同的 Git blob，因此是精确重复项。旧提交仍保留原始历史。

## 二进制样本

| 原路径 | Git blob ID | 大小 |
| --- | --- | ---: |
| `timer_vivo` | `76fa4987977e70cb9bcf1aa4d3d32ca28a630a24` | 1,939,568 B |
| `timer_vivo-1` | `46876240ca17063cbde52773e0c58df17da122ba` | 1,942,120 B |
| `timer_vivo10-1` | `e7c3788481e7ad91d87bd639749c3cdbf82ceb9a` | 1,524,920 B |
| `timer_vivo3` | `374a2f3769bc93a12de0d736fc22bf44481a3626` | 1,493,936 B |
| `timer_vivo4-1` | `f65da01c21e783b540e7ed0a64c58697a3090593` | 1,495,272 B |

五个二进制的 Git blob ID 均不同，全部原样保留。由于当前无法从文件名和对象元数据确认其构建来源、架构或目标设备，不推断它们之间的版本关系。

## README

原始 README 只有标题 `# vivo-iqoo`，已替换为仓库导航和状态说明。
