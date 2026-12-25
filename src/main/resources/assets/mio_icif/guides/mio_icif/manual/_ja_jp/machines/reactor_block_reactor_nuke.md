---
navigation:
  title: "核爆弾"
  icon: mio_icif:reactor/block_reactor_nuke
  parent: heavy.md
  position: 4
item_ids:
  - mio_icif:reactor/block_reactor_nuke
  - mio_icif:environment/block_radiating_dirt
  - mio_icif:environment/block_radiating_stone
  - mio_icif:environment/block_radiating_deepslate
---

# 核爆弾

<Row>
  <BlockImage id="mio_icif:reactor/block_reactor_nuke" scale="3" />
</Row>

## 機能

核爆弾には工業用TNTのスロット8個と核物質のスロット1個がある。装填量が爆発の威力を決める。
レッドストーン信号で核爆弾が起爆の秒読みを始める。爆発の後に放射線区域が残る。

## 技術データ

<SiSpecs id="mio_icif:reactor/block_reactor_nuke" />

このブロックはEUを使わない。

## 使用手順

1. 拠点と他のプレイヤーから遠い場所に核爆弾を置く。
2. 核爆弾を右クリックしてGUIを開く。
3. スロットに工業用TNTと核物質を入れる。
4. GUIで爆発の威力を確認する。
5. 核爆弾にレッドストーン信号を入れる。
6. 秒読みが終わる前に遠くへ離れる。

## 注意

> **警告：** 起爆した後、秒読みを止める方法はない。

> **警告：** 爆発は広い範囲を破壊する。爆発の後も放射線区域が残り、生物に害を与える。

- 爆発の後には<ItemLink id="mio_icif:environment/block_radiating_dirt" />、<ItemLink id="mio_icif:environment/block_radiating_stone" />、<ItemLink id="mio_icif:environment/block_radiating_deepslate" />が残り、それぞれ 2、4、6 ブロック以内の生物を被曝させる。離れるか、防護服一式を着る。鉛ブロックで防げる。
- 爆発に巻き込まれた深層岩の鉱石は<ItemLink id="mio_icif:block_ore_iridium_in_deep" />になることがある。[鉱石と素材](ores.md)を参照。

## レシピ

<RecipesFor id="mio_icif:reactor/block_reactor_nuke" fallbackText="-" />
