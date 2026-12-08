# 项目结构与状态

## 项目定位

这是一个围绕 Android 内核问题及其在 vivo / iQOO 设备环境中移植研究的仓库。当前仓库已经不再只是研究档案：2026-12-03 新增了一组 iPA2453 设备适配候选资料，包括源码、二进制、设备 profile、主机/设备脚本和主机端模型测试。

必须区分“资料齐备”与“设备验证完成”。新文件的存在不代表构建可复现，也不代表设备已取得稳定、可重复的 Root。

## 目录与文件分层

```text
vivo-iqoo/
├── README.md                         # 当前交接入口
├── docs/                             # 项目地图、证据、审阅与交接文档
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
│   │   └── timer_ipa2453.c           # 当前 iPA2453 定向源码
│   └── snapshots/                    # 多设备历史源码快照
├── tests/
│   └── host/
│       └── test_credlayout.c         # 主机端模型测试
├── profiles/
│   └── experimental/iPA2453/         # 历史脱敏占位配置
├── artifacts/
│   └── binaries/unmapped/            # 未建立来源映射的历史二进制
├── research/raw-notes/               # 脱敏研究摘要
├── timer_ipa2453                     # 新增：随提交提供的二进制
├── ipa2453.conf                      # 新增：设备专用 profile
├── run_root.sh                       # 新增：主机端流程脚本
├── preflight.sh                      # 新增：主机端预检脚本
├── on_device.sh                      # 新增：设备端入口脚本
├── probe.sh                          # 新增：结果采集脚本
├── make_dirty_conf.sh                # 新增：profile 身份字段生成/部署脚本
└── SHA256SUMS                        # 新增：当前仅记录二进制哈希
```

## 资料层级

### 历史研究与源码快照

`docs/07-*` 至 `docs/10-*` 和 `research/raw-notes/` 保存历史研究、截图分析、交接记录和来源对照。`src/snapshots/timer_vivo-multidevice-port.c` 是多设备研究源码快照，不能当作新 iPA2453 源码的旧版本或直接替代品。

### iPA2453 适配候选资料

`src/ipa2453/` 中的 C 源码、根目录的运行时二进制、profile 和脚本，以及 `tests/host/` 中的主机端测试共同构成一组设备适配候选资料。它们与旧快照、旧二进制样本及历史占位配置的性质不同。各文件的关系、冲突和审阅边界见 `docs/11-root-drop-integration-review.md`。

### 历史配置与样本

`profiles/experimental/iPA2453/` 中的旧配置仍是脱敏占位材料；根目录的 `ipa2453.conf` 则含设备专属参数，不能把两者统称为占位配置。`artifacts/binaries/unmapped/` 中的旧样本仍未映射，不因新二进制出现而自动获得版本关系。

## 当前审阅结论

- **源码**：有一份多设备历史快照和一份新加入的 iPA2453 定向源码；新源码尚缺可复现构建记录。
- **配置**：旧配置为脱敏占位材料；新 profile 含设备专属数据，来源与适用范围需要独立核验。
- **脚本**：新增主机端、设备端及辅助脚本；静态审阅发现预检空输出继续执行、配置内核不匹配仅警告等需复核问题。
- **测试**：新增主机端布局模型测试；不等同于真实设备验证。
- **二进制**：新增候选二进制及一条 SHA-256 记录；尚未证明源码/二进制可复现对应。
- **设备状态**：当前资料仍不足以证明目标设备已获得稳定、可重复且独立复核的完整 Root。

## 公开范围说明

根目录新增的 profile 和二进制属于需要单独评估公开风险的设备专用材料。当前分支文件树的整理不等于 Git 历史清理；旧提交、备份分支和其他克隆副本可能仍保留旧版本或敏感材料。


## 2026-12-08 版本同步状态

配套只读来源仓库 `GSvegetable/TimerRoot-vivo` 已推进至 V26。本仓库新增 `docs/12-timerroot-v12-v26-sync.md`，并更新 README、研究时间线及 iQOO Pad 2 后续记录。来源仓库提交记录报告 V19.1 在目标设备取得临时 UID 0 shell；V20–V26 属于完整 capability 实验线，V26 尚无可复核的真机成功结果。来源仓库保持只读，本仓库不复制其中的二进制和运行脚本。
