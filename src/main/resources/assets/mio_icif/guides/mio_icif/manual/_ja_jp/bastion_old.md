---
navigation:
  title: "旧型の基地部材"
  icon: mio_icif:bastion/wall_a
  parent: bastion.md
  position: 19
item_ids:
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
  - mio_icif:bastion/walk_open
  - mio_icif:bastion/walk_turn
  - mio_icif:bastion/corner_base
  - mio_icif:bastion/corner_mid
  - mio_icif:bastion/corner_lit
  - mio_icif:bastion/col_base
  - mio_icif:bastion/col_mid
  - mio_icif:bastion/col_lit
  - mio_icif:bastion/dais
  - mio_icif:bastion/spot
  - mio_icif:bastion/cradle
  - mio_icif:bastion/dock
  - mio_icif:bastion/gear_wall
  - mio_icif:bastion/magazine
  - mio_icif:bastion/door
  - mio_icif:bastion/gate
  - mio_icif:bastion/sky
  - mio_icif:bastion/landing
---

# 旧型の基地部材

以前の基地で使った大きな部材である。クリエイティブタブには出ないが、今も動き、レシピも残る。
新しい基地には[基地ブロック](bastion.md)を使う。石切台で新しいブロックに換える。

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
  <ItemImage id="mio_icif:bastion/walk_open" scale="2" />
  <ItemImage id="mio_icif:bastion/walk_turn" scale="2" />
  <ItemImage id="mio_icif:bastion/parapet" scale="2" />
  <ItemImage id="mio_icif:bastion/dais" scale="2" />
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

## 整備ベイ

<Row>
  <ItemImage id="mio_icif:bastion/cradle" scale="3" />
</Row>

整備ベイには防具一式と手に持つ物二つを掛ける。前に立つと、防具を一つずつ着せてくれる。

<RecipesFor id="mio_icif:bastion/cradle" />

- 防具・武器・道具を持って使う：掛ける。前に掛けてあった物は手元に戻る。
- 素手で使う：着る。もう一度使うと中止し、まだ着ていない部品はベイへ戻る。
- ベイが空のとき素手で使う：着ている装備を戻す。
- 武装庫リモコンで使う：その武装庫の一式を映す。もう一度使うと次の一式、スニークで取り消す。

ベイ自身の装備は着ても脱いでも電力を使わない。武装庫の一式を着るときは、その武装庫の電力を使う。

着ている間も歩ける。6 マスより遠くへ離れると、まだ着ていない部品はベイへ戻る。
遠くからリモコンで呼ぶと、防具は飛んでくる。

48 マス以内に自分の武装庫があれば、つなぐ操作は必要ない。

- 空の整備ベイは、まだ場所のない一式を自動で掛ける。
- 装備を掛けたり、リモコンで取り消したりすると、自動では掛けなくなる。

## ドック

<Row>
  <ItemImage id="mio_icif:bastion/dock" scale="3" />
</Row>

ドックは壁に掛ける整備ベイで、僚機が使う。壁面を指して置く。高い所にも置ける。

<RecipesFor id="mio_icif:bastion/dock" />

使い方は整備ベイと同じで、武装庫の後ろの方の一式を自動で選ぶ。動きを見ると、僚機の居場所が分かる。

- 爪が靴を挟み、背中を支えている：帰っている。
- 爪が開いている：戻る途中である。
- すべて収まっている：外にいるか、ここに掛けるスーツがない。

出るときは先に爪が離れ、前へ踏み出してから上昇する。
戻るときは後ろ向きに入る。整備ベイでも同じように出入りする。

## スーツマガジン

<Row>
  <ItemImage id="mio_icif:bastion/magazine" scale="3" />
</Row>

スーツマガジンは、武装庫の 6 着を一つのドラムに掛けて見せる。自分では何も保管せず、装備は武装庫に残る。

<RecipesFor id="mio_icif:bastion/magazine" />

武装庫から 48 マス以内に置くと、自動でつながる。

- 正面の一着を使う：着る。もう一度使うと中止する。
- ほかの一着を使う：ドラムがそれを正面へ回す。
- 正面が空のとき使う：着ている一着を武装庫へ戻す。

