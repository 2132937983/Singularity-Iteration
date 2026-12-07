---
navigation:
  title: "Energy Weapons"
  icon: siteration:item_tool_tactical_laser_rifle
  parent: tools.md
  position: 5
item_ids:
  - siteration:item_tool_electric_rifle
  - siteration:item_tool_advanced_electric_rifle
  - siteration:item_tool_tactical_laser_rifle
  - siteration:item_tool_electric_plasma_gun
  - siteration:item_tool_tachyon_disruptor
  - siteration:item_tool_nano_bow
---

# Energy Weapons

Right-click to fire. A target hit is safe from damage for about 0.5 s, so it takes at most two hits a second; the small bolts of the electric rifle and the advanced electric rifle are not held back by this. "Damage a second" below is for one target.

| Weapon | Tier | Damage per shot | Holding fire | EU per shot | Damage a second |
|---|---|---|---|---|---|
| <ItemLink id="siteration:item_tool_electric_rifle" /> | 2 | 1.2 | full auto, 10 a second | 20 EU | 12 |
| <ItemLink id="siteration:item_tool_nano_bow" /> | 3 | full draw 15 (about 20 as a critical) | draw about 0.25 s | 500 EU | about 30 |
| <ItemLink id="siteration:item_tool_advanced_electric_rifle" /> | 4 | 12 | three-round bursts, 5 a second | 1,200 EU | 60 |
| <ItemLink id="siteration:item_tool_tactical_laser_rifle" /> | 5 | 60 | one heavy shot every 0.4 s | 12,000 EU | 120 |
| <ItemLink id="siteration:item_tool_tachyon_disruptor" /> | 5 | from 120 | spools 0.2 s after the click, one every 0.4 s | from 50,000 EU | from 240 |

- <ItemLink id="siteration:item_tool_electric_plasma_gun" /> (tier 3): a slow bolt. 15 on a direct hit; on a block it deals 15 within 3 blocks and makes a small blast. 3,000 EU a shot.
- **Tachyon disruptor.** The bolt pierces targets and blocks and weakens what it hits. Its tuning screen raises output, multi-hit, piercing and true damage; the cost per shot rises steeply.
- **Nano bow.** Uses plain arrows. The arrow flies without gravity and is gone after 10 s in flight; one stuck in a block stays until you pick it up. A normal shot takes an arrow, which can be picked up; Infinity or creative takes none. With no arrow on you, the bow makes a cyan hard-light energy arrow for 1,000 EU more (it cannot be picked up and breaks into sparks on a block). Without the energy the bow does not draw: it clicks and says why. A full draw takes about 0.25 s (a chime); only a full draw is a critical. Hold about 1 s more and the string crackles and rings again: the arrow is overcharged, 1.6 times the damage, piercing 2 targets, for 1,000 EU more. The view narrows as you draw, and the arrow leaves a bar of cyan hard light behind it.
- **Bow modes.** Holding the bow, hold X: the command wheel opens on its Bow page, with six modes. The mode stays on the bow and shows by the crosshair and on the tooltip. Each draw clicks at each third.
  - **Normal:** as above.
  - **Rapid:** hold to fire by itself, 4 arrows a second rising to 10 as it spins up; each hits 0.3 times as hard; 250 EU an arrow, an arrow from the quiver every tenth shot. After a long burst it vents steam.
  - **Chain:** full draw only, 1,800 EU. The struck mob is marked with a violet hexagon; the mark jumps along an arc to up to 3 enemies within 7 blocks, and a beat later every mark bursts for 10 damage.
  - **Sniper:** 1.5 s to a full draw while the view zooms into a scope with a range; full draw only, 3,000 EU. 2.5 times the damage, 1.6 times the speed, pierces 5; its whole path glows for a second.
  - **Frame:** the three steps of the draw (0.75 s in all) load 3, 6 or 9 arrows of hard light into a frame; let go and they leave one a tick, spread over a patch ahead. 250 EU an arrow, one arrow from the quiver a volley.
  - **Explosive:** full draw only (0.5 s), 2,500 EU; the head beeps faster as you draw. Where it strikes it pulls light in, then blows up: up to 20 damage within 3.5 blocks and throws mobs back. It never hurts you or your side and breaks no blocks.
- **Firing.** Every gun, the plasma launcher and the rocket launcher fire straight along your view, also while you fly or strafe. The flash, the kick and the sound come at once on your own screen, and other players see you shoulder the gun and kick with each shot. Without energy (or rockets) a gun clicks dry and says why on the action bar.
- **Melee.** With energy, the tactical laser rifle and the tachyon disruptor add +20 / +30 in melee at 1,000 / 1,500 EU a hit, at a sword's attack speed.
- **Hit marker.** When your bolt or nano arrow hits, a small white × flashes by the crosshair with a ping; on a kill a larger red × and a deeper sound.
- **Impacts.** Firing barely tips your view; the force is where the shot lands. A struck mob freezes for a moment (longer for heavy guns), then the hit bursts: a white core, a shockwave ring in the gun colour, sparks and chips, and the mob staggers back along the shot; a kill flings it away and it dissolves into motes of the gun colour. The tachyon disruptor, the plasma launcher and the rocket launcher are heavy: they vent steam after each shot, leave a scorch mark on blocks, and shake the view of players near the impact, less with distance; your own heavy kill holds the view for one frame. The client option recoil_camera scales the shaking (0 turns it off).
- **Spool.** The tachyon disruptor and the plasma launcher spool for 0.2 s after a click (sparks gather at the muzzle), then fire by themselves.
- **Power.** On the nano bow, each level of Power adds 10 % damage (Power V: 1.5 times).
- Bolts pass through the shooter's allies. A Wingman's bolts pass through its owner and the owner's other Wingmen.
