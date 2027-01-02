---
navigation:
  title: "要塞部材"
  icon: mio_icif:bastion/wall_a
  parent: index.md
  position: 18
item_ids:
  - mio_icif:bastion/hull_light
  - mio_icif:bastion/hull_dark
  - mio_icif:bastion/deck_light
  - mio_icif:bastion/deck_dark
  - mio_icif:bastion/wall_a
  - mio_icif:bastion/wall_b
  - mio_icif:bastion/wall_c
  - mio_icif:bastion/wall_g
  - mio_icif:bastion/wall_r0
  - mio_icif:bastion/cells
  - mio_icif:bastion/window
  - mio_icif:bastion/parapet
  - mio_icif:bastion/beam
  - mio_icif:bastion/beam_lit
  - mio_icif:bastion/walk
  - mio_icif:bastion/walk_lit
  - mio_icif:bastion/walk_turn
  - mio_icif:bastion/corner_base
  - mio_icif:bastion/corner_mid
  - mio_icif:bastion/corner_lit
  - mio_icif:bastion/col_base
  - mio_icif:bastion/col_mid
  - mio_icif:bastion/col_lit
  - mio_icif:bastion/spot
---

# 要塞部材

機械のまわりに広間、縦穴、ギャラリーを作る部材である。
部材は建築専用で、EU を使わず、何も保管しない。

## 普通のブロック

<Row>
  <ItemImage id="mio_icif:bastion/hull_light" scale="2" />
  <ItemImage id="mio_icif:bastion/hull_dark" scale="2" />
  <ItemImage id="mio_icif:bastion/deck_light" scale="2" />
  <ItemImage id="mio_icif:bastion/deck_dark" scale="2" />
</Row>

普通のブロックの模様は 4 ブロックで一組になり、隣へ続く。

## モジュール

<Row>
  <ItemImage id="mio_icif:bastion/wall_a" scale="2" />
  <ItemImage id="mio_icif:bastion/wall_b" scale="2" />
  <ItemImage id="mio_icif:bastion/wall_c" scale="2" />
  <ItemImage id="mio_icif:bastion/wall_g" scale="2" />
  <ItemImage id="mio_icif:bastion/wall_r0" scale="2" />
  <ItemImage id="mio_icif:bastion/cells" scale="2" />
  <ItemImage id="mio_icif:bastion/window" scale="2" />
</Row>

<Row>
  <ItemImage id="mio_icif:bastion/corner_base" scale="2" />
  <ItemImage id="mio_icif:bastion/corner_mid" scale="2" />
  <ItemImage id="mio_icif:bastion/corner_lit" scale="2" />
  <ItemImage id="mio_icif:bastion/beam" scale="2" />
  <ItemImage id="mio_icif:bastion/beam_lit" scale="2" />
</Row>

<Row>
  <ItemImage id="mio_icif:bastion/walk" scale="2" />
  <ItemImage id="mio_icif:bastion/walk_lit" scale="2" />
  <ItemImage id="mio_icif:bastion/walk_turn" scale="2" />
  <ItemImage id="mio_icif:bastion/parapet" scale="2" />
  <ItemImage id="mio_icif:bastion/spot" scale="2" />
</Row>

モジュールは多くのマスを占めるが、アイテムは一つである。
1 回のクリックで置き、1 回の破壊で回収する。

## 入手方法

覚えるレシピは二つである。残りは石切台で交換する。

1. 鉄板と石から要塞外殻板を作る。
2. 外殻板から整備壁パネルを作る。
3. 普通のブロックを石切台に入れ、別の普通のブロックに換える。
4. モジュールを石切台に入れ、別のモジュールに換える。

<RecipesFor id="mio_icif:bastion/hull_light" />

<RecipesFor id="mio_icif:bastion/wall_a" />

## 置き方

クリックする前に、輪郭線が位置を示す。白は置ける、赤は何かが邪魔をしている。

- 地面に置くと、正面があなたを向く。
- 普通の壁に当てると、その壁に背を向ける。
- 壁の端を指して壁を置くと、まっすぐ続く。
- 壁の端を指して角柱を置くと、45 度の角になる。スニーク中は曲がらない。
- 壁の上を指すと、下のモジュールとそろう。
- 壁の正面を指してギャラリーを置くと、指した高さで壁に沿う。

## 八角形の広間を作る

マスを数える必要はない。最後の壁は最初の壁につながる。

1. 地面に壁を一枚置く。
2. その端を指して、二枚目の壁を置く。
3. 二枚目の端を指して、角柱を置く。
4. 柱の反対側を指して、壁を置く。
5. 輪が閉じるまで手順 2 から 4 を繰り返す。
6. 上にもう一段壁を置き、最後にリングビームを置く。

## 光

灯付きモジュールは周囲のモジュールを照らす。壁を見ると灯の位置が分かる。
光は壁の正面だけから出入りし、反対側へ漏れない。
