---
navigation:
  title: "量子スーツ：コヒーレンス"
  icon: mio_icif:module/item_module_phase_jump_drive
  parent: suit/index.md
  position: 3
item_ids:
  - mio_icif:module/item_quantum_bay_expander
---

# 量子スーツ：コヒーレンス

量子スーツの指標は**コヒーレンス**だけだ。アクションがそれを使い、スーツが EU で回復する。

## コヒーレンス

- スーツは 100 のコヒーレンスを持てる。コヒーレンスキャパシタが上限を増やす。
- 最後のアクションから 1.5 秒後に回復が始まる。毎秒 8、1 ポイント 2,500 EU。
- **デコヒーレンス**：0 になると全アクションが 4 秒止まり、展開中の力場が消える。

## アクション

| アクション | ユニット | コヒーレンス | クールダウン |
|---|---|---|---|
| 量子転移 | <ItemLink id="mio_icif:module/item_module_phase_jump_drive" /> | 25 | 1 回分 2.5 秒 |
| 位相シフト | <ItemLink id="mio_icif:module/item_module_phase_modulator" /> | 35 | 8 秒 |
| 力場展開 | <ItemLink id="mio_icif:module/item_module_deflector_mk2" /> | 15、その後毎秒 10 | 6 秒 |
| 時間歪曲 | <ItemLink id="mio_icif:module/item_module_behavior_predictor_mk2" /> | 60 | 25 秒 |
| 一斉射撃 | <ItemLink id="mio_icif:module/item_module_entanglement_relay" /> | 20 | 10 秒 |

- **量子転移**：見ている地点へ跳ぶ。壁は抜けない。段階が上がると距離と回数が増える。
- **位相シフト**：攻撃・飛び道具・爆発がすり抜ける。その間は攻撃も採掘もできない。
- **力場展開**：半径 4 ブロックのドーム。敵弾は中で止まり、敵対生物は外に出る。もう一度押すと閉じる。
- **時間歪曲**：10 ブロック内の敵対生物が 70% 遅くなり、その弾は 4 分の 1 の速さになる。ボスは半分だけ遅くなる。
- **一斉射撃**：この次元の全僚機が、同じ瞬間に目標へ命中させる。

力場展開と時間歪曲にはレベル 2 が要る。主周波は Mk.I ユニットをその段階にできる。

## コンボ

- **量子トンネル**：転移から 1 秒以内の位相シフトは半分で済む。
- **凍結斉射**：自分の時間歪曲の中で斉射すると、遅くなった生物最大 8 体に同時に当たり、ダメージは 1.5 倍。
- **静止弾幕**：キーで力場を閉じると、中の弾がそれぞれの射手へ飛んで戻る。

## 食甚

量子部位 4 つと、高度推進コアか重力子防壁を備えたスーツが日食スーツだ。

- 超過使用をしても、すぐにはデコヒーレンスにならない。8 秒間はコヒーレンスを使わず、クールダウンが半分になり、全分野が共振する。
- その後 12 秒間デコヒーレンスになる。次の食甚は、前回の開始から 60 秒後に使える。

## レシピ

<RecipesFor id="mio_icif:module/item_quantum_bay_expander" fallbackText="-" />
