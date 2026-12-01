---
navigation:
  title: "Miner"
  icon: mio_icif:producer/block_miner_elc
  parent: machines.md
  position: 44
item_ids:
  - mio_icif:producer/block_miner_elc
---

# Miner

<Row>
  <BlockImage id="mio_icif:producer/block_miner_elc" scale="3" />
</Row>

## Function

The Miner pushes Mining Pipe down into the ground and mines the ores on each layer.
The machine needs a drill, Mining Pipe and an OD Scanner or OV Scanner.
The OD Scanner gives a radius of 3 blocks around the pipe. The OV Scanner gives 6 blocks.

## Power data

| Item | Value |
|---|---|
| Input voltage tier | LV (32 EU) |
| Maximum input | 128 EU/t |
| Energy storage | 10,000 EU |

The game measured these values from the block entity of this version.

## Speed

A step mines one ore or adds one pipe. The EU for each step is an average with an OD Scanner / an OV Scanner.

| Drill | Steps/s | EU for each step |
|---|---|---|
| Iron Drill | 1 | 332 / 450 |
| Diamond Drill | 2 | 382 / 500 |
| Iridium Drill | 4 | 482 / 600 |
| Mining Laser | 5 | 382 / 500 |

Each Overclocker Upgrade multiplies the time of a step by 0.7. The EU for each step stays the same. The machine does at most 8 steps in a tick.
With too little power, the machine slows down. It shows its speed and the EU/t for full speed.
Mining gets power first. The drill and the scanner only charge further from what is left.

## Procedure

1. Connect an LV cable to the machine.
2. Put an Iron Drill, a Diamond Drill, an Iridium Drill or a Mining Laser into the drill slot. The Mining Laser must be in Mining mode or Super Heat mode.
3. Put Mining Pipe into the pipe slot.
4. Put an OD Scanner or an OV Scanner into the scanner slot.
5. Take the ores from the storage slots.

## Notes

- The derrick goes up when the two blocks above the machine are empty. When a block is in the way, it folds down. The derrick is only visual: it takes no space, and the machine mines the same when it is folded.
- The ring on the top drive shows the drill: light gray for iron, cyan for diamond, purple for iridium. With a Mining Laser, a laser head replaces the top drive.
- Place a Pump next to the Miner to remove the fluids in the shaft and on the current layer. Without a Pump, a fluid in the shaft stops the machine.
- The machine does not mine a block if a fluid would then run out. If a fluid, a protected block or a block too hard for the drill is in the way to an ore, the machine tries another route. If that does not work, it leaves the ore out.
- After the last layer, the machine goes back to the layers with ores left out from time to time. Areas that were not loaded are mined when they are loaded.
- The GUI shows the shaft on the left and the current layer on the right. Below are the depth, the state, the speed, the estimated time left and the power. The time is an estimate from the layers mined so far.
- The GUI and Jade show the current state. When the machine stops, point at the state in the GUI to see the cause and what to do.
- A redstone signal stops the machine. A Redstone Signal Inverter Upgrade reverses this.
- To get the Mining Pipe back, push the Retract button or take the drill out. The machine pulls up one pipe every 5 ticks for 5 EU.
- The Mining Laser also uses 250 EU of its own charge for each route. In Super Heat mode, the machine smelts the ores.

> **WARNING:** The machine explodes on overvoltage above LV. Install a Transformer Upgrade for a higher voltage tier.


## Recipe

<RecipesFor id="mio_icif:producer/block_miner_elc" fallbackText="-" />
