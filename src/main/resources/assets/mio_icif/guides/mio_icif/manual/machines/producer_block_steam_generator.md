---
navigation:
  title: "Steam Generator"
  icon: mio_icif:producer/block_steam_generator
  parent: machines.md
  position: 61
item_ids:
  - mio_icif:producer/block_steam_generator
---

# Steam Generator

<Row>
  <BlockImage id="mio_icif:producer/block_steam_generator" scale="3" />
</Row>

## Function

The Steam Generator uses heat (HU) and water to make Steam or Superheated Steam.
The machine takes heat through every face except its front face. A thermostat stops the heat 20 °C above the boiling point, also when the machine has no water.
The GUI sets the water flow and the pressure valve. The machine pushes the steam into adjacent tanks.
Normal water leaves scale in the boiler; at 100% the machine stops. Take the machine down and place it again to remove the scale. Distilled Water leaves none.
The screen is a plant mimic: feed water tank, drum with the heat under it, steam outlet, a temperature gauge with the critical point (374 °C, superheated steam above it) and the 500 °C limit, and the scale. Two columns of buttons on the left set the pressure valve and the feed water.

## Technical data

<SiSpecs id="mio_icif:producer/block_steam_generator" />

| Item | Value |
|---|---|
| Water → Steam | 1 mB → 100 mB |

This block uses no EU.

## Procedure

1. Place heat generators next to the Steam Generator.
2. Pump Distilled Water into the machine.
3. Open the GUI and set the water flow and the pressure valve.
4. Place a tank or a Steam Kinetic Generator next to the machine to take the steam.

## Notes

> **WARNING:** Above 500 °C the Steam Generator explodes and destroys itself. The thermostat keeps the machine below this limit.

> **WARNING:** Steam that no neighbor accepts causes small explosions.

## Recipe

<RecipesFor id="mio_icif:producer/block_steam_generator" fallbackText="-" />
