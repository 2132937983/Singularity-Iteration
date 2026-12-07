---
navigation:
  title: "CESU Charger"
  icon: siteration:wiring/block_cesu_charger
  parent: power.md
  position: 6
item_ids:
  - siteration:wiring/block_cesu_charger
---

# CESU Charger

<Row>
  <BlockImage id="siteration:wiring/block_cesu_charger" scale="3" />
</Row>

## Function

The CESU Charger is an MV storage block with a charge pad on top.
The pad charges the armor, held items and inventory items of a player on top.
The front face outputs EU. The other five faces receive EU.

## Power data

| Item | Value |
|---|---|
| Input voltage tier | MV (128 EU) |
| Priority input per tick | 128 EU/t |
| Energy storage | 300,000 EU |

The game measured these values from the block entity of this version.

## Procedure

1. Place the CESU Charger with the front face toward you.
2. Connect an MV generator cable to one of the five input faces.
3. Wait until the CESU Charger stores EU.
4. Stand on top of the CESU Charger to charge your equipment.

## Notes

- The pad charges only while the redstone mode allows output.

> **WARNING:** The output is MV. A machine with a lower voltage tier explodes on overvoltage.


## Parallel connection

Battery boxes of the same tier next to each other (on any of the six faces, stacked too) join into one bank of up to 1024. A charge-pad version joins its plain tier; other tiers, the GESU and the TESU do not join.

- The bank's capacity is the sum of its boxes. The energy moves by itself to the box that is sending power out; when nothing takes power, it is spread by capacity.
- Any box's input faces charge the whole bank. The whole bank can send as many packets a tick as there are boxes (each packet still this tier's size), shared by the boxes that are sending: if only one box has a cable, that box can send them all (at most 64 from one face). An output face that points at another box of the bank sends nothing, and the boxes of a bank never charge each other through a cable.
- Redstone modes that signal by charge read the whole bank; redstone modes that control output control only this box's own output face.
- The charge slot, the discharge slot and the charge pad take from and give to the whole bank.
- Linked blocks draw no frame between them, so a bank reads as one piece; where they do not link, the frame stays.
- Breaking a box takes only what that box itself holds.

## Recipe

<RecipesFor id="siteration:wiring/block_cesu_charger" fallbackText="-" />
