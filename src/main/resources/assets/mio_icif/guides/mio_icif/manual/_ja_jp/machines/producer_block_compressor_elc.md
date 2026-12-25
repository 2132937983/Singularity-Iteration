---
navigation:
  title: "圧縮機"
  icon: mio_icif:producer/block_compressor_elc
  parent: machines.md
  position: 17
item_ids:
  - mio_icif:producer/block_compressor_elc
  - mio_icif:normal/item_industrial_diamond
---

# 圧縮機

<Row>
  <BlockImage id="mio_icif:producer/block_compressor_elc" scale="3" />
</Row>

## 機能

圧縮機はEUを使い、アイテムを圧縮する。粉は板に、インゴットはブロックに、空セルは圧縮空気セルになる。

**原理：** 油圧プレスの圧縮仕事は W = ∫P dV。硬い材料ほど高い圧力と長いストロークが要る。油圧プレスの電力は圧力×流量なので、レシピごとに処理時間と電力が決まっている。

| レシピの種類 | 処理時間 × 電力 | 1回あたりの電力 |
|---|---|---|
| 柔らかい材料（雪ブロックなど） | 100 tick × 5 EU/t | 500 EU |
| 高密度板 | 400 tick × 20 EU/t | 8,000 EU |
| 工業用ダイヤモンド | 600 tick × 30 EU/t | 18,000 EU |
| 値が書かれていないレシピ | 300 tick × 2 EU/t | 600 EU |

画面には油圧プレスの側面図が描かれ、ラムは進捗に合わせて下がり、戻る。

## 技術データ

<SiSpecs id="mio_icif:producer/block_compressor_elc" />

表の処理時間と電力はオーバークロックなしの値。オーバークロックアップグレード 1 個ごとに処理時間は 0.7 倍、電力は 1.6 倍になる。画面と JEI は現在の入力の実際の値を表示する。

## 使用手順

1. LVケーブルを機械に接続する。
2. 圧縮するアイテムを入力スロットに入れる。
3. オーバークロッカーアップグレードを入れて処理を速くする。
4. 出力スロットから成果物を取り出す。

## 注意

- レッドストーン信号は機械を止める。レッドストーン信号反転アップグレードはこの動作を逆にする。

> **警告：** LVを超える過電圧で機械は爆発する。上位の電圧Tierには変圧アップグレードを入れる。

## レシピ

<RecipesFor id="mio_icif:producer/block_compressor_elc" fallbackText="-" />
