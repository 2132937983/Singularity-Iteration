---
navigation:
  title: "进阶旋风打粉机"
  icon: mio_icif:producer/block_powder_advanced_elc
  parent: machines.md
  position: 0
item_ids:
  - mio_icif:producer/block_powder_advanced_elc
---

# 进阶旋风打粉机

<Row>
  <BlockImage id="mio_icif:producer/block_powder_advanced_elc" scale="3" />
</Row>

## 功能

进阶旋风打粉机在MV下使用打粉机配方。

**原理：** 气流磨机加旋风分离器组成闭路粉碎。分离器把细粉取走，粗颗粒送回磨机，不会过磨，所以每次能耗只有打粉机同种材料的 75%（铁矿石 300 EU）。

**转子：** 有活干且有电时，转速每秒升高 10%，从静止到满速约 10 秒；没活或停电时每秒降低 5%。机器一开工就是额定速度，功率 12 EU/t，铁矿石约 25 tick 一件。转速越高做得越多，功率不变，满速时多做 50%，约 17 tick 一件。

**保持转速：** 界面里的「保持转速」按钮打开后，空闲时每 tick 付 1 EU 维持转速，下一件立刻有加成。红石信号关闭机器时不保持。

界面画出磨辊和分级叶轮，显示转速、分级粒径 d50（满速约 75 μm）和循环负荷（满速约 250%）。

## 技术数据

<SiSpecs id="mio_icif:producer/block_powder_advanced_elc" />

| 项目 | 数值 |
|---|---|
| 单次耗电 | 打粉机的 75%（铁矿石 300 EU） |
| 转子 | 每秒升速 10%、降速 5%，最多多做 50% |

表中的工时和耗电是没有超频时的值。每个超频升级让工时变为 0.7 倍、耗电变为 1.5 倍。界面和 JEI 显示当前输入的实际数值。

## 使用步骤

1. 将MV导线连接到机器。
2. 把要粉碎的矿石或物品放入输入槽位。
3. 安装超频升级以加快加工。
4. 从输出槽位取出产物。

## 注意

- 红石信号使机器停止。红石信号反转升级可反转此行为。

> **警告：** 电压高于MV时，机器因过压爆炸。安装变压升级可提高电压等级。

## 配方

<RecipesFor id="mio_icif:producer/block_powder_advanced_elc" fallbackText="-" />
