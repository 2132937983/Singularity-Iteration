---
navigation:
  title: "电力动能发生机"
  icon: mio_icif:kugenerator/block_kinetic_generator_elc
  parent: generators.md
  position: 8
item_ids:
  - mio_icif:kugenerator/block_kinetic_generator_elc
---

# 电力动能发生机

<Row>
  <BlockImage id="mio_icif:kugenerator/block_kinetic_generator_elc" scale="3" />
</Row>

## 功能

机器把 EU 转换为动能（KU）。
马达槽位中的每个电动马达都使 KU 输出增加。
机器只从正面输出 KU。

## 技术数据

<SiSpecs id="mio_icif:kugenerator/block_kinetic_generator_elc" />

## 使用步骤

1. 放置机器，使其正面对着动能机器。
2. 把电动马达放入马达槽位。
3. 把导线连接到机器来供应 EU。
4. 把已充电的电池放入电池槽位作为备用电源。

## 注意

- 没有电动马达时，机器不产生 KU。
- 机器用 1 EU 产生 2 KU。动能发电机最多把这 2 KU 换回 0.9 EU，所以这条路线总是亏的。

## 配方

<RecipesFor id="mio_icif:kugenerator/block_kinetic_generator_elc" fallbackText="-" />
