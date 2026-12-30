---
navigation:
  title: "火器管制コンピュータ"
  icon: mio_icif:module/item_module_smart_guidance
  parent: suit/index.md
  position: 27
item_ids:
  - mio_icif:module/item_module_smart_guidance
  - mio_icif:module/item_module_smart_guidance_mk2
  - mio_icif:module/item_module_ballistic
  - mio_icif:module/item_module_ballistic_mk2
---

# 火器管制コンピュータ

<ItemImage id="mio_icif:module/item_module_smart_guidance" scale="3" />

## 機能

弾道の弧、着弾点、偏差を描く。
枠内の敵対生物をロックし、弾をそこへ誘導する（1 発 300 EU）。
レベル 2 から拡散の 3 発すべての弾道を表示する。

## データ

| 項目 | 値 |
|---|---|
| 部位 | ヘルメット |
| スーツ | 量子 |
| ベイ | 1 |
| 分野 | 洞察 |
| 消費電力 | 6 EU/t |
| 働くとき | 遠距離武器を手に持つとき |
| 表示 | ナノか量子のヘルメットが必要 |

| 数値 | Mk.I | Mk.II | 共振段 |
|---|---|---|---|
| ロック数 | 6 | 10 | 14 |
| 旋回 | 毎 tick 14° | 毎 tick 20° | 毎 tick 26° |
| 遮蔽後の保持 | 1 秒 | 2 秒 | 3 秒 |

## カップリング

- **予測誘導** （行動予測器）：誘導弾が目標の行き先へ飛ぶ。毎 tick の旋回 +4 度、ロック +2。

## 手順

1. 弓・クロスボウ・トライデント・投擲物・銃を手に持つ。
2. ひし形が閉じるまで、敵対生物を枠の中に保つ。
3. 撃つ。弾はロックした生物へ曲がる。

## 注意

- 弾道はゲームの重力と抵抗で計算する。武器の準備ができると先端の円が閉じる。
- 動く生物には、LEAD の印が狙う点を示す。
- 他 MOD の武器は、最初の数発から弾道を覚える。

## 以前のユニット

このユニットは <ItemLink id="mio_icif:module/item_module_ballistic" /> の機能をすべて持つ。
古いアイテムはそのまま取り付けでき、このユニットになる。単体でクラフトすると新しいアイテムになる。

## レシピ

<RecipesFor id="mio_icif:module/item_module_smart_guidance" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_smart_guidance_mk2" fallbackText="-" />
