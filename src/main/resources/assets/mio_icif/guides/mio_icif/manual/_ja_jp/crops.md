---
navigation:
  title: "作物と交配"
  icon: mio_icif:crop/stick
  parent: index.md
  position: 14
item_ids:
  - mio_icif:crop/stick
  - mio_icif:crop/stick_upgraded
  - mio_icif:normal/item_crop_analyzer
  - mio_icif:normal/item_crop_seed
  - mio_icif:crop/iron_rich_seed
  - mio_icif:crop/iron_rich_crop
  - mio_icif:crop/copper_rich_seed
  - mio_icif:crop/copper_rich_crop
  - mio_icif:crop/tin_rich_seed
  - mio_icif:crop/tin_rich_crop
  - mio_icif:crop/lead_rich_seed
  - mio_icif:crop/lead_rich_crop
  - mio_icif:crop/titanium_rich_seed
  - mio_icif:crop/titanium_rich_crop
  - mio_icif:crop/uranium_rich_seed
  - mio_icif:crop/uranium_rich_crop
  - mio_icif:crop/weed
  - mio_icif:normal/item_weed
  - mio_icif:normal/item_weedex
  - mio_icif:normal/item_herbicide_matron
  - mio_icif:resource/item_fertilizer
  - mio_icif:resource/item_fertilizer_matron
  - mio_icif:resource/item_grin_dust
  - mio_icif:resource/item_plant_extract
  - mio_icif:normal/item_hops
  - mio_icif:resource/item_terra_wart
  - mio_icif:resource/item_milk_wart
  - mio_icif:resource/item_oil_berry
  - mio_icif:resource/item_bobs_yer_uncle_ranks_berry
---

# 作物と交配

作物は、耕地に置いた <ItemLink id="mio_icif:crop/stick" /> で育つ。
このページはコードが使う規則をまとめる。数値はすべてこのバージョンの作物ブロックエンティティによる。

## 作物サイクル

- 作物棒は 256 tick（12.8 秒）ごとに 1 サイクルを実行する。
- 各サイクルで、作物は環境を読み、成長ポイントを得て、水と栄養を 1 ずつ失う。
- 成長ポイントがその段階の成長時間に達すると、作物は次の段階に進む。

## 品質と要求値

作物は各サイクルで**品質**と**要求値**を比べる。

| 値 | 計算式 |
|---|---|
| 要求値 | （ティア - 1）× 4 ＋ 成長 ＋ 収量 － 耐性 |
| 品質 | 5 ×（湿度 ＋ 栄養 ＋ 空気品質） |
| 成長ポイント | 3 ＋ 乱数 0〜6 ＋ 成長 |

- 品質が要求値を上回ると、1 点ごとに成長ポイントが +1 % になる。
- 品質が要求値を下回ると、不足 1 点ごとに成長ポイントが 2.5 % 減る（複利：不足 10 点で 78 %、30 点で 47 %）。ペナルティは不足 1 点につき 2。
- ペナルティが 100 を超える（不足 50 点超）と作物が枯れることがある。乱数 0〜31 が耐性より大きいと枯れる。
- そのため同じ畑では、成長・収量・耐性を上げても 1 時間あたりの収穫は減らない。
- サーバー設定 `strictIc2Rules`（SI 設定の `Crops` セクション）：IC2 Experimental のルール。耐性は要求値を上げ、不足 1 点ごとに 4 % 減り（不足 25 点超で致命的）、成長 24 以上の作物は雑草になり、除草剤は空の作物棒を守らない。
- 一部の作物は 3 つの値の重みが違う（湿度 / 栄養 / 空気品質）：コーヒー 0.4 / 1.4 / 1.2、カカオ 0.8 / 1.3 / 0.9、サトウキビ 1.2 / 1.0 / 0.8、カボチャとスイカ 1.1 / 0.9 / 1.0。
- <ItemLink id="mio_icif:producer/block_matron_elc" /> が管理する作物は、少なくとも要求値 ＋ 50 の品質を得る。

## 湿度

湿度 ＝ バイオーム値 ＋ 湿った耕地で 2 ＋ 貯水 5 以上で 2 ＋ 貯水 25 ごと（切り上げ）に 1。

