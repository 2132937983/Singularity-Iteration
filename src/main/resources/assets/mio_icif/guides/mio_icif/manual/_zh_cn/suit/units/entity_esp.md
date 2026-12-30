---
navigation:
  title: "生物扫描仪（ESP）"
  icon: mio_icif:module/item_module_entity_esp
  parent: suit/index.md
  position: 22
item_ids:
  - mio_icif:module/item_module_entity_esp
  - mio_icif:module/item_module_entity_esp_mk2
---

# 生物扫描仪（ESP）

<ItemImage id="mio_icif:module/item_module_entity_esp" scale="3" />

## 功能

标记周围的生物，显示类型、距离与生命值。
二级起目标卡片还会显示精确生命值与护甲值。

## 数据

| 项目 | 数值 |
|---|---|
| 部位 | 头盔 |
| 战甲 | 量子 |
| 舱容 | 1 |
| 学科 | 洞察 |
| 耗电 | 12 EU/t |
| 何时工作 | 附近有生物时 |
| 显示 | 需要纳米或量子头盔 |

| 指标 | Mk.I | Mk.II | 谐振级 |
|---|---|---|---|
| 范围 | 32 格 | 48 格 | 64 格 |

## 耦合

- **威胁透视** （威胁传感器）：追猎你的生物透过墙壁发红光，圆环倒数其攻击到达的时间。
- **舰队数据链** （量子纠缠中继器）：僚机看到的敌人显示在你的 HUD 上，它们优先攻击你瞄准的生物。

## 注意

- 三角形是敌对，菱形是中立，圆点是无害，圆圈是玩家。
- 准星处的生物和每个追猎你的生物，会显示名称、距离与生命值。

## 配方

<RecipesFor id="mio_icif:module/item_module_entity_esp" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_entity_esp_mk2" fallbackText="-" />
