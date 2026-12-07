---
navigation:
  title: "凝縮機"
  icon: siteration:producer/block_condenser
  parent: machines.md
  position: 18
item_ids:
  - siteration:producer/block_condenser
---

# 凝縮機

<Row>
  <BlockImage id="siteration:producer/block_condenser" scale="3" />
</Row>

## 機能

凝縮器は蒸気か過熱蒸気を蒸留水に変える。
4つのベントスロットのヒートベントが速度を上げる。ヒートベント1個ごとにEUを使う。
蒸気タービン発電機か蒸気運動エネルギー発生機の隣に置くと排気を受け取り、背圧を 0.1 bar に下げて出力を上げる。
画面はプラントの模擬盤：蒸気の入口、冷却管と放熱ファン、蒸留水の出口。

## 電力データ

| 項目 | 値 |
|---|---|
| 入力電圧Tier | HV (512 EU) |
| 優先入力（1 tick） | 512 EU/t |
| 蓄電容量 | 10,000 EU |
| 蒸気または過熱蒸気 → 蒸留水 | 10,000 mB → 100 mB |
| 速度 | 蒸気 100 mB/t、ヒートベント 1 個につき +100 mB/t、2 EU/t (4 個：500 mB/t、8 EU/t) |

この値は本バージョンのブロックエンティティから計測した。

## 使用手順

1. 凝縮器に蒸気をパイプで入れるか、蒸気運動エネルギー発生機の隣に凝縮器を置く。
2. 速度を上げるため、ベントスロットにヒートベントを入れる。
3. ヒートベントを入れたときは、HVケーブルを機械に接続する。
4. パイプで蒸留水を取り出すか、容器スロットに空のバケツかセルを入れる。

## 注意

- ヒートベントがないとき、凝縮器はEUを使わない。

> **警告：** HVを超える過電圧で機械は爆発する。


## レシピ

<RecipesFor id="siteration:producer/block_condenser" fallbackText="-" />
