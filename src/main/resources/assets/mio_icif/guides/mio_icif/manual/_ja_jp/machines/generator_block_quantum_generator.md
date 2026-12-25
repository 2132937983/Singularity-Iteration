---
navigation:
  title: "量子発電機"
  icon: mio_icif:generator/block_quantum_generator
  parent: generators.md
  position: 23
item_ids:
  - mio_icif:generator/block_quantum_generator
---

# 量子発電機

<Row>
  <BlockImage id="mio_icif:generator/block_quantum_generator" scale="3" />
</Row>

## 機能

機械は燃料も日光もなしでEUを作り、昼夜、天候、温度の影響を受けない。
機械は2つのソーラールートの合流点である：量子ソーラーパネル（集光ルートの頂点）とアルティメット光子共振ソーラー発電機（光子共振ルートの頂点）から作る。
機械は6つの面のブロックへEUを送る。

## 設定

この節は背景設定であり、機械の数値には影響しない。

量子発電機は真空の零点ゆらぎからエネルギーを取り出す。
- 量子コアは機械内部の空洞に安定した真空状態を保つ。真空中の電磁場は常にゆらいでいる：仮想光子の対が絶えず現れ、ごく短い時間で消滅する。
- 物質生成機の場閉じ込め構造は、仮想光子の対が消滅する前に引き離し、実在の光子にする。
- 2つのソーラーパネルは外部の日光を受けず、空洞内で生まれた光子を受ける：光子共振パネルは光子のエネルギーを直接電荷分離に変え、集光パネルは残りの光子を吸熱体に集めて電力に変える。
- イリジウムの外殻が空洞を遮蔽し、外部の擾乱は真空状態を壊せない。そのため出力は一定で、昼夜、天候、温度の影響を受けない。

## 技術データ

<SiSpecs id="mio_icif:generator/block_quantum_generator" />

## 使用手順

1. 発電機を機械またはケーブルの隣に置く。
2. GUIを開いて出力と電圧Tierを確認する。

## 注意

- GUIは状態だけを表示する。GUIに操作ボタンはない。

## レシピ

<RecipesFor id="mio_icif:generator/block_quantum_generator" fallbackText="-" />
