---
navigation:
  title: "太阳能蒸馏机"
  icon: mio_icif:producer/block_solar_distiller
  parent: machines.md
  position: 60
item_ids:
  - mio_icif:producer/block_solar_distiller
---

# 太阳能蒸馏机

<Row>
  <BlockImage id="mio_icif:producer/block_solar_distiller" scale="3" />
</Row>

## 功能

太阳能蒸馏机利用阳光把水变为蒸馏水。机器不消耗EU。
机器只在主世界、白天、晴天且上方无遮挡时工作。

## 技术数据

<SiSpecs id="mio_icif:producer/block_solar_distiller" />

该方块不使用EU。

## 使用步骤

1. 把太阳能蒸馏机放在主世界的露天位置。
2. 把水桶或水单元放入水输入槽位，或连接输水管道。
3. 把空单元或空桶放入蒸馏水槽位，收集产物。

## 并联

东南西北相邻的太阳能蒸馏机会自动连成一组，最多 1024 台，上下叠放的不连。

- 整组共用水和蒸馏水：在任意一台接水管、放水桶或水单元，水会进入整组；在任意一台抽蒸馏水或放空桶、空单元，从整组取。整组的容量是各台加起来的。
- 每秒把整组的水和蒸馏水拉平一次，所以每台都有水可用。
- 流体弹出升级、流体抽入升级装在任意一台上，作用于整组的水罐。
- 速度不变：每台仍按自己头顶的阳光工作，整组的产量是正在工作的台数相加。
- 连在一起的方块之间不画边框，看起来是一整片；没连上的地方保留边框。
- 拆掉一台只带走它自己罐里的那份。

## 配方

<RecipesFor id="mio_icif:producer/block_solar_distiller" fallbackText="-" />
