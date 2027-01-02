---
navigation:
  title: "超导线圈储能"
  icon: mio_icif:wiring/block_smes
  parent: power.md
  position: 30
item_ids:
  - mio_icif:wiring/block_smes
---

# 超导线圈储能

<Row>
  <BlockImage id="mio_icif:wiring/block_smes" scale="3" />
</Row>

## 功能

在单个储能方块里，它的功率最大。
每 tick 能送出64个LuV包，合计2,097,152 EU/t。
它的容量是200,000,000 EU，等于半台EESU。
它适合短时间、功率极大的用电。三台充满的线圈储能可以启动一次聚变堆。
正面输出EU。其余五个面接收EU。

## 技术数据

<SiSpecs id="mio_icif:wiring/block_smes" />

## 使用步骤

1. 放置线圈储能，使正面朝向用电的一边。
2. 用超导线接正面，或者让正面直接贴着能收LuV的端口。
3. 把其余任意一面接到电网，它会用余电充满。
4. 等它充满，再启动聚变堆。

## 电网怎么用它

- 电网先用其他电源。线圈储能只补最后的缺口。
- 有余电时，它比电池先充满。在同一条线路上，它从不给电池充电。
- 你不需要设置。

## 科学原理

直流电在六个铌钛线圈里流动。温度够低时，线圈没有电阻，电流不会衰减。
能量存在磁场里，E = ½LI²。放电快慢只取决于电力电子器件。
这种储能在现实里存在，但规模小得多。这里的数值是游戏设定。

## 注意

- 相邻的线圈储能会自动并联。容量和包数都相加。
- 线圈储能待机时不损失电量。

> **警告：** 输出为LuV，只有超导线能承受。电压等级更低的机器因过压爆炸。

## 配方

<RecipesFor id="mio_icif:wiring/block_smes" fallbackText="-" />
