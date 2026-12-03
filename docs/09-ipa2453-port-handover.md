# 09 · iQOO Pad 2 接手结论与移植记录

> 本文是 2026-12-04 接手后的分析结论。设备专属地址与偏移不在本文展开，
> 具体 profile 见关联分发仓库的 `ipa2453/` 目录。

## 1. 前一阶段为什么没做成

前一版 AI 的做法是在 `rikumi/TimerRoot` 的 2040 行 `native/timer.c` 骨架上自己扩到
5127 行，同时重写了 payload 构造。结果是「自造轮子 + 已验证链的偏离」：

* **基座选错。** 同内核线（`6.1.x-android14-11-<build>`）已有一条实机全链路
  通过的公开实现（vivo PD2571 / S60），并有第三方在其上完成过另一机型的移植修复。
  沿用它比继续修自研版本的成功率高一个量级。
* **cred 布局只对了一半。** 本机与参考链在凭据结构的起始偏移上不一致，差异源于该内核线 `cred.usage` 原子变量的宽度处理；两边的具体偏移不在公开版本保留。照抄会让 `euid` 落在 `rb_left` 词的
  高 32 位（拿到的是内核地址而不是 0），提权门禁必然失败。上游魅族 6.1.25 参考档
  因为是同一布局，专门多了一个 `fake_euid` 归零 plant——这条 plant 在参考链里没有，
  移植时必须补回。
* **误判「写 0 必 panic」。** 内核写原语来自 `rb_erase` 的
  `child->__rb_parent_color = parent->__rb_parent_color | color`：写值取自节点的假父
  指针，写点是 `rb_left`。父指针为 0 才会走 `root->rb_root = child` 把树根写坏，
  随后退出路径把它当 rb_node 走 `rb_next` 解引用野指针。**父指针非 0（自父节点）
  就绕开了这条路径**，而上游在同一条内核线上就是用「写 0」模式做 selinux/uid/euid
  归零并通过验证的。之前的 panic 归因是错的，真正原因是自研 payload 构造。

## 2. 写原语模型（离线已验证）

```
payload[off+<FAKE_PARENT_OFFSET>] = 假父指针（自父节点时 = 节点自身地址，非 0）
payload[off+<TARGET_OFFSET>] = 写目标地址（rb_left）
```

* 父指针非 0 → `rb_erase` 走 parent 分支 → 把 `假父指针 | color` 写进目标地址。
* 父指针为 0 → 走 root 分支 → 树根被替换成目标地址 → 退出路径解引用 → panic。
* 副作用：parent->rb_right 被写成 `target`，也就是 cred 结构里 `off+<POLLUTED_OFFSET>` 那个词被污染。

## 3. 本机 cred 布局与归零需求

| 偏移 | 字段 | 谁来归零 |
| --- | --- | --- |
| <OFFSET> | uid | 假父指针高 32 位天然为 0 |
| <OFFSET> | gid | `fake_uid` plant |
| <OFFSET> | sgid | 保留 rb_left 目标值（无害） |
| <OFFSET> | euid | **必须单独 `fake_euid` plant** |
| <OFFSET> | egid | cred 构造时置 0 |
| <OFFSET> | fsuid/fsgid | cred 构造时置 0 |
| <OFFSET> | securebits | cred 构造时置 0 |
| <OFFSET> | cap_inheritable…cap_ambient | cred 构造时写 FULLCAP |
| <OFFSET> | security/user/user_ns/ucounts/group_info | cred 构造时写链接期符号 |

主机端单元测试 `test_credlayout.c` 复刻了构造 + rb_erase 副作用 + 两次归零 plant，
再按本布局逐字段解码，21 项断言全绿。

## 4. 相比参考链补的三处

1. `fake_euid` 归零 plant（布局差异导致）。
2. PCP 回收路径：本机 order-1 slab 页经 PCP 释放不产生 `mm_page_free`，改为「trace 事件」
   与「`/proc/slabinfo` 中 `posix_timers_cache` active 计数下降」两条路取先到者，
   并保留有界兜底，避免 plant 卡死。
3. 不再还原 tracefs 环形缓冲：参考链在事件发现后把缓冲还回 ~7KB，而 plant 阶段正需要
   大缓冲才能看到 page 事件，否则必然 miss 并 park。

另外：`cred_jar` 的 slab 对象大小改为运行时从 `/proc/slabinfo` 读取（请求大小 <SIZE> 与
<SIZE> 两种都接受），消除厂商 cred 大小摇摆带来的不确定性；编译加
`-fno-strict-aliasing`，因为 payload 用 `uint64_t*` 写进 char 缓冲区。

## 5. 静态地址的可信度

前一版从官方 `boot.img` 提取内核并用上游 `derive_conf.py` 推出的符号地址，
与 PD2571 已验证构建做了**相对间距交叉验证**（`root_user - init_user_ns`、
`init_ucounts - init_user_ns`、`init_groups - init_ucounts` 三项差值完全一致），
说明推导结果可信。其余运行期常量（timer 调用点、copy_process 调用点）由运行期
trace 事件自行校验。

## 6. 下一步

* 上机验证：`fullshell` 模式拿到 uid 0 与凭据证据；装了管理器再跑 `fake` 模式做
  KernelSU late-load。
* 失败形态与处置：UAF 没命中会 park 并持有 stale timer 节点，**只有重启能清**，
  不要 kill 该进程。
* 持久化 root 不在当前路径内：需要解锁 bootloader，vivo 国内版不提供。

## 7. 关联资料

* 分发仓库 `私有分发仓库` 的 `ipa2453/`：二进制、源码、profile、
  `run_root.sh`、`on_device.sh`、`probe.sh`、单元测试。
* 上游来源：`rikumi/TimerRoot`、`YuKongA/CVE-2026-98260`、
  `molanp/CVE-2026-98260-vivo-s60-poc`。
* vivo 反 root 机制分析：`janewas/cve-2026-98260-vivo-gki-research`。
