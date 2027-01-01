---
navigation:
  title: "双涡轮增压动能发电机"
  icon: mio_icif:generator/block_twin_turbo_kinetic_generator
  parent: generators.md
  position: 34
item_ids:
  - mio_icif:generator/block_twin_turbo_kinetic_generator
---

# 双涡轮增压动能发电机

<Row>
  <BlockImage id="mio_icif:generator/block_twin_turbo_kinetic_generator" scale="3" />
</Row>

## 功能

机器把正面方块提供的动能（KU）转换为 EU。
每个 KU 都换同样多的 EU，不管转轴由什么带动：风、水、蒸汽、热机还是电动机。
界面是电厂模拟屏：正面的动能源、按其转速转动的传动轴、发电机与 EU 输出，并显示输入负荷和每 KU 的 EU。

## 技术数据

<SiSpecs id="mio_icif:generator/block_twin_turbo_kinetic_generator" />

| 项目 | 数值 |
|---|---|
| 输出电压等级 | EV (2,048 EU)；动能超过 4,650 KU/t 时为 IV (8,192 EU) |

发电倍率（配置 GeneratorOutput）不为 1.0 时，EU 数值会改变。

## 使用步骤

1. 放置发电机，使其正面对着风力动能发生机背面。
2. 把 IV 导线连接到发电机（动能不超过 4,650 KU/t，或来源不是风力、水力时，EV 导线也可以）。

## 注意

- 机器的 KU 转 EU 比率高于涡轮增压动能发电机。
- 电力包的大小随动能输入变化：风力或水力动能超过 4,650 KU/t 时变为 IV 包，EV 导线会熔毁，EV 机器会爆炸。其他来源始终是 EV 包。没超过时每 tick 多发几个 EV 包。

## 配方

<RecipesFor id="mio_icif:generator/block_twin_turbo_kinetic_generator" fallbackText="-" />
