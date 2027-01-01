"""PROJECT FORGE / KINESIS: every picture and every film that goes to the review, as recipes.
python3 -B tools/kinesis/show.py stills [name ...] | films [name ...] | list        -> build/kinesis/show
Nothing here is painted over: the same assets, textures and classes as in the JAR, drawn by Raster with the light of the game."""
import os, shutil, subprocess, sys, glob
from concurrent.futures import ThreadPoolExecutor

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
OUT = os.path.join(ROOT, 'build', 'kinesis', 'show')
SUITS = (('nano', '墨脉'), ('quantum', '白弧'), ('eclipse', '日蚀'))
ARMS = (('drill', '采矿钻头'), ('iridium_drill', '铱钻头'), ('chainsaw', '链锯'), ('wrench', '电动扳手'), ('scanner', '扫描仪'), ('nano_saber', '纳米剑'), ('quantum_saber', '量子剑'), ('laser', '采矿镭射枪'), ('bow', '复合弓'), ('shield', '防爆盾'))
SCENE = {'iridium_drill': 'iridium', 'chainsaw': 'saw', 'scanner': 'scan', 'nano_saber': 'nano', 'quantum_saber': 'quantum'}
AT = {'drill': 2.2, 'iridium_drill': 2.2, 'chainsaw': 2.4, 'wrench': 2.5, 'scanner': 3, 'nano_saber': 1.8, 'quantum_saber': 1.7, 'laser': 1.7, 'bow': 2.9, 'shield': 1.8}

# what came after the first ten: the file, its name, its scene where that has another one, and when it is at its most telling there
MORE = {
    'gather': (('pickaxe', '青铜镐', 1.24), ('axe', '青铜斧', 1.24), ('shovel', '青铜铲', 1.36), ('hoe', '青铜锄', 1.24), ('treetap', '木龙头', 1.25), ('trowel', '除草铲', 1.25), ('hammer', '锻造锤', 1.15), ('cutter', '板材剪', 1.14),
               ('hand_wrench', '扳手', 1.32), ('diamond_drill', '钻石钻头', 2.2, 'diamond'), ('tiller', '电动锄', 2.2), ('sap_pump', '电动树脂提取器', 1.25), ('rod', '电动鱼竿', 1.9)),
    'ranged': (('bronze_sword', '青铜剑', 1.2), ('electric_rifle', '电力激光步枪', 1.6), ('advanced_rifle', '进阶电力激光步枪', 1.6), ('tactical_rifle', '铱制刺刀战术激光步枪', 1.6), ('plasma_gun', '电力等离子枪', 1.7), ('plasma_launcher', '等离子发射器', 1.7),
               ('disruptor', '先进速子裂解枪', 1.6), ('air_cannon', '等离子空气炮', 1.72), ('launcher', '电力火箭筒', 1.6), ('rocket', '火箭弹', 1.8)),
    'site': (('dynamite', '炸药', 1.28), ('sticky_dynamite', '粘性炸药', 1.28), ('sprayer', 'CF喷枪', 2.4), ('painter', '滚筒刷', 1.25), ('lighter', '电力光源产生器', 1.1), ('obscurator', '遮蔽器', 1.24), ('power_unit', '驱动把手', 1.8),
             ('power_unit_small', '小型驱动把手', 1.8), ('toolbox', '工具箱', 2.4), ('toolbox_x', '高级工具箱', 2.4), ('containment', '防辐射容纳盒', 2.4)),
    'instruments': (('area_scanner', '范围扫描仪', 2), ('od_scanner', 'OD扫描器', 2), ('meter', '多功能仪表', 1.18), ('windmeter', '风力计', 1.18), ('compass', '地磁探测器', 1.18), ('crop_analyzer', '次世代作物扫描仪', 1.18), ('wireless', '无线管理器', 1.18), ('tesu_link', 'TESU 无线连接器', 1.18), ('feeder', '电力营养供应器', 1.18), ('medic', '电力生命维护仪', 1.18), ('field_unit', '电力伤害吸收仪', 1.8), ('freq', '遥控器', 1.18), ('armory_remote', '武装库遥控器', 1.18), ('plunger', '炸药引爆器', 1.16), ('trader', '便携期货交易终端', 1.8), ('core', '智能核心', 1.8), ('settings_card', '机器设置卡', 1.18), ('reactor_card', '反应堆配置卡', 1.18), ('id_card', 'ID 卡', 1.18), ('pollen_loop', '修改器', 1.18), ('blackbox', '反应堆黑匣子', 1.8)),
}


