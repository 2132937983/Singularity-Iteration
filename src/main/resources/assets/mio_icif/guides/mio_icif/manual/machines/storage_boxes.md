---
navigation:
  title: "Storage Boxes, Tanks and Cells"
  icon: mio_icif:build/block_iron_storage
  parent: machines.md
  position: 3
item_ids:
  - mio_icif:build/block_wood_storage
  - mio_icif:build/block_bronze_storage
  - mio_icif:build/block_iron_storage
  - mio_icif:build/block_adviron_storage
  - mio_icif:build/block_titanium_storage
  - mio_icif:build/block_iridium_storage
  - mio_icif:build/block_bronze_tank
  - mio_icif:build/block_iron_tank
  - mio_icif:build/block_titanium_tank
  - mio_icif:build/block_adviron_tank
  - mio_icif:build/block_iridium_tank
  - mio_icif:cell/item_cell_empty
  - mio_icif:cell/item_cell_water
  - mio_icif:cell/item_cell_lava
  - mio_icif:cell/item_cell_air
  - mio_icif:cell/item_cell_biogas
  - mio_icif:cell/item_cell_biomass
  - mio_icif:cell/item_cell_constructionfoam
  - mio_icif:cell/item_cell_coolant
  - mio_icif:cell/item_cell_hotcoolant
  - mio_icif:cell/item_cell_distilledwater
  - mio_icif:cell/item_cell_hotwater
  - mio_icif:cell/item_cell_unstable_hotwater
  - mio_icif:cell/item_cell_pahoehoelava
  - mio_icif:cell/item_cell_steam
  - mio_icif:cell/item_cell_superheatedsteam
  - mio_icif:cell/item_cell_uumatter
---

# Storage Boxes, Tanks and Cells

<Row>
  <BlockImage id="mio_icif:build/block_iron_storage" scale="3" />
  <BlockImage id="mio_icif:build/block_iridium_storage" scale="3" />
  <BlockImage id="mio_icif:build/block_iron_tank" scale="3" />
  <BlockImage id="mio_icif:build/block_iridium_tank" scale="3" />
</Row>

Storage boxes hold items. Tanks and cells hold fluids.
Boxes and tanks keep their contents when you take them down with the right tool.

## Storage boxes

| Box | Slots |
|---|---|
| <ItemLink id="mio_icif:build/block_wood_storage" /> | 27 |
| <ItemLink id="mio_icif:build/block_bronze_storage" /> | 45 |
| <ItemLink id="mio_icif:build/block_iron_storage" /> | 45 |
| <ItemLink id="mio_icif:build/block_adviron_storage" /> | 63 |
| <ItemLink id="mio_icif:build/block_titanium_storage" /> | 84 |
| <ItemLink id="mio_icif:build/block_iridium_storage" /> | 126 |

- Take a box down with a <ItemLink id="mio_icif:item_tool_wrench" />: one right-click does it. The item keeps everything inside.
- A pickaxe that is good enough also keeps the contents: wood or better for titanium, stone for bronze and iron, iron for steel, diamond for iridium. The wooden box needs no tool.
- An empty box stacks again. A full one keeps its own slot.

> **WARNING:** A metal box that you break by hand or with too weak a tool drops its contents, and the box itself is lost. A tank is lost together with its fluid.

## Tanks

| Tank | Capacity |
|---|---|
| <ItemLink id="mio_icif:build/block_bronze_tank" /> | 16,000 mB |
| <ItemLink id="mio_icif:build/block_iron_tank" /> | 32,000 mB |
| <ItemLink id="mio_icif:build/block_titanium_tank" /> | 64,000 mB |
| <ItemLink id="mio_icif:build/block_adviron_tank" /> | 128,000 mB |
| <ItemLink id="mio_icif:build/block_iridium_tank" /> | 1,024,000 mB |

- Tanks of the same kind that stand on each other work as one tank. The fluid collects at the bottom, and all capacities add up.
- A tank holds one fluid at a time.
- Right-click a tank with a cell in your hand. A cell with fluid goes into the tank first; an empty cell fills from it. A whole stack works in one click.
- Take a tank down with a wrench or any pickaxe. The item keeps the fluid and its tooltip shows how much.

## Fluid cells

A cell holds 1,000 mB, like a bucket, but 64 full cells of one fluid stack in one slot.
Use an <ItemLink id="mio_icif:cell/item_cell_empty" /> on a source block to take the fluid. Use a full cell on a block to place it.

- A partly filled cell does not place its fluid. It works on tanks and in the container slots of machines.
- A cell that you fill at a tank can also hold a fluid of another mod.

| Cell | Where it comes from |
|---|---|
| <ItemLink id="mio_icif:cell/item_cell_air" /> | <ItemLink id="mio_icif:producer/block_compressor_elc" /> with an empty cell |
| <ItemLink id="mio_icif:cell/item_cell_constructionfoam" /> | <ItemLink id="mio_icif:producer/block_canner_elc" />, mix mode: water and <ItemLink id="mio_icif:resource/item_cf_dust" /> |
| <ItemLink id="mio_icif:cell/item_cell_coolant" /> | <ItemLink id="mio_icif:producer/block_canner_elc" />, mix mode: distilled water and 1 <ItemLink id="mio_icif:resource/item_lapi_dust" />, or water and 8 of it |
| <ItemLink id="mio_icif:cell/item_cell_biomass" /> | <ItemLink id="mio_icif:producer/block_canner_elc" />, mix mode: water and <ItemLink id="mio_icif:normal/item_biochaff" /> |
| <ItemLink id="mio_icif:cell/item_cell_distilledwater" /> | <ItemLink id="mio_icif:producer/block_solar_distiller" /> or <ItemLink id="mio_icif:producer/block_condenser" /> |
| <ItemLink id="mio_icif:cell/item_cell_unstable_hotwater" /> | <ItemLink id="mio_icif:producer/block_centrifuge_elc" /> at 4,000 heat with a <ItemLink id="mio_icif:cell/item_cell_hotwater" /> |
| <ItemLink id="mio_icif:cell/item_cell_uumatter" /> | <ItemLink id="mio_icif:producer/block_matter_elc" /> |

## Recipe

<RecipesFor id="mio_icif:build/block_wood_storage" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_bronze_storage" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_iron_storage" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_adviron_storage" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_titanium_storage" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_iridium_storage" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_bronze_tank" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_iron_tank" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_titanium_tank" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_adviron_tank" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_iridium_tank" fallbackText="-" />

<RecipesFor id="mio_icif:cell/item_cell_empty" fallbackText="-" />
