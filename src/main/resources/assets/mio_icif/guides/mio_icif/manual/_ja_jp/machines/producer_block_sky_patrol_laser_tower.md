---
navigation:
  title: "天空哨戒スターアレイ"
  icon: mio_icif:producer/block_sky_patrol_laser_tower
  parent: machines.md
  position: 59
item_ids:
  - mio_icif:producer/block_sky_patrol_laser_tower
---

# 天空哨戒スターアレイ

<Row>
  <BlockImage id="mio_icif:producer/block_sky_patrol_laser_tower" scale="3" />
</Row>

## 機能

天空哨戒スターアレイの上面には10個の結晶がある。目標を見つけると結晶が浮かび、10 tick後に撃つ。
10個の結晶の光は位相がそろっている。全ての結晶が同時に撃ち、目標が1体なら全ての光が一点に集まる。
一斉射は視線内の最大10体に当たる。命中ごとにEUを使う。
標準の索敵範囲は各方向32ブロックだ。GUIで最大64ブロックまで広げる。
ブラックリストモードはリスト外の敵対モブを攻撃する。ホワイトリストモードはリストのモブ、タグ、プレイヤーだけを攻撃する。

## 技術データ

<SiSpecs id="mio_icif:producer/block_sky_patrol_laser_tower" />

## 使用手順

1. 見通しのよい場所にアレイを置く。
2. HVケーブルを機械に接続する。
3. GUIを開き、水平と垂直の範囲を設定する。
4. 目標モードを選び、リストに項目を追加する。

## 注意

- アップグレードベイはオーバークロッカー、変圧、蓄電、レッドストーン信号反転のアップグレードを受け付ける。
- オーバークロッカーアップグレード1個で、1体が毎秒受けるダメージは約43%増える。命中ごとのEUは50%増える。
- 同じ対象には最速で10 tickごとに命中する。オーバークロッカーを増やすと、命中ごとのダメージが増える。最大4個まで有効だ。
- レッドストーン信号はアレイを停止する。
- 結晶は上に2ブロックの空間を要する。足りない場合は低く浮かぶか、上面から撃つ。

> **警告：** HVを超える過電圧で機械は爆発する。上位の電圧Tierには変圧アップグレードを入れる。

## レシピ

<RecipesFor id="mio_icif:producer/block_sky_patrol_laser_tower" fallbackText="-" />
