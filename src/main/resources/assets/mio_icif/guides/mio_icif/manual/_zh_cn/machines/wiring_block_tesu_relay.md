---
navigation:
  title: "TESU 中继器"
  icon: mio_icif:wiring/block_tesu_relay
  parent: power.md
  position: 21
item_ids:
  - mio_icif:wiring/block_tesu_relay
  - mio_icif:normal/item_tesu_connector
---

# TESU 中继器

<Row>
  <BlockImage id="mio_icif:wiring/block_tesu_relay" scale="3" />
</Row>

## 功能

中继器把 TESU 的无线范围接力出去：连接后，它给自身 ±16 格内装了无线升级的机器充电，没有损耗。正在充电时，塔顶会向每台机器发出一道粒子射线。
它用 TESU 无线连接器连到一个无线输出端口或另一个中继器，而且只有站在那个节点的范围里才能连接，所以范围只能一段一段地往外接。

## 用法

1. 把中继器放在无线输出端口或已连接中继器的范围里。
2. 拿 TESU 无线连接器潜行右键那个端口或中继器，把它设为目标（和无线传输节点的遥控器一样）。
3. 再用连接器右键这个中继器，它就连到目标上。目标不会变，所以可以把多个中继器连到同一个端口；要继续往外接，潜行右键一个已连接的中继器，把它设为新目标。潜行右键空气清除目标。
4. 有电的中继器会显示从它所连节点飞来的粒子流。空手右键中继器可以查看它连到了哪里、有没有电。

## 注意

- 不能连成环。中间某个中继器被拆掉后，它后面的中继器会断电，重新连接后恢复。
- 中继器是三格高的立柱：放置时上方要留出两格空间，拆掉任意一格都会拆下整根立柱。有电时立柱的灯带会亮起，粒子流在立柱顶端之间流动。

## 配方

<RecipesFor id="mio_icif:wiring/block_tesu_relay" fallbackText="-" />
