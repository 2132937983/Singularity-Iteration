---
navigation:
  title: "テラフォーマー"
  icon: mio_icif:producer/block_terra_elc
  parent: machines.md
  position: 65
item_ids:
  - mio_icif:producer/block_terra_elc
  - mio_icif:env_template/evt_empty
  - mio_icif:env_template/evt_cultivation
  - mio_icif:env_template/evt_irrigation
  - mio_icif:env_template/evt_desert
  - mio_icif:env_template/evt_chilling
  - mio_icif:env_template/evt_flatification
  - mio_icif:env_template/evt_mushroom
---

# テラフォーマー

<Row>
  <BlockImage id="mio_icif:producer/block_terra_elc" scale="3" />
</Row>

## 機能

テラフォーマーはEUを使い、テラフォーマーテンプレートで機械の周りの地形を変える。
テンプレートには耕作、砂漠、灌漑、冷却、平坦化、キノコがある。
機械にGUIはない。標準の半径は128ブロックだ。サーバー設定が半径を決める。

## テンプレート

| テンプレート | 働き |
|---|---|
| <ItemLink id="mio_icif:env_template/evt_cultivation" /> | 砂漠を草地と植物に変える |
| <ItemLink id="mio_icif:env_template/evt_irrigation" /> | 水を引き、植物を育てる |
| <ItemLink id="mio_icif:env_template/evt_desert" /> | 土地を砂漠に変える |
| <ItemLink id="mio_icif:env_template/evt_chilling" /> | 土地を冷やす：雪と氷 |
| <ItemLink id="mio_icif:env_template/evt_flatification" /> | 土地を平らにする |
| <ItemLink id="mio_icif:env_template/evt_mushroom" /> | 土地をキノコ島に変える |

どれも<ItemLink id="mio_icif:env_template/evt_empty" />から作る。空のテンプレートだけでは何も起きない。

## 技術データ

<SiSpecs id="mio_icif:producer/block_terra_elc" />

## 使用手順

1. 変えたい範囲の中央にテラフォーマーを置く。
2. HVケーブルを機械に接続する。
3. テンプレートを持って機械を右クリックし、テンプレートを入れる。
4. スニークして機械を右クリックし、テンプレートを取り出す。

## 注意

> **警告：** 地形の変化は元に戻らない。建物のない場所でテンプレートを試す。

- レッドストーン信号は機械を止める。

> **警告：** HVを超える過電圧で機械は爆発する。

## レシピ

<RecipesFor id="mio_icif:producer/block_terra_elc" fallbackText="-" />
