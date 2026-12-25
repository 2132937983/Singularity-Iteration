---
navigation:
  title: "中压–高压变压器"
  icon: mio_icif:wiring/transformer_mv_hv
  parent: power.md
  position: 36
item_ids:
  - mio_icif:wiring/transformer_mv_hv
---

# 中压–高压变压器

<Row>
  <BlockImage id="mio_icif:wiring/transformer_mv_hv" scale="3" />
</Row>

## 功能

变压器在MV和HV电压等级之间转换EU。
正面为HV侧。其余五个面为MV侧。
默认为降压模式。红石控制模式在有红石信号时升压。

## 技术数据

<SiSpecs id="mio_icif:wiring/transformer_mv_hv" />

该方块不使用EU。

## 使用步骤

1. 放置变压器，使正面朝向你。
2. 把电源的HV导线接到正面。
3. 把MV机器接到其余五个面之一。
4. 打开界面，选择降压、升压或红石控制。
5. 用扳手右键点击变压器，转动正面。

## 注意

- 升压模式下，EU从MV面输入，以HV从正面输出。
- 每 tick 最多转送 4 个低压侧满包，即 512 EU/t（降压时送出 4 个低压包，升压时送出 1 个高压包）。电源更大时并联多台变压器。

> **警告：** 输入超过输入侧电压等级时，变压器爆炸。

## 配方

<RecipesFor id="mio_icif:wiring/transformer_mv_hv" fallbackText="-" />
