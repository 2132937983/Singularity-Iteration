---
navigation:
  title: "ナノスーツと量子スーツ"
  icon: mio_icif:armor/item_armor_quantum_helmet
  parent: index.md
  position: 5
item_ids:
  - mio_icif:armor/item_armor_quantum_helmet
  - mio_icif:armor/item_armor_quantum_chestplate
  - mio_icif:armor/item_armor_quantum_leggings
  - mio_icif:armor/item_armor_quantum_boots
---

# ナノスーツと量子スーツ

ナノスーツと量子スーツにはユニットを取り付ける。ユニットは部位の中で働く機械だ。

## 取り付けと稼働

- **取り付け**：部位は、その場所に合うユニットをすべて 1 台ずつ持てる。
- **稼働**：部位のベイが同時に動く数を決める。残りは格納する。
- **編成**：稼働するユニットの 4 つの組み合わせ。[編成と主周波](schemes.md)を参照。
- 仕事のないユニットは待機し、電力を使わない。
- 同じユニットが 2 つの部位にあっても、働くのは 1 回だけで、高い段階で数える。

| 部位 | ベイ（ナノ） | ベイ（量子） |
|---|---|---|
| ヘルメット | 4 | 4 |
| チェストプレート | 6 | 3 |
| レギンス | 4 | 2 |
| ブーツ | 4 | 2 |

- <ItemLink id="mio_icif:module/item_nano_lattice_densifier" /> はナノ部位のベイを 2 増やす。2 回まで。
- <ItemLink id="mio_icif:module/item_quantum_bay_expander" /> は量子部位のベイを 1 増やす。1 回だけ。
- <ItemLink id="mio_icif:module/item_living_nano_lining" /> は量子部位に、ナノユニット用の 4 の内ベイを与える。

## 手順

1. 部位を <ItemLink id="mio_icif:producer/block_armory" /> に入れ、「改装」ページを開く。
2. 部位をクリックし、ユニットを下のスロットに入れる。
3. 比較を読む。数値、カップリング、格納するユニットが出る。
4. 「装着」を押し、部位を取り出す。
5. 管理パネルの「スーツ」ページで、何が動き、なぜ止まっているかを見る。

古いワールドの <ItemLink id="mio_icif:producer/block_quantum_modification_station" /> も同じ働きをするが、今はレシピがない。

## ユニット

| ユニット | 部位 | ベイ（ナノ） | ベイ（量子） | 分野 | 消費電力 |
|---|---|---|---|---|---|
| <ItemLink id="mio_icif:module/item_module_ore_scanner" /> | レギンス / ブーツ | - | 1 | 工事 | 24 EU/t |
| <ItemLink id="mio_icif:module/item_module_grid_telemetry" /> | ヘルメット / レギンス | - | 1 | 工事 | 4 EU/t |
| <ItemLink id="mio_icif:module/item_module_entity_esp" /> | ヘルメット | - | 1 | 洞察 | 12 EU/t |
| <ItemLink id="mio_icif:module/item_module_behavior_predictor" /> | ヘルメット | - | 1 | 洞察 | 8 EU/t |
| <ItemLink id="mio_icif:module/item_module_holomap" /> | ヘルメット | - | 1 | 工事 | 10 EU/t |
| <ItemLink id="mio_icif:module/item_module_threat_sensor" /> | ヘルメット / チェストプレート | 1 | 1 | 洞察 | 6 EU/t |
| <ItemLink id="mio_icif:module/item_module_deflector" /> | チェストプレート | - | 1 | 防壁 | - |
| <ItemLink id="mio_icif:module/item_module_smart_guidance" /> | ヘルメット | - | 1 | 洞察 | 6 EU/t |
| <ItemLink id="mio_icif:module/item_module_resonance_field" /> | レギンス / ブーツ | - | 1 | 工事 | 2 EU/t |
| <ItemLink id="mio_icif:module/item_module_myofiber" /> | レギンス | 2 | 2* | 動勢 | 3 EU/t |
| <ItemLink id="mio_icif:module/item_module_thermoregulator" /> | チェストプレート / レギンス | 1 | 1* | 防壁 | 2 EU/t |
| <ItemLink id="mio_icif:module/item_module_emp_emitter" /> | ヘルメット / チェストプレート | 2 | 2* | 潜影 | 4 EU/t |
| <ItemLink id="mio_icif:module/item_module_optical_camo" /> | チェストプレート | 2 | 2* | 潜影 | 2 EU/t |
| <ItemLink id="mio_icif:module/item_module_toxin_filter" /> | ヘルメット / チェストプレート / レギンス | 1 | 1 | 防壁 | 1 EU/t |
| <ItemLink id="mio_icif:module/item_module_micro_capacitor" /> | ヘルメット / チェストプレート / レギンス / ブーツ | 1 | 1 | 工事 | - |
| <ItemLink id="mio_icif:module/item_module_shock_gel" /> | ブーツ | 1 | 1* | 動勢 | 1 EU/t |
| <ItemLink id="mio_icif:module/item_module_recon_cloud" /> | ヘルメット | 2 | 2* | 潜影 | - |
| <ItemLink id="mio_icif:module/item_module_kinetic_mesh" /> | チェストプレート | 2 | 2* | 防壁 | - |
| <ItemLink id="mio_icif:module/item_module_self_repair" /> | ヘルメット / チェストプレート / レギンス / ブーツ | 1 | 1 | 防壁 | - |
| <ItemLink id="mio_icif:module/item_module_phase_jump_drive" /> | レギンス / ブーツ | - | 1 | 動勢 | - |
| <ItemLink id="mio_icif:module/item_module_phase_modulator" /> | チェストプレート | - | 1 | 防壁 | - |
| <ItemLink id="mio_icif:module/item_module_coherence_capacitor" /> | レギンス / ブーツ | - | 1 | 連携 | - |
| <ItemLink id="mio_icif:module/item_module_entanglement_relay" /> | チェストプレート / レギンス | - | 1 | 連携 | - |
| <ItemLink id="mio_icif:module/item_module_compute_core" /> | チェストプレート / レギンス | - | 1 | 連携 | 6 EU/t |

\* このユニットは量子部位の内ベイを使う。両方のスーツに合うユニットは、どちらのベイでも 1 を使う。

Mk.II は 1 段高く働き、消費電力が 20% 少ない。共振段は Mk.II の上の段階だ。

## 以前のユニット

以前のユニット 9 種は、他のユニットの一部になった。消えた機能はない。

| 以前のユニット | 現在 |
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

古いスーツは、着るか武装庫で改装すると自動で変わる。スイッチ・エンチャント・色・コアは残る。2 つが 1 つになるときは良い方が残り、もう一方はアイテムで戻る。

## ナノから量子へ

ナノ部位から量子部位を作ると、両方に合うユニットは移る。他のユニットと格子高密度化材はアイテムで戻る。

<SubPages id="suit/index.md" icons={true} />
