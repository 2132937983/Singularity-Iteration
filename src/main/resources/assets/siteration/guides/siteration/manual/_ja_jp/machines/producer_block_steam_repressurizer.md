---
navigation:
  title: "蒸気再加圧機"
  icon: siteration:producer/block_steam_repressurizer
  parent: machines.md
  position: 63
item_ids:
  - siteration:producer/block_steam_repressurizer
---

# 蒸気再加圧機

<Row>
  <BlockImage id="siteration:producer/block_steam_repressurizer" scale="3" />
</Row>

## 機能

蒸気再加圧機は熱（HU）を使い、蒸気か過熱蒸気の量を増やす。
出力は普通の蒸気だ。過熱蒸気は作るのに2倍の熱がかかるため、2倍の量になる。
機械は正面以外の全面から熱を受け取る。

## 電力データ

| 項目 | 値 |
|---|---|
| 蒸気 | 10 mB + 1 HU → 10 mB |
| 過熱蒸気 | 10 mB + 1 HU → 20 mB |

このブロックはEUを使わない。

## 使用手順

1. 機械の側面に熱発生機を置く。
2. 蒸気か過熱蒸気をパイプで機械に入れる。
3. 出力蒸気を集めるため、正面か背面にタンクを置く。

## レシピ

<RecipesFor id="siteration:producer/block_steam_repressurizer" fallbackText="-" />
