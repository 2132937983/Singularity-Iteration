---
navigation:
  title: "高度ドロップ発電機"
  icon: mio_icif:generator/block_advanced_drop_generator
  parent: generators.md
  position: 0
item_ids:
  - mio_icif:generator/block_advanced_drop_generator
---

# 高度ドロップ発電機

<Row>
  <BlockImage id="mio_icif:generator/block_advanced_drop_generator" scale="3" />
</Row>

## 機能

機械はドロップアイテムを引き寄せ、破壊してEUを作る。
機械の範囲と出力はドロップ発電機より大きい。
レアなアイテムは普通のアイテムより多くのEUを作る。普通のアイテムはかまどの燃焼時間で計算する。
機械は炉内温度をもつ焼却炉だ。燃えるアイテムは炉を 1,000 °C に向けて温め、燃えないアイテム（石・土）は燃料にならず 1 個ごとに 25 °C 冷やす。冷えた炉の出力は 40 EU/t で、300 °C を超えると炉温とともに上がり、850 °C で 60 EU/t になる。燃料の燃える時間は変わらないので、熱い炉は同じ燃料から 1.5 倍の EU を得る。
アイテムは灰受けに灰を残す（燃えるもの 1 個、その他 2 個）。灰が 64 個になると吸い込みを止める。手・ホッパー・配管で灰を取り出すこと。
画面は記録計：直近 12 秒の炉内温度とアイテムごとの印、効率、出力、灰の量。

## 技術データ

<SiSpecs id="mio_icif:generator/block_advanced_drop_generator" />

## 使用手順

1. 発電機をアイテム回収ラインの出口に置く。
2. HVケーブルを発電機に接続する。
3. 不要なアイテムを発電機の近くに落とす。

## 注意

> **警告：** 機械は範囲内のすべてのドロップアイテムを破壊する。プレイヤーのアイテムも対象だ。

## レシピ

<RecipesFor id="mio_icif:generator/block_advanced_drop_generator" fallbackText="-" />
