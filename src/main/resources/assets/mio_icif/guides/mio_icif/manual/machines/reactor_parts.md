---
navigation:
  title: "Reactor Parts"
  icon: mio_icif:reactor/item_reactor_golden_vent
  parent: generators.md
  position: 22
item_ids:
  - mio_icif:reactor/item_reactor_uranium_simple
  - mio_icif:reactor/item_reactor_uranium_dual
  - mio_icif:reactor/item_reactor_uranium_quad
  - mio_icif:reactor/item_reactor_mox_simple
  - mio_icif:reactor/item_reactor_mox_dual
  - mio_icif:reactor/item_reactor_mox_quad
  - mio_icif:reactor/item_reactor_proton_simple
  - mio_icif:reactor/item_reactor_proton_dual
  - mio_icif:reactor/item_reactor_proton_quad
  - mio_icif:reactor/item_reactor_proton_octuple
  - mio_icif:reactor/item_reactor_vent
  - mio_icif:reactor/item_reactor_vent_core
  - mio_icif:reactor/item_reactor_golden_vent
  - mio_icif:reactor/item_reactor_diamond_vent
  - mio_icif:reactor/item_reactor_iridium_vent
  - mio_icif:reactor/item_reactor_iridium_oc_vent
  - mio_icif:reactor/item_reactor_vent_spread
  - mio_icif:reactor/item_reactor_steam_vent
  - mio_icif:reactor/item_reactor_steam_vent_core
  - mio_icif:reactor/item_reactor_steam_vent_overclocked
  - mio_icif:reactor/item_reactor_steam_vent_advanced
  - mio_icif:reactor/item_reactor_heat_switch
  - mio_icif:reactor/item_reactor_heat_switch_core
  - mio_icif:reactor/item_reactor_heat_switch_spread
  - mio_icif:reactor/item_reactor_diamond_heat_switch
  - mio_icif:reactor/item_reactor_collant_simple
  - mio_icif:reactor/item_reactor_collant_triple
  - mio_icif:reactor/item_reactor_coolant_six
  - mio_icif:reactor/item_reactor_condensator
  - mio_icif:reactor/item_reactor_condensator_lap
  - mio_icif:reactor/item_reactor_heatpack
  - mio_icif:reactor/item_reactor_plate
  - mio_icif:reactor/item_reactor_heat_plate
  - mio_icif:reactor/item_reactor_explosive_plate
  - mio_icif:reactor/item_reactor_reflector
  - mio_icif:reactor/item_reactor_thick_reflector
  - mio_icif:reactor/item_reactor_iridium_reflector
---

# Reactor Parts

<Row>
  <ItemImage id="mio_icif:reactor/item_reactor_uranium_quad" scale="3" />
  <ItemImage id="mio_icif:reactor/item_reactor_golden_vent" scale="3" />
  <ItemImage id="mio_icif:reactor/item_reactor_diamond_heat_switch" scale="3" />
  <ItemImage id="mio_icif:reactor/item_reactor_coolant_six" scale="3" />
  <ItemImage id="mio_icif:reactor/item_reactor_reflector" scale="3" />
  <ItemImage id="mio_icif:reactor/item_reactor_plate" scale="3" />
</Row>

Fuel rods and parts go into the slots of the <ItemLink id="mio_icif:generator/block_nuclear_reactor_generator" /> and of the <ItemLink id="mio_icif:generator/block_steam_reactor" />.
The reactor calculates one cycle each second. HU is the unit of heat.
Try a layout in the [reactor simulator](reactor_simulator.md) before you build it: it uses the same rules.

## How the parts work together

1. Fuel rods make EU and heat in each cycle.
2. A rod gives its heat in equal shares to the parts beside it (left, right, above, below) that can store heat: vents, heat exchangers, coolant cells and condensators.
3. When no such part is beside the rod, all its heat goes into the hull of the reactor.
4. Vents remove heat from the reactor. This is the only real cooling.
5. Heat exchangers move heat between parts and the hull. They remove nothing.
6. Coolant cells and condensators store heat. They only give you time.

A layout is stable when its vents remove at least as much heat as its rods make, and when each part stays below its capacity.

> **WARNING:** A part that gets more heat than its capacity melts. The part and the heat in it are gone. From then on the rod gives its heat to the parts that are left, or to the hull. At the maximum hull heat the reactor explodes.

## Read the heat

- The reactor screen outlines the three hottest parts: green, amber above 50 % and red above 80 % of the capacity.
- The heat balance shows the heat made, the heat vented and the change of the hull in the last cycle. When the hull rises in each cycle, the layout is not stable.
- An empty reactor holds 10,000 HU in its hull. Platings raise this limit.
- What a hot hull does to the area around it is on the page of the <ItemLink id="mio_icif:generator/block_nuclear_reactor_generator" />.

