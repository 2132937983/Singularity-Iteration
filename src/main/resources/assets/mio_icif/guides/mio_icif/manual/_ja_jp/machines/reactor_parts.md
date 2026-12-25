---
navigation:
  title: "原子炉の部品"
  icon: mio_icif:reactor/item_reactor_golden_vent
  parent: generators.md
  position: 22
item_ids:
  - mio_icif:reactor/item_reactor_uranium_simple
  - mio_icif:reactor/item_reactor_uranium_dual
  - mio_icif:reactor/item_reactor_uranium_quad
  - mio_icif:reactor/item_reactor_mox_simple
  - mio_icif:reactor/item_reactor_mox_dual
  - mio_icif:reactor/item_reactor_mox_quad
  - mio_icif:reactor/item_reactor_proton_simple
  - mio_icif:reactor/item_reactor_proton_dual
  - mio_icif:reactor/item_reactor_proton_quad
  - mio_icif:reactor/item_reactor_proton_octuple
  - mio_icif:reactor/item_reactor_vent
  - mio_icif:reactor/item_reactor_vent_core
  - mio_icif:reactor/item_reactor_golden_vent
  - mio_icif:reactor/item_reactor_diamond_vent
  - mio_icif:reactor/item_reactor_iridium_vent
  - mio_icif:reactor/item_reactor_iridium_oc_vent
  - mio_icif:reactor/item_reactor_vent_spread
  - mio_icif:reactor/item_reactor_steam_vent
  - mio_icif:reactor/item_reactor_steam_vent_core
  - mio_icif:reactor/item_reactor_steam_vent_overclocked
  - mio_icif:reactor/item_reactor_steam_vent_advanced
  - mio_icif:reactor/item_reactor_heat_switch
  - mio_icif:reactor/item_reactor_heat_switch_core
  - mio_icif:reactor/item_reactor_heat_switch_spread
  - mio_icif:reactor/item_reactor_diamond_heat_switch
  - mio_icif:reactor/item_reactor_collant_simple
  - mio_icif:reactor/item_reactor_collant_triple
  - mio_icif:reactor/item_reactor_coolant_six
  - mio_icif:reactor/item_reactor_condensator
  - mio_icif:reactor/item_reactor_condensator_lap
  - mio_icif:reactor/item_reactor_heatpack
  - mio_icif:reactor/item_reactor_plate
  - mio_icif:reactor/item_reactor_heat_plate
  - mio_icif:reactor/item_reactor_explosive_plate
  - mio_icif:reactor/item_reactor_reflector
  - mio_icif:reactor/item_reactor_thick_reflector
  - mio_icif:reactor/item_reactor_iridium_reflector
---

# 原子炉の部品

<Row>
  <ItemImage id="mio_icif:reactor/item_reactor_uranium_quad" scale="3" />
  <ItemImage id="mio_icif:reactor/item_reactor_golden_vent" scale="3" />
  <ItemImage id="mio_icif:reactor/item_reactor_diamond_heat_switch" scale="3" />
  <ItemImage id="mio_icif:reactor/item_reactor_coolant_six" scale="3" />
  <ItemImage id="mio_icif:reactor/item_reactor_reflector" scale="3" />
  <ItemImage id="mio_icif:reactor/item_reactor_plate" scale="3" />
</Row>

燃料棒と部品は<ItemLink id="mio_icif:generator/block_nuclear_reactor_generator" />と<ItemLink id="mio_icif:generator/block_steam_reactor" />のスロットに入れる。
原子炉は 1 秒ごとに 1 サイクルを計算する。HU は熱の単位。
建てる前に[原子炉シミュレーター](reactor_simulator.md)で配置を試す。使う規則は同じ。

## 部品の組み合わせ方

1. 燃料棒はサイクルごとに EU と熱を出す。
2. 燃料棒は、隣（左・右・上・下）にある熱をためられる部品に熱を等分して渡す。ベント、熱交換器、冷却セル、コンデンセーターがそれに当たる。
3. 隣にそのような部品がないと、熱はすべて原子炉の炉殻に入る。
4. ベントは熱を原子炉の外へ捨てる。本当の冷却はこれだけ。
5. 熱交換器は部品と炉殻の間で熱を動かす。熱を捨てることはない。
6. 冷却セルとコンデンセーターは熱をためるだけで、時間をかせぐもの。

ベントが捨てる熱が燃料棒の出す熱以上で、どの部品も熱容量を超えなければ、その配置は安定する。

> **警告：** 部品は熱容量を超える熱を受けると溶け、部品も中の熱もなくなる。その後、燃料棒の熱は残った部品へ、なければ炉殻へ行く。炉殻の熱が上限に達すると原子炉は爆発する。

## 熱の読み方

- 原子炉の画面は最も熱い 3 つの部品を枠で示す。緑、熱容量の 50% 超で琥珀、80% 超で赤。
- 熱収支には、前のサイクルで出た熱、捨てた熱、炉殻の変化が出る。炉殻の熱がサイクルごとに上がるなら、その配置は安定していない。
- プレートのない原子炉の炉殻は 10,000 HU まで。プレートで上限が上がる。
- 炉殻が熱いときの周囲への影響は、<ItemLink id="mio_icif:generator/block_nuclear_reactor_generator" />のページにある。

