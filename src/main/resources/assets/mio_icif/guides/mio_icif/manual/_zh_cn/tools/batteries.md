---
navigation:
  title: "电池与充电背包"
  icon: mio_icif:normal/item_bat_lev0
  parent: tools.md
  position: 9
item_ids:
  - mio_icif:normal/item_bat_lev0
  - mio_icif:normal/item_lithium_battery
  - mio_icif:normal/item_advbat_lev0
  - mio_icif:normal/item_adv_lithium_battery
  - mio_icif:normal/item_crystal_lev0
  - mio_icif:normal/item_lapotron_crystal_lev0
  - mio_icif:normal/item_super_lapotron_crystal
  - mio_icif:normal/item_chargebat_lev0
  - mio_icif:normal/item_advchargebat_lev0
  - mio_icif:normal/item_crystal_chargebat_lev0
  - mio_icif:normal/item_lamacrystal_chargebat_lev0
  - mio_icif:normal/item_charging_super_lapotron_crystal
  - mio_icif:normal/item_thorium_battery
  - mio_icif:armor/item_armor_batpack
  - mio_icif:armor/item_armor_advbatpack
  - mio_icif:armor/item_armor_energypack
  - mio_icif:armor/item_armor_lappack
  - mio_icif:resource/item_energium_dust
---

# 电池与充电背包

<Row>
  <ItemImage id="mio_icif:normal/item_bat_lev0" scale="3" />
  <ItemImage id="mio_icif:normal/item_crystal_lev0" scale="3" />
  <ItemImage id="mio_icif:normal/item_lapotron_crystal_lev0" scale="3" />
  <ItemImage id="mio_icif:normal/item_lamacrystal_chargebat_lev0" scale="3" />
  <ItemImage id="mio_icif:armor/item_armor_lappack" scale="3" />
</Row>

电池把 EU 从一处带到另一处。充电背包是穿在胸部的电池。

## 容量与传输速度

传输速度是每 tick 最多充入或放出的 EU。"堆叠"是空电池一格能放几个。

| 电池 | 容量 | 传输速度 | 堆叠 |
|---|---|---|---|
| <ItemLink id="mio_icif:normal/item_bat_lev0" /> | 10,000 EU | 100 EU/t | 16 |
| <ItemLink id="mio_icif:normal/item_lithium_battery" /> | 50,000 EU | 128 EU/t | 16 |
| <ItemLink id="mio_icif:normal/item_advbat_lev0" /> | 100,000 EU | 256 EU/t | 16 |
| <ItemLink id="mio_icif:normal/item_adv_lithium_battery" /> | 200,000 EU | 128 EU/t | 16 |
| <ItemLink id="mio_icif:normal/item_crystal_lev0" /> | 1,000,000 EU | 2,048 EU/t | 16 |
| <ItemLink id="mio_icif:normal/item_lapotron_crystal_lev0" /> | 10,000,000 EU | 8,192 EU/t | 16 |
| <ItemLink id="mio_icif:normal/item_super_lapotron_crystal" /> | 100,000,000 EU | 8,192 EU/t | 16 |
| <ItemLink id="mio_icif:normal/item_chargebat_lev0" /> | 40,000 EU | 128 EU/t | 1 |
| <ItemLink id="mio_icif:normal/item_advchargebat_lev0" /> | 400,000 EU | 1,024 EU/t | 1 |
| <ItemLink id="mio_icif:normal/item_crystal_chargebat_lev0" /> | 4,000,000 EU | 8,192 EU/t | 1 |
| <ItemLink id="mio_icif:normal/item_lamacrystal_chargebat_lev0" /> | 40,000,000 EU | 32,768 EU/t | 1 |
| <ItemLink id="mio_icif:normal/item_charging_super_lapotron_crystal" /> | 400,000,000 EU | 8,192 EU/t | 1 |
| <ItemLink id="mio_icif:normal/item_thorium_battery" /> | 2,147,483,647 EU | 9 EU/t | 1 |

- 只有空电池能堆叠。带电的电池各占一格；一格放了两个以上时不能充电。
- <ItemLink id="mio_icif:normal/item_thorium_battery" />放在玩家物品栏里时，每 tick 自己充 9 EU。

## 给电池充电

- 储电方块的上方槽位，例如<ItemLink id="mio_icif:wiring/block_bat_box" />。
- 充电座，例如<ItemLink id="mio_icif:wiring/block_batbox_charger" />：站上去即可。
- 发电机的电池槽。

## 使用电池

- 放进机器的电池槽，机器会取用所需的 EU。
- 放进储电方块的下方槽位，电会放进方块。
- 手持单个电池右键，打开**自动充电**。电池会发光，并给你携带和穿戴的电动工具、电动护甲充电，饰品栏也算。再右键一次关闭。
- 自动充电不会给别的电池或充电背包充电。

## 充电背包

| 背包 | 容量 | 传输速度 |
|---|---|---|
| <ItemLink id="mio_icif:armor/item_armor_batpack" /> | 60,000 EU | 100 EU/t |
| <ItemLink id="mio_icif:armor/item_armor_advbatpack" /> | 600,000 EU | 1,000 EU/t |
| <ItemLink id="mio_icif:armor/item_armor_energypack" /> | 2,000,000 EU | 1,000 EU/t |
| <ItemLink id="mio_icif:armor/item_armor_lappack" /> | 20,000,000 EU | 2,500 EU/t |

- 穿在胸部。每次使用前，手中的电动工具都会先从背包补满电。
- 这种补充没有速率限制。表中的速率用于给背包充电和自动充电。
- 手持背包，潜行右键，开关它的自动充电。
- 每种背包都有 8 点护甲、2 点盔甲韧性。受击不耗电。

## 配方

<ItemLink id="mio_icif:producer/block_compressor_elc" />把 9 个<ItemLink id="mio_icif:resource/item_energium_dust" />压成<ItemLink id="mio_icif:normal/item_crystal_lev0" />。

<RecipesFor id="mio_icif:normal/item_bat_lev0" fallbackText="-" />

<RecipesFor id="mio_icif:normal/item_lithium_battery" fallbackText="-" />

<RecipesFor id="mio_icif:normal/item_advbat_lev0" fallbackText="-" />

<RecipesFor id="mio_icif:normal/item_adv_lithium_battery" fallbackText="-" />

<RecipesFor id="mio_icif:normal/item_lapotron_crystal_lev0" fallbackText="-" />

<RecipesFor id="mio_icif:normal/item_chargebat_lev0" fallbackText="-" />

<RecipesFor id="mio_icif:normal/item_advchargebat_lev0" fallbackText="-" />

<RecipesFor id="mio_icif:normal/item_crystal_chargebat_lev0" fallbackText="-" />

<RecipesFor id="mio_icif:normal/item_lamacrystal_chargebat_lev0" fallbackText="-" />

<RecipesFor id="mio_icif:armor/item_armor_batpack" fallbackText="-" />

<RecipesFor id="mio_icif:armor/item_armor_advbatpack" fallbackText="-" />

<RecipesFor id="mio_icif:armor/item_armor_energypack" fallbackText="-" />

<RecipesFor id="mio_icif:armor/item_armor_lappack" fallbackText="-" />
