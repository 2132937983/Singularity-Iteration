---
navigation:
  title: "Insulated High-Voltage Cable"
  icon: siteration:wiring/cable/block_gold_cable_1
  parent: power.md
  position: 20
item_ids:
  - siteration:wiring/cable/block_gold_cable_1
---

# Insulated High-Voltage Cable

<Row>
  <BlockImage id="siteration:wiring/cable/block_gold_cable_1" scale="3" />
</Row>

## Function

The Insulated High-Voltage Cable is an HV cable with one insulation layer.
One layer of insulation only stop packets of up to 128 EU; a larger packet still shocks.
A packet above the cable limit burns the cable.

## Power data

| Item | Value |
|---|---|
| Rated voltage tier | HV (512 EU) |

The game measured these values from the block entity of this version.

## Procedure

1. Connect the generator to the machine with the Insulated High-Voltage Cable.
2. Right-click the cable with Rubber to add an insulation layer.
3. Right-click the cable with a Cable Cutter to remove one insulation layer (the rubber comes back).
4. Right-click the cable with a dye to give the cable a colour.

## Notes


> **WARNING:** The cable shocks players nearby while it carries packets above 128 EU. Add insulation layers with Rubber.

- Cables with different colours do not connect. A black cable connects to all colours.
- You can lay the cable through an iron scaffold and foam the scaffold. The cable conducts inside the reinforced stone.

## Recipe

<RecipesFor id="siteration:wiring/cable/block_gold_cable_1" fallbackText="-" />
