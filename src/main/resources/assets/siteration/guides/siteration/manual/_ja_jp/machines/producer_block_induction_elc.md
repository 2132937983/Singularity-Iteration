---
navigation:
  title: "誘導炉"
  icon: siteration:producer/block_induction_elc
  parent: machines.md
  position: 31
item_ids:
  - siteration:upgrade/thermal_retention_upgrade
  - siteration:producer/block_induction_elc
---

# 誘導炉

<Row>
  <BlockImage id="siteration:producer/block_induction_elc" scale="3" />
</Row>

## 機能

誘導炉はEUを使い、かまどのレシピで2つのアイテムを同時に製錬する。

**原理：** 誘導コイルがるつぼの中の溶湯を加熱する。加熱電力は最大 64 EU/t で、室温から 1,600 °C まで約 30 秒。溶湯は温度に応じて放熱し、満温では放熱 8 EU/t。温度に達すると、ヒーターは放熱分だけを補う。加熱しないとき、溶湯は時定数約 4 分で冷える。

**製錬速度：** 600 °C で製錬が始まり、温度が高いほど速く、1,600 °C で全速：2つのスロットで 12 tick ごとにそれぞれ1個を製錬し、製錬は別に 15 EU/t を使う。オーバークロックは製錬を速くするが、昇温は速くしない。

## 電力データ

| 項目 | 値 |
|---|---|
| 入力電圧Tier | MV (128 EU) |
| 優先入力（1 tick） | 128 EU/t |
| 蓄電容量 | 10,000 EU |
| 加熱電力 | 最大 64 EU/t |
| 製錬消費 | 15 EU/t |
| 満温時の速度 | 1スロットあたり 12 tick に1個 |
| 製錬開始 / 全速温度 | 600 °C / 1,600 °C |
| 満温時の放熱 | 8 EU/t（保温ユニット付きで 2 EU/t） |

表の処理時間と電力はオーバークロックなしの値。オーバークロックアップグレード 1 個ごとに処理時間は 0.7 倍、電力は 1.6 倍になる。画面と JEI は現在の入力の実際の値を表示する。

## 使用手順

1. MVケーブルを機械に接続する。
2. 製錬するアイテムを2つの入力スロットに入れる。
3. 熱を保つため、機械を動かし続ける。
4. 2つの出力スロットから成果物を取り出す。

## 注意

- レッドストーン信号は機械を熱いまま保ち、処理を止める。

> **警告：** MVを超える過電圧で機械は爆発する。上位の電圧Tierには変圧アップグレードを入れる。


## 保温

画面の「保温」ボタンをオンにすると、製錬するアイテムがないときも溶湯を 1,600 °C まで加熱して保ち、次のアイテムはすぐ最高速度で製錬される。保温中、ヒーターは放熱分だけを補い、満温で約 8 EU/t。
アップグレードスロットに <ItemLink id="siteration:upgrade/thermal_retention_upgrade" /> を入れると、放熱が4分の1になり、保温は約 2 EU/t になる。

## レシピ

<RecipesFor id="siteration:producer/block_induction_elc" fallbackText="-" />
