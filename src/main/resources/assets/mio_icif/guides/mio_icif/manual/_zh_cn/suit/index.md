---
navigation:
  title: "纳米与量子战甲"
  icon: mio_icif:armor/item_armor_quantum_helmet
  parent: index.md
  position: 5
item_ids:
  - mio_icif:armor/item_armor_quantum_helmet
  - mio_icif:armor/item_armor_quantum_chestplate
  - mio_icif:armor/item_armor_quantum_leggings
  - mio_icif:armor/item_armor_quantum_boots
---

# 纳米与量子战甲

纳米战甲与量子战甲可以装入单元。单元是装在甲片里的机器。

## 装入与运行

- **装入**：一件甲片可以装入它这个部位能装的全部单元，每种一台。
- **运行**：甲片的舱容限制同时运行多少。其余单元收起。
- **方案**：四套运行编排之一。见[方案与主频](schemes.md)。
- 单元没有工作对象时待命，不耗电。
- 同一单元装在两件甲片上只生效一次，按较高的等级算。

| 甲片 | 舱容（纳米） | 舱容（量子） |
|---|---|---|
| 头盔 | 4 | 4 |
| 胸甲 | 6 | 3 |
| 护腿 | 4 | 2 |
| 靴子 | 4 | 2 |

- <ItemLink id="mio_icif:module/item_nano_lattice_densifier" /> 使纳米甲片的舱容 +2，最多两次。
- <ItemLink id="mio_icif:module/item_quantum_bay_expander" /> 使量子甲片的舱容 +1，一次。
- <ItemLink id="mio_icif:module/item_living_nano_lining" /> 给量子甲片一个 4 点的内舱，用来运行纳米单元。

## 使用步骤

1. 把甲片放入 <ItemLink id="mio_icif:producer/block_armory" />，打开“改装”页。
2. 点击甲片，把单元放入下方槽位。
3. 读对比：数值、耦合，以及会收起的单元。
4. 点“安装”，取回甲片。
5. 打开管理面板的“战甲”页，查看哪些单元在运行，以及停下的原因。

旧存档里的 <ItemLink id="mio_icif:producer/block_quantum_modification_station" /> 作用相同，但现在没有配方。

## 单元

