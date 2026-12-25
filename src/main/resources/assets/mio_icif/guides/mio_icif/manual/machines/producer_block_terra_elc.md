---
navigation:
  title: "Terraformer"
  icon: mio_icif:producer/block_terra_elc
  parent: machines.md
  position: 65
item_ids:
  - mio_icif:producer/block_terra_elc
  - mio_icif:env_template/evt_empty
  - mio_icif:env_template/evt_cultivation
  - mio_icif:env_template/evt_irrigation
  - mio_icif:env_template/evt_desert
  - mio_icif:env_template/evt_chilling
  - mio_icif:env_template/evt_flatification
  - mio_icif:env_template/evt_mushroom
---

# Terraformer

<Row>
  <BlockImage id="mio_icif:producer/block_terra_elc" scale="3" />
</Row>

## Function

The Terraformer uses EU to change the terrain around the machine with a Terraformer Template.
Templates include Cultivation, Desert, Irrigation, Chilling, Flatification and Mushroom.
The machine has no GUI. The default radius is 128 blocks. The server configuration sets the radius.

## Templates

| Template | What it does |
|---|---|
| <ItemLink id="mio_icif:env_template/evt_cultivation" /> | Turns desert into grass and plants |
| <ItemLink id="mio_icif:env_template/evt_irrigation" /> | Brings water and makes plants grow |
| <ItemLink id="mio_icif:env_template/evt_desert" /> | Turns the land into desert |
| <ItemLink id="mio_icif:env_template/evt_chilling" /> | Cools the land: snow and ice |
| <ItemLink id="mio_icif:env_template/evt_flatification" /> | Flattens the land |
| <ItemLink id="mio_icif:env_template/evt_mushroom" /> | Turns the land into a mushroom field |

All of them are made from the <ItemLink id="mio_icif:env_template/evt_empty" />, which does nothing itself.

## Technical data

<SiSpecs id="mio_icif:producer/block_terra_elc" />

## Procedure

1. Place the Terraformer in the center of the area to change.
2. Connect an HV cable to the machine.
3. Right-click the machine with a template to insert the template.
4. Sneak and right-click the machine to remove the template.

## Notes

> **WARNING:** The terrain changes are permanent. Test the template in an area without buildings.

- A redstone signal stops the machine.

> **WARNING:** The machine explodes on overvoltage above HV.

## Recipe

<RecipesFor id="mio_icif:producer/block_terra_elc" fallbackText="-" />
