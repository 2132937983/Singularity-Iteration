---
navigation:
  title: "Nuclear Fuel"
  icon: mio_icif:resource/item_uran
  parent: generators.md
  position: 22
item_ids:
  - mio_icif:normal/item_fuel_rod
  - mio_icif:resource/item_uran
  - mio_icif:resource/item_uran_235
  - mio_icif:resource/item_uran_235_small
  - mio_icif:resource/item_uran_238
  - mio_icif:resource/item_uran_238_small
  - mio_icif:resource/item_plutonium
  - mio_icif:resource/item_plutonium_small
  - mio_icif:resource/item_mox
  - mio_icif:reactor/item_proton_shard
  - mio_icif:reactor/item_proton_octuple_casing
  - mio_icif:reactor/item_reactor_lithium_cell
  - mio_icif:reactor/item_reactor_isotope_rod
  - mio_icif:normal/item_re_enriched_uranium
  - mio_icif:normal/item_tritium_cell
  - mio_icif:normal/item_deuterium_cell
  - mio_icif:resource/item_uranium_ingot
  - mio_icif:block_uranium
  - mio_icif:reactor/item_reactor_uranium_simple_depleted
  - mio_icif:reactor/item_reactor_uranium_dual_depleted
  - mio_icif:reactor/item_reactor_uranium_quad_deplete
  - mio_icif:reactor/item_reactor_mox_simple_depleted
  - mio_icif:reactor/item_reactor_mox_dual_deplete
  - mio_icif:reactor/item_reactor_mox_quad_deplete
  - mio_icif:reactor/item_reactor_proton_simple_depleted
  - mio_icif:reactor/item_reactor_proton_dual_depleted
  - mio_icif:reactor/item_reactor_proton_quad_depleted
  - mio_icif:reactor/item_reactor_proton_octuple_depleted
---

# Nuclear Fuel

<Row>
  <ItemImage id="mio_icif:resource/item_uran" scale="3" />
  <ItemImage id="mio_icif:resource/item_uran_235" scale="3" />
  <ItemImage id="mio_icif:resource/item_uran_238" scale="3" />
  <ItemImage id="mio_icif:resource/item_plutonium" scale="3" />
  <ItemImage id="mio_icif:resource/item_mox" scale="3" />
  <ItemImage id="mio_icif:reactor/item_proton_shard" scale="3" />
</Row>

This page follows the fuel: from uranium ore to a fuel rod, and from a spent rod to the next fuel.
How rods work in the reactor is on the page [Reactor Parts](reactor_parts.md).

> **WARNING:** Uranium, plutonium, MOX and most fuel rods are radioactive: they harm you while they are in your inventory. Wear a full hazmat suit, a full quantum suit, or a full nano suit with a working toxin filter, or carry them in a <ItemLink id="mio_icif:normal/item_contain_ment_box" />.

## Make the fuel

| Product | How |
|---|---|
| <ItemLink id="mio_icif:resource/item_uran" /> | Smelt <ItemLink id="mio_icif:resource/item_raw_uran_ore" />, or craft 6 <ItemLink id="mio_icif:resource/item_uran_238" /> and 3 <ItemLink id="mio_icif:resource/item_uran_235_small" /> |
| <ItemLink id="mio_icif:resource/item_uran_238" /> | From crushed uranium ore in the <ItemLink id="mio_icif:producer/block_centrifuge_elc" /> |
| <ItemLink id="mio_icif:resource/item_mox" /> | Craft 6 <ItemLink id="mio_icif:resource/item_uran_238" /> and 3 <ItemLink id="mio_icif:resource/item_plutonium" /> |
| <ItemLink id="mio_icif:reactor/item_proton_shard" /> | <ItemLink id="mio_icif:resource/item_plutonium" /> in the <ItemLink id="mio_icif:producer/block_molecular_transformer" />, 15,500,000 EU |
| <ItemLink id="mio_icif:normal/item_fuel_rod" /> | Extrude an iron plate in the <ItemLink id="mio_icif:producer/block_metal_former" /> |

Uranium ore gives the most when you wash it first: see [Ores and Materials](ores.md).

## Fill the rods

Put a <ItemLink id="mio_icif:normal/item_fuel_rod" /> and the fuel into the <ItemLink id="mio_icif:producer/block_canner_elc" /> (canning mode).

| Fuel | Rod |
|---|---|
| <ItemLink id="mio_icif:resource/item_uran" /> | <ItemLink id="mio_icif:reactor/item_reactor_uranium_simple" /> |
| <ItemLink id="mio_icif:resource/item_mox" /> | <ItemLink id="mio_icif:reactor/item_reactor_mox_simple" /> |
| <ItemLink id="mio_icif:reactor/item_proton_shard" /> | <ItemLink id="mio_icif:reactor/item_reactor_proton_simple" /> |
| <ItemLink id="mio_icif:resource/item_uran_238" /> | <ItemLink id="mio_icif:reactor/item_reactor_isotope_rod" /> |
| <ItemLink id="mio_icif:resource/item_lithium_dust" /> | <ItemLink id="mio_icif:reactor/item_reactor_lithium_cell" /> |
| <ItemLink id="mio_icif:cell/item_cell_unstable_hotwater" /> | <ItemLink id="mio_icif:normal/item_deuterium_cell" /> |

