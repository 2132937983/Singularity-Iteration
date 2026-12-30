#!/usr/bin/env python3
"""0.1.11.447 language values (en_us / zh_cn / ja_jp / ru_ru): the suit system (bay, schemes, disciplines, reflexes, couplings),
the 24 units with their figures, the refusals, the fitting panel and the server options.
The texts of the units name no numbers: the figures are lines of their own that the game fills in (common/suit/rule/Figure).
A value per language. Idempotent; keeps the line endings of each file. With --check it only reports missing or different keys
and removed keys that are still present.
Usage: lang_111447.py <repo root> [--check]
"""
import json
import os
import re
import sys
from collections import OrderedDict

ROOT = sys.argv[1] if len(sys.argv) > 1 else '.'
CHECK = '--check' in sys.argv[2:]
LANG = os.path.join(ROOT, 'src/main/resources/assets/mio_icif/lang')
LANGS = ('en_us', 'zh_cn', 'ja_jp', 'ru_ru')
KEYS = OrderedDict()


def put(prefix, table):
    for key, texts in table.items():
        assert len(texts) == 4, prefix + key
        KEYS[prefix + key] = dict(zip(LANGS, texts))


# ---------------------------------------------------------------- the units: name, description
UNITS = {
    'ore_scanner': (
        ('Seismic Ore Scanner', '地震矿物扫描仪', '震探鉱石スキャナー', 'Сейсмический сканер руды'),
        ('Sends a sonar pulse into the ground while you move. Ores light up when the echo reaches them. From level 2 the console can filter by ore tag.',
         '移动时向地层发出声呐脉冲，回波到达矿物时矿物高亮。二级起可在控制台按矿石标签筛选。',
         '移動中に地中へソナーを打ち、反響が届いた鉱石を光らせる。レベル 2 からコンソールで鉱石タグを絞り込める。',
         'На ходу посылает в грунт сонарный импульс. Руда светится, когда до неё доходит эхо. С уровня 2 в консоли есть фильтр по тегу руды.')),
    'grid_telemetry': (
        ('Grid Telemetry Sensor', '电网遥测传感器', '電網テレメトリセンサー', 'Датчик телеметрии энергосети'),
        ('Shows the voltage tier and the EU flow of the block in view and of your chunk. Rests when there is no grid near you.',
         '显示视线方块与所在区块的电压等级和 EU 流量。附近没有电网时待命。',
         '視線先のブロックと今いるチャンクの電圧階級と EU 流量を表示する。近くに電網がなければ待機する。',
         'Показывает класс напряжения и поток EU блока в прицеле и вашего чанка. Отдыхает, если рядом нет сети.')),
    'entity_esp': (
        ('Biometric Scanner (ESP)', '生物扫描仪（ESP）', '生体スキャナー（ESP）', 'Сканер существ (ESP)'),
        ('Marks the creatures around you with type, distance and health. From level 2 the target card also shows the exact health and the armour.',
         '标记周围的生物，显示类型、距离与生命值。二级起目标卡片还会显示精确生命值与护甲值。',
         '周囲の生物に種類・距離・体力を表示する。レベル 2 から目標カードに正確な体力と防御力も出る。',
         'Отмечает существ вокруг: вид, дистанция, здоровье. С уровня 2 карточка цели показывает точное здоровье и броню.')),
    'behavior_predictor': (
        ('Behavior Predictor', '行为预测器', '行動予測器', 'Предиктор поведения'),
        ('Draws the path creatures take in the next second, counts down to attacks before they start and ranks the three most dangerous ones. From level 2 it unlocks Time Dilation.',
         '画出生物下一秒的路径，在攻击开始前倒数，并为最危险的三个生物排序。二级起解锁时间扭曲。',
         '生物の 1 秒先の進路を描き、攻撃が始まる前に秒読みし、最も危険な 3 体に順位を付ける。レベル 2 で時間歪曲を解放する。',
         'Рисует путь существ на секунду вперёд, отсчитывает время до атаки и выделяет трёх самых опасных. С уровня 2 открывает искажение времени.')),
    'holomap': (
        ('Tactical 3D Holomap', '战术3D全息地图', '戦術3Dホロマップ', 'Тактическая 3D-голокарта'),
        ('A box hologram of the terrain, the creatures and your Wingmen. From level 2 it projects the holo table that takes orders by click.',
         '以立方体全息影像显示地形、生物与僚机。二级起可投射全息台，点击即可下达命令。',
         '地形・生物・僚機を立方体のホログラムで映す。レベル 2 からクリックで命令できるホロ卓を投影する。',
         'Голограмма местности, существ и ведомых. С уровня 2 проецирует голостол, где приказы отдают щелчком.')),
    'threat_sensor': (
        ('Threat Sensor', '威胁传感器', '脅威センサー', 'Датчик угроз'),
        ('Yellow when a creature looks at you, red when it hunts you. Counts down to incoming arrows, fireballs, lit TNT and swelling creepers, and shows which way to step aside.',
         '生物注视你时发黄色警告，锁定你时发红色警告。为飞来的箭与火球、已点燃的 TNT 和膨胀的苦力怕倒计时，并指示闪避方向。',
         '見られていれば黄、狙われていれば赤で警告する。飛来する矢・火球、着火した TNT、膨らむクリーパーを秒読みし、避ける向きを示す。',
         'Жёлтый — существо смотрит на вас, красный — охотится. Отсчитывает время до стрел, огненных шаров, зажжённого TNT и раздувшихся криперов и подсказывает, куда уйти.')),
    'deflector': (
        ('Quantum Deflector', '量子偏转器', '量子偏向器', 'Квантовый дефлектор'),
        ('Shield points that take each hit before the armour and your health. They refill 3 s after the last hit, for EU. From level 2 it unlocks Force Field.',
         '护盾先于护甲和生命承受伤害。最后一次受伤 3 秒后开始回充，按点付 EU。二级起解锁力场展开。',
         '防具と体力より先に被弾を受けるシールド。最後の被弾から 3 秒後に EU を払って回復する。レベル 2 で力場展開を解放する。',
         'Щит принимает удар раньше брони и здоровья. Восполняется за EU через 3 с после последнего удара. С уровня 2 открывает силовое поле.')),
    'smart_guidance': (
        ('Fire-Control Computer', '火控计算机', '火器管制コンピュータ', 'Компьютер управления огнём'),
        ('Draws the arc, the impact point and the lead of your shot. Locks hostile creatures in the frame and steers your shots to them, 300 EU each. From level 2 a multishot weapon shows all three paths.',
         '画出弹道弧线、落点与提前量。框内的敌对生物会被锁定，你的弹射物自动飞向它们，每发 300 EU。二级起多重射击显示全部三发弹道。',
         '弾道の弧、着弾点、偏差を描く。枠内の敵対生物をロックし、弾をそこへ誘導する（1 発 300 EU）。レベル 2 から拡散の 3 発すべての弾道を表示する。',
         'Рисует дугу, точку попадания и упреждение. Захватывает врагов в рамке и ведёт к ним ваши снаряды, 300 EU за каждый. С уровня 2 видны все три траектории тройного выстрела.')),
    'resonance_field': (
        ('Resonance Deconstruction Field', '力场共振解体', '力場共振解体', 'Полевой резонансный разлом'),
        ('A standing wave breaks the blocks around you while you walk and pulls the drops in. Nothing below your feet, no containers, no machines. Crouch to stop it. 60 EU + 40 EU x hardness per block.',
         '行走时，驻波粉碎身体周围的方块并吸入掉落物。不挖脚下，不破坏容器和机器。潜行即停。每个方块 60 EU + 40 EU × 硬度。',
         '歩くと定在波が周囲のブロックを砕き、ドロップを引き寄せる。足元・コンテナ・機械は壊さない。スニークで停止。1 ブロック 60 EU + 40 EU × 硬度。',
         'На ходу стоячая волна дробит блоки вокруг вас и притягивает добычу. Не трогает блоки под ногами, контейнеры и машины. Присядьте, чтобы остановить. 60 EU + 40 EU x твёрдость за блок.')),
    'myofiber': (
        ('Nano Myofiber', '纳米肌纤维', 'ナノ筋繊維', 'Наномиофибра'),
        ('Artificial muscle in the leggings: a faster sprint and a step of one block. Syncs with an active nanosaber: attack speed and armour penetration.',
         '织入护腿的人造肌肉：疾跑更快，直接迈上一格。与开启的纳米剑高频同步：攻击速度与护甲穿透。',
         'レギンスに織り込んだ人工筋肉。疾走が速くなり、1 ブロックの段差を歩いて越える。起動したナノセイバーと同期し、攻撃速度と防具貫通を得る。',
         'Искусственные мышцы в поножах: быстрый бег и шаг на целый блок. Синхронизируется с включённой наносаблей: скорость атаки и пробивание брони.')),
    'thermoregulator': (
        ('Thermal Control System', '热调节系统', '熱制御システム', 'Система терморегуляции'),
        ('A heat pump with fold-out fins. No freezing, less fire and lava damage. The nano core sheds heat faster and holds more of it; an overheat does not slow you. The room on chest and legs adds up.',
         '热泵与可展开的散热鳍片。不会冻结，火焰与熔岩伤害降低。纳米核心散热更快、热量上限更高，过热时不减速。胸甲与护腿的上限相加。',
         'ヒートポンプと展開式フィン。凍結せず、炎と溶岩のダメージが減る。ナノコアの放熱が速く、熱の上限が上がり、過熱しても遅くならない。胸と脚の上限は合算される。',
         'Тепловой насос с раскладными рёбрами. Нет обморожения, меньше урона от огня и лавы. Наноядро быстрее остывает и вмещает больше тепла; перегрев не замедляет. Запас груди и ног складывается.')),
    'emp_emitter': (
        ('Electronic Warfare Array', '电子战阵列', '電子戦アレイ', 'Комплекс РЭБ'),
        ('Always jams: hostile creatures beyond its range lose you and guided weapons cannot lock you (not bosses, nor a creature you hit in the last 5 s). Its pulse erases hostile shots, stops creeper fuses and stuns machines.',
         '常驻干扰：范围外的敌对生物失去你的踪迹，制导武器无法锁定你（首领和你 5 秒内打过的生物除外）。脉冲抹除敌方弹体，中止苦力怕引爆，使机械类生物眩晕。',
         '常時妨害：範囲外の敵対生物はあなたを見失い、誘導兵器はロックできない（ボスと 5 秒以内に攻撃した相手を除く）。パルスは敵弾を消し、クリーパーの起爆を止め、機械を気絶させる。',
         'Постоянные помехи: враги дальше указанной дистанции теряют вас, а управляемое оружие не захватывает (кроме боссов и тех, кого вы ударили за 5 с). Импульс стирает вражеские снаряды, гасит криперов и глушит машины.')),
    'optical_camo': (
        ('Optical Camouflage', '光学迷彩', '光学迷彩', 'Оптическая маскировка'),
        ('Always: the coat cools to the air around it, creatures notice you later. Its action bends light around you: creatures beyond 2.5 blocks lose sight of you while the heat allows. An attack, a hit, an EMP or an overheat ends it.',
         '常驻：涂层冷却到环境温度，生物更晚才发现你。行动：光线绕过你，2.5 格外的生物看不见你，直到热量用尽。攻击、受击、EMP 或过热会使其结束。',
         '常時：コートが外気温まで冷え、生物に気付かれにくい。アクション：光を曲げ、熱が許す間 2.5 ブロックより遠い生物から見えなくなる。攻撃・被弾・EMP・過熱で終わる。',
         'Постоянно: покрытие остывает до температуры воздуха, существа замечают вас позже. Действие: свет огибает вас, и дальше 2,5 блока вас не видно, пока позволяет нагрев. Атака, попадание, ЭМИ или перегрев прерывают его.')),
    'toxin_filter': (
        ('Environment Seal', '环境密封', '環境シール', 'Герметизация'),
        ('Filters the air and lets water slide off. No poison or wither, less radiation, no water drag. From level 2 no hunger or nausea either. A full nano suit with it is radiation-proof.',
         '过滤空气，水从表面滑落。免疫中毒与凋零，辐射降低，水中不减速。二级起也免疫饥饿与反胃。整套纳米战甲装上它可完全防辐射。',
         '空気をろ過し、水をはじく。毒と衰弱を受けず、放射線が減り、水中で遅くならない。レベル 2 から空腹と吐き気も防ぐ。ナノスーツ一式なら放射線を完全に防ぐ。',
         'Фильтрует воздух и отталкивает воду. Нет яда и иссушения, меньше радиации, вода не тормозит. С уровня 2 нет голода и тошноты. Полный нанокостюм с ней непроницаем для радиации.')),
    'micro_capacitor': (
        ('Micro-Energy Lattice', '微能晶格', 'マイクロエネルギー格子', 'Энергорешётка'),
        ('Capacitor cells and a photovoltaic coat grown into the piece. More storage; charges the suit from your steps and from open daylight, even when it is empty. A charged electric tool in the hand digs faster.',
         '生长在甲片里的电容单元与光伏涂层。储能更多，走路和露天日光都会给战甲充电，没电时也能工作。手中有电的电动工具挖得更快。',
         '部位に育てたキャパシタと光発電コート。蓄電量が増え、歩行と日光でスーツを充電する。空のスーツでも働く。手に持つ充電済みの電動工具が速く掘る。',
         'Конденсаторы и фотопокрытие, выращенные в детали. Больше запас; заряжает костюм от шагов и дневного света, даже если он пуст. Заряженный электроинструмент в руке копает быстрее.')),
    'shock_gel': (
        ('Adaptive Soles', '自适应足底', 'アダプティブソール', 'Адаптивные подошвы'),
        ('Shock gel and gecko setae in the boots. Cheaper fall protection, a rebound jump after a landing, grip on ice, soul sand and honey. Sneak into a wall to climb it; from level 2 you cling without sliding.',
         '靴中的冲击凝胶与刚毛。摔落防护更省电，落地后立即起跳可反弹，在冰、灵魂沙与蜂蜜块上站得稳。潜行贴墙向前即可攀爬，二级起贴墙不下滑。',
         'ブーツの衝撃ゲルと吸着セタ。落下防護が安くなり、着地直後のジャンプが弾み、氷・ソウルサンド・ハチミツでも滑らず遅くならない。スニークで壁に向かうと登る。レベル 2 から滑り落ちない。',
         'Гель и щетинки в ботинках. Дешевле защита от падения, отскок после приземления, сцепление на льду, песке душ и меде. Присядьте лицом к стене, чтобы лезть; с уровня 2 не сползаете.')),
    'recon_cloud': (
        ('Nano Recon Cloud', '纳米侦察云', 'ナノ偵察雲', 'Наносенсорная разведывательная сеть'),
        ('A swarm of nano sensors. The creatures in it glow for you through walls, without a visor. Level 1 covers a cone ahead, from level 2 everything around you.',
         '纳米传感器群。其中的生物透过墙壁对你发光，无需面罩。一级覆盖前方扇形，二级起覆盖四周。',
         'ナノセンサーの群れ。中の生物が壁越しに光って見える。バイザー不要。レベル 1 は前方の扇形、レベル 2 から全周。',
         'Рой наносенсоров. Существа в нём светятся для вас сквозь стены, без визора. Уровень 1 — конус впереди, с уровня 2 — всё вокруг.')),
    'kinetic_mesh': (
        ('Kinetic Armor Mesh', '动能装甲网', '運動装甲メッシュ', 'Кинетическая бронесетка'),
        ('The weave locks into plates for a moment and cuts the damage that is left after the armour (95 % at most in total). It also syncs with an active nanosaber.',
         '织物短时锁合成装甲板，削减护甲之后剩余的伤害（总吸收最多 95%）。也与开启的纳米剑高频同步。',
         '織物がしばらく装甲板に固まり、防具の後に残るダメージを減らす（合計 95% まで）。起動したナノセイバーとも同期する。',
         'Ткань на время смыкается в пластины и режет урон, оставшийся после брони (всего не более 95 %). Также синхронизируется с включённой наносаблей.')),
    'self_repair': (
        ('Self-Repair Coat', '自修复涂层', '自己修復コート', 'Самовосстанавливающееся покрытие'),
        ('Mends you after a while without damage and attacks. Each step costs EU.',
         '一段时间未受伤也未攻击后开始治疗你。每次治疗消耗 EU。',
         'しばらく被弾も攻撃もしなければ体力を治す。1 回ごとに EU を使う。',
         'Лечит вас, если какое-то время нет урона и атак. Каждый шаг расходует EU.')),
    'phase_jump_drive': (
        ('Phase Jump Drive', '相位跃迁驱动器', '位相跳躍ドライブ', 'Привод фазового скачка'),
        ('Folds the space ahead of the suit: a jump to the point you look at, never through walls. No fall damage right after it.',
         '折叠战甲前方的空间：瞬移到视线所指的位置，不会穿墙。跃迁后短时间内不受摔落伤害。',
         '前方の空間を折りたたみ、見ている地点へ跳ぶ。壁は抜けない。直後は落下ダメージを受けない。',
         'Складывает пространство перед костюмом: прыжок в точку взгляда, но не сквозь стены. Сразу после него нет урона от падения.')),
    'phase_modulator': (
        ('Phase Modulator', '相位调制器', '位相変調器', 'Фазовый модулятор'),
        ('Shifts the suit out of phase: creature, projectile and blast damage passes through you; no attacks or mining meanwhile. Lava, fire, drowning and the void still hurt. From level 2 a shock wave ends it.',
         '使战甲与物质相位错开：生物、投射物与爆炸伤害穿过你，期间不能攻击或挖掘。岩浆、火焰、溺水与虚空仍有伤害。二级起结束时放出冲击波。',
         'スーツの位相をずらし、生物・飛び道具・爆発のダメージをすり抜ける。その間は攻撃も採掘もできない。溶岩・炎・溺水・奈落は防げない。レベル 2 から終了時に衝撃波を放つ。',
         'Выводит костюм из фазы: урон от существ, снарядов и взрывов проходит сквозь вас; атаковать и копать нельзя. Лава, огонь, вода и бездна по-прежнему опасны. С уровня 2 завершается ударной волной.')),
    'coherence_capacitor': (
        ('Coherence Capacitor', '相干电容器', 'コヒーレンスキャパシタ', 'Когерентный конденсатор'),
        ('Holds more quantum coherence for the actions and restores it faster.',
         '为行动储存更多相干度，恢复也更快。',
         'アクション用のコヒーレンスを多く蓄え、回復も速くする。',
         'Хранит больше когерентности для действий и быстрее её восстанавливает.')),
    'entanglement_relay': (
        ('Entanglement Relay', '量子纠缠中继器', '量子もつれ中継器', 'Ретранслятор квантовой запутанности'),
        ('The command link to your Wingmen: squad HUD, orders by ping and wheel, quantum recall. Its action: all Wingmen in this dimension strike your targets at the same moment.',
         '与僚机的指挥链路：小队 HUD、标点与轮盘命令、量子回收。行动：本维度全部僚机同时打击你的目标。',
         '僚機への指揮リンク：小隊 HUD、ピンとホイールの命令、量子回収。アクション：この次元の全僚機が同時に目標を撃つ。',
         'Канал управления ведомыми: HUD звена, приказы меткой и колесом, квантовый отзыв. Действие: все ведомые этого измерения бьют по вашим целям одновременно.')),
    'compute_core': (
        ('Quantum Compute Core', '量子演算核心', '量子演算コア', 'Квантовое вычислительное ядро'),
        ('A second processor for the suit computer. While it runs you choose a second discipline to focus, and coherence comes back faster.',
         '战甲计算机的第二处理器。运行时可以再选一门主频学科，相干度恢复也更快。',
         'スーツの第 2 プロセッサ。稼働中は 2 つ目の分野を主周波にでき、コヒーレンスの回復も速くなる。',
         'Второй процессор костюма. Пока он работает, можно выбрать вторую дисциплину, а когерентность восстанавливается быстрее.')),
}
RENAMED = ('smart_guidance', 'thermoregulator', 'emp_emitter', 'toxin_filter', 'micro_capacitor', 'shock_gel')
MK2_ITEMS = set()
for unit, (name, text) in UNITS.items():
    put('module.mio_icif.' + unit, {'': name, '.desc': text})
    if unit in RENAMED:
        put('item.mio_icif.module.item_module_' + unit, {'': name, '_mk2': tuple(n + ' Mk.II' for n in name)})
        if unit != 'smart_guidance':
            put('mio_icif.configuration.nano.unit.' + unit, {'': name, '.tooltip': tuple(p + n for p, n in zip(('Switch: ', '开关：', 'スイッチ：', 'Переключатель: '), name))})
