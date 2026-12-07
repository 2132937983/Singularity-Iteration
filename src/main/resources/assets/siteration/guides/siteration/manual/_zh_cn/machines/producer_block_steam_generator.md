---
navigation:
  title: "蒸汽机"
  icon: siteration:producer/block_steam_generator
  parent: machines.md
  position: 61
item_ids:
  - siteration:producer/block_steam_generator
---

# 蒸汽机

<Row>
  <BlockImage id="siteration:producer/block_steam_generator" scale="3" />
</Row>

## 功能

蒸汽机利用热量（HU）和水产生蒸汽或过热蒸汽。
机器从正面以外的所有面接收热量。
界面设置水流量和压力阀。机器把蒸汽推入相邻储罐。
普通水使锅炉钙化，并使机器停止。蒸馏水不会造成钙化。
界面是电厂模拟屏：给水箱、锅筒与下方热源、出汽管、带临界点（374 °C，以上产过热蒸汽）和 500 °C 上限的温度计，以及水垢。左侧两列按钮调节压力阀和给水量。

## 电力数据

| 项目 | 数值 |
|---|---|
| 水 → 蒸汽 | 1 mB → 100 mB |
| 热量输入 | 最多 1,200 HU/t |
| 过热蒸汽 | 220 bar 起 (压力阀最高 300 bar) |

该方块不使用EU。

## 使用步骤

1. 把热能发生器放在蒸汽机旁边。
2. 把蒸馏水泵入机器。
3. 打开界面，设置水流量和压力阀。
4. 在机器旁放置储罐或蒸汽动能发生机，接收蒸汽。

## 注意


> **警告：** 系统热量超过上限时，蒸汽机爆炸并自毁。


> **警告：** 没有相邻方块接收的蒸汽会引起小型爆炸。


## 配方

<RecipesFor id="siteration:producer/block_steam_generator" fallbackText="-" />
