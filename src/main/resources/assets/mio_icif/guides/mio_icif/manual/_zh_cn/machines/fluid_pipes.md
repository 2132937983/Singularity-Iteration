---
navigation:
  title: "流体管道"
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

# 流体管道

<Row>
  <ItemImage id="mio_icif:pipe/fluid_pipe_bronze_tiny" scale="3" />
  <ItemImage id="mio_icif:pipe/fluid_pipe_bronze_small" scale="3" />
  <ItemImage id="mio_icif:pipe/fluid_pipe_bronze_medium" scale="3" />
  <ItemImage id="mio_icif:pipe/fluid_pipe_bronze_large" scale="3" />
  <ItemImage id="mio_icif:pipe/fluid_pipe_steel_large" scale="3" />
</Row>

## 功能

流体管道把机器推出的流体送到接收流体的储罐和机器。
青铜和钢各有四种尺寸。管道越粗，每 tick 输送越多；钢管的输送量是青铜管的两倍。

## 技术数据

青铜：

<SiSpecs id="mio_icif:pipe/fluid_pipe_bronze_small" />

钢：

<SiSpecs id="mio_icif:pipe/fluid_pipe_steel_small" />

传输量是一根管道每 tick 交给机器的总量，多台机器共用。

## 使用步骤

1. 第一根管道贴着储罐或机器放置。新管道只打开朝向所点方块的那一面。
2. 接下来的管道依次放在末端，会与所点的管道相连。
3. 用<ItemLink id="mio_icif:item_tool_wrench" />右键一侧，打开或关闭这个接口。两根管道之间的接口两边一起变。

## 注意

- 管道不会抽取。要由输出流体的机器、<ItemLink id="mio_icif:producer/block_pump_elc" />或<ItemLink id="mio_icif:upgrade/fluid_ejector_upgrade" />把流体推进去。
- 一根管道一次只装一种流体。管道之间的流体会相互均衡。
- 拆下的物品不带流体。管内超过 1,000 mB 时，拆除后会留下一格流体源；更少的则消失。
- [输水管道](pipe_block_pipe_water.md)会自动连接旁边的一切。

## 配方

钢管的配方形状相同，材料换成钢。

<RecipesFor id="mio_icif:pipe/fluid_pipe_bronze_tiny" fallbackText="-" />

<RecipesFor id="mio_icif:pipe/fluid_pipe_bronze_small" fallbackText="-" />

<RecipesFor id="mio_icif:pipe/fluid_pipe_bronze_medium" fallbackText="-" />

<RecipesFor id="mio_icif:pipe/fluid_pipe_bronze_large" fallbackText="-" />

<RecipesFor id="mio_icif:pipe/fluid_pipe_steel_tiny" fallbackText="-" />

<RecipesFor id="mio_icif:pipe/fluid_pipe_steel_small" fallbackText="-" />

<RecipesFor id="mio_icif:pipe/fluid_pipe_steel_medium" fallbackText="-" />

<RecipesFor id="mio_icif:pipe/fluid_pipe_steel_large" fallbackText="-" />
