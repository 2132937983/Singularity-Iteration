---
navigation:
  title: "动能发电机"
  icon: mio_icif:generator/block_kinetic_generator
  parent: generators.md
  position: 18
item_ids:
  - mio_icif:generator/block_kinetic_generator
---

# 动能发电机

<Row>
  <BlockImage id="mio_icif:generator/block_kinetic_generator" scale="3" />
</Row>

## 功能

机器把动能（KU）转换为 EU。
机器从正面相邻的方块接收 KU。风力或水力动能发生机的 KU 比其他来源产生更多 EU。电力动能发生机的 KU 固定按每 KU 0.24 EU 转换。
界面是电厂模拟屏：正面的动能源、按其转速转动的传动轴、发电机与 EU 输出，并显示输入负荷和每 KU 的 EU。

## 技术数据

<SiSpecs id="mio_icif:generator/block_kinetic_generator" />

| 项目 | 数值 |
|---|---|
| 输出电压等级 | MV (128 EU)；动能超过 512 KU/t 时为 HV (512 EU) |

发电倍率（配置 GeneratorOutput）不为 1.0 时，EU 数值会改变。

## 使用步骤

1. 放置发电机，使其正面对着风力动能发生机背面。
2. 把 HV 导线连接到发电机（动能不超过 512 KU/t 时 MV 导线也可以）。

## 注意

- 电力包的大小随动能输入变化：风力、水力或电力动能超过 512 KU/t、其他来源超过 819 KU/t 时变为 HV 包，MV 导线会熔毁，MV 机器会爆炸。没超过时每 tick 多发几个 MV 包。

## 配方

<RecipesFor id="mio_icif:generator/block_kinetic_generator" fallbackText="-" />
