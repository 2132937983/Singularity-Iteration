---
navigation:
  title: "マイクロエネルギー格子"
  icon: mio_icif:module/item_module_micro_capacitor
  parent: suit/index.md
  position: 34
item_ids:
  - mio_icif:module/item_module_micro_capacitor
  - mio_icif:module/item_module_micro_capacitor_mk2
  - mio_icif:module/item_module_kinetic_generator
  - mio_icif:module/item_module_kinetic_generator_mk2
  - mio_icif:module/item_module_solar_skin
  - mio_icif:module/item_module_solar_skin_mk2
---

# マイクロエネルギー格子

<ItemImage id="mio_icif:module/item_module_micro_capacitor" scale="3" />

## 機能

部位に育てたキャパシタと光発電コート。
蓄電量が増え、歩行と日光でスーツを充電する。
空のスーツでも働く。
手に持つ充電済みの電動工具が速く掘る。

## データ

| 項目 | 値 |
|---|---|
| 部位 | ヘルメット / チェストプレート / レギンス / ブーツ |
| スーツ | ナノと量子 |
| ベイ | 1 |
| 分野 | 工事 |
| 消費電力 | 常時消費なし |
| 働くとき | 常に。部位の一部 |

| 数値 | Mk.I | Mk.II | 共振段 |
|---|---|---|---|
| 蓄電量 | 250,000 EU | 400,000 EU | 400,000 EU |
| 歩行発電 | 1 ブロック 8 EU | 1 ブロック 16 EU | 1 ブロック 24 EU |
| 日光発電 | 6 EU/t | 12 EU/t | 18 EU/t |
| 電動工具の採掘速度 | +5% | +10% | +20% |

## カップリング

- **着地回生** （アダプティブソール）：着地でブーツが使った電力の一部が戻る。落下 1 ブロックにつき 200 EU、使った分まで。

## 注意

- 格子を持つ部位はそれぞれ蓄電量が増える。歩行と日光の発電はスーツで 1 回だけ数える。
- 格子は格納できない。まず自分の部位を、次に他の電動防具を充電する。
- 蓄電量は Mk だけで決まる。共振では変わらない。

## 見え方

- 部位の表面に金の格子が浮かぶ。充電量が多いほど明るく、下から満ちる。

## 以前のユニット

このユニットは <ItemLink id="mio_icif:module/item_module_kinetic_generator" />, <ItemLink id="mio_icif:module/item_module_solar_skin" /> の機能をすべて持つ。
古いアイテムはそのまま取り付けでき、このユニットになる。単体でクラフトすると新しいアイテムになる。

## レシピ

<RecipesFor id="mio_icif:module/item_module_micro_capacitor" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_micro_capacitor_mk2" fallbackText="-" />