## Fuel rods

A rod has 1, 2 or 4 fuel cells. Each cell sends **pulses**: 1 in a single rod, 2 in a dual rod, 3 in a quad rod, and 1 more for each neighbour that is a fuel rod, a reflector, a breeding rod or a neutron source.

- Output of a uranium cell: 5 EU/t for each pulse.
- Heat of a cell: 2 × pulses × (pulses + 1) HU per second.
- So more pulses give more EU from the same fuel, but the heat rises faster than the EU.
- Example: two single uranium rods side by side make 20 EU/t and 24 HU/s, the same as one dual rod.

The table is for a rod without neighbours, with the default server settings.

| Rod | Output | Heat | Life |
|---|---|---|---|
| <ItemLink id="mio_icif:reactor/item_reactor_uranium_simple" /> | 5 EU/t | 4 HU/s | 20,000 s |
| <ItemLink id="mio_icif:reactor/item_reactor_uranium_dual" /> | 20 EU/t | 24 HU/s | 20,000 s |
| <ItemLink id="mio_icif:reactor/item_reactor_uranium_quad" /> | 60 EU/t | 96 HU/s | 20,000 s |
| <ItemLink id="mio_icif:reactor/item_reactor_mox_simple" /> | 5–25 EU/t | 4 HU/s | 10,000 s |
| <ItemLink id="mio_icif:reactor/item_reactor_mox_dual" /> | 20–100 EU/t | 24 HU/s | 10,000 s |
| <ItemLink id="mio_icif:reactor/item_reactor_mox_quad" /> | 60–300 EU/t | 96 HU/s | 10,000 s |
| <ItemLink id="mio_icif:reactor/item_reactor_proton_simple" /> | 30–150 EU/t | 6 HU/s | 40,000 s |
| <ItemLink id="mio_icif:reactor/item_reactor_proton_dual" /> | 120–600 EU/t | 36 HU/s | 40,000 s |
| <ItemLink id="mio_icif:reactor/item_reactor_proton_quad" /> | 360–1,800 EU/t | 144 HU/s | 40,000 s |
| <ItemLink id="mio_icif:reactor/item_reactor_proton_octuple" /> | 720–3,600 EU/t | 288 HU/s | 40,000 s |

- MOX and proton rods make more EU when the hull is hot: the low value is for a cold hull, the high value for a hull at its limit.
- In fluid mode and in the steam reactor their heat doubles above half of the hull limit.
- A rod burns only while the reactor runs. A spent rod stays in its slot until you take it out.
- How to make the rods: see [Nuclear Fuel](nuclear_fuel.md).

## Heat vents

"Removes" is the heat that the vent sends out of the reactor each second. "From the hull" is the heat that it takes in from the hull each second.

| Vent | Removes | From the hull | Capacity |
|---|---|---|---|
| <ItemLink id="mio_icif:reactor/item_reactor_vent" /> | 6 HU/s | - | 1,000 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_vent_core" /> | 5 HU/s | 5 HU/s | 1,000 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_diamond_vent" /> | 12 HU/s | - | 1,000 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_golden_vent" /> | 20 HU/s | 36 HU/s | 1,000 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_iridium_vent" /> | 36 HU/s | - | 4,000 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_iridium_oc_vent" /> | 56 HU/s | 72 HU/s | 4,000 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_vent_spread" /> | 4 HU/s from each part beside it | - | - |

- The two overclocked vents take in 16 HU/s more than they remove. Put a <ItemLink id="mio_icif:reactor/item_reactor_vent_spread" /> on each of their four sides, or they melt.
- A <ItemLink id="mio_icif:reactor/item_reactor_vent_spread" /> stores no heat, so a rod gives it none. It does not cool condensators.

## Steam vents

In the <ItemLink id="mio_icif:generator/block_steam_reactor" /> a steam vent turns its heat into steam. In other reactors it works as a plain vent.
A vent must be hot to work well: at 100 HU or less it makes no steam, and it reaches the full value at its capacity.

| Vent | Removes | From the hull | Capacity |
|---|---|---|---|
| <ItemLink id="mio_icif:reactor/item_reactor_steam_vent" /> | 12 HU/s | - | 1,100 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_steam_vent_core" /> | 10 HU/s | 10 HU/s | 1,100 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_steam_vent_advanced" /> | 24 HU/s | - | 1,100 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_steam_vent_overclocked" /> | 40 HU/s | 72 HU/s | 1,100 HU |

