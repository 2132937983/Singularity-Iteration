---
navigation:
  title: "Barrel"
  icon: mio_icif:producer/block_barrel
  parent: machines.md
  position: 10
item_ids:
  - mio_icif:producer/block_barrel
  - mio_icif:normal/item_empty_mug
  - mio_icif:normal/item_brew
  - mio_icif:normal/item_youngster
  - mio_icif:normal/item_beer
  - mio_icif:normal/item_ale
  - mio_icif:normal/item_rum
  - mio_icif:normal/item_coffee_0
  - mio_icif:normal/item_coffee_1
  - mio_icif:normal/item_coffee_2
  - mio_icif:normal/item_red_mug
  - mio_icif:resource/item_coffee_bean
  - mio_icif:resource/item_coffee_dust
---

# Barrel

<Row>
  <BlockImage id="mio_icif:producer/block_barrel" scale="3" />
</Row>

## Function

The Barrel brews beer from wheat, Hops and water. The Barrel brews rum from sugar cane and water.
The beer changes to a stronger stage as the brew time increases. The Barrel uses no EU.

## Technical data

This block uses no EU.

## Procedure

1. Right-click the Barrel to open the GUI.
2. Put the ingredients and a Water Bucket into the slots.
3. Sneak and right-click the Barrel to see the brew progress.
4. Right-click the Barrel with a Stone Mug to collect the drink.

## Drinks

| Drink | How to make it |
|---|---|
| <ItemLink id="mio_icif:normal/item_brew" /> | Barrel, beer that has just started, or rum that is not ready |
| <ItemLink id="mio_icif:normal/item_youngster" /> | Barrel, beer after 12 s |
| <ItemLink id="mio_icif:normal/item_beer" /> | Barrel, 36 s later |
| <ItemLink id="mio_icif:normal/item_ale" /> | Barrel, 1 min 48 s later. Take it within 5 min 24 s: after that the barrel gives <ItemLink id="mio_icif:normal/item_beer" /> again, and after about 2.5 hours a spoiled drink |
| <ItemLink id="mio_icif:normal/item_rum" /> | Barrel with <ItemLink id="minecraft:sugar_cane" />, ready in less than 1 s. Gives fire resistance for 3 min |
| <ItemLink id="mio_icif:normal/item_coffee_0" /> | <ItemLink id="mio_icif:normal/item_empty_mug" />, <ItemLink id="mio_icif:resource/item_coffee_dust" /> and a water bucket |
| <ItemLink id="mio_icif:normal/item_coffee_1" /> | Smelt <ItemLink id="mio_icif:normal/item_coffee_0" /> |
| <ItemLink id="mio_icif:normal/item_coffee_2" /> | <ItemLink id="mio_icif:normal/item_coffee_1" />, sugar and milk |
| <ItemLink id="mio_icif:normal/item_red_mug" /> | <ItemLink id="mio_icif:normal/item_empty_mug" />, wheat and a water bucket |

- One water bucket fills one mug. You get the <ItemLink id="mio_icif:normal/item_empty_mug" /> back after you drink.
- A <ItemLink id="mio_icif:resource/item_coffee_bean" /> gives 1 <ItemLink id="mio_icif:resource/item_coffee_dust" /> by hand and 3 in the <ItemLink id="mio_icif:producer/block_powder_elc" />.
- Coffee and tea give haste and speed. Too much of them gives nausea and then wither.

## Recipe

<RecipesFor id="mio_icif:producer/block_barrel" fallbackText="-" />
