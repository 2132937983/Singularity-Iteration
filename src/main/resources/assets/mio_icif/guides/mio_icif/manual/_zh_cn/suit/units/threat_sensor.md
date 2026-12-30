---
navigation:
  title: "威胁传感器"
  icon: mio_icif:module/item_module_threat_sensor
  parent: suit/index.md
  position: 25
item_ids:
  - mio_icif:module/item_module_threat_sensor
  - mio_icif:module/item_module_blast_warning
---

# 威胁传感器

<ItemImage id="mio_icif:module/item_module_threat_sensor" scale="3" />

## 功能

生物注视你时发黄色警告，锁定你时发红色警告。
为飞来的箭与火球、已点燃的 TNT 和膨胀的苦力怕倒计时，并指示闪避方向。

## 数据

| 项目 | 数值 |
|---|---|
| 部位 | 头盔 / 胸甲 |
| 战甲 | 纳米与量子 |
| 舱容 | 1 |
| 学科 | 洞察 |
| 耗电 | 6 EU/t |
| 何时工作 | 附近有敌对生物或爆炸物时 |
| 显示 | 需要纳米或量子头盔 |

| 指标 | Mk.I | 谐振级 |
|---|---|---|
| 生物 | 32 格 | 40 格 |
| 爆炸 | 28 格 | 36 格 |

## 耦合

- **威胁透视** （生物扫描仪（ESP））：追猎你的生物透过墙壁发红光，圆环倒数其攻击到达的时间。
- **爆心预报** （行为预测器）：即将发生的爆炸以球体显示半径，箭头指出撤离方向。
- **伏击** （光学迷彩）：迷彩中对没有盯着你的生物，第一击伤害 +40%。

## 检测的爆炸物

| 爆炸物 | 半径 | 计时 |
|---|---|---|
| 已点燃的 TNT，包括其他模组的 | 4 | 引信 |
| TNT 矿车、膨胀的苦力怕 | 4 / 3（闪电 6） | 引信 / 膨胀 |
| 工业 TNT（ITNT） | 8 | 引信 |
| 核弹 | 40 | 引信（30 秒） |
| 炸药、粘性炸药 | 3 / 2 | 引信，遥控的显示“--” |
| 火箭弹、恶魂火球、凋灵之首、末影龙火球 | 5 / 2 / 2 / 3 | 命中前时间 |

地面的虚线圆是爆炸半径。一道前沿从爆炸物向外推进，到达虚线圆时爆炸。
数据包可以用数据映射或实体类型标签 mio_icif:blast_warning 增加爆炸物。

## 来袭弹警告

- 传感器跟踪别人射出的箭、三叉戟、投掷物和火球，预测接下来 2 秒的飞行。
- 从你身边经过的弹为橙色，写出到最近点的秒数。会命中你的弹为红色。
- 准星旁的箭头指示闪避方向。

## 旧单元

这个单元包含 <ItemLink id="mio_icif:module/item_module_blast_warning" /> 的全部功能。
旧物品仍可直接装入，装上就是这个单元。也可以单独合成，换成新物品。

## 配方

<RecipesFor id="mio_icif:module/item_module_threat_sensor" fallbackText="-" />
