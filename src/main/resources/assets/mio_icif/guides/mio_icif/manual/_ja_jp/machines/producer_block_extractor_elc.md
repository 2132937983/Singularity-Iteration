---
navigation:
  title: "抽出機"
  icon: mio_icif:producer/block_extractor_elc
  parent: machines.md
  position: 25
item_ids:
  - mio_icif:producer/block_extractor_elc
---

# 抽出機

<Row>
  <BlockImage id="mio_icif:producer/block_extractor_elc" scale="3" />
</Row>

## 機能

抽出機はEUを使い、アイテムから素材を取り出す。粘着性樹脂はゴムになる。
機械は入力、出力、バッテリーのスロットを各1つ、アップグレードスロットを4つ持つ。

**原理：** スクリュープレス。スクリューが原料を出口へ送り、先へ進むほど溝が浅くなって、汁と使える部分を搾り出す。

**処理時間と電力：** 各レシピはそのレシピに書かれた処理時間と電力で動く：ほとんどのレシピは 100 tick × 10 EU/t（1,000 EU）。砂利、火薬、火打石の粉、ネザーラックなどは 150 tick × 12 EU/t。ブリキ缶を空にするのは 50 tick × 5 EU/t。値が書かれていないレシピ（粘着性樹脂、ゴムの木の苗木、水セル）は 300 tick × 2 EU/t。

## 技術データ

<SiSpecs id="mio_icif:producer/block_extractor_elc" />

表の処理時間と電力はオーバークロックなしの値。オーバークロックアップグレード 1 個ごとに処理時間は 0.7 倍、電力は 1.6 倍になる。画面と JEI は現在の入力の実際の値を表示する。

## 使用手順

1. LVケーブルを機械に接続する。
2. アイテムを入力スロットに入れる。
3. オーバークロッカーアップグレードを入れて処理を速くする。
4. 出力スロットから成果物を取り出す。

## 注意

- レッドストーン信号は機械を止める。レッドストーン信号反転アップグレードはこの動作を逆にする。

> **警告：** LVを超える過電圧で機械は爆発する。上位の電圧Tierには変圧アップグレードを入れる。

## レシピ

<RecipesFor id="mio_icif:producer/block_extractor_elc" fallbackText="-" />
