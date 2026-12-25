---
navigation:
  title: "连接工具、设置卡与驱动把手"
  icon: mio_icif:normal/item_freq
  parent: tools.md
  position: 9
item_ids:
  - mio_icif:normal/item_freq
  - mio_icif:normal/item_settings_card
  - mio_icif:item_electric_wireless_manager
  - mio_icif:item_tool_power_unit
  - mio_icif:item_tool_power_unit_small
---

# 连接工具、设置卡与驱动把手

## 遥控器

<ItemLink id="mio_icif:normal/item_freq" /> 配对两台传送机：先右键第一台，再右键第二台。右键空气清除。两台必须在同一维度，并且第一台所在区块已加载。需要两台的改动权限。

## 无线管理器

<ItemLink id="mio_icif:item_electric_wireless_manager" /> 设置无线输电节点的目标：

1. 潜行右键一个储存 EU 的方块，记为目标。
2. 右键无线输电节点，节点开始向目标送电。

每次操作 10 EU。目标和节点必须在同一维度。修改节点需要它的改动权限。

## 机器设置卡

<ItemLink id="mio_icif:normal/item_settings_card" />把一台机器的设置带到同种的其他机器。它只复制设置，不复制物品、能量、流体、所有者和权限。

1. 潜行右键一台机器，复制它的设置。一张卡能存 6 份记录。
2. 看向同种的另一台机器，屏幕会列出将要改变的项目。
3. 右键它，写入设置。

对着空气右键打开卡片，可以：

- 选择、命名或删除记录。新的复制不会覆盖有名字的记录；
- 取消某一行的勾选，写入时跳过它；
- 选择“出厂设置”，让机器回到最初的设置；
- 选择 2～16 格的范围。这时第一次点击机器只显示范围框和会改变的机器数量，10 秒内再点一次才写入，一次最多 256 台。没有改动权限的机器会跳过；
- 撤销上一次写入，最多 8 次。

在机器界面里，Ctrl+C 复制设置，Ctrl+V 写入，Ctrl+Z 撤销，不需要卡片。

## 驱动把手

<ItemLink id="mio_icif:item_tool_power_unit" /> 和 <ItemLink id="mio_icif:item_tool_power_unit_small" /> 是合成电动工具的材料，合成时电量带入成品。
