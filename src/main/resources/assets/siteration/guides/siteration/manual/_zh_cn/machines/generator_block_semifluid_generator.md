---
navigation:
  title: "半流质发电机"
  icon: siteration:generator/block_semifluid_generator
  parent: generators.md
  position: 27
item_ids:
  - siteration:generator/block_semifluid_generator
---

# 半流质发电机

<Row>
  <BlockImage id="siteration:generator/block_semifluid_generator" scale="3" />
</Row>

## 功能

机器燃烧半流质燃料并产生 EU。
机器接受沼气、生物质、原油和柴油。
每种燃料的发电量不同。
机器是一台跟随电网的发动机：电网取多少就发多少，储电低于 90% 时再多补一些。储电满（98%）时停机，低于 60% 再启动，所以储电满时不耗燃料。
约 80% 负荷时每 EU 最省油（比满负荷再省 5%），负荷越低越费油。冷机只有 80% 的效率，水温到约 80 °C 才达到全效率。
界面是机舱监控台：每个气缸的排气温度、转速表、水温、油箱，以及负荷与排温的记录。

## 电力数据

| 项目 | 数值 |
|---|---|
| 输出电压等级 | LV (32 EU) |
| 输出 | 8 至 32 EU/t，按燃料 |
| 储能 | 32,000 EU |
| 燃料：沼气 | 0.5 mB/t → 16 EU/t (32 EU/mB) |
| 燃料：生物质 | 1 mB/t → 8 EU/t (8 EU/mB) |
| 燃料：原油 | 0.5 mB/t → 8 EU/t (16 EU/mB) |
| 燃料：柴油 | 0.25 mB/t → 32 EU/t (128 EU/mB) |

这些数值由本版本的方块实体实测得出。

发电倍率（配置 GeneratorOutput）不为 1.0 时，EU 数值会改变。燃料消耗不变。

## 使用步骤

1. 把 LV 导线连接到发电机。
2. 把燃料桶或燃料单元放入输入槽位。
3. 从输出槽位取出空容器。
4. 把电池放入电池槽位来充电。

## 配方

<RecipesFor id="siteration:generator/block_semifluid_generator" fallbackText="-" />
