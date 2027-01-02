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

# 堡垒构件

用这些构件在机器周围建大厅、竖井和栈桥。
构件都不耗电。存东西的只有两种：整备位存一套装备，器械壁存武器和工具。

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

### 让器械跟着战甲走

跟着哪套战甲？是你身上穿的那套。没穿时，是优先整备的那套。

- 一套战甲最多带四件。同一件东西可以跟着好几套。
- 召唤那套战甲时，它们一起飞来。战甲穿好时正好到。
- 第一件到手里，其余的进背包的空格。不会挤走别的东西。
- 送战甲回家时，它们也回到原来的格子。下次还到快捷栏的同一格。
- 换另一套战甲时，上一套带来的东西自己回家。
- 战甲从不等器械。缺了什么，提示里会说是哪一件、为什么。

没有战甲的架位也能带东西，那就是一组工具。在武装库里把空架位设为优先，再点要带的器械。

那件东西不在墙里时怎么办？继续潜行点它，可以换规则：

- 普通的东西：先是“带普通的同款”，再点是“用途相同的也行”，再点是“只要这一件”，再点就不带了。
- 有附魔的东西：先是“只要这一件”，再点是“附魔不比它差的也行”，再点就不带了。
- 有名字或改装过的东西：只要这一件，再点就不带了。

有附魔、名字、模块或其他改动的东西，武装库从不擅自拿去代替别的。
缺了一件、又正好有这样的东西能用时，提示里会说出它的名字。潜行点它一下，就算你答应了。再点一下收回。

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

## 晶格视界

[晶格视界](lattice.md)让你看清基地里哪些东西是你的。按住指挥轮盘键（X），翻到“装备”页就能选。你的战甲、器械、门和僚机保持原来的颜色，隔着墙也看得到。

看着其中一件，右键。标签上写着会发生什么。

- 战甲：飞过来穿上。需要配对过的遥控器。
- 潜行 + 右键战甲：武装库先给它充电和修理。再做一次就取消。
- 僚机：召回。
- 器械壁里的武器或工具：飞到你手上。
- 器械壁里留着的空格：身上的那件回到原位。
- 潜行 + 右键器械：跟着战甲走，或者换规则。标签上写着这一下会做什么。
- 小门、闸门、天门：打开，和站在门前右键一样。

每套战甲有一条线连到它的武装库。正在充电或修理时，线上有一个小十字在走。
战甲下面的短线是电量。

会动的东西，视界会先画出它要去哪里。实线是现在的位置，虚线是终点。旁边写着还要几秒。

- 门、闸门和天门：门扇要停在哪里。
- 升降机：台面要到哪一层。
- 弹仓：哪套战甲会转到正面。
- 飞来的战甲部件：剩下的路线，一共几件。
- 返航的僚机：飞行路线和停靠的工位。

一直看着门、天门或工位，地上会画出它需要的空间。
武装库的标签写着进电多少、正在整备几件、还要多久。

## 现成的四座建筑

不想自己设计，就让[蓝图建造机](machines/producer_block_blueprint_builder.md)来建。

1. 在蓝图建造机里打开“结构库”。
2. 选一座：整备间（小）、整备厅（中）、枪膛（大）、武装基地（旗舰）。
3. 摆好位置，把材料放进军械库资材接口，开始建造。

一块墙在材料里只算一件，无人机一次就放好整块。
建筑里没有武装库。把你自己的放在旁边，整备位、停靠位、弹仓和器械壁会自己连上。

<GameScene zoom="2" interactive={true}>
  <SiStructure id="mio_icif:bastion_room" />
</GameScene>

<SiStructureInfo id="mio_icif:bastion_room" />

<GameScene zoom="1.2" interactive={true}>
  <SiStructure id="mio_icif:bastion_hall" />
</GameScene>

<SiStructureInfo id="mio_icif:bastion_hall" />

枪膛和武装基地都有 32 格宽，在结构库和 JEI 的“多方块结构”里能转着看。

武装基地分成几个地方：

- 大厅：下面六个整备位，上面四个停靠位，中间是能开的屋顶。
- 指挥室：在大厅后面，从栈桥进去，隔着窗能看到整个大厅。武装库放在这里的亮色地板上。
- 设备间：在指挥室下面，放储电和发电机器。
- 闸室：在大厅前面，外面有一道主闸门。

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

灯会看情况：

- 没有人：灯光调暗，省得晃眼。
- 有人或僚机走近：附近的灯亮起来，离开一会儿后再暗下去。
- 正在充电、修理、等僚机回来，或者正在穿战甲：那里最亮。

这只是画面。方块的实际亮度不变，不会因此刷怪。
不喜欢的话，在设置里关掉“堡垒灯光响应”。
