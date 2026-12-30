---
navigation:
  title: "电子战阵列"
  icon: mio_icif:module/item_module_emp_emitter
  parent: suit/index.md
  position: 31
item_ids:
  - mio_icif:module/item_module_emp_emitter
  - mio_icif:module/item_module_emp_emitter_mk2
  - mio_icif:module/item_module_jammer
  - mio_icif:module/item_module_jammer_mk2
---

# 电子战阵列

<ItemImage id="mio_icif:module/item_module_emp_emitter" scale="3" />

## 功能

常驻干扰：范围外的敌对生物失去你的踪迹，制导武器无法锁定你（首领和你 5 秒内打过的生物除外）。
脉冲抹除敌方弹体，中止苦力怕引爆，使机械类生物眩晕。

## 数据

| 项目 | 数值 |
|---|---|
| 部位 | 头盔 / 胸甲 |
| 战甲 | 纳米，或装有活体纳米内衬的量子甲片 |
| 舱容 | 2 |
| 学科 | 潜影 |
| 耗电 | 4 EU/t |
| 何时工作 | 附近有敌对生物或爆炸物时 |

| 指标 | Mk.I | Mk.II | 谐振级 |
|---|---|---|---|
| 脉冲半径 | 6 格 | 8 格 | 10 格 |
| 眩晕 | 3 秒 | 4.5 秒 | 6 秒 |
| 干扰起点 | 12 格 | 8 格 | 6 格 |

行动 **电磁脉冲**：升温 55，冷却 10 秒。

## 耦合

- **噪声指纹** （纳米侦察云）：侦察云照出的生物，在 1.5 倍半径内也会被 EMP 命中。

## 注意

- 脉冲不抹除你自己、僚机和友方的弹射物。它不会眩晕你的僚机、宠物和玩家造的傀儡。
- 它眩晕傀儡、烈焰人、恼鬼、守卫者、潜影贝和旋风人，并中断对你的锁定 3 秒。
- 开启 PvP 时，其他玩家失去迷彩，制导中断 3 秒。队友不受影响。

## 看得到的样子

- 附近有敌对生物时，地面上断续的品红圈是干扰距离。只有自己看得到。

## 旧单元

这个单元包含 <ItemLink id="mio_icif:module/item_module_jammer" /> 的全部功能。
旧物品仍可直接装入，装上就是这个单元。也可以单独合成，换成新物品。

## 配方

<RecipesFor id="mio_icif:module/item_module_emp_emitter" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_emp_emitter_mk2" fallbackText="-" />
