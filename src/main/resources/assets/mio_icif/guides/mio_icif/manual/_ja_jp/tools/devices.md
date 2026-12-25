---
navigation:
  title: "携帯装置"
  icon: mio_icif:item_electric_first_aid_life_support
  parent: tools.md
  position: 8
item_ids:
  - mio_icif:item_electric_nutrition_supply
  - mio_icif:item_electric_first_aid_life_support
  - mio_icif:item_electric_force_field_generator
  - mio_icif:item_electric_fishing_rod
  - mio_icif:item_electric_lighter
  - mio_icif:normal/entity_rubber_boat
  - mio_icif:normal/entity_coal_boat
  - mio_icif:normal/entity_electric_boat
  - mio_icif:normal/item_broken_rubber_boat
---

# 携帯装置

## 自動装置

3 つの自動装置は G キーで自動モードをオン・オフする。同じ種類の装置は 1 つだけ働く。

| 装置 | 効果 | 消費電力 | 装飾品スロット |
|---|---|---|---|
| <ItemLink id="mio_icif:item_electric_nutrition_supply" /> | 空腹のとき 0.5 秒ごとに満腹度を 1 回復 | 1 ポイントあたり 100 EU | ベルト |
| <ItemLink id="mio_icif:item_electric_first_aid_life_support" /> | 負傷しているとき毎秒体力を 1 回復 | 1 ポイントあたり 1,000 EU | チャーム |
| <ItemLink id="mio_icif:item_electric_force_field_generator" /> | シールドが 10 ポイントを下回ると満タンにする（衝撃吸収 III） | 1 回 5,000 EU | ネックレス |

- Curios が入っているとき、装置は対応する装飾品スロットでだけ働く。Curios がないときは、インベントリに入れておけば働く。
- 電動力場発生装置は、より大きい衝撃吸収（金のリンゴのものなど）を下げない。

## その他

- <ItemLink id="mio_icif:item_electric_fishing_rod" />：糸を巻き取るたびに 100 EU。入れ食いと宝釣りを付けられる。
- <ItemLink id="mio_icif:item_electric_lighter" />：右クリックで電気光源を置く（500 EU）。既存の光源を右クリックすると消える。スニーク右クリックで 8 ブロック以内の電気光源をすべて消す。

## ボート

- <ItemLink id="mio_icif:normal/entity_rubber_boat" />：安くて軽い。速い速度で壊れると<ItemLink id="mio_icif:normal/item_broken_rubber_boat" />だけが残る。
- <ItemLink id="mio_icif:normal/entity_coal_boat" />：ゴムボートより丈夫。
- <ItemLink id="mio_icif:normal/entity_electric_boat" />：前へこぐと加速する。着けている電動の防具かホットバーのバッテリーから 1 EU/t を使う。EU がなければ普通のボートと同じ。
