---
navigation:
  title: "Steam Turbine Generator"
  icon: mio_icif:generator/block_steam_turbine
  parent: generators.md
  position: 31
item_ids:
  - mio_icif:generator/block_steam_turbine
---

# Steam Turbine Generator

<Row>
  <BlockImage id="mio_icif:generator/block_steam_turbine" scale="3" />
</Row>

## Function

The machine changes steam into EU.
The machine charges a battery in its battery slot and empties steam cells into its tank.
The steam expands through the turbine from its inlet pressure (Steam: 10 bar, saturated; Superheated Steam: 40 bar, 400 °C) to the back pressure. Vented into the open air the back pressure is 1 bar. With a working Condenser beside the turbine the exhaust goes into the Condenser and the back pressure falls to 0.1 bar: the same steam gives more work (Steam 1.0 EU/mB instead of 0.63, Superheated Steam 1.68 instead of 1.28). When the Condenser takes only a part of the exhaust, only that part gives more.
The screen is a plant mimic: inlet, turbine, generator, exhaust to the Condenser or the vent, with the expansion readings.

## Technical data

<SiSpecs id="mio_icif:generator/block_steam_turbine" />

| Item | Value |
|---|---|
| With a Condenser | Steam 96 mB/t, Superheated Steam about 57 mB/t → 96 EU/t |

## Procedure

1. Put the machine next to a Steam Reactor, or connect a fluid pipe with steam to the machine.
2. Connect an MV cable to the machine.

## Notes

- The machine uses steam only while its energy storage has room.

## Recipe

<RecipesFor id="mio_icif:generator/block_steam_turbine" fallbackText="-" />
