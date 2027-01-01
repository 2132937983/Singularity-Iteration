---
navigation:
  title: "レールガンタレット"
  icon: mio_icif:producer/block_laser_defense_tower
  parent: machines.md
  position: 38
item_ids:
  - mio_icif:producer/block_laser_defense_tower
---

# レールガンタレット

<Row>
  <BlockImage id="mio_icif:producer/block_laser_defense_tower" scale="3" />
</Row>

## 機能

近くに目標がない間、レールガンタレットは閉じたブロックだ。目標を見つけると展開し、10 tick後に撃つ。
2本のレールの電流がプラズマを砲口から押し出す。プラズマは空気から作るので、弾薬を使わない。
一斉射は視線内の最大5体に順に当たる。命中ごとにEUを使う。
標準の索敵範囲は各方向16ブロックだ。GUIで最大32ブロックまで広げる。
ブラックリストモードはリスト外の敵対モブを攻撃する。ホワイトリストモードはリストのモブ、タグ、プレイヤーだけを攻撃する。

## 技術データ

<SiSpecs id="mio_icif:producer/block_laser_defense_tower" />

## 使用手順

1. 見通しのよい場所にタレットを置く。
2. MVケーブルを機械に接続する。
3. GUIを開き、水平と垂直の範囲を設定する。
4. 目標モードを選び、リストに項目を追加する。

## 注意

- アップグレードベイはオーバークロッカー、変圧、蓄電、レッドストーン信号反転のアップグレードを受け付ける。
- オーバークロッカーアップグレード1個で、1体が毎秒受けるダメージは約43%増える。命中ごとのEUは50%増える。
- 同じ対象には最速で10 tickごとに命中する。オーバークロッカーを増やすと、命中ごとのダメージが増える。最大4個まで有効だ。
- レッドストーン信号はタレットを停止する。

> **警告：** MVを超える過電圧で機械は爆発する。上位の電圧Tierには変圧アップグレードを入れる。

## レシピ

<RecipesFor id="mio_icif:producer/block_laser_defense_tower" fallbackText="-" />
