---
navigation:
  title: "Machines"
  icon: mio_icif:producer/block_powder_elc
  parent: index.md
  position: 11
item_ids:
  - mio_icif:normal/item_recovered_parts
---

# Machines

Machines use EU to process items, fluids and blocks.
Each page gives the input voltage tier, the use while working and the operation time.

## Machine windows

All windows work in the same way.

- **Numbers.** The mouse wheel and the ± buttons change a number by 1; with Shift by 10, with Ctrl by 100, with both by 1,000. In a number box the up and down keys do the same, Enter keeps what you typed and Esc puts the old value back.
- **Keyboard.** The arrow keys take the mouse pointer to the next control. Enter or Space presses it, with Shift as a right click. Page Up and Page Down are the wheel.
- **Choices.** A left click takes the next choice, a right click the one before.
- **Actions that cannot be undone** need two clicks: the first turns the button red, the second within 3 seconds does it.
- **Settings.** Ctrl+C copies the settings of the machine, Ctrl+V pastes them into another one of the same kind, Ctrl+Z undoes it. The [Machine Settings Card](tools/linkers.md) does this in the world.
- **Help.** The "?" button on the left, or F1, opens the page of the machine in this handbook. With JEI or EMI, a right click on "?" or a click on the progress arrow shows the recipes of the machine.

## When a machine stands still

The strip above the window says why, the most important cause first, and the slot with the problem gets a frame. Point at the strip for all causes and what to do. Jade shows the same causes when you look at the block. Red needs your action, amber waits for something, blue works below its best, gray is switched off.

## Short supply and running on

- When a machine gets less power than it needs, it works slower. It does not stop. With 72 % of the power it does 72 % of the work, and each operation costs the same energy. The strip above the window then shows "Below full output".
- A machine that works without a break does more work with the same power. After about 45 seconds it is close to its best, 25 % more. A cold machine works at its rated speed.
- When the machine stands still, the bonus fades. Half of it is gone after about 83 seconds.
- Five machines have a bonus of their own:

| Machine | The bonus grows with | At most |
|---|---|---|
| <ItemLink id="mio_icif:producer/block_furnace_elc" /> | the heat of the lining | +35 % |
| <ItemLink id="mio_icif:producer/block_powder_advanced_elc" /> | the rotor speed | +50 % |
| <ItemLink id="mio_icif:producer/block_centrifuge_elc" /> | the rotor speed | +50 % |
| <ItemLink id="mio_icif:producer/block_compressor_advanced_elc" /> | the oil pressure | +50 % |
| <ItemLink id="mio_icif:producer/block_neutron_polymerizer" /> | the time it works | +50 % |

- This applies to the macerators, compressors, metal formers, extractor, electric furnace, nano blast furnace, block cutter and ore washer. It also applies to the thermal centrifuge, canner, recycler, oil refinery, batch crafter and particle aggregator. The <ItemLink id="mio_icif:producer/block_induction_elc" /> follows its melt temperature. The Heat Vents of the <ItemLink id="mio_icif:producer/block_condenser" /> follow the supply, without a bonus.
- Some machines, for example the electrolyzer and the pump, work only in the ticks that they can pay in full.

## Picked-up machines as materials

A machine picked up with the wrench keeps its inventory, upgrades included. When such a machine is a crafting material (for example for the next tier), its items come back: one stack as it is, several stacks in a <ItemLink id="mio_icif:normal/item_recovered_parts" /> that unpacks itself in your inventory. This also works in a Crafter and in AE2 molecular assemblers.

## Overclock slider

- When a machine has at least one Overclocker Upgrade, its screen shows an OC slider at the bottom of the left side panel.
- Drag the knob, click the track or use the mouse wheel over it to set how many of the installed overclockers work. The text under the track shows working / installed.
- The tooltip shows the speed (progress per tick and ticks per operation) and the energy (factor and EU/t) of the setting. Values that start with ~ are an estimate until the machine runs with the new setting.
- The machine saves the setting; it stays when the chunk unloads. The energy storage bonus of all installed overclockers stays at every setting.

## Overclocked past one tick: parallel

- When one operation is already shorter than a tick, the extra speed becomes more operations in the same tick: 1 ÷ (ticks of one operation) a tick, the fraction carried to the next tick, at most 64 a tick (1,280 a second). The screen shows "Parallel ×N/t · per second" on the right of the headline.
- This applies to the processing machines: macerator, cyclone macerator, compressor, hydraulic compressor, extractor, electric furnace, recycler, metal formers, block cutter, ore washer, thermal centrifuge, canner and induction furnace. The bonus for running on adds operations too, and the induction furnace scales with its temperature.
- Each operation pays its own energy, charged only for the operations done. Past one operation a tick the energy of an operation stops rising: it stays at the value of an operation exactly one tick long, and further overclockers only add operations, so 64 a tick use as much power as 64 machines at one a tick; past the cap of 64 more overclockers use no more energy. The buffer holds at least one tick of operations, so piling on overclockers never stops a machine for lack of storage; to run at full speed for good, the machine's voltage (transformer upgrades) and the grid must deliver that power.
- Since 0.1.11.294 the energy buffer stops growing at the same point: past one operation a tick it holds the stock buffer, the storage upgrades, 1,000 EU for each overclocker and one tick of work (at most 64 operations at their energy), so more overclockers no longer make a buffer the grid can never fill. An induction furnace with a cold melt runs the normal way past that point. It then pays one tick of work, not the overclock's EU/t. A machine from an older save that holds more than its new buffer keeps that energy, uses it up, and takes no more until it is below the buffer.
- The overclock slider's tooltip shows the speed and power of the setting and the voltage tier and transformer upgrades that power needs; the line is red when too few are installed.
- When the input, the output room, the energy or the water runs out within a tick, the machine stops there; operations it could not do are not saved up.
- The ore washer draws an operation's net water at once; the block cutter wears its blade on every operation and stops at the one that breaks it.
- While a machine runs parallel, its ejector and pulling upgrades move up to a stack per slot and run, enough for 64 operations a tick.

## Ejector and Pulling upgrades

- An ejector without a direction tries storage first: chests, barrels, shulker boxes, the storage crates of this mod and every block of the block tag mio_icif:automation/storage. Other blocks come next, machines last (block tag mio_icif:automation/processor marks more machines).
- A machine does not send items back to a machine that it pulled from in the last 10 seconds, and it does not pull from a machine that it sent items to. It also does not send items into a machine whose ejector points back at it. Two machines with pulling and ejector upgrades next to a chest no longer pass the same items back and forth.
- Pulling from a chest and ejecting into the same chest still works.
- After a run that moved nothing, the ejector and pulling upgrades (items and fluids) wait 4, 8, 16, then 20 ticks before they try again. A change of the machine's own inventory or tanks makes them try at the next tick. While something moves they run every tick. The config option Performance / automationPacing switches this off.
- Idle sleep: a macerator, electric furnace, extractor, compressor, recycler or metal former that stood idle for 1 second stops checking its recipe. A change of its inventory, its settings or its stored energy wakes it at the next tick, and it checks again at the latest after 1 second. Its upgrades keep working while it sleeps. The config option Performance / machineSleep switches this off.
- What each upgrade does and how many you need: see [Machine Upgrades](machines/upgrades.md).

## Fluid containers

- The container slots of fluid machines take every container that holds the right fluid: buckets, partly filled cells, and fluid containers of other mods.
- The machine takes only what fits into its tank. The empty container goes to the empty-container slot, never lost.

<SubPages id="machines.md" icons={true} alphabetical={true} />
