---
navigation:
  title: "電網テレメトリセンサー"
  icon: mio_icif:module/item_module_grid_telemetry
  parent: suit/index.md
  position: 21
item_ids:
  - mio_icif:module/item_module_grid_telemetry
  - mio_icif:module/item_module_grid_telemetry_mk2
---

# 電網テレメトリセンサー

<ItemImage id="mio_icif:module/item_module_grid_telemetry" scale="3" />

## 機能

視線先のブロックと今いるチャンクの電圧階級と EU 流量を表示する。
近くに電網がなければ待機する。

## データ

| 項目 | 値 |
|---|---|
| 部位 | ヘルメット / レギンス |
| スーツ | 量子 |
| ベイ | 1 |
| 分野 | 工事 |
| 消費電力 | 4 EU/t |
| 働くとき | 近くに電網があるとき |
| 表示 | ナノか量子のヘルメットが必要 |

| 数値 | Mk.I | Mk.II | 共振段 |
|---|---|---|---|
| 読取距離 | 24 ブロック | 36 ブロック | 48 ブロック |

## 手順

1. 届く範囲の機械かケーブルを見る。
2. 照準の左の「電網」パネルを読む。
3. パネルが赤く「過負荷」と出たらケーブルを替える。

## 見え方

- 読み取るたびに黄色のパルスが接続中のケーブルを走る。自分にだけ見える。流量が多いほど明るい。
- 詳細表示は、チャンクの最高の電圧Tierと、1 tick の発電量と消費量を示す。

## レシピ

<RecipesFor id="mio_icif:module/item_module_grid_telemetry" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_grid_telemetry_mk2" fallbackText="-" />
