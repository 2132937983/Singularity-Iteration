---
navigation:
  title: "压缩机"
  icon: mio_icif:producer/block_compressor_elc
  parent: machines.md
  position: 17
item_ids:
  - mio_icif:producer/block_compressor_elc
  - mio_icif:normal/item_industrial_diamond
---

# 压缩机

<Row>
  <BlockImage id="mio_icif:producer/block_compressor_elc" scale="3" />
</Row>

## 功能

压缩机消耗EU压缩物品。粉末变为板，锭变为块，空单元变为压缩空气单元。

**原理：** 液压机的压实功 W = ∫P dV。每次冲程扫过的体积 V 相同，平均油压就是 W ÷ V，越硬的物料要越高的压力。液压机的功率等于压力乘流量，所以每条配方有自己的工时和功率。界面上的 MPa 由每次耗电算出。

| 配方类型 | 工时 × 功率 | 每次耗电 |
|---|---|---|
| 软材料（雪块等） | 65 tick × 5 EU/t | 325 EU |
| 致密板 | 240 tick × 20 EU/t | 4,800 EU |
| 工业钻石 | 360 tick × 30 EU/t | 10,800 EU |
| 没写数值的配方 | 200 tick × 2 EU/t | 400 EU |

界面画出液压机的侧视图，压头随进度压下和回程。

## 技术数据

<SiSpecs id="mio_icif:producer/block_compressor_elc" />

表中的工时和耗电是没有超频时的值。每个超频升级让工时变为 0.7 倍、耗电变为 1.5 倍。界面和 JEI 显示当前输入的实际数值。

## 使用步骤

1. 将LV导线连接到机器。
2. 把要压缩的物品放入输入槽位。
3. 安装超频升级以加快加工。
4. 从输出槽位取出产物。

## 注意

- 红石信号使机器停止。红石信号反转升级可反转此行为。

> **警告：** 电压高于LV时，机器因过压爆炸。安装变压升级可提高电压等级。

## 配方

<RecipesFor id="mio_icif:producer/block_compressor_elc" fallbackText="-" />