put('mio_icif.configuration.nano.unit.threat_sensor', {'': UNITS['threat_sensor'][0], '.tooltip': tuple(p + n for p, n in zip(('Switch: ', '开关：', 'スイッチ：', 'Переключатель: '), UNITS['threat_sensor'][0]))})

# the nano actions (the quantum ones have quantum.mio_icif.action.*)
put('module.mio_icif.', {
    'myofiber.action': ('Kinetic Dash', '动能冲刺', 'キネティックダッシュ', 'Кинетический рывок'),
    'emp_emitter.action': ('EMP', '电磁脉冲', '電磁パルス', 'ЭМИ'),
    'optical_camo.action': ('Optical Camouflage', '光学迷彩', '光学迷彩', 'Оптическая маскировка'),
    'recon_cloud.action': ('Recon Cloud', '侦察云', '偵察雲', 'Облако разведки'),
    'kinetic_mesh.action': ('Hardened Mesh', '硬化网甲', '硬化メッシュ', 'Жёсткая сетка'),
})
put('module.mio_icif.tooltip.', {
    'old': ('Now part of the %s. Install it as it is, or craft it into one.', '已并入%s。可以直接安装，也可以合成为新单元。',
            '%sに統合済み。このまま装着でき、クラフトで新ユニットにもなる。', 'Теперь часть модуля «%s». Можно установить как есть или переделать на верстаке.'),
    'class.shared': ('Fits: %1$s · both suits · bay %2$s (quantum: 1)', '部位：%1$s · 两种战甲 · 舱容 %2$s（量子：1）', '部位：%1$s · 両スーツ · ベイ %2$s（量子：1）', 'Части: %1$s · оба костюма · отсек %2$s (квант: 1)'),
    'class.nano': ('Fits: %1$s · nano suit · bay %2$s', '部位：%1$s · 纳米战甲 · 舱容 %2$s', '部位：%1$s · ナノスーツ · ベイ %2$s', 'Части: %1$s · нанокостюм · отсек %2$s'),
    'class.quantum': ('Fits: %1$s · quantum suit · bay 1', '部位：%1$s · 量子战甲 · 舱容 1', '部位：%1$s · 量子スーツ · ベイ 1', 'Части: %1$s · квантовый костюм · отсек 1'),
    'structural': ('Part of the piece: always at work, cannot be stowed', '结构件：一直工作，不能收起', '構造部品：常に働き、格納できない', 'Часть детали: работает всегда, убрать нельзя'),
    'drain': ('Power while at work: %s EU/t', '工作时耗电：%s EU/t', '稼働中の消費：%s EU/t', 'Расход при работе: %s EU/t'),
    'couplings': ('Couples with: %s', '可耦合：%s', '結合先：%s', 'Сопрягается: %s'),
    'visor': ('Shows its data on the visor of a suit helmet', '数据显示在战甲头盔的面罩上', 'データはスーツヘルメットのバイザーに出る', 'Выводит данные на визор шлема костюма'),
    'mk2': ('Mk.II: works one level higher, draws 20 % less', 'Mk.II：高一级工作，耗电减少 20%', 'Mk.II：1 段上で働き、消費電力 -20%', 'Mk.II: работает на уровень выше, расход ниже на 20 %'),
    'burst.single': ('Action: %1$s · %2$s EU · heat +%3$s · rests %4$s s', '行动：%1$s · %2$s EU · 热量 +%3$s · 冷却 %4$s 秒',
                     'アクション：%1$s · %2$s EU · 熱 +%3$s · 冷却 %4$s 秒', 'Действие: %1$s · %2$s EU · нагрев +%3$s · пауза %4$s с'),
    'burst.sustained': ('Action, on and off: %1$s · %2$s EU a second · heat +%3$s to start', '开关行动：%1$s · 每秒 %2$s EU · 启动热量 +%3$s',
                        '切替アクション：%1$s · 毎秒 %2$s EU · 開始時の熱 +%3$s', 'Действие вкл/выкл: %1$s · %2$s EU в секунду · нагрев при старте +%3$s'),
    'action.single': ('Action: %1$s · coherence %2$s · rests %3$s s', '行动：%1$s · 相干度 %2$s · 冷却 %3$s 秒',
                      'アクション：%1$s · コヒーレンス %2$s · 冷却 %3$s 秒', 'Действие: %1$s · когерентность %2$s · пауза %3$s с'),
    'action.sustained': ('Action, on and off: %1$s · coherence %2$s, then %3$s a second · rests %4$s s', '开关行动：%1$s · 相干度 %2$s，之后每秒 %3$s · 冷却 %4$s 秒',
                         '切替アクション：%1$s · コヒーレンス %2$s、以後毎秒 %3$s · 冷却 %4$s 秒', 'Действие вкл/выкл: %1$s · когерентность %2$s, затем %3$s в секунду · пауза %4$s с'),
})

