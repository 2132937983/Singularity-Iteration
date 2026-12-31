---
navigation:
  title: "Water Generator"
  icon: mio_icif:generator/block_water_generator
  parent: generators.md
  position: 37
item_ids:
  - mio_icif:generator/block_water_generator
---

# Water Generator

<Row>
  <BlockImage id="mio_icif:generator/block_water_generator" scale="3" />
</Row>

## Function

The machine converts water from water buckets into EU.
Moving water at the front face makes EU without buckets too: up to 4 EU/t by its speed (a river, the tide, flowing water or a waterfall, the same rules as the Water Kinetic Generator). Still water outside rivers and oceans makes nothing.
The screen shows the water in front with its speed, the tank and both outputs.

## Technical data

<SiSpecs id="mio_icif:generator/block_water_generator" />

| Item | Value |
|---|---|
| Water at the front face | 4 EU/t at an average current or faster, less at a slower one |

With a generator output multiplier other than 1.0 (config GeneratorOutput), the EU values change. The fuel use stays the same.

## Procedure

1. Place the generator with its front face in water.
2. Put a water bucket into the bucket slot.
3. Remove the empty bucket from the bucket slot.
4. Connect an LV cable to the generator.

## Recipe

<RecipesFor id="mio_icif:generator/block_water_generator" fallbackText="-" />
