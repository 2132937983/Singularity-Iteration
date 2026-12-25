---
navigation:
  title: "パターンストレージ"
  icon: mio_icif:producer/block_pattern_storage
  parent: machines.md
  position: 52
item_ids:
  - mio_icif:producer/block_pattern_storage
  - mio_icif:resource/item_crystal_memory
  - mio_icif:resource/item_crystal_memory_raw
---

# パターンストレージ

<Row>
  <BlockImage id="mio_icif:producer/block_pattern_storage" scale="3" />
</Row>

## 機能

パターン保管機はUU物質の複製用に最大64個のアイテムパターンを保存する。
機械はパターン保存クリスタルでパターンを読み込み、書き出す。書き出しは100 EUを使う。読み込みはEUを使わない。
隣のパターンスキャナーは新しいパターンを自動でここに保存する。EUは使わない。隣の複製機はここのパターンを使う。

## 技術データ

<SiSpecs id="mio_icif:producer/block_pattern_storage" />

## 使用手順

1. パターンスキャナーと複製機の間にパターン保管機を置く。
2. パターンを書き出すときは、LVケーブルを機械に接続する。
3. GUI上部のパターン庫でアイテムをクリックして選ぶ。展示ケース下の矢印でも切り替えられる。
4. パターンを読み込むか書き出すため、パターン保存クリスタルをスロットに入れる。

## 注意

- GUIには、複製機が今1個の複製に使うUU物質、EU、時間が表示される。保存時の価格が違うときは、それも表示される。
- 価格のないパターンは残り、GUIに「今は複製できません」と表示される。パターン庫では右下に赤い点が付く。
- クリスタルにはスキャン時の価格と電力が表示される。複製機は常に現在の価格を使う。

> **警告：** LVを超える過電圧で機械は爆発する。

## レシピ

<RecipesFor id="mio_icif:producer/block_pattern_storage" fallbackText="-" />
