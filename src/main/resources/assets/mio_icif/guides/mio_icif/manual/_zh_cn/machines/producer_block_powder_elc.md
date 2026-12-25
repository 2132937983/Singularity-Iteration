---
navigation:
  title: "打粉机"
  icon: mio_icif:producer/block_powder_elc
  parent: machines.md
  position: 40
item_ids:
  - mio_icif:producer/block_powder_elc
---

# 打粉机

<Row>
  <BlockImage id="mio_icif:producer/block_powder_elc" scale="3" />
</Row>

## 功能

打粉机消耗EU，把矿石和其他物品粉碎成粉碎矿石和粉末。
机器有1个输入槽位、1个输出槽位、1个电池槽位和4个升级槽位。

**原理：** 粉碎所需的功由材料的邦德功指数决定。越硬、越韧的材料要越多的功。打粉机的功率固定，所以硬材料加工得更久，软材料更快。每次能耗 = 47.2 EU × 功指数（铁矿石 12.7 → 600 EU）。

| 输入 | 功指数 | 每次耗电 | 工时 |
|---|---|---|---|
| 黏土块 | 7.1 | 335 EU | 168 tick |
| 煤 | 11.4 | 539 EU | 270 tick |
| 铁矿石 | 12.7 | 600 EU | 300 tick |
| 圆石 | 14.4 | 680 EU | 340 tick |
| 砂砾 | 25.2 | 1,191 EU | 596 tick |

材料表里没有的物品按 12.7 计算。配方写了工时时，按配方的工时运行。界面画出锤式转子，显示本次能耗和功指数。

## 技术数据

<SiSpecs id="mio_icif:producer/block_powder_elc" />

表中的工时和耗电是没有超频时的值。每个超频升级让工时变为 0.7 倍、耗电变为 1.6 倍。界面和 JEI 显示当前输入的实际数值。

## 使用步骤

1. 将LV导线连接到机器。
2. 把要粉碎的矿石或物品放入输入槽位。
3. 安装超频升级以加快加工。
4. 从输出槽位取出产物。

## 注意

- 红石信号使机器停止。红石信号反转升级可反转此行为。

> **警告：** 电压高于LV时，机器因过压爆炸。安装变压升级可提高电压等级。

## 配方

<RecipesFor id="mio_icif:producer/block_powder_elc" fallbackText="-" />
