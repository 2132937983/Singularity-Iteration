---
navigation:
  title: "位相変調器"
  icon: mio_icif:module/item_module_phase_modulator
  parent: suit/index.md
  position: 40
item_ids:
  - mio_icif:module/item_module_phase_modulator
  - mio_icif:module/item_module_phase_modulator_mk2
---

# 位相変調器

<ItemImage id="mio_icif:module/item_module_phase_modulator" scale="3" />

## 機能

スーツの位相をずらし、生物・飛び道具・爆発のダメージをすり抜ける。
その間は攻撃も採掘もできない。
溶岩・炎・溺水・奈落は防げない。
レベル 2 から終了時に衝撃波を放つ。

## データ

| 項目 | 値 |
|---|---|
| 部位 | チェストプレート |
| スーツ | 量子 |
| ベイ | 1 |
| 分野 | 防壁 |
| 消費電力 | 常時消費なし |
| 働くとき | 常に |

| 数値 | Mk.I | Mk.II | 共振段 |
|---|---|---|---|
| 位相シフト | 1 秒 | 1.5 秒 | 2 秒 |

## カップリング

- **位相反撃** （量子偏向器）：位相シフト中にすり抜けたダメージが、終わる時に衝撃波になる。

## 注意

- レベル 2 からの衝撃波は半径 4 ブロック、ダメージ 4。
- 反射「致命回避」は、致死の一撃でこのアクションを使う。

## レシピ

<RecipesFor id="mio_icif:module/item_module_phase_modulator" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_phase_modulator_mk2" fallbackText="-" />
