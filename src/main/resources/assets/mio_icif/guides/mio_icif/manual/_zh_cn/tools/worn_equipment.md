---
navigation:
  title: "穿戴装备"
  icon: mio_icif:armor/item_armor_hazmat_helmet
  parent: tools.md
  position: 10
item_ids:
  - mio_icif:armor/item_armor_hazmat_helmet
  - mio_icif:armor/item_armor_hazmat_chestplate
  - mio_icif:armor/item_armor_hazmat_leggings
  - mio_icif:armor/item_armor_hazmat_boots
  - mio_icif:armor/item_armor_diving_mask
  - mio_icif:armor/item_armor_nightvision_goggles
  - mio_icif:armor/item_armor_jetpack_electric
  - mio_icif:armor/item_armor_advanced_jetpack
  - mio_icif:armor/item_soundproof_earmuffs
  - mio_icif:armor/item_armor_bronze_helmet
  - mio_icif:armor/item_armor_bronze_chestplate
  - mio_icif:armor/item_armor_bronze_leggings
  - mio_icif:armor/item_armor_bronze_boots
---

# 穿戴装备

<Row>
  <ItemImage id="mio_icif:armor/item_armor_hazmat_helmet" scale="3" />
  <ItemImage id="mio_icif:armor/item_armor_hazmat_chestplate" scale="3" />
  <ItemImage id="mio_icif:armor/item_armor_hazmat_leggings" scale="3" />
  <ItemImage id="mio_icif:armor/item_armor_hazmat_boots" scale="3" />
  <ItemImage id="mio_icif:armor/item_armor_diving_mask" scale="3" />
  <ItemImage id="mio_icif:armor/item_armor_nightvision_goggles" scale="3" />
  <ItemImage id="mio_icif:armor/item_armor_jetpack_electric" scale="3" />
  <ItemImage id="mio_icif:armor/item_soundproof_earmuffs" scale="3" />
</Row>

本页介绍纳米套装和量子套装以外的穿戴装备。套装见[量子套装升级](../suit/index.md)，充电背包见[电池与充电背包](batteries.md)。

## 防化服

| 部位 | 物品 |
|---|---|
| 头部 | <ItemLink id="mio_icif:armor/item_armor_hazmat_helmet" /> |
| 胸部 | <ItemLink id="mio_icif:armor/item_armor_hazmat_chestplate" /> |
| 腿部 | <ItemLink id="mio_icif:armor/item_armor_hazmat_leggings" /> |
| 脚部 | <ItemLink id="mio_icif:armor/item_armor_hazmat_boots" /> |

> **警告：** 四件全部穿上才有防护，只穿三件没有任何防护。

整套完全挡住这些伤害：

- 辐射：来自物品栏里的物品、反应堆、爆炸区域和辐射方块
- 火、岩浆和岩浆块
- 闪电和<ItemLink id="mio_icif:producer/block_tesla" />

它的护甲很低，和皮革差不多，不用电。整套量子套装也能完全挡住辐射，装有工作中的<ItemLink id="mio_icif:module/item_module_toxin_filter" />的整套纳米套装同样可以。

## 潜水面具与夜视镜

| 物品 | 储电 | 充电速率 | 耗电 |
|---|---|---|---|
| <ItemLink id="mio_icif:armor/item_armor_diving_mask" /> | 100,000 EU | 128 EU/t | 水下每恢复 1 tick 氧气用 15 EU |
| <ItemLink id="mio_icif:armor/item_armor_nightvision_goggles" /> | 400,000 EU | 200 EU/t | 佩戴时 1 EU/t |

<ItemLink id="mio_icif:armor/item_armor_diving_mask" />在水下补充你的氧气。这个功能可在奇点管理面板（点按左 Alt）里关闭。
<ItemLink id="mio_icif:armor/item_armor_nightvision_goggles" />有电时提供夜视。

## 喷气背包

| 喷气背包 | 储电 | 充电速率 | 飞行 | 悬浮 | 高度上限 |
|---|---|---|---|---|---|
| <ItemLink id="mio_icif:armor/item_armor_jetpack_electric" /> | 30,000 EU | 60 EU/t | 2 EU/t | 1 EU/t | Y 310 |
| <ItemLink id="mio_icif:armor/item_armor_advanced_jetpack" /> | 1,000,000 EU | 512 EU/t | 4 EU/t | 2 EU/t | 无 |

- 穿在胸部或放进 Curios 的背部栏位。按住跳跃键上升。
- 悬浮模式保持高度：跳跃键上升，潜行键下降。落地时悬浮模式自动关闭。
- 在指挥轮盘（按住 X）或奇点管理面板里切换模式。按键"切换喷气背包模式"默认没有绑定，需要时在按键设置里指定。
- <ItemLink id="mio_icif:armor/item_armor_advanced_jetpack" />还会朝你移动的方向推进，按疾跑键推得更猛。
- <ItemLink id="mio_icif:armor/item_armor_jetpack_electric" />的推力在接近上限的最后 25 格内逐渐减弱。
- 电量低于 5% 时推力变弱，请及时降落。喷气时没有摔落伤害。

## 耳罩与青铜盔甲

- <ItemLink id="mio_icif:armor/item_soundproof_earmuffs" />屏蔽机器的运转声和完工提示音。警报、爆炸和工具声仍能听到。戴在头部或 Curios 的头部栏位，不加护甲。
- 青铜盔甲的护甲值和铁盔甲相同。

## 配方

<RecipesFor id="mio_icif:armor/item_armor_hazmat_helmet" fallbackText="-" />

<RecipesFor id="mio_icif:armor/item_armor_hazmat_chestplate" fallbackText="-" />

<RecipesFor id="mio_icif:armor/item_armor_hazmat_leggings" fallbackText="-" />

<RecipesFor id="mio_icif:armor/item_armor_hazmat_boots" fallbackText="-" />

<RecipesFor id="mio_icif:armor/item_armor_diving_mask" fallbackText="-" />

<RecipesFor id="mio_icif:armor/item_armor_nightvision_goggles" fallbackText="-" />

<RecipesFor id="mio_icif:armor/item_armor_jetpack_electric" fallbackText="-" />

<RecipesFor id="mio_icif:armor/item_armor_advanced_jetpack" fallbackText="-" />

<RecipesFor id="mio_icif:armor/item_soundproof_earmuffs" fallbackText="-" />

<RecipesFor id="mio_icif:armor/item_armor_bronze_helmet" fallbackText="-" />

<RecipesFor id="mio_icif:armor/item_armor_bronze_chestplate" fallbackText="-" />

<RecipesFor id="mio_icif:armor/item_armor_bronze_leggings" fallbackText="-" />

<RecipesFor id="mio_icif:armor/item_armor_bronze_boots" fallbackText="-" />
