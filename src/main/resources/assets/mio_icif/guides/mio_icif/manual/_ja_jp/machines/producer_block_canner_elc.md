---
navigation:
  title: "缶詰機"
  icon: mio_icif:producer/block_canner_elc
  parent: machines.md
  position: 15
item_ids:
  - mio_icif:producer/block_canner_elc
  - mio_icif:normal/item_tin_empty_can
  - mio_icif:normal/item_tin_filled_can
---

# 缶詰機

<Row>
  <BlockImage id="mio_icif:producer/block_canner_elc" scale="3" />
</Row>

## 機能

缶詰機はEUを使い、4つのモードで動く。缶詰モードはアイテムを容器に入れる。例として食料を錫缶に入れる。
その他のモードは、セルをタンクに空ける、タンクからセルを満たす、流体と固体を混ぜる。
混合モードは蒸留水とラピスの粉から冷却材を作る。

画面の左は入力タンク、右は出力タンクで、各 8,000 mB。間にある回転台が缶を運び、中央のスロットの缶に詰める。現在のモードで使う管には流れる点が表示される。「モード切替」と「交換」ボタンは画面にあり、「交換」は2つのタンクを入れ替える。「入力タンクを空にする」と「出力タンクを空にする」ボタンは、それぞれ対応するタンク内の流体を廃棄する。各レシピはそのレシピに書かれた処理時間と電力で動く。

食料は、回復する満腹度 1 につき<ItemLink id="mio_icif:normal/item_tin_empty_can" />を 1 個使う。<ItemLink id="mio_icif:normal/item_tin_filled_can" />は満腹度を 2 回復し、空き缶が戻る。

## 技術データ

<SiSpecs id="mio_icif:producer/block_canner_elc" />

表の処理時間と電力はオーバークロックなしの値。オーバークロックアップグレード 1 個ごとに処理時間は 0.7 倍、電力は 1.5 倍になる。画面と JEI は現在の入力の実際の値を表示する。

## 使用手順

1. LVケーブルを機械に接続する。
2. GUIでモードを選ぶ。
3. 容器と素材を入力スロットに入れるか、流体をパイプで入れる。
4. 出力スロットから成果物を取り出す。

## 注意

- レッドストーン信号は機械を止める。レッドストーン信号反転アップグレードはこの動作を逆にする。

> **警告：** LVを超える過電圧で機械は爆発する。上位の電圧Tierには変圧アップグレードを入れる。

## レシピ

<RecipesFor id="mio_icif:producer/block_canner_elc" fallbackText="-" />
