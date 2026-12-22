#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""0.1.11.427 manual text (en / zh_cn / ja_jp): one automatic Wingman behaviour. Replaces whole lines, found by how they start.
Usage: guide_111427.py <repo root>. Idempotent (a line that already has the new text is left alone).
"""
import os
import sys

M = os.path.join(sys.argv[1] if len(sys.argv) > 1 else '.', 'src/main/resources/assets/mio_icif/guides/mio_icif/manual')
A, W = 'machines/producer_block_armory.md', 'suit/wingman_command.md'
DROP = None
# (language folder, page, start of the old line, new line or DROP)
LINES = [
    ('', A, '- **Modes:**', "- **What it does:** a Wingman decides by itself; there is no mode to set. In this order: it shoots down hostile projectiles that fly at you (those of hostile mobs, of mobs hunting you, of players of another team or of none; potions and ender pearls pass); badly hurt, it breaks off; it fights, first the mob you hit, then the mobs that go for you, then the nearest hostile mobs; with nothing to do it follows you. When three or more mobs hunt you, the Wingmen draw them off. The squad panel says what each one does and why. Your hit calls the squad on a hostile mob only; a neutral creature is attacked when it fights you, or on an order.\n- **Back to me:** the one thing to tell it. On the wheel, \"Back to me\" makes the Wingmen break off at once and stay by you; they still shoot down projectiles and fight only what goes for you or for them. They are free again when you hit a hostile mob (after 5 s), or when you choose \"Act freely\"."),
    ('', A, 'Wingmen in Offensive mode take', "Wingmen take roles by themselves from their weapons and the squad order, given out again every second; the colour on the squad panel shows the role. Wingmen called back to you have none. You can set a role for one Wingman in the console's squad strip."),
    ('', A, '- **Guard:** with four', "- **Guard:** with four or more Wingmen in the fight the last melee one keeps by you (mobs coming for you, intercepts, shoves) and does not take your calls; while nothing threatens you it fights near you."),
    ('', A, '- **Calls for help:**', "- **Calls for help:** under 30 % health a Wingman calls for help: you hear a warning, and your other Wingmen within 32 blocks drop their targets and go for its attacker for 5 s. Damage without an attacker (fire, a fall) under 3 hearts is not called.\n- **Breaking off:** a hit that leaves a Wingman under 25 % health makes it break off by itself: it flies back to you, and the mobs on it turn to the nearest squadmate that fights. It goes back in at 60 % health, or after 8 s. It stays in the fight when you are under 40 % health yourself."),
    ('', A, "- **Intercepts:** an escort's", "- **Intercepts:** a Wingman's intercepts are counted: 4, 6 with a Deflector, 8 with a Deflector Mk II; after 1 s without one they come back one per 1.5 s, and with none left it cannot shoot projectiles down. The intercepts left show under its bar."),
    ('', A, 'Hold **X** for the command wheel. A paired', "Hold **X** for the command wheel. Its squad page has five slots: that one or there, back to me, the finisher, Send one more, Recall all. A paired Armory Remote, worn or carried, is enough for them. An Entanglement Relay on a quantum suit adds area suppression, the data link, the quantum recall and the suit actions (suit up, send the suit, remote pilot, Clean Slate); without it those slots are amber. See [Squad command](../suit/wingman_command.md)."),
    ('', A, '| scanRange |', "| scanRange | 24 | blocks round you in which a Wingman looks for targets by itself |"),

    ('', W, 'A paired Armory Remote (worn', "A paired Armory Remote (worn or carried) gives the basic orders: the whole SQUAD page and the manual settings of the console; the squad HUD shows as well. Area suppression, the quantum actions, the data link, the quantum recall and Suit up, Send the suit, Remote pilot and Clean Slate on the SUIT page need a quantum suit with an active <ItemLink id=\"mio_icif:module/item_module_entanglement_relay\" />; without it those slots are amber.\n\nYou need few orders: the Wingmen decide by themselves whom to fight, when to protect you and when to break off (see Wingman tactics on the Armory page)."),
    ('', W, 'Since 0.1.11.313 the wheel has', "The wheel has three pages, each slot one click: **Squad**, **Suit** and **Gear**. Scroll the mouse wheel or click the tabs on top to turn pages. It opens on Squad when you have Wingmen to order, else on Suit. While it is open the vanilla HUD is hidden; the line at the bottom says what the slot under the mouse does, or why it can't be used. Grey means not now, amber means it needs the relay, red is a dangerous action, and the gold rim is the squad finisher's charge."),
    ('', W, '| Focus |', "| Focus / Hold point | The slot at the top does what your crosshair says. On a creature: attack it until it is down (up to 128 blocks from the Wingman). On the ground: fly there and guard the point, engage hostile creatures within the hold radius (10 blocks), no fighting on the way. On the sky: each Wingman holds the place where it is now. With Shift: patrol a ring above the area and clear every hostile creature in it (14 blocks by default, server config suppressRadius); this needs the relay. |"),
    ('', W, '| Suppress |', "| Back to me / Act freely | Ends the orders; the Wingmen break off at once and stay by you. They shoot down projectiles and fight only what goes for you or for them. They are free again when you hit a hostile mob, or when you choose the slot again (it reads Act freely). |"),
    ('', W, '| Hold point |', DROP), ('', W, '| Form up |', DROP), ('', W, '| Fall back |', DROP), ('', W, '| Cease fire /', DROP),
    ('', W, '| Mode ▸ |', "| Send one more | Deploys the next suit that can fly from the Armory paired with your remote; with Shift, every suit that can. |\n| Recall all | Sends the Wingmen home to the Armory (with one selected, only that one). |"),
    ('', W, '**Mode page:**', "**Manual settings:** if you do not want to leave something to the Wingmen, use the second row of the squad strip in the Armory console. The first button chooses all Wingmen or one. The next ones set the stance (Auto stance, In the air, On foot), the role and cease fire. **Role:** with one Wingman selected, steps its role: automatic, vanguard, flanker, guard (melee) or automatic, suppressor, guard (ranged). With all selected, every Wingman goes back to automatic roles. A role that no longer fits the weapon in hand is not used. **Cease fire:** a Wingman picks no target of its own, answers no squadmate's call and draws no mobs; an attack order still runs, and it still shoots down projectiles at you. Cease fire stays through saves and recalls."),
    ('', W, '**Suit page:**', "**Suit page:** Suit up, Send suit, Pilot, Quantum recall, Call a piece, Clean Slate (red) (see Suit actions below)."),
    ('', W, 'Favorites and Hold position are gone', DROP),
    ('', W, '- **Eject:** the suit', "- **Eject:** the suit you wear leaves your body and assembles into a Wingman in front of you. It needs at least two armor pieces, none in need of repair; there is no launch cost, only the upkeep reserve is charged. It belongs to the Armory of your paired remote and takes that Armory's first free suit position when it goes home."),
    ('', W, '| Deflector | Escort', "| Deflector | Intercept range 5 → 7.5 blocks (Mk II 8.5) with a shorter interval; intercepts 4 → 6 (Mk II 8). |"),
    ('', W, 'While the command link works, a squad', ('with its mode (* = an individual mode), its order and distance,', 'with what it does and why (for example "Protects you: Skeleton" or "Badly hurt, breaks off"), or its order and distance,')),
    ('', W, '- When you block a blow', "- When you block a blow with a shield, a guard near, or a Wingman called back to you, dashes in, shoves the attacker 3 blocks back and staggers it (once per 2 s per Wingman)."),

    ('_zh_cn/', A, '- **模式：**', "- **它会做什么：** 僚机自己决定，不用设置模式。先后顺序是：击毁飞向你的敌方弹射物（敌对生物、正在追击你的生物、其他队伍或无队伍玩家射来的；药水和末影珍珠不拦）；自己残血时脱离战斗；战斗，先打你打过的，再打冲你来的，再打附近最近的敌对生物；没事做时跟着你。有三只以上的怪在追你时，僚机会把它们引开。小队面板上写着每架在做什么、为什么。你攻击的目标只对敌对生物召集全队；中立生物只在攻击你或收到命令时才会被攻击。\n- **回我身边：** 唯一需要你开口的事。在轮盘上选“回我身边”，僚机马上脱离战斗，留在你身边；它们仍会拦截弹射物，只打冲你或冲它们来的怪。你打了一只敌对生物（5 秒之后），或选了“自由行动”，它们就恢复自由。"),
    ('_zh_cn/', A, '进攻模式的僚机按武器', "僚机按武器和小队命令自动分工，每秒重新分一次；小队面板用颜色表示分工。被叫回你身边的僚机没有分工。可以在控制台的小队栏为单架僚机设定分工。"),
    ('_zh_cn/', A, '- **护卫：** 进攻的僚机', "- **护卫：** 参战的僚机有 4 架或更多时，最后一架近战留在你身边（打冲你来的怪、拦截、推开贴近的怪），不参与你点名的目标；你身边没有威胁时，它也在你附近参战。"),
    ('_zh_cn/', A, '- **呼救：**', "- **呼救：** 生命值低于 30% 时僚机会呼救：你会听到警示音，附近 32 格内的其他僚机放下手头的目标，去打伤它的敌人 5 秒。没有攻击者的伤害（着火、摔落）不到 3 颗心不会呼叫。\n- **脱离：** 挨打后生命值低于 25% 时，僚机自己脱离战斗，飞回你身边，盯着它的怪转向最近的一架参战队友。生命值恢复到 60%，或过了 8 秒，它再回去打。你自己的生命值低于 40% 时，它不会退。"),
    ('_zh_cn/', A, '- **拦截：** 护卫模式', "- **拦截：** 每架僚机的拦截有次数：4 次，有偏导器 6 次、偏导器 Mk II 8 次；1 秒没有拦截后每 1.5 秒恢复 1 次，用完时无法拦截。血条下方显示剩余拦截次数。"),
    ('_zh_cn/', A, '按住 **X** 打开指挥轮盘。已配对', "按住 **X** 打开指挥轮盘。“小队”页只有五格：打它或守这里、回我身边、小队合击、再派一架、召回全部，有已配对的武装库遥控器（戴着或带在身上）就能用。量子套装装有量子纠缠中继器时，还能使用区域压制、数据链、量子回收和战甲动作（换装、脱甲出击、远程驾驶、清白协议）；没有中继器时这些格子显示为琥珀色。详见[小队指挥](../suit/wingman_command.md)。"),
    ('_zh_cn/', A, '| scanRange |', "| scanRange | 24 | 僚机自己找目标的范围（你周围的格数） |"),

    ('_zh_cn/', W, '已配对的武装库遥控器（戴着', "已配对的武装库遥控器（戴着或带在背包里）可以下达基本命令：“小队”页的全部内容和控制台里的手动设置，编队 HUD 也照常显示。区域压制、量子行动、数据链、量子回收和“战甲”页的换装、脱甲出击、远程驾驶、清白协议需要装有已启用 <ItemLink id=\"mio_icif:module/item_module_entanglement_relay\" /> 的量子套装，没有时这些格子显示为琥珀色。\n\n需要你下的命令很少：打谁、什么时候护着你、什么时候退下来，僚机都自己判断（见武装库页的“僚机战术”）。"),
    ('_zh_cn/', W, '自 0.1.11.313 起，轮盘', "轮盘分成三页，每格点一下就执行：**小队**、**战甲**、**装备**。滚动鼠标滚轮或点击上方的页签翻页。有可指挥的僚机时打开在“小队”页，否则打开在“战甲”页。轮盘打开时原版 HUD 隐藏；鼠标停在格子上时，底部一行说明它做什么，不能用时说明原因。灰色表示现在不能用，琥珀色表示需要中继器，红色表示危险操作，金色边是小队合击的充能。"),
    ('_zh_cn/', W, '| 集中攻击 |', "| 集中攻击 / 驻守此点 | 最上面一格按准星所指来做。指着生物：攻击它直到倒下（距僚机最远 128 格）。指着地面：飞过去守住那里，攻击待机半径（10 格）内的敌对生物，途中不交战。指着天空：每架僚机在自己现在的位置驻守。按住 Shift：在区域上空巡航，清除范围（默认 14 格，服务器配置 suppressRadius）内的所有敌对生物，需要中继器。 |"),
    ('_zh_cn/', W, '| 区域压制 |', "| 回我身边 / 自由行动 | 结束命令，马上脱离战斗，回到你身边。它们会拦截弹射物，只打冲你或冲它们来的怪。你打了一只敌对生物，或再选一次（显示为“自由行动”），它们就恢复自由。 |"),
    ('_zh_cn/', W, '| 驻守此点 |', DROP), ('_zh_cn/', W, '| 归队 |', DROP), ('_zh_cn/', W, '| 撤退 |', DROP), ('_zh_cn/', W, '| 停火 / 开火 |', DROP),
    ('_zh_cn/', W, '| 模式 ▸ |', "| 再派一架 | 从遥控器配对的武装库派出下一套可以出动的套装；按住 Shift 时派出所有可以出动的套装。 |\n| 召回全部 | 让僚机飞回武装库（选中一架时只召回那一架）。 |"),
    ('_zh_cn/', W, '**模式子页：**', "**手动设置：** 不想交给僚机自己决定时，用武装库控制台小队栏的第二行。第一个按钮选择全部僚机或其中一架，后面三个设定立场（自动立场、空中、地面）、分工和停火。**分工：** 选中一架僚机时，依次切换它的分工：自动、先锋、侧翼、护卫（近战）或自动、压制、护卫（远程）；选中全部时，所有僚机改回自动分工。换了武器后不合适的分工不再生效。**停火：** 僚机不再自己挑目标，也不替队友出手、不吸引仇恨，但你下达的集中攻击照常执行，射向你的弹射物也照样拦截。停火在存档和召回后保留。"),
    ('_zh_cn/', W, '**战甲页：**', "**战甲页：** 换装、脱甲出击、远程驾驶、量子回收、单件召唤、清白协议（红色）（见下文“战甲动作”）。"),
    ('_zh_cn/', W, '原来的“常用”', DROP),
    ('_zh_cn/', W, '- **脱甲出击：** 你身上', "- **脱甲出击：** 你身上的套装离开身体，在你面前组成一架僚机。至少要有两件护甲，且都不需要维修；不收发射费，只预充维持费储备。它属于遥控器配对的武装库，回家时放进那里第一个空位。"),
    ('_zh_cn/', W, '| 偏导器 | 防卫护航', "| 偏导器 | 拦截范围从 5 格增加到 7.5 格（Mk II 8.5 格），拦截间隔更短；拦截次数从 4 次增加到 6 次（Mk II 8 次）。 |"),
    ('_zh_cn/', W, '指挥链路有效时，左侧', ('列出每架僚机的模式（* 为单独模式）、命令与距离、', '列出每架僚机在做什么和原因（例如“护你：骷髅”“残血脱离”）或命令与距离、')),
    ('_zh_cn/', W, '- 你用盾牌挡住', "- 你用盾牌挡住攻击时，附近一架护卫或被你叫回身边的僚机会冲过来把攻击者推开 3 格并硬直它（每架 2 秒一次）。"),

    ('_ja_jp/', A, '- **モード：**', "- **何をするか：** 僚機は自分で判断する。設定するモードはない。順番は次のとおり：あなたに飛んでくる敵の飛び道具を破壊する（敵対モブ、あなたを狙うモブ、別チームかチームなしのプレイヤーのもの。ポーションとエンダーパールは通す）。大きく傷つくと戦闘を離れる。戦う（まずあなたが攻撃した相手、次にあなたに向かうモブ、次に近くの敵対モブ）。することがなければあなたについて来る。3 体以上のモブがあなたを狙うと、僚機が引き離す。各機が何をなぜしているかは小隊パネルに出る。あなたの攻撃で小隊が呼ばれるのは敵対モブだけ。中立の生物はあなたを攻撃したときか、命令でだけ攻撃する。\n- **そばに戻れ：** あなたが伝えるのはこれだけでよい。ホイールで「そばに戻れ」を選ぶと、僚機はすぐに戦闘を離れてあなたのそばに付く。飛び道具は迎撃し、あなたか自分に向かう相手とだけ戦う。あなたが敵対モブを攻撃する（5 秒後から）か、「自由行動」を選ぶと、また自由に動く。"),
    ('_ja_jp/', A, '攻撃モードの僚機は武器', "僚機は武器と編隊の順で自動的に役割を持ち、毎秒振り直される。編隊パネルの色が役割を示す。そばに呼び戻した僚機には役割がない。コンソールの小隊の行で 1 機ずつ役割を指定できる。"),
    ('_ja_jp/', A, '- **護衛：** 攻撃する僚機', "- **護衛：** 戦う僚機が 4 機以上のとき、最後の近接 1 機はあなたのそばに残り（あなたに向かうモブ、迎撃、押しのけ）、指名攻撃には加わらない。あなたのそばに脅威がなければ、近くの戦闘に加わる。"),
    ('_ja_jp/', A, '- **支援要請：**', "- **支援要請：** 体力が 30% を切ると僚機は支援を求める：警告音が鳴り、32 ブロック以内の他の僚機が目標を捨てて 5 秒間その攻撃者を狙う。攻撃者のいないダメージ（炎上・落下）はハート 3 個未満なら呼ばない。\n- **離脱：** 攻撃を受けて体力が 25% を切ると、僚機は自分で戦闘を離れてあなたのそばへ戻り、その僚機を狙うモブは最寄りの戦闘中の仲間へ向かう。体力が 60% に戻るか 8 秒たつと戦闘に戻る。あなたの体力が 40% 未満のときは離れない。"),
    ('_ja_jp/', A, '- **迎撃：** 護衛の', "- **迎撃：** 僚機の迎撃には回数がある：4 回、デフレクターで 6 回、デフレクター Mk II で 8 回。1 秒迎撃しないと 1.5 秒ごとに 1 回戻り、使い切ると飛び道具を迎撃できない。残りの迎撃回数はバーの下に出る。"),
    ('_ja_jp/', A, '**X** を押し続けるとコマンドホイールが開く。ペア', "**X** を押し続けるとコマンドホイールが開く。「小隊」ページは 5 マスだけ：攻撃か地点防衛、そばに戻れ、連携攻撃、もう一機出撃、全機帰還。ペアリングした武装庫リモコン（装着か所持）があれば使える。スーツに載せた量子もつれ中継器は、区域制圧、データリンク、量子回収、スーツ動作（換装、脱甲出撃、遠隔操縦、クリーンスレート）を追加する。中継器がないと、そのマスは琥珀色になる。[小隊指揮](../suit/wingman_command.md)を参照。"),
    ('_ja_jp/', A, '| scanRange |', "| scanRange | 24 | 僚機が自分で目標を探す、あなたの周囲のブロック数 |"),

    ('_ja_jp/', W, 'ペアリング済みの武装庫リモコン', "ペアリング済みの武装庫リモコン（装着か所持）で基本命令を出せる：「小隊」ページのすべてとコンソールの手動設定。編隊 HUD も表示される。区域制圧、量子アクション、データリンク、量子回収、「スーツ」ページの換装・脱甲出撃・遠隔操縦・クリーンスレートは <ItemLink id=\"mio_icif:module/item_module_entanglement_relay\" /> が有効な量子スーツが必要で、ないときは琥珀色になる。\n\n必要な命令は少ない：誰と戦うか、いつあなたを守るか、いつ退くかは僚機が自分で判断する（武装庫ページの「僚機の戦術」を参照）。"),
    ('_ja_jp/', W, '0.1.11.313 から、ホイール', "ホイールは 3 ページで、どのマスも 1 クリックで実行する：**小隊**、**スーツ**、**装備**。マウスホイールか上のタブでページをめくる。命令できる僚機がいれば「小隊」、いなければ「スーツ」で開く。開いている間はバニラ HUD が隠れ、下の 1 行にマウスの下のマスの説明か、使えない理由が出る。灰色は今は使えない、琥珀色は中継器が必要、赤は危険な操作、金色の縁は小隊連携攻撃のチャージ。"),
    ('_ja_jp/', W, '| 集中攻撃 |', "| 集中攻撃 / ここを守る | 一番上のマスは照準の先で動作が決まる。生物：倒すまで攻撃する（僚機から最大 128 ブロック）。地面：そこへ飛んで守り、待機半径（10 ブロック）内の敵対生物と戦う。移動中は戦わない。空：各僚機が今いる位置を守る。Shift を押しながら：区域の上空を周回し、範囲（初期値 14 ブロック、サーバー設定 suppressRadius）内の敵対生物をすべて倒す。中継器が必要。 |"),
    ('_ja_jp/', W, '| 制圧 |', "| そばに戻れ / 自由行動 | 命令を終了し、すぐに戦闘を離れてあなたのそばに付く。飛び道具は迎撃し、あなたか自分に向かう相手とだけ戦う。あなたが敵対モブを攻撃するか、もう一度選ぶ（「自由行動」と表示）と、また自由に動く。 |"),
    ('_ja_jp/', W, '| ここを守る |', DROP), ('_ja_jp/', W, '| 編隊復帰 |', DROP), ('_ja_jp/', W, '| 後退 |', DROP), ('_ja_jp/', W, '| 撃ち方やめ /', DROP),
    ('_ja_jp/', W, '| モード ▸ |', "| もう一機出撃 | リモコンとペアリングした武装庫から次に出撃できるスーツを出す。Shift を押しながらだと、出撃できるすべてのスーツを出す。 |\n| 全機帰還 | 僚機を武装庫へ帰す（1 機を選んでいるときはその機体だけ）。 |"),
    ('_ja_jp/', W, '**モードのサブページ：**', "**手動設定：** 僚機に任せたくないことは、武装庫コンソールの小隊の行の 2 段目で設定する。最初のボタンで全機か 1 機を選び、残りの 3 つでスタンス（自動スタンス、空中、地上）、役割、撃ち方やめを設定する。**役割：** 1 機を選んでいると、その役割を順に切り替える：自動、先鋒、側面、護衛（近接）または自動、制圧、護衛（遠距離）。全機を選んでいると、全僚機が自動に戻る。武器を持ち替えて合わなくなった役割は使われない。**撃ち方やめ：** 僚機は自分で目標を選ばず、仲間の救援にも行かず、敵を引きつけない。あなたの集中攻撃命令は実行し、あなたへの飛び道具も迎撃し続ける。セーブや回収の後も残る。"),
    ('_ja_jp/', W, '**スーツページ：**', "**スーツページ：** 換装、脱甲出撃、遠隔操縦、量子回収、単体召喚、クリーンスレート（赤）（下記「スーツの動作」）。"),
    ('_ja_jp/', W, '「よく使う」と', DROP),
    ('_ja_jp/', W, '- **脱甲出撃：** 着て', "- **脱甲出撃：** 着ているスーツが体を離れ、あなたの前で僚機になる。防具 2 つ以上が必要で、修理の要るものがあってはならない。発射費はなく、維持費の予備だけが充電される。リモートと対になった武装庫に属し、帰るときはそこの最初の空き位置に入る。"),
    ('_ja_jp/', W, '| デフレクター | 防衛', "| デフレクター | 迎撃範囲 5 → 7.5 ブロック（Mk II 8.5）、迎撃間隔が短くなる。迎撃回数 4 → 6（Mk II 8）。 |"),
    ('_ja_jp/', W, '指揮リンクが働いている間', ('並べ、モード（* は個別モード）、命令と距離、', '並べ、何をなぜしているか（例：「守る：スケルトン」「損傷大・離脱」）か命令と距離、')),
    ('_ja_jp/', W, '- 盾で攻撃を防ぐ', "- 盾で攻撃を防ぐと、近くの護衛か、そばに呼び戻した僚機が飛んできて攻撃者を 3 マス押し返し、よろめかせる（各機 2 秒に 1 回）。"),
]

pages = {}
for lang, page, start, new in LINES:
    path = os.path.join(M, lang + page)
    if path not in pages:
        pages[path] = open(path, newline='', encoding='utf-8').read()
    text = pages[path]
    if isinstance(new, tuple):
        if new[1] not in text:
            assert text.count(new[0]) == 1, (path, new[0])
            text = text.replace(new[0], new[1])
    elif new is None or new not in text:
        lines = text.split('\n')
        hits = [i for i, line in enumerate(lines) if line.startswith(start)]
        if new is None and not hits:
            continue
        assert len(hits) == 1, (path, start, len(hits))
        if new is None:
            del lines[hits[0]]
            if hits[0] < len(lines) and lines[hits[0]] == '' and lines[hits[0] - 1] == '':
                del lines[hits[0]]
        else:
            lines[hits[0]] = new
        text = '\n'.join(lines)
    pages[path] = text
for path, text in pages.items():
    open(path, 'w', newline='', encoding='utf-8').write(text)
print('pages:', len(pages))
