---
navigation:
  title: "作物管理機"
  icon: mio_icif:producer/block_matron_elc
  parent: machines.md
  position: 19
item_ids:
  - mio_icif:producer/block_matron_elc
---

# 作物管理機

<Row>
  <BlockImage id="mio_icif:producer/block_matron_elc" scale="3" />
</Row>

## 機能

作物管理機は周囲9×3×9の範囲のクロップスティックを世話する。
機械は各クロップスティックに肥料、水、除草剤を与える。

## 技術データ

<SiSpecs id="mio_icif:producer/block_matron_elc" />

## 使用手順

1. 機械を畑の中央に置く。
2. LVケーブルを機械に接続する。
3. 肥料を肥料スロットに入れる。
4. 作物管理用除草剤を除草剤スロットに入れる。
5. 水セルかパイプで水を供給する。

## 注意

- レッドストーン信号は機械を止める。レッドストーン信号反転アップグレードはこの動作を逆にする。
- 水・除草剤・肥料はどの面からでも入れられる：アイテムパイプやホッパーも流体パイプも全面で使える。
- 水スロットは水の入った容器をすべて受け付ける（バケツ、セル、一部だけ入ったセル、他 MOD の容器）。除草剤スロットは作物管理用除草剤と、除草剤の入った容器（除草剤入りバケツやセル）を受け付ける。
- 空のバケツやセルは水スロットの下の出力スロットへ出る。取り出すか、アイテムパイプで抜き取る。
- 流体搬入アップグレードは隣から水と除草剤を別々に求めるので、両方を持つタンクから両方のタンクに入る。

> **警告：** LVを超える過電圧で機械は爆発する。上位の電圧Tierには変圧アップグレードを入れる。

## レシピ

<RecipesFor id="mio_icif:producer/block_matron_elc" fallbackText="-" />
