---
navigation:
  title: "微能晶格"
  icon: mio_icif:module/item_module_micro_capacitor
  parent: suit/index.md
  position: 34
item_ids:
  - mio_icif:module/item_module_micro_capacitor
  - mio_icif:module/item_module_micro_capacitor_mk2
  - mio_icif:module/item_module_kinetic_generator
  - mio_icif:module/item_module_kinetic_generator_mk2
  - mio_icif:module/item_module_solar_skin
  - mio_icif:module/item_module_solar_skin_mk2
---

# 微能晶格

<ItemImage id="mio_icif:module/item_module_micro_capacitor" scale="3" />

## 功能

生长在甲片里的电容单元与光伏涂层。
储能更多，走路和露天日光都会给战甲充电，没电时也能工作。
手中有电的电动工具挖得更快。

## 数据

| 项目 | 数值 |
|---|---|
| 部位 | 头盔 / 胸甲 / 护腿 / 靴子 |
| 战甲 | 纳米与量子 |
| 舱容 | 1 |
| 学科 | 工程 |
| 耗电 | 无持续耗电 |
| 何时工作 | 一直工作，是甲片的一部分 |

| 指标 | Mk.I | Mk.II | 谐振级 |
|---|---|---|---|
| 储能 | 250,000 EU | 400,000 EU | 400,000 EU |
| 步行发电 | 每格 8 EU | 每格 16 EU | 每格 24 EU |
| 日光发电 | 6 EU/t | 12 EU/t | 18 EU/t |
| 带电工具挖掘速度 | +5% | +10% | +20% |

## 耦合

- **落地回收** （自适应足底）：靴子缓冲落地花的电会回来一部分：每下落一格 200 EU，不超过花掉的量。

## 注意

- 每件装有晶格的甲片都增加储能。步行与日光发电整套只算一次。
- 晶格不能收起。它先给所在甲片充电，再给其他穿着的电力护甲充电。
- 储能只看等级是 Mk.I 还是 Mk.II。谐振不改变储能。

## 看得到的样子

- 甲片表面有一层金色晶格。电越多越亮，充电时从下往上填满。

## 旧单元

这个单元包含 <ItemLink id="mio_icif:module/item_module_kinetic_generator" />, <ItemLink id="mio_icif:module/item_module_solar_skin" /> 的全部功能。
旧物品仍可直接装入，装上就是这个单元。也可以单独合成，换成新物品。

## 配方

<RecipesFor id="mio_icif:module/item_module_micro_capacitor" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_micro_capacitor_mk2" fallbackText="-" />
