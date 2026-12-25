---
navigation:
  title: "Batteries and Energy Packs"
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

# Batteries and Energy Packs

<Row>
  <ItemImage id="mio_icif:normal/item_bat_lev0" scale="3" />
  <ItemImage id="mio_icif:normal/item_crystal_lev0" scale="3" />
  <ItemImage id="mio_icif:normal/item_lapotron_crystal_lev0" scale="3" />
  <ItemImage id="mio_icif:normal/item_lamacrystal_chargebat_lev0" scale="3" />
  <ItemImage id="mio_icif:armor/item_armor_lappack" scale="3" />
</Row>

A battery carries EU from one place to another. An energy pack is a battery that you wear on the chest.

## Capacity and transfer rate

The transfer rate is the most EU that the item takes or gives in one tick. "Stack" is how many empty ones fit into one slot.

| Battery | Capacity | Transfer rate | Stack |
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

- Only empty batteries stack. A battery with charge takes one slot, and a stack of more than one cannot be charged.
- The <ItemLink id="mio_icif:normal/item_thorium_battery" /> charges itself with 9 EU/t while a player carries it.

## Charge a battery

- The top slot of an energy storage block, for example the <ItemLink id="mio_icif:wiring/block_bat_box" />.
- A charging pad, for example the <ItemLink id="mio_icif:wiring/block_batbox_charger" />: stand on it.
- The battery slot of a generator.

## Use a battery

- Put it into the battery slot of a machine. The machine takes the EU that it needs.
- Put it into the bottom slot of an energy storage block to empty it into the block.
- Right-click with a single battery to switch **auto-charge** on. The battery then shines, and it charges the electric tools and the electric armour that you carry or wear, also in accessory slots. Right-click again to switch it off.
- Auto-charge never fills another battery or an energy pack.

## Energy packs

| Pack | Capacity | Transfer rate |
|---|---|---|
| <ItemLink id="mio_icif:armor/item_armor_batpack" /> | 60,000 EU | 100 EU/t |
| <ItemLink id="mio_icif:armor/item_armor_advbatpack" /> | 600,000 EU | 1,000 EU/t |
| <ItemLink id="mio_icif:armor/item_armor_energypack" /> | 2,000,000 EU | 1,000 EU/t |
| <ItemLink id="mio_icif:armor/item_armor_lappack" /> | 20,000,000 EU | 2,500 EU/t |

- Wear it on the chest. Before each use, the electric tool in your hand is refilled from the pack.
- This refill has no rate limit. The rate in the table is for charging the pack and for auto-charge.
- Sneak and right-click with the pack in your hand to switch its auto-charge on or off.
- Every pack gives 8 armour and 2 armour toughness. A hit costs no EU.

## Recipe

The <ItemLink id="mio_icif:producer/block_compressor_elc" /> presses 9 <ItemLink id="mio_icif:resource/item_energium_dust" /> into an <ItemLink id="mio_icif:normal/item_crystal_lev0" />.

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
