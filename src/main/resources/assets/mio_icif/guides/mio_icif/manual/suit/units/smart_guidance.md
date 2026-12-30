---
navigation:
  title: "Fire-Control Computer"
  icon: mio_icif:module/item_module_smart_guidance
  parent: suit/index.md
  position: 27
item_ids:
  - mio_icif:module/item_module_smart_guidance
  - mio_icif:module/item_module_smart_guidance_mk2
  - mio_icif:module/item_module_ballistic
  - mio_icif:module/item_module_ballistic_mk2
---

# Fire-Control Computer

<ItemImage id="mio_icif:module/item_module_smart_guidance" scale="3" />

## Function

Draws the arc, the impact point and the lead of your shot.
Locks hostile creatures in the frame and steers your shots to them, 300 EU each.
From level 2 a multishot weapon shows all three paths.

## Data

| Item | Value |
|---|---|
| Fits | Helmet |
| Suit | Quantum |
| Bay | 1 |
| Discipline | Insight |
| Power | 6 EU/t |
| Works | with a ranged weapon in your hand |
| Display | Needs a nano or quantum helmet |

| Figure | Mk.I | Mk.II | Resonance |
|---|---|---|---|
| Locks | 6 | 10 | 14 |
| Steering | 14° a tick | 20° a tick | 26° a tick |
| Lock behind cover | 1 s | 2 s | 3 s |

## Couplings

- **Predictive Guidance**  (Behavior Predictor): Guided shots fly to where the target will be. They turn 4 degrees more per tick and lock 2 more creatures.

## Procedure

1. Hold a bow, a crossbow, a trident, a throwable item or a gun.
2. Keep a hostile creature in the frame until the diamond closes.
3. Shoot. The shot turns to the locked creature.

## Notes

- The path uses the gravity and the drag of the game. The circle at its end closes when the weapon is ready.
- For a moving creature, the LEAD mark shows the point to aim at.
- The computer learns the flight of a weapon of another mod from its first shots.

## Older units

This unit has all functions of <ItemLink id="mio_icif:module/item_module_ballistic" />.
An old item still installs, as this unit. You can also craft it alone into the new item.

## Recipe

<RecipesFor id="mio_icif:module/item_module_smart_guidance" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_smart_guidance_mk2" fallbackText="-" />
