---
navigation:
  title: "旧式基地构件"
  icon: mio_icif:bastion/wall_a
  parent: bastion.md
  position: 19
item_ids:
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
  - mio_icif:bastion/walk_open
  - mio_icif:bastion/walk_turn
  - mio_icif:bastion/corner_base
  - mio_icif:bastion/corner_mid
  - mio_icif:bastion/corner_lit
  - mio_icif:bastion/col_base
  - mio_icif:bastion/col_mid
  - mio_icif:bastion/col_lit
  - mio_icif:bastion/dais
  - mio_icif:bastion/spot
  - mio_icif:bastion/cradle
  - mio_icif:bastion/dock
  - mio_icif:bastion/gear_wall
  - mio_icif:bastion/magazine
  - mio_icif:bastion/door
  - mio_icif:bastion/gate
  - mio_icif:bastion/sky
  - mio_icif:bastion/landing
---

# 旧式基地构件

这是以前的基地用的大件。创造栏里不再列出，但它们照常工作，配方也在。
新建基地请用[基地方块](bastion.md)。切石机可以把大件换成新方块。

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
  <ItemImage id="mio_icif:bastion/walk_open" scale="2" />
  <ItemImage id="mio_icif:bastion/walk_turn" scale="2" />
  <ItemImage id="mio_icif:bastion/parapet" scale="2" />
  <ItemImage id="mio_icif:bastion/dais" scale="2" />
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

48 格内有你的武装库时，不用自己连：

- 空着的整备位会自己挂上一套还没有位置的战甲。
- 你放过东西，或者用遥控器取消过，它就不再自己挂。

## 停靠位

<Row>
  <ItemImage id="mio_icif:bastion/dock" scale="3" />
</Row>

停靠位是挂在墙上的整备位，给僚机用。点着墙面放，可以放得很高。

<RecipesFor id="mio_icif:bastion/dock" />

用法和整备位一样，它会自己挑武装库里靠后的战甲。看它的动作就知道僚机在哪里：

- 靴子被夹住，后背被托住：他在家。
- 卡爪张开：他正在回来。
- 都收起来：他在外面，或者这里没有安排战甲。

出发时，卡爪先松开，他往前迈出来再升空。
回来时，他倒着退进去。整备位里的僚机也是这样进出。

## 弹仓

<Row>
  <ItemImage id="mio_icif:bastion/magazine" scale="3" />
</Row>

弹仓把武装库里的六套装备挂在一个转鼓上。它自己不存东西，装备一直在武装库里。

<RecipesFor id="mio_icif:bastion/magazine" />

放在武装库 48 格以内，它会自己连上。

- 点正面那套：穿上。再点一下：停下。
- 点别的一套：转鼓把它转到正面。
- 正面是空位时点它：把身上这套放回武装库。

你穿着这座武装库的装备走近时，那一套的空位会自己转到正面。
没有人在旁边时，最需要整备的那套会转到正面。正面那套充电和修理更快。
穿上要耗武装库的电。
已经挂在机库里的套装还在机库，只有转到正面时才会出现在弹仓上。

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

取走之后，那一格会记住是哪一件。把它再放回来很容易：

- 空手点那个空格：身上的那件自己回到原位。
- 放别的东西进去：那一格就不再等原来那件。

48 格内有你的武装库时，器械壁归它管：

- 武装库给墙里的东西充电和修理。电不够分时，先给战甲，但总留四分之一给器械壁。
- 潜行 + 空手点一格：让这件东西跟着战甲走。

## 门和闸门

<Row>
  <ItemImage id="mio_icif:bastion/door" scale="3" />
  <ItemImage id="mio_icif:bastion/gate" scale="3" />
</Row>

小门和一块墙一样宽。主闸门有两块墙宽、两块墙高。它们都和墙接成一排。

<RecipesFor id="mio_icif:bastion/door" />

<RecipesFor id="mio_icif:bastion/gate" />

- 朝门走过去：自己打开，走过之后关上。只是路过，它不会开。
- 右键：一直开着。再点一下：恢复自动。
- 通红石信号：一直开着。
- 空手潜行右键：只给你和同队的人开。再点一下取消。

开到一半就能过。有玩家、僚机或动物在门里时，它不会关上。

## 会开的屋顶

<Row>
  <ItemImage id="mio_icif:bastion/sky" scale="3" />
</Row>

天门是一条屋顶，宽 4 格、长 12 格，中间能开 8 格。
几条并排放，会从中间向两头依次打开。

<RecipesFor id="mio_icif:bastion/sky" />

- 右键：打开或关上。
- 通红石信号：一直开着。

打开时，雨和日光都会进来。

你或同队的人飞向它时，它自己打开，过去之后关上。僚机和飞来的战甲也一样。

## 升降机

<Row>
  <ItemImage id="mio_icif:bastion/landing" scale="3" />
</Row>

每层楼板上放一个升降台，上下对齐，就是一部升降机，台面只有一个。
升降机停在栈桥旁边时，那一段用带口栈桥，栏杆上留了口。
洞口宽 6 格，楼层之间的空间要留空。

<RecipesFor id="mio_icif:bastion/landing" />

- 站在台面上跳一下：上一层。
- 站在台面上潜行：下一层。
- 右键没有台面的一层：把台面叫过来。
- 右键有台面的一层：去下一层。在最高层时回到最低层。
- 给某一层红石信号：台面去那一层。

每层都有盖板，人不会掉进井里。有东西挡着时，台面不动。

## 建一个八角大厅

不用数方块，最后一块墙会正好接上第一块。

1. 在地上放一块墙。
2. 点着它的一端，放第二块墙。
3. 点着第二块墙的末端，放转角柱。
4. 点着柱子的另一侧，放墙。
5. 重复第 2 到第 4 步，直到合拢。
6. 在上面再放一排墙，最后放环梁。
