---
navigation:
  title: "轨道炮塔"
  icon: mio_icif:producer/block_laser_defense_tower
  parent: machines.md
  position: 38
item_ids:
  - mio_icif:producer/block_laser_defense_tower
---

# 轨道炮塔

<Row>
  <BlockImage id="mio_icif:producer/block_laser_defense_tower" scale="3" />
</Row>

## 功能

附近没有目标时，轨道炮塔是一块合拢的方块。发现目标后它会展开，10刻后开火。
两根导轨里的电流把一团等离子体推出炮口。等离子体由空气制成，所以不消耗弹药。
一轮齐射依次命中视线内最多5个目标。每次命中消耗EU。
默认扫描范围为各方向16格。可在界面中扩大到32格。
黑名单模式攻击未列出的敌对生物。白名单模式只攻击列出的生物、标签和玩家。

## 技术数据

<SiSpecs id="mio_icif:producer/block_laser_defense_tower" />

## 使用步骤

1. 把炮塔放在视野开阔的位置。
2. 将MV导线连接到机器。
3. 打开界面，设置水平和垂直范围。
4. 选择目标模式，并向列表添加条目。

## 注意

- 升级舱接受超频、变压、储能和红石信号反转升级。
- 每个超频升级使单个目标每秒受到的伤害提高约43%，每次命中的耗电提高50%。
- 炮塔最快每10刻命中同一个目标一次。再增加超频升级时，每次命中的伤害变大。最多4个生效。
- 红石信号使炮塔关闭。

> **警告：** 电压高于MV时，机器因过压爆炸。安装变压升级可提高电压等级。

## 配方

<RecipesFor id="mio_icif:producer/block_laser_defense_tower" fallbackText="-" />
