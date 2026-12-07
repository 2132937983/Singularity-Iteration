---
navigation:
  title: "パターンストレージ"
  icon: siteration:producer/block_pattern_storage
  parent: machines.md
  position: 52
item_ids:
  - siteration:producer/block_pattern_storage
---

# パターンストレージ

<Row>
  <BlockImage id="siteration:producer/block_pattern_storage" scale="3" />
</Row>

## 機能

パターン保管機はUU物質の複製用に最大64個のアイテムパターンを保存する。
機械はパターン保存クリスタルでパターンを読み込み、書き出す。各操作でEUを使う。
隣のパターンスキャナーは新しいパターンをここに保存する。隣の複製機は選んだパターンを使う。

## 電力データ

| 項目 | 値 |
|---|---|
| 入力電圧Tier | LV (32 EU) |
| 優先入力（1 tick） | 128 EU/t |
| 蓄電容量 | 100,000 EU |

この値は本バージョンのブロックエンティティから計測した。

## 使用手順

1. パターンスキャナーと複製機の間にパターン保管機を置く。
2. LVケーブルを機械に接続する。
3. GUI上部のパターン庫でアイテムをクリックして選ぶ。展示ケース下の矢印でも切り替えられる。
4. パターンを読み込むか書き出すため、パターン保存クリスタルをスロットに入れる。

## 注意

- GUIには、複製機が今1個の複製に使うUU物質、EU、時間が表示される。保存時の価格が違うときは、それも表示される。
- 価格のないパターンは残り、GUIに「今は複製できません」と表示される。パターン庫では右下に赤い点が付く。
- クリスタルにはスキャン時の価格と電力が表示される。複製機は常に現在の価格を使う。

> **警告：** LVを超える過電圧で機械は爆発する。


## レシピ

<RecipesFor id="siteration:producer/block_pattern_storage" fallbackText="-" />
