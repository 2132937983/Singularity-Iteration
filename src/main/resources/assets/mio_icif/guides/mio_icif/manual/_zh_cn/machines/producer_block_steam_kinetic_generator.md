---
navigation:
  title: "蒸汽动能发生机"
  icon: mio_icif:producer/block_steam_kinetic_generator
  parent: machines.md
  position: 62
item_ids:
  - mio_icif:producer/block_steam_kinetic_generator
  - mio_icif:normal/item_steam_turbin
  - mio_icif:normal/item_steam_turbine_blade
---

# 蒸汽动能发生机

<Row>
  <BlockImage id="mio_icif:producer/block_steam_kinetic_generator" scale="3" />
</Row>

## 功能

蒸汽动能发生机把蒸汽或过热蒸汽转化为动能（KU）。机器从正面输出KU。
机器需要在涡轮槽位放入蒸汽涡轮。涡轮在运行中损失耐久。
机器把排出的蒸汽送入相邻冷凝机，并把冷凝的蒸馏水存入储罐。
相邻冷凝机接收全部排汽时，涡轮膨胀到 0.1 bar 而不是 1 bar：蒸汽的 KU 约为 1.6 倍，过热蒸汽约为 1.3 倍。
界面是电厂模拟屏：进汽、涡轮与叶片寿命、转轴、凝水与排汽去向。

## 技术数据

<SiSpecs id="mio_icif:producer/block_steam_kinetic_generator" />

| 项目 | 数值 |
|---|---|
| 蒸汽 | 每 mB 2 KU，每 1,000 mB 产生 900 mB 废蒸汽和 1 mB 蒸馏水 |
| 过热蒸汽 | 每 mB 4 KU，全部作为废蒸汽排出 |
| 节流 | KU × (1 − 蒸馏水 ÷ 1,000 mB) |

该方块不使用EU。

## 使用步骤

1. 把蒸汽涡轮放入涡轮槽位。
2. 在机器旁边放置冷凝机。
3. 把KU用电设备贴在正面。
4. 把蒸汽泵入机器。
5. 用管道排出蒸馏水。

## 注意

> **警告：** 机器无法排出的蒸汽会引起爆炸。

- 储罐中的蒸馏水会降低输出。水罐满时涡轮停止。

## 配方

<RecipesFor id="mio_icif:producer/block_steam_kinetic_generator" fallbackText="-" />

<RecipesFor id="mio_icif:normal/item_steam_turbin" fallbackText="-" />