WEAR = (('suit_bronze', '青铜甲'), ('suit_hazmat', '防化服'), ('pack_battery', '充电背包'), ('pack_battery_x', '高级充电背包'), ('pack_crystal', '能量背包'), ('pack_lapotron', '蓝波顿背包'), ('pack_jet', '电力喷气背包'), ('pack_jet_x', '进阶电力超频喷气背包'), ('gear_goggles', '夜视镜'), ('gear_mask', '潜水面具'), ('gear_earmuffs', '隔音耳罩'))


def stills():
    P = {}
    P['before_after_wear'] = ('Sheet', 300, 380, 8, ['player+%s%s;yaw=%d;pitch=8;size=22;at=0,18,0;ENERGY=1;label=%s %s' % (o, n, y, l, t) for n, l in WEAR for o, t in (('old_', '旧'), ('', '新')) for y in (30, 205)]
                             + ['player+%s;yaw=%d;pitch=8;size=22;at=0,18,0;ENERGY=.5;%s;label=%s' % (n, y, g, l) for n, g, l in (('pack_jet', 'FLIGHT=.7', '半格电，往前飞'), ('pack_jet_x', 'POWER=1', '四个风扇，悬停')) for y in (30, 205)])
    for k, v in MORE.items():
        P['before_after_' + k] = ('Sheet', 400, 300, 4, [x for n in v for x in ('old_%s;yaw=-52;pitch=14;label=%s 旧' % n[:2], '%s;yaw=%d;pitch=14;label=%s 新' % (n[0], {'bronze_sword': -100, 'trader': 150}.get(n[0], -52), n[1]))])
        P['held_' + k] = ('Reel', 400, 320, 4, [x for n in v for sc in (n[3] if len(n) > 3 else n[0],) for x in ('%s;t=%s;yaw=52;pitch=10;size=%d;at=0,17,5;floor=stone;label=%s' % (sc, n[2], 42 if n[0] == 'rod' else 29, n[1]), '%s;t=%s;first=1;floor=stone;label=第一人称' % (sc, n[2]))])
    P['dress'] = ('Dress', 300, 360, 7, ['%s;formation=%s;tempo=STANDARD;seed=4;t=%d;yaw=%d;label=%s' % (s, f, t, 205 if 'pack' in s else 32, l if k == 0 else '%.1f 秒' % ((t + 26) / 20)) for s, f, l in COMES for k, t in enumerate((-10, 4, 10, 16, 22, 30, 40))])
    f = 'FOLD=1'
    P['family'] = ('Reel', 480, 640, 4, ['stand;suit=%s;t=.9;yaw=%d;pitch=%d;size=21;at=0,18,0;floor=stone;label=%s' % (s, y, p, l) for y, p in ((28, 6), (208, 8)) for s, l in (('none', '玩家'), ('suit_nano', '墨脉'), ('suit_quantum', '白弧'), ('suit_eclipse', '日蚀'))])
    P['suits_before_after'] = ('Sheet', 400, 480, 6, [x for s, l in SUITS for y in (0, 35, 205) for x in ('player+old_suit_%s;yaw=%d;pitch=6;size=21;at=0,18,0;%s;label=%s 旧' % (s, y, f, l), 'player+suit_%s;yaw=%d;pitch=6;size=21;at=0,18,0;%s;label=%s 新' % (s, y, f, l))])
    P['directions'] = ('Sheet', 400, 480, 6, ['player+suit_%s%s;yaw=%d;pitch=8;size=24;at=0,20,0;%s;label=%s' % (s, v, y, f, l + n if y < 90 else ' ') for s, l in SUITS for v, n in (('', ' 一（选用）'), ('_b', ' 二'), ('_c', ' 三')) for y in (30, 205)])
    for s, l in SUITS:
        P['turn_' + s] = ('Sheet', 480, 560, 4, ['player+suit_%s;yaw=%d;pitch=%d;size=20.5;at=0,18,0;%s;label=%s' % (s, y, p, f, t) for y, p, t in ((0, 2, '正面'), (35, 8, '四分之三'), (90, 2, '侧面'), (180, 2, '背面'))])
        inner = dict(nano='pec_l,pec_r,pauldron_l,pauldron_r,brow,mask,cell_l,cell_r,tasset_l,tasset_r,blade_l,blade_r,knee_l,knee_r', quantum='pec_l,pec_r,pauldron_l,pauldron_r,visor,prow,engine_l,engine_r,tasset_l,tasset_r,blade_l,blade_r,knee_l,knee_r', eclipse='pec_l,pec_r,pauldron_l,pauldron_r,slab_l,slab_r,face,fin_l,fin_r,tasset_l,tasset_r,blade_l,blade_r,tabard,knee_l,knee_r')[s]
        P['inside_' + s] = ('Sheet', 480, 560, 4, ['player+suit_%s;yaw=30;pitch=8;size=20.5;at=0,18,0;%s;label=合上' % (s, f), 'player+suit_%s;yaw=30;pitch=8;size=20.5;at=0,18,0;%s;SHUT=1;unfold=1;label=机械展开' % (s, f), 'player+suit_%s;yaw=30;pitch=8;size=20.5;at=0,18,0;%s;drop=%s;label=拿掉外板' % (s, f, inner), 'suit_%s;yaw=30;pitch=10;explode=.5;size=24;at=0,18,0;%s;label=拆开的独立组件' % (s, f)])
        P['face_' + s] = ('Sheet', 480, 420, 4, ['player+suit_%s;yaw=20;pitch=4;size=7;at=0,29,0;%s;label=头盔' % (s, f), 'player+suit_%s;yaw=20;pitch=6;size=8;at=0,19,0;%s;label=胸口' % (s, f), 'player+suit_%s;yaw=200;pitch=8;size=10;at=0,20,0;%s;label=背部' % (s, f), 'player+suit_%s;yaw=35;pitch=10;size=7;at=0,5,0;%s;label=膝与靴' % (s, f)])
        P['wear_' + s] = ('Reel', 400, 440, 6, ['wear;suit=suit_%s;t=%.2f;yaw=32;pitch=8;size=25;at=0,18,0;floor=stone;label=%.1f 秒' % (s, t, t) for t in (.3, .7, 1.1, 1.5, 1.9, 2.3, 2.7, 3.1, 3.5, 3.9, 4.5, 5.6)])
    P['forms'] = ('Sheet', 480, 520, 6, ['player+suit_%s;yaw=%d;pitch=8;size=24;at=0,18,0;%s;label=%s' % (s, y, g, l + t) for s, l in SUITS for y, g, t in ((30, f, ' 平时'), (30, 'POWER=1', ' 发力'), (30, 'FLIGHT=1;POWER=%d' % (s != 'quantum'), ' 高速飞行'), (205, f, ' 平时'), (205, 'POWER=1', ' 发力'), (205, 'FLIGHT=1;POWER=%d' % (s != 'quantum'), ' 高速飞行'))])
    P['looks'] = ('Sheet', 480, 560, 3, ['player+suit_%s;yaw=32;pitch=8;size=20.5;at=0,18,0;%s;look=%s;label=%s' % (s, f, k, l + ' ' + t) for s, l in SUITS for k, t in (('GAME', '原版光照'), ('CLAY', '灰模'), ('STUDIO', '展示灯光'))])
    P['arms_before_after'] = ('Sheet', 480, 360, 4, [x for n, l in ARMS for x in ('old_%s;yaw=-52;pitch=14;OPEN=1;label=%s 旧' % (n, l), '%s;yaw=-52;pitch=14;OPEN=%d;label=%s 新' % (n, n not in ('drill',), l))])
    pair = dict(wrench=(('READY=0', ' 拿着走'), ('READY=1;MODE=1', ' 缺口合拢')), drill=(('OPEN=0', ''), ('SPIN=.06', ' 转动')), chainsaw=(('OPEN=0', ' 收起'), ('OPEN=1;SPIN=.3', ' 运转')))     # the two states that differ
    P['arms_states'] = ('Sheet', 400, 320, 6, ['%s;yaw=%d;pitch=%d;%s%s;label=%s' % (n, (0 if y == -90 else y + 27) if n == 'shield' else y, p, g, ';size=24' if y == -90 and n in ('shield', 'scanner') else '', l + t) for n, l in ARMS for y, p, g, t in ((-52, 14) + pair.get(n, (('OPEN=0', ' 收拢'),))[0], (-52, 14) + pair.get(n, ((), ('OPEN=1;DRAW=%d' % (n == 'bow'), ' 展开')))[1], (128, 14, 'OPEN=1;READY=1', ' 背面'), (-52, 14, 'OPEN=1;READY=1;explode=1', ' 拆开'), (-90, 0, 'OPEN=1;look=CLAY', ' 灰模'), (-90, 0, 'OPEN=1;glow=0', ' 不发光'))])
    P['held'] = ('Reel', 480, 400, 4, [x for n, l in ARMS for y, z in ((118, 18) if n in ('drill', 'iridium_drill', 'chainsaw') else (-72, 18) if n in ('nano_saber', 'quantum_saber') else (-118, 22) if n == 'wrench' else (42, 8),) for x in ('%s;t=%s;yaw=%d;pitch=10;size=26;at=0,15,%d;floor=stone;label=%s' % (SCENE.get(n, n), AT[n], y, z, l), '%s;t=%s;first=1;floor=stone;label=第一人称' % (SCENE.get(n, n), AT[n]))])
    P['body'] = ('Reel', 300, 330, 8, ['%s;suit=suit_nano;t=%.2f;yaw=70;pitch=6;size=22;at=0,16,0;label=%s' % (s, t, l if k == 0 else ' ') for s, l, t0, dt in (('walk', '行走', 1.5, .07), ('run', '疾跑', 1.5, .055), ('jump', '起跳', .45, .1), ('fall', '坠落与落地', 2.15, .1)) for k in range(8) for t in (t0 + k * dt,)])
    P['strike'] = ('Reel', 400, 340, 6, ['quantum;suit=suit_quantum;t=%.2f;yaw=-72;pitch=10;size=27;at=0,17,17;label=%s %.2f 秒' % (t, l, t) for l, r in (('普通', (2.02, 2.1, 2.18, 2.24, 2.3, 2.4, 2.72, 2.82, 2.88, 2.94, 3, 3.1)), ('超载', (5.62, 5.72, 5.82, 5.9, 6, 6.9))) for t in r])
    w, e = 'wrench;yaw=-112;pitch=24;size=19;at=0,20,28;t=%s;label=%s', '%s;suit=suit_%s;yaw=-72;pitch=10;size=26;at=0,18,19;t=%s;label=%s'
    P['samples'] = ('Reel', 560, 400, 4, [w % x for x in ((1.4, '扳手：端起，环放平'), (2.5, '转机器，转到一半'), (2.8, '到位，一顿'), (5.9, '缺口合拢，整台拔出来'))]
                    + [e % (('nano', 'nano') + x) for x in ((.5, '纳米剑：没开'), (1.15, '方块正在涌出来'), (1.8, '成形'), (4.13, '重击，方块崩散'))]
                    + [e % (('quantum', 'quantum') + x) for x in ((1.7, '量子剑：普通，光刃'), (4.45, '光被收进去'), (5.95, '超载一击，一道黑线'), (6.88, '木头这才断开'))])
    P['flight'] = ('Reel', 480, 400, 4, ['fly;suit=suit_%s;t=%s;yaw=%d;pitch=%d;size=27;at=0,18,0;label=%s' % (s, t, y, p, l) for s in ('quantum', 'eclipse') for t, y, p, l in ((.9, 205, 8, '悬停'), (2.4, 70, 6, '起速'), (4, 70, 6, '高速'), (4, 205, 30, '高速，从上往下看'))])
    return P