## 燃料棒

燃料棒には燃料セルが 1、2、4 個ある。各セルは**パルス**を出す。単一で 1、二連で 2、四連で 3。隣に燃料棒、反射板、増殖棒、中性子源が 1 つあるごとに 1 増える。

- ウランのセルの出力：1 パルスごとに 5 EU/t。
- セルの熱：毎秒 2 × パルス数 ×（パルス数 + 1）HU。
- だからパルスが多いほど同じ燃料で EU が増えるが、熱は EU より速く増える。
- 例：単一ウラン棒を 2 本並べると、合計 20 EU/t、24 HU/s。二連棒 1 本と同じ。

次の表は隣に何もない燃料棒の値（サーバーの標準設定）。

| 燃料棒 | 出力 | 熱 | 寿命 |
|---|---|---|---|
| <ItemLink id="mio_icif:reactor/item_reactor_uranium_simple" /> | 5 EU/t | 4 HU/s | 20,000 s |
| <ItemLink id="mio_icif:reactor/item_reactor_uranium_dual" /> | 20 EU/t | 24 HU/s | 20,000 s |
| <ItemLink id="mio_icif:reactor/item_reactor_uranium_quad" /> | 60 EU/t | 96 HU/s | 20,000 s |
| <ItemLink id="mio_icif:reactor/item_reactor_mox_simple" /> | 5–25 EU/t | 4 HU/s | 10,000 s |
| <ItemLink id="mio_icif:reactor/item_reactor_mox_dual" /> | 20–100 EU/t | 24 HU/s | 10,000 s |
| <ItemLink id="mio_icif:reactor/item_reactor_mox_quad" /> | 60–300 EU/t | 96 HU/s | 10,000 s |
| <ItemLink id="mio_icif:reactor/item_reactor_proton_simple" /> | 30–150 EU/t | 6 HU/s | 40,000 s |
| <ItemLink id="mio_icif:reactor/item_reactor_proton_dual" /> | 120–600 EU/t | 36 HU/s | 40,000 s |
| <ItemLink id="mio_icif:reactor/item_reactor_proton_quad" /> | 360–1,800 EU/t | 144 HU/s | 40,000 s |
| <ItemLink id="mio_icif:reactor/item_reactor_proton_octuple" /> | 720–3,600 EU/t | 288 HU/s | 40,000 s |

- MOX と陽子の燃料棒は炉殻が熱いほど EU が増える。低い値は冷えた炉、高い値は炉殻が上限のとき。
- 流体モードと蒸気原子炉では、炉殻の熱が上限の半分を超えると発熱が 2 倍になる。
- 燃料棒は原子炉が動いている間だけ減る。燃え尽きた棒は、取り出すまでスロットに残る。
- 燃料棒の作り方は[核燃料](nuclear_fuel.md)を参照。

## ヒートベント

「排熱」はベントが毎秒原子炉の外へ捨てる熱。「炉殻から」は毎秒炉殻から吸い込む熱。

| ベント | 排熱 | 炉殻から | 熱容量 |
|---|---|---|---|
| <ItemLink id="mio_icif:reactor/item_reactor_vent" /> | 6 HU/s | - | 1,000 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_vent_core" /> | 5 HU/s | 5 HU/s | 1,000 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_diamond_vent" /> | 12 HU/s | - | 1,000 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_golden_vent" /> | 20 HU/s | 36 HU/s | 1,000 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_iridium_vent" /> | 36 HU/s | - | 4,000 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_iridium_oc_vent" /> | 56 HU/s | 72 HU/s | 4,000 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_vent_spread" /> | 隣の部品ごとに 4 HU/s | - | - |

- 2 種類のオーバークロック型は、捨てるより 16 HU/s 多く吸い込む。四方に<ItemLink id="mio_icif:reactor/item_reactor_vent_spread" />を置かないと溶ける。
- <ItemLink id="mio_icif:reactor/item_reactor_vent_spread" />は熱をためないので、燃料棒は熱を渡さない。コンデンセーターも冷やさない。

## スチームベント

<ItemLink id="mio_icif:generator/block_steam_reactor" />では、スチームベントは熱を蒸気に変える。ほかの原子炉ではふつうのベントとして働く。
よく働くには熱さが要る。100 HU 以下では蒸気が出ず、熱容量いっぱいで表の値になる。

| ベント | 排熱 | 炉殻から | 熱容量 |
|---|---|---|---|
| <ItemLink id="mio_icif:reactor/item_reactor_steam_vent" /> | 12 HU/s | - | 1,100 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_steam_vent_core" /> | 10 HU/s | 10 HU/s | 1,100 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_steam_vent_advanced" /> | 24 HU/s | - | 1,100 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_steam_vent_overclocked" /> | 40 HU/s | 72 HU/s | 1,100 HU |

