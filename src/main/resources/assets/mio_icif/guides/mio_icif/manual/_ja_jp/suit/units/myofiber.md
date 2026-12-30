---
navigation:
  title: "ナノ筋繊維"
  icon: mio_icif:module/item_module_myofiber
  parent: suit/index.md
  position: 29
item_ids:
  - mio_icif:module/item_module_myofiber
  - mio_icif:module/item_module_myofiber_mk2
---

# ナノ筋繊維

<ItemImage id="mio_icif:module/item_module_myofiber" scale="3" />

## 機能

レギンスに織り込んだ人工筋肉。
疾走が速くなり、1 ブロックの段差を歩いて越える。
起動したナノセイバーと同期し、攻撃速度と防具貫通を得る。

## データ

| 項目 | 値 |
|---|---|
| 部位 | レギンス |
| スーツ | ナノ、または生体ナノインナーライニング付きの量子部位 |
| ベイ | 2 |
| 分野 | 動勢 |
| 消費電力 | 3 EU/t |
| 働くとき | 移動中 |

| 数値 | Mk.I | Mk.II | 共振段 |
|---|---|---|---|
| 疾走 | +15% | +22% | +29% |
| ダッシュ | 8 ブロック | 10 ブロック | 12 ブロック |

アクション **キネティックダッシュ**：熱 22、クールダウン 2 秒。

## カップリング

- **運動量蓄積** （運動装甲メッシュ）：メッシュが 8 ダメージを吸うと、次のダッシュは熱を出さず 2 ブロック伸びる。

## 注意

- 騎乗中と滑空中はダッシュできない。着地ではダッシュ前の落下だけを数える。
- 高周波同期：起動したナノセイバーが、このユニットと運動装甲メッシュに同期する。Mk.I は 1 段、Mk.II は 2 段。合計で最大 3 段。
- 攻撃速度は +12 / 15 / 18%。防具貫通は 15 / 22 / 30%。

## 見え方

- ミント色の繊維がレギンスを走る。疾走の一歩ごとに光の波が流れる。

## レシピ

<RecipesFor id="mio_icif:module/item_module_myofiber" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_myofiber_mk2" fallbackText="-" />
