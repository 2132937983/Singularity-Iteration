# 堡垒计划：现状审计

基准 `9d188f451`（0.1.11.469）。只读源码得出，没有启动游戏。路径以 `common/` 为根，武装部分在 `common/armory/`。

## 一、现在是怎样一套东西

| 谁 | 管什么 | 关键事实 |
|---|---|---|
| 武装库 `mio_icif_armory` | 唯一存放装备的地方 | 1 电池位 + 6 套 × 6 件 + 改装位 + 3 升级位；100 万 EU，512 EU/t，HV |
| 武装机库 `ArmoryHangarBlockEntity` | 展示、8 倍整备、出入通道 | **不存物品**；一座机库只认一座武装库，16 格内用遥控器连接；小型 3×3×3，大型 9×5×6，方块位置写死在状态里 |
| 展示舱 `ArmorShowcaseBlockEntity` | 一套甲的单独展位 | 可放自己的实物，也可登记成某一套的出击口（`registerPod`），优先于机库 |
| 遥控器与控制台 | 远程操作 | 一只遥控器 = 一座武装库；每 20 tick 拉一次完整快照 |
| 投送 `ArmoryDispatch` → `ArmoryPieceEntity` | 每件一个实体飞过来 | 物品只在三处之一：槽位、实体（`Custody`）、身上；归库先存好，再放一个没有实物的影子飞回去 |
| 归属 `HomeLedger` / `HomeTag` | 每件记得自己的位置 | 号码只在**离库期间**存在，入库就清掉 |
| 僚机 | 整套甲离架成为实体 | 装备在实体的装备栏里；账本 `WingmanSorties` 靠令牌防重复 |
| 整备 `ArmoryMaintenance` | 充能与维修 | 每 10 tick 干一次；保留一次完整召唤的电；机库架上 8 倍 |

## 二、值得继续用的

* **“物品只移动，不复制；先存好再演”**。这是现有系统不丢东西的原因，新系统照做。
* 纯计算类：`HangarMotion`（状态 → 目标 → 弹簧）、`ArmoryFlight.Way`（座 → 口 → 门）、`BayWork`、`Assign.best`（精确的最优指派）、`Budget`（每 tick 工作上限）、`Choice`（防振荡）、`TerminalRules`（权限等级）。
* `WingmanSorties` 的令牌账本：跨区块卸载不会复制物品的样板。
* `StateIO` 一处声明字段；`MachineItemHandler.scexCommitSlots` 原子换槽；`ItemOwner` 一实现，漏斗、管道、AE2 总线都通。
* `mio_icif:machine` 模型：静止的部件留在区块网格里，动起来才单独画。

## 三、挡路的

1. **预设就是六排真东西。** 没有“预设”这个对象；同一把钻头不能进两套。
2. **物品在库时没有身份。** （武装库，第几排）不是稳定的钥匙：换装、弹出、溢出都会挪位置。
3. **没有武装库的索引。** 一切都从遥控器认的那一座走；要看别的基地得强行读区块，每 20 tick 只许一次。
4. **机库的几何写死**：固定 6 舱、固定八边形、僚机舱位号只有 3 位。
5. **一次只能出一批**：`busyUntil` 是整座武装库的。
6. **只有僚机那几排算“占用”**：主人穿着的那一排算空的；远处僚机的“正在赶来”也不占位。
7. 离开武装库的说法不统一：同一个状态在窗口叫“可用”，在控制台叫“在库”，轮盘又是另一套；判断“为什么不能用”的代码写了四遍。
8. 整座画面没有实例化：全机库每帧最多 12 套全尺寸甲，超过就**不画**，不是变简单。

## 四、顺手发现的老问题

| 问题 | 后果 | 处理 |
|---|---|---|
| 控制台叫展示舱用的是列表序号 | 人走动后列表重排，可能叫到另一座 | 改成按位置 |
| `WingmanDispatch.add` 超过 256 单直接丢弃 | 玩家被告知“正在赶来”，其实没有 | 拒绝并说明 |
| 机库垫没有 `rotate/mirror` | 结构旋转后不再成型 | 补上 |
| 关闭的令牌只留 4096 个 | 自动轮换多了会老化成“未知” | 轮换不新开令牌就不会增长；记录在案 |
| 连接过的机库不可用时，卸载的武装库仍显示旧架子 | 显示不准 | 新网络里离线节点标“最后已知” |

## 五、必须原样保留

* 方块与物品 id：`producer/block_armory`、`block_armory_hangar`（及 `_deck`、`_post`、`_bay`）、展示舱、遥控器；它们的状态名与取值范围。
* 武装库 NBT：`ArmoryHangar`、`ArmoryPods`、`ArmorySetNames`、`ArmorySorties`、`ArmoryRepair(OnItems)`、`ArmoryFirst`、`ArmoryOwner(Name)`、`ArmoryMana`、`ArmoryAutomation`、`ArmoryReinforce`、`ArmoryCareer(Rows)`、`ArmoryLog`、`ArmoryBusyUntil`；槽位编号。
* 机库垫 NBT：`Armory`、`Formed`、`Racks`、`Hall`、`Bays`。
* 实体 `armory_piece`、`wingman`；两张机库蓝图；配方；语言键。
* 召唤价格公式、8 倍整备、一次召唤的保留电量。

## 六、验证上的限制

注册表、存档、菜单的黄金文件只能由无界面的 Minecraft 服务端重新生成（`SI_GOLDEN=write ./gradlew runAddonGameTestServer`），`runData` 也会加载 Minecraft。本计划期间都不跑，所以新增方块后这两类文件要等用户允许再更新。
