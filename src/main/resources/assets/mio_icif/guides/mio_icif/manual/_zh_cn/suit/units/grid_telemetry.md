---
navigation:
  title: "电网遥测传感器"
  icon: mio_icif:module/item_module_grid_telemetry
  parent: suit/index.md
  position: 21
item_ids:
  - mio_icif:module/item_module_grid_telemetry
  - mio_icif:module/item_module_grid_telemetry_mk2
---

# 电网遥测传感器

<ItemImage id="mio_icif:module/item_module_grid_telemetry" scale="3" />

## 功能

显示视线方块与所在区块的电压等级和 EU 流量。
附近没有电网时待命。

## 数据

| 项目 | 数值 |
|---|---|
| 部位 | 头盔 / 护腿 |
| 战甲 | 量子 |
| 舱容 | 1 |
| 学科 | 工程 |
| 耗电 | 4 EU/t |
| 何时工作 | 附近有电网时 |
| 显示 | 需要纳米或量子头盔 |

| 指标 | Mk.I | Mk.II | 谐振级 |
|---|---|---|---|
| 读取距离 | 24 格 | 36 格 | 48 格 |

## 使用步骤

1. 看向读取距离内的机器或导线。
2. 读取准星左侧的“电网”面板。
3. 面板变红并显示“过载”时更换导线。

## 看得到的样子

- 每次读取，一道黄色脉冲沿相连的导线跑开。只有自己看得到。流量越大越亮。
- 详细视图显示所在区块的最高电压等级，以及每刻发电与用电的 EU。

## 配方

<RecipesFor id="mio_icif:module/item_module_grid_telemetry" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_grid_telemetry_mk2" fallbackText="-" />
