---
navigation:
  title: "電網テレメトリセンサー"
  icon: mio_icif:module/item_module_grid_telemetry
  parent: suit/index.md
  position: 11
item_ids:
  - mio_icif:module/item_module_grid_telemetry_mk2
  - mio_icif:module/item_module_grid_telemetry
---

# 電網テレメトリセンサー

<ItemImage id="mio_icif:module/item_module_grid_telemetry" scale="3" />

## 機能

このユニットは視線先のブロックと着用者のチャンクのEU電網を読む。
視線先について、照準の横のパネルが電圧Tier・パケット量・EU流量・ケーブル定格を表示する。
チャンクについて、詳細表示が座標・最高電圧Tier・tickごとの発電EUと消費EUを表示する。

## 電力データ

| 項目 | 値 |
|---|---|
| 装着部位 | レギンス / ヘルメット |
| 消費電力 | 4 EU/t（オン時） |
| 表示 | 量子ヘルメットのバイザーが必要 |

## 使用手順

1. ユニットを量子レギンスかヘルメットに取り付ける。
2. 24ブロック内の機械かケーブルを見る。
3. 照準の左の「電力網」パネルを読む。
4. ゲージを見る：1 パケットがケーブル定格のどれだけを占めるかを示す。
5. パネルが赤くなり「過負荷」と出たらケーブルを交換する。

## 注意

- 詳細表示では、チャンクの消費が発電を上回ると消費の数字が琥珀色になる。

## 見た目

- 読み取りのたびに、黄色のパルスが視線ブロックから繋がったケーブルを伝って広がり、ケーブル上の機械まで上る。24 ブロックで消え、流量が多いほど明るい。自分にだけ見える。
- 過負荷のとき、線の箱が赤く点滅し、ケーブル側の面から細い電弧が出て、パルスが赤くなり、途切れ途切れの「ジジッ」という音が鳴る。
- 新しいブロックを捉えると軽い「ピッ」が鳴る。
- 他のプレイヤーには、新しいブロックを捉えたときバイザーから淡い黄色の光がブロック正面を走査するのが見える。

## Mk.II

Mk.II は手の届く範囲だけでなく、視線の先 36 ブロックまでのブロックを読み取る。

Mk.II のパルスは 36 ブロックまで届き、枠の四隅に金色のコーナーマークが付く。

## レシピ

<RecipesFor id="mio_icif:module/item_module_grid_telemetry" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_grid_telemetry_mk2" fallbackText="-" />
