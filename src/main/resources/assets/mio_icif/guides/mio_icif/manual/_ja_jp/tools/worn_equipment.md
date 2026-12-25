---
navigation:
  title: "身に着ける装備"
  icon: mio_icif:armor/item_armor_hazmat_helmet
  parent: tools.md
  position: 10
item_ids:
  - mio_icif:armor/item_armor_hazmat_helmet
  - mio_icif:armor/item_armor_hazmat_chestplate
  - mio_icif:armor/item_armor_hazmat_leggings
  - mio_icif:armor/item_armor_hazmat_boots
  - mio_icif:armor/item_armor_diving_mask
  - mio_icif:armor/item_armor_nightvision_goggles
  - mio_icif:armor/item_armor_jetpack_electric
  - mio_icif:armor/item_armor_advanced_jetpack
  - mio_icif:armor/item_soundproof_earmuffs
  - mio_icif:armor/item_armor_bronze_helmet
  - mio_icif:armor/item_armor_bronze_chestplate
  - mio_icif:armor/item_armor_bronze_leggings
  - mio_icif:armor/item_armor_bronze_boots
---

# 身に着ける装備

<Row>
  <ItemImage id="mio_icif:armor/item_armor_hazmat_helmet" scale="3" />
  <ItemImage id="mio_icif:armor/item_armor_hazmat_chestplate" scale="3" />
  <ItemImage id="mio_icif:armor/item_armor_hazmat_leggings" scale="3" />
  <ItemImage id="mio_icif:armor/item_armor_hazmat_boots" scale="3" />
  <ItemImage id="mio_icif:armor/item_armor_diving_mask" scale="3" />
  <ItemImage id="mio_icif:armor/item_armor_nightvision_goggles" scale="3" />
  <ItemImage id="mio_icif:armor/item_armor_jetpack_electric" scale="3" />
  <ItemImage id="mio_icif:armor/item_soundproof_earmuffs" scale="3" />
</Row>

このページは、ナノスーツと量子スーツ以外の身に着ける装備を扱う。スーツは[量子スーツのアップグレード](../suit/index.md)、エネルギーパックは[バッテリーとエネルギーパック](batteries.md)を参照。

## 防護服

| 部位 | アイテム |
|---|---|
| 頭 | <ItemLink id="mio_icif:armor/item_armor_hazmat_helmet" /> |
| 胴 | <ItemLink id="mio_icif:armor/item_armor_hazmat_chestplate" /> |
| 脚 | <ItemLink id="mio_icif:armor/item_armor_hazmat_leggings" /> |
| 足 | <ItemLink id="mio_icif:armor/item_armor_hazmat_boots" /> |

> **警告：** 4 点すべてを着けたときだけ守られる。3 点では何も防げない。

一式で次のダメージを完全に防ぐ：

- 放射線：持っているアイテム、原子炉、爆発の跡、放射性のブロックによるもの
- 火、溶岩、マグマブロック
- 雷と<ItemLink id="mio_icif:producer/block_tesla" />

防具としては弱く、革と同じくらい。EU は要らない。量子スーツ一式も放射線を完全に防ぎ、<ItemLink id="mio_icif:module/item_module_toxin_filter" />が働いているナノスーツ一式も同じ。

## 潜水マスクと暗視ゴーグル

| アイテム | 蓄電 | 充電速度 | 使用 |
|---|---|---|---|
| <ItemLink id="mio_icif:armor/item_armor_diving_mask" /> | 100,000 EU | 128 EU/t | 水中で空気 1 tick につき 15 EU |
| <ItemLink id="mio_icif:armor/item_armor_nightvision_goggles" /> | 400,000 EU | 200 EU/t | 着けている間 1 EU/t |

<ItemLink id="mio_icif:armor/item_armor_diving_mask" />は水中で空気を補給する。この機能は特異点管理パネル（左 Alt を短押し）で切れる。
<ItemLink id="mio_icif:armor/item_armor_nightvision_goggles" />は、EU がある間、暗視を与える。

## ジェットパック

| ジェットパック | 蓄電 | 充電速度 | 飛行 | ホバー | 高度の上限 |
|---|---|---|---|---|---|
| <ItemLink id="mio_icif:armor/item_armor_jetpack_electric" /> | 30,000 EU | 60 EU/t | 2 EU/t | 1 EU/t | Y 310 |
| <ItemLink id="mio_icif:armor/item_armor_advanced_jetpack" /> | 1,000,000 EU | 512 EU/t | 4 EU/t | 2 EU/t | なし |

- 胴に着けるか、Curios の背中の枠に入れる。ジャンプを押し続けると上昇する。
- ホバーは高さを保つ。ジャンプで上昇、スニークで下降。地面に触れると自動で切れる。
- モードは指揮ホイール（X を長押し）か特異点管理パネルで変える。「ジェットパックのモード切替」のキーは初期設定では空なので、使うときは操作設定で決める。
- <ItemLink id="mio_icif:armor/item_armor_advanced_jetpack" />は、進む方向にも押す。ダッシュのキーを押すと強くなる。
- <ItemLink id="mio_icif:armor/item_armor_jetpack_electric" />の推力は、上限の手前 25 ブロックで弱まっていく。
- 残量が 5 % を切ると推力が弱まるので、早めに着陸する。噴射している間は落下ダメージを受けない。

## イヤーマフと青銅の防具

- <ItemLink id="mio_icif:armor/item_soundproof_earmuffs" />は機械の運転音と完了の音を消す。警報、爆発、道具の音は聞こえる。頭か Curios の頭の枠に着ける。防具の効果はない。
- 青銅の防具は、鉄の防具と同じだけ守る。

## レシピ

<RecipesFor id="mio_icif:armor/item_armor_hazmat_helmet" fallbackText="-" />

<RecipesFor id="mio_icif:armor/item_armor_hazmat_chestplate" fallbackText="-" />

<RecipesFor id="mio_icif:armor/item_armor_hazmat_leggings" fallbackText="-" />

<RecipesFor id="mio_icif:armor/item_armor_hazmat_boots" fallbackText="-" />

<RecipesFor id="mio_icif:armor/item_armor_diving_mask" fallbackText="-" />

<RecipesFor id="mio_icif:armor/item_armor_nightvision_goggles" fallbackText="-" />

<RecipesFor id="mio_icif:armor/item_armor_jetpack_electric" fallbackText="-" />

<RecipesFor id="mio_icif:armor/item_armor_advanced_jetpack" fallbackText="-" />

<RecipesFor id="mio_icif:armor/item_soundproof_earmuffs" fallbackText="-" />

<RecipesFor id="mio_icif:armor/item_armor_bronze_helmet" fallbackText="-" />

<RecipesFor id="mio_icif:armor/item_armor_bronze_chestplate" fallbackText="-" />

<RecipesFor id="mio_icif:armor/item_armor_bronze_leggings" fallbackText="-" />

<RecipesFor id="mio_icif:armor/item_armor_bronze_boots" fallbackText="-" />
