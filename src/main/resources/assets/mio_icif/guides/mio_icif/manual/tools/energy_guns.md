---
navigation:
  title: "Energy Weapons"
  icon: mio_icif:item_tool_tactical_laser_rifle
  parent: tools.md
  position: 5
item_ids:
  - mio_icif:item_tool_electric_rifle
  - mio_icif:item_tool_advanced_electric_rifle
  - mio_icif:item_tool_tactical_laser_rifle
  - mio_icif:item_tool_electric_plasma_gun
  - mio_icif:item_tool_tachyon_disruptor
  - mio_icif:item_tool_nano_bow
---

# Energy Weapons

Right-click to fire. A target hit is safe from damage for about 0.5 s, so it takes at most two hits a second; the small bolts of the electric rifle and the advanced electric rifle are not held back by this. "Damage a second" below is for one target.

| Weapon | Tier | Damage per shot | Holding fire | EU per shot | Damage a second |
|---|---|---|---|---|---|
| <ItemLink id="mio_icif:item_tool_electric_rifle" /> | 2 | 1.2 | full auto, 10 a second | 20 EU | 12 |
| <ItemLink id="mio_icif:item_tool_nano_bow" /> | 3 | full draw 15 (about 20 as a critical) | draw about 0.25 s | 500 EU | about 30 |
| <ItemLink id="mio_icif:item_tool_advanced_electric_rifle" /> | 4 | 12 | three-round bursts, 5 a second | 1,200 EU | 60 |
| <ItemLink id="mio_icif:item_tool_tactical_laser_rifle" /> | 5 | 60 | one heavy shot every 0.4 s | 12,000 EU | 120 |
| <ItemLink id="mio_icif:item_tool_tachyon_disruptor" /> | 5 | from 120 | spools 0.2 s after the click, one every 0.4 s | from 50,000 EU | from 240 |

- <ItemLink id="mio_icif:item_tool_electric_plasma_gun" /> (tier 3): a slow bolt. 15 on a direct hit; on a block it deals 15 within 3 blocks and makes a small blast. 3,000 EU a shot.
- **Tachyon disruptor.** The bolt pierces targets and blocks and weakens what it hits. Its tuning screen raises output, multi-hit, piercing and true damage; the cost per shot rises steeply.
- **Nano bow.** Uses plain arrows. The arrow flies without gravity and is gone after 10 s in flight; one stuck in a block stays until you pick it up. A normal shot takes an arrow, which can be picked up; Infinity or creative takes none. With no arrow on you, the bow makes a cyan hard-light energy arrow for 1,000 EU more (it cannot be picked up and breaks into sparks on a block). Without the energy the bow does not draw: it clicks and says why. A full draw takes about 0.25 s (a chime); only a full draw is a critical. Hold about 1 s more and the string crackles and rings again: the arrow is overcharged, 1.6 times the damage, piercing 2 targets, for 1,000 EU more. The view narrows as you draw, and the arrow leaves a bar of cyan hard light behind it.
- **Firing.** Every gun, the plasma launcher and the rocket launcher fire straight along your view, also while you fly or strafe. The flash, the kick and the sound come at once on your own screen, and other players see you shoulder the gun and kick with each shot. Without energy (or rockets) a gun clicks dry and says why on the action bar.
- **Melee.** With energy, the tactical laser rifle and the tachyon disruptor add +20 / +30 in melee at 1,000 / 1,500 EU a hit, at a sword's attack speed.
- **Hit marker.** When your bolt or nano arrow hits, a small white × flashes by the crosshair with a ping; on a kill a larger red × and a deeper sound.
- **Impacts.** Firing barely tips your view; the force is where the shot lands. A struck mob freezes for a moment (longer for heavy guns), then the hit bursts: a white core, a shockwave ring in the gun colour, sparks and chips, and the mob staggers back along the shot; a kill flings it away and it dissolves into motes of the gun colour. The tachyon disruptor, the plasma launcher and the rocket launcher are heavy: they vent steam after each shot, leave a scorch mark on blocks, and shake the view of players near the impact, less with distance; your own heavy kill holds the view for one frame. The client option recoil_camera scales the shaking (0 turns it off).
- **Spool.** The tachyon disruptor and the plasma launcher spool for 0.2 s after a click (sparks gather at the muzzle), then fire by themselves.
- **Power.** On the nano bow, each level of Power adds 10 % damage (Power V: 1.5 times).
- Bolts pass through the shooter's allies. A Wingman's bolts pass through its owner and the owner's other Wingmen.
