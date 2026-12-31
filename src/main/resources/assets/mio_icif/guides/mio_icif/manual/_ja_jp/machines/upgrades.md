---
navigation:
  title: "機械のアップグレード"
  icon: mio_icif:upgrade/overclocker_upgrade
  parent: machines.md
  position: 2
item_ids:
  - mio_icif:upgrade/overclocker_upgrade
  - mio_icif:upgrade/energy_storage_upgrade
  - mio_icif:upgrade/transformer_upgrade
  - mio_icif:upgrade/redstone_inv_upgrade
  - mio_icif:upgrade/ejector_upgrade
  - mio_icif:upgrade/pulling_upgrade
  - mio_icif:upgrade/fluid_ejector_upgrade
  - mio_icif:upgrade/fluid_pulling_upgrade
  - mio_icif:upgrade/wireless_upgrade
---

# 機械のアップグレード

<Row>
  <ItemImage id="mio_icif:upgrade/overclocker_upgrade" scale="3" />
  <ItemImage id="mio_icif:upgrade/energy_storage_upgrade" scale="3" />
  <ItemImage id="mio_icif:upgrade/transformer_upgrade" scale="3" />
  <ItemImage id="mio_icif:upgrade/redstone_inv_upgrade" scale="3" />
  <ItemImage id="mio_icif:upgrade/ejector_upgrade" scale="3" />
  <ItemImage id="mio_icif:upgrade/pulling_upgrade" scale="3" />
  <ItemImage id="mio_icif:upgrade/fluid_ejector_upgrade" scale="3" />
  <ItemImage id="mio_icif:upgrade/fluid_pulling_upgrade" scale="3" />
  <ItemImage id="mio_icif:upgrade/wireless_upgrade" scale="3" />
</Row>

アップグレードは機械のアップグレードスロットに入れる。スロットは、その機械で使える種類だけを受け取る。
同じ種類は、すべてのスロットとスタックで合計される。

## それぞれの働き

| アップグレード | 1 個ごとの効果 |
|---|---|
| <ItemLink id="mio_icif:upgrade/overclocker_upgrade" /> | 加工時間 × 0.7、消費電力 × 1.5、蓄電 +1,000 EU |
| <ItemLink id="mio_icif:upgrade/energy_storage_upgrade" /> | 蓄電 +10,000 EU |
| <ItemLink id="mio_icif:upgrade/transformer_upgrade" /> | 入力電圧が 1 段階上がる |
| <ItemLink id="mio_icif:upgrade/redstone_inv_upgrade" /> | レッドストーン信号の意味を反転する。1 個で足りる |
| <ItemLink id="mio_icif:upgrade/ejector_upgrade" /> | 製品を隣の容器へ送る |
| <ItemLink id="mio_icif:upgrade/pulling_upgrade" /> | 隣の容器からアイテムを取る |
| <ItemLink id="mio_icif:upgrade/fluid_ejector_upgrade" /> | 隣のタンクやパイプへ流体を送る |
| <ItemLink id="mio_icif:upgrade/fluid_pulling_upgrade" /> | 隣のタンクから流体を取る |
| <ItemLink id="mio_icif:upgrade/wireless_upgrade" /> | TESU の無線フィールドの中で、毎 tick 機械を満充電にする。1 個で足りる |

誘導炉には<ItemLink id="mio_icif:upgrade/thermal_retention_upgrade" />も入る。<ItemLink id="mio_icif:producer/block_induction_elc" />のページを参照。

## オーバークロッカーを重ねる

オーバークロッカーは掛け算で効く。1 個ごとに速くなるが、1 回の加工に使う電力は 5 % 増える。

| 個数 | 加工時間 | EU/t | 1 回の EU |
|---|---|---|---|
| 1 | 70 % | × 1.5 | × 1.05 |
| 2 | 49 % | × 2.25 | × 1.10 |
| 4 | 24 % | × 5.06 | × 1.22 |
| 8 | 5.8 % | × 25.6 | × 1.48 |

