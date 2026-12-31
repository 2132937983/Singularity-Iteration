---
navigation:
  title: "誘導炉"
  icon: mio_icif:producer/block_induction_elc
  parent: machines.md
  position: 31
item_ids:
  - mio_icif:upgrade/thermal_retention_upgrade
  - mio_icif:producer/block_induction_elc
---

# 誘導炉

<Row>
  <BlockImage id="mio_icif:producer/block_induction_elc" scale="3" />
</Row>

## 機能

誘導炉はEUを使い、かまどのレシピで2つのアイテムを同時に製錬する。

**原理：** 誘導コイルがるつぼの中の溶湯を加熱する。加熱電力は最大 96 EU/t で、室温から 1,600 °C まで約 20 秒。溶湯は温度に応じて放熱し、満温では放熱 6 EU/t。温度に達すると、ヒーターは放熱分だけを補う。加熱しないとき、溶湯は時定数約 5 分で冷える。

**製錬速度：** アイテムを入れるとすぐ製錬が始まる。冷えた炉は全速の 40% で、温度が高いほど速く、1,600 °C で全速：2つのスロットで 10 tick ごとにそれぞれ1個を製錬する。製錬は全速で別に 15 EU/t を使い、遅いときは比例して少ない。オーバークロックは製錬を速くするが、昇温は速くしない。

## 技術データ

<SiSpecs id="mio_icif:producer/block_induction_elc" />

| 項目 | 値 |
|---|---|
| 満温時の速度 | 1スロットあたり 10 tick に1個 |
| 満温時の放熱 | 6 EU/t（保温ユニット付きで 1.5 EU/t） |

表の処理時間と電力はオーバークロックなしの値。オーバークロックアップグレード 1 個ごとに処理時間は 0.7 倍、電力は 1.5 倍になる。画面と JEI は現在の入力の実際の値を表示する。

## 使用手順

1. MVケーブルを機械に接続する。
2. 製錬するアイテムを2つの入力スロットに入れる。
3. 熱を保つため、機械を動かし続ける。
4. 2つの出力スロットから成果物を取り出す。

## 注意

- レッドストーン信号は機械を熱いまま保ち、処理を止める。

> **警告：** MVを超える過電圧で機械は爆発する。上位の電圧Tierには変圧アップグレードを入れる。

## 保温

画面の「保温」ボタンをオンにすると、製錬するアイテムがないときも溶湯を 1,600 °C まで加熱して保ち、次のアイテムはすぐ最高速度で製錬される。保温中、ヒーターは放熱分だけを補い、満温で約 6 EU/t。
アップグレードスロットに <ItemLink id="mio_icif:upgrade/thermal_retention_upgrade" /> を入れると、放熱が4分の1になり、保温は約 1.5 EU/t になる。

## レシピ

<RecipesFor id="mio_icif:producer/block_induction_elc" fallbackText="-" />
