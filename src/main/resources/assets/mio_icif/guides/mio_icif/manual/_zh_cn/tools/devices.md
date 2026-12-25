---
navigation:
  title: "随身装置"
  icon: mio_icif:item_electric_first_aid_life_support
  parent: tools.md
  position: 8
item_ids:
  - mio_icif:item_electric_nutrition_supply
  - mio_icif:item_electric_first_aid_life_support
  - mio_icif:item_electric_force_field_generator
  - mio_icif:item_electric_fishing_rod
  - mio_icif:item_electric_lighter
  - mio_icif:normal/entity_rubber_boat
  - mio_icif:normal/entity_coal_boat
  - mio_icif:normal/entity_electric_boat
  - mio_icif:normal/item_broken_rubber_boat
---

# 随身装置

## 自动装置

三件自动装置用 G 键开关自动模式。同一种装置只有一件生效。

| 装置 | 效果 | 耗电 | 饰品栏 |
|---|---|---|---|
| <ItemLink id="mio_icif:item_electric_nutrition_supply" /> | 饥饿时每 0.5 秒补 1 点饥饿值 | 每点 100 EU | 腰带 |
| <ItemLink id="mio_icif:item_electric_first_aid_life_support" /> | 受伤时每秒回 1 点生命 | 每点 1,000 EU | 护符 |
| <ItemLink id="mio_icif:item_electric_force_field_generator" /> | 护盾低于 10 点时补满（吸收 III） | 每次 5,000 EU | 项链 |

- 装了 Curios 时，装置只在对应的饰品栏位生效。没装 Curios 时，放在背包里生效。
- 力场发生器不会压低更高的吸收值（例如金苹果给的）。

## 其他

- <ItemLink id="mio_icif:item_electric_fishing_rod" />：每次收杆 100 EU，可附饵钓和海之眷顾。
- <ItemLink id="mio_icif:item_electric_lighter" />：右键放置电光源（500 EU），右键已有的光源关掉它，潜行右键关掉 8 格内的全部电光源。

## 船

- <ItemLink id="mio_icif:normal/entity_rubber_boat" />：便宜轻便。高速撞毁时只剩<ItemLink id="mio_icif:normal/item_broken_rubber_boat" />。
- <ItemLink id="mio_icif:normal/entity_coal_boat" />：比橡皮艇结实。
- <ItemLink id="mio_icif:normal/entity_electric_boat" />：向前划时加速，每 tick 从穿戴的电动护甲或快捷栏的电池取 1 EU；没电时和普通船一样。
