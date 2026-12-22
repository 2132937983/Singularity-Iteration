---
navigation:
  title: "量子アクション"
  icon: mio_icif:module/item_module_phase_jump_drive
  parent: suit/index.md
  position: 3
item_ids:
  - mio_icif:module/item_module_phase_jump_drive
  - mio_icif:module/item_module_phase_jump_drive_mk2
  - mio_icif:module/item_module_phase_modulator
  - mio_icif:module/item_module_phase_modulator_mk2
  - mio_icif:module/item_module_coherence_capacitor
  - mio_icif:module/item_module_entanglement_relay
  - mio_icif:module/item_module_deflector_mk2
  - mio_icif:module/item_module_behavior_predictor_mk2
  - mio_icif:module/item_quantum_bay_expander
---

# 量子アクション

0.1.10.0 から、量子スーツに能動アクションがある。アクションキー **V** と **B**（ナノバーストと同じキー）で使う。各キーの内容は奇点管理パネルで選ぶ：量子部位を選び、「量子コア」の下の 2 つのキー行を使う。初期設定では、身に着けている最初の 2 つのアクションが割り当てられる。

## コヒーレンス

アクションは **コヒーレンス** で払う。ホットバーの左の光の格子に表示される（0〜100）。コヒーレンスが高いほど模様が鮮明になる。最後のアクションから 1.5 秒後に毎秒 8 ずつ自動で回復し、スーツの EU を使う。
0 になるとコアが **デコヒーレンス** する：4 秒間どのアクションも使えず、展開中の力場は消え、バイザーが乱れ、センサーの更新が半分になる。

## アクション

| アクション | ユニット | コヒーレンス | クールダウン |
|---|---|---|---|
| 量子転移 | <ItemLink id="mio_icif:module/item_module_phase_jump_drive" /> | 25 | 1 チャージ 2.5 秒 |
| 位相シフト | <ItemLink id="mio_icif:module/item_module_phase_modulator" /> | 35 | 8 秒 |
| 力場展開 | <ItemLink id="mio_icif:module/item_module_deflector_mk2" /> | 15、以後毎秒 10 | 消えてから 6 秒 |
| 時間歪曲 | <ItemLink id="mio_icif:module/item_module_behavior_predictor_mk2" /> | 60 | 25 秒 |
| 一斉射撃 | <ItemLink id="mio_icif:module/item_module_entanglement_relay" /> | 20 | 10 秒 |

- **量子転移：** 視線の先へ最大 12 ブロック瞬間移動する（Mk.II：20 ブロック、2 チャージ）。壁は抜けられない：目・腰・足の高さから着地点まで遮るものがなく、着地点に体が収まる必要がある。転移直後は落下ダメージを受けない。
  チャージがあるとき、地面の淡い印が着地点を示す（自分だけに見える）。体が細い隙間に縮んで消える。光は壁に入った波のように、道に沿って弱まる。もう一方の端で輪が集まり、体を作り直す。遮られると、波紋が障害物へ走る。
- **位相シフト：** 1 秒間（Mk.II：1.5 秒）、生物の攻撃・投射物・爆発がすり抜ける。その間は攻撃も採掘もできない。溶岩・火・溺水・奈落のダメージは受ける。Mk.II は解除時に衝撃波を放つ。
  光の円盤が体を通り、後ろの光を曲げる輪郭だけが残る。すり抜けたものは体の両側に輪を残す。自分には世界が青白く冷たく見える。最後の 0.3 秒に体が明滅して戻り、短い上昇音が聞こえる。
- **力場展開：** 押すと半径 4 ブロックのドームが張られ、もう一度押すと消える。敵の投射物は空中で止まり、ドームが消えると落ちる。火の玉はドームで破裂する。敵対生物は外へ押し出される。
  ドームは定在波で、細かい模様は毎回違う。攻撃を止めた場所には小さな円盤が残る。コヒーレンスが残り 1 秒分を切ると、模様がぼやけて赤くなり、警告音が鳴る。ドームが何かを止めると、視野の縁の印がその方向を指す。
- **時間歪曲：** 4 秒間、10 ブロック以内の敵対生物の移動が 70% 遅くなり（ボスは半分）、その投射物は 4 分の 1 の速さになる。自分は 20% 速く動ける。ゲームの時計は全員で 1 つなので、これは範囲内だけの減速である。サーバー設定（シングルプレイ専用、初期値オフ）で、ゲーム全体を遅くすることもできる。
  範囲内のすべてが、ほとんど止まった波の中に入る。波が伸びるので、模様は広く赤みを帯びる。地面の波が範囲の境界を示す。最後の 3 秒は毎秒チクタクと鳴る。終わると泡が中心へ閉じ、投射物が再び飛ぶ。
- **一斉射撃：** 同じディメンションの全僚機が、スマート誘導のロック目標（なければ視線の先の生物）へ撃つ。全弾が同時に着弾するよう発射時刻が調整される。0.1.11.303 から各僚機のダメージは手の武器で変わる：鉄の剣か弓で設定値（既定 8）、他の武器はその比率で ×0.5〜×2.5。
  自分と各僚機の間に光の糸が1本ずつ伸び、同じパルスが両端から同時に走る。射程外の僚機への糸は途中で切れる。全弾が同じ瞬間に着弾し、各目標に同じ波が立つ。照準の下に「同期命中 ×N」が出る。

Mk.I の量子偏向器と行動予測器は従来の効果のまま。Mk.II でアクションが加わる。他プレイヤーへの効果は PvP が有効なときだけ（サーバー設定 QuantumSuit にアクションごとのスイッチがある）。

## コンボとシナジー

0.1.10.1 から、アクションは連鎖コンボ（量子トンネル、凍結斉射、静止弾幕）になり、量子ユニットの組をもつれで結んでシナジーを得られる。スーツ計算機には演算帯域もある。「もつれとシナジー」を参照。

## 拡張ベイ

<ItemLink id="mio_icif:module/item_quantum_bay_expander" /> を量子部位と一緒に汎用スーツ改造台のユニットスロットに入れる。部位のユニット枠が 1 つ増える：ヘルメット 5、チェスト 4、レギンス 3、ブーツ 3。取り外しはできない。拡張していない部位は従来の枠数のまま。

## コヒーレンスキャパシタ

<ItemLink id="mio_icif:module/item_module_coherence_capacitor" />（レギンスかブーツ）はコヒーレンスの上限を 50 増やし、回復を 25% 速くする。

## レシピ

<RecipesFor id="mio_icif:module/item_module_phase_jump_drive" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_phase_jump_drive_mk2" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_phase_modulator" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_phase_modulator_mk2" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_coherence_capacitor" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_entanglement_relay" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_deflector_mk2" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_behavior_predictor_mk2" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_quantum_bay_expander" fallbackText="-" />