# ---------------------------------------------------------------- figures
put('figure.mio_icif.', {
    'line': ('%1$s: %2$s', '%1$s：%2$s', '%1$s：%2$s', '%1$s: %2$s'),
    'unit.blocks': ('%s blocks', '%s 格', '%s ブロック', '%s бл.'),
    'unit.seconds': ('%s s', '%s 秒', '%s 秒', '%s с'),
    'unit.points': ('%s points', '%s 点', '%s 点', '%s ед.'),
    'unit.count': ('%s', '%s', '%s', '%s'),
    'unit.times': ('x%s', '×%s', '×%s', '×%s'),
    'unit.heat': ('+%s heat', '热量 +%s', '熱 +%s', '+%s тепла'),
    'unit.heat_second': ('+%s heat/s', '每秒热量 +%s', '毎秒 熱 +%s', '+%s тепла/с'),
    'unit.coherence': ('+%s', '+%s', '+%s', '+%s'),
    'unit.eu': ('%s EU', '%s EU', '%s EU', '%s EU'),
    'unit.eu_tick': ('%s EU/t', '%s EU/t', '%s EU/t', '%s EU/t'),
    'unit.eu_block': ('%s EU a block', '每格 %s EU', '1 ブロック %s EU', '%s EU за блок'),
    'unit.eu_point': ('%s EU a point', '每点 %s EU', '1 点 %s EU', '%s EU за единицу'),
    'unit.degrees_tick': ('%s° a tick', '每刻 %s°', '毎 tick %s°', '%s° за тик'),
    'unit.blocks_tick': ('%s blocks a tick', '每刻 %s 个方块', '毎 tick %s 個', '%s бл. за тик'),
    'unit.blocks_second': ('%s blocks/s', '每秒 %s 格', '毎秒 %s ブロック', '%s бл./с'),
    'unit.health_2s': ('%s every 2 s', '每 2 秒 %s', '2 秒ごとに %s', '%s каждые 2 с'),
    'unit.percent': ('%s%%', '%s%%', '%s%%', '%s%%'),
    'unit.percent_up': ('+%s%%', '+%s%%', '+%s%%', '+%s%%'),
    'unit.percent_down': ('-%s%%', '-%s%%', '-%s%%', '-%s%%'),
    'ore_radius': ('Scan radius', '扫描半径', '走査半径', 'Радиус скана'),
    'grid_reach': ('Reach', '读取距离', '読取距離', 'Дальность'),
    'esp_range': ('Range', '范围', '範囲', 'Дальность'),
    'predict_range': ('Range', '范围', '範囲', 'Дальность'),
    'dilation_time': ('Time Dilation', '时间扭曲', '時間歪曲', 'Искажение времени'),
    'threat_range': ('Creatures', '生物', '生物', 'Существа'),
    'blast_range': ('Blasts', '爆炸', '爆発', 'Взрывы'),
    'shield_points': ('Shield', '护盾', 'シールド', 'Щит'),
    'shield_eu': ('Refill', '回充', '回復', 'Восполнение'),
    'locks': ('Locks', '锁定数', 'ロック数', 'Захваты'),
    'lock_turn': ('Steering', '转向', '旋回', 'Доворот'),
    'lock_memory': ('Lock behind cover', '遮挡后保持', '遮蔽後の保持', 'Захват за укрытием'),
    'field_break_radius': ('Radius', '半径', '半径', 'Радиус'),
    'field_break_rate': ('Speed', '速度', '速度', 'Скорость'),
    'sprint': ('Sprint', '疾跑', '疾走', 'Бег'),
    'dash': ('Dash', '冲刺', 'ダッシュ', 'Рывок'),
    'fire_cut': ('Fire damage', '火焰伤害', '炎ダメージ', 'Урон от огня'),
    'lava_cut': ('Lava damage', '熔岩伤害', '溶岩ダメージ', 'Урон от лавы'),
    'heat_shed': ('Cooling', '散热', '放熱', 'Охлаждение'),
    'heat_vent': ('Vented by a hit', '命中排热', '命中時の排熱', 'Сброс при ударе'),
    'heat_room': ('Heat cap', '热量上限', '熱の上限', 'Предел нагрева'),
    'emp_radius': ('Pulse radius', '脉冲半径', 'パルス半径', 'Радиус импульса'),
    'emp_stun': ('Stun', '眩晕', '気絶', 'Оглушение'),
    'jam_range': ('Jams beyond', '干扰起点', '妨害の始点', 'Помехи дальше'),
    'camo_heat': ('Unseen', '隐身', '透明化', 'Невидимость'),
    'seen_sneaking': ('Noticed, sneaking', '潜行被发现距离', '発見距離（スニーク）', 'Заметность крадучись'),
    'seen_walking': ('Noticed, walking', '行走被发现距离', '発見距離（歩行）', 'Заметность на ходу'),
    'radiation_cut': ('Radiation', '辐射', '放射線', 'Радиация'),
    'swim': ('Swimming', '游泳', '水泳', 'Плавание'),
    'storage': ('Storage', '储能', '蓄電量', 'Запас'),
    'walk_eu': ('Walking', '步行发电', '歩行発電', 'Ходьба'),
    'tool_drive': ('Mining speed, electric tool', '带电工具挖掘速度', '電動工具の採掘速度', 'Скорость добычи электроинструментом'),
    'sun_eu': ('Daylight', '日光发电', '日光発電', 'Дневной свет'),
    'climb': ('Climbing', '攀爬', '登はん', 'Лазание'),
    'fall_cost': ('Fall protection cost', '摔落防护耗电', '落下防護の消費', 'Расход защиты от падения'),
    'rebound': ('Rebound jump', '反弹跳', '反発ジャンプ', 'Отскок'),
    'recon_range': ('Range', '范围', '範囲', 'Дальность'),
    'recon_time': ('Glow', '发光', '発光', 'Подсветка'),
    'mesh_cut': ('Damage left', '剩余伤害', '残りダメージ', 'Остаток урона'),
    'mesh_time': ('Hardened', '硬化时间', '硬化時間', 'Длительность'),
    'repair_wait': ('Starts after', '起效等待', '開始まで', 'Начало через'),
    'repair_heal': ('Healing', '治疗', '回復', 'Лечение'),
    'blink_range': ('Range', '距离', '距離', 'Дальность'),
    'blink_charges': ('Charges', '充能次数', 'チャージ', 'Заряды'),
    'phase_time': ('Out of phase', '相位偏移', '位相シフト', 'Вне фазы'),
    'coherence_room': ('Coherence', '相干度上限', 'コヒーレンス上限', 'Когерентность'),
    'coherence_gain': ('Regeneration', '恢复速度', '回復速度', 'Восстановление'),
    'volley_force': ('Volley damage', '齐射伤害', '斉射ダメージ', 'Урон залпа'),
    'compute_gain': ('Coherence regeneration', '相干度恢复', 'コヒーレンス回復', 'Восстановление когерентности'),
})