- 耕地は水分 7 で湿った状態になる。耕地から 4 ブロック以内に水を置く。
- 作物棒の貯水は最大 200。水セルを作物棒に使うと最大 200 mB を入れる（バケツは 1 回に 1000 mB しか出せないので使えない）。満タンで +8。
- バイオーム値はバイオームの降水量と気温から決まる。y = 80 より上では気温が下がるので、山では値が変わる。

| バイオーム | バイオーム湿度 | 栄養補正 |
|---|---|---|
| ジャングル、竹林 | +19 | +10 |
| 沼地、マングローブの沼地 | +19 | +10 |
| キノコ島 | +19 | +5 |
| 森林、暗い森 | +12 | +5 |
| シラカバの森 | +3 | +5 |
| 牧草地、サクラの林 | +10 | 0 |
| タイガ | +7 | 0 |
| minecraft:is_forest タグのその他の森 | バイオームによる | +5 |
| 川 | 0 | +2 |
| 平原 | -1 | 0 |
| 砂漠、サバンナ、荒野 | -20 | 0 |

## 土壌の栄養

栄養 ＝ バイオーム補正 ＋ 耕地の下の土ブロック 1 個ごとに 1 ＋ 貯蔵栄養 20 ごと（切り上げ）に 1。

- 土ブロックは耕地の真下の 3 ブロック。途切れずに数える：土・土・土で +3。間に石があるとそこで止まる。
- 作物棒の貯蔵栄養は最大 199。肥料は、栄養が 100 未満のとき 100 を加える。満タンで +10。
- バイオーム補正：ジャングルと沼地で +10、森林とキノコ島で +5、川で +2。

## 空気品質

空気品質 ＝ 高さ値 ＋ 空きセルの半分 ＋ 空が見えると 4。

- 高さ値：y = 55 未満で 0、y = 55 から 1、y = 70 から 2。
- 空きセル：9 から数え始める。作物自身のセルと、西・北・北西のセルのうち固体ブロックか別の作物のものが 1 ずつ減らす。最良は 8 で +4。作物を密に植えた畑では +2 だけ。
- 空：作物の上に空の光を止めるブロックがないこと。ガラスは問題ない。
- 空気品質の最大は 10：y = 70 以上、西・北・北西が空いていて、空が見えること。

## 光

光は、作物の位置での空の光とブロックの光の高い方。

| 作物 | 成長に必要な光 |
|---|---|
| 小麦、ニンジン、ジャガイモ、ビートルート、コーヒー、ホップ、亜麻、カボチャ、スイカ | 9 以上 |
| 花、ヴェノミリア | 12 以上 |
| 赤小麦 | 5〜10 |
| 食虫植物 | 10 より大きい、かつ段階 3 以降は耕地の下に溶岩 |
| キノコ | 光の条件なし。水が必要 |
| カカオ | 光の条件なし。栄養 3 以上が必要 |
| 金属作物 | 最後の段階には、その金属の鉱石かストレージブロックが耕地の下に必要 |

夜は空の光が 4 まで下がる。たいまつは 5 ブロック先で光 9、グロウストーンやランプは 6 ブロック先で光 9 になる。

## 交配

1. 耕地に作物棒を置く。その上に 2 本目の作物棒を使うと交配用作物棒になる。
2. 水平方向の隣（北・南・東・西）の 2〜4 か所に、成熟した作物を植える。
3. 交配用作物棒を明るく保ち、新しい作物にとって良い環境にする。

- 3 サイクルに 1 回試行する。各隣接作物は、収穫段階に達していて、新しい作物が交配用作物棒の位置で育つことができ、乱数判定に通ると参加する。
- 参加確率：16 分の（4 ＋ 成長 16 以上で 1 ＋ 成長 30 以上で 1 ＋ 1）。耐性 28 以上で下がり、耐性 31 では 16 分の 1。
- 少なくとも 2 本が参加する必要がある。新しい作物は重み付きで選ばれる：親と同じ種が最も出やすく、ステータスが近いほど、共通の属性があるほど出やすい。
- 新しい作物の各特性値は、親の平均に、親の数までの乱数の変化を加えた値。親 4 本で変化が最大（±4）。
- 隣の作物が 1 本だけのときは、交配用作物棒はその作物を同じ特性値のまま複製する。
- 環境は交配の確率を変えない。環境が変えるのは、親が成熟するまでの速さと、新しい作物が交配用作物棒で育てるかどうか。

## 金属を含む種

