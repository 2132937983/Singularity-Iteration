---
navigation:
  title: "熱制御システム"
  icon: mio_icif:module/item_module_thermoregulator
  parent: suit/index.md
  position: 30
item_ids:
  - mio_icif:module/item_module_thermoregulator
  - mio_icif:module/item_module_thermoregulator_mk2
  - mio_icif:module/item_module_heat_sink_fins
  - mio_icif:module/item_module_heat_sink_fins_mk2
---

# 熱制御システム

<ItemImage id="mio_icif:module/item_module_thermoregulator" scale="3" />

## 機能

ヒートポンプと展開式フィン。
凍結せず、炎と溶岩のダメージが減る。
ナノコアの放熱が速く、熱の上限が上がり、過熱しても遅くならない。
胸と脚の上限は合算される。

## データ

| 項目 | 値 |
|---|---|
| 部位 | チェストプレート / レギンス |
| スーツ | ナノ、または生体ナノインナーライニング付きの量子部位 |
| ベイ | 1 |
| 分野 | 防壁 |
| 消費電力 | 2 EU/t |
| 働くとき | スーツに熱があるとき、または炎・溶岩・凍結の中 |

| 数値 | Mk.I | Mk.II | 共振段 |
|---|---|---|---|
| 炎ダメージ | -50% | -70% | -85% |
| 溶岩ダメージ | -30% | -50% | -65% |
| 放熱 | ×2 | ×2.75 | ×3.25 |
| 熱の上限 | 熱 +50 | 熱 +75 | 熱 +100 |
| 命中時の排熱 | 熱 +3 | 熱 +4 | 熱 +5 |

## カップリング

- **冷放射** （光学迷彩）：光学迷彩の発熱が 30% 減る。

## 注意

- 熱の上限は胸と脚で合算する。他の効果は 1 回だけ数える。
- 充電した武器で斬ると、熱が刃から抜ける（毎秒 2 回まで）。他 MOD の武器も数える。

## 見え方

- 熱が 40% を超えるとフィンが開き、橙から赤へ光る。炎や溶岩を防ぐと胸から蒸気が出る。

## 以前のユニット

このユニットは <ItemLink id="mio_icif:module/item_module_heat_sink_fins" /> の機能をすべて持つ。
古いアイテムはそのまま取り付けでき、このユニットになる。単体でクラフトすると新しいアイテムになる。

## レシピ

<RecipesFor id="mio_icif:module/item_module_thermoregulator" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_thermoregulator_mk2" fallbackText="-" />
