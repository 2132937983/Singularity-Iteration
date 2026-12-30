---
navigation:
  title: "行为预测器"
  icon: mio_icif:module/item_module_behavior_predictor
  parent: suit/index.md
  position: 23
item_ids:
  - mio_icif:module/item_module_behavior_predictor
  - mio_icif:module/item_module_behavior_predictor_mk2
---

# 行为预测器

<ItemImage id="mio_icif:module/item_module_behavior_predictor" scale="3" />

## 功能

画出生物下一秒的路径，在攻击开始前倒数，并为最危险的三个生物排序。
二级起解锁时间扭曲。

## 数据

| 项目 | 数值 |
|---|---|
| 部位 | 头盔 |
| 战甲 | 量子 |
| 舱容 | 1 |
| 学科 | 洞察 |
| 耗电 | 8 EU/t |
| 何时工作 | 附近有生物时 |
| 显示 | 需要纳米或量子头盔 |

| 指标 | Mk.I | Mk.II | 谐振级 |
|---|---|---|---|
| 范围 | 24 格 | 24 格 | 36 格 |
| 时间扭曲 | - | 4 秒 | 5 秒 |

## 耦合

- **预测诱导** （火控计算机）：诱导弹飞向目标将要到达的位置，每刻多转 4 度，多锁定 2 个生物。
- **爆心预报** （威胁传感器）：即将发生的爆炸以球体显示半径，箭头指出撤离方向。
- **残像诱饵** （相位跃迁驱动器）：跃迁在出发点留下诱饵，追猎你的生物会在 2 秒内走向它。

## 注意

- 红线是正在瞄准你的生物的瞄准轴。在它射击前离开这条线。
- 代码：ATK 近战，AIM 远程武器，DET 爆炸，CAST 法术，BEAM 守卫者，FIRE 恶魂，DIVE 恼鬼，AGGRO 末影人。
- #1 到 #3 按敌意、伤害和多快能攻击，排出最危险的生物。

## 二级起的数据链

服务器发送最危险的 8 个生物的路线。它们的路径会沿路线转弯，以紫色显示并带 LINK 标记。

## 配方

<RecipesFor id="mio_icif:module/item_module_behavior_predictor" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_behavior_predictor_mk2" fallbackText="-" />
