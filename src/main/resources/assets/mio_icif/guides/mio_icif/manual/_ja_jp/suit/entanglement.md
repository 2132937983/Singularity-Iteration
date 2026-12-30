---
navigation:
  title: "カップリング"
  icon: mio_icif:module/item_module_entanglement_relay
  parent: suit/index.md
  position: 4
---

# カップリング

あるユニットの出力が、別のユニットの入力になる。両方が稼働していれば自動で連動する。設定は要らない。

- 矢印は信号の向きを示す。
- カップリングの結果が、別のカップリングの入力になることはない。
- 2 台は別の部位にあってもよい。ナノでも量子でもよい。
- 「スーツ」ページと武装庫が、今のカップリングを示す。

| カップリング | ユニット | 働き |
|---|---|---|
| 予測誘導 | <ItemLink id="mio_icif:module/item_module_behavior_predictor" /> → <ItemLink id="mio_icif:module/item_module_smart_guidance" /> | 誘導弾が目標の行き先へ飛ぶ。毎 tick の旋回 +4 度、ロック +2。 |
| 脅威透視 | <ItemLink id="mio_icif:module/item_module_threat_sensor" /> → <ItemLink id="mio_icif:module/item_module_entity_esp" /> | あなたを狙う生物が壁越しに赤く光り、攻撃までの秒読みが輪で出る。 |
| 爆心予報 | <ItemLink id="mio_icif:module/item_module_threat_sensor" /> → <ItemLink id="mio_icif:module/item_module_behavior_predictor" /> | 起こる爆発の半径を球で示し、矢印が逃げ道を指す。 |
| 地脈ホロ | <ItemLink id="mio_icif:module/item_module_ore_scanner" /> → <ItemLink id="mio_icif:module/item_module_holomap" /> | 見つけた鉱石がホロマップと戦術マップに出る。 |
| 艦隊データリンク | <ItemLink id="mio_icif:module/item_module_entanglement_relay" /> → <ItemLink id="mio_icif:module/item_module_entity_esp" /> | 僚機が見た敵が HUD に出る。僚機はあなたが狙う生物を先に攻撃する。 |
| 共鳴偏向 | <ItemLink id="mio_icif:module/item_module_deflector" /> → <ItemLink id="mio_icif:module/item_module_resonance_field" /> | シールドが止めたダメージの一部が共振になる。満ちると周囲の敵対生物へ弾ける。 |
| 位相反撃 | <ItemLink id="mio_icif:module/item_module_phase_modulator" /> → <ItemLink id="mio_icif:module/item_module_deflector" /> | 位相シフト中にすり抜けたダメージが、終わる時に衝撃波になる。 |
| 残像欺瞞 | <ItemLink id="mio_icif:module/item_module_phase_jump_drive" /> → <ItemLink id="mio_icif:module/item_module_behavior_predictor" /> | 転移の始点に囮が残り、狙っていた生物が 2 秒間そこへ向かう。 |
| 運動量蓄積 | <ItemLink id="mio_icif:module/item_module_kinetic_mesh" /> → <ItemLink id="mio_icif:module/item_module_myofiber" /> | メッシュが 8 ダメージを吸うと、次のダッシュは熱を出さず 2 ブロック伸びる。 |
| 着地回生 | <ItemLink id="mio_icif:module/item_module_shock_gel" /> → <ItemLink id="mio_icif:module/item_module_micro_capacitor" /> | 着地でブーツが使った電力の一部が戻る。落下 1 ブロックにつき 200 EU、使った分まで。 |
| 冷放射 | <ItemLink id="mio_icif:module/item_module_thermoregulator" /> → <ItemLink id="mio_icif:module/item_module_optical_camo" /> | 光学迷彩の発熱が 30% 減る。 |
| ノイズ指紋 | <ItemLink id="mio_icif:module/item_module_recon_cloud" /> → <ItemLink id="mio_icif:module/item_module_emp_emitter" /> | 偵察雲が映した生物には、EMP が半径の 1.5 倍まで届く。 |
| 奇襲 | <ItemLink id="mio_icif:module/item_module_threat_sensor" /> → <ItemLink id="mio_icif:module/item_module_optical_camo" /> | 迷彩からの最初の一撃は、あなたを狙っていない生物に +40% のダメージ。 |

## 数値

- 共振偏向は、防いだダメージの 0.25 倍を蓄える。8 に達すると 4 ブロック内で炸裂する。
- 位相反撃が返すダメージは最大 20。
- デコイは 2 秒残る。

サーバー設定（QuantumSuit 節）に、カップリングごとのスイッチがある。炸裂がプレイヤーに当たるのは PvP がオンのときだけだ。
