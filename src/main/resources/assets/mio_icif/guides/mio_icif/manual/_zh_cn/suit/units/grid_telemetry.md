---
navigation:
  title: "电网遥测传感器"
  icon: mio_icif:module/item_module_grid_telemetry
  parent: suit/index.md
  position: 11
item_ids:
  - mio_icif:module/item_module_grid_telemetry_mk2
  - mio_icif:module/item_module_grid_telemetry
---

# 电网遥测传感器

<ItemImage id="mio_icif:module/item_module_grid_telemetry" scale="3" />

## 功能

该单元读取视线方块与穿戴者所在区块的EU电网。
准星旁的面板显示视线方块的电压等级、电力包大小、EU流量与导线额定值。
详细视图显示所在区块的坐标、最高电压等级，以及每 tick 发电和用电的 EU。

## 电力数据

| 项目 | 数值 |
|---|---|
| 适用部位 | 护腿 / 头盔 |
| 功耗 | 4 EU/t（开启时） |
| 显示 | 需要量子头盔面罩 |

## 使用步骤

1. 把单元装入量子护腿或头盔。
2. 看向24格内的机器或导线。
3. 读取准星左侧的“电网”面板。
4. 看光栅：它表示一个电力包占导线额定值的多少。
5. 面板变红并显示“过载”时更换导线。

## 注意

- 详细视图里，区块用电超过发电时，用电数字变成琥珀色。

## 看得到的样子

- 每读一次，一道黄色脉冲从视线方块顺着连着的导线跑开、爬上导线上的机器，24 格后淡去；流量越大越亮。只有自己看得到。
- 过载时线框红色频闪，方块朝导线那面冒出细电弧，脉冲变红，伴一阵间断的“嗞嗞”声。
- 读到新方块时一声很轻的“哔”。
- 别人看到你读到新方块时，面罩射出一道淡黄光在方块正面扫一遍。

## Mk.II

Mk.II 不仅读取触及范围内的方块，还能读取视线方向 36 格内的方块。

Mk.II 的脉冲跑 36 格才淡，线框四角多一圈金色角标。

## 配方

<RecipesFor id="mio_icif:module/item_module_grid_telemetry" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_grid_telemetry_mk2" fallbackText="-" />
