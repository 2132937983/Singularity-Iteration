---
navigation:
  title: "火控计算机"
  icon: mio_icif:module/item_module_smart_guidance
  parent: suit/index.md
  position: 27
item_ids:
  - mio_icif:module/item_module_smart_guidance
  - mio_icif:module/item_module_smart_guidance_mk2
  - mio_icif:module/item_module_ballistic
  - mio_icif:module/item_module_ballistic_mk2
---

# 火控计算机

<ItemImage id="mio_icif:module/item_module_smart_guidance" scale="3" />

## 功能

画出弹道弧线、落点与提前量。
框内的敌对生物会被锁定，你的弹射物自动飞向它们，每发 300 EU。
二级起多重射击显示全部三发弹道。

## 数据

| 项目 | 数值 |
|---|---|
| 部位 | 头盔 |
| 战甲 | 量子 |
| 舱容 | 1 |
| 学科 | 洞察 |
| 耗电 | 6 EU/t |
| 何时工作 | 手持远程武器时 |
| 显示 | 需要纳米或量子头盔 |

| 指标 | Mk.I | Mk.II | 谐振级 |
|---|---|---|---|
| 锁定数 | 6 | 10 | 14 |
| 转向 | 每刻 14° | 每刻 20° | 每刻 26° |
| 遮挡后保持 | 1 秒 | 2 秒 | 3 秒 |

## 耦合

- **预测诱导** （行为预测器）：诱导弹飞向目标将要到达的位置，每刻多转 4 度，多锁定 2 个生物。

## 使用步骤

1. 手持弓、弩、三叉戟、投掷物或枪械。
2. 让敌对生物留在框内，直到菱形闭合。
3. 射击。弹射物会转向已锁定的生物。

## 注意

- 弹道使用游戏本身的重力与阻力。武器就绪时，末端的圆圈闭合。
- 目标在移动时，LEAD 标记是应当瞄准的位置。
- 其他模组的武器，计算机从最初几发里学会它的弹道。

## 旧单元

这个单元包含 <ItemLink id="mio_icif:module/item_module_ballistic" /> 的全部功能。
旧物品仍可直接装入，装上就是这个单元。也可以单独合成，换成新物品。

## 配方

<RecipesFor id="mio_icif:module/item_module_smart_guidance" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_smart_guidance_mk2" fallbackText="-" />
