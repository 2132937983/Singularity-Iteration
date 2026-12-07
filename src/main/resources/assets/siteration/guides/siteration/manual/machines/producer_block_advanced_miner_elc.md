---
navigation:
  title: "Advanced Miner"
  icon: siteration:producer/block_advanced_miner_elc
  parent: machines.md
  position: 6
item_ids:
  - siteration:producer/block_advanced_miner_elc
---

# Advanced Miner

<Row>
  <BlockImage id="siteration:producer/block_advanced_miner_elc" scale="3" />
</Row>

## Function

The Advanced Miner mines ores below the machine without Mining Pipe or a drill.
The machine first scans the ground with its scanner, then mines what it found. This takes about 12 seconds for 97×97. It does not mine during the scan. It passes over layers without anything to mine.
The scanner sets the largest range. Without a scanner the machine does not work.
The machine puts the drops into adjacent inventories. When they are full, the machine waits and goes on when there is space. Without an adjacent inventory that accepts the drops, they fall above the machine.

## Range

- Largest range: 49×49 with an OD Scanner, 97×97 with an OV Scanner.
- Click the size in the top left corner of the window in the GUI to change the range with a slider. The smallest range is 3×3. The scanner sets the largest. The mouse wheel changes it by 1 block, with Shift by 5 blocks.
- At the right end of the slider, the range grows when you put in a better scanner. Machines placed in an older version keep their range. Use the slider to make it larger.
- After you change the range, the machine scans again from the top.
- A range of 97×97 takes 49 chunks and needs at least two Chunk Loaders. The GUI shows how many chunks the range takes at this place.
- The range shows when you hold a wrench, an OD Scanner, an OV Scanner or an Area Scanner near the machine, and while its GUI is open. It also shows for about 5 seconds after you place the machine or change its range. The work area button keeps it shown.
- The border follows the ground. Orange stripes show where the ranges of several machines overlap.

## Core and ore outlines

- With two free blocks above the machine, two arms come up on its sides. Otherwise they fold. The arms only show, they take no space. Their lights have the color of the core.
- A core turns above the machine. It needs two free blocks above the machine. With one free block it is smaller, without any it is not shown.
- The core gets brighter while the machine works, red when something stops the machine, and dim when nothing is left to mine.
- During the scan, a sheet of light goes down through the range. The ores that it finds get outlines that you can see through the ground. Ores that the machine leaves are faint. Ores that it cannot mine, for example next to a fluid, are purple.
- Only outlines within 48 blocks of you are shown. Players who come after the scan see only the ores of the layers that are mined from then on.
- With the Fast graphics setting there are fewer effects. With a shader pack, nothing shows through the ground.

## Power data

| Item | Value |
|---|---|
| Input voltage tier | HV (512 EU) |
| Priority input per tick | 512 EU/t |
| Energy storage | 4,000,000 EU |

The game measured these values from the block entity of this version.

## Speed

- Without Overclocker Upgrades, the machine mines 20 blocks a second. Each Overclocker Upgrade adds 20 blocks a second, up to 640.
- Each block uses 256 EU. 20 blocks a second need 256 EU/t, 40 blocks a second need 512 EU/t.
- The scanner uses 64 EU of its own charge for each layer of the scan. The machine charges it.
- With too little power, the machine slows down. It shows its speed and the EU/t for full speed.

## Procedure

1. Connect an HV cable to the machine.
2. Put an OD Scanner or an OV Scanner into the scanner slot.
3. Place a chest next to the machine to collect the ores.
4. Select the mode in the GUI. Set the ores, the filter list and Silk Touch if necessary:
   - Ores Only: the default of a new machine. It does not mine the ores in the list.
   - Everything: it does not mine the blocks in the list.
   - Whitelist Mode: it mines only the blocks in the list.

## GUI

- The window shows a cut through the ground at the machine, west to east, 3 blocks thick. Colors are ores. Black marks ores where the machine has already mined.
- The slots below list up to 36 kinds of ore found by the scan and how many are left. The stone and deepslate ores of a kind count as one. Click a kind to mine it or leave it; the machine then scans again. With more than 16 kinds, use the mouse wheel to change the page.
- Right of the mode button are: ores or filter list, Silk Touch, fill with cobblestone, scan again.
- Filling with cobblestone is off by default. When it is on, the machine takes cobblestone from adjacent inventories and fills the holes. Without cobblestone, mining goes on and the holes stay empty. Cobblestone that the machine would mine itself is not used, for example in Everything mode.

## Notes

- When you put in a scanner with another range or change the mode or the list, the machine scans again from the top by itself. The Reset button also starts a new scan.
- Advanced Miners placed in an older version still mine everything. Click the mode button to change them to Ores Only.
- The machine leaves out protected blocks and blocks next to a fluid. It tries them again from time to time after the last layer.
- The machine leaves out chunks that are not loaded and mines them when they are loaded. It does not load chunks itself.
- The GUI and Jade show the current state. When the machine stops, point at the state in the GUI to see the cause and what to do.
- A redstone signal stops the machine. A Redstone Signal Inverter Upgrade reverses this.

> **WARNING:** The machine explodes on overvoltage above HV. Install a Transformer Upgrade for a higher voltage tier.


## Recipe

<RecipesFor id="siteration:producer/block_advanced_miner_elc" fallbackText="-" />
