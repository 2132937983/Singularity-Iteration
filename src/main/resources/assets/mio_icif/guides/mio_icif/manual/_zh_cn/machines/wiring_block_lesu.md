---
navigation:
  title: "LESU储电箱"
  icon: mio_icif:wiring/block_lesu
  parent: power.md
  position: 23
item_ids:
  - mio_icif:wiring/block_lesu
---

# LESU储电箱

<Row>
  <BlockImage id="mio_icif:wiring/block_lesu" scale="3" />
</Row>

## 功能

LESU是HV储电方块。LESU储存EU并向机器供电。
正面输出EU。其余五个面接收EU。
上方槽位为物品充电。下方槽位从电池取出EU。

## 技术数据

<SiSpecs id="mio_icif:wiring/block_lesu" />

## 使用步骤

1. 放置LESU，使正面朝向你。
2. 把发电机导线接到五个输入面之一。
3. 用HV导线把正面接到机器。
4. 打开界面，选择红石模式以控制输出。

## 注意

- 红石模式可以停止输出，或在指定电量时发出信号。

> **警告：** 输出为HV。电压等级更低的机器因过压爆炸。

## 并联

同一档的储电箱相邻（六个面都算，叠放也行）就自动连成一组，最多 1024 台。带充电垫的版本和同档的普通版连在一起；不同档、GESU 和 TESU 不参加。

- 整组的容量是各台加起来的。电会自动调到正在往外送电的那台，没人取用时按容量平均分。
- 任意一台的输入面都给整组充电；整组每 tick 一共可以送出台数那么多个包（每包仍是这一档的大小），由正在送电的几台平分：只有一台接了线时，这一台可以送出全部。输出面正对组里另一台时，这个面不对外送电；组里的几台也不会通过导线互相充电。
- 按电量发信号的红石模式看整组的电量；控制输出的红石模式只管这一台自己的输出面。
- 充电槽、放电槽和充电垫都从整组取电或把电放进整组。
- 连在一起的方块之间不画边框，看起来是一整片；没连上的地方保留边框。
- 拆掉一台只带走它自己存的那份。

## 配方

<RecipesFor id="mio_icif:wiring/block_lesu" fallbackText="-" />
