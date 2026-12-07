---
navigation:
  title: "無線送電ノード"
  icon: siteration:wiring/block_wireless_power_transmission_node
  parent: power.md
  position: 37
item_ids:
  - siteration:wiring/block_wireless_power_transmission_node
---

# 無線送電ノード

<Row>
  <BlockImage id="siteration:wiring/block_wireless_power_transmission_node" scale="3" />
</Row>

## 機能

ノードがケーブルなしで、読み込み済みチャンク内の目標ブロックへ距離に関係なくEUを送る。
目標を持つノードは隣のケーブルからEUを取り、目標へ送る。
目標のないノードは隣の機械とケーブルに給電する。パケットは最も弱い隣接ブロックに合わせる。

## 電力データ

| 項目 | 値 |
|---|---|
| 入力電圧Tier | LuV (32,768 EU) |
| 優先入力（1 tick） | 524,288 EU/t（既定値。サーバー設定 `wirelessNodeTransferPerTick` で変えられ、蓄電はその 6 倍） |
| 蓄電容量 | 3,145,728 EU |

この値は本バージョンのブロックエンティティから計測した。

## 使用手順

1. EUが必要な機械またはケーブルの隣に受信ノードを置く。
2. 発電機のケーブルの隣に送信ノードを置く。
3. スニークしながら無線電力マネージャーで受信ノードを右クリックし、目標を記録する。
4. 無線電力マネージャーで送信ノードを右クリックし、ノードを接続する。

## 注意

- 目標は機械や蓄電ブロックでもよい。
- ノードはEUを送る間に光る。読み込まれていないチャンクの目標にはEUが届かない。

## レシピ

<RecipesFor id="siteration:wiring/block_wireless_power_transmission_node" fallbackText="-" />
