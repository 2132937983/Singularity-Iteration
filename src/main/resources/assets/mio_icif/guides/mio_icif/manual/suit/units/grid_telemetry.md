---
navigation:
  title: "Grid Telemetry Sensor"
  icon: mio_icif:module/item_module_grid_telemetry
  parent: suit/index.md
  position: 11
item_ids:
  - mio_icif:module/item_module_grid_telemetry_mk2
  - mio_icif:module/item_module_grid_telemetry
---

# Grid Telemetry Sensor

<ItemImage id="mio_icif:module/item_module_grid_telemetry" scale="3" />

## Function

The unit reads the EU grid of the block in view and of the chunk of the wearer.
For the block in view, a panel beside the aim point shows the voltage tier, the packet size, the EU flow and the cable rating.
For the chunk, the detail view shows its coordinates, the highest voltage tier and the EU made and used each tick.

## Power data

| Item | Value |
|---|---|
| Fits | Leggings / Helmet |
| Power | 4 EU/t while on |
| Display | Needs a quantum helmet visor |

## Procedure

1. Install the unit into the quantum leggings or helmet.
2. Look at a machine or a cable within 24 blocks.
3. Read the Grid panel to the left of the aim point.
4. Look at the gauge: it shows how much of the cable rating one packet takes.
5. Replace the cable when the panel turns red and shows Overload.

## Notes

- In the detail view the used EU turns amber when the chunk uses more than it makes.

## What you see

- Each reading sends a yellow pulse out along the cables connected to the block in view and up to the machines on them; it fades out after 24 blocks. More EU flowing makes it brighter. Only you see it.
- Overload: the box flickers red, thin arcs leave the face to the cable, the pulse runs red and a broken crackle sounds.
- A light beep when the sensor picks up a new block.
- Other players see a faint yellow beam from your visor sweep down a block when you pick it up.

## Mk.II

The Mk.II sensor reads the block in your line of sight up to 36 blocks away, not only the block in reach.

The Mk.II pulse runs 36 blocks, and gold corner marks frame the box.

## Recipe

<RecipesFor id="mio_icif:module/item_module_grid_telemetry" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_grid_telemetry_mk2" fallbackText="-" />
