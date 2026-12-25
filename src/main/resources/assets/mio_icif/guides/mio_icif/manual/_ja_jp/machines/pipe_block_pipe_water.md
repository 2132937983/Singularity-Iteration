---
navigation:
  title: "送水パイプ"
  icon: mio_icif:pipe/block_pipe_water
  parent: heavy.md
  position: 16
item_ids:
  - mio_icif:pipe/block_pipe_water
---

# 送水パイプ

<Row>
  <BlockImage id="mio_icif:pipe/block_pipe_water" scale="3" />
</Row>

## 機能

輸水パイプは接続したパイプと流体容器の間で流体を運ぶ。パイプは一度に一種類の流体だけを保持する。
パイプは隣接するパイプと、流体タンクを持つ隣接ブロックに自動で接続する。

## 技術データ

<SiSpecs id="mio_icif:pipe/block_pipe_water" />

このブロックはEUを使わない。

## 使用手順

1. ラインの始点に抽水パイプか流体を出力する機械を置く。
2. そこから目標のタンクまで輸水パイプを置く。
3. レンチでパイプの枝を右クリックし、その方向を閉じる。
4. 閉じた側からレンチでパイプの中心を右クリックし、方向を再び開く。

## 注意

- パイプは流体を吸い出さない。機械か抽水パイプがパイプに流体を押し込む必要がある。
- パイプを壊すと、中の流体は消える。

## レシピ

<RecipesFor id="mio_icif:pipe/block_pipe_water" fallbackText="-" />
