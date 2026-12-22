---
navigation:
  title: "Quantum Deflector"
  icon: mio_icif:module/item_module_deflector
  parent: suit/index.md
  position: 18
item_ids:
  - mio_icif:module/item_module_deflector_mk2
  - mio_icif:module/item_module_deflector
---

# Quantum Deflector

<ItemImage id="mio_icif:module/item_module_deflector" scale="3" />

## Function

The unit gives the suit a shield of 20 points (Mk.II 30), shown as ten wave crests above the armor bar, a tenth of the pool each. The wave gets softer as the shield gets lower.
A hit takes the shield first, then the quantum armor's EU absorption, and only then your health (armor points still reduce the hit before all of this). A hit can take as much as the shield holds; there is no cap per hit.
3 s after the last hit the shield refills at 4 points a second. Each point refilled costs 4000 EU from the chestplate; without the EU it stops.
When the unit comes online (chestplate on, login, respawn, the unit switch) the shield charges from 0 to full in 0.7 s, at the same price per point.
First person: a wave runs in from the screen edge the hit came from; below 30 % the row turns red and pulses; when it breaks, the pattern at the screen rim falls apart in red and "SHIELD DOWN" shows; when the refill starts, the pattern at the rim comes together again in blue.
Sounds: a break is a low glass break with a falling beacon tone, heard by the players near; the refill starts with a low beacon rise and ends with a light amethyst chime when full (you only).
Others see a wave run over the suit from the impact point: blue while the shield is strong, red when it is nearly gone.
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

<RecipesFor id="mio_icif:module/item_module_deflector" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_deflector_mk2" fallbackText="-" />
