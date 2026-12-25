---
navigation:
  title: "Fluid Pipes"
  icon: mio_icif:pipe/fluid_pipe_bronze_small
  parent: heavy.md
  position: 17
item_ids:
  - mio_icif:pipe/fluid_pipe_bronze_tiny
  - mio_icif:pipe/fluid_pipe_bronze_small
  - mio_icif:pipe/fluid_pipe_bronze_medium
  - mio_icif:pipe/fluid_pipe_bronze_large
  - mio_icif:pipe/fluid_pipe_steel_tiny
  - mio_icif:pipe/fluid_pipe_steel_small
  - mio_icif:pipe/fluid_pipe_steel_medium
  - mio_icif:pipe/fluid_pipe_steel_large
---

# Fluid Pipes

<Row>
  <ItemImage id="mio_icif:pipe/fluid_pipe_bronze_tiny" scale="3" />
  <ItemImage id="mio_icif:pipe/fluid_pipe_bronze_small" scale="3" />
  <ItemImage id="mio_icif:pipe/fluid_pipe_bronze_medium" scale="3" />
  <ItemImage id="mio_icif:pipe/fluid_pipe_bronze_large" scale="3" />
  <ItemImage id="mio_icif:pipe/fluid_pipe_steel_large" scale="3" />
</Row>

## Function

Fluid pipes carry fluid from a machine that pushes it out to the tanks and machines that take it.
There are four sizes in bronze and in steel. A larger pipe carries more in each tick. Steel carries twice as much as bronze.

## Technical data

Bronze:

<SiSpecs id="mio_icif:pipe/fluid_pipe_bronze_small" />

Steel:

<SiSpecs id="mio_icif:pipe/fluid_pipe_steel_small" />

The transfer is the total that one pipe gives to machines in one tick. Several machines share it.

## Procedure

1. Place the first pipe against the tank or the machine. A new pipe opens only the side toward the block that you clicked.
2. Place each next pipe on the end of the line. It joins the pipe that you clicked.
3. Right-click a side with a <ItemLink id="mio_icif:item_tool_wrench" /> to open or close that joint. Between two pipes the joint opens or closes on both.

## Notes

- The pipe does not pull. A machine with a fluid output, a <ItemLink id="mio_icif:producer/block_pump_elc" /> or a <ItemLink id="mio_icif:upgrade/fluid_ejector_upgrade" /> must push the fluid in.
- A pipe holds one fluid at a time. Between pipes the fluid evens out.
- The item never carries fluid. A pipe that you break with more than 1,000 mB inside leaves one source block of it; smaller amounts are lost.
- The [Water Pipe](pipe_block_pipe_water.md) connects by itself to everything beside it.

## Recipe

The steel pipes use the same patterns with steel.

<RecipesFor id="mio_icif:pipe/fluid_pipe_bronze_tiny" fallbackText="-" />

<RecipesFor id="mio_icif:pipe/fluid_pipe_bronze_small" fallbackText="-" />

<RecipesFor id="mio_icif:pipe/fluid_pipe_bronze_medium" fallbackText="-" />

<RecipesFor id="mio_icif:pipe/fluid_pipe_bronze_large" fallbackText="-" />

<RecipesFor id="mio_icif:pipe/fluid_pipe_steel_tiny" fallbackText="-" />

<RecipesFor id="mio_icif:pipe/fluid_pipe_steel_small" fallbackText="-" />

<RecipesFor id="mio_icif:pipe/fluid_pipe_steel_medium" fallbackText="-" />

<RecipesFor id="mio_icif:pipe/fluid_pipe_steel_large" fallbackText="-" />
