---
navigation:
  title: "フレームコア"
  icon: mio_icif:module/item_core_propulsion
  parent: suit/index.md
  position: 2
item_ids:
  - mio_icif:module/item_core_solar_array_1
  - mio_icif:module/item_core_solar_array_2
  - mio_icif:module/item_core_solar_array_3
  - mio_icif:module/item_core_graviton
  - mio_icif:module/item_core_propulsion
  - mio_icif:normal/item_solar_helmet
  - mio_icif:armor/item_armor_advanced_solar_helmet
  - mio_icif:armor/item_armor_hybrid_solar_helmet
  - mio_icif:armor/item_armor_ultimate_solar_helmet
  - mio_icif:armor/item_armor_heavy_quantum_chestplate
  - mio_icif:armor/item_armor_advanced_quantum_chestplate
---

# フレームコア

フレームコアはスーツのヘルメットまたはチェストプレートの**コアソケット**に入る。ソケットはユニットスロット（量子）や格子（ナノ）とは別なので、コアがユニットの枠を使うことはない。

| コア | ソケット | 効果 |
|---|---|---|
| <ItemLink id="mio_icif:module/item_core_solar_array_1" /> | ナノ / 量子ヘルメット | 昼 8 EU/t、夜 1 EU/t（空の下） |
| <ItemLink id="mio_icif:module/item_core_solar_array_2" /> | ナノ / 量子ヘルメット | 昼 64 EU/t、夜 8 EU/t |
| <ItemLink id="mio_icif:module/item_core_solar_array_3" /> | 量子ヘルメット | 昼 512 EU/t、夜 64 EU/t |
| <ItemLink id="mio_icif:module/item_core_graviton" /> | 量子チェストプレート | 重力アンカー（落下ダメージなし・ノックバックなし・爆風で飛ばされない）、防御力 +1、体力 20% 未満で緊急修復 |
| <ItemLink id="mio_icif:module/item_core_propulsion" /> | 量子チェストプレート | +90,000,000 EU、飛行高度上限なし、推力 +15%、特殊機動のベクトル加速強化、防御力 +1、ノックバック耐性 +0.5、修復 2.0 体力/秒、アーク放電 |

## 取り付け・交換・取り外し

部位とコアを <ItemLink id="mio_icif:producer/block_quantum_modification_station" /> に入れる（コアはユニットスロットへ）。取り付けには通常の取付時間と電力がかかる。
すでにコアのある部位に別のコアを入れると交換になる。古いコアはユニットスロットに戻り、取り出すまでそこで待つ。
改造台の画面のコアソケット枠にコアが表示される。横の小さな取り外しボタンを押すとコアを取り外す（手元に戻る）。
コア付きの部位はアイコンの角にコア色の小さなひし形が出る。

## 外装

コアは着用中の部位に外装を付ける：マスト上のソーラーパネル、翼付きパネル、ファン付きのサンクラウン、グラビトンリングとジャイロと肩パッド、またはツインブースターと胸のリアクター。
ソーラー翼は空の下の昼に開き、暗いと畳む。グラビトンリングとジャイロはスーツにエネルギーがある間回る。推進ノズルは推力に合わせて光る。
部位ごとに奇点管理パネルの「コア外装（3D）」スイッチで、またはすべてを **外観**（クライアント設定 core_attachments）で消せる。

## コアバースト

アドバンスド・プロパルジョン・コアがあれば、特異点管理パネルで「コアバースト（アーク放電）」を **V** か **B** に割り当ててそのキーを押す（0.1.11.230 以降、専用の R キーはない）：高電圧アーク放電が周囲の生物すべてに当たり、衝撃波が吹き飛ばす。1,500,000 EU、クールダウン 8 秒（サーバー設定 FrameCores）。

## 退役アイテム

0.1.9.0 でソーラーヘルメット系、アドバンスド量子チェストプレート、ヘビー量子チェストプレートは退役した。古いアイテムは失われない：所持したとき、改造台、僚機、または単体でクラフトしたときに、対応するコア付きの標準部位に変わる。

| 旧アイテム | 変換先 |
|---|---|
| ソーラーヘルメット | ソーラースキンユニット |
| アドバンスド・ソーラーヘルメット | ナノヘルメット + ソーラーアレイ I |
| ハイブリッド・ソーラーヘルメット | 量子ヘルメット + ソーラーアレイ II |
| アルティメット・ハイブリッド・ソーラーヘルメット | 量子ヘルメット + ソーラーアレイ III |
| ヘビー量子チェストプレート | 量子チェストプレート + グラビトン・バルワーク |
| アドバンスド量子チェストプレート | 量子チェストプレート + アドバンスド・プロパルジョン |

蓄電量、ユニット、スイッチ、エンチャント、名前は引き継がれる。アドバンスド量子チェストプレートの毎秒 10 回復は、アドバンスド・プロパルジョン・コアでは毎秒 2.0 回復になった。
