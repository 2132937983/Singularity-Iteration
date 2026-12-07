---
navigation:
  title: "Miner"
  icon: siteration:producer/block_miner_elc
  parent: machines.md
  position: 44
item_ids:
  - siteration:producer/block_miner_elc
---

# Miner

<Row>
  <BlockImage id="siteration:producer/block_miner_elc" scale="3" />
</Row>

## Function

The Miner pushes Mining Pipe down into the ground and mines the ores on each layer.
The machine needs a drill, Mining Pipe and an OD Scanner or OV Scanner.
The scanner sets the largest range.

## Range

- Largest range: 11×11 with an OD Scanner, 19×19 with an OV Scanner.
- Click the size in the top left corner of the window in the GUI to change the range with a slider. The smallest range is 3×3. The scanner sets the largest. The mouse wheel changes it by 1 block, with Shift by 5 blocks.
- At the right end of the slider, the range grows when you put in a better scanner. Machines placed in an older version keep their range. Use the slider to make it larger.
- After you make the range larger, the machine mines down to the bottom first. Then it goes back to the layers above and mines what was added. A smaller range takes effect at once. The machine also stops a route to an ore outside it. What the route has already cost is not refunded.
- When the route to an ore is longer than 12 blocks, it takes one more step for every 6 blocks or part of 6 blocks beyond that. The extra steps also use power.
- The range shows when you hold a wrench, an OD Scanner, an OV Scanner or an Area Scanner near the machine, and while its GUI is open. It also shows for about 5 seconds after you place the machine or change its range. The work area button keeps it shown.
- The border follows the ground. Orange stripes show where the ranges of several machines overlap.

## Power data

| Item | Value |
|---|---|
| Input voltage tier | LV (32 EU) |
| Priority input per tick | 128 EU/t |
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

<RecipesFor id="siteration:producer/block_miner_elc" fallbackText="-" />
