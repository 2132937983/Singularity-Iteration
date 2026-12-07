---
navigation:
  title: "Steam Generator"
  icon: siteration:producer/block_steam_generator
  parent: machines.md
  position: 61
item_ids:
  - siteration:producer/block_steam_generator
---

# Steam Generator

<Row>
  <BlockImage id="siteration:producer/block_steam_generator" scale="3" />
</Row>

## Function

The Steam Generator uses heat (HU) and water to make Steam or Superheated Steam.
The machine takes heat through every face except its front face.
The GUI sets the water flow and the pressure valve. The machine pushes the steam into adjacent tanks.
Normal water calcifies the boiler and stops the machine. Distilled Water causes no calcification.
The screen is a plant mimic: feed water tank, drum with the heat under it, steam outlet, a temperature gauge with the critical point (374 °C, superheated steam above it) and the 500 °C limit, and the scale. Two columns of buttons on the left set the pressure valve and the feed water.

## Power data

| Item | Value |
|---|---|
| Water → Steam | 1 mB → 100 mB |
| Heat input | up to 1,200 HU/t |
| Superheated Steam | from 220 bar (valve up to 300 bar) |

This block uses no EU.

## Procedure

1. Place heat generators next to the Steam Generator.
2. Pump Distilled Water into the machine.
3. Open the GUI and set the water flow and the pressure valve.
4. Place a tank or a Steam Kinetic Generator next to the machine to take the steam.

## Notes


> **WARNING:** When the system heat passes the limit, the Steam Generator explodes and destroys itself.


> **WARNING:** Steam that no neighbor accepts causes small explosions.


## Recipe

<RecipesFor id="siteration:producer/block_steam_generator" fallbackText="-" />
