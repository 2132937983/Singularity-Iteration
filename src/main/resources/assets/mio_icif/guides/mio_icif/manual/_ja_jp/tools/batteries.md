---
navigation:
  title: "バッテリーとエネルギーパック"
  icon: mio_icif:normal/item_bat_lev0
  parent: tools.md
  position: 9
item_ids:
  - mio_icif:normal/item_bat_lev0
  - mio_icif:normal/item_lithium_battery
  - mio_icif:normal/item_advbat_lev0
  - mio_icif:normal/item_adv_lithium_battery
  - mio_icif:normal/item_crystal_lev0
  - mio_icif:normal/item_lapotron_crystal_lev0
  - mio_icif:normal/item_super_lapotron_crystal
  - mio_icif:normal/item_chargebat_lev0
  - mio_icif:normal/item_advchargebat_lev0
  - mio_icif:normal/item_crystal_chargebat_lev0
  - mio_icif:normal/item_lamacrystal_chargebat_lev0
  - mio_icif:normal/item_charging_super_lapotron_crystal
  - mio_icif:normal/item_thorium_battery
  - mio_icif:armor/item_armor_batpack
  - mio_icif:armor/item_armor_advbatpack
  - mio_icif:armor/item_armor_energypack
  - mio_icif:armor/item_armor_lappack
  - mio_icif:resource/item_energium_dust
---

# バッテリーとエネルギーパック

<Row>
  <ItemImage id="mio_icif:normal/item_bat_lev0" scale="3" />
  <ItemImage id="mio_icif:normal/item_crystal_lev0" scale="3" />
  <ItemImage id="mio_icif:normal/item_lapotron_crystal_lev0" scale="3" />
  <ItemImage id="mio_icif:normal/item_lamacrystal_chargebat_lev0" scale="3" />
  <ItemImage id="mio_icif:armor/item_armor_lappack" scale="3" />
</Row>

バッテリーは EU を別の場所へ運ぶ。エネルギーパックは胸に着けるバッテリー。

## 容量と転送速度

転送速度は 1 tick に出し入れできる最大の EU。「スタック」は空のものが 1 スロットに何個入るか。

| バッテリー | 容量 | 転送速度 | スタック |
|---|---|---|---|
| <ItemLink id="mio_icif:normal/item_bat_lev0" /> | 10,000 EU | 100 EU/t | 16 |
| <ItemLink id="mio_icif:normal/item_lithium_battery" /> | 50,000 EU | 128 EU/t | 16 |
| <ItemLink id="mio_icif:normal/item_advbat_lev0" /> | 100,000 EU | 256 EU/t | 16 |
| <ItemLink id="mio_icif:normal/item_adv_lithium_battery" /> | 200,000 EU | 128 EU/t | 16 |
| <ItemLink id="mio_icif:normal/item_crystal_lev0" /> | 1,000,000 EU | 2,048 EU/t | 16 |
| <ItemLink id="mio_icif:normal/item_lapotron_crystal_lev0" /> | 10,000,000 EU | 8,192 EU/t | 16 |
| <ItemLink id="mio_icif:normal/item_super_lapotron_crystal" /> | 100,000,000 EU | 8,192 EU/t | 16 |
| <ItemLink id="mio_icif:normal/item_chargebat_lev0" /> | 40,000 EU | 128 EU/t | 1 |
| <ItemLink id="mio_icif:normal/item_advchargebat_lev0" /> | 400,000 EU | 1,024 EU/t | 1 |
| <ItemLink id="mio_icif:normal/item_crystal_chargebat_lev0" /> | 4,000,000 EU | 8,192 EU/t | 1 |
| <ItemLink id="mio_icif:normal/item_lamacrystal_chargebat_lev0" /> | 40,000,000 EU | 32,768 EU/t | 1 |
| <ItemLink id="mio_icif:normal/item_charging_super_lapotron_crystal" /> | 400,000,000 EU | 8,192 EU/t | 1 |
| <ItemLink id="mio_icif:normal/item_thorium_battery" /> | 2,147,483,647 EU | 9 EU/t | 1 |

- 重ねられるのは空のものだけ。充電されたものは 1 個で 1 スロットを使い、2 個以上重なったままでは充電できない。
- <ItemLink id="mio_icif:normal/item_thorium_battery" />は、プレイヤーが持っている間、自分で 9 EU/t ずつ充電する。

## バッテリーを充電する

- 蓄電ブロックの上のスロット。例：<ItemLink id="mio_icif:wiring/block_bat_box" />。
- 充電台。例：<ItemLink id="mio_icif:wiring/block_batbox_charger" />。上に立つだけでよい。
- 発電機のバッテリースロット。

## バッテリーを使う

- 機械のバッテリースロットに入れる。機械は必要な EU を取り出す。
- 蓄電ブロックの下のスロットに入れると、中の EU がブロックへ移る。
- バッテリーを 1 個だけ持って右クリックすると、**自動充電**が入る。バッテリーが光り、持っている、または着けている電動の道具と防具（アクセサリー枠も）を充電する。もう一度右クリックで切れる。
- 自動充電は、ほかのバッテリーやエネルギーパックには充電しない。

## エネルギーパック

| パック | 容量 | 転送速度 |
|---|---|---|
| <ItemLink id="mio_icif:armor/item_armor_batpack" /> | 60,000 EU | 100 EU/t |
| <ItemLink id="mio_icif:armor/item_armor_advbatpack" /> | 600,000 EU | 1,000 EU/t |
| <ItemLink id="mio_icif:armor/item_armor_energypack" /> | 2,000,000 EU | 1,000 EU/t |
| <ItemLink id="mio_icif:armor/item_armor_lappack" /> | 20,000,000 EU | 2,500 EU/t |

- 胸に着ける。手に持った電動の道具は、使う前に毎回パックから補充される。
- この補充に速度の制限はない。表の速度は、パックの充電と自動充電のもの。
- パックを手に持ち、スニーク + 右クリックで自動充電を切り替える。
- どのパックも防具 8、防具強度 2。攻撃を受けても EU は減らない。

## レシピ

<ItemLink id="mio_icif:producer/block_compressor_elc" />は<ItemLink id="mio_icif:resource/item_energium_dust" /> 9 個を<ItemLink id="mio_icif:normal/item_crystal_lev0" />に圧縮する。

<RecipesFor id="mio_icif:normal/item_bat_lev0" fallbackText="-" />

<RecipesFor id="mio_icif:normal/item_lithium_battery" fallbackText="-" />

<RecipesFor id="mio_icif:normal/item_advbat_lev0" fallbackText="-" />

<RecipesFor id="mio_icif:normal/item_adv_lithium_battery" fallbackText="-" />

<RecipesFor id="mio_icif:normal/item_lapotron_crystal_lev0" fallbackText="-" />

<RecipesFor id="mio_icif:normal/item_chargebat_lev0" fallbackText="-" />

<RecipesFor id="mio_icif:normal/item_advchargebat_lev0" fallbackText="-" />

<RecipesFor id="mio_icif:normal/item_crystal_chargebat_lev0" fallbackText="-" />

<RecipesFor id="mio_icif:normal/item_lamacrystal_chargebat_lev0" fallbackText="-" />

<RecipesFor id="mio_icif:armor/item_armor_batpack" fallbackText="-" />

<RecipesFor id="mio_icif:armor/item_armor_advbatpack" fallbackText="-" />

<RecipesFor id="mio_icif:armor/item_armor_energypack" fallbackText="-" />

<RecipesFor id="mio_icif:armor/item_armor_lappack" fallbackText="-" />
