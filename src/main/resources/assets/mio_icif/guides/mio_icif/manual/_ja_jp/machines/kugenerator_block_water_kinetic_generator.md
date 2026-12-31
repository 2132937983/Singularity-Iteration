---
navigation:
  title: "水力運動エネルギー発生器"
  icon: mio_icif:kugenerator/block_water_kinetic_generator
  parent: generators.md
  position: 38
item_ids:
  - mio_icif:kugenerator/block_water_kinetic_generator
---

# 水力運動エネルギー発生器

<Row>
  <BlockImage id="mio_icif:kugenerator/block_water_kinetic_generator" scale="3" />
</Row>

## 機能

機械はローターで水の流れを運動エネルギー（KU）に変換する。
正面のブロックは水でなければならない。機械は背面だけから KU を送る。
ローターは正面のブロックを中心に、向きに垂直な円盤（直径はローターの直径）の中で回る。出力はその円盤を流れる水の動力で、流速の 3 乗に比例し、水のマスだけが数えられる。ローターは完全に沈めること。
- 川のバイオーム：一定の流れ。雨で約 +30%、雷雨で約 +60%。
- 海と砂浜のバイオーム：潮流で、1 日 2 回向きが変わる（0、6,000、12,000、18,000 tick が憩潮）。満月と新月は大潮（1.3 倍）、上弦・下弦は小潮（0.7 倍）。
- どこでも流水（水路）は流れの向きに動き、ローター軸方向の成分が数えられる。落ちる水も数える。
- 円盤が全部水で平均的な流れのとき (直径 − 3) × 25 + 100 KU/t（海は +150）。以前の平均値と同じ。
- 前方 16 ブロック以内に同じ向きで並んだ水力ローターは水を遅くする（後流）。
画面は上流から見た円盤（動く水・静水・空気・固体ブロック）、流速、円盤の水の割合、1 日の流れと現在時刻を表示する。

## 技術データ

<SiSpecs id="mio_icif:kugenerator/block_water_kinetic_generator" />

このブロックはEUを使わない。

## 使用手順

1. ローターをローター用スロットに入れる。
2. 正面が水に入るように機械を川か海に置く。
3. 運動エネルギー発電機の正面を機械の背面に接して置く。

## 注意

- 川と海以外の静水は動かないので、ローターは回らない。
- ローターは、機械が KU を受け取っている間だけ消耗する。壊れる前にローターを交換する。
- ローターの選び方は[ローター](kinetic_rotors.md)を参照。

## レシピ

<RecipesFor id="mio_icif:kugenerator/block_water_kinetic_generator" fallbackText="-" />
