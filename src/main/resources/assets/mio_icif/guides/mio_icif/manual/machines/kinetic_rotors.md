---
navigation:
  title: "Rotors"
  icon: mio_icif:rotors/item_iron_rotor
  parent: generators.md
  position: 41
item_ids:
  - mio_icif:rotors/item_wood_rotor
  - mio_icif:rotors/item_iron_rotor
  - mio_icif:rotors/item_bronze_rotor
  - mio_icif:rotors/item_adviron_rotor
  - mio_icif:rotors/item_titanium_iron_alloy_rotor
  - mio_icif:rotors/item_carbon_rotor
  - mio_icif:rotors/item_super_iridium_alloy_rotor
  - mio_icif:resource/item_wood_rotor_blade
  - mio_icif:resource/item_iron_rotor_blade
  - mio_icif:resource/item_bronze_rotor_blade
  - mio_icif:resource/item_adviron_rotor_blade
  - mio_icif:resource/item_carbon_rotorblade
  - mio_icif:resource/item_titanium_iron_alloy_rotor_blade
  - mio_icif:resource/item_super_iridium_alloy_rotor_blade
  - mio_icif:resource/item_iron_shaft
  - mio_icif:resource/item_bronze_shaft
  - mio_icif:resource/item_adviron_shaft
  - mio_icif:resource/item_titanium_shaft
---

# Rotors

<Row>
  <ItemImage id="mio_icif:rotors/item_wood_rotor" scale="3" />
  <ItemImage id="mio_icif:rotors/item_iron_rotor" scale="3" />
  <ItemImage id="mio_icif:rotors/item_bronze_rotor" scale="3" />
  <ItemImage id="mio_icif:rotors/item_adviron_rotor" scale="3" />
  <ItemImage id="mio_icif:rotors/item_titanium_iron_alloy_rotor" scale="3" />
  <ItemImage id="mio_icif:rotors/item_carbon_rotor" scale="3" />
  <ItemImage id="mio_icif:rotors/item_super_iridium_alloy_rotor" scale="3" />
</Row>

A rotor turns wind or flowing water into kinetic energy (KU). It goes into the rotor slot of the <ItemLink id="mio_icif:kugenerator/block_wind_kinetic_generator" /> or of the <ItemLink id="mio_icif:kugenerator/block_water_kinetic_generator" />. A <ItemLink id="mio_icif:generator/block_kinetic_generator" /> behind the machine makes EU from the KU.

## Choose a rotor

| Rotor | Diameter | Efficiency | Wind range (MCU) | Life in wind | Life in water |
|---|---|---|---|---|---|
| <ItemLink id="mio_icif:rotors/item_wood_rotor" /> | 5 | 25 % | 10–60 | 4.8 h | not in water |
| <ItemLink id="mio_icif:rotors/item_iron_rotor" /> | 7 | 50 % | 14–75 | 38.4 h | 12 h |
| <ItemLink id="mio_icif:rotors/item_bronze_rotor" /> | 7 | 50 % | 14–75 | 38.4 h | 12 h |
| <ItemLink id="mio_icif:rotors/item_adviron_rotor" /> | 9 | 75 % | 17–90 | 76.8 h | 24 h |
| <ItemLink id="mio_icif:rotors/item_titanium_iron_alloy_rotor" /> | 9 | 91 % | 12–100 | 85.7 h | 26.8 h |
| <ItemLink id="mio_icif:rotors/item_carbon_rotor" /> | 11 | 100 % | 20–110 | 268.8 h | 84 h |
| <ItemLink id="mio_icif:rotors/item_super_iridium_alloy_rotor" /> | 11 | 100 % | 18–155 | ∞ | ∞ |

- Diameter: the rotor needs a free disc of this many blocks in front of the machine. In water it decides the output.
- Efficiency: the part of the wind that becomes KU. It does not count in water.
- Wind range: below the first figure the rotor gives nothing. The second figure is the storm limit.
- Life: hours of work in real time. A rotor does not wear when it stands still or when no machine takes its KU. The enchantment Unbreaking works on it.

## In wind

- Output: wind × efficiency × 27 KU/t. The rotor gives all of it when it faces the wind, and 70 % when it stands sideways to it.
- Blocks in front of the rotor, to a depth of three diameters, make the wind weaker. So does another <ItemLink id="mio_icif:kugenerator/block_wind_kinetic_generator" /> in line in front of it.
- Above the storm limit the Storm guard stops the rotor: no output and no wear. A new machine has it on. When you switch it off, the rotor goes on turning and wears four times as fast.

## In water

- Every rotor but the wooden one works in water.
- Only the diameter counts, so an <ItemLink id="mio_icif:rotors/item_iron_rotor" /> gives as much as a <ItemLink id="mio_icif:rotors/item_bronze_rotor" />, and a <ItemLink id="mio_icif:rotors/item_adviron_rotor" /> as much as a <ItemLink id="mio_icif:rotors/item_titanium_iron_alloy_rotor" />.
- The page of the <ItemLink id="mio_icif:kugenerator/block_water_kinetic_generator" /> explains currents and tides.

## Recipe

A rotor is made of blades around a shaft. The <ItemLink id="mio_icif:producer/block_metal_former" /> extrudes a metal block into a shaft; the <ItemLink id="mio_icif:rotors/item_wood_rotor" /> has an iron ingot in its place.

<RecipesFor id="mio_icif:rotors/item_wood_rotor" fallbackText="-" />

<RecipesFor id="mio_icif:rotors/item_iron_rotor" fallbackText="-" />

<RecipesFor id="mio_icif:rotors/item_bronze_rotor" fallbackText="-" />

<RecipesFor id="mio_icif:rotors/item_adviron_rotor" fallbackText="-" />

<RecipesFor id="mio_icif:rotors/item_titanium_iron_alloy_rotor" fallbackText="-" />

<RecipesFor id="mio_icif:rotors/item_carbon_rotor" fallbackText="-" />

<RecipesFor id="mio_icif:rotors/item_super_iridium_alloy_rotor" fallbackText="-" />
