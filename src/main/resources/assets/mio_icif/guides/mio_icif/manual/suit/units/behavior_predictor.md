---
navigation:
  title: "Behavior Predictor"
  icon: mio_icif:module/item_module_behavior_predictor
  parent: suit/index.md
  position: 23
item_ids:
  - mio_icif:module/item_module_behavior_predictor
  - mio_icif:module/item_module_behavior_predictor_mk2
---

# Behavior Predictor

<ItemImage id="mio_icif:module/item_module_behavior_predictor" scale="3" />

## Function

Draws the path creatures take in the next second, counts down to attacks before they start and ranks the three most dangerous ones.
From level 2 it unlocks Time Dilation.

## Data

| Item | Value |
|---|---|
| Fits | Helmet |
| Suit | Quantum |
| Bay | 1 |
| Discipline | Insight |
| Power | 8 EU/t |
| Works | with creatures near you |
| Display | Needs a nano or quantum helmet |

| Figure | Mk.I | Mk.II | Resonance |
|---|---|---|---|
| Range | 24 blocks | 24 blocks | 36 blocks |
| Time Dilation | - | 4 s | 5 s |

## Couplings

- **Predictive Guidance**  (Fire-Control Computer): Guided shots fly to where the target will be. They turn 4 degrees more per tick and lock 2 more creatures.
- **Blast Forecast**  (Threat Sensor): A coming blast shows its radius as a sphere, and an arrow points the way out.
- **Afterimage Decoy**  (Phase Jump Drive): A blink leaves a decoy. The creatures that hunted you walk to it for 2 s.

## Notes

- A red line shows the aim axis of a creature that aims at you. Step out of it before the shot.
- Codes: ATK melee, AIM ranged weapon, DET explosion, CAST spell, BEAM guardian, FIRE ghast, DIVE vex, AGGRO enderman.
- #1 to #3 rank the most dangerous creatures by hostility, damage and time to the attack.

## Data link from level 2

The server sends the route of the 8 most dangerous creatures. Their paths follow it round corners, in violet with a LINK mark.

## Recipe

<RecipesFor id="mio_icif:module/item_module_behavior_predictor" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_behavior_predictor_mk2" fallbackText="-" />
