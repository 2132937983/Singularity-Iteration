---
navigation:
  title: "维度石油钻机核心"
  icon: siteration:oilrig/block_dimension_oil_rig_core
  parent: heavy.md
  position: 0
item_ids:
  - siteration:oilrig/block_dimension_oil_rig_core
---

# 维度石油钻机核心

<Row>
  <BlockImage id="siteration:oilrig/block_dimension_oil_rig_core" scale="3" />
</Row>

## 功能

维度石油钻机核心控制更大的石油钻机。钻头绕核心螺旋移动，没有区域限制。
钻机使用与石油钻机相同的模块。每个方块产出更多原油，并消耗更多EU。

## 电力数据

| 项目 | 数值 |
|---|---|
| 储能 | 200,000 EU |

这些数值由本版本的方块实体实测得出。

## 使用步骤

1. 放置核心，在同层四周放八个模块，并在上方叠两个模块。
2. 在下一层距核心两格处放一圈十六个模块。
3. 在顶部叠四个钛制钻机框架，第三个框架四周各加一个。
4. 在核心层四个方向距核心三格处各放一个框架。
5. 在核心上一层四个方向距核心两格处各放一个框架。
6. 把HV导线连接到输入模块。

## 注意

- 结构至少需要一个输入模块和一个储油模块。

> **警告：** 钻头摧毁路径上的方块，且不掉落物品。钻探区域无限扩大。


## 结构

拖动视图可旋转。下方列表给出所需方块及其规则。JEI 的“多方块结构”分类中也有相同的建造图。

<GameScene zoom="2" interactive={true}>
  <SiStructure id="siteration:dimension_oil_rig" />
</GameScene>

<SiStructureInfo id="siteration:dimension_oil_rig" />

## 配方

<RecipesFor id="siteration:oilrig/block_dimension_oil_rig_core" fallbackText="-" />
