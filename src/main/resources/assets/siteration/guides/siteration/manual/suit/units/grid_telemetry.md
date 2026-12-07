---
navigation:
  title: "Grid Telemetry Sensor"
  icon: siteration:module/item_module_grid_telemetry
  parent: suit/index.md
  position: 11
item_ids:
  - siteration:module/item_module_grid_telemetry_mk2
  - siteration:module/item_module_grid_telemetry
---

# Grid Telemetry Sensor

<ItemImage id="siteration:module/item_module_grid_telemetry" scale="3" />

## Function

The unit reads the EU grid of the block in view and of the chunk of the wearer.
For the block in view, the panel shows the voltage tier, the packet size, the EU flow and the cable rating.
For the chunk, the panel shows generators, consumers, storage blocks, cables, stored EU and overvoltage risks.

## Power data

| Item | Value |
|---|---|
| Fits | Leggings / Helmet |
| Power | 4 EU/t while on |
| Display | Needs a quantum helmet visor |

## Procedure

1. Install the unit into the quantum leggings or helmet.
2. Look at a machine or a cable within 24 blocks.
3. Read the LOS lines of the telemetry panel.
4. Compare the packet size with the cable rating.
5. Replace the cable when the panel shows OVER.

## Notes

- The OV counter shows machines in the chunk that receive packets above their voltage tier.

## What you see

- Each reading sends a yellow pulse out along the cables connected to the block in view and up to the machines on them; it fades out after 24 blocks. More EU flowing makes it brighter. Only you see it.
- OVER: the box flickers red, thin arcs leave the face to the cable, the pulse runs red and a broken crackle sounds.
- A light beep when the sensor picks up a new block.
- Other players see a faint yellow beam from your visor sweep down a block when you pick it up.

## Mk.II

The Mk.II sensor reads the block in your line of sight up to 36 blocks away, not only the block in reach.

The Mk.II pulse runs 36 blocks, and gold corner marks frame the box.

## Recipe

<RecipesFor id="siteration:module/item_module_grid_telemetry" fallbackText="-" />

<RecipesFor id="siteration:module/item_module_grid_telemetry_mk2" fallbackText="-" />
