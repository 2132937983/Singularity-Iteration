---
navigation:
  title: "模式存储机"
  icon: mio_icif:producer/block_pattern_storage
  parent: machines.md
  position: 52
item_ids:
  - mio_icif:producer/block_pattern_storage
  - mio_icif:resource/item_crystal_memory
  - mio_icif:resource/item_crystal_memory_raw
---

# 模式存储机

<Row>
  <BlockImage id="mio_icif:producer/block_pattern_storage" scale="3" />
</Row>

## 功能

模式存储机最多保存64个用于UU物质复制的物品模式。
机器通过模式存储水晶导入和导出模式。导出一次消耗100 EU，导入不耗电。
相邻的模式扫描机自动把新模式存到这里，不耗电。相邻的复制机使用这里的模式。

## 技术数据

<SiSpecs id="mio_icif:producer/block_pattern_storage" />

## 使用步骤

1. 把模式存储机放在模式扫描机和复制机之间。
2. 要导出模式，将LV导线连接到机器。
3. 点击界面上方模式库里的物品选择模式，也可以用左下角展示舱下面的箭头切换。
4. 把模式存储水晶放入槽位，导入或导出模式。

## 注意

- 界面显示复制机现在复制一个物品需要的UU物质、EU和时间。保存时的价格不同时，也会显示出来。
- 没有价格的模式会保留，界面显示“暂不能复制”。模式库里这样的模式右下角有红点。
- 水晶显示扫描时的价格和扫描耗电。复制机始终使用现价。

> **警告：** 电压高于LV时，机器因过压爆炸。

## 配方

<RecipesFor id="mio_icif:producer/block_pattern_storage" fallbackText="-" />
