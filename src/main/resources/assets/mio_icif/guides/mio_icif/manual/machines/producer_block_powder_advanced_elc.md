---
navigation:
  title: "Advanced Cyclone Macerator"
  icon: mio_icif:producer/block_powder_advanced_elc
  parent: machines.md
  position: 0
item_ids:
  - mio_icif:producer/block_powder_advanced_elc
---

# Advanced Cyclone Macerator

<Row>
  <BlockImage id="mio_icif:producer/block_powder_advanced_elc" scale="3" />
</Row>

## Function

The Advanced Cyclone Macerator uses the Macerator recipes at MV.

**Principle:** A jet mill and a cyclone separator form a closed grinding circuit. The separator takes away the fine powder and sends the coarse particles back to the mill. Nothing is over-ground, so each operation uses only 75% of the Macerator's energy for the same material (Iron Ore 300 EU).

**Rotor:** While the machine has work and power, the rotor speed rises by 10% per second. It takes about 10 seconds from standstill to full speed. Without work or power, the speed falls by 5% per second. The machine works from the first tick at its rated speed, at 12 EU/t: one Iron Ore takes about 25 tick. The rotor speed adds up to 50% more work at the same power: about 17 tick at full speed.

**Hold speed:** When the "Hold speed" button in the GUI is on, the machine pays 1 EU per tick while idle to keep the rotor speed, so the next item gets the bonus at once. The speed is not held while a redstone signal turns the machine off.

The GUI draws the grinding roller and the classifier wheel, and shows the speed, the cut size d50 (about 75 μm at full speed) and the circulating load (about 250% at full speed).

## Technical data

<SiSpecs id="mio_icif:producer/block_powder_advanced_elc" />

| Item | Value |
|---|---|
| Energy per operation | 75% of the Macerator (Iron Ore 300 EU) |
| Rotor | Speeds up 10% and slows down 5% per second, up to +50% work |

The operation time and energy in the table are the values without overclocking. Each Overclocker Upgrade multiplies the operation time by 0.7 and the energy use by 1.5. The GUI and JEI show the actual values for the current input.

## Procedure

1. Connect an MV cable to the machine.
2. Put the ore or the item to grind into the input slot.
3. Install Overclocker Upgrades to process faster.
4. Take the result from the output slot.

## Notes

- A redstone signal stops the machine. A Redstone Signal Inverter Upgrade reverses this.

> **WARNING:** The machine explodes on overvoltage above MV. Install a Transformer Upgrade for a higher voltage tier.

## Recipe

<RecipesFor id="mio_icif:producer/block_powder_advanced_elc" fallbackText="-" />
