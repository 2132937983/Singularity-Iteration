#!/usr/bin/env python3
"""0.1.11.444 language values (en_us / zh_cn / ja_jp / ru_ru): the options of the coherent field, the flight options that mean
something else now, and the words of the visor.
A value per language; a language left out keeps its current value. Idempotent; keeps the line endings of each file. With
--check it only reports missing or different keys and removed keys that are still present.
Usage: lang_111444.py <repo root> [--check]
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


def v(en=None, zh=None, ja=None, ru=None):
    return {k: t for k, t in zip(LANGS, (en, zh, ja, ru)) if t is not None}


KEYS = {
    'mio_icif.configuration.field_quality': v('Suit field quality', '战甲场特效质量', 'スーツフィールドの品質', 'Качество поля костюма'),
    'mio_icif.configuration.field_quality.tooltip': v(
        'Quality of the waves, lenses and wakes of the suits. AUTO goes by the time your graphics card needs. LOW draws at half resolution without glow, bent light and motion blur; you still see every effect.',
        '战甲的波纹、透镜和尾迹的质量。AUTO 按显卡实际用时自动升降。LOW 用一半分辨率绘制，去掉辉光、光线弯曲和动态模糊，但每种效果都还看得见。',
        'スーツの波紋、レンズ、航跡の品質。AUTO は GPU の所要時間で自動調整します。LOW は半分の解像度で描き、グロー、光の屈曲、モーションブラーを省きますが、どの効果も見えます。',
        'Качество волн, линз и следов костюмов. AUTO подстраивается по времени работы видеокарты. LOW рисует в половинном разрешении без свечения, искривления света и размытия, но все эффекты остаются видны.'),
    'mio_icif.configuration.motion_blur': v('Flight motion blur', '飞行动态模糊', '飛行のモーションブラー', 'Размытие в полёте'),
    'mio_icif.configuration.motion_blur.tooltip': v(
        'Motion blur in Special Maneuver Mode (0 = off, 1 = default). Your own suit and the middle of the picture stay sharp.',
        '特殊机动模式下的动态模糊（0 = 关闭，1 = 默认）。自己的战甲和画面中央保持清晰。',
        '特殊機動モードのモーションブラー（0 = オフ、1 = 標準）。自分のスーツと画面中央は鮮明なままです。',
        'Размытие в режиме особого манёвра (0 — выкл., 1 — обычное). Ваш костюм и центр экрана остаются чёткими.'),
    'mio_icif.configuration.warp_post': v('Bent light', '光线弯曲', '光の屈曲', 'Искривление света'),
    'mio_icif.configuration.warp_post.tooltip': v(
        'The suit bends the picture: fields, blinks and the slipstream work as lenses, fast flight draws the world together and turns it blue ahead. Works with shader packs. Also used by the slash arts of the collab blades (there only without a shader pack).',
        '战甲让画面弯曲：力场、跃迁和滑流像透镜一样折射，高速飞行时前方的世界收拢并变蓝。使用光影包时同样有效。联动刀的拔刀技也用这个开关（拔刀技的画面效果仅在不用光影包时显示）。',
        'スーツが映像を曲げます。フィールド、ブリンク、スリップストリームはレンズのように働き、高速飛行では前方の世界が集まって青くなります。シェーダーパックでも有効です。コラボ刀の奥義にも使います（こちらはシェーダーなしのときだけ）。',
        'Костюм искривляет изображение: поля, скачки и поток работают как линзы, а на скорости мир впереди сжимается и синеет. Работает с шейдерами. Также для приёмов клинков (там только без шейдеров).'),
    'mio_icif.configuration.vapor_effects': v('Spray and dust', '水花与扬尘', '水しぶきと砂塵', 'Брызги и пыль'),
    'mio_icif.configuration.vapor_effects.tooltip': v(
        'Low flight in Special Maneuver Mode raises spray from water and dust from the ground.',
        '特殊机动模式低空飞行时，掠过水面会扬起水花，掠过地面会扬起尘土。',
        '特殊機動モードの低空飛行で、水面からしぶき、地面から砂塵が上がります。',
        'Низкий полёт в режиме особого манёвра поднимает брызги с воды и пыль с земли.'),
    'mio_icif.configuration.vapor_intensity': v('Spray and dust amount', '水花与扬尘的量', '水しぶきと砂塵の量', 'Количество брызг и пыли'),
    'mio_icif.configuration.vapor_intensity.tooltip': v(
        'How much spray and dust low flight raises. Default 1.0.',
        '低空飞行扬起的水花和尘土有多少。默认 1.0。',
        '低空飛行で上がるしぶきと砂塵の量。標準は 1.0。',
        'Сколько брызг и пыли поднимает низкий полёт. По умолчанию 1.0.'),
    'mio_icif.configuration.dynamic_chase_cam': v('Chase camera', '追拍镜头', '追跡カメラ', 'Камера погони'),
    'mio_icif.configuration.dynamic_chase_cam.tooltip': v(
        'Third person in Special Maneuver Mode: the camera falls behind on a boost and catches up, stands off the middle in turns and runs up when you brake. It trembles only before the barrier and near the ground (0 = off, 1 = default, 2 = strong).',
        '特殊机动模式第三人称：推进时镜头被甩在后面再追上，转弯时让到外侧，急停时冲近。只在突破前和贴近地面时抖动（0 = 关闭，1 = 默认，2 = 强）。',
        '特殊機動モードの三人称視点：ブーストで置いていかれて追いつき、旋回で外側へずれ、急停止で近づきます。揺れるのは突破の直前と地面近くだけです（0 = オフ、1 = 標準、2 = 強）。',
        'Вид от третьего лица в режиме особого манёвра: камера отстаёт при ускорении и догоняет, в поворотах уходит наружу, при торможении приближается. Дрожит только перед барьером и у земли (0 — выкл., 1 — обычно, 2 — сильно).'),
    # the visor
    'mio_icif.configuration.hud_tone': v('Visor tone', '面甲色调', 'バイザーの色調', 'Тон визора'),
    'mio_icif.configuration.hud_tone.tooltip': v(
        'Colour of the calm part of the visor. FIELD is cold white and blue. Warnings stay amber and red in every tone.',
        '面甲平静时的颜色。FIELD 为冷白与蓝。无论哪种色调，警告都保持琥珀色和红色。',
        '平常時のバイザーの色。FIELD は冷たい白と青。どの色調でも警告は琥珀と赤のままです。',
        'Цвет визора в спокойном состоянии. FIELD — холодный белый и синий. Предупреждения всегда янтарные и красные.'),
    'mio_icif.configuration.hud_density': v('Visor detail', '面甲信息量', 'バイザーの情報量', 'Подробность визора'),
    'mio_icif.configuration.hud_density.tooltip': v(
        'How much the visor shows by itself. QUIET: danger and what just changed. ADAPTIVE: what matters now. FULL: everything, always.',
        '面甲主动显示多少内容。QUIET：只显示危险和刚变化的数值。ADAPTIVE：显示当前重要的内容。FULL：始终显示全部。',
        'バイザーが自分から表示する量。QUIET：危険と変化したばかりの値だけ。ADAPTIVE：今重要なもの。FULL：常にすべて。',
        'Сколько визор показывает сам. QUIET: опасность и то, что только что изменилось. ADAPTIVE: то, что важно сейчас. FULL: всё и всегда.'),
    'mio_icif.configuration.hud_scale': v('Visor size', '面甲大小', 'バイザーの大きさ', 'Размер визора'),
    'mio_icif.configuration.hud_scale.tooltip': v(
        'Size of the visor. It does not follow the GUI scale.',
        '面甲界面的大小，不随 GUI 缩放改变。',
        'バイザー表示の大きさ。GUI スケールには従いません。',
        'Размер визора. Не зависит от масштаба интерфейса.'),
    'mio_icif.configuration.hud_opacity': v('Visor strength', '面甲亮度', 'バイザーの濃さ', 'Яркость визора'),
    'mio_icif.configuration.hud_opacity.tooltip': v(
        'How strong the visor is drawn.', '面甲界面显示得多明显。', 'バイザー表示の濃さ。', 'Насколько ярко рисуется визор.'),
    'mio_icif.configuration.hud_motion': v('Visor sway', '面甲惯性', 'バイザーの慣性', 'Инерция визора'),
    'mio_icif.configuration.hud_motion.tooltip': v(
        'How much the visor swings behind your turns. 0: it stands still.',
        '转头和加减速时面甲界面滞后摆动的幅度。0 = 完全不动。',
        '視点の旋回や加減速に遅れてバイザー表示が揺れる量。0 で静止します。',
        'Насколько визор отстаёт при поворотах. 0 — стоит неподвижно.'),
    'mio_icif.configuration.show_compass.tooltip': v(
        'Show the heading tape in the detail view.', '在详细视图中显示航向带。', '詳細表示に方位テープを表示します。', 'Показывать полосу курса в подробном виде.'),
    'mio_icif.configuration.quantum_hud.tooltip': v(
        'Coherence, processing load, action keys and running actions of the quantum core.',
        '量子核心的相干度、算力占用、行动键和正在运行的行动。',
        '量子コアのコヒーレンス、演算負荷、アクションキー、実行中のアクション。',
        'Когерентность, загрузка, клавиши действий и текущие действия квантового ядра.'),
    'mio_icif.configuration.squad_hud.tooltip': v(
        'The list of your Wingmen, signs on those in view and arrows to those out of view.',
        '僚机列表、视野内僚机的标记，以及指向视野外僚机的箭头。',
        '僚機の一覧、視界内の僚機の印、視界外の僚機への矢印。',
        'Список ведомых, метки на видимых и стрелки к тем, кто вне поля зрения.'),
    'mio_icif.configuration.visor_boot.tooltip': v(
        'The visor comes on with a front of light that runs out from the middle, and the suit checks itself. Off: it is there at once.',
        '面甲开启时，光从中央向外扫开，战甲执行自检。关闭：立即显示。',
        'バイザー起動時に光が中央から外へ広がり、スーツが自己診断を行います。オフ：すぐに表示。',
        'Визор включается волной света от центра, костюм проводит самопроверку. Выкл: сразу на месте.'),
    'mio_icif.configuration.decoherence_glitch.tooltip': v(
        'While the quantum core decoheres, the visor blurs, slips and doubles. Off: a calm warning.',
        '量子核心退相干时，面甲界面变糊、错位并出现重影。关闭：仅平静的警告。',
        '量子コアのデコヒーレンス中、バイザー表示がぼやけ、ずれて二重になります。オフ：控えめな警告のみ。',
        'При декогеренции квантового ядра визор размывается, сдвигается и двоится. Выкл: только спокойное предупреждение.'),
    'screen.mio_icif.hud_layout': v('Visor', '面甲界面', 'バイザー表示', 'Визор'),
    'screen.mio_icif.hud_layout.hint': v(
        'Drag a part to move it. Scroll on the holomap to change its size.', '拖动任一部分即可移动；在全息地图上滚动滚轮可调整大小。',
        '各部をドラッグして移動。ホロマップ上でスクロールすると大きさが変わります。', 'Перетаскивайте части. Колесо над голокартой меняет её размер.'),
    'screen.mio_icif.hud_layout.messages': v('Messages', '消息', 'メッセージ', 'Сообщения'),
    'screen.mio_icif.hud_layout.squad': v('Squad', '编队', '編隊', 'Отряд'),
    'screen.mio_icif.hud_layout.holomap': v('Holomap', '全息地图', 'ホロマップ', 'Голокарта'),
    'screen.mio_icif.hud_layout.ballistic': v('Ballistics', '弹道', '弾道', 'Баллистика'),
    'screen.mio_icif.hud_layout.density.quiet': v('Quiet', '安静', '静か', 'Тихо'),
    'screen.mio_icif.hud_layout.density.adaptive': v('Adaptive', '自适应', '適応', 'По ситуации'),
    'screen.mio_icif.hud_layout.density.full': v('Full', '全部', 'すべて', 'Всё'),
    'screen.mio_icif.hud_layout.density.quiet.tip': v(
        'Only danger and what just changed.', '只显示危险和刚变化的数值。', '危険と変化したばかりの値だけ。', 'Только опасность и то, что изменилось.'),
    'screen.mio_icif.hud_layout.density.adaptive.tip': v(
        'What matters now; the rest steps back.', '显示当前重要的内容，其余自动退后。', '今重要なものを表示し、残りは退きます。', 'То, что важно сейчас; остальное отступает.'),
    'screen.mio_icif.hud_layout.density.full.tip': v(
        'Everything, always.', '始终显示全部。', '常にすべて表示。', 'Всё и всегда.'),
    'screen.mio_icif.hud_layout.tone.field': v('Field', '相干', 'フィールド', 'Поле'),
    'screen.mio_icif.hud_layout.tone.green': v('Green', '绿', '緑', 'Зелёный'),
    'screen.mio_icif.hud_layout.tone.amber': v('Amber', '琥珀', '琥珀', 'Янтарный'),
    'screen.mio_icif.hud_layout.tone.cyan': v('Cyan', '青', 'シアン', 'Голубой'),
    'hud.mio_icif.msg.energy.detail': v('%s%%', '%s%%', '%s%%', '%s%%'),
    'hud.mio_icif.gauge.reserve': v('Reserve', '储备', '予備', 'Резерв'),
    'hud.mio_icif.gauge.heat': v('Heat', '热量', '熱', 'Нагрев'),
    'hud.mio_icif.gauge.vent': v('Venting', '散热中', '放熱中', 'Сброс тепла'),
    'hud.mio_icif.gauge.coherence': v('Coherence', '相干', 'コヒーレンス', 'Когерентность'),
    'hud.mio_icif.gauge.decoherent': v('Decoherent', '退相干', 'デコヒーレンス', 'Декогеренция'),
    'hud.mio_icif.gauge.load': v('Load', '算力', '演算負荷', 'Загрузка'),
    'hud.mio_icif.gauge.saturated': v('Saturated', '算力饱和', '演算飽和', 'Перегрузка'),
    'hud.mio_icif.gauge.energy': v('Energy', '能量', 'エネルギー', 'Энергия'),
    'hud.mio_icif.intent.det': v('Detonates', '即将爆炸', '爆発寸前', 'Взрывается'),
    'hud.mio_icif.intent.fire': v('Fires', '即将开火', '発射寸前', 'Стреляет'),
    'hud.mio_icif.intent.beam': v('Beam', '光束锁定', 'ビーム照準', 'Луч'),
    'hud.mio_icif.intent.cast': v('Casts', '施法', '詠唱', 'Колдует'),
    'hud.mio_icif.intent.dive': v('Dives', '俯冲', '急降下', 'Пикирует'),
    'hud.mio_icif.intent.aim': v('Aims', '瞄准', '照準', 'Целится'),
    'hud.mio_icif.intent.aggro': v('Enraged', '激怒', '激怒', 'В ярости'),
    'hud.mio_icif.intent.atk': v('Strikes', '出击', '攻撃', 'Бьёт'),
    'hud.mio_icif.intent.engage': v('Closes in', '逼近', '接近', 'Сближается'),
    'hud.mio_icif.sight.on_target': v('On target', '命中', '命中', 'В цель'),
    'hud.mio_icif.sight.far': v('Out of reach', '射程外', '射程外', 'Далеко'),
    'hud.mio_icif.sight.ready': v('Ready', '就绪', '準備完了', 'Готов'),
    'hud.mio_icif.sight.draw': v('Charging', '蓄力中', 'チャージ中', 'Заряд'),
    'hud.mio_icif.sight.time': v('Time', '用时', '時間', 'Время'),
    'hud.mio_icif.sight.drop': v('Drop', '下坠', '落差', 'Падение'),
    'hud.mio_icif.sight.lock': v('Locks', '锁定', 'ロック', 'Захват'),
    'hud.mio_icif.sight.evade': v('Evade', '规避', '回避', 'Уклон'),
    'hud.mio_icif.sight.run': v('Run %s m', '撤离 %s 米', '%s m 退避', 'Беги %s м'),
    'hud.mio_icif.telemetry.live': v('Live', '通电', '通電中', 'Под током'),
    'hud.mio_icif.telemetry.idle': v('Idle', '空闲', '待機', 'Без тока'),
    'hud.mio_icif.telemetry.over': v('Overload', '过载', '過負荷', 'Перегруз'),
    # options of the nano suit that never had a name
    'mio_icif.configuration.suit_visuals': v('Suit looks', '战甲外观', 'スーツの外観', 'Вид костюма'),
    'mio_icif.configuration.nano_suit': v('Nano suit', '纳米套装', 'ナノスーツ', 'Нанокостюм'),
    'mio_icif.configuration.nano_hud': v('Nano core HUD', '纳米核心 HUD', 'ナノコア HUD', 'HUD наноядра'),
    'mio_icif.configuration.nano_hud.tooltip': v(
        'Reserve, heat, action keys and running actions of the nano core.', '纳米核心的储备、热量、行动键和正在运行的行动。',
        'ナノコアの予備、熱、アクションキー、実行中のアクション。', 'Резерв, нагрев, клавиши действий и текущие действия наноядра.'),
    'mio_icif.configuration.nano_refraction': v('Camouflage bends light', '光学迷彩折射', '光学迷彩の屈折', 'Преломление камуфляжа'),
    'mio_icif.configuration.nano_refraction.tooltip': v(
        'The cells of the optical camouflage bend what is behind the body. Off: only the light of the cells shows.',
        '光学迷彩的元胞折射身体背后的景物。关闭：只显示元胞的光。', '光学迷彩のセルが体の背後の景色を屈折させます。オフ：セルの光だけを表示。',
        'Ячейки оптического камуфляжа преломляют то, что за телом. Выкл: видно только свечение ячеек.'),
    'mio_icif.configuration.nano_fx_intensity': v('Nano effect strength', '纳米特效强度', 'ナノエフェクトの強さ', 'Сила наноэффектов'),
    'mio_icif.configuration.nano_hf_jitter': v('High-frequency jitter', '高频抖动', '高周波の震え', 'Высокочастотная дрожь'),
    'mio_icif.configuration.weapons': v('Weapons', '武器', '武器', 'Оружие'),
    'mio_icif.configuration.sound': v('Sound', '声音', 'サウンド', 'Звук'),
    # words of the slots beside the hotbar
    'hud.mio_icif.deny.no_unit': v('No unit', '无单元', 'ユニットなし', 'Нет модуля'),
    'hud.mio_icif.deny.charging': v('Charging', '蓄能中', 'チャージ中', 'Заряжается'),
    'hud.mio_icif.skill.ready': v('Ready', '就绪', '準備完了', 'Готов'),
    'hud.mio_icif.skill.standby': v('Standby', '待机', '待機', 'Ожид.'),
    'hud.mio_icif.msg.blast.detail.untimed': v('%1$s · %2$s m · armed', '%1$s · %2$s 米 · 已布设', '%1$s · %2$s m · 設置済み', '%1$s · %2$s м · установлен'),
    'hud.mio_icif.msg.blast.inside.untimed': v('In radius · %1$s · armed', '在范围内 · %1$s · 已布设', '範囲内 · %1$s · 設置済み', 'В радиусе · %1$s · установлен'),
    # options that mean something else now
    'mio_icif.configuration.quantum_fx_intensity': v('Light of the suits', '战甲光效强度', 'スーツの光の強さ', 'Сила света костюмов'),
    'mio_icif.configuration.quantum_fx_intensity.tooltip': v(
        'Strength of the quantum actions, of maneuver flight and its wake, of the pattern on the armour and of the thrusters. 0 = none of it.',
        '量子行动、机动飞行及其尾迹、装甲表面图案和推进器光效的强度。0 = 全部关闭。',
        '量子アクション、機動飛行とその航跡、装甲表面の模様、スラスターの光の強さ。0 = すべてオフ。',
        'Сила света квантовых действий, манёвренного полёта и его следа, узора на броне и двигателей. 0 = всё выключено.'),
    'mio_icif.configuration.photon_fx': v('Shield on the body', '身体上的护盾效果', '体のシールド効果', 'Щит на теле'),
    'mio_icif.configuration.photon_fx.tooltip': v(
        'The front of light where the deflector throws a shot back, and the shield points that break and that come back.',
        '偏转器弹开攻击处的光波，以及护盾值破裂和恢复时的效果。',
        'ディフレクターが攻撃を弾いた場所の光の波と、シールド値が破れるとき、戻るときの効果。',
        'Фронт света там, где дефлектор отбрасывает выстрел, а также разрушение и возвращение щита.'),
    'mio_icif.configuration.hit_ripple.tooltip': v(
        'A blow sends a wave over powered armour from where it was hit: squares on basic electric armour, cells on nano suits, interference on quantum suits. When the Armory locks the last piece, the suit boots.',
        '电力装甲挨打时，一道波从受击点沿表面扩散：基础电力装甲是方格，纳米套装是六角元胞，量子套装是干涉条纹。武装库扣上最后一个部件时套装启动。',
        '電力装甲が攻撃を受けると、被弾点から表面に波が広がります。基本の電動装甲は四角い格子、ナノスーツは六角セル、量子スーツは干渉縞です。武装庫が最後のパーツを固定するとスーツが起動します。',
        'Удар пускает волну по силовой броне от места попадания: квадраты на простой электроброне, ячейки на нанокостюме, интерференция на квантовом. Когда арсенал фиксирует последнюю деталь, костюм запускается.'),
    'mio_icif.configuration.motion_fx.tooltip': v(
        'In normal mode, also seen on other players: the standing waves under the thrusters of a jetpack, the wave of a boost jump and of a hard landing, the threads of light of the sprint. In first person also the streaks at the rim of the view in fast flight.',
        '普通模式下（其他玩家也能看到）：喷气背包喷口下的驻波、强化跳跃和重落地时地面的波、疾跑时拖出的光丝。第一人称高速飞行时，画面边缘的流线也用这个开关。',
        '通常モードでは（他のプレイヤーにも見えます）：ジェットパックの噴射口の下の定在波、ブーストジャンプと強い着地で地面に広がる波、ダッシュの光の糸。一人称の高速飛行で画面の端を流れる線もこの設定に従います。',
        'В обычном режиме (видно и другим игрокам): стоячие волны под соплами ранца, волна по земле при усиленном прыжке и жёстком приземлении, нити света при беге. От первого лица также полосы по краю обзора в быстром полёте.'),
}

REMOVE = [
    'mio_icif.configuration.palette', 'mio_icif.configuration.palette.tooltip', 'screen.mio_icif.hud_layout.status',
    'screen.mio_icif.hud_layout.telemetry', 'screen.mio_icif.hud_layout.blast', 'hud.mio_icif.status.ok', 'hud.mio_icif.status.messages',
    'hud.mio_icif.detail.energy', 'hud.mio_icif.detail.flight', 'hud.mio_icif.detail.idle', 'hud.mio_icif.flight.speed', 'hud.mio_icif.flight.alt',
    'hud.mio_icif.flight.tag', 'hud.mio_icif.flight.thrust', 'hud.mio_icif.flight.lock', 'hud.mio_icif.quantum.coherence',
    'hud.mio_icif.quantum.decoherent', 'hud.mio_icif.quantum.bandwidth', 'hud.mio_icif.quantum.saturated', 'hud.mio_icif.quantum.combo',
    'hud.mio_icif.quantum.phase', 'hud.mio_icif.quantum.field', 'hud.mio_icif.quantum.dilation', 'hud.mio_icif.quantum.out_of_phase',
    'hud.mio_icif.nano.reserve', 'hud.mio_icif.nano.heat', 'hud.mio_icif.nano.vent', 'hud.mio_icif.nano.recon', 'hud.mio_icif.nano.camo',
    'hud.mio_icif.nano.mesh', 'hud.mio_icif.nano.overheat', 'hud.mio_icif.nano.hf_sync', 'hud.mio_icif.holo.title',
    'hud.mio_icif.skill.active', 'hud.mio_icif.nano_bow.ready', 'hud.mio_icif.nano_bow.locked',
    'hud.mio_icif.nano_bow.steady', 'hud.mio_icif.suitup.locked', 'hud.mio_icif.suitup.online',
]


def main():
    bad = 0
    for lang in LANGS:
        path = os.path.join(LANG, lang + '.json')
        raw = open(path, 'rb').read()
        eol = '\r\n' if b'\r\n' in raw else '\n'
        data = json.loads(raw.decode('utf-8-sig'), object_pairs_hook=OrderedDict)
        mine = {k: t[lang] for k, t in KEYS.items() if lang in t}
        if CHECK:
            stray = [k for k, t in mine.items() if '%' in re.sub(r'%(?:\d+\$)?([A-Za-z%]|$)', '', t)]
            bad += len(stray)
            if stray:
                print(lang, 'stray %:', stray)
            wrong = [k for k, t in mine.items() if data.get(k) != t]
            left = [k for k in REMOVE if k in data]
            bad += len(wrong) + len(left)
            print(lang, 'missing or different:', len(wrong), wrong[:5], 'still present:', len(left), left)
            continue
        removed = sum(1 for k in REMOVE if data.pop(k, None) is not None)
        for key, t in mine.items():
            data[key] = t
        text = json.dumps(data, indent=2, ensure_ascii=False) + '\n'
        with open(path, 'wb') as f:
            f.write(text.replace('\n', eol).encode('utf-8'))
        print(lang, 'keys set:', len(mine), 'removed:', removed)
    if CHECK and bad:
        sys.exit(1)


if __name__ == '__main__':
    main()