# ---------------------------------------------------------------- schemes, disciplines, states, reflexes, couplings
put('suit.mio_icif.', {
    'scheme.combat': ('Combat', '战斗', '戦闘', 'Бой'),
    'scheme.combat.desc': ('Weapons, protection and what watches your enemies run first.', '武器、防护和盯住敌人的单元优先运行。', '武器・防護・敵を見張るユニットを優先する。', 'Сначала работают оружие, защита и слежение за врагами.'),
    'scheme.mobility': ('Mobility', '机动', '機動', 'Ход'),
    'scheme.mobility.desc': ('Movement first: for travel, climbing and flight.', '位移优先：赶路、攀爬和飞行时用。', '移動を優先する。旅・登はん・飛行向け。', 'Сначала движение: дорога, лазание и полёт.'),
    'scheme.works': ('Works', '工程', '工事', 'Работа'),
    'scheme.works.desc': ('Mining, building and the grid: what finds, breaks and measures runs first.', '挖矿、建造和电网：找矿、破坏和测量的单元优先运行。', '採掘・建築・電網。探す・砕く・測るユニットを優先する。', 'Добыча, стройка и сеть: сначала то, что ищет, ломает и измеряет.'),
    'scheme.stealth': ('Stealth', '潜行', '隠密', 'Скрытно'),
    'scheme.stealth.desc': ('Not to be found: camouflage, jamming and scouting run first.', '不被发现：迷彩、干扰和侦察优先运行。', '見つからないこと。迷彩・妨害・偵察を優先する。', 'Не попадаться: сначала маскировка, помехи и разведка.'),
    'discipline.vector': ('Vector', '动势', '動勢', 'Вектор'),
    'discipline.vector.desc': ('Movement: myofiber, soles, phase jump.', '位移：肌纤维、足底、量子跃迁。', '移動：筋繊維・ソール・位相跳躍。', 'Движение: миофибра, подошвы, фазовый скачок.'),
    'discipline.bastion': ('Bastion', '壁垒', '防壁', 'Бастион'),
    'discipline.bastion.desc': ('Not to be hurt: deflector, mesh, heat, seal, repair.', '不受伤：偏转器、装甲网、热调节、密封、修复。', '傷つかない：偏向器・メッシュ・熱制御・シール・修復。', 'Защита: дефлектор, сетка, тепло, герметизация, ремонт.'),
    'discipline.insight': ('Insight', '洞察', '洞察', 'Обзор'),
    'discipline.insight.desc': ('To see and to hit: scanner, predictor, fire control, threat sensor.', '看见并命中：扫描仪、预测器、火控、威胁传感器。', '見て当てる：スキャナー・予測器・火器管制・脅威センサー。', 'Видеть и попадать: сканер, предиктор, управление огнём, датчик угроз.'),
    'discipline.veil': ('Veil', '潜影', '潜影', 'Покров'),
    'discipline.veil.desc': ('Not to be seen or touched: camouflage, phase shift, electronic warfare, recon cloud.', '不被看见，也碰不到：光学迷彩、相位偏移、电子战、侦察云。', '見られず、触れられない：光学迷彩・位相シフト・電子戦・偵察雲。', 'Не быть увиденным и тронутым: маскировка, фазовый сдвиг, РЭБ, облако разведки.'),
    'discipline.link': ('Link', '协同', '連携', 'Связь'),
    'discipline.link.desc': ('Command and compute: relay, compute core, coherence capacitor.', '指挥与算力：中继器、演算核心、相干电容器。', '指揮と演算：中継器・演算コア・キャパシタ。', 'Управление и расчёт: ретранслятор, ядро, конденсатор.'),
    'discipline.works': ('Works', '工程', '工事', 'Работы'),
    'discipline.works.desc': ('Ore, grid, map, deconstruction and the suit\'s own power.', '矿物、电网、地图、解体与战甲自身供能。', '鉱石・電網・地図・解体・スーツの発電。', 'Руда, сеть, карта, разлом и питание костюма.'),
    'state.running': ('Running', '运行中', '稼働中', 'Работает'),
    'state.standby': ('Standby', '待命', '待機', 'Ожидание'),
    'state.standby.help': ('Nothing to work on right now. It draws no power.', '此刻没有工作对象，不耗电。', '今は仕事がない。電力は使わない。', 'Сейчас нечего делать. Энергия не тратится.'),
    'state.deploying': ('Unfolding', '展开中', '展開中', 'Раскрывается'),
    'state.stowed': ('Stowed', '已收起', '格納中', 'Убран'),
    'state.shed': ('Saving power', '低电停机', '節電停止', 'Экономия'),
    'state.shed.help': ('The suit is low on energy. It starts again at 15 % charge.', '战甲电量低。充到 15% 后恢复。', 'スーツの電力が少ない。15% まで充電すると再開する。', 'Мало энергии. Включится снова при заряде 15 %.'),
    'state.no_power': ('No power', '没电', '電力なし', 'Нет энергии'),
    'state.no_power.help': ('The piece is empty. Charge the suit.', '这件甲片没电了，给战甲充电。', 'この部位は空。スーツを充電する。', 'Деталь разряжена. Зарядите костюм.'),
    'state.no_visor': ('No visor', '缺面罩', 'バイザーなし', 'Нет визора'),
    'state.no_visor.help': ('It shows its data on the visor. Wear a nano or quantum helmet.', '数据要显示在面罩上，请戴纳米或量子头盔。', 'データはバイザーに出る。ナノか量子のヘルメットをかぶる。', 'Данные выводятся на визор. Наденьте нано- или квантовый шлем.'),
    'state.disabled': ('Off on this server', '服务器已禁用', 'サーバーで無効', 'Отключён сервером'),
    'state.disabled.help': ('The server config switches this unit off.', '服务器配置关闭了这个单元。', 'サーバー設定で無効になっている。', 'Модуль выключен в настройках сервера.'),
    'state.absent': ('Not worn', '未穿戴', '未装着', 'Не надет'),
    'reflex.power': ('Save power', '低电自保', '節電', 'Экономия'),
    'reflex.power.desc': ('Below 10 % charge the sensors, links and work units stop until 15 %. Movement and protection go on.', '电量低于 10% 时先停传感、协同与工程单元，回到 15% 恢复。位移和防护不停。', '電力 10% 未満でセンサー・連携・工事を止め、15% で再開する。移動と防護は続く。', 'Ниже 10 % заряда датчики, связь и рабочие модули останавливаются до 15 %. Движение и защита работают.'),
    'reflex.power.said': ('Sensors and work units stopped to save power', '已停下传感与工程单元以保电', 'センサーと工事ユニットを止めて節電中', 'Датчики и рабочие модули остановлены ради экономии'),
    'reflex.mesh': ('Harden mesh', '受击织网', '自動硬化', 'Жёсткая сетка'),
    'reflex.mesh.desc': ('A heavy hit that takes you below half health hardens the mesh. Normal heat and EU.', '重击使生命低于一半时自动硬化网甲。照常升温、耗电。', '重い一撃で体力が半分を切るとメッシュを硬化する。熱と EU は通常どおり。', 'Тяжёлый удар ниже половины здоровья включает сетку. Обычные нагрев и EU.'),
    'reflex.mesh.said': ('Armor mesh hardened', '动能装甲网已硬化', 'メッシュを硬化した', 'Бронесетка затвердела'),
    'reflex.phase': ('Phase out', '致命偏移', '致命回避', 'Уход в фазу'),
    'reflex.phase.desc': ('A hit that would kill you goes through a phase shift instead. Needs a rested modulator and enough coherence.', '会致死的一击改由相位偏移躲过。需要调制器冷却完毕且相干度足够。', '致死の一撃を位相シフトで避ける。変調器の冷却とコヒーレンスが必要。', 'Смертельный удар уходит в фазовый сдвиг. Нужны готовый модулятор и запас когерентности.'),
    'reflex.phase.said': ('A deadly hit went through you', '致命一击已从你身上穿过', '致命の一撃がすり抜けた', 'Смертельный удар прошёл сквозь вас'),
    'reflex.cool': ('Cool in time', '迷彩止热', '過熱防止', 'Против перегрева'),
    'reflex.cool.desc': ('Ends the optical camouflage just before it overheats the suit.', '光学迷彩快让战甲过热时自动结束。', 'スーツが過熱する直前に光学迷彩を切る。', 'Выключает маскировку перед самым перегревом.'),
    'reflex.cool.said': ('Camouflage ended before an overheat', '为免过热，迷彩已结束', '過熱を避けて迷彩を解除した', 'Маскировка снята, чтобы не перегреться'),
    'reflex.field': ('Raise field', '力场拦截', '力場迎撃', 'Поле-перехват'),
    'reflex.field.desc': ('Three or more hostile shots within 8 blocks raise the force field; it falls when no more come. It pushes hostile creatures away.', '8 格内有三发以上敌方投射物飞来时张开力场，不再有来袭时收起。力场会推开敌对生物。', '8 ブロック内に敵弾が 3 発以上来ると力場を張り、来なくなると収める。敵対生物を押しのける。', 'Три и более вражеских снаряда в 8 блоках поднимают поле; когда они кончаются, оно гаснет. Оно отталкивает врагов.'),
    'reflex.field.said': ('Force field raised against incoming shots', '力场已展开，拦截来袭弹体', '飛来する弾に力場を展開した', 'Поле поднято против снарядов'),
    'reflex.feed': ('Feed the hand', '握持供电', '手元に給電', 'Питать руку'),
    'reflex.feed.desc': ('Charges the electric tool or weapon you hold from the suit, of any mod, as long as the suit has more than 30 %. Nano 2,000 EU/t, quantum 8,000 EU/t. An item with charging priority "off" gets nothing.', '战甲电量高于 30% 时，给手持的电动工具或武器充电，其他模组的也可以。纳米每刻 2,000 EU，量子每刻 8,000 EU。充电优先级设为“关闭”的物品不充。', 'スーツの電力が 30% を超える間、手に持った電動の工具や武器を充電する。他 MOD の物も対象。ナノは毎 tick 2,000 EU、量子は 8,000 EU。充電優先度が「オフ」の物は対象外。', 'Заряжает от костюма электроинструмент или оружие в руке, из любого мода, пока в костюме больше 30 %. Нано: 2 000 EU/т, квант: 8 000 EU/т. Предмет с приоритетом «выкл.» не заряжается.'),
    'reflex.feed.said': ('Your hand is powered by the suit', '手持装备改由战甲供电', '手元をスーツが給電している', 'Предмет в руке питается от костюма'),
    'reflex.scheme': ('Follow me', '自动换方案', '自動切替', 'Следовать за мной'),
    'reflex.scheme.desc': ('Switches the scheme by what you do, after 3 s of it; for a fight at once. It leaves your own choice alone for 30 s.', '按你正在做的事切换方案，持续 3 秒才换，交战时立刻换。你手动选过之后，30 秒内不会自动更换。', 'していることに合わせて 3 秒後に編成を替える。戦闘ならすぐ替える。自分で選んだ後は 30 秒間替えない。', 'Меняет схему по вашим действиям через 3 с, в бою сразу. Ваш выбор не трогает 30 с.'),
    'reflex.scheme.said': ('Scheme changed to fit', '已按当前活动切换方案', '編成を合わせて切り替えた', 'Схема сменена по обстановке'),
    'signal.target': ('Target', '目标', '目標', 'Цель'),
    'signal.threat': ('Threat', '威胁', '脅威', 'Угроза'),
    'signal.terrain': ('Terrain', '地形', '地形', 'Местность'),
    'signal.shock': ('Shock', '冲击', '衝撃', 'Удар'),
    'signal.phase': ('Phase', '相位', '位相', 'Фаза'),
    'signal.heat': ('Heat', '热', '熱', 'Тепло'),
    'coupling.predictive_guidance': ('Predictive Guidance', '预测诱导', '予測誘導', 'Предиктивное наведение'),
    'coupling.predictive_guidance.desc': ('Guided shots fly to where the target will be. They turn 4 degrees more per tick and lock 2 more creatures.', '诱导弹飞向目标将要到达的位置，每刻多转 4 度，多锁定 2 个生物。', '誘導弾が目標の行き先へ飛ぶ。毎 tick の旋回 +4 度、ロック +2。', 'Снаряды летят туда, где цель окажется: +4 градуса за тик и +2 захвата.'),
    'coupling.threat_sight': ('Threat Sight', '威胁透视', '脅威透視', 'Видение угроз'),
    'coupling.threat_sight.desc': ('Creatures that hunt you glow red through walls, with a ring that counts down to their attack.', '追猎你的生物透过墙壁发红光，圆环倒数其攻击到达的时间。', 'あなたを狙う生物が壁越しに赤く光り、攻撃までの秒読みが輪で出る。', 'Охотящиеся за вами светятся красным сквозь стены, кольцо отсчитывает время до удара.'),
    'coupling.blast_forecast': ('Blast Forecast', '爆心预报', '爆心予報', 'Прогноз взрыва'),
    'coupling.blast_forecast.desc': ('A coming blast shows its radius as a sphere, and an arrow points the way out.', '即将发生的爆炸以球体显示半径，箭头指出撤离方向。', '起こる爆発の半径を球で示し、矢印が逃げ道を指す。', 'Радиус взрыва показан сферой, стрелка ведёт наружу.'),
    'coupling.ore_holo': ('Ore Hologram', '地脉全息', '地脈ホロ', 'Голограмма жил'),
    'coupling.ore_holo.desc': ('Scanned ores appear in the holomap and the tactical map.', '扫描到的矿石显示在全息地图与战术地图中。', '見つけた鉱石がホロマップと戦術マップに出る。', 'Найденная руда видна на голокарте и тактической карте.'),
    'coupling.fleet_datalink': ('Fleet Datalink', '舰队数据链', '艦隊データリンク', 'Линия данных флота'),
    'coupling.fleet_datalink.desc': ('What your Wingmen see appears on your HUD, and they attack the creature in your sights first.', '僚机看到的敌人显示在你的 HUD 上，它们优先攻击你瞄准的生物。', '僚機が見た敵が HUD に出る。僚機はあなたが狙う生物を先に攻撃する。', 'Врагов, которых видят ведомые, показывает ваш HUD; первой они бьют цель в вашем прицеле.'),
    'coupling.resonant_deflection': ('Resonant Deflection', '共振偏转', '共鳴偏向', 'Резонансное отклонение'),
    'coupling.resonant_deflection.desc': ('Part of the damage that the shield stops charges a resonance. When it is full it bursts at the hostile creatures around you.', '护盾挡下的一部分伤害蓄积成共振，蓄满时向周围的敌对生物爆发。', 'シールドが止めたダメージの一部が共振になる。満ちると周囲の敵対生物へ弾ける。', 'Часть остановленного щитом урона копит резонанс; полный, он бьёт по врагам вокруг.'),
    'coupling.phase_counter': ('Phase Counter', '相位反击', '位相反撃', 'Фазовый контрудар'),
    'coupling.phase_counter.desc': ('Damage that passed through you during a phase shift returns as a shock wave when it ends.', '相位偏移期间穿过你的伤害在结束时化为冲击波放出。', '位相シフト中にすり抜けたダメージが、終わる時に衝撃波になる。', 'Урон, прошедший сквозь вас в фазовом сдвиге, в конце возвращается ударной волной.'),
    'coupling.afterimage_decoy': ('Afterimage Decoy', '残像诱饵', '残像欺瞞', 'Приманка-послеобраз'),
    'coupling.afterimage_decoy.desc': ('A blink leaves a decoy. The creatures that hunted you walk to it for 2 s.', '跃迁在出发点留下诱饵，追猎你的生物会在 2 秒内走向它。', '転移の始点に囮が残り、狙っていた生物が 2 秒間そこへ向かう。', 'Скачок оставляет приманку: 2 с преследователи идут к ней.'),
    'coupling.momentum': ('Stored Momentum', '动量蓄积', '運動量蓄積', 'Запас импульса'),
    'coupling.momentum.desc': ('When the mesh has absorbed 8 damage, the next dash makes no heat and goes 2 blocks farther.', '装甲网吸收 8 点伤害后，下一次冲刺不升温，并多出 2 格。', 'メッシュが 8 ダメージを吸うと、次のダッシュは熱を出さず 2 ブロック伸びる。', 'Когда сетка поглотит 8 урона, следующий рывок не греет и длиннее на 2 блока.'),
    'coupling.momentum.ready': ('The next dash is free of heat', '下一次冲刺不升温', '次のダッシュは熱を出さない', 'Следующий рывок без нагрева'),
    'coupling.momentum.said': ('Dash %s blocks farther, no heat', '冲刺多 %s 格，不升温', 'ダッシュ +%s ブロック、熱なし', 'Рывок длиннее на %s бл., без нагрева'),
    'coupling.landing_recovery': ('Landing Recovery', '落地回收', '着地回生', 'Рекуперация'),
    'coupling.landing_recovery.desc': ('Part of what the boots spend on a landing comes back: 200 EU for each block of the fall, never more than they spent.', '靴子缓冲落地花的电会回来一部分：每下落一格 200 EU，不超过花掉的量。', '着地でブーツが使った電力の一部が戻る。落下 1 ブロックにつき 200 EU、使った分まで。', 'Часть энергии, потраченной ботинками на приземление, возвращается: 200 EU за блок, не больше потраченного.'),
    'coupling.landing_recovery.said': ('+%s EU from the landing', '落地回收 +%s EU', '着地で +%s EU', '+%s EU от приземления'),
    'coupling.cold_radiation': ('Cold Radiation', '冷辐射', '冷放射', 'Холодное излучение'),
    'coupling.cold_radiation.desc': ('The optical camouflage heats the suit 30 % less.', '光学迷彩的升温减少 30%。', '光学迷彩の発熱が 30% 減る。', 'Маскировка греет костюм на 30 % меньше.'),
    'coupling.noise_print': ('Noise Print', '噪声指纹', 'ノイズ指紋', 'Шумовой отпечаток'),
    'coupling.noise_print.desc': ('The EMP also hits creatures that the recon cloud showed, up to 1.5 times its radius.', '侦察云照出的生物，在 1.5 倍半径内也会被 EMP 命中。', '偵察雲が映した生物には、EMP が半径の 1.5 倍まで届く。', 'ЭМИ достаёт до отмеченных облаком разведки существ в 1,5 радиуса.'),
    'coupling.noise_print.said': ('The pulse reached %s more', '脉冲多命中 %s 个', 'パルスがさらに %s 体へ届いた', 'Импульс достал ещё %s'),
    'coupling.ambush': ('Ambush', '伏击', '奇襲', 'Засада'),
    'coupling.ambush.desc': ('The first blow out of the camouflage does 40 % more damage to a creature that is not after you.', '迷彩中对没有盯着你的生物，第一击伤害 +40%。', '迷彩からの最初の一撃は、あなたを狙っていない生物に +40% のダメージ。', 'Первый удар из маскировки наносит +40 % тем, кто не охотится за вами.'),
    'coupling.ambush.said': ('Ambush: +%s%% damage', '伏击：伤害 +%s%%', '奇襲：ダメージ +%s%%', 'Засада: +%s%% урона'),
    'denied.busy': ('The units are still unfolding', '单元还在展开', 'ユニットがまだ展開中', 'Модули ещё раскрываются'),
    'denied.no_suit': ('No nano or quantum piece worn', '没有穿纳米或量子甲片', 'ナノか量子の部位を着ていない', 'Нет нано- или квантовых деталей'),
    'totality': ('Totality', '食甚', '皆既', 'Полное затмение'),
    'totality.said': ('%1$s s without cost, then %2$s s decoherent', '%1$s 秒内行动不耗相干度，之后退相干 %2$s 秒', '%1$s 秒間は消費なし、その後 %2$s 秒デコヒーレンス', '%1$s с без расхода, затем %2$s с декогеренции'),
    'migrated': ('Your suit was moved to the new unit system. Nothing was lost: %s spare units came back to you.', '战甲已换到新的单元体系。没有丢失任何东西，退还多余单元 %s 个。', 'スーツを新しいユニット方式へ移した。失われた物はない。余ったユニット %s 個を返却した。', 'Костюм переведён на новую систему модулей. Ничего не потеряно, возвращено лишних модулей: %s.'),
})

