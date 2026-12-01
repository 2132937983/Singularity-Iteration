---
navigation:
  title: "Collab blades"
  icon: mio_icif:item_tool_nanosaber
  parent: suit/index.md
  position: 6
---

# Collab blades

With SlashBlade Resharped installed, Singularity Iteration adds three named collab blades: **Nano Blade → Quantum Blade → Singularity Blade**. They gather SlashBlade's proud souls and refines as usual, but their slash arts and effects run on the EU in the blade. Without SlashBlade nothing on this page exists.

## Getting them

Each blade is made at a crafting table with SlashBlade's upgrade recipe, from materials Singularity Iteration already has:

| Blade | Type | Blade needed | Materials |
|---|---|---|---|
| Nano Blade | uchigatana | any SlashBlade, refine 10, 2000 proud souls | <ItemLink id="mio_icif:item_tool_nanosaber" />, carbon plates, advanced circuits, an energy crystal |
| Quantum Blade | shallow tachi | the Nano Blade, refine 20, 5000 proud souls | <ItemLink id="mio_icif:item_tool_quantum_sword" />, a quantum core, iridium plates, super circuits |
| Singularity Blade | odachi | the Quantum Blade, refine 40, 10000 proud souls | molecular transformer cores, super iridium compressed plates, deuterium and tritium cells |

## EU is all you need

**With EU, the slash art and the effect both work. Without it, the blade is an ordinary SlashBlade with SlashBlade's own slash art.**

| Blade | Holds | Each slash art | Each use of the effect |
|---|---|---|---|
| Nano | 200k EU | 4000 EU | 50 EU |
| Quantum | 400k EU | 12000 EU | 100 EU |
| Singularity | 2M EU | 40000 EU | 400 EU |

- **Your suit charges the blades**: once a second, a worn electric suit charges the collab blades in your inventory. A full charge takes about 50 seconds, and the suit always keeps 20% of its own energy. Four electric pieces of the same tier share the cost; otherwise only the chestplate pays.
- **The Armory charges them too**, and repairs them (a fully repaired blade is no longer broken). Other FE chargers also work.
- While the blade in your main hand is below 25%, its EU shows right of the hotbar. Red means there is not enough for its own slash art.

## The three blades

| Blade | Effect | Slash art |
|---|---|---|
| Nano | **Monomolecular Edge**: cuts ignore armour and deal 25% more damage | **Monomolecular Fault**: cuts every enemy up to 16 blocks ahead and 2.5 to each side; on the click of the sheath, all take 5 times the attack damage at once |
| Quantum | **Path Superposition**: 0.4 seconds after every hit, a phantom cut deals half of its damage | **Cut of All Paths**: eight echoes and the wielder cut up to 9 of the nearest enemies within 14 blocks; on the click of the sheath all nine cuts are real, each for 0.9 times the attack damage |
| Singularity | **Tidal Pull**: a hit pulls in up to 8 enemies within 4 blocks of the target, and each takes half of its damage | **Event Horizon**: a small black hole ahead draws in up to 24 enemies within 8 blocks; after the click of the sheath it evaporates and bursts, for 6 times the attack damage within 5 blocks |

The effects scale with the damage each hit really deals, so refining, enchantments and combos make them stronger. The added damage of the phantom cut and the Tidal Pull ignores armour and never sets off another effect. The Monomolecular Fault, Cut of All Paths, Event Horizon and Tidal Pull never pick allies, pets or Wingmen as targets.

The Monomolecular Fault holds the enemies it cuts; about a second later they take the damage. Clicking meanwhile does not undo it, but keep the Nano Blade in your hand. A perfectly timed art reaches 18 blocks for 6 times the attack, a super art 24 blocks for 8 times. Enemies killed by it come apart along the cut; bosses and survivors show a glowing seam.

The Cut of All Paths picks enemies in sight on its own and holds them; no lock is needed. Its nine cuts are shared evenly: one enemy takes all nine, three take three each, and the cuts of one that falls go to the others. A perfectly timed art reaches 16 blocks at 1.1 times the attack a cut, a super art 20 blocks at 1.5 times. Clicking before the sheath does not undo it either, but keep the Quantum Blade in your hand. The fringes on the ground are the interference of the nine paths; the waves to one target are in phase there.

The Event Horizon opens 6 blocks ahead, or in front of a wall. Enemies in its sight are held and drawn in; knockback resistance weakens the pull. After the click the black hole evaporates and bursts about 0.65 seconds later, two seconds after the art began, and everything still near it is hit. A perfectly timed art pulls from 9 blocks and bursts over 5.5 for 7.5 times the attack; a super art pulls from 11 and bursts over 7 for 10 times. Clicking before the burst does not undo it, but if you put the blade away the hole closes without a burst. A black hole's temperature is inversely proportional to its mass: the smaller, the hotter.

The Monomolecular Fault's drained colours, the Cut of All Paths' double image and the Event Horizon's light bending and darkness follow the warp screen effect option and are off while a shader pack is in use; the black hole is then drawn without bending what is behind it. The camera shake follows the impact camera shake option. The body's motions need Player Animator.

## Wingmen

The effects also work for a Wingman holding a collab blade. With enough EU, it fires the slash art between combos. Back in the Armory, the blade is charged and repaired.