- Dual rod: 2 single rods and 1 iron plate. Quad rod: 4 single rods, 3 iron plates and 2 copper plates.
- <ItemLink id="mio_icif:reactor/item_reactor_proton_octuple" />: craft 2 unused <ItemLink id="mio_icif:reactor/item_reactor_proton_quad" /> and 4 dense iron plates to a <ItemLink id="mio_icif:reactor/item_proton_octuple_casing" />, then put it into the <ItemLink id="mio_icif:producer/block_molecular_transformer" /> (2,108,000,000 EU).

## Reprocess spent rods

Put the spent rod into the <ItemLink id="mio_icif:producer/block_centrifuge_elc" />. For uranium and proton rods the machine must reach 4,000 HU first.

| Spent rod | Gives |
|---|---|
| <ItemLink id="mio_icif:reactor/item_reactor_uranium_simple_depleted" /> | 1 <ItemLink id="mio_icif:resource/item_plutonium_small" />, 4 <ItemLink id="mio_icif:resource/item_uran_238" />, 1 <ItemLink id="mio_icif:resource/item_iron_dust" /> |
| <ItemLink id="mio_icif:reactor/item_reactor_uranium_dual_depleted" /> | 2 <ItemLink id="mio_icif:resource/item_plutonium_small" />, 8 <ItemLink id="mio_icif:resource/item_uran_238" />, 3 <ItemLink id="mio_icif:resource/item_iron_dust" /> |
| <ItemLink id="mio_icif:reactor/item_reactor_uranium_quad_deplete" /> | 4 <ItemLink id="mio_icif:resource/item_plutonium_small" />, 16 <ItemLink id="mio_icif:resource/item_uran_238" />, 7 <ItemLink id="mio_icif:resource/item_iron_dust" /> |
| <ItemLink id="mio_icif:reactor/item_reactor_mox_simple_depleted" /> | 1 <ItemLink id="mio_icif:resource/item_plutonium_small" />, 3 <ItemLink id="mio_icif:resource/item_plutonium" />, 1 <ItemLink id="mio_icif:resource/item_iron_dust" /> |
| <ItemLink id="mio_icif:reactor/item_reactor_mox_dual_deplete" /> | 2 <ItemLink id="mio_icif:resource/item_plutonium_small" />, 6 <ItemLink id="mio_icif:resource/item_plutonium" />, 3 <ItemLink id="mio_icif:resource/item_iron_dust" /> |
| <ItemLink id="mio_icif:reactor/item_reactor_mox_quad_deplete" /> | 4 <ItemLink id="mio_icif:resource/item_plutonium_small" />, 12 <ItemLink id="mio_icif:resource/item_plutonium" />, 7 <ItemLink id="mio_icif:resource/item_iron_dust" /> |
| <ItemLink id="mio_icif:reactor/item_reactor_proton_simple_depleted" /> | 4 <ItemLink id="mio_icif:resource/item_uran_238" />, 1 <ItemLink id="mio_icif:resource/item_iron_dust" /> |
| <ItemLink id="mio_icif:reactor/item_reactor_proton_dual_depleted" /> | 8 <ItemLink id="mio_icif:resource/item_uran_238" />, 3 <ItemLink id="mio_icif:resource/item_iron_dust" /> |
| <ItemLink id="mio_icif:reactor/item_reactor_proton_quad_depleted" /> | 16 <ItemLink id="mio_icif:resource/item_uran_238" />, 7 <ItemLink id="mio_icif:resource/item_iron_dust" /> |
| <ItemLink id="mio_icif:reactor/item_reactor_proton_octuple_depleted" /> | 32 <ItemLink id="mio_icif:resource/item_uran_238" />, 14 <ItemLink id="mio_icif:resource/item_iron_dust" /> |

Nine small piles make one full piece. So uranium rods give the first plutonium, and a MOX rod gives back the plutonium that it was made of and a little more.

## Breed new material

Put a breeding rod beside a burning fuel rod. It needs 10,000 points of progress. Each cell of the fuel rod gives 1 point per second, and 1 more for each full 3,000 HU in the hull.

| Rod | Becomes | Note |
|---|---|---|
| <ItemLink id="mio_icif:reactor/item_reactor_lithium_cell" /> | <ItemLink id="mio_icif:normal/item_tritium_cell" /> | Each pulse also puts 1 HU into the hull |
| <ItemLink id="mio_icif:reactor/item_reactor_isotope_rod" /> | <ItemLink id="mio_icif:normal/item_re_enriched_uranium" /> | With coal dust it becomes <ItemLink id="mio_icif:resource/item_uran" /> |

- A breeding rod raises the heat of the fuel rod beside it, like another neighbour, but gives no EU for it.
- Beside one quad rod and with a cool hull, the breeding takes 2,500 seconds.

## Neutron sources

| Rod | Life | Heat |
|---|---|---|
| <ItemLink id="mio_icif:normal/item_tritium_cell" /> | 10,000 s | 1 HU/s |
| <ItemLink id="mio_icif:normal/item_deuterium_cell" /> | 5,000 s | - |

A neutron source adds 1 pulse to the rods beside it, with EU and heat. It also decays while the reactor is off. At the end a <ItemLink id="mio_icif:normal/item_fuel_rod" /> is left.

## Recipe

<RecipesFor id="mio_icif:resource/item_uran" fallbackText="-" />

<RecipesFor id="mio_icif:resource/item_mox" fallbackText="-" />

<RecipesFor id="mio_icif:reactor/item_reactor_uranium_dual" fallbackText="-" />

<RecipesFor id="mio_icif:reactor/item_reactor_uranium_quad" fallbackText="-" />

<RecipesFor id="mio_icif:reactor/item_proton_octuple_casing" fallbackText="-" />
