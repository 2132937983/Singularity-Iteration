---
navigation:
  title: "金属成型機"
  icon: mio_icif:producer/block_metal_former
  parent: machines.md
  position: 43
item_ids:
  - mio_icif:producer/block_metal_former
---

# 金属成型機

<Row>
  <BlockImage id="mio_icif:producer/block_metal_former" scale="3" />
</Row>

## 機能

金属成形機はEUを使い、3つのモードで金属を成形する。ブロックの窓には現在のモードの工具が見える。
圧延モードは板とケースを作る。切断モードは板からケーブルを作る。押出モードはケーブル、シャフト、缶を作る。

各レシピはそのレシピに書かれた処理時間で動き（例：鉄板を巻いて鉄ケーシングにするのは 180 tick）、電力はレシピに書かれた値で、書かれていなければ 10 EU/t。画面には現在のモードに合わせて圧延、切断、押出の図が描かれる。モードボタンは画面にある。

## 技術データ

<SiSpecs id="mio_icif:producer/block_metal_former" />

表の処理時間と電力はオーバークロックなしの値。オーバークロックアップグレード 1 個ごとに処理時間は 0.7 倍、電力は 1.5 倍になる。画面と JEI は現在の入力の実際の値を表示する。

## 使用手順

1. LVケーブルを機械に接続する。
2. GUIのモードボタンをクリックし、圧延、切断、押出を選ぶ。
3. インゴットか板を入力スロットに入れる。
4. 出力スロットから成果物を取り出す。

## 注意

- レッドストーン信号は機械を止める。レッドストーン信号反転アップグレードはこの動作を逆にする。

> **警告：** LVを超える過電圧で機械は爆発する。上位の電圧Tierには変圧アップグレードを入れる。

## レシピ

<RecipesFor id="mio_icif:producer/block_metal_former" fallbackText="-" />
