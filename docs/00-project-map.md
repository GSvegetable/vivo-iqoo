# 项目结构与状态说明

## 1. 项目定位

本仓库用于归档 Android 内核适配研究及其在 vivo / iQOO 设备环境中的验证资料。研究内容包括源码谱系、设备配置、实验记录、静态审阅和验证证据。

当前仓库包含一组面向 iQOO Pad 2（iPA2453）的适配候选资料，包括源码、二进制、设备 profile、主机端与设备端脚本，以及主机端模型测试。资料入库仅表示文件已归档，不代表构建可复现或设备端验证完成。

## 2. 目录结构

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
│   │   └── timer_ipa2453.c
│   └── snapshots/
│       └── timer_vivo-multidevice-port.c
├── tests/host/
│   └── test_credlayout.c
├── profiles/experimental/iPA2453/
├── artifacts/binaries/unmapped/
├── research/raw-notes/
├── timer_ipa2453
├── ipa2453.conf
├── run_root.sh
├── preflight.sh
├── on_device.sh
├── probe.sh
├── make_dirty_conf.sh
└── SHA256SUMS
```

## 3. 资料分层

### 3.1 历史研究资料

`docs/` 与 `research/raw-notes/` 保存项目背景、设备证据、配置审阅、历史实验及交接记录。相关内容应结合各文档标注的时间和证据来源理解。

### 3.2 历史源码快照

`src/snapshots/timer_vivo-multidevice-port.c` 是多设备移植研究快照，包含 Pixel 目标声明、vivo 适配逻辑及 Samsung 专用分支。该文件不属于当前 iPA2453 定向源码的正式历史版本链。

### 3.3 iPA2453 适配候选资料

`src/ipa2453/` 中的源码、根目录二进制、设备 profile、运行脚本及主机端模型测试共同构成当前候选资料组。其文件关系、静态审阅结果和适用边界见 `docs/11-root-drop-integration-review.md`。

### 3.4 历史配置与二进制样本

`profiles/experimental/iPA2453/` 中的文件为历史脱敏配置样本；根目录 `ipa2453.conf` 含设备专用参数，两者性质不同。`artifacts/binaries/unmapped/` 保存尚未与源码版本、构建环境和测试轮次建立映射关系的历史二进制。

## 4. 当前审阅结论

| 类别 | 当前状态 |
|---|---|
| 源码 | 已归档多设备历史快照及 iPA2453 定向源码；后者缺少可复现构建记录 |
| 配置 | 存在历史脱敏配置及设备专用 profile；参数来源与适用范围仍需核验 |
| 脚本 | 已归档主机端、设备端和辅助脚本；静态审阅发现若干失败处理边界需进一步验证 |
| 测试 | 存在主机端布局模型测试，不构成真实设备验证 |
| 二进制 | 存在候选二进制及有限哈希记录，尚未建立完整源码映射 |
| 设备状态 | 当前档案不足以独立确认稳定、可重复的完整 Root |

## 5. TimerRoot-vivo 版本同步

配套开发仓库 [GSvegetable/TimerRoot-vivo](https://github.com/GSvegetable/TimerRoot-vivo) 的版本记录已更新至 V26。本仓库通过 `docs/12-timerroot-v12-v26-sync.md` 记录其版本线和验证状态。

来源仓库提交记录将 V19.1 标记为目标设备临时 UID 0 shell 的验证版本；V20–V26 属于完整 capability 后续实验路线。V26 是 2026-12-08 的最新开发版本，但目前没有可复核的真机成功记录。V19.1 的原始证据包尚未归档至本仓库，因此该结果仍标注为“来源仓库报告已验证”。

本次同步仅更新研究文档，不复制来源仓库中的二进制、脚本或设备运行文件。来源仓库保持只读。