# ---------------------------------------------------------------- HUD
put('hud.mio_icif.', {
    'gauge.critical': ('Critical', '临界', '臨界', 'Критично'),
    'gauge.totality': ('Totality', '食甚', '皆既', 'Затмение'),
    'skill.well': ('Gravity Well', '引力井', '重力井戸', 'Гравиколодец'),
    'deny.power': ('NO POWER', '电量不足', '電力不足', 'НЕТ ЭНЕРГИИ'),
    'deny.overdraft': ('AGAIN: OVERDRAW', '再按一次强行执行', 'もう一度で強行', 'ЕЩЁ РАЗ — СИЛОЙ'),
    'deny.hot': ('TOO HOT', '热量过高', '熱すぎる', 'СЛИШКОМ ГОРЯЧО'),
})

# ---------------------------------------------------------------- the console and the station
put('gui.mio_icif.', {
    'equipment_console.tab.suit': ('Suit', '战甲', 'スーツ', 'Броня'),
    'equipment_console.tab.armory': ('Armory', '武装库', '武装庫', 'Ангар'),
    'equipment_console.title': ('Console', '奇点管理面板', '奇点管理パネル', 'Пульт'),
    'equipment_console.tab.suit.tip': ('Schemes, running units, focus, action keys and reflexes', '方案、运行的单元、主频、行动键与反射', '編成・稼働ユニット・主周波・アクションキー・反射', 'Схемы, модули, фокус, клавиши действий и рефлексы'),
    'equipment_console.to_suit': ('Units: see the Suit page', '单元与方案：战甲页', 'ユニットと編成：スーツページ', 'Модули: вкладка «Броня»'),
    'suit_page.empty': ('Wear a nano or quantum piece to set up its units and schemes.', '穿上纳米或量子甲片后，在这里安排单元与方案。', 'ナノか量子の部位を着ると、ここでユニットと編成を決められる。', 'Наденьте нано- или квантовую деталь, чтобы настроить модули и схемы.'),
    'suit_page.arrange': ('Arrange', '整理', '整理', 'Уложить'),
    'suit_page.arrange.tip': ('Lets the suit choose again what runs in this scheme.', '让战甲重新选择这套方案运行哪些单元。', 'この編成で動かすユニットをスーツに選び直させる。', 'Костюм заново выберет, что работает в этой схеме.'),
    'suit_page.no_piece': ('No suit piece', '没有甲片', '部位なし', 'Нет детали'),
    'suit_page.focus': ('Focus', '主频', '主周波', 'Фокус'),
    'suit_page.second': ('Second', '第二主频', '第 2', 'Второй'),
    'suit_page.second.locked': ('no Compute Core', '需要演算核心', '演算コアが必要', 'нужно ядро'),
    'suit_page.focus.tip': ('In focus, every unit of a discipline works one level higher.', '主频学科的单元全部高一级工作。', '主周波の分野はすべて 1 段上で働く。', 'В фокусе все модули дисциплины работают на уровень выше.'),
    'suit_page.key.tip': ('Click: next action. (auto) follows the scheme.', '点击换下一个行动。（自动）按方案选。', 'クリックで次のアクション。（自動）は編成に従う。', 'Щелчок: следующее действие. (авто) — по схеме.'),
    'suit_page.reflexes': ('What it does by itself', '战甲自己处理', 'スーツの自動動作', 'Что костюм делает сам'),
    'suit_page.runs': ('Runs: %s', '运行：%s', '稼働：%s', 'Работают: %s'),
    'suit_page.custom': ('Arranged by you', '由你安排', '自分で編成', 'Настроено вами'),
    'suit_page.too_big': ('Too big for this bay', '舱容不够', 'ベイに入らない', 'Не помещается в отсек'),
    'suit_page.stow': ('Click to stow', '点击收起', 'クリックで格納', 'Щелчок: убрать'),
    'suit_page.start': ('Click to start', '点击运行', 'クリックで稼働', 'Щелчок: запустить'),
    'suit_page.start_for': ('Click to start. Stows: %s', '点击运行，会收起：%s', 'クリックで稼働。格納される：%s', 'Щелчок: запустить. Уберёт: %s'),
    'fit.title': ('Fitting', '装配', '装着', 'Установка'),
    'fit.empty': ('Put a nano or quantum piece in.', '放入纳米或量子甲片。', 'ナノか量子の部位を入れる。', 'Вставьте нано- или квантовую деталь.'),
    'fit.bay': ('Bay %s / %s', '舱容 %s / %s', 'ベイ %s / %s', 'Отсек %s / %s'),
    'fit.running': ('Running %s of %s', '运行 %s / %s', '稼働 %s / %s', 'Работают %s из %s'),
    'fit.drain': ('At work: %s EU/t', '满载 %s EU/t', '全稼働 %s EU/t', 'В работе: %s EU/t'),
    'fit.couplings': ('Coupled: %s', '耦合：%s', '結合：%s', 'Сопряжено: %s'),
    'fit.hint': ('Point at a unit to compare it. A piece holds every unit; the bay limits what runs.', '指向单元查看对比。甲片能装下所有单元，舱容只限制同时运行多少。', 'ユニットを指すと比較する。部位は全ユニットを持てる。ベイは同時稼働を制限する。', 'Наведите на модуль для сравнения. Деталь вмещает все модули; отсек ограничивает работающие.'),
    'fit.bay_change': ('Bay %s → %s / %s', '舱容 %s → %s / %s', 'ベイ %s → %s / %s', 'Отсек %s → %s / %s'),
    'fit.couplings_new': ('Will couple: %s', '新耦合：%s', '新しい結合：%s', 'Новое сопряжение: %s'),
    'fit.stows': ('Stows: %s', '会收起：%s', '格納される：%s', 'Уберёт: %s'),
    'fit.stays_stowed': ('It stays stowed: the bay is full.', '舱容已满，装上后先收起。', 'ベイが満杯なので格納されたままになる。', 'Останется убранным: отсек полон.'),
    'fit.runs': ('Running', '运行', '稼働', 'Работает'),
    'fit.stowed': ('Stowed', '收起', '格納', 'Убран'),
    'fit.no.not_a_suit_piece': ('That is no suit piece.', '这不是战甲甲片。', 'スーツの部位ではない。', 'Это не деталь костюма.'),
    'fit.no.wrong_slot': ('Goes into: %s', '只能装入：%s', '装着部位：%s', 'Ставится в: %s'),
    'fit.no.already_installed': ('Already in this piece.', '这件甲片已经装了。', 'この部位に装着済み。', 'Уже установлен в этой детали.'),
    'fit.no.wrong_class': ('Not for this kind of suit.', '不适用这种战甲。', 'この種類のスーツには合わない。', 'Не подходит этому виду костюма.'),
    'equipment_console.burst_core': ('Core action', '核心行动', 'コアアクション', 'Действие ядра'),
    'station.no_units': ('No unit installed. Put a unit into the lower slot.', '还没有单元。把单元放进下方槽位。', 'ユニットなし。下のスロットに入れる。', 'Модулей нет. Вставьте модуль в нижний слот.'),
    'station.no_units_nano': ('No unit installed. Put a unit or a lattice densifier into the lower slot.', '还没有单元。把单元或晶格致密剂放进下方槽位。', 'ユニットなし。ユニットか格子高密度化剤を下のスロットに入れる。', 'Модулей нет. Вставьте модуль или уплотнитель решётки в нижний слот.'),
})
put('gui.mio_icif.wingman.module.', {
    'smart_guidance': ('aim time −30%, ranged damage +15%', '瞄准时间 −30%，远程伤害 +15%', '照準時間 −30%、遠距離ダメージ +15%', 'время прицеливания −30%, урон дальним боем +15%'),
    'threat_sensor': ('spots mobs hunting you from ×1.5 as far, blast damage ×0.6', '发现追你的怪的范围 ×1.5，爆炸伤害 ×0.6', 'あなたを狙うモブを ×1.5 の距離で見つける、爆発ダメージ ×0.6', 'видит охотящихся за вами в ×1.5 дальше, урон от взрывов ×0.6'),
    'thermoregulator': ('fire damage ×0.4, time between shots −15%', '火焰伤害 ×0.4，射击间隔 −15%', '火炎ダメージ ×0.4、射撃間隔 −15%', 'урон от огня ×0.4, интервал между выстрелами −15%'),
    'emp_emitter': ('staggers last ×1.25, spoils bow draws near it every 3 s', '硬直时间 ×1.25，每 3 秒打断附近怪物拉弓', 'よろめき時間 ×1.25、3 秒ごとに近くの弓引きを妨害', 'оглушение ×1.25, каждые 3 с срывает натяжение луков рядом'),
    'optical_camo': ('draws no aggro; mobs it hits do not turn on it; 15% of attacks miss it', '不吸引仇恨，被打的怪也不转向它；15% 的攻击打不中它', 'ヘイトを集めず、殴ったモブも振り向かない。攻撃の 15% が外れる', 'не привлекает агрессию, цели на него не переключаются; 15% атак промахиваются'),
    'toxin_filter': ('immune to poison and wither, never drowns', '免疫中毒和凋零，不会溺水', '毒と衰弱を受けず、溺れない', 'иммунитет к яду и иссушению, не тонет'),
    'micro_capacitor': ('takes +25% reserve along; charges it 200 EU/s in combat and under open sky', '出动时带的储备 +25%；战斗中每秒充 200 EU，露天时也充电', '出撃時の予備 +25%。戦闘中に毎秒 200 EU、屋外でも充電', 'берёт +25% резерва; заряжает его на 200 EU/s в бою и под открытым небом'),
    'shock_gel': ('knockback resistance +50%, walks 25% faster', '击退抗性 +50%，步行速度 +25%', 'ノックバック耐性 +50%、歩行速度 +25%', 'сопротивление отбрасыванию +50%, ходит на 25% быстрее'),
})
put('core.mio_icif.', {
    'graviton.desc': ('Gravity anchor: no fall damage, no knockback and no blast push. Armour +1. Below 20 % health it repairs you: 1 health per tick for 5,000 EU. Core action: a gravity well that draws hostile creatures, items and experience to the point you look at. Bastion units work one level higher.',
                      '重力锚：免疫摔落伤害，不受击退与爆炸冲击。护甲 +1。生命低于 20% 时修复你：每刻回复 1 点，消耗 5,000 EU。核心行动：在视线所指处张开引力井，把敌对生物、掉落物和经验拉向中心。壁垒学科的单元高一级工作。',
                      '重力アンカー：落下ダメージなし、ノックバックと爆風の押し出しなし。防御力 +1。体力 20% 未満で修復：1 tick ごとに 1 回復、5,000 EU。コアアクション：見ている地点に重力井戸を開き、敵対生物・アイテム・経験値を引き寄せる。防壁のユニットは 1 段上で働く。',
                      'Гравитационный якорь: нет урона от падения, отбрасывания и толчка взрывов. Броня +1. Ниже 20 % здоровья лечит: 1 единица за тик, 5 000 EU. Действие ядра: гравиколодец в точке взгляда стягивает врагов, предметы и опыт. Модули дисциплины «Бастион» работают на уровень выше.'),
    'propulsion.desc': ('Twin boosters and a reactor: +90,000,000 EU, no flight ceiling, thrust +15 %, sharper maneuver vectoring, armour +1, knockback resistance +0.5, repair 2.0 health/s (30,000 EU/s). Core action: arc discharge. Vector units work one level higher.',
                        '双推进器与反应堆：+90,000,000 EU，无飞行高度上限，推力 +15%，特殊机动矢量加速增强，护甲 +1，击退抗性 +0.5，修复 2.0 生命/秒（30,000 EU/秒）。核心行动：电弧放电。动势学科的单元高一级工作。',
                        'ツインブースターとリアクター：+90,000,000 EU、飛行高度上限なし、推力 +15%、特殊機動のベクトル加速強化、防御力 +1、ノックバック耐性 +0.5、修復 2.0 体力/秒（30,000 EU/秒）。コアアクション：アーク放電。動勢のユニットは 1 段上で働く。',
                        'Два ускорителя и реактор: +90 000 000 EU, нет предела высоты, тяга +15 %, точнее манёвры, броня +1, сопротивление отбрасыванию +0,5, лечение 2,0 здоровья/с (30 000 EU/s). Действие ядра: дуговой разряд. Модули дисциплины «Вектор» работают на уровень выше.'),
})

