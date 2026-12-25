---
navigation:
  title: "大型物质生成机核心"
  icon: mio_icif:producer/block_large_fabricator_core
  parent: machines.md
  position: 34
item_ids:
  - mio_icif:producer/block_large_fabricator_core
---

# 大型物质生成机核心

<Row>
  <BlockImage id="mio_icif:producer/block_large_fabricator_core" scale="3" />
</Row>

## 功能

大型物质生成机核心是多方块结构的中心。6个面都必须接触模块。
结构至少需要1个输入模块（IV）和1个储罐模块。废料输入模块最多1个。
核心把输入模块的EU转化为UU物质，并存入储罐模块。

## 技术数据

<SiSpecs id="mio_icif:producer/block_large_fabricator_core" />

该方块不使用EU。

## 使用步骤

1. 放置大型物质生成机核心。
2. 在核心的6个面上各放置1个模块。
3. 将IV导线连接到输入模块。
4. 用管道从储罐模块取出UU物质。

## 注意

- 界面画出核心和六个面上的模块，以及每个模块的电量、储量或废料价值。缺少模块的面会闪烁红色提示，结构不完整时写明组装要求。

## 结构

拖动视图可旋转。下方列表给出所需方块及其规则。JEI 的“多方块结构”分类中也有相同的建造图。

<GameScene zoom="4" interactive={true}>
  <SiStructure id="mio_icif:large_fabricator" />
</GameScene>

<SiStructureInfo id="mio_icif:large_fabricator" />

## 配方

<RecipesFor id="mio_icif:producer/block_large_fabricator_core" fallbackText="-" />
