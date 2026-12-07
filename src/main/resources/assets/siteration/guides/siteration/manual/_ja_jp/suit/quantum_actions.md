---
navigation:
  title: "量子アクション"
  icon: siteration:module/item_module_phase_jump_drive
  parent: suit/index.md
  position: 3
item_ids:
  - siteration:module/item_module_phase_jump_drive
  - siteration:module/item_module_phase_jump_drive_mk2
  - siteration:module/item_module_phase_modulator
  - siteration:module/item_module_phase_modulator_mk2
  - siteration:module/item_module_coherence_capacitor
  - siteration:module/item_module_entanglement_relay
  - siteration:module/item_module_deflector_mk2
  - siteration:module/item_module_behavior_predictor_mk2
  - siteration:module/item_quantum_bay_expander
---

# 量子アクション

0.1.10.0 から、量子スーツに能動アクションがある。アクションキー **V** と **B**（ナノバーストと同じキー）で使う。各キーの内容は奇点管理パネルで選ぶ：量子部位を選び、「量子コア」の下の 2 つのキー行を使う。初期設定では、身に着けている最初の 2 つのアクションが割り当てられる。

## コヒーレンス

アクションは **コヒーレンス** で払う。照準まわりのリングに表示される（0〜100）。最後のアクションから 1.5 秒後に毎秒 8 ずつ自動で回復し、スーツの EU を使う。
0 になるとコアが **デコヒーレンス** する：4 秒間どのアクションも使えず、展開中の力場は消え、バイザーが乱れ、センサーの更新が半分になる。

## アクション

| アクション | ユニット | コヒーレンス | クールダウン |
|---|---|---|---|
| 量子転移 | <ItemLink id="siteration:module/item_module_phase_jump_drive" /> | 25 | 1 チャージ 2.5 秒 |
| 位相シフト | <ItemLink id="siteration:module/item_module_phase_modulator" /> | 35 | 8 秒 |
| 力場展開 | <ItemLink id="siteration:module/item_module_deflector_mk2" /> | 15、以後毎秒 10 | 消えてから 6 秒 |
| 時間歪曲 | <ItemLink id="siteration:module/item_module_behavior_predictor_mk2" /> | 60 | 25 秒 |
| 一斉射撃 | <ItemLink id="siteration:module/item_module_entanglement_relay" /> | 20 | 10 秒 |

- **量子転移：** 視線の先へ最大 12 ブロック瞬間移動する（Mk.II：20 ブロック、2 チャージ）。壁は抜けられない：目・腰・足の高さから着地点まで遮るものがなく、着地点に体が収まる必要がある。転移直後は落下ダメージを受けない。
  チャージがありコヒーレンスが足りるとき、着地点の地面に淡い紫の輪、頭の高さに小さな紫のひし形が表示される（自分にだけ見える）。着地点もチャージもないときは表示されない。遮られたときは、紫の波紋が目の前から障害物まで走って砕ける。Mk.II は転移の光線の上下に金の線が一本ずつ入り、着地の衝撃輪の外に金の輪が広がる。使ったチャージが戻ると小さく鳴り、ホットバー横のチャージ点が光る。
- **位相シフト：** 1 秒間（Mk.II：1.5 秒）、生物の攻撃・投射物・爆発がすり抜ける。その間は攻撃も採掘もできない。溶岩・火・溺水・奈落のダメージは受ける。Mk.II は解除時に衝撃波を放つ。
  何かがすり抜けると、ホログラムに紫と青の波紋が広がり、一瞬二重にずれる。矢はくねりながら抜け、歪んだ紫の軌跡を残し、うつろな唸りが鳴る。最後の 0.3 秒は体が実体へ明滅して戻り、白い輪が中心へ縮み、自分にだけ短い上昇音が聞こえる。Mk.II は金色の螺旋が一本増える。一人称では腕もホログラムの格子に明滅する。
- **力場展開：** 押すと半径 4 ブロックのドームが張られ、もう一度押すと消える。敵の投射物は空中で止まり、ドームが消えると落ちる。火の玉はドームで破裂する。敵対生物は外へ押し出される。
  生物が押し出されると、触れた場所に小さな六角形の網目が光り、白い閃光と火花が出る。火の玉はドーム上でオレンジの光とともに破裂し、オレンジと白の波紋が広がり、火の粉と煙が出る。コヒーレンスが残り 1 秒分を切ると、ドームが琥珀色になって点滅し、コヒーレンスバーも琥珀色になり、自分にだけ警告音が鳴る。0.4 秒分を切ると点滅と警告音が速くなる。何かを止めたときは、画面のその側の縁が青く光り、照準の外の短い弧がその方向を指す。
