---
navigation:
  title: "電気分解機"
  icon: mio_icif:producer/block_electrolyzer_elc
  parent: machines.md
  position: 23
item_ids:
  - mio_icif:producer/block_electrolyzer_elc
---

# 電気分解機

<Row>
  <BlockImage id="mio_icif:producer/block_electrolyzer_elc" scale="3" />
</Row>

## 機能

電解機はEUを使って水セルの水を分解し、そのエネルギーを化学エネルギーとしてためる。
機械はためたエネルギーを満杯でない隣のブロックへ返す。出力スロットには空セルが入る。

## 技術データ

<SiSpecs id="mio_icif:producer/block_electrolyzer_elc" />

| 項目 | 値 |
|---|---|
| 水セル → 空のセル | 1 回 1 個 |
| 蓄えたエネルギー | 水セル 1 個につき 200 EU、隣接ブロックへ最大 32 EU/t で送る |

## 使用手順

1. LVケーブルを機械に接続する。
2. 水セルを入力スロットに入れる。
3. ためたエネルギーを受け取るため、電解機の隣に蓄電ブロックか機械を置く。
4. 出力スロットから空セルを取り出す。

## 注意

> **警告：** LVを超える過電圧で機械は爆発する。

## レシピ

<RecipesFor id="mio_icif:producer/block_electrolyzer_elc" fallbackText="-" />
