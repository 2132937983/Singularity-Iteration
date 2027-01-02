---
navigation:
  title: "堡垒构件"
  icon: mio_icif:bastion/wall_a
  parent: index.md
  position: 18
item_ids:
  - mio_icif:bastion/hull_light
  - mio_icif:bastion/hull_dark
  - mio_icif:bastion/deck_light
  - mio_icif:bastion/deck_dark
  - mio_icif:bastion/wall_a
  - mio_icif:bastion/wall_b
  - mio_icif:bastion/wall_c
  - mio_icif:bastion/wall_g
  - mio_icif:bastion/wall_r0
  - mio_icif:bastion/cells
  - mio_icif:bastion/window
  - mio_icif:bastion/parapet
  - mio_icif:bastion/beam
  - mio_icif:bastion/beam_lit
  - mio_icif:bastion/walk
  - mio_icif:bastion/walk_lit
  - mio_icif:bastion/walk_turn
  - mio_icif:bastion/corner_base
  - mio_icif:bastion/corner_mid
  - mio_icif:bastion/corner_lit
  - mio_icif:bastion/col_base
  - mio_icif:bastion/col_mid
  - mio_icif:bastion/col_lit
  - mio_icif:bastion/spot
---

# 堡垒构件

用这些构件在机器周围建大厅、竖井和栈桥。
构件只用来建造：不耗电，也不存东西。

## 普通方块

<Row>
  <ItemImage id="mio_icif:bastion/hull_light" scale="2" />
  <ItemImage id="mio_icif:bastion/hull_dark" scale="2" />
  <ItemImage id="mio_icif:bastion/deck_light" scale="2" />
  <ItemImage id="mio_icif:bastion/deck_dark" scale="2" />
</Row>

普通方块的花纹每 4 格一组，会一块接一块连下去。

## 模块

<Row>
  <ItemImage id="mio_icif:bastion/wall_a" scale="2" />
  <ItemImage id="mio_icif:bastion/wall_b" scale="2" />
  <ItemImage id="mio_icif:bastion/wall_c" scale="2" />
  <ItemImage id="mio_icif:bastion/wall_g" scale="2" />
  <ItemImage id="mio_icif:bastion/wall_r0" scale="2" />
  <ItemImage id="mio_icif:bastion/cells" scale="2" />
  <ItemImage id="mio_icif:bastion/window" scale="2" />
</Row>

<Row>
  <ItemImage id="mio_icif:bastion/corner_base" scale="2" />
  <ItemImage id="mio_icif:bastion/corner_mid" scale="2" />
  <ItemImage id="mio_icif:bastion/corner_lit" scale="2" />
  <ItemImage id="mio_icif:bastion/beam" scale="2" />
  <ItemImage id="mio_icif:bastion/beam_lit" scale="2" />
</Row>

<Row>
  <ItemImage id="mio_icif:bastion/walk" scale="2" />
  <ItemImage id="mio_icif:bastion/walk_lit" scale="2" />
  <ItemImage id="mio_icif:bastion/walk_turn" scale="2" />
  <ItemImage id="mio_icif:bastion/parapet" scale="2" />
  <ItemImage id="mio_icif:bastion/spot" scale="2" />
</Row>

一个模块占很多格，但它只是一件物品。
点一下放好，挖一下收回。

## 怎样得到

只要记两个配方，其余都用切石机换。

1. 用铁板和石头合成堡垒外壳板。
2. 用外壳板合成整备墙板。
3. 把任意一种普通方块放进切石机，换成另一种。
4. 把任意一种模块放进切石机，换成另一种。

<RecipesFor id="mio_icif:bastion/hull_light" />

<RecipesFor id="mio_icif:bastion/wall_a" />

## 怎样放置

点击之前，轮廓线会显示模块的位置。蓝色表示放得下，红色表示有东西挡住。

- 放在地上：模块正面朝着你。
- 贴着普通墙面放：模块背对那面墙。
- 点着墙的一端放墙：沿直线接下去。
- 点着墙的一端放转角柱：转 45 度角。潜行时不转。
- 点着墙顶放：和下面的模块对齐。
- 点着墙的正面放栈桥：栈桥贴着墙，高度就是你指的那一格。

## 建一个八角大厅

不用数方块，最后一块墙会正好接上第一块。

1. 在地上放一块墙。
2. 点着它的一端，放第二块墙。
3. 点着第二块墙的末端，放转角柱。
4. 点着柱子的另一侧，放墙。
5. 重复第 2 到第 4 步，直到合拢。
6. 在上面再放一排墙，最后放环梁。

## 灯光

带灯的模块会照亮周围的模块，墙上看得出灯在哪里。
光只从墙的正面进出，不会漏到墙的另一边。