- **時間歪曲：** 4 秒間、10 ブロック以内の敵対生物の移動が 70% 遅くなり（ボスは半分）、その投射物は 4 分の 1 の速さになる。自分は 20% 速く動ける。ゲームの時計は全員で 1 つなので、これは範囲内だけの減速である。サーバー設定（シングルプレイ専用、初期値オフ）で、ゲーム全体を遅くすることもできる。
  発動時、金色の時計の波が地面を走り、文字盤の針が素早く逆回転してから通常の速さに戻り、鐘が鳴る。減速した敵対生物は淡い紫の残像を引き、自分が走るときも淡い残像が残る。投射物が入ってくると境界に紫の波紋が広がり、沈んでいく唸りが鳴り、その後は紫の光に包まれてゆっくり漂う。最後の 3 秒は毎秒チクタクと鳴り（最後の半秒は速く、自分にだけ聞こえる）、最後の 1.2 秒は泡が明滅する。終了時は泡が内側へ縮んで紫の光点に砕け、中心に白い輪が広がり、解放された投射物は白い加速線を引く。
- **一斉射撃：** 同じディメンションの全僚機が、スマート誘導のロック目標（なければ視線の先の生物）へ撃つ。全弾が同時に着弾するよう発射時刻が調整される。0.1.11.303 から各僚機のダメージは手の武器で変わる：鉄の剣か弓で設定値（既定 8）、他の武器はその比率で ×0.5〜×2.5。
  命令時、胸から青緑の輪が広がり、糸が僚機へ一本ずつ伸びる。つながった僚機は目が光り小さく鳴る。射程外の僚機には赤い糸が途中まで伸びて切れ、参加しないことがわかる。着弾の瞬間、全目標の間に青い線が光り、各目標に大きな十字の星と紫の輪が出て、画面が揺れ低い重い音が鳴る。照準の下に「同期命中 ×N」が出て、倒したときはもう一度鳴る。凍結斉射の弾は金色で、カウントダウンの輪は時計の文字盤になる。目標がないときは淡い青の扇が前を走査し、僚機がいないときは胸から伸びた糸がほどける。

Mk.I の量子偏向器と行動予測器は従来の効果のまま。Mk.II でアクションが加わる。他プレイヤーへの効果は PvP が有効なときだけ（サーバー設定 QuantumSuit にアクションごとのスイッチがある）。

## コンボとシナジー

0.1.10.1 から、アクションは連鎖コンボ（量子トンネル、凍結斉射、静止弾幕）になり、量子ユニットの組をもつれで結んでシナジーを得られる。スーツ計算機には演算帯域もある。「もつれとシナジー」を参照。

## 拡張ベイ

<ItemLink id="siteration:module/item_quantum_bay_expander" /> を量子部位と一緒に汎用スーツ改造台のユニットスロットに入れる。部位のユニット枠が 1 つ増える：ヘルメット 5、チェスト 4、レギンス 3、ブーツ 3。取り外しはできない。拡張していない部位は従来の枠数のまま。

## コヒーレンスキャパシタ

<ItemLink id="siteration:module/item_module_coherence_capacitor" />（レギンスかブーツ）はコヒーレンスの上限を 50 増やし、回復を 25% 速くする。

## レシピ

<RecipesFor id="siteration:module/item_module_phase_jump_drive" fallbackText="-" />

<RecipesFor id="siteration:module/item_module_phase_jump_drive_mk2" fallbackText="-" />

<RecipesFor id="siteration:module/item_module_phase_modulator" fallbackText="-" />

<RecipesFor id="siteration:module/item_module_phase_modulator_mk2" fallbackText="-" />

<RecipesFor id="siteration:module/item_module_coherence_capacitor" fallbackText="-" />

<RecipesFor id="siteration:module/item_module_entanglement_relay" fallbackText="-" />

<RecipesFor id="siteration:module/item_module_deflector_mk2" fallbackText="-" />

<RecipesFor id="siteration:module/item_module_behavior_predictor_mk2" fallbackText="-" />

<RecipesFor id="siteration:module/item_quantum_bay_expander" fallbackText="-" />