金属を含む種からは金属が育つ。<ItemLink id="mio_icif:resource/item_plant_extract" /> 4 個、その金属の粉砕鉱石 4 個、小麦の種で作る。6 種類ある：<ItemLink id="mio_icif:crop/iron_rich_seed" />、<ItemLink id="mio_icif:crop/copper_rich_seed" />、<ItemLink id="mio_icif:crop/tin_rich_seed" />、<ItemLink id="mio_icif:crop/lead_rich_seed" />、<ItemLink id="mio_icif:crop/titanium_rich_seed" />、<ItemLink id="mio_icif:crop/uranium_rich_seed" />。

- 耕地に植えると小麦のように 8 段階で育つ。骨粉も効く。実ると、その金属の塊と種が採れる。
- ウランの作物からは<ItemLink id="mio_icif:resource/item_uran_238_small" />、ときどき<ItemLink id="mio_icif:resource/item_uran_235_small" />か<ItemLink id="mio_icif:resource/item_plutonium_small" />が採れる。
- 空の<ItemLink id="mio_icif:crop/stick" />に植えると、その金属の金属作物になる。特性はすべて 0 で、交配の出発点になる。

## 肥料と雑草

- <ItemLink id="mio_icif:resource/item_fertilizer" />：<ItemLink id="mio_icif:normal/item_scrap" />と骨粉 1 個ずつで 2 個。<ItemLink id="mio_icif:producer/block_fermenter_elc" />からも出る。作物棒に養分 100 を足す。
- <ItemLink id="mio_icif:normal/item_weedex" />は雑草を防ぐ。レッドストーン、<ItemLink id="mio_icif:resource/item_grin_dust" />、空のセルで作り、64 回使える。<ItemLink id="mio_icif:producer/block_matron_elc" />にも入る。
- <ItemLink id="mio_icif:resource/item_grin_dust" />：粉砕機で青くなったジャガイモ（1 個）かクモの目（2 個）から作る。
- 雑草を取り除くと<ItemLink id="mio_icif:normal/item_weed" />になる。<ItemLink id="mio_icif:producer/block_powder_elc" />で 32 個から<ItemLink id="mio_icif:normal/item_biochaff" /> 1 個ができる。
- 作物を壊すと、その作物の種袋が出ることがある。特性は残る。中身のないものが<ItemLink id="mio_icif:normal/item_crop_seed" />。

## 牛乳イボ

- <ItemLink id="mio_icif:resource/item_milk_wart" /> は牛乳イボの収穫物。牛乳のように食べられる：牛乳で消える状態効果が消え、満腹度が少し回復する。満腹でも食べられる。
- タグで牛乳を求めるレシピに使える（c:buckets/milk、c:drinks/milk、c:milks、forge:milk）。ケーキは牛乳バケツの代わりに牛乳イボでも作れる（混ぜてもよい）。

## 遺伝子改変の UU 物質

- <ItemLink id="mio_icif:normal/item_crop_analyzer" /> の遺伝子ページには、触媒スロットの下に UU タンク（4,000 mB）がある。
- 触媒スロットに UU 物質セル、UU 物質バケツ、その他の UU 容器を入れると、タンクに空けられ、空の容器はインベントリに戻る。バケツは 1,000 mB 入る空きができるまで待つ。
- UU 物質 1 mB は触媒 1 個で、UU 物質アイテム 1 個と同じ。先にタンクから払い、残りをスロットのアイテムで払う。

## コツ

- ジャングルか沼地に植える：湿度 +19、栄養 +10。
- 耕地の下に土ブロックを 3 個置く。
- 水と栄養を満タンに保つ：<ItemLink id="mio_icif:producer/block_matron_elc" /> を使う。
- 各作物の西・北・北西のセルを空ける（たとえば通路を挟んだ列植え）。畑を覆わない。
- 畑を y = 70 以上に作る。
- 夜も各作物の光が 9 以上になるように光源を置く。
- 成長 24 以上は雑草を広げる：成長 24 で 1 サイクルに 4 %、1 点ごとに 4 % 増え、そこから耐性を引く（31/31/31：1 %）。
- 植物がなく除草剤もない作物棒は雑草になることがある（1 サイクルに 100 分の 1）。空の作物棒の除草剤も、広がってくる雑草を防ぐ（1 回につき 5 消費）。
