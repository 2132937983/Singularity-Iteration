---
navigation:
  title: "涡轮增压动能发电机"
  icon: mio_icif:generator/block_turbo_kinetic_generator
  parent: generators.md
  position: 33
item_ids:
  - mio_icif:generator/block_turbo_kinetic_generator
---

# 涡轮增压动能发电机

<Row>
  <BlockImage id="mio_icif:generator/block_turbo_kinetic_generator" scale="3" />
</Row>

## 功能

机器把正面方块提供的动能（KU）转换为 EU。
来自风力或水力动能发生机的 KU 按全效率转换。
来自其他来源的 KU 按较低效率转换，但仍高于基础动能发电机。电力动能发生机的 KU 固定按每 KU 0.24 EU 转换。
界面是电厂模拟屏：正面的动能源、按其转速转动的传动轴、发电机与 EU 输出，并显示输入负荷和每 KU 的 EU。

## 技术数据

<SiSpecs id="mio_icif:generator/block_turbo_kinetic_generator" />

| 项目 | 数值 |
|---|---|
| 输出电压等级 | HV (512 EU)；动能超过 602 KU/t 时为 EV (2,048 EU) |

发电倍率（配置 GeneratorOutput）不为 1.0 时，EU 数值会改变。

## 使用步骤

1. 放置发电机，使其正面对着风力动能发生机背面。
2. 把 EV 导线连接到发电机（动能不超过 602 KU/t 时 HV 导线也可以）。

## 注意

- 电力包的大小随动能输入变化：风力或水力动能超过 602 KU/t、电力动能超过 1,462 KU/t 时变为 EV 包，HV 导线会熔毁，HV 机器会爆炸。其他来源始终是 HV 包。没超过时每 tick 多发几个 HV 包。

## 配方

<RecipesFor id="mio_icif:generator/block_turbo_kinetic_generator" fallbackText="-" />