| 单元 | 部位 | 舱容（纳米） | 舱容（量子） | 学科 | 耗电 |
|---|---|---|---|---|---|
| <ItemLink id="mio_icif:module/item_module_ore_scanner" /> | 护腿 / 靴子 | - | 1 | 工程 | 24 EU/t |
| <ItemLink id="mio_icif:module/item_module_grid_telemetry" /> | 头盔 / 护腿 | - | 1 | 工程 | 4 EU/t |
| <ItemLink id="mio_icif:module/item_module_entity_esp" /> | 头盔 | - | 1 | 洞察 | 12 EU/t |
| <ItemLink id="mio_icif:module/item_module_behavior_predictor" /> | 头盔 | - | 1 | 洞察 | 8 EU/t |
| <ItemLink id="mio_icif:module/item_module_holomap" /> | 头盔 | - | 1 | 工程 | 10 EU/t |
| <ItemLink id="mio_icif:module/item_module_threat_sensor" /> | 头盔 / 胸甲 | 1 | 1 | 洞察 | 6 EU/t |
| <ItemLink id="mio_icif:module/item_module_deflector" /> | 胸甲 | - | 1 | 壁垒 | - |
| <ItemLink id="mio_icif:module/item_module_smart_guidance" /> | 头盔 | - | 1 | 洞察 | 6 EU/t |
| <ItemLink id="mio_icif:module/item_module_resonance_field" /> | 护腿 / 靴子 | - | 1 | 工程 | 2 EU/t |
| <ItemLink id="mio_icif:module/item_module_myofiber" /> | 护腿 | 2 | 2* | 动势 | 3 EU/t |
| <ItemLink id="mio_icif:module/item_module_thermoregulator" /> | 胸甲 / 护腿 | 1 | 1* | 壁垒 | 2 EU/t |
| <ItemLink id="mio_icif:module/item_module_emp_emitter" /> | 头盔 / 胸甲 | 2 | 2* | 潜影 | 4 EU/t |
| <ItemLink id="mio_icif:module/item_module_optical_camo" /> | 胸甲 | 2 | 2* | 潜影 | 2 EU/t |
| <ItemLink id="mio_icif:module/item_module_toxin_filter" /> | 头盔 / 胸甲 / 护腿 | 1 | 1 | 壁垒 | 1 EU/t |
| <ItemLink id="mio_icif:module/item_module_micro_capacitor" /> | 头盔 / 胸甲 / 护腿 / 靴子 | 1 | 1 | 工程 | - |
| <ItemLink id="mio_icif:module/item_module_shock_gel" /> | 靴子 | 1 | 1* | 动势 | 1 EU/t |
| <ItemLink id="mio_icif:module/item_module_recon_cloud" /> | 头盔 | 2 | 2* | 潜影 | - |
| <ItemLink id="mio_icif:module/item_module_kinetic_mesh" /> | 胸甲 | 2 | 2* | 壁垒 | - |
| <ItemLink id="mio_icif:module/item_module_self_repair" /> | 头盔 / 胸甲 / 护腿 / 靴子 | 1 | 1 | 壁垒 | - |
| <ItemLink id="mio_icif:module/item_module_phase_jump_drive" /> | 护腿 / 靴子 | - | 1 | 动势 | - |
| <ItemLink id="mio_icif:module/item_module_phase_modulator" /> | 胸甲 | - | 1 | 壁垒 | - |
| <ItemLink id="mio_icif:module/item_module_coherence_capacitor" /> | 护腿 / 靴子 | - | 1 | 协同 | - |
| <ItemLink id="mio_icif:module/item_module_entanglement_relay" /> | 胸甲 / 护腿 | - | 1 | 协同 | - |
| <ItemLink id="mio_icif:module/item_module_compute_core" /> | 胸甲 / 护腿 | - | 1 | 协同 | 6 EU/t |

\* 这种单元占用量子甲片的内舱。两种战甲通用的单元在任一舱内占 1 点。

Mk.II 高一级工作，耗电减少 20%。谐振级是 Mk.II 之上的一级。

## 旧单元

九个旧单元现在是其他单元的一部分。没有任何功能消失。

| 旧单元 | 现在 |
|---|---|
| <ItemLink id="mio_icif:module/item_module_ballistic" /> | <ItemLink id="mio_icif:module/item_module_smart_guidance" /> |
| <ItemLink id="mio_icif:module/item_module_blast_warning" /> | <ItemLink id="mio_icif:module/item_module_threat_sensor" /> |
| <ItemLink id="mio_icif:module/item_module_thermal_camo" /> | <ItemLink id="mio_icif:module/item_module_optical_camo" /> |
| <ItemLink id="mio_icif:module/item_module_jammer" /> | <ItemLink id="mio_icif:module/item_module_emp_emitter" /> |
| <ItemLink id="mio_icif:module/item_module_gecko_setae" /> | <ItemLink id="mio_icif:module/item_module_shock_gel" /> |
| <ItemLink id="mio_icif:module/item_module_heat_sink_fins" /> | <ItemLink id="mio_icif:module/item_module_thermoregulator" /> |
| <ItemLink id="mio_icif:module/item_module_hydrophobic" /> | <ItemLink id="mio_icif:module/item_module_toxin_filter" /> |
| <ItemLink id="mio_icif:module/item_module_kinetic_generator" /> | <ItemLink id="mio_icif:module/item_module_micro_capacitor" /> |
| <ItemLink id="mio_icif:module/item_module_solar_skin" /> | <ItemLink id="mio_icif:module/item_module_micro_capacitor" /> |

旧版本的战甲在你穿上或在武装库改装时自动转换。开关、附魔、颜色与核心都保留。两个旧单元并成一个时，留下较好的，另一个作为物品退还。

## 纳米升级为量子

用纳米甲片合成量子甲片时，两种战甲通用的单元会转移过去。其余单元与晶格致密剂作为物品退还。

<SubPages id="suit/index.md" icons={true} />
