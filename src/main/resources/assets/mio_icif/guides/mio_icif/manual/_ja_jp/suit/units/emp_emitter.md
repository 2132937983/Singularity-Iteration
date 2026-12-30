---
navigation:
  title: "電子戦アレイ"
  icon: mio_icif:module/item_module_emp_emitter
  parent: suit/index.md
  position: 31
item_ids:
  - mio_icif:module/item_module_emp_emitter
  - mio_icif:module/item_module_emp_emitter_mk2
  - mio_icif:module/item_module_jammer
  - mio_icif:module/item_module_jammer_mk2
---

# 電子戦アレイ

<ItemImage id="mio_icif:module/item_module_emp_emitter" scale="3" />

## 機能

常時妨害：範囲外の敵対生物はあなたを見失い、誘導兵器はロックできない（ボスと 5 秒以内に攻撃した相手を除く）。
パルスは敵弾を消し、クリーパーの起爆を止め、機械を気絶させる。

## データ

| 項目 | 値 |
|---|---|
| 部位 | ヘルメット / チェストプレート |
| スーツ | ナノ、または生体ナノインナーライニング付きの量子部位 |
| ベイ | 2 |
| 分野 | 潜影 |
| 消費電力 | 4 EU/t |
| 働くとき | 近くに敵対生物か爆発物があるとき |

| 数値 | Mk.I | Mk.II | 共振段 |
|---|---|---|---|
| パルス半径 | 6 ブロック | 8 ブロック | 10 ブロック |
| 気絶 | 3 秒 | 4.5 秒 | 6 秒 |
| 妨害の始点 | 12 ブロック | 8 ブロック | 6 ブロック |

アクション **電磁パルス**：熱 55、クールダウン 10 秒。

## カップリング

- **ノイズ指紋** （ナノ偵察雲）：偵察雲が映した生物には、EMP が半径の 1.5 倍まで届く。

## 注意

- パルスは自分・僚機・味方の弾を消さない。僚機・ペット・プレイヤーが作ったゴーレムは気絶しない。
- ゴーレム・ブレイズ・ヴェックス・ガーディアン・シュルカー・ブリーズを気絶させ、あなたへのロックを 3 秒切る。
- PvP がオンなら、他のプレイヤーは迷彩を失い、誘導が 3 秒止まる。味方は除く。

## 見え方

- 近くに敵対生物がいると、地面の途切れたマゼンタの輪が妨害距離を示す。自分にだけ見える。

## 以前のユニット

このユニットは <ItemLink id="mio_icif:module/item_module_jammer" /> の機能をすべて持つ。
古いアイテムはそのまま取り付けでき、このユニットになる。単体でクラフトすると新しいアイテムになる。

## レシピ

<RecipesFor id="mio_icif:module/item_module_emp_emitter" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_emp_emitter_mk2" fallbackText="-" />