## 熱交換器

熱交換器は、自分と隣の部品を熱容量に対する割合で比べ、低い方へ熱を動かす。表は毎秒動かせる最大の熱。

| 熱交換器 | 隣の部品ごと | 炉殻と | 熱容量 |
|---|---|---|---|
| <ItemLink id="mio_icif:reactor/item_reactor_heat_switch" /> | 12 HU/s | 4 HU/s | 2,500 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_diamond_heat_switch" /> | 24 HU/s | 8 HU/s | 10,000 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_heat_switch_spread" /> | 36 HU/s | - | 5,000 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_heat_switch_core" /> | - | 72 HU/s | 5,000 HU |

燃料棒の隣に置ききれない数のベントへ熱を配るのに使う。

## 冷却セルとコンデンセーター

| 部品 | 熱容量 | 再び使うには |
|---|---|---|
| <ItemLink id="mio_icif:reactor/item_reactor_collant_simple" /> | 10,000 HU | 隣のベントと熱交換器で冷える |
| <ItemLink id="mio_icif:reactor/item_reactor_collant_triple" /> | 30,000 HU | 同上 |
| <ItemLink id="mio_icif:reactor/item_reactor_coolant_six" /> | 60,000 HU | 同上 |
| <ItemLink id="mio_icif:reactor/item_reactor_condensator" /> | 20,000 HU | レッドストーンとクラフト：1 個で 10,000 HU 回復 |
| <ItemLink id="mio_icif:reactor/item_reactor_condensator_lap" /> | 100,000 HU | レッドストーン（1 個 5,000 HU）かラピスラズリ（1 個 40,000 HU）とクラフト |

- コンデンセーターは熱を吸うだけで、決して出さない。満杯になるとそれ以上吸わず、溶けもしない。
- <ItemLink id="mio_icif:producer/block_redstone_reactor_coolant_injector" />と<ItemLink id="mio_icif:producer/block_lapis_reactor_coolant_injector" />は、運転中の原子炉のコンデンセーターを回復させる。
- <ItemLink id="mio_icif:reactor/item_reactor_heatpack" />は逆の働きをする。炉殻が 1,000 HU 未満の間、熱をためる隣の部品ごとに毎秒 1 HU を加える（1,000 HU まで）。

## プレート

| プレート | 炉殻の上限 | 爆発 |
|---|---|---|
| <ItemLink id="mio_icif:reactor/item_reactor_plate" /> | +1,000 HU | -5 % |
| <ItemLink id="mio_icif:reactor/item_reactor_heat_plate" /> | +2,000 HU | -1 % |
| <ItemLink id="mio_icif:reactor/item_reactor_explosive_plate" /> | +500 HU | -10 % |

プレートの効果は重なる。炉殻が熱いときの火災などの確率も下がる。MOX と陽子の燃料棒の出力は上限に対する割合で決まるので、上限を上げると出力も変わる。

## 中性子反射板

反射板は隣の燃料棒の各セルに、別の燃料棒と同じように 1 パルスを加える。自分は燃料を使わず、熱も出さない。

| 反射板 | 寿命 |
|---|---|
| <ItemLink id="mio_icif:reactor/item_reactor_reflector" /> | 30,000 パルス |
| <ItemLink id="mio_icif:reactor/item_reactor_thick_reflector" /> | 120,000 パルス |
| <ItemLink id="mio_icif:reactor/item_reactor_iridium_reflector" /> | 消耗しない |

隣の燃料棒のセル 1 個ごとに毎秒 1 パルス減る。四連燃料棒 1 本の隣なら<ItemLink id="mio_icif:reactor/item_reactor_reflector" />は 7,500 秒もつ。

## 増殖棒と中性子源

<ItemLink id="mio_icif:reactor/item_reactor_lithium_cell" />と<ItemLink id="mio_icif:reactor/item_reactor_isotope_rod" />もパルスの隣として数えられ、しばらくすると別の物に変わる。<ItemLink id="mio_icif:normal/item_tritium_cell" />と<ItemLink id="mio_icif:normal/item_deuterium_cell" />は、なくなるまで 1 パルスを加える。くわしくは[核燃料](nuclear_fuel.md)を参照。

## 部品 2 つの技術データ

どの部品もツールチップ（Shift を押す）に同じような表が出る。

<SiSpecs id="mio_icif:reactor/item_reactor_uranium_quad" />

<SiSpecs id="mio_icif:reactor/item_reactor_golden_vent" />

## レシピ

<RecipesFor id="mio_icif:reactor/item_reactor_vent" fallbackText="-" />

<RecipesFor id="mio_icif:reactor/item_reactor_heat_switch" fallbackText="-" />

<RecipesFor id="mio_icif:reactor/item_reactor_collant_simple" fallbackText="-" />

<RecipesFor id="mio_icif:reactor/item_reactor_plate" fallbackText="-" />

<RecipesFor id="mio_icif:reactor/item_reactor_reflector" fallbackText="-" />
