---
navigation:
  title: "高度高圧圧縮機"
  icon: mio_icif:producer/block_compressor_advanced_elc
  parent: machines.md
  position: 2
item_ids:
  - mio_icif:producer/block_compressor_advanced_elc
---

# 高度高圧圧縮機

<Row>
  <BlockImage id="mio_icif:producer/block_compressor_advanced_elc" scale="3" />
</Row>

## 機能

高度高圧圧縮機はMVで圧縮機のレシピを使う。

**原理：** 機械は油圧アキュムレーターを持つ。オイルポンプが電力網からアキュムレーターに充圧し、満圧 32 MPa で約 20,000 EU を蓄える。プレス時はアキュムレーターの圧を放つので、プレスの電力は電力網からの入力よりはるかに高くできる。

**プレス：** 1回の仕事は圧縮機と同じだが、時間はレシピの処理時間の4分の1だけで、電力はレシピの 4 倍。例：高密度板 60 tick × 80 EU/t、工業用ダイヤモンド 90 tick × 120 EU/t。値が書かれていないレシピは 50 tick × 8 EU/t。

**油圧：** プレスはすぐに始まり、充圧を待たない。給電が十分なら圧縮機の 4 倍速。油圧が高いほどラムは速く、満圧では同じ電力でさらに 50% 速い。アキュムレーターが空で給電も弱いときは、給電に合わせて遅くなる。

画面には油圧プレスとアキュムレーターの油ボトルが描かれる。油位は現在の油圧、赤線はプレス1回分のエネルギーに当たる油圧。

## 技術データ

<SiSpecs id="mio_icif:producer/block_compressor_advanced_elc" />

| 項目 | 値 |
|---|---|
| プレス電力 | レシピの 4 倍（既定 8 EU/t） |

表の処理時間と電力はオーバークロックなしの値。オーバークロックアップグレード 1 個ごとに処理時間は 0.7 倍、電力は 1.5 倍になる。画面と JEI は現在の入力の実際の値を表示する。

## 使用手順

1. MVケーブルを機械に接続する。
2. 圧縮するアイテムを入力スロットに入れる。
3. オーバークロッカーアップグレードを入れて処理を速くする。
4. 出力スロットから成果物を取り出す。

## 注意

- レッドストーン信号は機械を止める。レッドストーン信号反転アップグレードはこの動作を逆にする。

> **警告：** MVを超える過電圧で機械は爆発する。上位の電圧Tierには変圧アップグレードを入れる。

## レシピ

<RecipesFor id="mio_icif:producer/block_compressor_advanced_elc" fallbackText="-" />
