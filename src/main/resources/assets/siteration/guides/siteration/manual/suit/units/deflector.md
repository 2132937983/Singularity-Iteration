---
navigation:
  title: "Quantum Deflector"
  icon: siteration:module/item_module_deflector
  parent: suit/index.md
  position: 18
item_ids:
  - siteration:module/item_module_deflector_mk2
  - siteration:module/item_module_deflector
---

# Quantum Deflector

<ItemImage id="siteration:module/item_module_deflector" scale="3" />

## Function

The unit gives the suit a shield of 20 points (Mk.II 30), shown as a row of hexagons above the armor bar, a tenth of the pool each.
A hit takes the shield first, then the quantum armor's EU absorption, and only then your health (armor points still reduce the hit before all of this). A hit can take as much as the shield holds; there is no cap per hit.
3 s after the last hit the shield refills at 4 points a second. Each point refilled costs 4000 EU from the chestplate; without the EU it stops.
When the unit comes online (chestplate on, login, respawn, the unit switch) the shield charges from 0 to full in 0.7 s, at the same price per point.
First person: the screen edge the hit came from lights with hex cells; below 30 % the row turns red and flickers; when it breaks, shards fly out, the screen rim glows red and "SHIELD DOWN" shows; when the refill starts, a band of hex cells runs in from the screen rim.
Sounds: a break is a low glass break with a falling beacon tone, heard by the players near; the refill starts with a low beacon rise and ends with a light amethyst chime when full (you only).
Others still see the hex cells and deflector plates at the impact point, coloured by the shield left: cyan, orange below half, red below a quarter.
The unit does not stop damage that bypasses armor (except explosions), nor radiation.

## Power data

| Item | Value |
|---|---|
| Fits | Chestplate |
| Shield | 20 points (Mk.II 30) |
| Refill | 4 points a second, 3 s after a hit |
| Power | 4000 EU per point refilled (Mk.II 3000 EU) |
| Display | No visor needed |

## Procedure

1. Install the unit into the quantum chestplate.
2. Charge the chestplate.
3. In a fight watch the shield row above the armor bar; when it turns red, back off for 3 s so it refills.

## Notes

- The unit has no continuous drain; it uses EU only while it refills. A full quantum suit pays 20000 EU to absorb one point of damage, the shield 4000 EU to refill one, so the shield in front saves power.
- The shield is not saved: after a login it charges once more.

## Mk.II

The Mk.II deflector holds 30 points, pays 3000 EU per point and adds the **Force Field** action (see Quantum actions).

## Recipe

<RecipesFor id="siteration:module/item_module_deflector" fallbackText="-" />

<RecipesFor id="siteration:module/item_module_deflector_mk2" fallbackText="-" />
