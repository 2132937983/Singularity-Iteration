---
navigation:
  title: "Matter Generator"
  icon: mio_icif:producer/block_matter_elc
  parent: machines.md
  position: 42
item_ids:
  - mio_icif:producer/block_matter_elc
  - mio_icif:normal/item_matter
---

# Matter Generator

<Row>
  <BlockImage id="mio_icif:producer/block_matter_elc" scale="3" />
</Row>

## Function

The Matter Generator converts a large amount of EU into UU-Matter.
Two beams of light meet in the chamber. Matter appears at the point where they meet.
Scrap, Scrap Box or Thorium Scrap Box in the amplifier slot reduces the EU cost.

## Technical data

<SiSpecs id="mio_icif:producer/block_matter_elc" />

## Procedure

1. Connect an EV supply to the machine through transformers.
2. Put Scrap into the amplifier slot.
3. Put Empty Cells into the container slot to collect UU-Matter, or connect a pipe.
4. Take the UU-Matter Cells from the output slot.

## Notes

- A redstone signal stops the machine. A Redstone Signal Inverter Upgrade reverses this.
- The GUI shows the progress toward the next mB, the amplifier credit left, the current input and about how long one mB takes. While amplifying, each EU put in counts as 6, so the credit runs out fast.

> **WARNING:** The machine explodes on overvoltage above EV. Install a Transformer Upgrade for a higher voltage tier.

## Recipe

<RecipesFor id="mio_icif:producer/block_matter_elc" fallbackText="-" />
