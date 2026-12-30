"""The prose of the suit pages of the manual (0.1.11.447): (English, Chinese, Japanese). Used by suit_manual.py.

{{units}} (and so on) is a table from the source, {=key@file} a number from a class or a config default, {=key@file/20} divided by 20.
"""

WORDS = {
    "function": ("Function", "功能", "機能"), "data": ("Data", "数据", "データ"), "item": ("Item", "项目", "項目"), "val": ("Value", "数值", "値"),
    "fits": ("Fits", "部位", "部位"), "suit": ("Suit", "战甲", "スーツ"), "both": ("Nano and quantum", "纳米与量子", "ナノと量子"),
    "nano": ("Nano, quantum with a Living Nano Lining", "纳米，或装有活体纳米内衬的量子甲片", "ナノ、または生体ナノインナーライニング付きの量子部位"),
    "quantum": ("Quantum", "量子", "量子"), "bay": ("Bay", "舱容", "ベイ"), "bay_n": ("Bay, nano", "舱容（纳米）", "ベイ（ナノ）"), "bay_q": ("Bay, quantum", "舱容（量子）", "ベイ（量子）"),
    "bay_nano": ("{0}", "{0}", "{0}"), "bay_quantum": ("1", "1", "1"), "bay_shared": ("{0} (quantum: 1)", "{0}（量子：1）", "{0}（量子：1）"),
    "discipline": ("Discipline", "学科", "分野"), "power": ("Power", "耗电", "消費電力"), "no_drain": ("none", "无持续耗电", "常時消費なし"),
    "works": ("Works", "何时工作", "働くとき"), "structural": ("always, part of the piece", "一直工作，是甲片的一部分", "常に。部位の一部"),
    "display": ("Display", "显示", "表示"), "visor": ("Needs a nano or quantum helmet", "需要纳米或量子头盔", "ナノか量子のヘルメットが必要"),
    "figure": ("Figure", "指标", "数値"), "mk1": ("Mk.I", "Mk.I", "Mk.I"), "mk2": ("Mk.II", "Mk.II", "Mk.II"), "resonant": ("Resonance", "谐振级", "共振段"),
    "burst_line": ("Action **{name}**: heat {heat}, cooldown {cool} s.", "行动 **{name}**：升温 {heat}，冷却 {cool} 秒。", "アクション **{name}**：熱 {heat}、クールダウン {cool} 秒。"),
    "couplings": ("Couplings", "耦合", "カップリング"), "colon": (": ", "：", "："), "open": (" (", "（", "（"), "close": (")", "）", "）"), "s": (" s", " 秒", " 秒"), "comma": (", ", "、", "、"),
    "before": ("Older units", "旧单元", "以前のユニット"),
    "before_line": ("This unit has all functions of {0}.", "这个单元包含 {0} 的全部功能。", "このユニットは {0} の機能をすべて持つ。"),
    "before_same": ("An old item still installs, as this unit. You can also craft it alone into the new item.", "旧物品仍可直接装入，装上就是这个单元。也可以单独合成，换成新物品。", "古いアイテムはそのまま取り付けでき、このユニットになる。単体でクラフトすると新しいアイテムになる。"),
    "recipe": ("Recipe", "配方", "レシピ"), "use": ("Procedure", "使用步骤", "手順"), "notes": ("Notes", "注意", "注意"), "look": ("What you see", "看得到的样子", "見え方"),
    "explosives": ("Detected explosives", "检测的爆炸物", "検知する爆発物"), "shots": ("Incoming shots", "来袭弹警告", "飛来する弾"), "link": ("Data link from level 2", "二级起的数据链", "レベル 2 からのデータリンク"),
    "unit": ("Unit", "单元", "ユニット"), "units": ("Units", "单元", "ユニット"), "old": ("Old unit", "旧单元", "以前のユニット"), "now": ("Now", "现在", "現在"),
    "scheme": ("Scheme", "方案", "編成"), "for": ("For", "用途", "用途"), "reflex": ("Reflex", "反射", "反射"), "does": ("What it does", "作用", "働き"), "default": ("At first", "初始", "初期"),
    "on": ("on", "开", "オン"), "off": ("off", "关", "オフ"), "coupling": ("Coupling", "耦合", "カップリング"), "action": ("Action", "行动", "アクション"), "heat": ("Heat", "升温", "熱"),
    "cooldown": ("Cooldown", "冷却", "クールダウン"), "coherence": ("Coherence", "相干度", "コヒーレンス"),
    "camo_heat": ("{0}, then {1} per second", "{0}，之后每秒 {1}", "{0}、その後毎秒 {1}"), "then": ("{0}, then {1} per second", "{0}，之后每秒 {1}", "{0}、その後毎秒 {1}"),
    "per_charge": ("{0} s per charge", "每次充能 {0} 秒", "1 回分 {0} 秒"),
}

DUTY = {
    "ALWAYS": ("always", "一直工作", "常に"), "MOVING": ("while you move", "你移动时", "移動中"),
    "CREATURES": ("with creatures near you", "附近有生物时", "近くに生物がいるとき"),
    "HOSTILES": ("with hostile creatures or explosives near you", "附近有敌对生物或爆炸物时", "近くに敵対生物か爆発物があるとき"),
    "AIMING": ("with a ranged weapon in your hand", "手持远程武器时", "遠距離武器を手に持つとき"),
    "GRID": ("with an EU grid near you", "附近有电网时", "近くに電網があるとき"),
    "HEAT": ("with heat in the suit, or in fire, lava or frost", "战甲有热量，或身处火焰、熔岩、冰冻时", "スーツに熱があるとき、または炎・溶岩・凍結の中"),
    "SURVEY": ("while you move or with creatures near you", "你移动或附近有生物时", "移動中、または近くに生物がいるとき"),
}

