---
navigation:
  title: "ブロックカッター"
  icon: mio_icif:producer/block_block_cutter
  parent: machines.md
  position: 14
item_ids:
  - mio_icif:producer/block_block_cutter
  - mio_icif:resource/item_iron_cut_blade
  - mio_icif:resource/item_adviron_cutblade
  - mio_icif:resource/item_diamond_cut_blade
---

# ブロックカッター

<Row>
  <BlockImage id="mio_icif:producer/block_block_cutter" scale="3" />
</Row>

## 機能

ブロックカッターはEUと切断刃でブロックを切る。金属ブロックは板になる。原木は板材になる。
原木は同じ木の板材になる。すべての原木・木・幹とその樹皮を剥いだもの、竹ブロック、板材のクラフトレシピを持つ他 MOD の木材に対応する。原木 1 個で板材 6 枚（手作業では 4 枚）、竹ブロック 1 個で 3 枚（手作業では 2 枚）。

**処理時間：** 硬い材料ほど切るのに時間がかかる。金属ブロックと黒曜石は 150 tick × 硬度、16 EU/t：銅・金・錫・鉛ブロックは 150 tick（2,400 EU）。鉄・青銅・ラピスラズリ・精錬鉄ブロックは 750 tick（12,000 EU）。黒曜石は 1,200 tick（19,200 EU）。原木と板材は 100 tick × 2 EU/t。値が書かれていないレシピは 900 tick × 48 EU/t。

**刃の摩耗：** 各レシピは最低限の刃の硬度を要求する。鉄切断刃は硬度 2、耐久 64。ダイヤモンド切断刃は硬度 8、耐久 1,024。1 ブロック切るごとに刃は (材料硬度 ÷ 刃の硬度)² 摩耗する。1 ポイントに満たない摩耗は累積され、使い切ると刃は砕ける。例：鉄切断刃は硬度 2 の材料を 64 個、または硬度 1 の材料を 256 個切れる。刃がないか柔らかすぎると、状態に「刃が柔らかすぎるか、ない」と表示される。

## 技術データ

<SiSpecs id="mio_icif:producer/block_block_cutter" />

| 項目 | 値 |
|---|---|
| 1回の処理時間 | レシピによる（金属ブロック 150 tick × 硬度） |
| 1回あたりの電力 | レシピによる（鉄ブロック 12,000 EU） |

表の処理時間と電力はオーバークロックなしの値。オーバークロックアップグレード 1 個ごとに処理時間は 0.7 倍、電力は 1.6 倍になる。画面と JEI は現在の入力の実際の値を表示する。

## 使用手順

1. MVケーブルを機械に接続する。
2. 切断刃を刃スロットに入れる。
3. 切るブロックを入力スロットに入れる。
4. 出力スロットから成果物を取り出す。

## 注意

- レッドストーン信号は機械を止める。レッドストーン信号反転アップグレードはこの動作を逆にする。

> **警告：** MVを超える過電圧で機械は爆発する。上位の電圧Tierには変圧アップグレードを入れる。

- <ItemLink id="mio_icif:resource/item_adviron_cutblade" />はほかの 2 つの中間で、硬度 5、耐久値 256。

## レシピ

<RecipesFor id="mio_icif:producer/block_block_cutter" fallbackText="-" />
