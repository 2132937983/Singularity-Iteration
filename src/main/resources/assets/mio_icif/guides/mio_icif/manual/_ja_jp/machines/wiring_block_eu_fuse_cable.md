---
navigation:
  title: "EU ヒューズケーブル"
  icon: mio_icif:wiring/block_eu_fuse_cable
  parent: power.md
  position: 10
item_ids:
  - mio_icif:wiring/block_eu_fuse_cable
---

# EU ヒューズケーブル

<Row>
  <BlockImage id="mio_icif:wiring/block_eu_fuse_cable" scale="3" />
</Row>

## 機能

EU ヒューズケーブルは安価な 1 回限りの保護。過負荷・短絡・過電圧でブレーカーケーブルと同じように切れるが、切れたままになる。レッドストーンでは開かない。ほかの特殊ケーブルと同じく IV ケーブル（最大パケット 8,192 EU）。置いたばかりのヒューズはブレーカーケーブルと同じく、定格流量が未設定、定格電圧は自動（隣のケーブルの最大パケット）。

## 技術データ

<SiSpecs id="mio_icif:wiring/block_eu_fuse_cable" />

このブロックはEUを使わない。

## 使用手順

1. 線路のケーブル 1 ブロックをヒューズケーブルに置き換える。
2. 素手で右クリックし、定格流量、定格電圧、遅延を設定する。
3. 切れたら、新しいヒューズケーブルを持って右クリックすると元に戻る。新しいヒューズは消費される。切れたヒューズは何もドロップしない。

## レシピ

<RecipesFor id="mio_icif:wiring/block_eu_fuse_cable" fallbackText="-" />
