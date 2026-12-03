# 配置差异审计

审阅对象均为原始根目录配置，整理后统一放在 `configs/profiles/`。配置正文未改动。

## 共同字段

三份配置均声明：
- 设备：vivo iQOO Pad 2（iPA2453）
- release：`6.1.172-android14-11-<build>`
- KMI：`android14-6.1`
- page_size：4096
- slab_size：8192

这些是文件内声明，尚未由设备采集结果独立验证。

## 差异字段

| 原文件 | `cred_req` | `cred_alloc` | 额外字段 |
| --- | ---: | ---: | --- |
| `dpd2345_A16_vivo_timer.conf` | `<SIZE>` | `<SIZE>` | 无 |
| `dpd2345_A16_vivo_timer_swap.conf` | `<SIZE>` | `<SIZE>` | 无 |
| `timer.conf` | `<SIZE>` | `<SIZE>` | `tp_sys_exit_static`、`tp_funcs_off` |

## 处理结论

- 三份文件都保留，没有把任何一份设为默认配置。
- `timer_swap` 的字段交换可能是实验变体，但目前没有实验记录证明其意图或结果。
- `timer.conf` 含有另外两个配置没有的字段，不能视为简单重复。
- 在来源、结构布局和设备构建信息得到核实前，不应把这些样本视为可直接使用的设备配置。

## 后续记录要求

新增或修订配置时，记录原始来源、采集日期、目标构建号、每个差异字段的依据，以及独立复核结果。不要只用“新版”“最终版”等无法追溯的文件名。
