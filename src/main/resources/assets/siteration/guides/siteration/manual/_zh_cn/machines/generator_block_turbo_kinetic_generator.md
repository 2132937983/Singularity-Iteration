---
navigation:
  title: "涡轮增压动能发电机"
  icon: siteration:generator/block_turbo_kinetic_generator
  parent: generators.md
  position: 33
item_ids:
  - siteration:generator/block_turbo_kinetic_generator
---

# 涡轮增压动能发电机

<Row>
  <BlockImage id="siteration:generator/block_turbo_kinetic_generator" scale="3" />
</Row>

## 功能

机器把正面方块提供的动能（KU）转换为 EU。
来自风力或水力动能发生机的 KU 按全效率转换。
来自其他来源的 KU 按较低效率转换，但仍高于基础动能发电机。
界面是电厂模拟屏：正面的动能源、按其转速转动的传动轴、发电机与 EU 输出，并显示输入负荷和每 KU 的 EU。

## 电力数据

| 项目 | 数值 |
|---|---|
| 输出电压等级 | HV (512 EU)；产出超过 512 EU/t 时为 EV (2,048 EU) |
| 产出 | 风力或水力动能发生机每 KU 0.85 EU，其他来源每 KU 0.35 EU |
| 动能输入 | 最多 2,000 KU/t (最多 1,700 EU/t) |
| 储能 | 200,000 EU |

这些数值由本版本的方块实体实测得出。

发电倍率（配置 GeneratorOutput）不为 1.0 时，EU 数值会改变。

## 使用步骤

1. 放置发电机，使其正面对着风力动能发生机背面。
2. 把 EV 导线连接到发电机（产出不超过 512 EU/t 时 HV 导线也可以）。

## 注意

- 电力包的大小随动能输入变化：风力或水力动能超过 602 KU/t、其他来源超过 1,462 KU/t（产出超过 512 EU/t）时变为 EV 包，HV 导线会熔毁，HV 机器会爆炸。

## 配方

<RecipesFor id="siteration:generator/block_turbo_kinetic_generator" fallbackText="-" />
