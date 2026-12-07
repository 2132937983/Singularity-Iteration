---
navigation:
  title: "武装庫ハンガー"
  icon: siteration:producer/block_armory_hangar
  parent: machines.md
  position: 9
item_ids:
  - siteration:producer/block_armory_hangar
  - siteration:producer/block_armory_hangar_deck
  - siteration:producer/block_armory_hangar_post
---

# 武装庫ハンガー

<GameScene zoom="4" interactive={true}>
  <SiStructure id="siteration:armory_hangar" />
</GameScene>

<SiStructureInfo id="siteration:armory_hangar" />

## 機能

武装庫ハンガーは武装庫のそばに建てる 3 × 3 × 3 のマルチブロック：発進台を囲んで 6 つのラックが立ち、武装庫のスーツがそれぞれ自分のラックに掛かる。ラックのスーツは整備・充電が 8 倍速く、召喚時は自分のラックから発進し、僚機は発進台から出撃して発進台に帰ってくる。ハンガー自体は何も保管しない：スーツは武装庫にあり、ハンガーはそれを見せ、発進する場所を与えるだけ。

## 電力データ

ハンガー自体は電力を使わない：整備と発進の電力は武装庫が払う。ラックのスーツは 1 tick に武装庫の整備予算（入力の 4 倍）の最大 8 倍を武装庫のバッファから使える。

## 建造手順

1. 武装庫ハンガー発進台を置く。正面がこちらを向き、ラックはその後ろと両側に立つ。
2. 発進台の周り 8 マス（同じ高さ）に武装庫ハンガー甲板を置く。
3. 四隅の甲板の上に武装庫ハンガー支柱を 2 段ずつ積む。
4. 発進台の上の十字（各辺の中央、高さ 2）は空けておく：ラックがそこに立つ。松明やカーペットはふさがないが、完全なブロックはふさぐ。
5. 武装庫にリンクした武装庫リモコンで発進台を右クリック：武装庫が同じディメンションの 16 ブロック以内にあり、自分が使えるならリンクする。

素手で発進台を右クリックすると状態がわかる：不足部品とふさがった場所、リンクなし、またはラックに掛かっているスーツの数。

## 注意

- 武装庫 1 つにハンガー 1 つ：別のハンガーをリンクすると前のものは 1 秒以内に解除される。スニークしてリモコンを発進台に使えば解除でき、発進台を壊しても解除される。
- 展示ポッドにあるスーツはポッドに残る：ポッドから発進し、加速はない。ほかのスーツは空のものも含めてラックに掛かる。
- ラックのランプ：シアンは収納中、緑は整備・充電中、琥珀は僚機として出撃中、暗いのは空きラック。
- ラックには本物の装備が 0.55 倍の大きさでワールドの明るさのまま掛かる。召喚するとパーツがそのラックから飛び立つ。
- 僚機は出撃時に発進台のアイリスを開き、帰還時は発進台に降りて格納される。

## レシピ

<RecipesFor id="siteration:producer/block_armory_hangar" fallbackText="-" />
<RecipesFor id="siteration:producer/block_armory_hangar_deck" fallbackText="-" />
<RecipesFor id="siteration:producer/block_armory_hangar_post" fallbackText="-" />
