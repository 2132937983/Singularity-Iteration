---
navigation:
  title: "Large Matter Fabricator Core"
  icon: mio_icif:producer/block_large_fabricator_core
  parent: machines.md
  position: 34
item_ids:
  - mio_icif:producer/block_large_fabricator_core
---

# Large Matter Fabricator Core

<Row>
  <BlockImage id="mio_icif:producer/block_large_fabricator_core" scale="3" />
</Row>

## Function

The Large Matter Fabricator Core is the center of a multiblock. Each of the six faces must touch a module.
The structure needs at least one Input Module (IV) and one Tank Module. The structure accepts a maximum of one Scrap Input Module.
The core converts EU from the Input Modules into UU-Matter and stores the UU-Matter in the Tank Modules.

## Technical data

<SiSpecs id="mio_icif:producer/block_large_fabricator_core" />

This block uses no EU.

## Procedure

1. Place the Large Matter Fabricator Core.
2. Place one module against each of the six faces of the core.
3. Connect IV cables to the Input Modules.
4. Take the UU-Matter from the Tank Modules with a pipe.

## Notes

- The GUI draws the core with the module on each of its six faces, and how full each module is (EU, UU-Matter or scrap value). A face without a module blinks red, and an incomplete structure shows the rules for building it.

## Structure

Drag the view to turn it. The list gives the blocks and their rules. JEI shows the same plan in the category "Multiblock Structures".

<GameScene zoom="4" interactive={true}>
  <SiStructure id="mio_icif:large_fabricator" />
</GameScene>

<SiStructureInfo id="mio_icif:large_fabricator" />

## Recipe

<RecipesFor id="mio_icif:producer/block_large_fabricator_core" fallbackText="-" />