NOTES = {
    "ore_scanner": [("use", [
        ("1. Install the unit into quantum leggings or boots.", "1. 把单元装入量子护腿或靴子。", "1. ユニットを量子レギンスかブーツに取り付ける。"),
        ("2. Wear a suit helmet.", "2. 戴上战甲头盔。", "2. スーツのヘルメットをかぶる。"),
        ("3. Walk through the mining area and wait for the echo.", "3. 走过采矿区域，等待回波。", "3. 採掘場所を歩き、反響を待つ。"),
        ("4. Dig toward the ores that light up.", "4. 朝亮起的矿石挖掘。", "4. 光った鉱石へ掘り進む。")]),
        ("notes", [
        ("- A vein shows as one outline in the color of the ore, through rock. A tag shows the nearest place of each ore.", "- 一条矿脉显示为一个矿物颜色的轮廓，可透过岩石看到。标签写出每种矿物最近的一处。", "- 鉱脈は鉱石の色の輪郭 1 つで、岩越しに見える。タグは各鉱石の最も近い場所を示す。"),
        ("- From level 2 the management panel has the row Ore filter for this piece. A click changes the ore tag.", "- 二级起，管理面板里这件甲片多出“矿石筛选”一行。点击切换矿石标签。", "- レベル 2 から、管理パネルのこの部位に「鉱石フィルター」の行が出る。クリックで鉱石タグが替わる。")])],
    "grid_telemetry": [("use", [
        ("1. Look at a machine or a cable within reach of the unit.", "1. 看向读取距离内的机器或导线。", "1. 届く範囲の機械かケーブルを見る。"),
        ("2. Read the GRID panel at the left of the aim point.", "2. 读取准星左侧的“电网”面板。", "2. 照準の左の「電網」パネルを読む。"),
        ("3. Replace the cable when the panel is red and reads OVERLOAD.", "3. 面板变红并显示“过载”时更换导线。", "3. パネルが赤く「過負荷」と出たらケーブルを替える。")]),
        ("look", [
        ("- Each reading sends a yellow pulse along the connected cables. Only you see it. A larger flow makes it brighter.", "- 每次读取，一道黄色脉冲沿相连的导线跑开。只有自己看得到。流量越大越亮。", "- 読み取るたびに黄色のパルスが接続中のケーブルを走る。自分にだけ見える。流量が多いほど明るい。"),
        ("- The detail view shows the highest voltage tier of the chunk, and the EU it makes and uses in one tick.", "- 详细视图显示所在区块的最高电压等级，以及每刻发电与用电的 EU。", "- 詳細表示は、チャンクの最高の電圧Tierと、1 tick の発電量と消費量を示す。")])],
    "entity_esp": [("notes", [
        ("- A triangle is hostile, a diamond is neutral, a point is harmless, a circle is a player.", "- 三角形是敌对，菱形是中立，圆点是无害，圆圈是玩家。", "- 三角は敵対、ひし形は中立、点は無害、円はプレイヤー。"),
        ("- The creature at the aim point and each creature that hunts you show their name, distance and health.", "- 准星处的生物和每个追猎你的生物，会显示名称、距离与生命值。", "- 照準の生物と、あなたを狙う生物には、名前・距離・体力が出る。")])],
    "behavior_predictor": [("notes", [
        ("- A red line shows the aim axis of a creature that aims at you. Step out of it before the shot.", "- 红线是正在瞄准你的生物的瞄准轴。在它射击前离开这条线。", "- 赤い線は、あなたを狙う生物の照準の軸だ。撃たれる前に線から出る。"),
        ("- Codes: ATK melee, AIM ranged weapon, DET explosion, CAST spell, BEAM guardian, FIRE ghast, DIVE vex, AGGRO enderman.", "- 代码：ATK 近战，AIM 远程武器，DET 爆炸，CAST 法术，BEAM 守卫者，FIRE 恶魂，DIVE 恼鬼，AGGRO 末影人。", "- コード：ATK 近接、AIM 遠距離、DET 爆発、CAST 呪文、BEAM ガーディアン、FIRE ガスト、DIVE ヴェックス、AGGRO エンダーマン。"),
        ("- #1 to #3 rank the most dangerous creatures by hostility, damage and time to the attack.", "- #1 到 #3 按敌意、伤害和多快能攻击，排出最危险的生物。", "- #1〜#3 は、敵意・ダメージ・攻撃までの時間で最も危険な生物を並べる。")]),
        ("link", [
        ("The server sends the route of the 8 most dangerous creatures. Their paths follow it round corners, in violet with a LINK mark.", "服务器发送最危险的 8 个生物的路线。它们的路径会沿路线转弯，以紫色显示并带 LINK 标记。", "サーバーが最も危険な 8 体の経路を送る。進路はそれに沿って曲がり、紫で LINK の印が付く。")])],
    "holomap": [("use", [
        ("1. Open the management panel and click HUD layout.", "1. 打开管理面板，点击“HUD 布局”。", "1. 管理パネルを開き、「HUD レイアウト」を押す。"),
        ("2. Drag the map to a free corner. Turn the wheel on it to set the size.", "2. 把地图拖到空闲的角落。在上面滚动滚轮调整大小。", "2. 地図を空いた隅へ動かす。その上でホイールを回して大きさを決める。")]),
        ("notes", [
        ("- The hologram shows the blocks in a box of 25 x 14 x 25 around you, with caves and buildings.", "- 全息影像显示你周围 25 × 14 × 25 格的方块，包括洞穴与建筑。", "- ホログラムは周囲 25 × 14 × 25 ブロックを、洞窟と建物ごと映す。"),
        ("- From level 2 the command wheel opens the holo table. See [Squad command](../wingman_command.md).", "- 二级起可在指挥轮盘里打开全息台。见[小队指挥](../wingman_command.md)。", "- レベル 2 からコマンドホイールでホロテーブルを開ける。[小隊指揮](../wingman_command.md)を参照。")])],
    "threat_sensor": [("explosives", [
        ("| Explosive | Radius | Timer |", "| 爆炸物 | 半径 | 计时 |", "| 爆発物 | 半径 | タイマー |"), ("|---|---|---|",) * 3,
        ("| Primed TNT, also of other mods | 4 | fuse |", "| 已点燃的 TNT，包括其他模组的 | 4 | 引信 |", "| 着火した TNT（他 MOD も） | 4 | 導火線 |"),
        ("| TNT minecart, swelling creeper | 4 / 3 (charged 6) | fuse / swell |", "| TNT 矿车、膨胀的苦力怕 | 4 / 3（闪电 6） | 引信 / 膨胀 |", "| TNT 付きトロッコ、膨らむクリーパー | 4 / 3（帯電 6） | 導火線 / 膨張 |"),
        ("| Industrial TNT (ITNT) | 8 | fuse |", "| 工业 TNT（ITNT） | 8 | 引信 |", "| 工業用 TNT（ITNT） | 8 | 導火線 |"),
        ("| Nuke | 40 | fuse (30 s) |", "| 核弹 | 40 | 引信（30 秒） |", "| 核爆弾 | 40 | 導火線（30 秒） |"),
        ("| Dynamite, sticky dynamite | 3 / 2 | fuse, \"--\" for a remote charge |", "| 炸药、粘性炸药 | 3 / 2 | 引信，遥控的显示“--” |", "| ダイナマイト、粘着ダイナマイト | 3 / 2 | 導火線、遠隔式は「--」 |"),
        ("| Rocket, ghast fireball, wither skull, dragon fireball | 5 / 2 / 2 / 3 | time to impact |", "| 火箭弹、恶魂火球、凋灵之首、末影龙火球 | 5 / 2 / 2 / 3 | 命中前时间 |", "| ロケット、ガストの火球、ウィザーの頭蓋骨、ドラゴンの火球 | 5 / 2 / 2 / 3 | 着弾までの時間 |"),
        ("",) * 3,
        ("A dashed circle on the ground shows the radius. A front runs out from the explosive and reaches the circle at the blast.", "地面的虚线圆是爆炸半径。一道前沿从爆炸物向外推进，到达虚线圆时爆炸。", "地面の破線の円が爆発の半径だ。前線が爆発物から外へ進み、円に届くと爆発する。"),
        ("A data pack can add an explosive with the data map or the entity type tag mio_icif:blast_warning.", "数据包可以用数据映射或实体类型标签 mio_icif:blast_warning 增加爆炸物。", "データパックは、データマップかエンティティタグ mio_icif:blast_warning で爆発物を足せる。")]),
        ("shots", [
        ("- The sensor follows the arrows, tridents, thrown items and fireballs of others for the next 2 s of their flight.", "- 传感器跟踪别人射出的箭、三叉戟、投掷物和火球，预测接下来 2 秒的飞行。", "- センサーは他者の矢・トライデント・投擲物・火球を追い、2 秒先まで飛行を予測する。"),
        ("- A shot that passes near you is orange, with the seconds to its nearest point. A shot that hits you is red.", "- 从你身边经过的弹为橙色，写出到最近点的秒数。会命中你的弹为红色。", "- 近くを通る弾は橙で、最接近までの秒数が出る。命中する弾は赤だ。"),
        ("- An arrow beside the aim point shows the way to step aside.", "- 准星旁的箭头指示闪避方向。", "- 照準の横の矢印が避ける向きを示す。")])],
    "deflector": [("notes", [
        ("- The shield is the row of ten wave crests above the armor bar. One crest is a tenth of the shield.", "- 护盾是护甲条上方的十个波峰。每个波峰是护盾的十分之一。", "- シールドは防具バーの上の 10 個の波の山だ。山 1 つが 10 分の 1 を表す。"),
        ("- A hit goes to the shield first, then to the EU of the quantum armor, then to your health.", "- 一次攻击先由护盾承受，再由量子护甲用电抵挡，最后才伤及生命。", "- 攻撃はまずシールド、次に量子防具の EU、最後に体力が受ける。"),
        ("- The refill gives 4 points per second and stops without EU.", "- 回充每秒 4 点，没电时停止。", "- 回復は毎秒 4 で、EU がなければ止まる。"),
        ("- The shield does not stop damage that ignores armor. Explosions are the exception. It does not stop radiation.", "- 护盾不挡无视护甲的伤害，爆炸除外。它也不挡辐射。", "- シールドは防具無視のダメージを防がない（爆発は防ぐ）。放射線も防がない。")])],
    "smart_guidance": [("use", [
        ("1. Hold a bow, a crossbow, a trident, a throwable item or a gun.", "1. 手持弓、弩、三叉戟、投掷物或枪械。", "1. 弓・クロスボウ・トライデント・投擲物・銃を手に持つ。"),
        ("2. Keep a hostile creature in the frame until the diamond closes.", "2. 让敌对生物留在框内，直到菱形闭合。", "2. ひし形が閉じるまで、敵対生物を枠の中に保つ。"),
        ("3. Shoot. The shot turns to the locked creature.", "3. 射击。弹射物会转向已锁定的生物。", "3. 撃つ。弾はロックした生物へ曲がる。")]),
        ("notes", [
        ("- The path uses the gravity and the drag of the game. The circle at its end closes when the weapon is ready.", "- 弹道使用游戏本身的重力与阻力。武器就绪时，末端的圆圈闭合。", "- 弾道はゲームの重力と抵抗で計算する。武器の準備ができると先端の円が閉じる。"),
        ("- For a moving creature, the LEAD mark shows the point to aim at.", "- 目标在移动时，LEAD 标记是应当瞄准的位置。", "- 動く生物には、LEAD の印が狙う点を示す。"),
        ("- The computer learns the flight of a weapon of another mod from its first shots.", "- 其他模组的武器，计算机从最初几发里学会它的弹道。", "- 他 MOD の武器は、最初の数発から弾道を覚える。")])],
    "resonance_field": [("look", [
        ("- A violet shell lights the rock around you. A broken block trembles, bursts, and its shards fly to your waist.", "- 一层紫色的壳照亮身边的岩壁。解体中的方块先抖动、碎开，碎片再飞向腰间。", "- 紫の殻が周囲の岩を照らす。壊れるブロックは震えて砕け、破片が腰へ飛ぶ。")])],
    "myofiber": [("notes", [
        ("- The dash does not work while you ride or glide. On landing only the fall from before the dash counts.", "- 骑乘或滑翔时不能冲刺。落地时只计算冲刺之前的摔落高度。", "- 騎乗中と滑空中はダッシュできない。着地ではダッシュ前の落下だけを数える。"),
        ("- HF sync: an active nanosaber works with this unit and with the Kinetic Armor Mesh. Level 1 comes from Mk.I, level 2 from Mk.II. Both units together give at most level 3.", "- 高频同步：开启的纳米剑与本单元、动能装甲网配合。Mk.I 给 1 级，Mk.II 给 2 级。两者合计最多 3 级。", "- 高周波同期：起動したナノセイバーが、このユニットと運動装甲メッシュに同期する。Mk.I は 1 段、Mk.II は 2 段。合計で最大 3 段。"),
        ("- Attack speed is +12 / 15 / 18 %. Armor penetration is 15 / 22 / 30 %.", "- 攻击速度 +12 / 15 / 18%。护甲穿透 15 / 22 / 30%。", "- 攻撃速度は +12 / 15 / 18%。防具貫通は 15 / 22 / 30%。")]),
        ("look", [
        ("- Mint fibers run down the leggings. Each stride sends a wave of light along them.", "- 薄荷绿的纤维沿护腿分布。疾跑的每一步，一道光波沿纤维流下。", "- ミント色の繊維がレギンスを走る。疾走の一歩ごとに光の波が流れる。")])],
    "thermoregulator": [("notes", [
        ("- The heat cap of the chestplate unit and of the leggings unit add up. All other effects count once.", "- 胸甲与护腿上的热量上限相加。其余效果只算一次。", "- 熱の上限は胸と脚で合算する。他の効果は 1 回だけ数える。"),
        ("- A blow with a powered weapon carries heat out of the suit, at most twice a second. A weapon of another mod counts too.", "- 用有电的武器近战命中时，热量随刀刃排出，每秒最多两次。其他模组的武器也算。", "- 充電した武器で斬ると、熱が刃から抜ける（毎秒 2 回まで）。他 MOD の武器も数える。")]),
        ("look", [
        ("- The fins fold out above 40 % heat and glow from orange to red. Steam leaves the chest when the unit stops fire or lava.", "- 热量超过 40% 时鳍片展开，由橙转红。单元挡下火焰或熔岩时，胸口喷出蒸汽。", "- 熱が 40% を超えるとフィンが開き、橙から赤へ光る。炎や溶岩を防ぐと胸から蒸気が出る。")])],
    "emp_emitter": [("notes", [
        ("- The pulse spares your own shots and those of your Wingmen and allies. It never stuns your Wingmen, pets or player-made golems.", "- 脉冲不抹除你自己、僚机和友方的弹射物。它不会眩晕你的僚机、宠物和玩家造的傀儡。", "- パルスは自分・僚機・味方の弾を消さない。僚機・ペット・プレイヤーが作ったゴーレムは気絶しない。"),
        ("- It stuns golems, blazes, vexes, guardians, shulkers and breezes, and breaks each lock on you for 3 s.", "- 它眩晕傀儡、烈焰人、恼鬼、守卫者、潜影贝和旋风人，并中断对你的锁定 3 秒。", "- ゴーレム・ブレイズ・ヴェックス・ガーディアン・シュルカー・ブリーズを気絶させ、あなたへのロックを 3 秒切る。"),
        ("- With PvP on, other players lose their camouflage and their guidance for 3 s. Team mates do not.", "- 开启 PvP 时，其他玩家失去迷彩，制导中断 3 秒。队友不受影响。", "- PvP がオンなら、他のプレイヤーは迷彩を失い、誘導が 3 秒止まる。味方は除く。")]),
        ("look", [
        ("- With hostile creatures near, a broken magenta ring on the ground shows the jam range. Only you see it.", "- 附近有敌对生物时，地面上断续的品红圈是干扰距离。只有自己看得到。", "- 近くに敵対生物がいると、地面の途切れたマゼンタの輪が妨害距離を示す。自分にだけ見える。")])],
    "optical_camo": [("notes", [
        ("- The camouflage lasts as long as the heat allows. A second press ends it.", "- 迷彩持续到热量用尽为止。再按一次结束。", "- 迷彩は熱が許す間だけ続く。もう一度押すと終わる。"),
        ("- Falls and fire do not end it. It cannot run together with the Hardened Mesh.", "- 摔落与火焰不会使它结束。它不能与硬化网甲同时运行。", "- 落下と炎では終わらない。硬化メッシュと同時には動かない。"),
        ("- With PvP on, the smart guidance of other players cannot lock you.", "- 开启 PvP 时，其他玩家的火控无法锁定你。", "- PvP がオンなら、他のプレイヤーの火器管制はロックできない。")]),
        ("look", [
        ("- A violet dashed ring on the ground shows how far creatures notice you now. It shrinks when you sneak. Only you see it.", "- 地面的紫色虚线圈，是生物现在能发现你的距离。潜行时缩小。只有自己看得到。", "- 地面の紫の破線の輪は、今気付かれる距離だ。スニークで縮む。自分にだけ見える。")])],
    "toxin_filter": [("notes", [
        ("- One unit protects the whole suit. Radiation effects are skipped in the same proportion as the damage.", "- 一台单元保护全身。辐射效果按与伤害相同的比例跳过。", "- 1 台で全身を守る。放射線の効果もダメージと同じ割合で飛ばす。"),
        ("- Each time it stops an effect, a green puff leaves the helmet and a message names the effect.", "- 每挡下一次效果，头盔两侧喷出淡绿的气，并有消息写出挡下了什么。", "- 効果を防ぐたびに、ヘルメットから緑の気体が出て、防いだものをメッセージで示す。")])],
    "micro_capacitor": [("notes", [
        ("- Each piece that has the lattice stores more. Walking and daylight count once for the suit.", "- 每件装有晶格的甲片都增加储能。步行与日光发电整套只算一次。", "- 格子を持つ部位はそれぞれ蓄電量が増える。歩行と日光の発電はスーツで 1 回だけ数える。"),
        ("- The lattice cannot be stowed. It charges its own piece first, then the other worn electric armor.", "- 晶格不能收起。它先给所在甲片充电，再给其他穿着的电力护甲充电。", "- 格子は格納できない。まず自分の部位を、次に他の電動防具を充電する。"),
        ("- The storage depends on the tier only. Resonance does not change it.", "- 储能只看等级是 Mk.I 还是 Mk.II。谐振不改变储能。", "- 蓄電量は Mk だけで決まる。共振では変わらない。")]),
        ("look", [
        ("- A gold lattice lies over the piece. It is as bright as the piece is charged, and it fills from the bottom up.", "- 甲片表面有一层金色晶格。电越多越亮，充电时从下往上填满。", "- 部位の表面に金の格子が浮かぶ。充電量が多いほど明るく、下から満ちる。")])],
    "shock_gel": [("notes", [
        ("- The rebound window is 8 ticks after a landing from 2 blocks or more. A blue ring at your feet shows it.", "- 从 2 格以上落地后 8 刻内可以反弹。脚下的蓝圈显示这段时间。", "- 2 ブロック以上から着地して 8 tick の間、反発できる。足元の青い輪がその時間を示す。"),
        ("- The nano boots walk on powder snow.", "- 纳米靴可以在细雪上行走。", "- ナノブーツは粉雪の上を歩ける。")]),
        ("look", [
        ("- Climbing leaves green prints on the wall. A landing sends a blue ripple over the ground.", "- 攀爬在墙上留下淡绿的印子。落地时地面荡开一圈蓝色波纹。", "- 登ると壁に緑の跡が残る。着地すると地面に青い波紋が広がる。")])],
    "recon_cloud": [("notes", [
        ("- Only you see the glow. Other players show only when the PvP switch allows it.", "- 只有你看得到发光。其他玩家只在 PvP 开关允许时显示。", "- 光は自分にだけ見える。他のプレイヤーは PvP スイッチが許すときだけ出る。")])],
    "kinetic_mesh": [("notes", [
        ("- The mesh cuts the damage that is left after the armor. At least 5 % of the first damage always comes through.", "- 装甲网削减护甲之后剩余的伤害。最初伤害的 5% 总会穿过。", "- 防具の後に残ったダメージを減らす。元のダメージの 5% は必ず通る。"),
        ("- It ends when the unit is stowed or the chestplate comes off.", "- 收起单元或脱下胸甲时结束。", "- ユニットを格納するか胸を外すと終わる。")])],
    "self_repair": [("notes", [
        ("- The first step comes at once, then one step every 2 s. Each step costs {=selfRepairEU@nano/NanoConfig} EU.", "- 第一次治疗立即发生，之后每 2 秒一次。每次消耗 {=selfRepairEU@nano/NanoConfig} EU。", "- 最初の回復はすぐに、その後は 2 秒ごと。1 回に {=selfRepairEU@nano/NanoConfig} EU を使う。"),
        ("- Only one unit works, also when several pieces have it.", "- 多件甲片装有它时，也只有一台工作。", "- 複数の部位にあっても、働くのは 1 台だけだ。")])],
    "phase_jump_drive": [("notes", [
        ("- A faint mark on the ground shows the landing while a charge is ready. Only you see it.", "- 有充能时，地面上淡淡的标记是落点。只有自己看得到。", "- 使えるとき、地面の淡い印が着地点を示す。自分にだけ見える。"),
        ("- Your eyes, waist and feet need a clear line to the landing, and your body must fit there.", "- 眼睛、腰部与脚部到落点之间必须畅通，落点要容得下身体。", "- 目・腰・足から着地点まで遮る物がなく、体が収まる場所が要る。")])],
    "phase_modulator": [("notes", [
        ("- The shock wave from level 2 has a radius of {=phaseShockRadius@quantum/QuantumConfig} blocks and deals {=phaseShockDamage@quantum/QuantumConfig} damage.", "- 二级起的冲击波半径 {=phaseShockRadius@quantum/QuantumConfig} 格，伤害 {=phaseShockDamage@quantum/QuantumConfig}。", "- レベル 2 からの衝撃波は半径 {=phaseShockRadius@quantum/QuantumConfig} ブロック、ダメージ {=phaseShockDamage@quantum/QuantumConfig}。"),
        ("- The reflex Phase out fires this action on a hit that would kill you.", "- 反射“致命偏移”会在致死的一击到来时使用这个行动。", "- 反射「致命回避」は、致死の一撃でこのアクションを使う。")])],
    "coherence_capacitor": [("look", [
        ("- Three coils on the legs light up with the coherence above 100.", "- 相干度超过 100 的部分，让腿上的三道线圈依次亮起。", "- 100 を超えたコヒーレンスに応じて、脚の 3 本のコイルが光る。")])],
    "entanglement_relay": [("notes", [
        ("- Each Wingman deals {=volleyDamagePerWingman@quantum/QuantumConfig} damage, in proportion to its weapon, within {=volleyRange@quantum/QuantumConfig} blocks.", "- 每架僚机造成 {=volleyDamagePerWingman@quantum/QuantumConfig} 点伤害，按其武器换算，射程 {=volleyRange@quantum/QuantumConfig} 格。", "- 各僚機のダメージは {=volleyDamagePerWingman@quantum/QuantumConfig} で武器に応じて変わり、射程は {=volleyRange@quantum/QuantumConfig} ブロック。"),
        ("- The targets are your fire-control locks, or the creature you look at. See [Squad command](../wingman_command.md).", "- 目标是火控锁定的生物，或你注视的生物。见[小队指挥](../wingman_command.md)。", "- 目標は火器管制のロック、または見ている生物。[小隊指揮](../wingman_command.md)を参照。")])],
    "compute_core": [("notes", [
        ("- Choose the second focus on the Suit page of the management panel. See [Schemes and focus](../schemes.md).", "- 在管理面板的“战甲”页选择第二主频。见[方案与主频](../schemes.md)。", "- 第 2 主周波は管理パネルの「スーツ」ページで選ぶ。[編成と主周波](../schemes.md)を参照。"),
        ("- A second core on another piece is a spare. It does not add to the first one.", "- 另一件甲片上的第二颗核心只是备份，效果不叠加。", "- 別の部位の 2 つ目のコアは予備だ。効果は重ならない。")])],
}

