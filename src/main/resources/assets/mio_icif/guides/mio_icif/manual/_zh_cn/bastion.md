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
  - mio_icif:bastion/cradle
  - mio_icif:bastion/gear_wall
---

# 堡垒构件

用这些构件在机器周围建大厅、竖井和栈桥。
构件只用来建造：不耗电，也不存东西。只有两种例外：整备位存一套装备，器械壁存武器和工具。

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

点击之前，轮廓线会显示模块的位置。白色表示放得下，红色表示有东西挡住。

- 放在地上：模块正面朝着你。
- 贴着普通墙面放：模块背对那面墙。
- 点着墙的一端放墙：沿直线接下去。
- 点着墙的一端放转角柱：转 45 度角。潜行时不转。
- 点着墙顶放：和下面的模块对齐。
- 点着墙的正面放栈桥：栈桥贴着墙，高度就是你指的那一格。

## 整备位

<Row>
  <ItemImage id="mio_icif:bastion/cradle" scale="3" />
</Row>

整备位挂着一套盔甲和两件手持物品。你站到它前面，它把盔甲一件件装到你身上。

<RecipesFor id="mio_icif:bastion/cradle" />

- 拿着盔甲、武器或工具点它：放上去，原来那件退给你。
- 空手点它：穿上。再点一下：停下，还没穿上的部件回到整备位。
- 整备位空着时空手点它：把身上的装备放回去。
- 拿武装库遥控器点它：显示那座武装库里的一套。再点换下一套，潜行点取消。

整备位自己的装备穿脱都不耗电。显示武装库套装时，穿上要耗那座武装库的电。

穿的时候可以走动。离开 6 格以外，还没穿上的部件会回到整备位。
离得远时用遥控器召唤，盔甲会飞过来。

## 器械壁

<Row>
  <ItemImage id="mio_icif:bastion/gear_wall" scale="3" />
</Row>

器械壁有三格，放武器和工具。它和别的墙一样接成一排。你走近时卷帘自己打开。

<RecipesFor id="mio_icif:bastion/gear_wall" />

- 空手点一格：东西送到你手里，大约一秒。
- 拿着武器或工具点空格：放进去。
- 拿着武器或工具点有东西的格：两件互换。

东西到你手里之前一直算在墙里。走到 6 格以外，它会回到原来那一格。
战斗中半秒就送到。
只有主人能存取。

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
