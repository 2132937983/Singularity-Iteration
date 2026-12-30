---
navigation:
  title: "纳米战甲：热量"
  icon: mio_icif:armor/item_armor_nano_chestplate
  parent: suit/index.md
  position: 2
item_ids:
  - mio_icif:armor/item_armor_nano_helmet
  - mio_icif:armor/item_armor_nano_chestplate
  - mio_icif:armor/item_armor_nano_leggings
  - mio_icif:armor/item_armor_nano_boots
  - mio_icif:module/item_nano_lattice_densifier
  - mio_icif:module/item_living_nano_lining
---

# 纳米战甲：热量

纳米战甲只有一个读数：**热量**。每次行动都会升温，并从整套战甲扣除 EU。

## 热量

- 战甲可容纳 100 点热量。热调节系统提高上限。
- 每秒散热 4 点。热调节系统使散热更快。
- **临界**：热量在上限的 60% 以上又没有过热时，疾跑、攻击与挖掘速度提高 10%。
- **过热**：达到上限后全部行动锁定，降到上限的 40% 以下才解锁。没有热调节系统时，移动还会减慢 20%。

## 行动

| 行动 | 单元 | 升温 | EU | 冷却 |
|---|---|---|---|---|
| 动能冲刺 | <ItemLink id="mio_icif:module/item_module_myofiber" /> | 22 | 8,000 | 2 秒 |
| 电磁脉冲 | <ItemLink id="mio_icif:module/item_module_emp_emitter" /> | 55 | 14,000 | 10 秒 |
| 光学迷彩 | <ItemLink id="mio_icif:module/item_module_optical_camo" /> | 10，之后每秒 6 | 2,400 | 3 秒 |
| 侦察云 | <ItemLink id="mio_icif:module/item_module_recon_cloud" /> | 15 | 6,000 | 10 秒 |
| 硬化网甲 | <ItemLink id="mio_icif:module/item_module_kinetic_mesh" /> | 30 | 10,000 | 15 秒 |

光学迷彩与硬化网甲不会同时运行。

## 活体纳米内衬

- <ItemLink id="mio_icif:module/item_living_nano_lining" /> 装在量子甲片上，提供 4 点内舱来运行纳米单元。
- 从这件甲片放出的行动消耗相干度，不升温：为能量点的 0.8 倍，最少 8。

## 电量低

电量低于 10% 时，传感、协同与工程单元停下，回到 15% 时恢复。位移与防护不停。

## 服务器设置

通用配置的 NanoSuit 一节有每个单元的开关、PvP 开关与各项数值。旧单元的开关只关闭新单元里属于它的那一部分。

<RecipesFor id="mio_icif:module/item_nano_lattice_densifier" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_living_nano_lining" fallbackText="-" />
