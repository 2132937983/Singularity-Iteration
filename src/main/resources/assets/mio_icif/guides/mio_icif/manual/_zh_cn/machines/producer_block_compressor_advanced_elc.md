---
navigation:
  title: "进阶高压压缩机"
  icon: mio_icif:producer/block_compressor_advanced_elc
  parent: machines.md
  position: 2
item_ids:
  - mio_icif:producer/block_compressor_advanced_elc
---

# 进阶高压压缩机

<Row>
  <BlockImage id="mio_icif:producer/block_compressor_advanced_elc" scale="3" />
</Row>

## 功能

进阶高压压缩机在MV下使用压缩机配方。

**原理：** 机器带一个液压蓄能器。油泵从电网给蓄能器充压，满压 32 MPa 约存 20,000 EU。冲压时蓄能器放压，所以冲压的功率可以远高于电网的输入。

**冲压：** 每次做和压缩机同样的功，但只用配方工时的四分之一，功率是配方的 4 倍。例：致密板 60 tick × 80 EU/t，工业钻石 90 tick × 120 EU/t。没写数值的配方 50 tick × 8 EU/t。

**油压：** 冲压随时可以开始，不用等蓄能器充满。供电够强时，它是压缩机的 4 倍速。油压越高压头越快：蓄能器满时，同样的功率再快 50%。蓄能器空而供电又弱时，机器按供电的多少降速。

界面画出环形机架里的四个压头，它们从四面同时压向中间的物料，由蓄能器油瓶供油。油位是当前油压，红线对应一次冲压所用的能量。

## 技术数据

<SiSpecs id="mio_icif:producer/block_compressor_advanced_elc" />

| 项目 | 数值 |
|---|---|
| 冲压功率 | 配方的 4 倍（默认 8 EU/t） |

表中的工时和耗电是没有超频时的值。每个超频升级让工时变为 0.7 倍、耗电变为 1.5 倍。界面和 JEI 显示当前输入的实际数值。

## 使用步骤

1. 将MV导线连接到机器。
2. 把要压缩的物品放入输入槽位。
3. 安装超频升级以加快加工。
4. 从输出槽位取出产物。

## 注意

- 红石信号使机器停止。红石信号反转升级可反转此行为。

> **警告：** 电压高于MV时，机器因过压爆炸。安装变压升级可提高电压等级。

## 配方

<RecipesFor id="mio_icif:producer/block_compressor_advanced_elc" fallbackText="-" />
