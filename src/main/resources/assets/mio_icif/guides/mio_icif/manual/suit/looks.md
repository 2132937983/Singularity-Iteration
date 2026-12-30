---
navigation:
  title: "Suit look and light"
  icon: mio_icif:armor/item_armor_quantum_chestplate
  parent: suit/index.md
  position: 9
---

# Suit look and light

The glow, the thrust and the boot of the suits. The Look page of the management panel and the client options change them.

The nano and quantum suits glow: their lights and circuit lines shine in the light colour, amber below half charge and red below a quarter, with a slow breath, a pattern that moves over the plates and a heartbeat when the charge is low. An empty piece is dark. When a charged piece comes on (put on, the Armory suit-up, charged from empty) the light spreads from the chest core. Shader packs treat the light as emissive. Client options suit_glow and suit_glow_strength, or the Look page of the equipment console.

Since 0.1.10.30 the quantum suit takes a palette like the nano suit (equipment console, Look page, Palette): the plate colour and the light colour of each piece. The light colour also colours the glowing parts of a frame core exterior.

In normal mode the suits show their thrust and their weight, and other players see it too. In jetpack flight a narrow standing wave stands under each port of the back unit. With the quantum boots it also stands under the soles. The harder the thrust, the longer the wave. With the graviton core nothing comes out: rings of light run up. An electric jetpack lights square coils one after the other. A boost jump and a hard landing (3.5 blocks and more) send one wave over the ground. While you sprint, the quantum leggings draw threads of light from the calves. Client option motion_fx.

Visor glass (client option visor_glass or the Look page, off by default): in first person with a nano or quantum helmet, a faint rim and colour fringes, a reflection that slides as you turn, raindrops in the rain and cracks when the helmet is almost empty. In Special Maneuver hover your own palm thrusters show in first person; a gauntlet flashes when its hand fires an energy weapon.

Since 0.1.10.32: when the quantum armour absorbs a hit (with or without the deflector), light runs over the suit from the hit, in the pattern of its technology: a wave on quantum plates, cells on nano plates, squares on electric armour. When the Armory locks the last piece of a suit-up, the suit boots: the light spreads from the chest core, a ring runs from the core and the visor lights from its centre outwards (the visor also does so when the helmet comes on and when your HUD boots). In flight the back vents slide open and glow; while sprinting the shoulder plates slide back a little. The Look page of the equipment console shows your suit in 3D beside the window (drag to turn, wheel to zoom); on the Palette page it wears the colours you are setting, and a scan line runs down it when they change. Far away the effects get simpler (client options hit_ripple, suit_gimmicks, fx_lod, fx_budget).

Since 0.1.11.289 you feel the suit go on in first person: each nano or quantum piece that goes on sends a wave in the pattern of the suit from its screen edge and dips the view (boots the bottom, leggings the bottom and the lower sides, the chestplate all round with a short narrowing of the view, the helmet the top). When the set is complete or a suit helmet goes on, the suit boots: a new helmet closes to black from above and below ("SEALED") and opens with the visor boot; the self-check at the left draws the four pieces as a figure of gauges, then energy and shield, then each installed unit comes on one by one, and its HUD lights only at that moment; last "QUANTUM SUIT ONLINE". Within 3 s of a hit only the short version runs: no black, no list, all units at once. The client option visor_boot turns the boot off (the piece impacts stay).
