---
navigation:
  title: "机器升级"
  icon: mio_icif:upgrade/overclocker_upgrade
  parent: machines.md
  position: 2
item_ids:
  - mio_icif:upgrade/overclocker_upgrade
  - mio_icif:upgrade/energy_storage_upgrade
  - mio_icif:upgrade/transformer_upgrade
  - mio_icif:upgrade/redstone_inv_upgrade
  - mio_icif:upgrade/ejector_upgrade
  - mio_icif:upgrade/pulling_upgrade
  - mio_icif:upgrade/fluid_ejector_upgrade
  - mio_icif:upgrade/fluid_pulling_upgrade
  - mio_icif:upgrade/wireless_upgrade
---

# 机器升级

<Row>
  <ItemImage id="mio_icif:upgrade/overclocker_upgrade" scale="3" />
  <ItemImage id="mio_icif:upgrade/energy_storage_upgrade" scale="3" />
  <ItemImage id="mio_icif:upgrade/transformer_upgrade" scale="3" />
  <ItemImage id="mio_icif:upgrade/redstone_inv_upgrade" scale="3" />
  <ItemImage id="mio_icif:upgrade/ejector_upgrade" scale="3" />
  <ItemImage id="mio_icif:upgrade/pulling_upgrade" scale="3" />
  <ItemImage id="mio_icif:upgrade/fluid_ejector_upgrade" scale="3" />
  <ItemImage id="mio_icif:upgrade/fluid_pulling_upgrade" scale="3" />
  <ItemImage id="mio_icif:upgrade/wireless_upgrade" scale="3" />
</Row>

升级放进机器的升级槽。槽位只接受这台机器能用的种类。
同种升级在所有槽位、所有堆叠里累加。

## 各升级的作用

| 升级 | 每个的效果 |
|---|---|
| <ItemLink id="mio_icif:upgrade/overclocker_upgrade" /> | 加工时间 × 0.7，耗电 × 1.5，储电 +1,000 EU |
| <ItemLink id="mio_icif:upgrade/energy_storage_upgrade" /> | 储电 +10,000 EU |
| <ItemLink id="mio_icif:upgrade/transformer_upgrade" /> | 输入电压提高一级 |
| <ItemLink id="mio_icif:upgrade/redstone_inv_upgrade" /> | 反转红石信号的作用。一个就够 |
| <ItemLink id="mio_icif:upgrade/ejector_upgrade" /> | 把产物送进机器旁的容器 |
| <ItemLink id="mio_icif:upgrade/pulling_upgrade" /> | 从机器旁的容器取物品 |
| <ItemLink id="mio_icif:upgrade/fluid_ejector_upgrade" /> | 把流体送进机器旁的储罐和管道 |
| <ItemLink id="mio_icif:upgrade/fluid_pulling_upgrade" /> | 从机器旁的储罐取流体 |
| <ItemLink id="mio_icif:upgrade/wireless_upgrade" /> | 在 TESU 无线场内每 tick 给机器充满。一个就够 |

感应炉还能装<ItemLink id="mio_icif:upgrade/thermal_retention_upgrade" />：见<ItemLink id="mio_icif:producer/block_induction_elc" />的页面。

## 多个超频升级

超频升级相乘。每加一个，机器更快，但每次加工多耗 5% 的电。

| 超频升级 | 加工时间 | EU/t | 每次加工的 EU |
|---|---|---|---|
| 1 | 70 % | × 1.5 | × 1.05 |
| 2 | 49 % | × 2.25 | × 1.10 |
| 4 | 24 % | × 5.06 | × 1.22 |
| 8 | 5.8 % | × 25.6 | × 1.48 |

每 tick 的功率变大后，可能需要更高的电压：加变压升级，并换用合适的导线。
超频调节滑块，以及加工短于 1 tick 时会怎样，见[机器](../machines.md)。

打开机器界面后，拿着超频升级指向升级槽位，或指向背包里的超频升级，提示会显示每次加工的时间、产量、功率和耗电“现在是多少、装上后是多少”，还会说明电网供不供得上。如果瓶颈在供电，再加超频没有用，先加发电。

## 弹出与抽入升级

每个升级槽每次搬运的物品数。第一行用于<ItemLink id="mio_icif:producer/block_powder_elc" />、<ItemLink id="mio_icif:producer/block_furnace_elc" />、<ItemLink id="mio_icif:producer/block_extractor_elc" />和<ItemLink id="mio_icif:producer/block_compressor_elc" />。

| 机器 | 1 个 | 2 个 | 3 个 | 4 个以上 |
|---|---|---|---|---|
| 四种基础机器 | 1 | 4 | 16 | 64 |
| 其他机器 | 1 | 2 | 3 | 与升级数相同 |

每个面每 tick 搬运的流体：

| 槽内的流体升级 | 1 个 | 2 个 | 3 个 | 4 个 | 5 个以上 |
|---|---|---|---|---|---|
| mB | 50 | 200 | 800 | 3,200 | 12,800 |

- 红石信号让机器停机时，这些升级照常工作。
- 先送往哪种容器，见[机器](../machines.md)。

## 设定方向

1. 手持弹出或抽入升级，右键点击任意方块的一个面。升级记下这个方向（上、下、北、南、西、东），提示里会显示。
2. 再次右键同一方向，恢复为"任意方向"。
3. 把升级放进机器。另一个方向的升级放进另一个槽位。

新升级对所有面有效。方向不同的升级不能堆叠。

## 取出变压升级

> **警告：** 取出变压升级后，如果导线仍送来较高的电压，机器会爆炸。

1. 先断开导线，或先降低电压。
2. 按住防呆按键（默认右 Alt，可在按键设置里更改），点击升级。

不按这个键，槽位不会放出升级，并提示原因。

## 无线升级

- 机器必须在<ItemLink id="mio_icif:wiring/block_tesu_wireless_port" />或已连接的<ItemLink id="mio_icif:wiring/block_tesu_relay" />的场内。
- 不看电压：这种充电方式不会让机器爆炸。
- 能装变压升级或储能升级的机器都能装它。

## 配方

<RecipesFor id="mio_icif:upgrade/overclocker_upgrade" fallbackText="-" />

<RecipesFor id="mio_icif:upgrade/energy_storage_upgrade" fallbackText="-" />

<RecipesFor id="mio_icif:upgrade/transformer_upgrade" fallbackText="-" />

<RecipesFor id="mio_icif:upgrade/redstone_inv_upgrade" fallbackText="-" />

<RecipesFor id="mio_icif:upgrade/ejector_upgrade" fallbackText="-" />

<RecipesFor id="mio_icif:upgrade/pulling_upgrade" fallbackText="-" />

<RecipesFor id="mio_icif:upgrade/fluid_ejector_upgrade" fallbackText="-" />

<RecipesFor id="mio_icif:upgrade/fluid_pulling_upgrade" fallbackText="-" />

<RecipesFor id="mio_icif:upgrade/wireless_upgrade" fallbackText="-" />
