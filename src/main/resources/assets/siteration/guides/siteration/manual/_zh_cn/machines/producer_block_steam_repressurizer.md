---
navigation:
  title: "蒸汽再加压机"
  icon: siteration:producer/block_steam_repressurizer
  parent: machines.md
  position: 63
item_ids:
  - siteration:producer/block_steam_repressurizer
---

# 蒸汽再加压机

<Row>
  <BlockImage id="siteration:producer/block_steam_repressurizer" scale="3" />
</Row>

## 功能

蒸汽再加压机利用热量（HU）增加蒸汽或过热蒸汽的体积。
输出为普通蒸汽。过热蒸汽产出两倍，因为产生它也要两倍的热量。
机器从正面以外的所有面获取热量。

## 电力数据

| 项目 | 数值 |
|---|---|
| 蒸汽 | 10 mB + 1 HU → 10 mB |
| 过热蒸汽 | 10 mB + 1 HU → 20 mB |

该方块不使用EU。

## 使用步骤

1. 把热能发生器贴在机器的侧面。
2. 把蒸汽或过热蒸汽泵入机器。
3. 在正面或背面放置储罐，收集输出蒸汽。

## 配方

<RecipesFor id="siteration:producer/block_steam_repressurizer" fallbackText="-" />