# ---------------------------------------------------------------- server options
P = 'mio_icif.configuration.'
put(P + 'core.', {
    'section.well': ('Gravity well', '引力井', '重力井戸', 'Гравиколодец'),
    'section.well.tooltip': ('Core action of the Graviton Bulwark core.', '重力子壁垒核心的核心行动。', 'グラビトン・バルワークのコアアクション。', 'Действие ядра «Гравитонный щит».'),
    'well_players': ('The well draws players', '引力井拉动玩家', 'プレイヤーも引き寄せる', 'Колодец тянет игроков'),
    'well_players.tooltip': ('The gravity well also draws other players (only where PvP is on).', '引力井也会拉动其他玩家（仅在开启 PvP 时）。', '他のプレイヤーも引き寄せる（PvP が有効な場合のみ）。', 'Колодец тянет и других игроков (только при включённом PvP).'),
    'well_radius': ('Well radius', '引力井半径', '半径', 'Радиус колодца'),
    'well_radius.tooltip': ('Radius in blocks.', '半径（格）。', '半径（ブロック）。', 'Радиус в блоках.'),
    'well_ticks': ('Well time', '引力井时长', '持続時間', 'Время колодца'),
    'well_ticks.tooltip': ('Time it stays open, in ticks (20 ticks = 1 s).', '持续时间（刻，20 刻 = 1 秒）。', '開いている時間（tick、20 tick = 1 秒）。', 'Сколько открыт, в тиках (20 тиков = 1 с).'),
    'well_eu': ('EU per well', '每次引力井 EU', '1 回の EU', 'EU за колодец'),
    'well_eu.tooltip': ('Taken from the suit energy pool.', '从套装能量池中扣除。', 'スーツのエネルギープールから支払う。', 'Из запаса энергии костюма.'),
    'well_cooldown': ('Well cooldown', '引力井冷却', 'クールダウン', 'Перезарядка колодца'),
    'well_cooldown.tooltip': ('Cooldown in ticks (20 ticks = 1 s).', '冷却时间（刻，20 刻 = 1 秒）。', 'クールダウン（tick、20 tick = 1 秒）。', 'Перезарядка в тиках (20 тиков = 1 с).'),
})
for c in ('momentum', 'landing_recovery', 'cold_radiation', 'noise_print', 'ambush'):
    KEYS[P + 'quantum.synergy.' + c] = dict(KEYS['suit.mio_icif.coupling.' + c])
