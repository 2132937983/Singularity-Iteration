---
navigation:
  title: "电炉"
  icon: mio_icif:producer/block_furnace_elc
  parent: machines.md
  position: 20
item_ids:
  - mio_icif:producer/block_furnace_elc
---

# 电炉

<Row>
  <BlockImage id="mio_icif:producer/block_furnace_elc" scale="3" />
</Row>

## 功能

电炉消耗EU，按熔炉配方冶炼物品。
机器有1个输入槽位、1个输出槽位、1个电池槽位和4个升级槽位。

**原理：** 电阻加热。电热丝直接加热物品，冷炉也能立刻冶炼：每件 70 tick，功率 3 EU/t（210 EU）。不需要外部热源。

**炉衬：** 同样的电也在加热炉衬，每工作 1 tick 升温 10 °C，最高 1,100 °C。炉衬热了会帮着加热：1,100 °C 时同样 3 EU/t 多做 35%，约 52 tick 一件。停下后炉衬向 20 °C 降温，时间常数 60 秒。

界面画出炉膛，电热丝的颜色随炉衬温度变化。界面显示炉衬温度和它带来的加成。

## 技术数据

<SiSpecs id="mio_icif:producer/block_furnace_elc" />

表中的工时和耗电是没有超频时的值。每个超频升级让工时变为 0.7 倍、耗电变为 1.5 倍。界面和 JEI 显示当前输入的实际数值。

## 使用步骤

1. 将LV导线连接到机器。
2. 把要冶炼的物品放入输入槽位。
3. 安装超频升级以加快加工。
4. 从输出槽位取出产物。

## 注意

- 红石信号使机器停止。红石信号反转升级可反转此行为。

> **警告：** 电压高于LV时，机器因过压爆炸。安装变压升级可提高电压等级。

## 配方

<RecipesFor id="mio_icif:producer/block_furnace_elc" fallbackText="-" />
