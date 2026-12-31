---
navigation:
  title: "Condenser"
  icon: mio_icif:producer/block_condenser
  parent: machines.md
  position: 18
item_ids:
  - mio_icif:producer/block_condenser
---

# Condenser

<Row>
  <BlockImage id="mio_icif:producer/block_condenser" scale="3" />
</Row>

## Function

The Condenser turns Steam or Superheated Steam into Distilled Water.
Heat Vents in the four vent slots increase the speed. Each Heat Vent uses EU.
Beside a Steam Turbine or a Steam Kinetic Generator it takes their exhaust, which lowers their back pressure to 0.1 bar and raises their output.
The screen is a plant mimic: steam in, cooling tubes and vent fans, distilled water out.

## Technical data

<SiSpecs id="mio_icif:producer/block_condenser" />

| Item | Value |
|---|---|
| Speed | 100 mB/t of steam, each Heat Vent +100 mB/t for 2 EU/t (4 vents: 500 mB/t, 8 EU/t) |

## Procedure

1. Pump steam into the Condenser, or place the Condenser next to a Steam Kinetic Generator.
2. Put Heat Vents into the vent slots to increase the speed.
3. Connect an HV cable to the machine when Heat Vents are installed.
4. Take the Distilled Water with a pipe, or put an empty bucket or cell into the container slot.

## Notes

- Without Heat Vents the Condenser uses no EU.
- Without power the Heat Vents stop, and the Condenser goes on at 100 mB/t.

> **WARNING:** The machine explodes on overvoltage above HV.

## Recipe

<RecipesFor id="mio_icif:producer/block_condenser" fallbackText="-" />
