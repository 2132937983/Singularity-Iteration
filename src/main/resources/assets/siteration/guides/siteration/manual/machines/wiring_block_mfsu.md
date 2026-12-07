---
navigation:
  title: "MFSU"
  icon: siteration:wiring/block_mfsu
  parent: power.md
  position: 28
item_ids:
  - siteration:wiring/block_mfsu
---

# MFSU

<Row>
  <BlockImage id="siteration:wiring/block_mfsu" scale="3" />
</Row>

## Function

The MFSU is an EV storage block. The MFSU stores EU and supplies EU to machines.
The front face outputs EU. The other five faces receive EU.
The top slot charges an item. The bottom slot takes EU from a battery.

## Power data

| Item | Value |
|---|---|
| Input voltage tier | EV (2,048 EU) |
| Priority input per tick | 2,048 EU/t |
| Energy storage | 40,000,000 EU |

The game measured these values from the block entity of this version.

## Procedure

1. Place the MFSU with the front face toward you.
2. Connect the generator cable to one of the five input faces.
3. Connect the front face to the machines with EV cable.
4. Open the GUI and select a redstone mode to control the output.

## Notes

- The redstone mode can stop the output or emit a signal at a charge level.

> **WARNING:** The output is EV. A machine with a lower voltage tier explodes on overvoltage.


## Parallel connection

Battery boxes of the same tier next to each other (on any of the six faces, stacked too) join into one bank of up to 1024. A charge-pad version joins its plain tier; other tiers, the GESU and the TESU do not join.

- The bank's capacity is the sum of its boxes. The energy moves by itself to the box that is sending power out; when nothing takes power, it is spread by capacity.
- Any box's input faces charge the whole bank. The whole bank can send as many packets a tick as there are boxes (each packet still this tier's size), shared by the boxes that are sending: if only one box has a cable, that box can send them all (at most 64 from one face). An output face that points at another box of the bank sends nothing, and the boxes of a bank never charge each other through a cable.
- Redstone modes that signal by charge read the whole bank; redstone modes that control output control only this box's own output face.
- The charge slot, the discharge slot and the charge pad take from and give to the whole bank.
- Linked blocks draw no frame between them, so a bank reads as one piece; where they do not link, the frame stays.
- Breaking a box takes only what that box itself holds.

## Recipe

<RecipesFor id="siteration:wiring/block_mfsu" fallbackText="-" />