## Heat exchangers

An exchanger compares how full it and its neighbours are, in percent of their capacity, and moves heat to the cooler side. The values are the most that it moves each second.

| Exchanger | With each part beside it | With the hull | Capacity |
|---|---|---|---|
| <ItemLink id="mio_icif:reactor/item_reactor_heat_switch" /> | 12 HU/s | 4 HU/s | 2,500 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_diamond_heat_switch" /> | 24 HU/s | 8 HU/s | 10,000 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_heat_switch_spread" /> | 36 HU/s | - | 5,000 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_heat_switch_core" /> | - | 72 HU/s | 5,000 HU |

Use an exchanger to spread the heat of a rod over more vents than fit beside the rod.

## Coolant cells and condensators

| Part | Capacity | How to use it again |
|---|---|---|
| <ItemLink id="mio_icif:reactor/item_reactor_collant_simple" /> | 10,000 HU | Vents and exchangers beside it cool it |
| <ItemLink id="mio_icif:reactor/item_reactor_collant_triple" /> | 30,000 HU | Same |
| <ItemLink id="mio_icif:reactor/item_reactor_coolant_six" /> | 60,000 HU | Same |
| <ItemLink id="mio_icif:reactor/item_reactor_condensator" /> | 20,000 HU | Craft it with redstone: 10,000 HU for each |
| <ItemLink id="mio_icif:reactor/item_reactor_condensator_lap" /> | 100,000 HU | Craft it with redstone (5,000 HU each) or lapis lazuli (40,000 HU each) |

- A condensator takes heat in and never gives it back. A full one takes no more heat and does not melt.
- The <ItemLink id="mio_icif:producer/block_redstone_reactor_coolant_injector" /> and the <ItemLink id="mio_icif:producer/block_lapis_reactor_coolant_injector" /> refill the condensators of a running reactor.
- A <ItemLink id="mio_icif:reactor/item_reactor_heatpack" /> does the opposite: while the hull is below 1,000 HU, it heats each heat-storing part beside it by 1 HU per second, up to 1,000 HU.

## Platings

| Plating | Hull limit | Explosion |
|---|---|---|
| <ItemLink id="mio_icif:reactor/item_reactor_plate" /> | +1,000 HU | -5 % |
| <ItemLink id="mio_icif:reactor/item_reactor_heat_plate" /> | +2,000 HU | -1 % |
| <ItemLink id="mio_icif:reactor/item_reactor_explosive_plate" /> | +500 HU | -10 % |

Platings add up. They also lower the chances of the fires and other effects of a hot hull. A higher hull limit also changes the output of MOX and proton rods, because it depends on the share of the limit.

## Neutron reflectors

A reflector beside a rod adds 1 pulse to each of its cells, as another rod does, but it burns no fuel and makes no heat of its own.

| Reflector | Life |
|---|---|
| <ItemLink id="mio_icif:reactor/item_reactor_reflector" /> | 30,000 pulses |
| <ItemLink id="mio_icif:reactor/item_reactor_thick_reflector" /> | 120,000 pulses |
| <ItemLink id="mio_icif:reactor/item_reactor_iridium_reflector" /> | No wear |

Each cell of each rod beside it uses 1 pulse per second. Beside one quad rod a <ItemLink id="mio_icif:reactor/item_reactor_reflector" /> lasts 7,500 seconds.

## Breeding rods and neutron sources

A <ItemLink id="mio_icif:reactor/item_reactor_lithium_cell" /> and a <ItemLink id="mio_icif:reactor/item_reactor_isotope_rod" /> count as a neighbour for the pulses, and turn into something new after some time. A <ItemLink id="mio_icif:normal/item_tritium_cell" /> and a <ItemLink id="mio_icif:normal/item_deuterium_cell" /> add one pulse as long as they last. The page [Nuclear Fuel](nuclear_fuel.md) tells how.

## Technical data of two parts

The tooltip of each part (hold Shift) shows the same kind of table.

<SiSpecs id="mio_icif:reactor/item_reactor_uranium_quad" />

<SiSpecs id="mio_icif:reactor/item_reactor_golden_vent" />

## Recipe

<RecipesFor id="mio_icif:reactor/item_reactor_vent" fallbackText="-" />

<RecipesFor id="mio_icif:reactor/item_reactor_heat_switch" fallbackText="-" />

<RecipesFor id="mio_icif:reactor/item_reactor_collant_simple" fallbackText="-" />

<RecipesFor id="mio_icif:reactor/item_reactor_plate" fallbackText="-" />

<RecipesFor id="mio_icif:reactor/item_reactor_reflector" fallbackText="-" />
