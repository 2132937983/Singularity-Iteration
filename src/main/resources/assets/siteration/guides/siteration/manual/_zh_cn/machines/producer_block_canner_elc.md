---
navigation:
  title: "装罐机"
  icon: siteration:producer/block_canner_elc
  parent: machines.md
  position: 15
item_ids:
  - siteration:producer/block_canner_elc
---

# 装罐机

<Row>
  <BlockImage id="siteration:producer/block_canner_elc" scale="3" />
</Row>

## 功能

装罐机消耗EU，有4种模式。装罐模式把物品装入容器，例如把食物装入锡罐。
其他模式把单元中的流体倒入储罐、用储罐流体装满单元，或混合流体与固体。
混合模式用蒸馏水和青金石粉制作冷却液。

界面左边是进液罐，右边是出液罐，各 8,000 mB。当前模式用到的管道上有流动的点。「切换模式」和「交换液体」按钮在界面里，「交换液体」把两个罐子对调。「清空输入液体槽」和「清空输出液体槽」按钮分别丢弃对应储罐中的流体。每条配方按自己写的工时和功率运行。

## 电力数据

| 项目 | 数值 |
|---|---|
| 输入电压等级 | LV (32 EU) |
| 每 tick 优先输入 | 32 EU/t |
| 储能 | 800 EU |
| 工作耗电 | 按配方（默认 4 EU/t） |
| 单次工作时间 | 按配方（默认 200 tick） |
| 单次耗电 | 按配方（默认 800 EU） |
| 储罐 | 进液、出液各 8,000 mB |

表中的工时和耗电是没有超频时的值。每个超频升级让工时变为 0.7 倍、耗电变为 1.6 倍。界面和 JEI 显示当前输入的实际数值。

## 使用步骤

1. 将LV导线连接到机器。
2. 在界面中选择模式。
3. 把容器和材料放入输入槽位，或泵入流体。
4. 从输出槽位取出产物。

## 注意

- 红石信号使机器停止。红石信号反转升级可反转此行为。

> **警告：** 电压高于LV时，机器因过压爆炸。安装变压升级可提高电压等级。


## 配方

<RecipesFor id="siteration:producer/block_canner_elc" fallbackText="-" />
