---
navigation:
  title: "半流体発電機"
  icon: mio_icif:generator/block_semifluid_generator
  parent: generators.md
  position: 27
item_ids:
  - mio_icif:generator/block_semifluid_generator
---

# 半流体発電機

<Row>
  <BlockImage id="mio_icif:generator/block_semifluid_generator" scale="3" />
</Row>

## 機能

機械は半流体燃料を燃やしてEUを作る。
機械はバイオガス、バイオマス、原油、軽油を受け入れる。
燃料ごとにEU出力が異なる。
機械は電力網に追従するエンジンだ：取られた分だけ発電し、蓄電が 90% 未満なら少し多めに補う。蓄電が満杯（98%）で停止し、60% 未満で再始動するので、満杯の間は燃料を使わない。
1 EU あたりの燃料は負荷 80% 付近で最も少なく、全負荷より 8% 少ない。低負荷でも全負荷より増えない。冷却水が約 80 °C になると同じ燃料から 10% 多くの EU を作る。冷えたエンジンは定格値で動く。
画面は機関室の監視盤：気筒ごとの排気温度、回転計、冷却水、燃料タンク、負荷と排気温度の記録。

## 技術データ

<SiSpecs id="mio_icif:generator/block_semifluid_generator" />

| 項目 | 値 |
|---|---|
| 燃料：バイオガス | 0.5 mB/t → 24 EU/t (48 EU/mB) |
| 燃料：バイオマス | 1 mB/t → 12 EU/t (12 EU/mB) |
| 燃料：原油 | 0.5 mB/t → 12 EU/t (24 EU/mB) |
| 燃料：ディーゼル燃料 | 0.25 mB/t → 48 EU/t (192 EU/mB) |

発電倍率（設定 GeneratorOutput）が 1.0 以外のとき、EU の値が変わる。燃料消費は変わらない。

## 使用手順

1. LVケーブルを発電機に接続する。
2. 燃料バケツまたは燃料セルを入力スロットに入れる。
3. 出力スロットから空の容器を取り出す。
4. 充電するバッテリーをバッテリースロットに入れる。

## レシピ

<RecipesFor id="mio_icif:generator/block_semifluid_generator" fallbackText="-" />
