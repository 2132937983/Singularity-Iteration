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

量子発電機のエネルギーは、真空が一段下がることから来る。
- 何もない空間にも少しのエネルギーが残る。これが零点エネルギーだ。真空の最も低い準位なので、どの機械もこれを取り出せない。
- 今の真空がすべての準位の中で最も低いかどうかは、物理学でもまだ分からない。もっと低い準位があるかもしれない。これは現実の未解決問題だ。
- 量子コアはコヒーレント拘束で真空のごく一部を集め、一段低い準位へ下げる。二つの準位の差が光になる。
- 2つのソーラーパネルは日光ではなく、この光を受ける：光子共振パネルは光を直接電荷に変え、集光パネルは残りの光を吸熱体に集める。
- 代価は作るときに一度だけ払う：最上位のソーラーパネル 2 枚、物質生成機、量子コア、イリジウム。コアの大きさが決まっているので、出力も一定だ。
- イリジウムの外殻がコアを閉じる。昼夜、天候、温度は出力を変えない。

## 技術データ

<SiSpecs id="mio_icif:generator/block_quantum_generator" />

## 使用手順

1. 発電機を機械またはケーブルの隣に置く。
2. GUIを開いて出力と電圧Tierを確認する。

## 注意

- GUIは状態だけを表示する。GUIに操作ボタンはない。

## レシピ

<RecipesFor id="mio_icif:generator/block_quantum_generator" fallbackText="-" />
