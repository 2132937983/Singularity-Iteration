---
navigation:
  title: "Replicator"
  icon: siteration:producer/block_replicator_elc
  parent: machines.md
  position: 57
item_ids:
  - siteration:producer/block_replicator_elc
---

# Replicator

<Row>
  <BlockImage id="siteration:producer/block_replicator_elc" scale="3" />
</Row>

## Function

The Replicator uses UU-Matter and EU to make a copy of an item from a stored pattern.
The pattern comes from a Pattern Storage Crystal in the memory slot or from an adjacent Pattern Storage.

## Power data

| Item | Value |
|---|---|
| Input voltage tier | EV (2,048 EU) |
| Priority input per tick | 8,192 EU/t |
| Energy storage | 2,000,000 EU |
| Use while working | 512 EU/t |
| Operation time | 100 tick (5 s) |
| Energy per operation | 51,200 EU |

The game measured these values from the block entity of this version.

## Procedure

1. Connect an EV supply to the machine through transformers.
2. Supply UU-Matter with UU-Matter Cells or with a pipe.
3. Put a Pattern Storage Crystal into the memory slot, or place a Pattern Storage next to the machine.
4. Click Add in the GUI. Choose an item and how many to make, or Endless. Then click Add again.
5. Take the results from the six output slots.

## The queue

- The queue holds up to 8 rows. Each row makes 1 to 9,999 items, or goes on without an end. The rows after an endless row wait until it stops.
- You can use the pattern of the crystal and all patterns of the adjacent Pattern Storages. The page that a Pattern Storage shows does not matter.
- The machine makes the rows in order. Use the arrows to move a row, and the cross to remove it.
- A row without a pattern or a price is skipped, and the GUI shows why. When it has both again, it gets its turn.
- When UU-matter, EU or room in the output is missing, the machine waits. It does not start a later row.
- A copy that has begun is finished first, also when you move its row.
- The line below the buttons shows how much UU-matter the queue needs and how much is missing, or the time at the current speed. It does not include endless rows or skipped rows.
- A Blueprint Builder can place an order only when the queue is empty and the machine is not paused. Its order is a row with a mark. If its pattern or price is lost, a waiting order is removed.
- Old worlds: Single becomes a row of one item, and Loop becomes an endless row. Copies, build orders and paused machines are kept.

## Orders from Applied Energistics 2

This section applies only when AE2 is installed.

- Click AE in the GUI and set AE2 orders to on. Then connect an AE2 cable to the machine. The network needs power and a free channel. While the setting is off, the machine does not connect to cables and uses no channel.
- AE2 terminals can then order each item that has a pattern and a price. You do not encode patterns. AE2 can also use these items as parts of other crafting jobs. In the AE view, click an item to leave it out.
- The UU-Matter comes from the ME network, and the crafting plan shows how much is needed. The EU comes from the machine. Overclocker upgrades also work.
- The priority is -10 by default. Thus AE2 uses ordinary patterns (priority 0) first, and makes copies only when their materials are not sufficient.
- The machine takes a new AE2 order only when your queue has nothing to make. Copies for AE2 that it has already accepted are finished before your rows. Several machines in one network share a job.
- AE2 pays whole mB. The machine keeps the remainder apart from your balance, and returns it when it is 1 mB or more. Items that cost less than 1 mB are made in batches of up to 64. Surplus items stay in the network.
- AE2 uses 1 AE for each 125 mB of UU-Matter when it starts a copy. The network must hold this energy: an EESU needs about 650 AE.
- If the network is offline or full, the items stay in the output slots. When the network can take them, the machine returns only the items that belong to AE2. If you take these items out, put them into the network to complete the job.
- If you cancel a job in AE2, AE2 gets back the UU-Matter that it has not sent. The machine finishes the copies that it has accepted. Their price does not change, and they do not need the pattern any more.
- If a price changes before AE2 has started all copies of a job, the job can stop. Cancel it and place the order again.

## Copying

- A copy goes in steps: each tick pays 0.1 mB of UU-matter and 512 EU (a replication list can set its own EU per item). The tank need not hold the whole price: with a steady supply the copy finishes, also for items that cost more than the tank holds (64 buckets). It takes the price / 0.1 mB in ticks; one bucket of UU is about 8.3 minutes.
- Overclocker upgrades make it faster as in other machines (each one takes 30% off the time), at most 16 times with 8 of them. The UU-matter and the EU of a copy stay the same, so the power use grows with the speed: 8,192 EU/t for normal items at 16 times. It makes at most one item each tick.
- The UU paid into a copy is not lost:
  - The memory crystal taken out, or the pattern storage gone: the copy pauses and keeps its progress; it goes on when the same pattern is back.
  - A crystal with another pattern: the copy also waits for its own pattern.
  - Pause: the copy stops and keeps its progress; Resume goes on.
  - The row of the copy is removed: the copy ends. The paid UU goes back to the balance, the EU spent does not.
  - A new price for the item: the copy goes on at the new price; if more than the new price is paid it finishes at once and the excess goes back to the balance; an item that can no longer be copied ends the copy with a refund.
  - No UU, no power, no room in the output slots: the copy waits and keeps its progress.
  - Taken down with a wrench: the tank, the balance and the progress stay with the item; place it again and put the crystal in to go on.
- Balance: refunded UU and the small rest of each step stay in the machine and are used before the tank. The top of the GUI shows the current copy and why the machine copies, waits or stands; its tooltip shows the paid UU, the balance, the speed and the power use.

## Replicable items and data packs

- The replicator makes an item from its pattern (scan the item first) when the item has a UU price.
- Prices come from the IC2 reference table, from the recipes that lead to an item (a crafted or smelted item gets the price of its inputs), and from replication lists.
- The default list adds 95 items: newer ores and raw ores (copper, deepslate ores, ancient debris), quartz, amethyst, new stone types, mob drops (ghast tear, shulker shell, prismarine shard, phantom membrane, ink sac, nautilus shell, nether star, raw meat and fish) and plants (vines, nether wart, bamboo, kelp, berries, chorus fruit), and the raw ores and the sticky resin of this mod. The dragon egg is never replicable.
- A data pack adds its own list: a JSON file in the folder uu_replication of its data namespace (data/(namespace)/uu_replication/(name).json). A file at data/siteration/uu_replication/defaults.json replaces the default list.
- Each entry of the array "entries" has "item" (an item id) or "tag" (an item tag), and "uu" (mB of UU matter per copy). Optional: "eu" (EU per copy; the standard is 5,120 EU per mB), "deny": true (the item is never replicable), "required": false (an unknown id is skipped without a warning).
- Example entry: `{ "item": "minecraft:netherite_scrap", "uu": 1500, "eu": 2000000 }`
- Files load in the order of their ids; a later entry for the same item wins. A wrong entry is skipped with a warning in the server log; the rest loads. The log line "[UU] Replication lists" gives the counts.

## Notes

- A redstone signal stops the machine. A Redstone Signal Inverter Upgrade reverses this.

> **WARNING:** The machine explodes on overvoltage above EV. Install a Transformer Upgrade for a higher voltage tier.


## Recipe

<RecipesFor id="siteration:producer/block_replicator_elc" fallbackText="-" />
