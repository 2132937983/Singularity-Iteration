---
navigation:
  title: "ナノスーツ：熱"
  icon: mio_icif:armor/item_armor_nano_chestplate
  parent: suit/index.md
  position: 2
item_ids:
  - mio_icif:armor/item_armor_nano_helmet
  - mio_icif:armor/item_armor_nano_chestplate
  - mio_icif:armor/item_armor_nano_leggings
  - mio_icif:armor/item_armor_nano_boots
  - mio_icif:module/item_nano_lattice_densifier
  - mio_icif:module/item_living_nano_lining
---

# ナノスーツ：熱

ナノスーツの指標は**熱**だけだ。アクションのたびに熱が増え、スーツ全体から EU を使う。

## 熱

- スーツは 100 の熱を持てる。熱制御システムが上限を増やす。
- 毎秒 4 の熱を放つ。熱制御システムがこれを速める。
- **臨界**：上限の 60% 以上で過熱していない間、疾走・攻撃・採掘の速度が 10% 上がる。
- **過熱**：上限に達すると全アクションが止まり、上限の 40% 未満で戻る。熱制御システムがなければ移動も 20% 遅くなる。

## アクション

| アクション | ユニット | 熱 | EU | クールダウン |
|---|---|---|---|---|
| キネティックダッシュ | <ItemLink id="mio_icif:module/item_module_myofiber" /> | 22 | 8,000 | 2 秒 |
| 電磁パルス | <ItemLink id="mio_icif:module/item_module_emp_emitter" /> | 55 | 14,000 | 10 秒 |
| 光学迷彩 | <ItemLink id="mio_icif:module/item_module_optical_camo" /> | 10、その後毎秒 6 | 2,400 | 3 秒 |
| 偵察雲 | <ItemLink id="mio_icif:module/item_module_recon_cloud" /> | 15 | 6,000 | 10 秒 |
| 硬化メッシュ | <ItemLink id="mio_icif:module/item_module_kinetic_mesh" /> | 30 | 10,000 | 15 秒 |

光学迷彩と硬化メッシュは同時に動かない。

## 生体ナノインナーライニング

- <ItemLink id="mio_icif:module/item_living_nano_lining" /> を量子部位に付けると、ナノユニット用の 4 の内ベイができる。
- その部位のアクションはコヒーレンスを使い、熱を出さない。エネルギーポイントの 0.8 倍で、最低 8 だ。

## 電力不足

充電が 10% を切ると、センサー・連携・工事のユニットが止まり、15% で戻る。移動と防護は続く。

## サーバー設定

コモンコンフィグの NanoSuit 節に、ユニットごとのスイッチ、PvP スイッチ、数値がある。旧ユニットのスイッチは、新しいユニットのうちその部分だけを切る。

<RecipesFor id="mio_icif:module/item_nano_lattice_densifier" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_living_nano_lining" fallbackText="-" />
