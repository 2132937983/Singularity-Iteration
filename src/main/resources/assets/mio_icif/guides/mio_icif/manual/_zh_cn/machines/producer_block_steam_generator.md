---
navigation:
  title: "蒸汽机"
  icon: mio_icif:producer/block_steam_generator
  parent: machines.md
  position: 61
item_ids:
  - mio_icif:producer/block_steam_generator
---

# 蒸汽机

<Row>
  <BlockImage id="mio_icif:producer/block_steam_generator" scale="3" />
</Row>

## 功能

蒸汽机利用热量（HU）和水产生蒸汽或过热蒸汽。
机器从正面以外的所有面接收热量。温度比沸点高 20 °C 时，恒温器停止取热，没有水时也一样。
界面设置水流量和压力阀。机器把蒸汽推入相邻储罐。
普通水会在锅炉里留下水垢，达到 100% 时机器停止。把机器拆下再放置即可清除水垢。蒸馏水不会产生水垢。
界面是电厂模拟屏：给水箱、锅筒与下方热源、出汽管、带临界点（374 °C，以上产过热蒸汽）和 500 °C 上限的温度计，以及水垢。左侧两列按钮调节压力阀和给水量。

## 技术数据

<SiSpecs id="mio_icif:producer/block_steam_generator" />

| 项目 | 数值 |
|---|---|
| 水 → 蒸汽 | 1 mB → 100 mB |

该方块不使用EU。

## 使用步骤

1. 把热能发生器放在蒸汽机旁边。
2. 把蒸馏水泵入机器。
3. 打开界面，设置水流量和压力阀。
4. 在机器旁放置储罐或蒸汽动能发生机，接收蒸汽。

## 注意

> **警告：** 超过 500 °C 时，蒸汽机爆炸并自毁。恒温器会把温度保持在上限以下。

> **警告：** 没有相邻方块接收的蒸汽会引起小型爆炸。

## 配方

<RecipesFor id="mio_icif:producer/block_steam_generator" fallbackText="-" />
