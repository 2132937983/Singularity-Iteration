---
navigation:
  title: "Worn Equipment"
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

# Worn Equipment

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

This page covers worn equipment that is not part of the nano or quantum suit. For those see the chapter [Quantum suit upgrades](../suit/index.md). For energy packs see [Batteries and Energy Packs](batteries.md).

## Hazmat suit

| Slot | Item |
|---|---|
| Head | <ItemLink id="mio_icif:armor/item_armor_hazmat_helmet" /> |
| Chest | <ItemLink id="mio_icif:armor/item_armor_hazmat_chestplate" /> |
| Legs | <ItemLink id="mio_icif:armor/item_armor_hazmat_leggings" /> |
| Feet | <ItemLink id="mio_icif:armor/item_armor_hazmat_boots" /> |

> **WARNING:** The suit protects only when you wear all four pieces. Three pieces protect against nothing.

The full suit stops this damage completely:

- radiation: from items in your inventory, reactors, blast zones and radiating blocks
- fire, lava and magma blocks
- lightning and the <ItemLink id="mio_icif:producer/block_tesla" />

It is weak armour, about as good as leather. It needs no EU. A full quantum suit also stops all radiation, and so does a full nano suit with a working <ItemLink id="mio_icif:module/item_module_toxin_filter" />.

## Diving mask and night vision goggles

| Item | Storage | Charge rate | Use |
|---|---|---|---|
| <ItemLink id="mio_icif:armor/item_armor_diving_mask" /> | 100,000 EU | 128 EU/t | 15 EU for each tick of air under water |
| <ItemLink id="mio_icif:armor/item_armor_nightvision_goggles" /> | 400,000 EU | 200 EU/t | 1 EU/t while worn |

The <ItemLink id="mio_icif:armor/item_armor_diving_mask" /> fills your air again while you are under water. You can switch this function off in the Singularity panel (tap Left Alt).
The <ItemLink id="mio_icif:armor/item_armor_nightvision_goggles" /> give night vision as long as they have EU.

## Jetpacks

| Jetpack | Storage | Charge rate | Flying | Hovering | Ceiling |
|---|---|---|---|---|---|
| <ItemLink id="mio_icif:armor/item_armor_jetpack_electric" /> | 30,000 EU | 60 EU/t | 2 EU/t | 1 EU/t | Y 310 |
| <ItemLink id="mio_icif:armor/item_armor_advanced_jetpack" /> | 1,000,000 EU | 512 EU/t | 4 EU/t | 2 EU/t | none |

- Wear it on the chest or in the Curios back slot. Hold Jump to climb.
- Hover mode keeps the height. Jump climbs, Sneak goes down. When you touch the ground, hover mode switches itself off.
- Change the mode in the command wheel (hold X) or in the Singularity panel. The key "Toggle Jetpack Mode" has no default; set one in the controls if you want it.
- The <ItemLink id="mio_icif:armor/item_armor_advanced_jetpack" /> also pushes you in the direction that you move. The sprint key makes this push stronger.
- The thrust of the <ItemLink id="mio_icif:armor/item_armor_jetpack_electric" /> fades over the last 25 blocks below its ceiling.
- Below 5 % charge the thrust gets weak: land in time. There is no fall damage while the jetpack pushes.

## Earmuffs and bronze armor

- <ItemLink id="mio_icif:armor/item_soundproof_earmuffs" /> mute the running noise of machines and the sound of a finished job. You still hear alarms, explosions and tools. Wear them on the head or in the Curios head slot; they give no armour.
- Bronze armor protects as well as iron armor.

## Recipe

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
