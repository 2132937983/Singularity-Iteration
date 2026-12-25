---
navigation:
  title: "酒桶"
  icon: mio_icif:producer/block_barrel
  parent: machines.md
  position: 10
item_ids:
  - mio_icif:producer/block_barrel
  - mio_icif:normal/item_empty_mug
  - mio_icif:normal/item_brew
  - mio_icif:normal/item_youngster
  - mio_icif:normal/item_beer
  - mio_icif:normal/item_ale
  - mio_icif:normal/item_rum
  - mio_icif:normal/item_coffee_0
  - mio_icif:normal/item_coffee_1
  - mio_icif:normal/item_coffee_2
  - mio_icif:normal/item_red_mug
  - mio_icif:resource/item_coffee_bean
  - mio_icif:resource/item_coffee_dust
---

# 酒桶

<Row>
  <BlockImage id="mio_icif:producer/block_barrel" scale="3" />
</Row>

## 功能

酒桶用小麦、啤酒花和水酿造啤酒。酒桶用甘蔗和水酿造朗姆酒。
啤酒随酿造时间增加进入更烈的阶段。酒桶不消耗EU。

## 技术数据

该方块不使用EU。

## 使用步骤

1. 右键酒桶，打开界面。
2. 把原料和水桶放入槽位。
3. 潜行并右键酒桶，查看酿造进度。
4. 手持石杯右键酒桶，取出酒。

## 饮品

| 饮品 | 制作方法 |
|---|---|
| <ItemLink id="mio_icif:normal/item_brew" /> | 酒桶：刚开始酿的啤酒，或没酿好的朗姆酒 |
| <ItemLink id="mio_icif:normal/item_youngster" /> | 酒桶：啤酒酿 12 秒后 |
| <ItemLink id="mio_icif:normal/item_beer" /> | 酒桶：再过 36 秒 |
| <ItemLink id="mio_icif:normal/item_ale" /> | 酒桶：再过 1 分 48 秒。请在 5 分 24 秒内取出：之后又变回<ItemLink id="mio_icif:normal/item_beer" />，约两个半小时后变质 |
| <ItemLink id="mio_icif:normal/item_rum" /> | 酒桶加<ItemLink id="minecraft:sugar_cane" />，不到 1 秒即成。给予 3 分钟防火 |
| <ItemLink id="mio_icif:normal/item_coffee_0" /> | <ItemLink id="mio_icif:normal/item_empty_mug" />、<ItemLink id="mio_icif:resource/item_coffee_dust" />和水桶 |
| <ItemLink id="mio_icif:normal/item_coffee_1" /> | 烧炼<ItemLink id="mio_icif:normal/item_coffee_0" /> |
| <ItemLink id="mio_icif:normal/item_coffee_2" /> | <ItemLink id="mio_icif:normal/item_coffee_1" />、糖和牛奶 |
| <ItemLink id="mio_icif:normal/item_red_mug" /> | <ItemLink id="mio_icif:normal/item_empty_mug" />、小麦和水桶 |

- 一桶水装一杯。喝完后退还<ItemLink id="mio_icif:normal/item_empty_mug" />。
- 1 个<ItemLink id="mio_icif:resource/item_coffee_bean" />手工磨成 1 个<ItemLink id="mio_icif:resource/item_coffee_dust" />，用<ItemLink id="mio_icif:producer/block_powder_elc" />得 3 个。
- 咖啡和红茶给予急迫和迅捷。喝太多会反胃，再多则凋零。

## 配方

<RecipesFor id="mio_icif:producer/block_barrel" fallbackText="-" />
