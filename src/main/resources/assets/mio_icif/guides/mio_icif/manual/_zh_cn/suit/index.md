---
navigation:
  title: "量子套装升级"
  icon: mio_icif:armor/item_armor_quantum_helmet
  parent: index.md
  position: 5
item_ids:
  - mio_icif:armor/item_armor_quantum_helmet
  - mio_icif:armor/item_armor_quantum_chestplate
  - mio_icif:armor/item_armor_quantum_leggings
  - mio_icif:armor/item_armor_quantum_boots
---

# 量子套装升级

量子套装可以安装升级单元。每个单元增加一项传感或防御功能。
通用套装改装台负责安装和拆卸单元。自 0.1.8.5 起纳米套装也可以安装单元（见“纳米套装单元”）。
每个部件的单元位数量固定：头盔4，胸甲3，护腿2，靴子2。
量子扩展槽可以为每个部件增加一个单元槽（见“量子行动”）。
两个量子单元可以纠缠以获得协同；套装计算机有演算带宽（见“纠缠与协同”）。
装有量子纠缠中继器时，套装可以指挥僚机：指挥轮盘、命令、全息台（见[小队指挥](wingman_command.md)）。
HUD单元只在穿戴量子头盔时显示数据。头盔就是面罩。
每个已安装单元在装备控制台中增加一个开关。开关打开时单元才耗电。
纳米套装和量子套装会发光：灯光和电路线以发光色闪耀，电量低于一半变为琥珀色，低于四分之一变为红色；有缓慢的呼吸、在装甲片上流动的图案，电量低时还有心跳般的闪动。没电的部件是暗的。充有电的部件启用时（穿上、由武装库穿戴、从空电充电）光从胸口核心扩散开。光影包会把这种光当作自发光处理。客户端选项 suit_glow 和 suit_glow_strength，或装备控制台的外观页。
自 0.1.10.30 起量子套装也能像纳米套装一样设置配色（装备控制台→外观页→配色）：每个部件的装甲色和发光色。发光色也会为框架核心外装的发光部分上色。
普通模式下，套装也会表现出推力和重量，其他玩家同样看得到。喷气背包飞行时，背部单元的每个喷口下面有一段窄窄的驻波，穿着量子靴时脚底也有。推力越大，驻波越长。装着引力核心时没有东西喷出来，而是一圈圈光往上收。电力喷气背包是方形线圈逐个亮起。强化跳跃和重落地（3.5 格以上）会在地面推开一道波。疾跑时，量子护腿从小腿拖出光丝。客户端选项 motion_fx。
面罩玻璃（客户端选项 visor_glass 或外观页，默认关闭）：第一人称佩戴纳米或量子头盔时，有淡淡的边缘和彩色边纹、随转头滑动的反光、雨中的水滴，头盔几乎没电时出现裂纹。特殊机动悬停时第一人称可以看到自己掌心的推进器；用能量武器射击时，该手的护手会闪亮。
自 0.1.10.32 起：量子装甲吸收攻击时（有无偏导护盾都会），光从受击点沿套装扩散，图案取决于技术：量子装甲是波，纳米装甲是元胞，电力装甲是方格。武装库扣上一次换装的最后一个部件时，套装启动：光从胸口核心扩散，一道光环从核心放出，面罩从中央向两侧亮起（头盔启用时和你的 HUD 启动时面罩也会这样亮起）。飞行时背部排气口滑开并发光；疾跑时肩甲稍稍向后滑动。装备控制台的外观页在窗口旁以 3D 显示你的套装（拖动旋转、滚轮缩放）；在配色页它穿着你正在设置的颜色，颜色改变时扫描线从上到下扫过。远处的特效会简化（客户端选项 hit_ripple、suit_gimmicks、fx_lod、fx_budget）。

自 0.1.11.289 起，第一人称能感到套装上身：每穿上一件纳米或量子部件，屏幕那一侧边缘涌进一道带战甲图案的波、镜头往下一沉（靴子在下边，腿甲在下边和两侧下半，胸甲四周并让视野收一下，头盔在上边）。穿齐一整套或戴上套装头盔时套装开机：新戴上的头盔先上下合拢变黑（“密封”），再随面罩开机打开；左侧自检画出一个人形，四件部件各是一条光栅，接着是能量和护盾，然后每个已装单元逐个上线，它在 HUD 上的显示也在那一刻才亮起；最后显示“量子套装 上线”。3 秒内挨过打时只跑短版：不黑屏、不出清单，单元一起亮。客户端选项 visor_boot 可以关掉开机（每件的冲击保留）。

| 单元 | 适用部位 | 功耗 |
|---|---|---|
| <ItemLink id="mio_icif:module/item_module_ore_scanner" /> | 靴子 / 护腿 | 24 EU/t（开启时） |
| <ItemLink id="mio_icif:module/item_module_grid_telemetry" /> | 护腿 / 头盔 | 4 EU/t（开启时） |
| <ItemLink id="mio_icif:module/item_module_entity_esp" /> | 头盔 | 12 EU/t（开启时） |
| <ItemLink id="mio_icif:module/item_module_ballistic" /> | 头盔 | 4 EU/t（开启时） |
| <ItemLink id="mio_icif:module/item_module_blast_warning" /> | 胸甲 / 头盔 | 2 EU/t（开启时） |
| <ItemLink id="mio_icif:module/item_module_behavior_predictor" /> | 头盔 | 8 EU/t（开启时） |
| <ItemLink id="mio_icif:module/item_module_holomap" /> | 头盔 | 10 EU/t（开启时） |
| <ItemLink id="mio_icif:module/item_module_threat_sensor" /> | 胸甲 | 6 EU/t（开启时） |
| <ItemLink id="mio_icif:module/item_module_deflector" /> | 胸甲 | 护盾 20 点，每回充 1 点 4000 EU |
| <ItemLink id="mio_icif:module/item_module_phase_jump_drive" /> | 护腿 / 靴子 | 行动：量子跃迁（相干度） |
| <ItemLink id="mio_icif:module/item_module_phase_modulator" /> | 胸甲 | 行动：相位偏移（相干度） |
| <ItemLink id="mio_icif:module/item_module_entanglement_relay" /> | 胸甲 / 护腿 | 行动：纠缠齐射（相干度） |
| <ItemLink id="mio_icif:module/item_module_coherence_capacitor" /> | 护腿 / 靴子 | 被动：相干度上限 +50 |
| <ItemLink id="mio_icif:module/item_module_compute_core" /> | 胸甲 / 护腿 | 开启时 6 EU/t；带宽 +8 QB，链接 +1 |

<SubPages id="suit/index.md" icons={true} />
