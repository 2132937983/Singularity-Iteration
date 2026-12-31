---
navigation:
  title: "蒸気タービン発電機"
  icon: mio_icif:generator/block_steam_turbine
  parent: generators.md
  position: 31
item_ids:
  - mio_icif:generator/block_steam_turbine
---

# 蒸気タービン発電機

<Row>
  <BlockImage id="mio_icif:generator/block_steam_turbine" scale="3" />
</Row>

## 機能

機械は蒸気をEUに変える。
機械はバッテリースロットのバッテリーを充電し、蒸気セルをタンクに空ける。
蒸気はタービン内で入口圧（蒸気：10 bar 飽和、過熱蒸気：40 bar・400 °C）から背圧まで膨張する。大気へ放出するとき背圧は 1 bar。隣に稼働中の凝縮器があると排気は凝縮器へ入り、背圧は 0.1 bar に下がる：同じ蒸気でより多くの仕事をする（蒸気 1.0 EU/mB、大気放出では 0.63。過熱蒸気 1.68、大気放出では 1.28）。凝縮器が排気の一部だけを受け取るときは、その分だけ仕事が増える。
画面はプラントの模擬盤：入口、タービン、発電機、凝縮器か放出口への排気と膨張の値。

## 技術データ

<SiSpecs id="mio_icif:generator/block_steam_turbine" />

| 項目 | 値 |
|---|---|
| 凝縮器あり | 蒸気 96 mB/t、過熱蒸気 約 57 mB/t → 96 EU/t |

## 使用手順

1. 機械を蒸気原子炉の隣に置くか、蒸気を運ぶパイプを機械に接続する。
2. MVケーブルを機械に接続する。

## 注意

- 蓄電容量に空きがある間だけ、機械は蒸気を使う。

## レシピ

<RecipesFor id="mio_icif:generator/block_steam_turbine" fallbackText="-" />