put(P + 'quantum.', {
    'section.synergies': ('Coupling switches', '耦合开关', '結合スイッチ', 'Переключатели сопряжений'),
    'section.synergies.tooltip': ('A coupling that is off does nothing.', '关闭的耦合不起作用。', '無効な結合は働かない。', 'Выключенное сопряжение не действует.'),
    'section.synergy_tuning': ('Coupling and combo numbers', '耦合与连携数值', '結合とコンボの数値', 'Числа сопряжений и цепочек'),
    'pvp.synergy': ('Coupling bursts hit players', '耦合冲击命中玩家', '結合の衝撃がプレイヤーに当たる', 'Импульсы сопряжений задевают игроков'),
})
put(P + 'nano.', {
    'section.core.tooltip': ('Heat, and the EU of the actions.', '热量，以及行动消耗的 EU。', '熱と、アクションの EU。', 'Нагрев и EU за действия.'),
    'eu_per_reserve': ('EU per energy point', '每点能量价的 EU', 'エネルギー 1 点の EU', 'EU за пункт цены'),
    'eu_per_reserve.tooltip': ('An action costs its energy points times this, from the suit energy pool.', '行动的 EU 花费 = 能量点 × 此值，从战甲能量池支付。', 'アクションの EU = エネルギー点 × この値。スーツのプールから支払う。', 'Цена действия = пункты × это число, из запаса костюма.'),
    'heat_dissipation.tooltip': ('More with the thermal control system.', '装有热调节系统时更快。', '熱制御システムで速くなる。', 'Больше с системой терморегуляции.'),
    'capacitor': ('Micro-energy lattice storage (EU)', '微能晶格储能（EU）', 'マイクロエネルギー格子の蓄電（EU）', 'Запас энергорешётки (EU)'),
    'capacitor.tooltip': ('EU storage that the lattice adds to its piece.', '微能晶格为所在甲片增加的储能。', '格子がその部位に足す蓄電量。', 'Сколько EU решётка добавляет своей детали.'),
    'jammer_range': ('Jamming range', '干扰距离', '妨害距離', 'Дальность помех'),
    'jammer_range.tooltip': ('Hostile creatures beyond it lose track of the wearer (closer at the higher levels).', '超出该距离的敌对生物失去踪迹（等级越高越近）。', 'これより遠い敵対生物は見失う（レベルが上がると近くなる）。', 'Враги дальше этого теряют носителя (на высоких уровнях ближе).'),
    'recon_range.tooltip': ('Blocks (more at the higher levels).', '格（等级越高越远）。', 'ブロック（レベルが上がると広い）。', 'Блоки (больше на высоких уровнях).'),
    'mesh_reduction.tooltip': ('Share of the remaining damage (more at the higher levels); total absorption at most 95 %.', '剩余伤害的比例（等级越高越多）；总吸收上限 95%。', '残りダメージの割合（レベルが上がると増える）。合計 95% まで。', 'Доля оставшегося урона (больше на высоких уровнях); всего не более 95 %.'),
    'swim': ('Swim bonus of the seal', '环境密封游泳加成', '環境シールの水泳ボーナス', 'Бонус плавания герметизации'),
    'swim.tooltip': ('0.3 = +30 % (more at the higher levels).', '0.3 = +30%（等级越高越多）。', '0.3 = +30%（レベルが上がると増える）。', '0,3 = +30 % (больше на высоких уровнях).'),
    'solar': ('Micro-energy lattice EU/t in daylight', '微能晶格日光 EU/t', 'マイクロエネルギー格子の日光 EU/t', 'EU/t решётки при дневном свете'),
    'solar.tooltip': ('Under open daylight (more at the higher levels).', '露天日光下（等级越高越多）。', '屋外の日光下（レベルが上がると増える）。', 'Под открытым небом днём (больше на высоких уровнях).'),
    'pvp.jammer': ('Jamming blocks player locks', '干扰阻挡玩家锁定', '妨害がプレイヤーのロックを防ぐ', 'Помехи мешают захвату игроков'),
})
for burst, name in (('kineticDash', ('Kinetic Dash', '动能冲刺', 'キネティックダッシュ', 'Кинетический рывок')), ('emp', ('EMP', 'EMP', 'EMP', 'ЭМИ')),
                    ('opticalCamo', ('Optical Camouflage', '光学迷彩', '光学迷彩', 'Оптическая маскировка')),
                    ('reconCloud', ('Nano Recon Cloud', '纳米侦察云', 'ナノ偵察雲', 'Наноразведка')), ('kineticMesh', ('Kinetic Armor Mesh', '动能装甲网', '運動装甲メッシュ', 'Кинетическая бронесетка'))):
    put(P + 'nano.burst.' + burst + '.', {
        'reserve': tuple(n + t for n, t in zip(name, (': energy points', '：能量点', '：エネルギー点', ': пункты энергии'))),
        'reserve.tooltip': ('Energy points per use (camouflage: per second, and as heat).', '每次使用的能量点（迷彩为每秒，同时按此升温）。', '1 回のエネルギー点（迷彩は毎秒、同じだけ熱も出る）。', 'Пункты за применение (маскировка: в секунду, и столько же тепла).'),
    })

