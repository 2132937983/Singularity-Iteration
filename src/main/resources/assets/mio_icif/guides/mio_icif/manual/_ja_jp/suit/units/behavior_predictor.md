---
navigation:
  title: "行動予測器"
  icon: mio_icif:module/item_module_behavior_predictor
  parent: suit/index.md
  position: 23
item_ids:
  - mio_icif:module/item_module_behavior_predictor
  - mio_icif:module/item_module_behavior_predictor_mk2
---

# 行動予測器

<ItemImage id="mio_icif:module/item_module_behavior_predictor" scale="3" />

## 機能

生物の 1 秒先の進路を描き、攻撃が始まる前に秒読みし、最も危険な 3 体に順位を付ける。
レベル 2 で時間歪曲を解放する。

## データ

| 項目 | 値 |
|---|---|
| 部位 | ヘルメット |
| スーツ | 量子 |
| ベイ | 1 |
| 分野 | 洞察 |
| 消費電力 | 8 EU/t |
| 働くとき | 近くに生物がいるとき |
| 表示 | ナノか量子のヘルメットが必要 |

| 数値 | Mk.I | Mk.II | 共振段 |
|---|---|---|---|
| 範囲 | 24 ブロック | 24 ブロック | 36 ブロック |
| 時間歪曲 | - | 4 秒 | 5 秒 |

## カップリング

- **予測誘導** （火器管制コンピュータ）：誘導弾が目標の行き先へ飛ぶ。毎 tick の旋回 +4 度、ロック +2。
- **爆心予報** （脅威センサー）：起こる爆発の半径を球で示し、矢印が逃げ道を指す。
- **残像欺瞞** （位相跳躍ドライブ）：転移の始点に囮が残り、狙っていた生物が 2 秒間そこへ向かう。

## 注意

- 赤い線は、あなたを狙う生物の照準の軸だ。撃たれる前に線から出る。
- コード：ATK 近接、AIM 遠距離、DET 爆発、CAST 呪文、BEAM ガーディアン、FIRE ガスト、DIVE ヴェックス、AGGRO エンダーマン。
- #1〜#3 は、敵意・ダメージ・攻撃までの時間で最も危険な生物を並べる。

## レベル 2 からのデータリンク

サーバーが最も危険な 8 体の経路を送る。進路はそれに沿って曲がり、紫で LINK の印が付く。

## レシピ

<RecipesFor id="mio_icif:module/item_module_behavior_predictor" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_behavior_predictor_mk2" fallbackText="-" />
