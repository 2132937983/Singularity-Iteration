---
navigation:
  title: "Machine Upgrades"
  icon: mio_icif:upgrade/overclocker_upgrade
  parent: machines.md
  position: 2
item_ids:
  - mio_icif:upgrade/overclocker_upgrade
  - mio_icif:upgrade/energy_storage_upgrade
  - mio_icif:upgrade/transformer_upgrade
  - mio_icif:upgrade/redstone_inv_upgrade
  - mio_icif:upgrade/ejector_upgrade
  - mio_icif:upgrade/pulling_upgrade
  - mio_icif:upgrade/fluid_ejector_upgrade
  - mio_icif:upgrade/fluid_pulling_upgrade
  - mio_icif:upgrade/wireless_upgrade
---

# Machine Upgrades

<Row>
  <ItemImage id="mio_icif:upgrade/overclocker_upgrade" scale="3" />
  <ItemImage id="mio_icif:upgrade/energy_storage_upgrade" scale="3" />
  <ItemImage id="mio_icif:upgrade/transformer_upgrade" scale="3" />
  <ItemImage id="mio_icif:upgrade/redstone_inv_upgrade" scale="3" />
  <ItemImage id="mio_icif:upgrade/ejector_upgrade" scale="3" />
  <ItemImage id="mio_icif:upgrade/pulling_upgrade" scale="3" />
  <ItemImage id="mio_icif:upgrade/fluid_ejector_upgrade" scale="3" />
  <ItemImage id="mio_icif:upgrade/fluid_pulling_upgrade" scale="3" />
  <ItemImage id="mio_icif:upgrade/wireless_upgrade" scale="3" />
</Row>

Upgrades go into the upgrade slots of a machine. The slot takes only the kinds that the machine can use.
Upgrades of one kind add up over all slots and stacks.

## What each upgrade does

| Upgrade | Effect of each one |
|---|---|
| <ItemLink id="mio_icif:upgrade/overclocker_upgrade" /> | Operation time × 0.7, energy use × 1.5, energy storage +1,000 EU |
| <ItemLink id="mio_icif:upgrade/energy_storage_upgrade" /> | Energy storage +10,000 EU |
| <ItemLink id="mio_icif:upgrade/transformer_upgrade" /> | Input voltage one tier higher |
| <ItemLink id="mio_icif:upgrade/redstone_inv_upgrade" /> | Turns the meaning of the redstone signal around. One is enough |
| <ItemLink id="mio_icif:upgrade/ejector_upgrade" /> | Puts products into the containers beside the machine |
| <ItemLink id="mio_icif:upgrade/pulling_upgrade" /> | Takes items from the containers beside the machine |
| <ItemLink id="mio_icif:upgrade/fluid_ejector_upgrade" /> | Puts fluid into the tanks and pipes beside the machine |
| <ItemLink id="mio_icif:upgrade/fluid_pulling_upgrade" /> | Takes fluid from the tanks beside the machine |
| <ItemLink id="mio_icif:upgrade/wireless_upgrade" /> | Fills the machine in each tick inside a TESU wireless field. One is enough |

The induction furnace also takes a <ItemLink id="mio_icif:upgrade/thermal_retention_upgrade" />: see the page of the <ItemLink id="mio_icif:producer/block_induction_elc" />.

## Several overclockers

Overclockers multiply. Each one makes the machine faster, but an operation costs 5 % more energy.

| Overclockers | Operation time | EU/t | EU per operation |
|---|---|---|---|
| 1 | 70 % | × 1.5 | × 1.05 |
| 2 | 49 % | × 2.25 | × 1.10 |
| 4 | 24 % | × 5.06 | × 1.22 |
| 8 | 5.8 % | × 25.6 | × 1.48 |

More power in each tick can need a higher voltage: add transformer upgrades and use the right cable.
The page [Machines](../machines.md) explains the overclock slider and what happens when an operation is shorter than one tick.

Hold an overclocker over the upgrade slot, or point at one in your inventory while the machine window is open. The tooltip shows the time, the output, the power and the energy of one operation as they are now and as they will be. It also tells if your network can supply the new power. If the supply is the limit, more overclockers do not help: add power first.

## Ejector and pulling upgrades

Items for each upgrade slot in one run. The first row is for the <ItemLink id="mio_icif:producer/block_powder_elc" />, the <ItemLink id="mio_icif:producer/block_furnace_elc" />, the <ItemLink id="mio_icif:producer/block_extractor_elc" /> and the <ItemLink id="mio_icif:producer/block_compressor_elc" />.

| Machines | 1 | 2 | 3 | 4 or more |
|---|---|---|---|---|
| The four basic machines | 1 | 4 | 16 | 64 |
| Other machines | 1 | 2 | 3 | as many as upgrades |

Fluid for each side and tick:

| Fluid upgrades in the slot | 1 | 2 | 3 | 4 | 5 or more |
|---|---|---|---|---|---|
| mB | 50 | 200 | 800 | 3,200 | 12,800 |

- These upgrades also work while a redstone signal stops the machine.
- Which container comes first is on the page [Machines](../machines.md).

## Set a direction

1. Hold the ejector or pulling upgrade and right-click a face of any block. The upgrade takes that direction (up, down, north, south, west or east). The tooltip shows it.
2. Right-click the same direction again to go back to "Any Side".
3. Put the upgrade into the machine. Put another one with another direction into another slot.

A new upgrade works on all sides. Upgrades with different directions do not stack.

## Take out a transformer upgrade

> **WARNING:** A machine without its transformer upgrade explodes when the cable still brings the higher voltage.

1. Disconnect the cable, or lower the voltage first.
2. Hold the Safety Key (Right Alt, you can change it in the controls) and click the upgrade.

Without the key the slot keeps the upgrade and a message tells you why.

## Wireless upgrade

- The machine must stand in the field of a <ItemLink id="mio_icif:wiring/block_tesu_wireless_port" /> or of a linked <ItemLink id="mio_icif:wiring/block_tesu_relay" />.
- The voltage does not matter: this way of charging never makes a machine explode.
- It fits machines that take a transformer upgrade or an energy storage upgrade.

## Recipe

<RecipesFor id="mio_icif:upgrade/overclocker_upgrade" fallbackText="-" />

<RecipesFor id="mio_icif:upgrade/energy_storage_upgrade" fallbackText="-" />

<RecipesFor id="mio_icif:upgrade/transformer_upgrade" fallbackText="-" />

<RecipesFor id="mio_icif:upgrade/redstone_inv_upgrade" fallbackText="-" />

<RecipesFor id="mio_icif:upgrade/ejector_upgrade" fallbackText="-" />

<RecipesFor id="mio_icif:upgrade/pulling_upgrade" fallbackText="-" />

<RecipesFor id="mio_icif:upgrade/fluid_ejector_upgrade" fallbackText="-" />

<RecipesFor id="mio_icif:upgrade/fluid_pulling_upgrade" fallbackText="-" />

<RecipesFor id="mio_icif:upgrade/wireless_upgrade" fallbackText="-" />
