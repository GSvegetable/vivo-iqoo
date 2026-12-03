# 实验配置审阅

三份配置均保留原文，位于 `profiles/experimental/iPA2453/`。目录名反映文件注释声明的目标，不代表已经验证适配。

## 共通声明

三份文件均声明：
- Device：vivo iQOO Pad 2（iPA2453）
- Kernel release：`6.1.172-android14-11-<build>`
- KSU KMI：`android14-6.1`
- page size：4096
- slab size：8192

这些是配置内的声明值，不是独立测量结果。

## 文件差异

| 文件 | cred_req | cred_alloc | 独有字段 |
| --- | ---: | ---: | --- |
| `dpd2345_A16_vivo_timer.conf` | `<SIZE>` | `<SIZE>` | 无 |
| `dpd2345_A16_vivo_timer_swap.conf` | `<SIZE>` | `<SIZE>` | 无 |
| `timer.conf` | `<SIZE>` | `<SIZE>` | `tp_sys_exit_static`、`tp_funcs_off` |

其他字段中还包含内核地址、结构偏移和对象尺寸等设备/构建相关常量。它们属于实验敏感参数，本审阅不提供使用、调参或验证利用链的操作步骤。

## 审阅判断

- 三份文件都不是重复文件。
- `timer_swap` 的字段互换应视为实验变体；没有足够证据证明它是正确修正。
- `timer.conf` 具有额外字段，不能与另外两份合并。
- 源码注释提到配置生成脚本 `scripts/derive_conf.py` 和文档 `docs/porting.md`，但这两个文件不在当前仓库树中。因此配置生成过程无法从当前仓库重建。
- 没有可信证据支持选出“最终版”或设置默认配置。

## 后续应补齐

每份配置都应关联目标固件构建号、原始来源、生成工具版本、输入镜像哈希、生成时间和独立审核记录。在这些材料缺失前，维持实验配置身份，不要重命名成 final、stable 或 production。
