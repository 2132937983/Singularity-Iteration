---
navigation:
  title: "EU Detector Cable"
  icon: mio_icif:wiring/block_eu_detector_cable
  parent: power.md
  position: 9
item_ids:
  - mio_icif:wiring/block_eu_detector_cable
---

# EU Detector Cable

<Row>
  <BlockImage id="mio_icif:wiring/block_eu_detector_cable" scale="3" />
</Row>

## Function

The EU Detector Cable is an IV cable that measures the EU flow through the cable.
The cable emits a full redstone signal while EU flows.
A comparator cannot read the amount of flow (its output is 0); use a redstone lamp or redstone dust to see whether power flows.

## Technical data

<SiSpecs id="mio_icif:wiring/block_eu_detector_cable" />

This block uses no EU.

## Procedure

1. Replace one cable block in the line with the EU Detector Cable.
2. Place a redstone lamp next to the detector cable.

## Notes

- The signal updates with a short delay.

## Recipe

<RecipesFor id="mio_icif:wiring/block_eu_detector_cable" fallbackText="-" />
