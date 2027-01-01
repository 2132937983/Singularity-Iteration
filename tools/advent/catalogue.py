#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
"""What every thing in the hand is, how it works and what it shows: docs/dev/advent/arsenal.md and the list of the demo page come from here.
Usage: python3 tools/advent/catalogue.py [--check]. It fails when a model has no line, or a line has no model."""
import json, pathlib, sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
ASSETS = ROOT / 'src/main/resources/assets/mio_icif'
# id | scene of the lab that shows it best | 定位 | 原理 | 动作 | 外观与特殊表现
TABLE = '''
# 手动工具
item_tool_bronze_pickaxe|work|起步采矿|两个尖端把一次挥击的能量集中到很小的面上|单手挥动，越重收得越慢|白蜡木柄、皮革缠握、青铜铸头；镐尖向两端收薄
item_tool_bronze_axe|work|起步伐木|楔形刃把纤维向两侧推开|同上，斧面竖直切入|宽刃、柄端金属帽
item_tool_bronze_shovel|work|挖掘松土|薄铲面切入，靠柄的长度撬起|同上，铲面向前送|微弯的铲面
item_tool_bronze_hoe|work|开垦农田|横刃贴地拉动|同上，向身前拉|横向薄刃
item_tool_bronze_sword|swing|起步近战|直刃，重心靠近护手|正手、反手交替，连击时相反方向收刀|短护手、铸造中脊；没有能量，也就没有剑光
item_tool_hammer|work|把锭锻成板|重锤头储存动能，在接触时一次放出|单手抡下，锤头最重，余摆最长|方形锤头穿过木柄
item_tool_cutter|work|剪板、剪线|两片刃绕一个销轴，长柄换短刃的力|两柄张开再合拢，上下刃对剪|橡胶长柄、短刃
item_tool_wrench|work|拆装机器|活动钳口由蜗杆推动，夹住六角|拧动时钳口收紧，蜗杆跟着转|青铜色机身，可动的钳口与蜗杆
item_tool_wooden_treetap|work|取橡胶树脂|木管敲进树皮，树脂沿斜面流出|向前压入，龙头转开|整木车制，龙头可转
item_weeding_trowel|work|清除杂草|两齿叉住根部，一撬带出|向前插入再上挑|橡胶短柄、两齿
item_painter|work|给线缆和机器上色|滚筒带漆，滚过表面|向前推滚，滚筒真的转|滚筒按颜色染色；16 色共用一个模型
item_cf_sprayer|work|喷出建筑泡沫|罐内高压把泡沫推出喷口|扣扳机，阀杆跟着压下|白色喷枪、下置泡沫罐、喇叭口
item_toolbox|toggle|随身携带工具|箱盖两侧分开，里面的格子是真的栏位|打开界面时箱盖左右张开，关上就合拢|橙色双开盖
item_toolbox_x|toggle|更大的工具箱|同上|同上|加固的金属包角
item_contain_ment_box|toggle|隔离放射性物品|厚壁吸收辐射，盖子压住密封圈|打开界面时盖子掀起|铅灰厚壁、辐射标记，内壁有绿光
# 电动工具
item_tool_iron_driller|work|电动采矿|电机经齿轮箱带动麻花钻，碎屑沿螺旋槽排出|双手端握，工作时向前顶并随转速震动|橙色机壳、碳刷散热槽、四格电量灯；挖石头时钻头发热变红并迸火星
item_tool_diamond_driller|work|中级采矿|钻石刃口承受更高压强|同上，起转更慢、更沉|青色钻石刃；扩大范围时三条扩孔臂张开
item_tool_iridium_driller|work|高级采矿|三个锥形牙轮各自转动，像石油钻头一样压碎岩石|同上，最重，起转 0.42 秒|三牙轮钻头、侧把手；扩孔臂张到与挖掘范围一致
item_tool_iron_chainsaw|work|伐木|链条沿导板循环，每个齿切下一点|双手端握，链条真的沿导板跑|护手板、链条；砍整棵树时框出会倒下的原木
item_tool_iron_hoe|work|成片开垦|旋耕刀辊切碎表土|双手推动，刀辊旋转|前置刀辊；框出会开垦的范围
item_tool_wrench_elc|work|快速拆装机器|电机经减速器带动套筒|单手抵住，套筒转动|套筒头，起停很快
item_tool_treetap_elc|work|快速取树脂|小泵抽吸，不再靠重力|单手抵住，钻头转、泵杆往复|琥珀色的树脂窗
item_electric_fishing_rod|use|自动控线钓鱼|电机收线，竿身储存弹性|甩竿时竿身先弯后弹直，收线时线轮转|四节竿身会弯；鱼线从画出来的竿尖开始
item_electric_lighter|toggle|放置光源|电弧点亮气体|单手扣动，枪口亮一下|枪形，透明灯管
item_obscurator|toggle|复制方块外观|六片光圈控制进光，记录各面的颜色|双手举起，光圈张开再收拢|六片可动光圈叶片
item_tool_power_unit|work|电动工具的动力部分|电机、齿轮箱和电池在一个壳里|单手拿着|裸露的输出轴，和成品钻头同一套机壳
item_tool_power_unit_small|work|小型电动工具的动力部分|同上，功率更小|同上|较短的机壳
# 近战
item_tool_nanosaber|swing|高能近战|五片碳板平时叠在剑柄里，通电后逐片推出锁止；刃口的碳膜把电能变成切断化学键的热|开启时剑片依次弹出；正手反手交替；命中时顿约 0.05 秒|关闭时是一截带护口的柄；剑光沿剑尖走过的路画出，绿色
item_tool_quantum_sword|swing|最高级近战|一把剑同时在几个位置，相干约束把它们压在一条直线上|开启时前后各三片靠拢成一把|剑片之间有细缝和光；普通为蓝，超频为红
item_tool_steel_shield|toggle|正面防护|两翼展开后把冲击分到整面和双臂|平时折叠拿着；举起时两翼甩开锁止；挡住攻击时被顶回一下|防爆盾，观察窗正好在眼前
# 远程
item_tool_laser_miner|shoot|远距采矿，10 种模式|泵浦镜管里的激光棒，前端转轮带十枚透镜|双手端握；换模式时转轮转到对应透镜|橙色机壳；模式不同，枪口光的颜色和粗细不同
item_tool_electric_rifle|shoot|基础远程|一级线圈沿枪管加速并约束能量团|双手端握；滑架随每次射击后退再复位|白色枪身、四段线圈灯，滑架连射后发热变红
item_tool_advanced_electric_rifle|shoot|进阶远程|两级线圈接力加速|双手端握；滑架随每次射击后退再复位|多一级线圈和三段蓝色电容灯
item_tool_tactical_laser_rifle|shoot|高级远程，可近战|三级线圈；铱刺刀兼作散热梁|双手端握；连射发热后两侧散热片张开，冷却后收回|深色枪身、铱刺刀、蓝色光束
item_tool_electric_plasma_gun|shoot|等离子弹丸|气体在两个磁环之间加热，从前端放出|三个磁环依次收紧|枪口有磁约束环，绿色弹丸
item_tool_plasma_launcher|shoot|重型等离子|炮管上的磁环后退，把电荷压在一起，再随弹丸前冲|四个磁环压缩、释放，机身最沉|银色炮身；预热时光流向炮口
item_tool_tachyon_disruptor|shoot|量子远程|没有东西被推出去：两个光环反向旋转，直到中间的晶体响应，目标处的束缚被解除|光环反转加速，晶体亮起|晶体悬在两环之间，紫色
item_tool_plasma_air_cannon|use|范围击退|把空气在四片导流片之间电离，再整团推出|蓄力时导流片张开、风扇加速|空气冲击沿真实的伤害锥推进
item_tool_rocket_launcher|shoot|重型爆炸|两端开口的发射管，推力由后喷抵消|几乎不后坐；射击后后膛摆开，下一发滑入|瞄具、可见的待发火箭；向后喷火和烟
item_tool_nano_bow|use|无声远程，6 种模式|两叠碳片合成一根弹簧；弦是两端之间的光|拉弓时弓臂弯曲，弦跟着弓臂走，箭在弦上长出来|青色的光弦；模式不同，箭的形状不同
item_rocket|toggle|火箭筒弹药|固体燃料，尾翼稳定|单手拿着|红头白身；飞出去的就是这一枚，绕自身旋转
item_dynamite|toggle|爆破|引信引爆|投掷时翻滚，落地侧躺|引信冒火星
item_sticky_dynamite|toggle|贴附爆破|外壳带粘胶|同上，粘在碰到的面上|白色胶带缠绕
# 仪器
item_tool_meter|toggle|测量电网、流体、热|表笔取样，线圈带动指针|两支表笔伸出|指针会摆，红蓝表笔
item_tool_area_scanner|toggle|扫描一片区域|天线发射脉冲，按回波时间成像|双手平端，天线竖起|折叠天线、黄色屏幕
item_tool_windmeter|toggle|测风|三个风杯把风速变成转速|举起后风杯转，停得很慢|三杯风速计
item_geomagnetic_detector|toggle|找地磁异常|磁针随磁场偏转|单手平端，磁针摆动|圆形表盘
item_tool_od_scanner|toggle|扫描附近矿物|一支探杆接收回波|双手平端，扫描线划过屏幕|黄色机身、一支红头探杆
item_tool_ov_scanner|toggle|更大范围扫描矿物|三支探杆，多出的每支多听一段距离|同上，探杆依次伸出|橙色机身、三支探杆
item_crop_analyzer|toggle|分析作物|两个夹片夹住叶片，光谱仪读取|夹片张开再夹住|绿色屏幕，夹片有灯
item_electric_wireless_manager|toggle|管理无线供电|短天线收发授权信号|按下按键，状态灯变化|红绿两个状态灯
item_tesu_connector|toggle|连接两台 TESU|同上，信号带配对编码|同上|紫色屏幕和天线头
item_electric_nutrition_supply|toggle|自动进食|把食物分解成营养液|单手拿着，指示灯亮起|两个出口、绿色标记
item_electric_first_aid_life_support|toggle|清除负面效果|监测并给药|同上|红色十字、一个注射头
item_electric_force_field_generator|toggle|吸收伤害|两个环产生一层薄场|单手拿着，两环朝相反方向慢转|六角形琥珀色标记
# 遥控器与卡片
item_freq|toggle|远程操作设备|短波频道配对|按键，状态灯逐个亮|绿色字符屏
item_remote|toggle|引爆炸药|压下手柄带动小发电机，电流沿线到雷管|双手，手柄压到底|起爆器造型，T 形手柄真的下压
item_armory_remote|toggle|召唤战甲和僚机|向配对的武装库发送召唤编码|两侧翼片弹开露出天线|六个按钮灯对应六套装备
item_portable_futures_trader|toggle|随身交易|连接交易所的终端|双手端着|红绿走势线
item_settings_card|toggle|复制机器设置|芯片写入设置|单手拿着|青色触点
item_reactor_config_card|toggle|保存反应堆布局|芯片写入布局|同上|绿色格子就是布局
item_id_card|toggle|身份授权|芯片写入身份|同上|照片和条码
item_reactor_blackbox|toggle|记录反应堆事故|厚壳里的固态存储|同上，较沉|橙红加固外壳
item_intelligence|toggle|高级设备的运算核心|多核并行，各核状态灯独立|双手端着|多点闪烁的红灯
item_modify|toggle|给作物授粉|金属环蘸取花粉|单手拿着，向前点|细长的环，三色花粉
'''


