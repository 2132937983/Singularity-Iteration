---
navigation:
  title: "運動装甲メッシュ"
  icon: mio_icif:module/item_module_kinetic_mesh
  parent: suit/index.md
  position: 37
item_ids:
  - mio_icif:module/item_module_kinetic_mesh
  - mio_icif:module/item_module_kinetic_mesh_mk2
---

# 運動装甲メッシュ

<ItemImage id="mio_icif:module/item_module_kinetic_mesh" scale="3" />

## 機能

織物がしばらく装甲板に固まり、防具の後に残るダメージを減らす（合計 95% まで）。
起動したナノセイバーとも同期する。

## データ

| 項目 | 値 |
|---|---|
| 部位 | チェストプレート |
| スーツ | ナノ、または生体ナノインナーライニング付きの量子部位 |
| ベイ | 2 |
| 分野 | 防壁 |
| 消費電力 | 常時消費なし |
| 働くとき | 常に |

| 数値 | Mk.I | Mk.II | 共振段 |
|---|---|---|---|
| 残りダメージ | -30% | -40% | -50% |
| 硬化時間 | 6 秒 | 8 秒 | 10 秒 |

アクション **硬化メッシュ**：熱 30、クールダウン 15 秒。

## カップリング

- **運動量蓄積** （ナノ筋繊維）：メッシュが 8 ダメージを吸うと、次のダッシュは熱を出さず 2 ブロック伸びる。

## 注意

- 防具の後に残ったダメージを減らす。元のダメージの 5% は必ず通る。
- ユニットを格納するか胸を外すと終わる。

## レシピ

<RecipesFor id="mio_icif:module/item_module_kinetic_mesh" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_kinetic_mesh_mk2" fallbackText="-" />
