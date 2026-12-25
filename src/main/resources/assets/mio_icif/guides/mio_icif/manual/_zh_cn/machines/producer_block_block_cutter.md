---
navigation:
  title: "方块切割机"
  icon: mio_icif:producer/block_block_cutter
  parent: machines.md
  position: 14
item_ids:
  - mio_icif:producer/block_block_cutter
  - mio_icif:resource/item_iron_cut_blade
  - mio_icif:resource/item_adviron_cutblade
  - mio_icif:resource/item_diamond_cut_blade
---

# 方块切割机

<Row>
  <BlockImage id="mio_icif:producer/block_block_cutter" scale="3" />
</Row>

## 功能

方块切割机消耗EU并使用切割刀片切割方块。金属块变为板。原木变为木板。
原木切成同种木材的木板：所有原木、木头、菌柄及其去皮变种、竹块，以及其他模组中有木板合成配方的木材。一个原木得 6 块木板（手工 4 块），一个竹块得 3 块（手工 2 块）。

**工时：** 越硬的材料锯得越久。金属块和黑曜石按 150 tick × 硬度、16 EU/t：铜、金、锡、铅块 150 tick（2,400 EU）；铁、青铜、青金石、精炼铁块 750 tick（12,000 EU）；黑曜石 1,200 tick（19,200 EU）。原木和木板 100 tick × 2 EU/t。没写数值的配方 900 tick × 48 EU/t。

**刀片磨损：** 每个配方要求最低刀片硬度。铁切割刀片硬度 2、耐久 64；钻石切割刀片硬度 8、耐久 1,024。每切一块，刀片磨损 (材料硬度 ÷ 刀片硬度)²，不满 1 点的磨损会累计，磨穿时刀片碎掉。例：铁刀片能切 64 块硬度 2 的材料，或 256 块硬度 1 的材料。没有刀片或刀片太软时，状态显示「刀片太软或没有刀片」。

## 技术数据

<SiSpecs id="mio_icif:producer/block_block_cutter" />

| 项目 | 数值 |
|---|---|
| 单次工作时间 | 按配方（金属块 150 tick × 硬度） |
| 单次耗电 | 按配方（铁块 12,000 EU） |

表中的工时和耗电是没有超频时的值。每个超频升级让工时变为 0.7 倍、耗电变为 1.6 倍。界面和 JEI 显示当前输入的实际数值。

## 使用步骤

1. 将MV导线连接到机器。
2. 把切割刀片放入刀片槽位。
3. 把要切割的方块放入输入槽位。
4. 从输出槽位取出产物。

## 注意

- 红石信号使机器停止。红石信号反转升级可反转此行为。

> **警告：** 电压高于MV时，机器因过压爆炸。安装变压升级可提高电压等级。

- <ItemLink id="mio_icif:resource/item_adviron_cutblade" />介于另外两种刀片之间：硬度 5，耐久 256。

## 配方

<RecipesFor id="mio_icif:producer/block_block_cutter" fallbackText="-" />
