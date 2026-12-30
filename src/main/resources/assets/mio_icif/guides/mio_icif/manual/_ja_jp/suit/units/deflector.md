---
navigation:
  title: "量子偏向器"
  icon: mio_icif:module/item_module_deflector
  parent: suit/index.md
  position: 26
item_ids:
  - mio_icif:module/item_module_deflector
  - mio_icif:module/item_module_deflector_mk2
---

# 量子偏向器

<ItemImage id="mio_icif:module/item_module_deflector" scale="3" />

## 機能

防具と体力より先に被弾を受けるシールド。
最後の被弾から 3 秒後に EU を払って回復する。
レベル 2 で力場展開を解放する。

## データ

| 項目 | 値 |
|---|---|
| 部位 | チェストプレート |
| スーツ | 量子 |
| ベイ | 1 |
| 分野 | 防壁 |
| 消費電力 | 常時消費なし |
| 働くとき | 常に |

| 数値 | Mk.I | Mk.II | 共振段 |
|---|---|---|---|
| シールド | 20 点 | 30 点 | 40 点 |
| 回復 | 1 点 4,000 EU | 1 点 3,000 EU | 1 点 2,500 EU |

## カップリング

- **共鳴偏向** （力場共振解体）：シールドが止めたダメージの一部が共振になる。満ちると周囲の敵対生物へ弾ける。
- **位相反撃** （位相変調器）：位相シフト中にすり抜けたダメージが、終わる時に衝撃波になる。

## 注意

- シールドは防具バーの上の 10 個の波の山だ。山 1 つが 10 分の 1 を表す。
- 攻撃はまずシールド、次に量子防具の EU、最後に体力が受ける。
- 回復は毎秒 4 で、EU がなければ止まる。
- シールドは防具無視のダメージを防がない（爆発は防ぐ）。放射線も防がない。

## レシピ

<RecipesFor id="mio_icif:module/item_module_deflector" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_deflector_mk2" fallbackText="-" />
