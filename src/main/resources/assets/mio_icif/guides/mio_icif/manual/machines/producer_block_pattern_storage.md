---
navigation:
  title: "Pattern Storage"
  icon: mio_icif:producer/block_pattern_storage
  parent: machines.md
  position: 52
item_ids:
  - mio_icif:producer/block_pattern_storage
---

# Pattern Storage

<Row>
  <BlockImage id="mio_icif:producer/block_pattern_storage" scale="3" />
</Row>

## Function

The Pattern Storage holds up to 64 item patterns for UU-Matter replication.
The machine imports and exports patterns with a Pattern Storage Crystal. An export uses 100 EU. An import uses no EU.
An adjacent Pattern Scanner saves new patterns here. This uses no EU. An adjacent Replicator uses the patterns.

## Power data

| Item | Value |
|---|---|
| Input voltage tier | LV (32 EU) |
| Priority input per tick | 128 EU/t |
| Energy storage | 100,000 EU |

The game measured these values from the block entity of this version.

## Procedure

1. Place the Pattern Storage between a Pattern Scanner and a Replicator.
2. To export patterns, connect an LV cable to the machine.
3. Click an item in the pattern library at the top of the GUI to select it. The arrows under the display case also switch patterns.
4. Put a Pattern Storage Crystal into the slot to import or export a pattern.

## Notes

- The GUI shows what the Replicator uses for one copy now: UU-Matter, EU and time. If the saved price is different, the GUI shows it too.
- A pattern without a price stays in the storage. The GUI shows "Cannot be copied now", and the library marks it with a red dot.
- A crystal shows the price and the EU of its scan. The Replicator always uses the current price.

> **WARNING:** The machine explodes on overvoltage above LV.


## Recipe

<RecipesFor id="mio_icif:producer/block_pattern_storage" fallbackText="-" />
