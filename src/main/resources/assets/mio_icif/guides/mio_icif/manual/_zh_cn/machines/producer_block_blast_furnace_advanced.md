---
navigation:
  title: "进阶钛合金高炉"
  icon: mio_icif:producer/block_blast_furnace_advanced
  parent: machines.md
  position: 7
item_ids:
  - mio_icif:producer/block_blast_furnace_advanced
---

# 进阶钛合金高炉

<Row>
  <BlockImage id="mio_icif:producer/block_blast_furnace_advanced" scale="3" />
</Row>

## 功能

进阶钛合金高炉利用热量（HU）和压缩空气，加工高炉配方。
本高炉比高炉更快。本高炉只从正面获取热量。

## 技术数据

<SiSpecs id="mio_icif:producer/block_blast_furnace_advanced" />

该方块不使用EU。

## 使用步骤

1. 把热能发生器贴在高炉正面。
2. 把压缩空气单元放入空气槽位。
3. 把输入物品放入输入槽位，等待高炉升温。
4. 从输出槽位取出产物和空单元。

## 注意

- 红石信号使高炉保持高温，并暂停加工。
- 本高炉把铁锭炼成精炼铁锭需要 22.5 秒，用铁矿石或铁粉需要 9.4 秒。每 tick 使用 1 mB 压缩空气。
- 连续运转时最多快 25%，每个铁锭用的空气也随之减少。

## 热源摆放

拖动视图可旋转。下方列表给出所需方块及其规则。JEI 的“多方块结构”分类中也有相同的建造图。

<GameScene zoom="5" interactive={true}>
  <SiStructure id="mio_icif:blast_furnace" />
</GameScene>

<SiStructureInfo id="mio_icif:blast_furnace" />

## 配方

<RecipesFor id="mio_icif:producer/block_blast_furnace_advanced" fallbackText="-" />