1 tick あたりの電力が増えると、高い電圧が要ることがある。変圧器アップグレードを足し、合うケーブルを使う。
オーバークロックのスライダーと、1 tick より短い加工については[機械](../machines.md)を参照。

機械の画面を開き、オーバークロッカーを持ってアップグレードスロットを指すか、インベントリのオーバークロッカーを指すと、1 回の時間、生産、電力、消費が「今」と「入れた後」で表示される。電力網が足りるかどうかも分かる。供給がネックなら、オーバークロッカーを増やしても効果はない。先に発電を増やす。

## エジェクターと吸入アップグレード

アップグレードスロット 1 つが 1 回に動かすアイテム数。1 行目は<ItemLink id="mio_icif:producer/block_powder_elc" />、<ItemLink id="mio_icif:producer/block_furnace_elc" />、<ItemLink id="mio_icif:producer/block_extractor_elc" />、<ItemLink id="mio_icif:producer/block_compressor_elc" />の場合。

| 機械 | 1 個 | 2 個 | 3 個 | 4 個以上 |
|---|---|---|---|---|
| 基本の 4 機械 | 1 | 4 | 16 | 64 |
| ほかの機械 | 1 | 2 | 3 | アップグレードの数 |

面ごと、1 tick ごとの流体：

| スロットの流体アップグレード | 1 個 | 2 個 | 3 個 | 4 個 | 5 個以上 |
|---|---|---|---|---|---|
| mB | 50 | 200 | 800 | 3,200 | 12,800 |

- レッドストーン信号で機械が止まっていても、これらは働く。
- どの容器が先かは[機械](../machines.md)を参照。

## 方向を決める

1. エジェクターか吸入のアップグレードを持ち、どれかのブロックの面を右クリックする。その方向（上・下・北・南・西・東）が記録され、ツールチップに出る。
2. 同じ方向をもう一度右クリックすると「全方向」に戻る。
3. アップグレードを機械に入れる。別の方向のものは別のスロットに入れる。

新しいアップグレードは全方向に働く。方向の違うものは重ねられない。

## 変圧器アップグレードを取り出す

> **警告：** 変圧器アップグレードを抜いた機械に高い電圧が来ていると、機械は爆発する。

1. 先にケーブルを外すか、電圧を下げる。
2. 安全キー（初期設定は右 Alt。操作設定で変えられる）を押しながらアップグレードをクリックする。

キーを押さないとスロットはアップグレードを離さず、理由が表示される。

## 無線アップグレード

- 機械は<ItemLink id="mio_icif:wiring/block_tesu_wireless_port" />か、リンク済みの<ItemLink id="mio_icif:wiring/block_tesu_relay" />のフィールドの中に置く。
- 電圧は関係ない。この充電で機械が爆発することはない。
- 変圧器アップグレードかエネルギーストレージアップグレードが入る機械に入る。

## レシピ

<RecipesFor id="mio_icif:upgrade/overclocker_upgrade" fallbackText="-" />

<RecipesFor id="mio_icif:upgrade/energy_storage_upgrade" fallbackText="-" />

<RecipesFor id="mio_icif:upgrade/transformer_upgrade" fallbackText="-" />

<RecipesFor id="mio_icif:upgrade/redstone_inv_upgrade" fallbackText="-" />

<RecipesFor id="mio_icif:upgrade/ejector_upgrade" fallbackText="-" />

<RecipesFor id="mio_icif:upgrade/pulling_upgrade" fallbackText="-" />

<RecipesFor id="mio_icif:upgrade/fluid_ejector_upgrade" fallbackText="-" />

<RecipesFor id="mio_icif:upgrade/fluid_pulling_upgrade" fallbackText="-" />

<RecipesFor id="mio_icif:upgrade/wireless_upgrade" fallbackText="-" />