HEAD = """---
navigation:
  title: "{title}"
  icon: mio_icif:{icon}
  parent: {parent}
  position: {position}
{ids}---

"""


def head(title, icon, position, items=(), parent="suit/index.md"):
    return HEAD.format(title=title, icon=icon, position=position, parent=parent, ids="item_ids:\n" + "".join(f"  - mio_icif:{i}\n" for i in items) if items else "")


ARMOR_Q = [f"armor/item_armor_quantum_{p}" for p in ("helmet", "chestplate", "leggings", "boots")]
ARMOR_N = [f"armor/item_armor_nano_{p}" for p in ("helmet", "chestplate", "leggings", "boots")]
L = lambda item: f'<ItemLink id="mio_icif:{item}" />'
DENSIFIER, LINING, BAY, STATION, ARMORY = L("module/item_nano_lattice_densifier"), L("module/item_living_nano_lining"), L("module/item_quantum_bay_expander"), L("producer/block_quantum_modification_station"), L("producer/block_armory")

PAGES = {
"index": (head("Nano and quantum suits", ARMOR_Q[0], 5, ARMOR_Q, "index.md") + f"""# Nano and quantum suits

The nano suit and the quantum suit take units. A unit is a machine inside a piece of armor.

## Install and run

- **Install**: a piece takes every unit that fits its slot, one of each kind.
- **Run**: the bay of the piece limits how many units run at the same time. The other units are stowed.
- **Scheme**: one of four arrangements of running units. See [Schemes and focus](schemes.md).
- A unit rests without power use while it has no work.
- The same unit on two pieces works once, at the higher tier.

| Piece | Bay, nano | Bay, quantum |
|---|---|---|
| Helmet | 4 | 4 |
| Chestplate | 6 | 3 |
| Leggings | 4 | 2 |
| Boots | 4 | 2 |

- {DENSIFIER} adds 2 to the bay of a nano piece, at most twice.
- {BAY} adds 1 to the bay of a quantum piece, once.
- {LINING} gives a quantum piece an inner bay of 4 for nano units.

## Procedure

1. Put the piece into the {ARMORY} and open its page Mods.
2. Click the piece and put the unit into the slot below.
3. Read the comparison: figures, couplings, and the units that stow.
4. Press Install and take the piece back.
5. Open the Suit page of the management panel to see what runs, and why a unit rests.

A {STATION} from an old world does the same. It has no recipe now.

## Units

{{{{units}}}}

\\* This unit uses the inner bay of a quantum piece. A unit that fits both suits takes 1 in either bay.

Mk.II works one level higher and uses 20 % less power. Resonance is the level above Mk.II.

## Older units

Nine older units are part of others now. No function is gone.

{{{{old}}}}

A suit from an older version changes by itself when you wear it or change it in the Armory. Schemes, enchantments, colors and cores stay. When two older units become one, the better one stays and the other comes back as an item.

## Nano to quantum

When you craft a quantum piece from a nano piece, the units for both suits move to it. The other units and the densifiers come back as items.

<SubPages id="suit/index.md" icons={{true}} />
""", head("纳米与量子战甲", ARMOR_Q[0], 5, ARMOR_Q, "index.md") + f"""# 纳米与量子战甲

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

- {DENSIFIER} 使纳米甲片的舱容 +2，最多两次。
- {BAY} 使量子甲片的舱容 +1，一次。
- {LINING} 给量子甲片一个 4 点的内舱，用来运行纳米单元。

## 使用步骤

1. 把甲片放入 {ARMORY}，打开“改装”页。
2. 点击甲片，把单元放入下方槽位。
3. 读对比：数值、耦合，以及会收起的单元。
4. 点“安装”，取回甲片。
5. 打开管理面板的“战甲”页，查看哪些单元在运行，以及停下的原因。

旧存档里的 {STATION} 作用相同，但现在没有配方。

## 单元

{{{{units}}}}

\\* 这种单元占用量子甲片的内舱。两种战甲通用的单元在任一舱内占 1 点。

Mk.II 高一级工作，耗电减少 20%。谐振级是 Mk.II 之上的一级。

## 旧单元

九个旧单元现在是其他单元的一部分。没有任何功能消失。

{{{{old}}}}

旧版本的战甲在你穿上或在武装库改装时自动转换。开关、附魔、颜色与核心都保留。两个旧单元并成一个时，留下较好的，另一个作为物品退还。

## 纳米升级为量子

用纳米甲片合成量子甲片时，两种战甲通用的单元会转移过去。其余单元与晶格致密剂作为物品退还。

<SubPages id="suit/index.md" icons={{true}} />
""", head("ナノスーツと量子スーツ", ARMOR_Q[0], 5, ARMOR_Q, "index.md") + f"""# ナノスーツと量子スーツ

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

- {DENSIFIER} はナノ部位のベイを 2 増やす。2 回まで。
- {BAY} は量子部位のベイを 1 増やす。1 回だけ。
- {LINING} は量子部位に、ナノユニット用の 4 の内ベイを与える。

## 手順

1. 部位を {ARMORY} に入れ、「改装」ページを開く。
2. 部位をクリックし、ユニットを下のスロットに入れる。
3. 比較を読む。数値、カップリング、格納するユニットが出る。
4. 「装着」を押し、部位を取り出す。
5. 管理パネルの「スーツ」ページで、何が動き、なぜ止まっているかを見る。

古いワールドの {STATION} も同じ働きをするが、今はレシピがない。

## ユニット

{{{{units}}}}

\\* このユニットは量子部位の内ベイを使う。両方のスーツに合うユニットは、どちらのベイでも 1 を使う。

Mk.II は 1 段高く働き、消費電力が 20% 少ない。共振段は Mk.II の上の段階だ。

## 以前のユニット

以前のユニット 9 種は、他のユニットの一部になった。消えた機能はない。

{{{{old}}}}

古いスーツは、着るか武装庫で改装すると自動で変わる。スイッチ・エンチャント・色・コアは残る。2 つが 1 つになるときは良い方が残り、もう一方はアイテムで戻る。

## ナノから量子へ

ナノ部位から量子部位を作ると、両方に合うユニットは移る。他のユニットと格子高密度化材はアイテムで戻る。

<SubPages id="suit/index.md" icons={{true}} />
"""),

"schemes": (head("Schemes and focus", "module/item_module_compute_core", 1) + """# Schemes and focus

## Schemes

A scheme sets which units run, what the two action keys do, and the focus. The four schemes are always there.

{{schemes}}

- Hold **X** to open the command wheel. The page Scheme changes the whole suit at once.
- The next change is possible after {=SWITCH_GAP@SuitSchemes/20} s. A unit that starts folds out first: {=DEPLOY_NANO@SuitSchemes/20} s on nano armor, {=DEPLOY_QUANTUM@SuitSchemes/20} s on quantum armor.
- A scheme only moves switches. Units stay installed.
- The suit fills each scheme by itself. On the Suit page you can start or stow a unit for this scheme. The button Arrange gives the choice back to the suit.

## Focus

A focus is one of six disciplines. Each unit of that discipline works one level higher: Mk.I as Mk.II, Mk.II at resonance.

{{disciplines}}

- A running compute core gives a second focus.
- A frame core brings a discipline of its own: Advanced Propulsion gives Vector, the Graviton Bulwark gives Bastion, a solar array in daylight gives Works.

## Action keys

- Press **V** for the main action.
- Press **B** for the second action. Hold **B** for the ring of all actions, move to one and release.
- Press **Shift** as you release to fire an action that costs more than the suit has.
- The suit chooses both keys by the scheme until you set them on the Suit page.

## Overdraw

When an action costs more than the suit has, the first press warns you. A second press within {=WINDOW@rule/Overdraft/20} s fires it. A nano suit then overheats, a quantum suit decoheres.

## What the suit does by itself

{{reflexes}}

- A reflex pays the same price as the key and never overdraws. The HUD names each reflex that acts.
- The switches are on the Suit page. A reflex that pushes creatures or changes your scheme is off at first.
""", head("方案与主频", "module/item_module_compute_core", 1) + """# 方案与主频

## 方案

方案决定哪些单元运行、两个行动键做什么，以及主频。四套方案始终存在。

{{schemes}}

- 按住 **X** 打开指挥轮盘。“方案”页一次切换全身。
- 切换后 {=SWITCH_GAP@SuitSchemes/20} 秒才能再换。开始运行的单元先展开：纳米甲片 {=DEPLOY_NANO@SuitSchemes/20} 秒，量子甲片 {=DEPLOY_QUANTUM@SuitSchemes/20} 秒。
- 方案只改开关。单元始终装在甲片里。
- 战甲自动填好每套方案。你可以在“战甲”页为这套方案运行或收起单元。“整理”按钮把选择交还战甲。

## 主频

主频是六门学科之一。该学科的单元都高一级工作：Mk.I 按 Mk.II，Mk.II 按谐振级。

{{disciplines}}

- 运行中的演算核心提供第二主频。
- 框架核心自带一门学科：高级推进带动势，重力子壁垒带壁垒，太阳能阵列在日照下带工程。

## 行动键

- 按 **V** 使用主能力。
- 按 **B** 使用副能力。按住 **B** 打开全部能力的圆环，移到一项上松开。
- 松开时按着 **Shift**，可以强行执行花费超出现有量的能力。
- 你在“战甲”页设定之前，两个键由战甲按方案选择。

## 透支

能力的花费超出现有量时，第一次按键只提醒。{=WINDOW@rule/Overdraft/20} 秒内再按一次就会执行。纳米战甲随后过热，量子战甲随后退相干。

## 战甲自己处理的事

{{reflexes}}

- 反射付出与按键相同的代价，绝不透支。每次动作 HUD 都写明是哪一项。
- 开关在“战甲”页。会推开生物或更换方案的反射，初始为关。
""", head("編成と主周波", "module/item_module_compute_core", 1) + """# 編成と主周波

## 編成

編成は、稼働するユニット、2 つのアクションキー、主周波を決める。4 つの編成はいつでも使える。

{{schemes}}

- **X** を押し続けるとコマンドホイールが開く。「編成」ページでスーツ全体が一度に替わる。
- 次の切り替えは {=SWITCH_GAP@SuitSchemes/20} 秒後にできる。動き始めるユニットは先に展開する。ナノ防具は {=DEPLOY_NANO@SuitSchemes/20} 秒、量子防具は {=DEPLOY_QUANTUM@SuitSchemes/20} 秒。
- 編成はスイッチだけを動かす。ユニットは付いたままだ。
- 各編成はスーツが自動で埋める。「スーツ」ページで、この編成のユニットを動かすか格納できる。「整える」ボタンで選択をスーツに戻す。

## 主周波

主周波は 6 つの分野の 1 つだ。その分野のユニットは 1 段高く働く。Mk.I は Mk.II として、Mk.II は共振段で働く。

{{disciplines}}

- 稼働中の演算コアは第 2 主周波を与える。
- フレームコアは固有の分野を持つ。高度推進は動勢、重力子防壁は防壁、日光の下のソーラーアレイは工事だ。

## アクションキー

- **V** で主アクションを使う。
- **B** で副アクションを使う。**B** を押し続けると全アクションの輪が開く。選んで離す。
- 離すときに **Shift** を押していると、足りないアクションも強行する。
- 「スーツ」ページで決めるまで、2 つのキーは編成に合わせてスーツが選ぶ。

## 超過使用

足りないアクションは、1 回目の押下では警告だけが出る。{=WINDOW@rule/Overdraft/20} 秒以内にもう一度押すと実行する。その後、ナノスーツは過熱し、量子スーツはデコヒーレンスになる。

## スーツが自分ですること

{{reflexes}}

- 反射はキーと同じ代価を払い、超過はしない。動いた反射は HUD に名前が出る。
- スイッチは「スーツ」ページにある。生物を押す反射と編成を替える反射は、初期はオフだ。
"""),

"nano_units": (head("Nano suit: heat", ARMOR_N[1], 2, ARMOR_N + ["module/item_nano_lattice_densifier", "module/item_living_nano_lining"]) + f"""# Nano suit: heat

The nano suit has one reading: **heat**. Each action adds heat and takes EU from the whole suit.

## Heat

- The suit holds 100 heat. A Thermal Control System adds room.
- It sheds {{=heatDissipationPerSecond@nano/NanoConfig}} heat per second. The Thermal Control System makes this faster.
- **Critical**: from 60 % of the cap up to the overheat, sprint, attack and mining speed are 10 % higher.
- **Overheat**: at the cap all actions lock until the heat is below {{=overheatResumeBelow@nano/NanoConfig}} % of the cap. Without a Thermal Control System you also move 20 % slower.

## Actions

{{{{bursts}}}}

The camouflage and the Hardened Mesh never run together.

## Living Nano Lining

- {LINING} on a quantum piece gives an inner bay of 4 for nano units.
- An action from that piece takes coherence and no heat: 0.8 of its energy points, at least 8.

## Low energy

Below 10 % charge the sensors, links and work units stop. They start again at 15 %. Movement and protection go on.

## Server settings

The section NanoSuit of the common config has a switch for each unit, the PvP switches and the figures. The switch of an old unit turns off its part of the new unit.

<RecipesFor id="mio_icif:module/item_nano_lattice_densifier" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_living_nano_lining" fallbackText="-" />
""", head("纳米战甲：热量", ARMOR_N[1], 2, ARMOR_N + ["module/item_nano_lattice_densifier", "module/item_living_nano_lining"]) + f"""# 纳米战甲：热量

纳米战甲只有一个读数：**热量**。每次行动都会升温，并从整套战甲扣除 EU。

## 热量

- 战甲可容纳 100 点热量。热调节系统提高上限。
- 每秒散热 {{=heatDissipationPerSecond@nano/NanoConfig}} 点。热调节系统使散热更快。
- **临界**：热量在上限的 60% 以上又没有过热时，疾跑、攻击与挖掘速度提高 10%。
- **过热**：达到上限后全部行动锁定，降到上限的 {{=overheatResumeBelow@nano/NanoConfig}}% 以下才解锁。没有热调节系统时，移动还会减慢 20%。

## 行动

{{{{bursts}}}}

光学迷彩与硬化网甲不会同时运行。

## 活体纳米内衬

- {LINING} 装在量子甲片上，提供 4 点内舱来运行纳米单元。
- 从这件甲片放出的行动消耗相干度，不升温：为能量点的 0.8 倍，最少 8。

## 电量低

电量低于 10% 时，传感、协同与工程单元停下，回到 15% 时恢复。位移与防护不停。

## 服务器设置

通用配置的 NanoSuit 一节有每个单元的开关、PvP 开关与各项数值。旧单元的开关只关闭新单元里属于它的那一部分。

<RecipesFor id="mio_icif:module/item_nano_lattice_densifier" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_living_nano_lining" fallbackText="-" />
""", head("ナノスーツ：熱", ARMOR_N[1], 2, ARMOR_N + ["module/item_nano_lattice_densifier", "module/item_living_nano_lining"]) + f"""# ナノスーツ：熱

ナノスーツの指標は**熱**だけだ。アクションのたびに熱が増え、スーツ全体から EU を使う。

## 熱

- スーツは 100 の熱を持てる。熱制御システムが上限を増やす。
- 毎秒 {{=heatDissipationPerSecond@nano/NanoConfig}} の熱を放つ。熱制御システムがこれを速める。
- **臨界**：上限の 60% 以上で過熱していない間、疾走・攻撃・採掘の速度が 10% 上がる。
- **過熱**：上限に達すると全アクションが止まり、上限の {{=overheatResumeBelow@nano/NanoConfig}}% 未満で戻る。熱制御システムがなければ移動も 20% 遅くなる。

## アクション

{{{{bursts}}}}

光学迷彩と硬化メッシュは同時に動かない。

## 生体ナノインナーライニング

- {LINING} を量子部位に付けると、ナノユニット用の 4 の内ベイができる。
- その部位のアクションはコヒーレンスを使い、熱を出さない。エネルギーポイントの 0.8 倍で、最低 8 だ。

## 電力不足

充電が 10% を切ると、センサー・連携・工事のユニットが止まり、15% で戻る。移動と防護は続く。

## サーバー設定

コモンコンフィグの NanoSuit 節に、ユニットごとのスイッチ、PvP スイッチ、数値がある。旧ユニットのスイッチは、新しいユニットのうちその部分だけを切る。

<RecipesFor id="mio_icif:module/item_nano_lattice_densifier" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_living_nano_lining" fallbackText="-" />
"""),

"quantum_actions": (head("Quantum suit: coherence", "module/item_module_phase_jump_drive", 3, ["module/item_quantum_bay_expander"]) + """# Quantum suit: coherence

The quantum suit has one reading: **coherence**. Each action takes some of it. The suit restores it for EU.

## Coherence

- The suit holds 100 coherence. A Coherence Capacitor adds room.
- It comes back {=regenDelayTicks@quantum/QuantumConfig/20} s after the last action, {=coherenceRegenPerSecond@quantum/QuantumConfig} points per second, for {=euPerCoherencePoint@quantum/QuantumConfig} EU per point.
- **Decoherence**: at 0 all actions lock for {=decoherenceTicks@quantum/QuantumConfig/20} s and a running force field falls.
- An action that would bring the coherence to 0 warns first. When more was missing, the lock takes longer.

## Actions

{{actions}}

- **Quantum Blink**: a jump to the point you look at. It never goes through a wall. A second unit level gives more range and charges.
- **Phase Shift**: attacks, projectiles and blasts pass through you. You cannot attack or mine meanwhile.
- **Force Field**: a dome of {=forceFieldRadius@quantum/QuantumConfig} blocks. Hostile projectiles stop in it and hostile creatures are outside. Press again to drop it.
- **Time Dilation**: hostile creatures within {=timeDilationRadius@quantum/QuantumConfig} blocks move 70 % slower, their projectiles fly at a quarter of the speed. Bosses slow half as much.
- **Entangled Volley**: all Wingmen in this dimension hit your targets at the same moment.

Force Field and Time Dilation need level 2. The focus can give a Mk.I unit that level.

## Combos

- **Quantum Tunnel**: a Phase Shift within {=quantumTunnelWindowTicks@quantum/QuantumConfig/20} s after a blink costs half.
- **Frozen Volley**: a volley inside your own Time Dilation hits up to 8 slowed creatures at once for {=frozenVolleyDamageFactor@quantum/QuantumConfig} times the damage.
- **Static Barrage**: drop the Force Field with the key, and each projectile in it flies back to its shooter.

## Totality

Four quantum pieces with an Advanced Propulsion core or a Graviton Bulwark form the eclipse suit.

- When it overdraws, it does not decohere at once. For {=LENGTH@rule/Totality/20} s its actions cost no coherence, cool down in half the time, and every discipline resonates.
- After that the suit is decoherent for {=DARK@rule/Totality/20} s. The next totality is possible {=RECHARGE@rule/Totality/20} s after the start of the last one.

## Recipe

<RecipesFor id="mio_icif:module/item_quantum_bay_expander" fallbackText="-" />
""", head("量子战甲：相干度", "module/item_module_phase_jump_drive", 3, ["module/item_quantum_bay_expander"]) + """# 量子战甲：相干度

量子战甲只有一个读数：**相干度**。每次行动消耗一部分，战甲再用 EU 恢复。

## 相干度

- 战甲可容纳 100 点相干度。相干电容器提高上限。
- 最后一次行动 {=regenDelayTicks@quantum/QuantumConfig/20} 秒后开始恢复，每秒 {=coherenceRegenPerSecond@quantum/QuantumConfig} 点，每点 {=euPerCoherencePoint@quantum/QuantumConfig} EU。
- **退相干**：降到 0 时全部行动锁定 {=decoherenceTicks@quantum/QuantumConfig/20} 秒，运行中的力场消失。
- 会把相干度花到 0 的行动先提醒一次。缺得越多，锁得越久。

## 行动

{{actions}}

- **量子跃迁**：瞬移到视线所指的位置，不会穿墙。等级越高，距离与充能次数越多。
- **相位偏移**：攻击、投射物与爆炸从你身上穿过。期间不能攻击或挖掘。
- **力场展开**：半径 {=forceFieldRadius@quantum/QuantumConfig} 格的力场罩。敌方投射物停在其中，敌对生物挡在外面。再按一次收起。
- **时间扭曲**：{=timeDilationRadius@quantum/QuantumConfig} 格内的敌对生物减速 70%，其投射物降到四分之一速度。首领只减一半。
- **纠缠齐射**：本维度内全部僚机在同一刻命中你的目标。

力场展开与时间扭曲需要二级。主频可以让 Mk.I 单元达到二级。

## 连击

- **量子隧穿**：跃迁后 {=quantumTunnelWindowTicks@quantum/QuantumConfig/20} 秒内的相位偏移只花一半。
- **冻结齐射**：在自己的时间扭曲中齐射，同时命中最多 8 个减速的生物，伤害 {=frozenVolleyDamageFactor@quantum/QuantumConfig} 倍。
- **静止弹幕**：用按键收起力场时，停在其中的投射物飞回各自的射手。

## 食甚

量子四件齐全，且胸甲装有高级推进核心或重力子壁垒时，即为日蚀战甲。

- 透支时不会立即退相干。{=LENGTH@rule/Totality/20} 秒内行动不花相干度，冷却减半，六门学科全部谐振。
- 之后退相干 {=DARK@rule/Totality/20} 秒。距上次开始 {=RECHARGE@rule/Totality/20} 秒后才能再次进入食甚。

## 配方

<RecipesFor id="mio_icif:module/item_quantum_bay_expander" fallbackText="-" />
""", head("量子スーツ：コヒーレンス", "module/item_module_phase_jump_drive", 3, ["module/item_quantum_bay_expander"]) + """# 量子スーツ：コヒーレンス

量子スーツの指標は**コヒーレンス**だけだ。アクションがそれを使い、スーツが EU で回復する。

## コヒーレンス

- スーツは 100 のコヒーレンスを持てる。コヒーレンスキャパシタが上限を増やす。
- 最後のアクションから {=regenDelayTicks@quantum/QuantumConfig/20} 秒後に回復が始まる。毎秒 {=coherenceRegenPerSecond@quantum/QuantumConfig}、1 ポイント {=euPerCoherencePoint@quantum/QuantumConfig} EU。
- **デコヒーレンス**：0 になると全アクションが {=decoherenceTicks@quantum/QuantumConfig/20} 秒止まり、展開中の力場が消える。
- コヒーレンスを 0 にするアクションは、先に警告する。不足が多いほど長く止まる。

## アクション

{{actions}}

- **量子転移**：見ている地点へ跳ぶ。壁は抜けない。段階が上がると距離と回数が増える。
- **位相シフト**：攻撃・飛び道具・爆発がすり抜ける。その間は攻撃も採掘もできない。
- **力場展開**：半径 {=forceFieldRadius@quantum/QuantumConfig} ブロックのドーム。敵弾は中で止まり、敵対生物は外に出る。もう一度押すと閉じる。
- **時間歪曲**：{=timeDilationRadius@quantum/QuantumConfig} ブロック内の敵対生物が 70% 遅くなり、その弾は 4 分の 1 の速さになる。ボスは半分だけ遅くなる。
- **一斉射撃**：この次元の全僚機が、同じ瞬間に目標へ命中させる。

力場展開と時間歪曲にはレベル 2 が要る。主周波は Mk.I ユニットをその段階にできる。

## コンボ

- **量子トンネル**：転移から {=quantumTunnelWindowTicks@quantum/QuantumConfig/20} 秒以内の位相シフトは半分で済む。
- **凍結斉射**：自分の時間歪曲の中で斉射すると、遅くなった生物最大 8 体に同時に当たり、ダメージは {=frozenVolleyDamageFactor@quantum/QuantumConfig} 倍。
- **静止弾幕**：キーで力場を閉じると、中の弾がそれぞれの射手へ飛んで戻る。

## 食甚

量子部位 4 つと、高度推進コアか重力子防壁を備えたスーツが日食スーツだ。

- 超過使用をしても、すぐにはデコヒーレンスにならない。{=LENGTH@rule/Totality/20} 秒間はコヒーレンスを使わず、クールダウンが半分になり、全分野が共振する。
- その後 {=DARK@rule/Totality/20} 秒間デコヒーレンスになる。次の食甚は、前回の開始から {=RECHARGE@rule/Totality/20} 秒後に使える。

## レシピ

<RecipesFor id="mio_icif:module/item_quantum_bay_expander" fallbackText="-" />
"""),

"entanglement": (head("Couplings", "module/item_module_entanglement_relay", 4) + """# Couplings

One unit puts out what another unit takes in. While both units run, they work together. There is nothing to set up.

- The arrow shows the way of the signal.
- The result of a coupling is never the input of another one.
- The units can sit on different pieces, nano or quantum.
- The Suit page and the Armory show the couplings of your suit.

{{couplings}}

## Figures

- Resonant Deflection stores {=resonanceShare@quantum/QuantumConfig} of the stopped damage. At {=resonanceThreshold@quantum/QuantumConfig} it bursts within {=resonanceRadius@quantum/QuantumConfig} blocks.
- Phase Counter returns at most {=phaseCounterMaxDamage@quantum/QuantumConfig} damage.
- The decoy stays for {=decoyTicks@quantum/QuantumConfig/20} s.

The server config has a switch for each coupling (section QuantumSuit). Bursts hit players only with PvP on.
""", head("耦合", "module/item_module_entanglement_relay", 4) + """# 耦合

一台单元的输出正好是另一台单元的输入。两台都在运行时，它们自动配合，不用设置。

- 箭头表示信号的方向。
- 耦合的结果不会再成为另一项耦合的输入。
- 两台单元可以装在不同的甲片上，纳米或量子都行。
- “战甲”页与武装库会列出你的战甲有哪些耦合。

{{couplings}}

## 数值

- 共振偏转蓄积挡下伤害的 {=resonanceShare@quantum/QuantumConfig} 倍。蓄到 {=resonanceThreshold@quantum/QuantumConfig} 时，在 {=resonanceRadius@quantum/QuantumConfig} 格内爆发。
- 相位反击最多放出 {=phaseCounterMaxDamage@quantum/QuantumConfig} 点伤害。
- 诱饵停留 {=decoyTicks@quantum/QuantumConfig/20} 秒。

服务器配置里每项耦合都有开关（QuantumSuit 一节）。只有开启 PvP 时，爆发才会命中玩家。
""", head("カップリング", "module/item_module_entanglement_relay", 4) + """# カップリング

あるユニットの出力が、別のユニットの入力になる。両方が稼働していれば自動で連動する。設定は要らない。

- 矢印は信号の向きを示す。
- カップリングの結果が、別のカップリングの入力になることはない。
- 2 台は別の部位にあってもよい。ナノでも量子でもよい。
- 「スーツ」ページと武装庫が、今のカップリングを示す。

{{couplings}}

## 数値

- 共振偏向は、防いだダメージの {=resonanceShare@quantum/QuantumConfig} 倍を蓄える。{=resonanceThreshold@quantum/QuantumConfig} に達すると {=resonanceRadius@quantum/QuantumConfig} ブロック内で炸裂する。
- 位相反撃が返すダメージは最大 {=phaseCounterMaxDamage@quantum/QuantumConfig}。
- デコイは {=decoyTicks@quantum/QuantumConfig/20} 秒残る。

サーバー設定（QuantumSuit 節）に、カップリングごとのスイッチがある。炸裂がプレイヤーに当たるのは PvP がオンのときだけだ。
"""),
}
