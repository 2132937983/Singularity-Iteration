---
navigation:
  title: "巡天星阵"
  icon: mio_icif:producer/block_sky_patrol_laser_tower
  parent: machines.md
  position: 59
item_ids:
  - mio_icif:producer/block_sky_patrol_laser_tower
---

# 巡天星阵

<Row>
  <BlockImage id="mio_icif:producer/block_sky_patrol_laser_tower" scale="3" />
</Row>

## 功能

巡天星阵的顶面放着十枚晶体。发现目标后晶体升空，10刻后开火。
十枚晶体的光步调一致。所有晶体同时开火，只有一个目标时，十束光汇到同一点。
一轮齐射命中视线内最多10个目标。每次命中消耗EU。
默认扫描范围为各方向32格。可在界面中扩大到64格。
黑名单模式攻击未列出的敌对生物。白名单模式只攻击列出的生物、标签和玩家。

## 技术数据

<SiSpecs id="mio_icif:producer/block_sky_patrol_laser_tower" />

## 使用步骤

1. 把星阵放在视野开阔的位置。
2. 将HV导线连接到机器。
3. 打开界面，设置水平和垂直范围。
4. 选择目标模式，并向列表添加条目。

## 注意

- 升级舱接受超频、变压、储能和红石信号反转升级。
- 每个超频升级使单个目标每秒受到的伤害提高约43%，每次命中的耗电提高50%。
- 星阵最快每10刻命中同一个目标一次。再增加超频升级时，每次命中的伤害变大。最多4个生效。
- 红石信号使星阵关闭。
- 晶体需要上方2格空间。空间不够时，晶体会降低高度，或者留在槽里开火。

> **警告：** 电压高于HV时，机器因过压爆炸。安装变压升级可提高电压等级。

## 配方

<RecipesFor id="mio_icif:producer/block_sky_patrol_laser_tower" fallbackText="-" />
