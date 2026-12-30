---
navigation:
  title: "Nano and quantum suits"
  icon: mio_icif:armor/item_armor_quantum_helmet
  parent: index.md
  position: 5
item_ids:
  - mio_icif:armor/item_armor_quantum_helmet
  - mio_icif:armor/item_armor_quantum_chestplate
  - mio_icif:armor/item_armor_quantum_leggings
  - mio_icif:armor/item_armor_quantum_boots
---

# Nano and quantum suits

The nano suit and the quantum suit take units. A unit is a machine inside a piece of armor.

## Install and run

- **Install**: a piece takes every unit that fits its slot, one of each kind.
- **Run**: the bay of the piece limits how many units run at the same time. The other units are stowed.
- **Scheme**: one of four arrangements of running units. See [Schemes and focus](schemes.md).
- A unit rests without power use while it has no work.
- The same unit on two pieces works once, at the higher tier.

| Piece | Bay, nano | Bay, quantum |
|---|---|---|
| Helmet | 4 | 4 |
| Chestplate | 6 | 3 |
| Leggings | 4 | 2 |
| Boots | 4 | 2 |

- <ItemLink id="mio_icif:module/item_nano_lattice_densifier" /> adds 2 to the bay of a nano piece, at most twice.
- <ItemLink id="mio_icif:module/item_quantum_bay_expander" /> adds 1 to the bay of a quantum piece, once.
- <ItemLink id="mio_icif:module/item_living_nano_lining" /> gives a quantum piece an inner bay of 4 for nano units.

## Procedure

1. Put the piece into the <ItemLink id="mio_icif:producer/block_armory" /> and open its page Mods.
2. Click the piece and put the unit into the slot below.
3. Read the comparison: figures, couplings, and the units that stow.
4. Press Install and take the piece back.
5. Open the Suit page of the management panel to see what runs, and why a unit rests.

A <ItemLink id="mio_icif:producer/block_quantum_modification_station" /> from an old world does the same. It has no recipe now.

## Units

| Unit | Fits | Bay, nano | Bay, quantum | Discipline | Power |
|---|---|---|---|---|---|
| <ItemLink id="mio_icif:module/item_module_ore_scanner" /> | Leggings / Boots | - | 1 | Works | 24 EU/t |
| <ItemLink id="mio_icif:module/item_module_grid_telemetry" /> | Helmet / Leggings | - | 1 | Works | 4 EU/t |
| <ItemLink id="mio_icif:module/item_module_entity_esp" /> | Helmet | - | 1 | Insight | 12 EU/t |
| <ItemLink id="mio_icif:module/item_module_behavior_predictor" /> | Helmet | - | 1 | Insight | 8 EU/t |
| <ItemLink id="mio_icif:module/item_module_holomap" /> | Helmet | - | 1 | Works | 10 EU/t |
| <ItemLink id="mio_icif:module/item_module_threat_sensor" /> | Helmet / Chestplate | 1 | 1 | Insight | 6 EU/t |
| <ItemLink id="mio_icif:module/item_module_deflector" /> | Chestplate | - | 1 | Bastion | - |
| <ItemLink id="mio_icif:module/item_module_smart_guidance" /> | Helmet | - | 1 | Insight | 6 EU/t |
| <ItemLink id="mio_icif:module/item_module_resonance_field" /> | Leggings / Boots | - | 1 | Works | 2 EU/t |
| <ItemLink id="mio_icif:module/item_module_myofiber" /> | Leggings | 2 | 2* | Vector | 3 EU/t |
| <ItemLink id="mio_icif:module/item_module_thermoregulator" /> | Chestplate / Leggings | 1 | 1* | Bastion | 2 EU/t |
| <ItemLink id="mio_icif:module/item_module_emp_emitter" /> | Helmet / Chestplate | 2 | 2* | Veil | 4 EU/t |
| <ItemLink id="mio_icif:module/item_module_optical_camo" /> | Chestplate | 2 | 2* | Veil | 2 EU/t |
| <ItemLink id="mio_icif:module/item_module_toxin_filter" /> | Helmet / Chestplate / Leggings | 1 | 1 | Bastion | 1 EU/t |
| <ItemLink id="mio_icif:module/item_module_micro_capacitor" /> | Helmet / Chestplate / Leggings / Boots | 1 | 1 | Works | - |
| <ItemLink id="mio_icif:module/item_module_shock_gel" /> | Boots | 1 | 1* | Vector | 1 EU/t |
| <ItemLink id="mio_icif:module/item_module_recon_cloud" /> | Helmet | 2 | 2* | Veil | - |
| <ItemLink id="mio_icif:module/item_module_kinetic_mesh" /> | Chestplate | 2 | 2* | Bastion | - |
| <ItemLink id="mio_icif:module/item_module_self_repair" /> | Helmet / Chestplate / Leggings / Boots | 1 | 1 | Bastion | - |
| <ItemLink id="mio_icif:module/item_module_phase_jump_drive" /> | Leggings / Boots | - | 1 | Vector | - |
| <ItemLink id="mio_icif:module/item_module_phase_modulator" /> | Chestplate | - | 1 | Bastion | - |
| <ItemLink id="mio_icif:module/item_module_coherence_capacitor" /> | Leggings / Boots | - | 1 | Link | - |
| <ItemLink id="mio_icif:module/item_module_entanglement_relay" /> | Chestplate / Leggings | - | 1 | Link | - |
| <ItemLink id="mio_icif:module/item_module_compute_core" /> | Chestplate / Leggings | - | 1 | Link | 6 EU/t |

\* This unit uses the inner bay of a quantum piece. A unit that fits both suits takes 1 in either bay.

Mk.II works one level higher and uses 20 % less power. Resonance is the level above Mk.II.

## Older units

Nine older units are part of others now. No function is gone.

| Old unit | Now |
|---|---|
| <ItemLink id="mio_icif:module/item_module_ballistic" /> | <ItemLink id="mio_icif:module/item_module_smart_guidance" /> |
| <ItemLink id="mio_icif:module/item_module_blast_warning" /> | <ItemLink id="mio_icif:module/item_module_threat_sensor" /> |
| <ItemLink id="mio_icif:module/item_module_thermal_camo" /> | <ItemLink id="mio_icif:module/item_module_optical_camo" /> |
| <ItemLink id="mio_icif:module/item_module_jammer" /> | <ItemLink id="mio_icif:module/item_module_emp_emitter" /> |
| <ItemLink id="mio_icif:module/item_module_gecko_setae" /> | <ItemLink id="mio_icif:module/item_module_shock_gel" /> |
| <ItemLink id="mio_icif:module/item_module_heat_sink_fins" /> | <ItemLink id="mio_icif:module/item_module_thermoregulator" /> |
| <ItemLink id="mio_icif:module/item_module_hydrophobic" /> | <ItemLink id="mio_icif:module/item_module_toxin_filter" /> |
| <ItemLink id="mio_icif:module/item_module_kinetic_generator" /> | <ItemLink id="mio_icif:module/item_module_micro_capacitor" /> |
| <ItemLink id="mio_icif:module/item_module_solar_skin" /> | <ItemLink id="mio_icif:module/item_module_micro_capacitor" /> |

A suit from an older version changes by itself when you wear it or change it in the Armory. Schemes, enchantments, colors and cores stay. When two older units become one, the better one stays and the other comes back as an item.

## Nano to quantum

When you craft a quantum piece from a nano piece, the units for both suits move to it. The other units and the densifiers come back as items.

<SubPages id="suit/index.md" icons={true} />
