---
navigation:
  title: "Advanced Miner"
  icon: mio_icif:producer/block_advanced_miner_elc
  parent: machines.md
  position: 6
item_ids:
  - mio_icif:producer/block_advanced_miner_elc
---

# Advanced Miner

<Row>
  <BlockImage id="mio_icif:producer/block_advanced_miner_elc" scale="3" />
</Row>

## Function

The Advanced Miner mines ores below the machine without Mining Pipe or a drill.
The machine first scans the ground with its scanner, then mines what it found. This takes about 10 seconds with an OV Scanner. It does not mine during the scan. It passes over layers without anything to mine.
An OD Scanner gives a radius of 16 blocks. An OV Scanner gives 32 blocks. Without a scanner the machine does not work.
The machine puts the drops into adjacent inventories. When they are full, the machine waits and goes on when there is space. Without an adjacent inventory that accepts the drops, they fall above the machine.

## Power data

| Item | Value |
|---|---|
| Input voltage tier | HV (512 EU) |
| Maximum input | 512 EU/t |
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

<RecipesFor id="mio_icif:producer/block_advanced_miner_elc" fallbackText="-" />
