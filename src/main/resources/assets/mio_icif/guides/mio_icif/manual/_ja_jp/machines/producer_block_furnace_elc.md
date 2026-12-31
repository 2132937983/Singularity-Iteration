---
navigation:
  title: "電気炉"
  icon: mio_icif:producer/block_furnace_elc
  parent: machines.md
  position: 20
item_ids:
  - mio_icif:producer/block_furnace_elc
---

# 電気炉

<Row>
  <BlockImage id="mio_icif:producer/block_furnace_elc" scale="3" />
</Row>

## 機能

電気炉はEUを使い、かまどのレシピでアイテムを製錬する。
機械は入力、出力、バッテリーのスロットを各1つ、アップグレードスロットを4つ持つ。

**原理：** 抵抗加熱。電熱線がアイテムを直接加熱するので、冷えた炉でもすぐ製錬できる：1個 70 tick、3 EU/t（210 EU）。外部の熱源は要らない。

**炉壁：** 同じ電力が炉壁も温める。1 tick 働くごとに 10 °C 上がり、最高 1,100 °C。熱い炉壁は加熱を助け、1,100 °C では同じ 3 EU/t で 35% 多く働き、1個約 52 tick になる。止まると炉壁は 20 °C へ冷える（時定数 60 秒）。

画面には炉内が描かれ、電熱線の色は炉壁の温度で変わる。画面には炉壁の温度とその加算が出る。

## 技術データ

<SiSpecs id="mio_icif:producer/block_furnace_elc" />

表の処理時間と電力はオーバークロックなしの値。オーバークロックアップグレード 1 個ごとに処理時間は 0.7 倍、電力は 1.5 倍になる。画面と JEI は現在の入力の実際の値を表示する。

## 使用手順

1. LVケーブルを機械に接続する。
2. 製錬するアイテムを入力スロットに入れる。
3. オーバークロッカーアップグレードを入れて処理を速くする。
4. 出力スロットから成果物を取り出す。

## 注意

- レッドストーン信号は機械を止める。レッドストーン信号反転アップグレードはこの動作を逆にする。

> **警告：** LVを超える過電圧で機械は爆発する。上位の電圧Tierには変圧アップグレードを入れる。

## レシピ

<RecipesFor id="mio_icif:producer/block_furnace_elc" fallbackText="-" />
