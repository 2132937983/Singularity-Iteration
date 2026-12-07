---
navigation:
  title: "地熱発電機"
  icon: siteration:generator/block_geo_generator
  parent: generators.md
  position: 14
item_ids:
  - siteration:generator/block_geo_generator
---

# 地熱発電機

<Row>
  <BlockImage id="siteration:generator/block_geo_generator" scale="3" />
</Row>

## 機能

機械は溶岩をEUに変換する。
機械は溶岩バケツと溶岩セルの溶岩を内部タンクに移す。
機械から 2 ブロック以内の溶岩が発電量を増やす：面に接する溶岩 1 EU/t、2 ブロック以内のその他 0.5 EU/t、流れる溶岩は半分。深いほど多く、Y 64 以上 ×1 から Y −64 で ×2、ネザーは ×1.5。周囲の溶岩は合計最大 12 EU/t。
画面は記録計：深さ係数付きのボーリング柱、周囲の溶岩の合計、タンク。

## 電力データ

| 項目 | 値 |
|---|---|
| 出力電圧Tier | LV (32 EU) |
| 出力 | 20 EU/t |
| 蓄電容量 | 2,400 EU |
| 燃料：溶岩 | 2 mB/t → 20 EU/t (10 EU/mB) |
| 周囲の溶岩（2 ブロック以内） | 接触 1 EU/t、それ以遠 0.5 EU/t、× 深さ、最大 12 EU/t |

この値は本バージョンのブロックエンティティから計測した。

発電倍率（設定 GeneratorOutput）が 1.0 以外のとき、EU の値が変わる。燃料消費は変わらない。

## 使用手順

1. LVケーブルを発電機に接続する。
2. 溶岩バケツを入力スロットに入れる。
3. 出力スロットから空のバケツを取り出す。
4. 充電するバッテリーをバッテリースロットに入れる。

## 注意

- 出力スロットが満杯のとき、機械はバケツを空にしない。

## レシピ

<RecipesFor id="siteration:generator/block_geo_generator" fallbackText="-" />
