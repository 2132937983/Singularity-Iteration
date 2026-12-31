---
navigation:
  title: "转子"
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

# 转子

<Row>
  <ItemImage id="mio_icif:rotors/item_wood_rotor" scale="3" />
  <ItemImage id="mio_icif:rotors/item_iron_rotor" scale="3" />
  <ItemImage id="mio_icif:rotors/item_bronze_rotor" scale="3" />
  <ItemImage id="mio_icif:rotors/item_adviron_rotor" scale="3" />
  <ItemImage id="mio_icif:rotors/item_titanium_iron_alloy_rotor" scale="3" />
  <ItemImage id="mio_icif:rotors/item_carbon_rotor" scale="3" />
  <ItemImage id="mio_icif:rotors/item_super_iridium_alloy_rotor" scale="3" />
</Row>

转子把风或流水变成动能（KU）。它放进<ItemLink id="mio_icif:kugenerator/block_wind_kinetic_generator" />或<ItemLink id="mio_icif:kugenerator/block_water_kinetic_generator" />的转子槽。机器背后的<ItemLink id="mio_icif:generator/block_kinetic_generator" />把 KU 变成 EU。

## 选择转子

| 转子 | 直径 | 效率 | 风力范围（MCU） | 风中寿命 | 水中寿命 |
|---|---|---|---|---|---|
| <ItemLink id="mio_icif:rotors/item_wood_rotor" /> | 5 | 25 % | 10–60 | 4.8 小时 | 不能用 |
| <ItemLink id="mio_icif:rotors/item_iron_rotor" /> | 7 | 50 % | 14–75 | 38.4 小时 | 12 小时 |
| <ItemLink id="mio_icif:rotors/item_bronze_rotor" /> | 7 | 50 % | 14–75 | 38.4 小时 | 12 小时 |
| <ItemLink id="mio_icif:rotors/item_adviron_rotor" /> | 9 | 75 % | 17–90 | 76.8 小时 | 24 小时 |
| <ItemLink id="mio_icif:rotors/item_titanium_iron_alloy_rotor" /> | 9 | 91 % | 12–100 | 85.7 小时 | 26.8 小时 |
| <ItemLink id="mio_icif:rotors/item_carbon_rotor" /> | 11 | 100 % | 20–110 | 268.8 小时 | 84 小时 |
| <ItemLink id="mio_icif:rotors/item_super_iridium_alloy_rotor" /> | 11 | 100 % | 18–155 | ∞ | ∞ |

- 直径：机器前面要有这么多格宽的圆盘空间。在水里，它决定输出。
- 效率：风变成 KU 的比例。在水里不起作用。
- 风力范围：低于前一个数时没有输出；后一个数是风暴上限。
- 寿命：运转的现实小时数。转子不转，或没有机器取用动能时，不磨损。耐久附魔有效。

## 在风中

- 输出：风力 × 效率 × 10 KU/t。转子正对风时全额输出，侧对风时为 70%。
- 转子前方三倍直径深度内的方块会削弱风力，前方同一直线上的另一台<ItemLink id="mio_icif:kugenerator/block_wind_kinetic_generator" />也会。
- 超过风暴上限时，风暴保护让转子停下：没有输出，也不磨损。新机器默认打开。关掉后转子继续转，磨损变为四倍。

## 在水中

- 除木转子外，所有转子都能用在水里。
- 只看直径，所以<ItemLink id="mio_icif:rotors/item_iron_rotor" />和<ItemLink id="mio_icif:rotors/item_bronze_rotor" />输出相同，<ItemLink id="mio_icif:rotors/item_adviron_rotor" />和<ItemLink id="mio_icif:rotors/item_titanium_iron_alloy_rotor" />输出相同。
- 水流和潮汐见<ItemLink id="mio_icif:kugenerator/block_water_kinetic_generator" />的页面。

## 配方

转子由扇叶和中心的柄制成。<ItemLink id="mio_icif:producer/block_metal_former" />的挤压模式把金属块做成柄；<ItemLink id="mio_icif:rotors/item_wood_rotor" />用铁锭代替柄。

<RecipesFor id="mio_icif:rotors/item_wood_rotor" fallbackText="-" />

<RecipesFor id="mio_icif:rotors/item_iron_rotor" fallbackText="-" />

<RecipesFor id="mio_icif:rotors/item_bronze_rotor" fallbackText="-" />

<RecipesFor id="mio_icif:rotors/item_adviron_rotor" fallbackText="-" />

<RecipesFor id="mio_icif:rotors/item_titanium_iron_alloy_rotor" fallbackText="-" />

<RecipesFor id="mio_icif:rotors/item_carbon_rotor" fallbackText="-" />

<RecipesFor id="mio_icif:rotors/item_super_iridium_alloy_rotor" fallbackText="-" />