def silhouettes():
    """Old and new as black shapes: whatever does not change with the background is the thing itself."""
    import numpy as np
    from PIL import Image
    cells = [c % o for o in ('old_', '') for c in ['player+%%ssuit_%s;yaw=30;pitch=4;size=23;at=0,19,0;FOLD=1' % s for s, _ in SUITS] + ['%%s%s;yaw=%d;pitch=%d;OPEN=1' % (n, -35 if n == 'shield' else -90, 8 if n == 'shield' else 0) for n, _ in ARMS]]
    P = []
    for bg in ('ffffff', '000000'):
        f = os.path.join(OUT, 'bg_%s.png' % bg)
        subprocess.run(java('Sheet') + [f, '184', '220', '13'] + [c + ';bg=' + bg for c in cells], cwd=ROOT, check=True)
        P.append(np.asarray(Image.open(f).convert('RGB')).astype(int))
        os.remove(f)
    away = np.abs(P[0] - P[1]).max(2)                                              # 255 where only the background is
    top = away.max(1, keepdims=True).clip(1)
    Image.fromarray((232 * (away / top) + 12 * (1 - away / top)).astype(np.uint8)).save(os.path.join(OUT, 'silhouettes.png'))


def textures():
    """The textures as they ship, enlarged without smoothing, with every colour they use."""
    import numpy as np
    from PIL import Image
    rows, W = [], 1920
    x = y = high = 0
    out = Image.new('RGB', (W, 3000), (24, 26, 29))
    for n in ['suit_' + s for s, _ in SUITS] + [n for n, _ in ARMS]:
        im = Image.open(os.path.join(ROOT, 'build', 'kinesis', 'assets', n + '.png')).convert('RGB')
        k = 5
        im2 = im.resize((im.width * k, im.height * k), Image.NEAREST)
        if x + im2.width > W:
            x, y, high = 0, y + high + 24, 0
        out.paste(im2, (x, y))
        c, m = np.unique(np.asarray(im).reshape(-1, 3), axis=0, return_counts=True)
        c = c[np.argsort(c.sum(1))]
        for i, q in enumerate(c):
            a = x + i * im2.width // len(c)
            out.paste(tuple(int(v) for v in q), (a, y + im2.height + 6, x + (i + 1) * im2.width // len(c), y + im2.height + 26))
        high = max(high, im2.height + 26)
        x += im2.width + 20
    out.crop((0, 0, W, y + high)).save(os.path.join(OUT, 'textures.png'))


def film(name, size, shots):
    """A film is a list of shots; each is rendered on all cores, one after another, into one row of frames."""
    d = os.path.join(OUT, 'frames_' + name)
    shutil.rmtree(d, ignore_errors=True)
    at = 0
    for s in shots:
        c, s = ('Dress', s[6:]) if s.startswith('Dress:') else ('Reel', s)
        r = subprocess.run(java(c) + [d, str(size[0]), str(size[1]), '30', s, str(at)], cwd=ROOT, check=True, capture_output=True, text=True)
        at += int(r.stdout.split()[-1])
    subprocess.run(['swift', 'tools/kinesis/film.swift', os.path.join(OUT, name + '.mp4'), '30', d], cwd=ROOT, check=True, capture_output=True)
    shutil.rmtree(d)
    return at


# 0.1.11.469, as it is in the game: the ways of ADVENT, the components of FORGE, the body of KINESIS
COMES = (('suit_quantum', 'ORBIT', '白弧：环绕编队'), ('suit_nano', 'GROW', '墨脉：骨架落位，其余从骨架长出来'), ('suit_eclipse', 'UNFOLD', '日蚀：全部从一个点展开'), ('suit_bronze+gear_goggles', 'FLIGHT', '青铜甲'), ('pack_jet_x+suit_hazmat', 'FLIGHT', '喷气背包和防化服'))


def films():
    F = {}
    F['dress'] = ['Dress:%s;formation=%s;seed=4;from=-26;to=44;yaw=%s;pitch=8;size=28>24;label=%s' % (s, f, '150>215' if 'pack' in s else '20>50', l) for s, f, l in COMES] \
        + ['Dress:suit_quantum;formation=ORBIT;seed=4;from=10;to=37;slow=.35;yaw=-28>-48;pitch=8;size=14;at=-4,18,0;label=手臂：抬起来去接，接稳再放下', 'Dress:suit_bronze;formation=FLIGHT;seed=4;from=-4;to=26;slow=.4;yaw=40>60;pitch=10;size=15;at=0,8,0;label=两只脚轮流抬']
    for s, l in SUITS:
        F['wear_' + s] = ['wear;suit=suit_%s;yaw=20>70;pitch=6>10;size=27>23;at=0,18,0;floor=stone;label=%s：完整着装' % (s, l), 'stand;suit=suit_%s;from=1;to=3.5;yaw=70>395;pitch=8;size=22;at=0,18,0;floor=stone;label=%s' % (s, l)]
    F['wear_close'] = ['wear;suit=suit_nano;from=.9;to=2.5;slow=.45;yaw=-30>-50;pitch=8;size=13;at=-4,18,0;floor=stone;label=手臂：抬手去接', 'wear;suit=suit_nano;from=.2;to=1.9;slow=.5;yaw=190>215;pitch=10;size=15;at=0,19,0;floor=stone;label=背部先合上', 'wear;suit=suit_quantum;from=2.9;to=4.6;slow=.5;yaw=18;pitch=4;size=9;at=0,28,0;floor=stone;label=头盔最后扣上，然后点亮']
    F['wear_fall'] = ['wearfall;suit=suit_nano;yaw=30>60;pitch=-4>10;size=30>24;at=0,18,0;floor=stone;label=高空坠落中着装', 'wearfall;suit=suit_eclipse;yaw=-30>-60;pitch=-4>10;size=32>25;at=0,18,0;floor=stone;label=同一段坠落，日蚀', 'wearrun;suit=suit_quantum;yaw=50>28;pitch=8;size=30>25;at=0,18,0;label=跑动中着装，脚步不停']
    F['swap'] = ['swap;suit=suit_nano;yaw=30>52;pitch=8;size=27;at=0,18,0;floor=stone;label=换装：墨脉 → 白弧', 'swap;suit=suit_quantum;yaw=40>20;pitch=8;size=27;at=0,18,0;floor=stone;label=换装：白弧 → 日蚀', 'strip;suit=suit_eclipse;to=4.2;yaw=30;pitch=8;size=28;at=0,18,0;floor=stone;label=解除与回收']
    F['take'] = ['take;yaw=40>55;pitch=8;size=30;at=-3,18,8;floor=stone;label=召唤与接握', 'take;suit=suit_quantum;from=.3;to=1.9;slow=.4;yaw=60;pitch=6;size=18;at=-4,16,10;floor=stone;label=手先去迎，接住才有重量']
    F['mining'] = ['drill;yaw=122>108;pitch=14;size=27;at=0,14,20;floor=stone;label=采矿钻头', 'drill;first=1;floor=stone;label=采矿钻头，第一人称', 'iridium;suit=suit_quantum;yaw=128>112;pitch=14;size=27;at=0,14,20;floor=stone;label=铱钻头', 'saw;yaw=120;pitch=12;size=27;at=0,15,18;label=链锯']
    shot = lambda scene, suit, view: lambda parts: ['%s;suit=suit_%s;%s;from=%s;to=%s%s;label=%s' % (scene, suit, view, a, b, x, l) for a, b, x, l in parts]
    F['wrench'] = shot('wrench', 'nano', 'yaw=-118;pitch=14;size=22;at=0,18,24')([(0, 1.7, '', '电动扳手：手里是半台电机'), (1.7, 4.1, '', '转机器：环和机器一起转 90 度'), (4.1, 5.05, '', '缺口合拢：下一步是拆'), (5.05, 8.5, '', '拆机器：整台拔出来')]) \
        + shot('wrench', 'nano', 'yaw=-112;pitch=30;size=17;at=0,20,32')([(1.9, 3.4, ';slow=.4', '转机器，慢放')]) + shot('wrench', 'quantum', 'first=1')([(.4, 7.6, '', '第一人称')])
    F['nano'] = shot('nano', 'nano', 'yaw=-72;pitch=10;size=27;at=0,16.5,19')([(0, .8, '', '纳米剑，没开：只有一截握把'), (.8, 2.05, '', '开启：方块一块接一块涌出来，咬合成刀'), (2.05, 3.55, '', '横扫：刀身拉长'), (3.55, 5.45, '', '重击：收短变厚，崩掉的方块自己回来'), (5.45, 8, '', '断电：整把刀散掉，再被握把收回')]) \
        + shot('nano', 'nano', 'yaw=-58;pitch=12;size=19;at=0,20,20')([(.75, 1.6, ';slow=.35', '开启，慢放'), (3.9, 4.75, ';slow=.3', '重击，慢放')]) + shot('nano', 'nano', 'first=1')([(.4, 7.2, '', '第一人称'), (2.15, 3.45, ';slow=.35', '第一人称：两次横扫，慢放'), (3.65, 4.7, ';slow=.35', '第一人称：重击，慢放')])
    F['quantum'] = shot('quantum', 'quantum', 'yaw=-72;pitch=10;size=27;at=0,16.5,19')([(0, .7, '', '量子剑，没电：环都落在握把上，只能当短棍'), (.7, 1.9, '', '通电：环悬起来，约束还不够紧，能量漏成光刃'), (1.9, 3.8, '', '普通攻击'), (3.8, 5.5, '', '超载：环收拢，光被收进去，只剩一条黑线'), (5.5, 7.9, '', '超载一击：先切开，木头后知道'), (7.9, 9.5, '', '断电：环落回握把')]) \
        + shot('quantum', 'quantum', 'yaw=-58;pitch=12;size=19;at=0,20,20')([(3.8, 4.9, ';slow=.45', '收光，慢放'), (5.75, 6.9, ';slow=.35', '超载一击，慢放')]) + shot('quantum', 'quantum', 'first=1')([(.4, 8.8, '', '第一人称'), (5.55, 6.9, ';slow=.35', '第一人称：超载一击，慢放')])
    F['arms'] = ['laser;yaw=48;pitch=8;size=26;at=0,17,8;label=采矿镭射枪', 'bow;yaw=55;pitch=8;size=26;at=0,17,6;label=复合弓', 'shield;suit=suit_quantum;yaw=48;pitch=8;size=25;at=0,16,6;label=防爆盾', 'scan;yaw=40;pitch=8;size=24;at=0,17,6;label=扫描仪']
    F['eyes'] = ['%s;suit=suit_%s;first=1;from=%s;to=%s;floor=%s;label=第一人称：%s' % (s, u, a, b, 'stone' if s == 'iridium' else 'grass', l) for s, u, a, b, l in (('iridium', 'quantum', .4, 4, '铱钻头'), ('saw', 'nano', .3, 3, '链锯'), ('wrench', 'nano', .3, 3, '扳手'), ('scan', 'nano', .3, 3.6, '扫描仪'), ('nano', 'nano', .5, 3.4, '纳米剑'), ('quantum', 'quantum', .5, 3.4, '量子剑'), ('laser', 'nano', .5, 4.2, '镭射枪'), ('bow', 'nano', .5, 3.8, '弓'), ('shield', 'quantum', .5, 4, '盾'))]
    F['motion'] = ['%s;suit=suit_%s;yaw=%s;pitch=7;size=23;at=0,17,0;label=%s' % (s, u, y, l) for s, u, y, l in (('walk', 'nano', '70', '行走'), ('run', 'nano', '75', '疾跑与急停'), ('side', 'nano', '30', '横移与后退'), ('jump', 'quantum', '60', '起跳与落地'), ('fall', 'eclipse', '40', '高空坠落与落地'), ('drillwalk', 'nano', '60', '端着钻头走和跑'), ('run', 'none', '75', '没穿装甲的玩家，同一套动作'))]
    F['flight'] = ['fly;suit=suit_quantum;yaw=205>120;pitch=10;size=30;at=0,18,0;label=白弧飞行', 'fly;suit=suit_eclipse;yaw=160>215;pitch=8>20;size=31;at=0,18,0;label=日蚀飞行', 'fly;suit=suit_nano;yaw=205>70;pitch=8;size=28;at=0,18,0;label=墨脉飞行']
    F['ways'] = ['%s;suit=suit_%s;from=%s;to=%s;yaw=%s;pitch=%s;size=%s;at=0,%s,0;floor=%s;label=%s' % x for x in (
        ('swim_drill', 'nano', .5, 6.5, '70>95', 8, 30, 14, 'none', '带着钻头游泳，停下来用它'), ('crawl', 'quantum', .4, 4.5, '60', 12, 26, 8, 'stone', '匍匐'), ('climb', 'nano', .3, 7.5, '150>120', 6, 25, 18, 'none', '爬梯子：上、停、下、扭头'),
        ('ride_bow', 'quantum', .3, 6.5, '70>40', 8, 26, 18, 'none', '骑马拉弓'), ('row', 'nano', .3, 5.5, '35', 14, 25, 15, 'none', '划船'), ('glide', 'eclipse', .3, 5.5, '60>130', 8, 32, 16, 'none', '鞘翅滑翔'), ('sleep_quantum_saber', 'quantum', .3, 3, '60', 30, 28, 6, 'none', '睡觉，剑放在胸前'))]
    F['sockets'] = ['%s;suit=suit_%s;core=%s;open=%s;from=%s;to=%s;yaw=%s;pitch=%s;size=%s;at=0,%s,0;floor=%s;label=%s' % x for x in (
        ('stand', 'nano', 'bays_nano,nano_solar_2', '0>1', .3, 3, '200>150', 12, 24, 20, 'stone', '墨脉：太阳能阵列展开；背脊上一格灯是一个舱位'), ('stand', 'quantum', 'bays_quantum,quantum_solar_3', '0>1', .3, 3, '200>150', 14, 27, 21, 'stone', '白弧：三号阵列，外侧是反射镜'),
        ('stand', 'eclipse', 'bays_eclipse,eclipse_solar_3', '0>1', .3, 3, '200>150', 14, 28, 21, 'stone', '日蚀：三号阵列'), ('fly', 'eclipse', 'bays_eclipse,eclipse_propulsion', 0, .5, 5, '205>160', 10, 27, 18, 'none', '高级推进'), ('fly', 'eclipse', 'bays_eclipse,eclipse_graviton', 0, .5, 5, '205>160', 10, 27, 18, 'none', '重力子壁垒'))]
    return F


def java(c):
    j = [x for x in glob.glob(os.path.expanduser('~/.gradle/caches/modules-2/files-2.1/org.joml/joml/*/*/joml-1.*.jar')) if 'sources' not in x][0]
    g = [x for x in glob.glob(os.path.expanduser('~/.gradle/caches/modules-2/files-2.1/com.google.code.gson/gson/*/*/gson-2*.jar')) if 'sources' not in x][0]
    return ['java', '-Djava.awt.headless=true', '-Xmx1500m', '-Darms=build/kinesis/assets', '-cp', 'build/kinesis/classes:' + j + ':' + g, c]


def main(kind, names):
    os.makedirs(OUT, exist_ok=True)
    subprocess.run(['sh', 'tools/kinesis/run.sh', 'classes'], cwd=ROOT, check=True)
    if kind == 'stills':
        P = stills()
        for n in names or list(P) + ['silhouettes', 'textures']:
            if n in ('silhouettes', 'textures'):
                globals()[n]()
                print(n, flush=True)
                continue
            c, w, h, cols, specs = P[n]
            subprocess.run(java(c) + [os.path.join(OUT, n + '.png'), str(w), str(h), str(cols)] + specs, cwd=ROOT, check=True)
            print(n, flush=True)
    elif kind == 'films':
        F = films()
        for n in names or F:
            print(n, film(n, (960, 600), F[n]), 'frames', os.path.getsize(os.path.join(OUT, n + '.mp4')) // 1024, 'KiB', flush=True)
    else:
        print('\n'.join(list(stills()) + list(films())))


if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2:])
