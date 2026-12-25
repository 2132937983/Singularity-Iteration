---
navigation:
  title: "Building Materials"
  icon: mio_icif:build/block_construction_wall
  parent: machines.md
  position: 4
item_ids:
  - mio_icif:build/block_scaffold_wood
  - mio_icif:build/block_scaffold_iron
  - mio_icif:build/block_scaffold_steel
  - mio_icif:build/block_scaffold_titanium
  - mio_icif:build/block_scaffold_carbon
  - mio_icif:block_fence_iron
  - mio_icif:resource/item_cf_dust
  - mio_icif:build/block_construction_foam
  - mio_icif:build/block_cf_wall
  - mio_icif:build/block_construction_wall
  - mio_icif:build/block_alloy_glass
  - mio_icif:build/block_alloy_door
  - mio_icif:build/block_irradiant_glass_pane
---

# Building Materials

<Row>
  <BlockImage id="mio_icif:build/block_scaffold_iron" scale="3" />
  <BlockImage id="mio_icif:build/block_cf_wall" scale="3" />
  <BlockImage id="mio_icif:build/block_construction_wall" scale="3" />
  <BlockImage id="mio_icif:build/block_alloy_glass" scale="3" />
</Row>

Scaffolds let you climb and work at height. Construction foam gives walls quickly. Blast-proof blocks protect a reactor room.

## Scaffolds

The reach is how far a scaffold can stand from its support. A support is a scaffold in a column that stands on the ground, or a solid block beside the scaffold.

| Scaffold | Reach | Reinforced | Reinforce with |
|---|---|---|---|
| <ItemLink id="mio_icif:build/block_scaffold_wood" /> | 3 | 6 | 2 <ItemLink id="minecraft:stick" /> |
| <ItemLink id="mio_icif:build/block_scaffold_iron" /> | 6 | 13 | 1 <ItemLink id="mio_icif:block_fence_iron" /> |
| <ItemLink id="mio_icif:build/block_scaffold_steel" /> | 9 | - | - |
| <ItemLink id="mio_icif:build/block_scaffold_titanium" /> | 10 | - | - |
| <ItemLink id="mio_icif:build/block_scaffold_carbon" /> | 13 | - | - |

- A scaffold that loses its support drops as an item.
- The reach is that of the scaffold or that of the column it hangs on, whichever is larger. A reinforced column thus carries plain scaffolds further.
- To reinforce, right-click a scaffold of a column that stands on the ground. You get the material back when you break it.
- Climb inside a scaffold as on a ladder. There is no fall damage inside it.
- The <ItemLink id="mio_icif:build/block_scaffold_steel" /> and the <ItemLink id="mio_icif:build/block_scaffold_carbon" /> have no recipe in this version.
- Cables can run through every scaffold but the wooden one.

## Construction foam

1. Craft <ItemLink id="mio_icif:resource/item_cf_dust" />. In the mix mode of the <ItemLink id="mio_icif:producer/block_canner_elc" />, one powder and 1,000 mB of water give 1,000 mB of foam.
2. Fill the <ItemLink id="mio_icif:build/item_cf_sprayer" /> in the same machine. It holds 8,000 mB; each block of foam needs 100 mB.
3. Right-click a block to spray. The normal mode fills up to 10 blocks, the other mode one. Sneak and right-click to change the mode.
4. Wait until the foam hardens, or use <ItemLink id="minecraft:sand" /> on it to harden it at once.

| Sprayed on | Becomes | Mean time at light 15 | Mean time at light 0 |
|---|---|---|---|
| Open space, or a wooden scaffold | <ItemLink id="mio_icif:build/block_cf_wall" /> | 5 min | 80 min |
| A metal scaffold | <ItemLink id="mio_icif:build/block_construction_wall" /> | 10 min | 160 min |

- Light makes foam harden faster.
- Before it hardens you can walk through foam.
- Foam on a cable wraps the cable. An <ItemLink id="mio_icif:build/item_obscurator" /> then gives it the look of another block: see [Wrenches and Toolbox](../tools/wrenches.md).
- <ItemLink id="mio_icif:build/block_construction_wall" /> has no crafting recipe. Foam on a metal scaffold is the way to make it.

## Blast resistance

| Block | Blast resistance |
|---|---|
| <ItemLink id="mio_icif:build/block_cf_wall" /> | 10 |
| <ItemLink id="mio_icif:build/block_construction_wall" /> | 1,200 |
| <ItemLink id="mio_icif:build/block_alloy_glass" /> | 6,000,000 |
| <ItemLink id="mio_icif:build/block_alloy_door" /> | 6,000,000 |

- The <ItemLink id="mio_icif:build/block_alloy_door" /> opens only with a redstone signal.
- The <ItemLink id="mio_icif:build/block_irradiant_glass_pane" /> is a material for solar panels and for the core of the <ItemLink id="mio_icif:producer/block_molecular_transformer" />.

## Recipe

The <ItemLink id="mio_icif:producer/block_metal_former" /> extrudes an <ItemLink id="mio_icif:resource/item_iron_casing" /> into an <ItemLink id="mio_icif:block_fence_iron" />.

<RecipesFor id="mio_icif:build/block_scaffold_wood" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_scaffold_iron" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_scaffold_titanium" fallbackText="-" />

<RecipesFor id="mio_icif:resource/item_cf_dust" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_alloy_glass" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_alloy_door" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_irradiant_glass_pane" fallbackText="-" />
