---
navigation:
  title: "Tactical 3D Holomap"
  icon: siteration:module/item_module_holomap
  parent: suit/index.md
  position: 16
item_ids:
  - siteration:module/item_module_holomap_mk2
  - siteration:module/item_module_holomap
---

# Tactical 3D Holomap

<ItemImage id="siteration:module/item_module_holomap" scale="3" />

## Function

The unit shows a box-shaped 3D hologram of the blocks around the wearer: 25 x 14 x 25 blocks.
The hologram holds the full shape of the area: ground, walls, caves and buildings. The walls of the box show a cut section of the ground.
The box turns with the wearer, so the view direction always points into the box.
Diamonds on stalks show creatures within 24 blocks at their height. A white arrow shows the wearer.

## Looks

- When the small map pops up, a scan plane runs up and the blocks build up layer by layer; it squashes into a line when it goes.
- A new hostile on the map gets a red ring around its marker and a light beep (once per creature in 10 s, at most one beep a second).
- A hostile on the map that dies leaves a white X for a moment.
- While you hold the detail view, the players near see a small green-cyan wire cube in front of your visor (and so do you in third person).
- The Mk.II map panel has gold corner marks.

## Power data

| Item | Value |
|---|---|
| Fits | Helmet |
| Power | 10 EU/t while on |
| Display | Needs a quantum helmet visor |

## Procedure

1. Install the unit into the quantum helmet.
2. Open the equipment console.
3. Click HUD layout.
4. Drag the HOLOMAP panel to a free corner.
5. Scroll on the panel to set the size.

## Notes

- The box samples the blocks again every 10 ticks.

## Mk.II

The Mk.II holomap also projects the **3D holo table**: choose Holo table in the command wheel's Gear page, or hold the tactical map key (unbound by default) (see [Squad command](../wingman_command.md)).

## Recipe

<RecipesFor id="siteration:module/item_module_holomap" fallbackText="-" />

<RecipesFor id="siteration:module/item_module_holomap_mk2" fallbackText="-" />