def rows():
    group, out = '', []
    for line in TABLE.strip().splitlines():
        if line.startswith('#'):
            group = line[1:].strip()
            continue
        cells = line.split('|')
        assert len(cells) == 6 and all(cells), line
        out.append([group] + cells)
    for i, r in enumerate(out):      # "as above" is for who writes the table, not for who looks one thing up
        for k in range(4, 6):
            if r[k].startswith('同上'):
                r[k] = out[i - 1][k].split('，')[0] + r[k][2:] if len(r[k]) > 2 else out[i - 1][k]
    return out


def names():
    lang = json.loads((ASSETS / 'lang/zh_cn.json').read_text(encoding='utf-8'))
    return {k.split('.')[-1].split('/')[-1]: v for k, v in lang.items() if k.startswith('item.mio_icif.')}


def faces(name):
    d = json.loads((ASSETS / f'handheld/{name}.json').read_text(encoding='utf-8'))
    return len(d['groups']), sum(len(g.get('solids', [])) for g in d['groups']), d['hold'].get('hands', 1)


def page():
    title, known = names(), rows()
    out = ['# 手持工具与武器覆盖清单', '', '由 `python3 tools/advent/catalogue.py` 生成，不要手改。', '',
           f'审计了模组里全部可以拿在手里使用的物品，重做 {len(known)} 件；滚筒刷的 16 种颜色共用一个模型，按 1 件计。', '',
           '“活动组”是模型里能单独运动的部分，“实体”是组成它的凸多面体数量，两者都从模型文件读出。', '']
    group = ''
    for g, name, scene, role, how, moves, looks in known:
        if g != group:
            group = g
            out += [f'## {g}', '', '| 物品 | 定位 | 工作原理 | 使用动作 | 外观与特殊表现 | 手 | 活动组 | 实体 |', '|---|---|---|---|---|---|---|---|']
        n, solids, hands = faces(name)
        shown = '滚筒刷（16 色）' if name == 'item_painter' else title[name]
        out.append(f'| {shown} | {role} | {how} | {moves} | {looks} | {"双手" if hands == 2 else "单手"} | {n} | {solids} |')
        if name == [r[1] for r in known if r[0] == g][-1]:
            out.append('')
    return '\n'.join(out + ['## 没有重做的物品', '',
        '- **三把联动刀**（拔刀剑模组提供）：外形、动作和音效由对方模组绘制，保持原样；它们的飞行投送走同一套流程。',
        '- **车削刀具、MFSU 升级组件、除草剂、调试物品和消耗品**：没有握持使用的动作，仍是原版的平面物品。',
        '- **机器、线缆和方块**：不属于手持装备，外观由 GENESIS 系列负责。', ''])


if __name__ == '__main__':
    have = {p.stem for p in (ASSETS / 'handheld').glob('*.json')}
    listed = [r[1] for r in rows()]
    assert len(listed) == len(set(listed)) and set(listed) == have, (have - set(listed), set(listed) - have)
    to = ROOT / 'docs/dev/advent/arsenal.md'
    if '--check' in sys.argv:
        sys.exit(0 if to.is_file() and to.read_text(encoding='utf-8') == page() else 'docs/dev/advent/arsenal.md is out of date')
    to.parent.mkdir(parents=True, exist_ok=True)
    to.write_text(page(), encoding='utf-8')
    print(len(listed), 'things')
