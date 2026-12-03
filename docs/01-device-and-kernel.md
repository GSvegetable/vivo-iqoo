# 设备与内核线索

## 来自现有配置的声明

| 字段 | 配置中记录的值 | 状态 |
| --- | --- | --- |
| 设备 | vivo iQOO Pad 2（iPA2453） | 文件注释，尚无设备侧证据 |
| Kernel release | `6.1.172-android14-11-maybe-dirty` | 配置样本中的字符串 |
| KSU KMI | `android14-6.1` | 配置样本中的字符串 |
| Page size | 4096 | 配置样本中的参数 |

以上均是**样本声明**，不是本仓库独立采集并验证的设备事实。

## 跨设备来源疑点

归档 C 文件开头列出 Google Pixel 7a、Pixel 9a 和 Pixel 10 系列，并写有从 PLZ110 版本移植的说明。文件中出现 vivo 属性读取兼容桩，只能说明代码包含相关适配痕迹，不能证明其余逻辑、常量或二进制已经适配 iQOO Pad 2。

## 建议补充的非敏感设备证据

- 设置页面显示的准确型号与产品代号。
- `uname -a` 和 `uname -r` 的完整输出。
- Android 版本、构建号、安全补丁级别。
- 页大小与 ABI 信息。
- 内核补丁来源或厂商公告链接。

采集时请移除序列号、IMEI、账号标识、设备唯一 ID 等个人或设备敏感信息。

## CVE 研究背景

CVE-2026-98260 描述的是 Linux POSIX CPU timer 在非线程组 leader 执行 exec 路径中的生命周期清理问题。公开记录说明上游已在多个维护分支发布修复。设备是否受影响，必须根据厂商实际内核源码、回移补丁和构建版本核实；不能仅凭主版本号推断。

参考：
- https://access.redhat.com/security/cve/cve-2026-98260
- https://kernel.googlesource.com/pub/scm/linux/security/vulns/+/c235e20e44289ffce76b52cadddacecf2ca610cc/cve/published/2026/CVE-2026-98260.mbox
