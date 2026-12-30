---
navigation:
  title: "耦合"
  icon: mio_icif:module/item_module_entanglement_relay
  parent: suit/index.md
  position: 4
---

# 耦合

一台单元的输出正好是另一台单元的输入。两台都在运行时，它们自动配合，不用设置。

- 箭头表示信号的方向。
- 耦合的结果不会再成为另一项耦合的输入。
- 两台单元可以装在不同的甲片上，纳米或量子都行。
- “战甲”页与武装库会列出你的战甲有哪些耦合。

| 耦合 | 单元 | 作用 |
|---|---|---|
| 预测诱导 | <ItemLink id="mio_icif:module/item_module_behavior_predictor" /> → <ItemLink id="mio_icif:module/item_module_smart_guidance" /> | 诱导弹飞向目标将要到达的位置，每刻多转 4 度，多锁定 2 个生物。 |
| 威胁透视 | <ItemLink id="mio_icif:module/item_module_threat_sensor" /> → <ItemLink id="mio_icif:module/item_module_entity_esp" /> | 追猎你的生物透过墙壁发红光，圆环倒数其攻击到达的时间。 |
| 爆心预报 | <ItemLink id="mio_icif:module/item_module_threat_sensor" /> → <ItemLink id="mio_icif:module/item_module_behavior_predictor" /> | 即将发生的爆炸以球体显示半径，箭头指出撤离方向。 |
| 地脉全息 | <ItemLink id="mio_icif:module/item_module_ore_scanner" /> → <ItemLink id="mio_icif:module/item_module_holomap" /> | 扫描到的矿石显示在全息地图与战术地图中。 |
| 舰队数据链 | <ItemLink id="mio_icif:module/item_module_entanglement_relay" /> → <ItemLink id="mio_icif:module/item_module_entity_esp" /> | 僚机看到的敌人显示在你的 HUD 上，它们优先攻击你瞄准的生物。 |
| 共振偏转 | <ItemLink id="mio_icif:module/item_module_deflector" /> → <ItemLink id="mio_icif:module/item_module_resonance_field" /> | 护盾挡下的一部分伤害蓄积成共振，蓄满时向周围的敌对生物爆发。 |
| 相位反击 | <ItemLink id="mio_icif:module/item_module_phase_modulator" /> → <ItemLink id="mio_icif:module/item_module_deflector" /> | 相位偏移期间穿过你的伤害在结束时化为冲击波放出。 |
| 残像诱饵 | <ItemLink id="mio_icif:module/item_module_phase_jump_drive" /> → <ItemLink id="mio_icif:module/item_module_behavior_predictor" /> | 跃迁在出发点留下诱饵，追猎你的生物会在 2 秒内走向它。 |
| 动量蓄积 | <ItemLink id="mio_icif:module/item_module_kinetic_mesh" /> → <ItemLink id="mio_icif:module/item_module_myofiber" /> | 装甲网吸收 8 点伤害后，下一次冲刺不升温，并多出 2 格。 |
| 落地回收 | <ItemLink id="mio_icif:module/item_module_shock_gel" /> → <ItemLink id="mio_icif:module/item_module_micro_capacitor" /> | 靴子缓冲落地花的电会回来一部分：每下落一格 200 EU，不超过花掉的量。 |
| 冷辐射 | <ItemLink id="mio_icif:module/item_module_thermoregulator" /> → <ItemLink id="mio_icif:module/item_module_optical_camo" /> | 光学迷彩的升温减少 30%。 |
| 噪声指纹 | <ItemLink id="mio_icif:module/item_module_recon_cloud" /> → <ItemLink id="mio_icif:module/item_module_emp_emitter" /> | 侦察云照出的生物，在 1.5 倍半径内也会被 EMP 命中。 |
| 伏击 | <ItemLink id="mio_icif:module/item_module_threat_sensor" /> → <ItemLink id="mio_icif:module/item_module_optical_camo" /> | 迷彩中对没有盯着你的生物，第一击伤害 +40%。 |

## 数值

- 共振偏转蓄积挡下伤害的 0.25 倍。蓄到 8 时，在 4 格内爆发。
- 相位反击最多放出 20 点伤害。
- 诱饵停留 2 秒。

服务器配置里每项耦合都有开关（QuantumSuit 一节）。只有开启 PvP 时，爆发才会命中玩家。
