---
navigation:
  title: "樽"
  icon: mio_icif:producer/block_barrel
  parent: machines.md
  position: 10
item_ids:
  - mio_icif:producer/block_barrel
  - mio_icif:normal/item_empty_mug
  - mio_icif:normal/item_brew
  - mio_icif:normal/item_youngster
  - mio_icif:normal/item_beer
  - mio_icif:normal/item_ale
  - mio_icif:normal/item_rum
  - mio_icif:normal/item_coffee_0
  - mio_icif:normal/item_coffee_1
  - mio_icif:normal/item_coffee_2
  - mio_icif:normal/item_red_mug
  - mio_icif:resource/item_coffee_bean
  - mio_icif:resource/item_coffee_dust
---

# 樽

<Row>
  <BlockImage id="mio_icif:producer/block_barrel" scale="3" />
</Row>

## 機能

酒樽は小麦、ホップ、水でビールを造る。酒樽はサトウキビと水でラム酒を造る。
ビールは醸造時間が長いほど強い段階に変わる。酒樽はEUを使わない。

## 技術データ

このブロックはEUを使わない。

## 使用手順

1. 酒樽を右クリックしてGUIを開く。
2. 材料と水バケツをスロットに入れる。
3. スニークして酒樽を右クリックし、醸造の進み具合を見る。
4. 石のジョッキで酒樽を右クリックして酒を取り出す。

## 飲み物

| 飲み物 | 作り方 |
|---|---|
| <ItemLink id="mio_icif:normal/item_brew" /> | 樽：造り始めたばかりのビール、またはまだできていないラム酒 |
| <ItemLink id="mio_icif:normal/item_youngster" /> | 樽：ビールを 12 秒 |
| <ItemLink id="mio_icif:normal/item_beer" /> | 樽：さらに 36 秒 |
| <ItemLink id="mio_icif:normal/item_ale" /> | 樽：さらに 1 分 48 秒。5 分 24 秒以内に取り出す。過ぎるとまた<ItemLink id="mio_icif:normal/item_beer" />になり、約 2 時間半で悪くなる |
| <ItemLink id="mio_icif:normal/item_rum" /> | 樽に<ItemLink id="minecraft:sugar_cane" />。1 秒以内にできる。火炎耐性 3 分 |
| <ItemLink id="mio_icif:normal/item_coffee_0" /> | <ItemLink id="mio_icif:normal/item_empty_mug" />、<ItemLink id="mio_icif:resource/item_coffee_dust" />、水入りバケツ |
| <ItemLink id="mio_icif:normal/item_coffee_1" /> | <ItemLink id="mio_icif:normal/item_coffee_0" />を精錬する |
| <ItemLink id="mio_icif:normal/item_coffee_2" /> | <ItemLink id="mio_icif:normal/item_coffee_1" />、砂糖、牛乳 |
| <ItemLink id="mio_icif:normal/item_red_mug" /> | <ItemLink id="mio_icif:normal/item_empty_mug" />、小麦、水入りバケツ |

- 水 1 バケツで 1 杯。飲み終わると<ItemLink id="mio_icif:normal/item_empty_mug" />が戻る。
- <ItemLink id="mio_icif:resource/item_coffee_bean" /> 1 個から<ItemLink id="mio_icif:resource/item_coffee_dust" />が、手作業で 1 個、<ItemLink id="mio_icif:producer/block_powder_elc" />で 3 個できる。
- コーヒーと紅茶は採掘速度上昇と移動速度上昇を与える。飲みすぎると吐き気、さらに衰弱になる。

## レシピ

<RecipesFor id="mio_icif:producer/block_barrel" fallbackText="-" />
