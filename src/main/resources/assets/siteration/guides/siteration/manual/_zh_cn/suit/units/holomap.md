---
navigation:
  title: "战术3D全息地图"
  icon: siteration:module/item_module_holomap
  parent: suit/index.md
  position: 16
item_ids:
  - siteration:module/item_module_holomap_mk2
  - siteration:module/item_module_holomap
---

# 战术3D全息地图

<ItemImage id="siteration:module/item_module_holomap" scale="3" />

## 功能

该单元以立方体3D全息影像显示穿戴者周围 25 x 14 x 25 格的方块。
全息影像包含该区域的完整形状：地面、墙壁、洞穴与建筑。盒体侧面显示地层的剖面。
盒体随穿戴者转动，视线方向始终朝向盒体内部。
带支柱的菱形按高度显示24格内的生物。白色箭头表示穿戴者。

## 展示效果

- 小地图弹出时，一道扫描面从下往上扫，方块一层层搭起来；收起时压扁成一条线。
- 新的敌对生物出现在图上时，它的菱形外扩开一圈红环，轻嘀一声（同一个生物 10 秒内只提示一次，1 秒内最多响一次）。
- 图上的敌对生物被打死时，原位闪一个白色 X。
- 按住详情键看大图时，附近的玩家看到你面罩前方浮着一个小小的青绿线框立方体（自己第三人称也看得到）。
- Mk.II 的地图面板四角有金色角标。

## 电力数据

| 项目 | 数值 |
|---|---|
| 适用部位 | 头盔 |
| 功耗 | 10 EU/t（开启时） |
| 显示 | 需要量子头盔面罩 |

## 使用步骤

1. 把单元装入量子头盔。
2. 打开装备控制台。
3. 点击HUD布局。
4. 把全息地图面板拖到空闲角落。
5. 在面板上滚动滚轮设定大小。

## 注意

- 盒体每10 tick重新采样方块。

## Mk.II

Mk.II 还能投射 **3D 全息台**：在指挥轮盘的“装备”里选择全息台，或按住战术地图键（默认不绑）（见[小队指挥](../wingman_command.md)）。

## 配方

<RecipesFor id="siteration:module/item_module_holomap" fallbackText="-" />

<RecipesFor id="siteration:module/item_module_holomap_mk2" fallbackText="-" />
