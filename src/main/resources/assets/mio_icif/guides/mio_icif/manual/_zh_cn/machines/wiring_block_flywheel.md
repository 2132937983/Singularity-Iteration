---
navigation:
  title: "飞轮储能"
  icon: mio_icif:wiring/block_flywheel
  parent: power.md
  position: 29
item_ids:
  - mio_icif:wiring/block_flywheel
---

# 飞轮储能

<Row>
  <BlockImage id="mio_icif:wiring/block_flywheel" scale="3" />
</Row>

## 功能

飞轮储能专门应付短时间的用电高峰。
它的容量只有MFSU的五分之一，但每 tick 能送出16个EV包。
合计32,768 EU/t，等于16台MFSU，正好供一台分子重组仪满速运行。
正面输出EU。其余五个面接收EU。

## 技术数据

<SiSpecs id="mio_icif:wiring/block_flywheel" />

## 使用步骤

1. 放置飞轮，使正面朝向用电的机器。
2. 用EV线路把正面接到机器。
3. 把其余任意一面接到发电机或MFSU。
4. 两边接在同一条线路上也可以。

## 电网怎么用它

- 电网先用发电机，再用电池。飞轮只补最后的缺口。
- 有余电时，飞轮比电池先充满。电量过半的电池也会给它充电。
- 在同一条线路上，飞轮从不给电池充电，电不会来回倒。
- 你不需要设置。每一种调度次序都是这样。

## 科学原理

碳纤维转子在真空里旋转，由磁轴承托住。能量是 E = ½Iω²。
所以转速随电量的平方根变化。从窗口能看到，充满时转得最快。
现实中的飞轮用来稳定电网频率，能撑几秒到几分钟。这里的数值是游戏设定。

## 注意

- 相邻的飞轮会自动并联。容量和包数都相加。
- 飞轮待机时不损失电量。

> **警告：** 输出为EV。电压等级更低的机器因过压爆炸。

## 配方

<RecipesFor id="mio_icif:wiring/block_flywheel" fallbackText="-" />
