# 项目结构与状态说明

## 1. 项目定位

本仓库用于归档 Android 内核适配研究及其在 vivo / iQOO 设备环境中的验证资料。研究内容包括源码谱系、设备配置、实验记录、静态审阅和验证证据。

本仓库是**公开版**：只保留研究档案、来源索引与证据管理，不保留可执行材料与设备专属参数。公开范围的判定标准与移出清单见 [docs/13-public-scope.md](13-public-scope.md)。

## 2. 目录结构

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

## 3. 资料分层

### 3.1 研究档案层

`docs/` 与 `research/raw-notes/` 保存项目背景、设备证据、配置审阅、历史实验及交接记录。相关内容应结合各文档标注的时间和证据来源理解。

### 3.2 版本线与来源对照层

`docs/12` 记录配套私有分发仓库的版本关系与验证状态；`docs/10` 记录两个仓库的职责边界与重复文件对照结论。

### 3.3 已移出公开版的资料层

设备适配源码、历史源码快照、编译产物、二进制样本、设备 profile、运行脚本与主机端布局测试，已在公开范围审查中整体移出，统一保存在配套私有分发仓库。其静态审阅结论保留在 `docs/03`、`docs/04` 与 `docs/11` 中，作为研究记录继续有效——审阅结论不因文件移出而失效。

## 4. 当前审阅结论

| 类别 | 当前状态 |
|---|---|
| 文档 | 研究档案、来源索引与证据分级完整 |
| 源码 | 已移出公开版；谱系与审阅结论保留在文档中 |
| 配置 | 已移出公开版；参数级取值不在公开版保留 |
| 脚本 | 已移出公开版；静态审阅发现的问题记录在 `docs/11` |
| 测试 | 已移出公开版；证明范围结论记录在 `docs/06` |
| 二进制 | 已移出公开版；哈希与映射缺口记录在 `docs/06` |
| 设备状态 | 当前档案不足以独立确认稳定、可重复的完整 Root |

## 5. 配套私有分发仓库

配套私有分发仓库的版本记录已更新至 V26。本仓库通过 `docs/12` 记录其版本线和验证状态。

来源仓库提交记录将 V19.1 标记为目标设备临时 UID 0 shell 的验证版本；V20–V26 属于完整 capability 后续实验路线。V26 是 2026-12-08 的最新开发版本，但目前没有可复核的真机成功记录。V19.1 的原始证据包尚未归档至本仓库，因此该结果仍标注为"来源仓库报告已验证"。

本仓库与来源仓库之间只保留读取关系，不复制其二进制、脚本或设备运行文件。公开范围审查后，来源仓库名称与提交 ID 也不再出现在公开文档中。
