---
navigation:
  title: "ローター"
  icon: mio_icif:rotors/item_iron_rotor
  parent: generators.md
  position: 41
item_ids:
  - mio_icif:rotors/item_wood_rotor
  - mio_icif:rotors/item_iron_rotor
  - mio_icif:rotors/item_bronze_rotor
  - mio_icif:rotors/item_adviron_rotor
  - mio_icif:rotors/item_titanium_iron_alloy_rotor
  - mio_icif:rotors/item_carbon_rotor
  - mio_icif:rotors/item_super_iridium_alloy_rotor
  - mio_icif:resource/item_wood_rotor_blade
  - mio_icif:resource/item_iron_rotor_blade
  - mio_icif:resource/item_bronze_rotor_blade
  - mio_icif:resource/item_adviron_rotor_blade
  - mio_icif:resource/item_carbon_rotorblade
  - mio_icif:resource/item_titanium_iron_alloy_rotor_blade
  - mio_icif:resource/item_super_iridium_alloy_rotor_blade
  - mio_icif:resource/item_iron_shaft
  - mio_icif:resource/item_bronze_shaft
  - mio_icif:resource/item_adviron_shaft
  - mio_icif:resource/item_titanium_shaft
---

# ローター

<Row>
  <ItemImage id="mio_icif:rotors/item_wood_rotor" scale="3" />
  <ItemImage id="mio_icif:rotors/item_iron_rotor" scale="3" />
  <ItemImage id="mio_icif:rotors/item_bronze_rotor" scale="3" />
  <ItemImage id="mio_icif:rotors/item_adviron_rotor" scale="3" />
  <ItemImage id="mio_icif:rotors/item_titanium_iron_alloy_rotor" scale="3" />
  <ItemImage id="mio_icif:rotors/item_carbon_rotor" scale="3" />
  <ItemImage id="mio_icif:rotors/item_super_iridium_alloy_rotor" scale="3" />
</Row>

ローターは風や水の流れを運動エネルギー（KU）に変える。<ItemLink id="mio_icif:kugenerator/block_wind_kinetic_generator" />か<ItemLink id="mio_icif:kugenerator/block_water_kinetic_generator" />のローター用スロットに入れる。機械の後ろの<ItemLink id="mio_icif:generator/block_kinetic_generator" />が KU から EU を作る。

## ローターを選ぶ

| ローター | 直径 | 効率 | 風の範囲（MCU） | 風での寿命 | 水での寿命 |
|---|---|---|---|---|---|
| <ItemLink id="mio_icif:rotors/item_wood_rotor" /> | 5 | 25 % | 10–60 | 4.8 時間 | 使えない |
| <ItemLink id="mio_icif:rotors/item_iron_rotor" /> | 7 | 50 % | 14–75 | 38.4 時間 | 12 時間 |
| <ItemLink id="mio_icif:rotors/item_bronze_rotor" /> | 7 | 50 % | 14–75 | 38.4 時間 | 12 時間 |
| <ItemLink id="mio_icif:rotors/item_adviron_rotor" /> | 9 | 75 % | 17–90 | 76.8 時間 | 24 時間 |
| <ItemLink id="mio_icif:rotors/item_titanium_iron_alloy_rotor" /> | 9 | 91 % | 12–100 | 85.7 時間 | 26.8 時間 |
| <ItemLink id="mio_icif:rotors/item_carbon_rotor" /> | 11 | 100 % | 20–110 | 268.8 時間 | 84 時間 |
| <ItemLink id="mio_icif:rotors/item_super_iridium_alloy_rotor" /> | 11 | 100 % | 18–155 | ∞ | ∞ |

- 直径：機械の前に、この数のブロックの幅の円盤が空いていること。水では出力を決める。
- 効率：風が KU になる割合。水では関係ない。
- 風の範囲：1 つ目の数より弱いと出力はない。2 つ目の数は嵐の上限。
- 寿命：実時間での運転時間。止まっているローターと、KU を受け取る機械がないローターは減らない。耐久力のエンチャントが効く。

## 風で使う

- 出力：風 × 効率 × 10 KU/t。風に正対すると全部、横向きでは 70 %。
- ローターの前、直径の 3 倍の奥行きにあるブロックは風を弱める。前に並んだ別の<ItemLink id="mio_icif:kugenerator/block_wind_kinetic_generator" />も同じ。
- 嵐の上限を超えると、暴風保護がローターを止める。出力も消耗もない。新しい機械では入っている。切ると回り続け、4 倍の速さで減る。

## 水で使う

- 木製以外のローターは水で使える。
- 直径だけで決まる。<ItemLink id="mio_icif:rotors/item_iron_rotor" />は<ItemLink id="mio_icif:rotors/item_bronze_rotor" />と、<ItemLink id="mio_icif:rotors/item_adviron_rotor" />は<ItemLink id="mio_icif:rotors/item_titanium_iron_alloy_rotor" />と同じ出力。
- 流れと潮については<ItemLink id="mio_icif:kugenerator/block_water_kinetic_generator" />のページを参照。

## レシピ

ローターは、ブレードと中心のシャフトから作る。<ItemLink id="mio_icif:producer/block_metal_former" />の押出モードで金属ブロックがシャフトになる。<ItemLink id="mio_icif:rotors/item_wood_rotor" />は代わりに鉄インゴットを使う。

<RecipesFor id="mio_icif:rotors/item_wood_rotor" fallbackText="-" />

<RecipesFor id="mio_icif:rotors/item_iron_rotor" fallbackText="-" />

<RecipesFor id="mio_icif:rotors/item_bronze_rotor" fallbackText="-" />

<RecipesFor id="mio_icif:rotors/item_adviron_rotor" fallbackText="-" />

<RecipesFor id="mio_icif:rotors/item_titanium_iron_alloy_rotor" fallbackText="-" />

<RecipesFor id="mio_icif:rotors/item_carbon_rotor" fallbackText="-" />

<RecipesFor id="mio_icif:rotors/item_super_iridium_alloy_rotor" fallbackText="-" />