この武装庫の一着を着て近づくと、その一着の場所が正面へ回る。
近くに誰もいないときは、整備が最も必要な一着が正面へ回る。正面では充電と修理が速い。
着るときは武装庫の電力を使う。
格納庫のラックにある一着はそこに残る。正面に来たときだけマガジンに現れる。

## 器械壁

<Row>
  <ItemImage id="mio_icif:bastion/gear_wall" scale="3" />
</Row>

器械壁には武器と道具を置く段が三つある。ほかの壁と同じように一列につながる。近づくとシャッターが開く。

<RecipesFor id="mio_icif:bastion/gear_wall" />

- 素手で段を使う：約 1 秒で手元に届く。
- 武器か道具を持って空の段を使う：そこに置く。
- 武器か道具を持って物のある段を使う：二つを入れ替える。

手に渡るまで、物は壁の中にある。6 マスより遠くへ離れると、元の段へ戻る。
戦闘中は半秒で届く。
出し入れできるのは持ち主だけである。

空いた段は、取り出した物を覚えている。

- 素手でその段を使う：手持ちの中のその物が元の段へ戻る。
- 別の物を置く：その段は前の物を忘れる。

48 マス以内に自分の武装庫があると、器械壁もその世話を受ける。

- 武装庫が壁の中の物を充電し、修理する。電力が足りないときはスーツが先で、四分の一は必ず器械壁に残す。
- スニークしながら素手で段を使う：その物はスーツと一緒に出る。

## 扉とゲート

<Row>
  <ItemImage id="mio_icif:bastion/door" scale="3" />
  <ItemImage id="mio_icif:bastion/gate" scale="3" />
</Row>

小型扉は壁一枚と同じ幅である。主ゲートは壁二枚の幅で、高さも壁二枚分ある。どちらも壁と一列につながる。

<RecipesFor id="mio_icif:bastion/door" />

<RecipesFor id="mio_icif:bastion/gate" />

- 扉に向かって歩く：開き、通ったあとで閉じる。横を通るだけでは開かない。
- 使う：開けたままにする。もう一度使うと自動に戻る。
- レッドストーン信号を送る：開けたままにする。
- 素手でスニークして使う：自分とチームだけに開く。もう一度使うと取り消す。

半分開けば通れる。プレイヤー・僚機・動物が中にいる間は閉じない。

## 開く屋根

<Row>
  <ItemImage id="mio_icif:bastion/sky" scale="3" />
</Row>

天門は幅 4 マス、長さ 12 マスの屋根である。中央の 8 マスが開く。
並べて置くと、中央から両端へ順に開く。

<RecipesFor id="mio_icif:bastion/sky" />

- 使う：開閉する。
- レッドストーン信号を送る：開けたままにする。

開いている間は、雨と日光が入る。

自分や同じチームの人が飛んで近づくと、自動で開き、通ったあとで閉じる。ウィングマンや、呼んだスーツにも開く。

## 昇降機

<Row>
  <ItemImage id="mio_icif:bastion/landing" scale="3" />
</Row>

各階の床に昇降台を一つずつ、縦にそろえて置く。全体で一台の昇降機になり、台は一つだけである。
ギャラリーの横に止まるときは、そこを開口付きギャラリーにする。手すりに開口がある。
開口部の幅は 6 マスである。階の間の空間は空けておく。

<RecipesFor id="mio_icif:bastion/landing" />

- 台の上でジャンプする：一つ上の階へ行く。
- 台の上でスニークする：一つ下の階へ行く。
- 台がない階を使う：台を呼ぶ。
- 台がある階を使う：次の階へ行く。最上階からは最下階へ行く。
- ある階にレッドストーン信号を送る：台がその階へ行く。

各階に蓋があるので、縦穴に落ちない。何かが邪魔をしていると、台は動かない。

## 八角形の広間を作る

マスを数える必要はない。最後の壁は最初の壁につながる。

1. 地面に壁を一枚置く。
2. その端を指して、二枚目の壁を置く。
3. 二枚目の端を指して、角柱を置く。
4. 柱の反対側を指して、壁を置く。
5. 輪が閉じるまで手順 2 から 4 を繰り返す。
6. 上にもう一段壁を置き、最後にリングビームを置く。
