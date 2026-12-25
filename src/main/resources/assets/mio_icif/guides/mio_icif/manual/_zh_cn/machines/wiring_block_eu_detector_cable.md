---
navigation:
  title: "EU检测导线"
  icon: mio_icif:wiring/block_eu_detector_cable
  parent: power.md
  position: 9
item_ids:
  - mio_icif:wiring/block_eu_detector_cable
---

# EU检测导线

<Row>
  <BlockImage id="mio_icif:wiring/block_eu_detector_cable" scale="3" />
</Row>

## 功能

EU检测导线是IV导线，测量流经导线的EU。
有EU流过时，导线发出满强度红石信号。
比较器读不到电流大小（输出为 0），只能用红石灯或红石线检测有没有电流。

## 技术数据

<SiSpecs id="mio_icif:wiring/block_eu_detector_cable" />

该方块不使用EU。

## 使用步骤

1. 用EU检测导线替换线路中的一格导线。
2. 在检测导线旁放置红石灯。

## 注意

- 信号更新有短暂延迟。

## 配方

<RecipesFor id="mio_icif:wiring/block_eu_detector_cable" fallbackText="-" />