# ---------------------------------------------------------------- texts that nothing reads any more
OLD = ('ballistic', 'blast_warning', 'thermal_camo', 'jammer', 'gecko_setae', 'heat_sink_fins', 'hydrophobic', 'kinetic_generator', 'solar_skin')
REMOVE_SKILLS = ('dash', 'emp', 'camo', 'mesh', 'recon', 'blink', 'phase', 'field', 'dilation', 'volley', 'ready')   # an action has one name now
# ---------------------------------------------------------------- the wheel: schemes, the ring of the actions, the keys
put('gui.mio_icif.command.', {
    'page.scheme': ('Scheme', '方案', '編成', 'Схема'),
    'page.actions': ('Actions', '能力', '能力', 'Действия'),
    'sub.suit_page': ('Arrange', '编排', '編集', 'Настроить'),
    'desc.suit_page': ('Open the suit page of the console', '打开管理面板的战甲页', 'コンソールの戦甲ページを開く', 'Открыть страницу костюма в консоли'),
    'desc.core_arc': ('An arc hits every hostile creature near you', '电弧击中附近所有敌对生物', '近くの敵対生物すべてに電弧を当てる', 'Дуга бьёт всех врагов рядом'),
    'desc.core_well': ('A gravity well pulls hostile creatures together where you aim', '在准星处张开引力井，把敌对生物拉到一起', '照準の先に重力井を開き、敵対生物を引き寄せる', 'Гравитационный колодец стягивает врагов в точке прицела'),
    'ring_hint': ('Release on an action to do it', '移到能力上松开即执行', '能力の上で離すと実行', 'Отпустите на действии, чтобы выполнить'),
    'scheme_now': ('Running scheme: %s', '当前方案：%s', '現在の編成：%s', 'Текущая схема: %s'),
    'waits': ('Ready in %s s', '%s 秒后可用', 'あと %s 秒', 'Готово через %s с'),
    'force.coherence': ('Coherence %s of %s. Release with Shift to force it: the suit decoheres', '相干度 %s / %s。按住 Shift 松开可强行执行，代价是退相干',
                        'コヒーレンス %s / %s。Shift を押しながら離すと強行、代償はデコヒーレンス', 'Когерентность %s из %s. Отпустите с Shift — силой: костюм декогерирует'),
    'force.heat': ('Heat would reach %s of %s. Release with Shift to force it: the suit overheats', '热量将达到 %s / %s。按住 Shift 松开可强行执行，代价是过热',
                   '熱量が %s / %s に達する。Shift を押しながら離すと強行、代償は過熱', 'Нагрев дойдёт до %s из %s. Отпустите с Shift — силой: костюм перегреется'),
})
put('gui.mio_icif.armory.', {
    'mod.load': ('Bay %1$s / %2$s · %3$s', '舱容 %1$s / %2$s · %3$s方案', 'ベイ %1$s / %2$s・%3$s編成', 'Отсек %1$s / %2$s · %3$s'),
})
put('callout.mio_icif.wingman.', {'totality': ('%s: Totality, everything is open', '%s：进入食甚，全力释放', '%s：皆既、全力解放', '%s: Полная фаза, всё открыто')})
put('mio_icif.subtitle.', {
    'suit.scheme': ('Suit changes its scheme', '战甲切换方案', 'スーツが運用方案を切替', 'Костюм меняет схему'),
    'suit.unit_out': ('Suit unit unfolds', '战甲单元展开', 'スーツユニットが展開', 'Модуль костюма раскрывается'),
    'suit.unit_in': ('Suit unit folds in', '战甲单元收起', 'スーツユニットが格納', 'Модуль костюма складывается'),
    'suit.totality_on': ('Totality begins', '食甚开始', '皆既が始まる', 'Начинается полная фаза'),
    'suit.totality_off': ('Totality ends', '食甚结束', '皆既が終わる', 'Полная фаза кончается'),
    'core.gravity_well': ('Gravity well opens', '引力井展开', '重力井戸が開く', 'Открывается гравитационный колодец'),
})
put('gui.mio_icif.equipment_console.', {'lattice': ('Bay %s / %s', '舱容 %s / %s', 'ベイ %s / %s', 'Отсек %s / %s')})
put('message.mio_icif.command.', {'holo_needs_mk2': ('The holo table needs a running Tactical 3D Holomap at level 2 (Mk.II, or Mk.I with the Works focus).', '全息台需要运行中的战术3D全息地图达到二级（Mk.II，或主频为工程的 Mk.I）。',
    'ホロテーブルには、レベル 2 で稼働中の戦術3Dホロマップが必要（Mk.II、または主周波が工事の Mk.I）。', 'Для голостола нужна работающая тактическая 3D-голокарта уровня 2 (Mk.II или Mk.I с фокусом «Работы»).')})
put('gui.mio_icif.command.desc.', {'gear_holo': ('Project the 3D holo table (needs a holomap at level 2)', '投射 3D 全息台（需要二级的全息地图）', '3D ホロテーブルを投影（レベル 2 のホロマップが必要）', 'Спроецировать 3D-голостол (нужна голокарта уровня 2)')})
put('mio_icif.configuration.nano_hud.', {'tooltip': ('Heat, action keys and running actions of the nano core.', '纳米核心的热量、行动键和正在运行的行动。', 'ナノコアの熱、アクションキー、実行中のアクション。', 'Нагрев, клавиши действий и текущие действия наноядра.')})
put('advancements.mio_icif.modification_station.', {'description': ('Install a unit in a nano or quantum piece', '给纳米或量子甲片装上单元', 'ナノか量子の部位にユニットを取り付ける', 'Установите модуль в нано- или квантовую деталь')})
put('gui.mio_icif.command.page.', {'scroll': ('Scroll: pages', '滚轮翻页', 'ホイールでページ', 'Колёсико')})
put('suit.mio_icif.scheme.', {
    'now': ('Scheme: %s', '方案：%s', '編成：%s', 'Схема: %s'),
    'keys': ('focus %s · %s · %s', '主频 %s · %s · %s', '主周波数 %s · %s · %s', 'частота %s · %s · %s'),
})
put('key.mio_icif.', {
    'nano_burst_primary': ('Suit action, first', '战甲主能力', '戦甲の主能力', 'Действие костюма, первое'),
    'nano_burst_secondary': ('Suit action, second (hold: all actions)', '战甲副能力（按住：全部能力）', '戦甲の副能力（長押し：全能力）', 'Действие костюма, второе (удерж.: все)'),
    'core_burst': ('Core action', '核心能力', 'コア能力', 'Действие ядра'),
    'command_wheel': ('Command wheel (hold)', '指挥轮盘（按住）', '指揮ホイール（長押し）', 'Командное колесо (удерж.)'),
})

# reasons that did not fit their line, in the armory and in the station
put('gui.mio_icif.station.status.', {
    'wrong_class': ('NOT FOR THIS SUIT', '这种战甲装不了', 'このスーツには付かない', 'Не для этого костюма'),
    'wrong_slot': ('NOT FOR THIS PIECE', '这个部位装不了', 'この部位には付かない', 'Не для этой детали'),
    'lattice_max': ('LATTICE FULLY DENSE', '晶格已完全致密化', '格子は最大まで高密度化済み', 'Решётка уже уплотнена'),
    'bay_max': ('BAY ALREADY EXPANDED', '已装有扩展槽', '拡張ベイは装着済み', 'Отсек уже расширен'),
    'upgrade_one_at_a_time': ('ONE MK.II UNIT AT A TIME', '每次只放一个 Mk.II 单元', 'Mk.II は 1 個ずつ', 'По одному модулю Mk.II'),
})

REMOVE = ['module.mio_icif.%s.desc.mk2' % u for u in list(UNITS) + list(OLD)]
REMOVE += ['module.mio_icif.%s%s' % (u, s) for u in OLD for s in ('', '.desc')]
REMOVE += ['gui.mio_icif.wingman.module.' + u for u in OLD]
# the old switches stay: each still turns off its part of the unit it went into (NanoPart)
PARTS = {
    'jammer': (('Jammer', '干扰器', 'ジャマー', 'Глушитель'), 'emp_emitter'),
    'thermal_camo': (('Thermal Camouflage', '热迷彩', 'サーマル迷彩', 'Термальная маскировка'), 'optical_camo'),
    'gecko_setae': (('Gecko Setae', '壁虎刚毛', '吸着セタ（ゲッコー）', 'Щетинки геккона'), 'shock_gel'),
    'heat_sink_fins': (('Heat-Sink Fins', '散热鳍片', '放熱フィン', 'Радиаторные пластины'), 'thermoregulator'),
    'hydrophobic': (('Hydrophobic Coat', '疏水涂层', '撥水コート', 'Гидрофобное покрытие'), 'toxin_filter'),
    'kinetic_generator': (('Kinetic Generator', '动能发电机', '運動発電', 'Кинетический генератор'), 'micro_capacitor'),
    'solar_skin': (('Solar Skin', '太阳能皮肤', 'ソーラースキン', 'Солнечная кожа'), 'micro_capacitor'),
}
for u, (names, into) in PARTS.items():
    whole = UNITS[into][0]
    put(P + 'nano.unit.' + u, {'': names, '.tooltip': ('Turns off only this part of the unit: ' + whole[0], '只关闭“%s”里的这一部分' % whole[1],
        '「%s」のうち、この部分だけを切る' % whole[2], 'Отключает только эту часть модуля: ' + whole[3])})
REMOVE += [P + 'nano.unit.%s%s' % (u, s) for u in OLD if u not in PARTS for s in ('', '.tooltip')]
REMOVE += [P + 'nano.reserve_regen' + s for s in ('', '.tooltip')] + [P + 'quantum.synergy.ballistic_sync' + s for s in ('', '.tooltip')]
REMOVE += ['module.mio_icif.tooltip.' + k for k in ('slots', 'deflector_cost', 'bandwidth', 'compute_core', 'compute_core_boost', 'synergy', 'auto_synergy',
                                                   'always_on', 'action_mk2', 'hf_sync', 'mk2_available')]
REMOVE += ['module.mio_icif.category.' + k for k in ('active', 'sensor', 'passive')]
REMOVE += ['quantum.mio_icif.synergy.%s%s' % (c, s) for c in ('predictive_guidance', 'threat_sight', 'ore_holo', 'ballistic_sync', 'blast_forecast', 'resonant_deflection',
                                                              'afterimage_decoy', 'phase_counter', 'fleet_datalink') for s in ('', '.desc')]
REMOVE += ['gui.mio_icif.station.' + k for k in ('lp_cost', 'hint_quantum', 'hint_nano', 'synergy_preview', 'status.no_lattice', 'status.full', 'lattice', 'units', 'units_lined')]
REMOVE += ['gui.mio_icif.equipment_console.' + k for k in ('links', 'links_open', 'quantum_slots', 'reserve', 'burst_primary', 'burst_secondary')]
REMOVE += ['gui.mio_icif.fit.no.full']
REMOVE += ['hud.mio_icif.skill.' + k for k in REMOVE_SKILLS]
REMOVE += ['hud.mio_icif.' + k for k in ('gauge.reserve', 'gauge.load', 'gauge.saturated', 'deny.reserve')]
REMOVE_PREFIX = ('gui.mio_icif.entangle.',)


def main():
    bad = 0
    for lang in LANGS:
        path = os.path.join(LANG, lang + '.json')
        raw = open(path, 'rb').read()
        eol = '\r\n' if b'\r\n' in raw else '\n'
        data = json.loads(raw.decode('utf-8-sig'), object_pairs_hook=OrderedDict)
        mine = {k: t[lang] for k, t in KEYS.items()}
        gone = [k for k in data if k in REMOVE or k.startswith(REMOVE_PREFIX)]
        if CHECK:
            # one %% is a percent sign of a text with arguments; a lone one is fine only where no argument is filled in
            shape = [k for k, t in KEYS.items() if sorted(re.findall(r'%(?:\d+\$)?s', t[lang])) != sorted(re.findall(r'%(?:\d+\$)?s', t['en_us']))]
            wrong = [k for k, t in mine.items() if data.get(k) != t]
            bad += len(wrong) + len(gone) + len(shape)
            print(lang, 'missing or different:', len(wrong), wrong[:5], 'still present:', len(gone), gone[:5], 'other arguments:', shape)
            continue
        for k in gone:
            del data[k]
        data.update(mine)
        text = json.dumps(data, indent=2, ensure_ascii=False) + '\n'
        with open(path, 'wb') as f:
            f.write(text.replace('\n', eol).encode('utf-8'))
        print(lang, 'keys set:', len(mine), 'removed:', len(gone))
    if CHECK and bad:
        sys.exit(1)


if __name__ == '__main__':
    main()
