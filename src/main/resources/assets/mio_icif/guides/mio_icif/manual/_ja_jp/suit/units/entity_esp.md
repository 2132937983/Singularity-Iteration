---
navigation:
  title: "生体スキャナー（ESP）"
  icon: mio_icif:module/item_module_entity_esp
  parent: suit/index.md
  position: 22
item_ids:
  - mio_icif:module/item_module_entity_esp
  - mio_icif:module/item_module_entity_esp_mk2
---

# 生体スキャナー（ESP）

<ItemImage id="mio_icif:module/item_module_entity_esp" scale="3" />

## 機能

周囲の生物に種類・距離・体力を表示する。
レベル 2 から目標カードに正確な体力と防御力も出る。

## データ

| 項目 | 値 |
|---|---|
| 部位 | ヘルメット |
| スーツ | 量子 |
| ベイ | 1 |
| 分野 | 洞察 |
| 消費電力 | 12 EU/t |
| 働くとき | 近くに生物がいるとき |
| 表示 | ナノか量子のヘルメットが必要 |

| 数値 | Mk.I | Mk.II | 共振段 |
|---|---|---|---|
| 範囲 | 32 ブロック | 48 ブロック | 64 ブロック |

## カップリング

- **脅威透視** （脅威センサー）：あなたを狙う生物が壁越しに赤く光り、攻撃までの秒読みが輪で出る。
- **艦隊データリンク** （量子もつれ中継器）：僚機が見た敵が HUD に出る。僚機はあなたが狙う生物を先に攻撃する。

## 注意

- 三角は敵対、ひし形は中立、点は無害、円はプレイヤー。
- 照準の生物と、あなたを狙う生物には、名前・距離・体力が出る。

## レシピ

<RecipesFor id="mio_icif:module/item_module_entity_esp" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_entity_esp_mk2" fallbackText="-" />
