---
navigation:
  title: "进阶半流质发电机"
  icon: mio_icif:generator/block_advanced_semifluid_generator
  parent: generators.md
  position: 2
item_ids:
  - mio_icif:generator/block_advanced_semifluid_generator
---

# 进阶半流质发电机

<Row>
  <BlockImage id="mio_icif:generator/block_advanced_semifluid_generator" scale="3" />
</Row>

## 功能

机器燃烧半流质燃料（沼气、生物质、原油、柴油）并产生 EU。
每种燃料每 mB 的发电量是半流质发电机的 1.25 倍。
机器接受这些燃料的桶、单元和其他容器。
机器是一台跟随电网的发动机：电网取多少就发多少，储电低于 90% 时再多补一些。储电满（98%）时停机，低于 60% 再启动，所以储电满时不耗燃料。
约 80% 负荷时每 EU 最省油，比满负荷省 8%。负荷再低也不会比满负荷更费油。水温到约 80 °C 后，同样的燃料多发 10% EU，冷机则是额定值。
界面是机舱监控台：每个气缸的排气温度、转速表、水温、油箱，以及负荷与排温的记录。

## 技术数据

<SiSpecs id="mio_icif:generator/block_advanced_semifluid_generator" />

| 项目 | 数值 |
|---|---|
| 燃料：沼气 | 0.9 mB/t → 54 EU/t (60 EU/mB) |
| 燃料：生物质 | 3.6 mB/t → 54 EU/t (15 EU/mB) |
| 燃料：原油 | 1.8 mB/t → 54 EU/t (30 EU/mB) |
| 燃料：柴油 | 0.225 mB/t → 54 EU/t (240 EU/mB) |

发电倍率（配置 GeneratorOutput）不为 1.0 时，EU 数值会改变。燃料消耗不变。

## 使用步骤

1. 把 MV 导线连接到发电机。
2. 把燃料桶或燃料单元放入输入槽位。
3. 从输出槽位取出空容器。
4. 把电池放入电池槽位来充电。

## 配方

<RecipesFor id="mio_icif:generator/block_advanced_semifluid_generator" fallbackText="-" />
