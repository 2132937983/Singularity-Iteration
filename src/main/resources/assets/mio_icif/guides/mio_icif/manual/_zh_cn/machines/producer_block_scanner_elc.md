---
navigation:
  title: "模式扫描机"
  icon: mio_icif:producer/block_scanner_elc
  parent: machines.md
  position: 51
item_ids:
  - mio_icif:producer/block_scanner_elc
---

# 模式扫描机

<Row>
  <BlockImage id="mio_icif:producer/block_scanner_elc" scale="3" />
</Row>

## 功能

模式扫描机消耗EU扫描物品，并记录其模式、UU物质消耗和EU消耗。
扫描完成后，机器消耗该物品。机器把模式存入模式存储水晶或相邻的模式存储机。

## 电力数据

| 项目 | 数值 |
|---|---|
| 输入电压等级 | HV (512 EU) |
| 最大输入 | 512 EU/t |
| 储能 | 512,000 EU |
| 工作耗电 | 256 EU/t |
| 单次工作时间 | 3,300 tick (165 s) |
| 单次耗电 | 844,800 EU |

这些数值由本版本的方块实体实测得出。

## 使用步骤

1. 将HV导线连接到机器。
2. 把要扫描的物品放入扫描槽位。
3. 放入空白模式存储水晶，或在旁边放置模式存储机。
4. 扫描完成后，在界面中保存结果。

## 哪些物品有价格

- 扫描仪按已知价格和能读取的配方算出价格。没有配方时，使用写明的材料价格，或同种材料的已知价格。
- 都没有时，物品不能复制，界面显示“没有价格来源”。锻造台的配方不能读取，所以下界合金装备不能复制。
- 机器配方的耗电也计入价格：每100万EU增加6 mB。一个配方有几种产物时，每种都按全部原料计价，再除以自己的数量。
- 配方用到的流体也计入价格。流体没有价格时，不能用这个配方计算价格。
- 写明的材料价格是最低价。配方成本更高时，使用配方成本。
- 工业货币、创造物品和所有装有流体的容器（不分模组）不能扫描，界面显示“不可扫描”。空容器不受这条限制，仍按其他规则判断。
- 其他模组的物品没有价格来源时，默认不能复制。配置项`ScannerPricing.estimateOtherMods`可以改成公式估价，但估价常常过低。
- 数据包可以在`uu_replication`中给物品定价，也可以在`data/mio_icif/uu/scanner/base_materials.json`中给材料定最低价，在`data/mio_icif/uu/scanner/machine_costs.json`中设置耗电折算和流体价格（单位mB，只供扫描仪使用）。
- 旧存档里的扫描价格会重新计算，没有价格来源的会删除。已有的水晶会保留，等物品有了价格才能继续复制。

## 注意

- 存储中已有的物品，机器不会再次扫描。
- 红石信号使机器停止。

> **警告：** 电压高于HV时，机器因过压爆炸。


## 配方

<RecipesFor id="mio_icif:producer/block_scanner_elc" fallbackText="-" />
