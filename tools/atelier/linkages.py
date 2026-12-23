# SPDX-License-Identifier: Apache-2.0
"""Mounted loadouts and joint travel using the shipped quads. No capture, HUD or game lighting."""
import argparse
from pathlib import Path
import math
from PIL import Image, ImageDraw
from module_plates import put, PALETTES, INK, GREY
import panel_state as ps
import preview as p

def shots(tier, slot, ids, angle, origin, span):
    return tier, slot, tuple(ids.split()), angle, origin, span

# Two mating surfaces may face away from each other. Frame the moving interlock in that case.
COMBOS = [
    ('下肢传动', '肌纤维的传力扣接入膝部发电机', shots('nano','legs','myofiber kinetic_generator',(12,7),(0,16,-3),8.1)),
    ('热管理管路', '热调节膜与三层散热片共用供回管', shots('nano','chest','heat_sink_fins thermoregulator',(-163,7),(-2.7,3.9,4.45),7.8)),
    ('双层迷彩', '光学迷彩与热迷彩在腹部接通', shots('nano','chest','optical_camo thermal_camo',(13,8),(0,7.6,-3.3),4.4)),
    ('侧脑火控', '计算舱与诱导导轨共用外壳及供能接口', shots('quantum','head','ballistic smart_guidance',(78,5),(4.75,-7.71,-2.21),4.17)),
    ('观测镜组', '两侧传感器接通同步导轨', shots('advanced','head','entity_esp behavior_predictor',(75,10),(5.5,-4.56,.5),4.9)),
    ('空间跃迁', '相干电容器为跃迁驱动器接通供能轨', shots('advanced','legs','phase_jump_drive coherence_capacitor',(41,10),(3,14.25,-2.15),6.12)),
    ('地质采掘', '矿物扫描探头与共振单元增加回波接口', shots('quantum','feet','ore_scanner resonance_field',(-7,10),(0,23,-4.5),5.4)),
    ('协同指挥', '演算核心与纠缠中继器接通双侧数据口', shots('advanced','chest','compute_core entanglement_relay',(75,6),(9.05,8.11,.12),4.5)),
]
ACTIONS = [
    ('电磁脉冲','双极外移', shots('nano','chest','emp_emitter',(-74,12),(-9.05,8.11,.12),4.4)),
    ('背部散热','百叶开启', shots('nano','chest','heat_sink_fins thermoregulator',(-139,1),(-2.85,4.9,4.5),6.05)),
    ('动能回收','肌束与滑块',shots('nano','legs','myofiber kinetic_generator',(19,9),(2.1,16,-3.24),7.65)),
    ('矿物扫描','探头下沉',shots('quantum','legs','ore_scanner resonance_field',(164,6),(2.38,14.13,2.93),5.16)),
    ('火控锁定','侧轨滑块前移',shots('quantum','head','ballistic smart_guidance',(77,5),(4.75,-7.71,-2.21),4.25)),
    ('相位跃迁','约束环分离',shots('advanced','legs','phase_jump_drive coherence_capacitor',(16,6),(2.16,14.36,-2.96),4.85)),
]

def crop(studio,shot,size,t=0.,state=2,aa=2):
    tier,slot,ids,angles,center,span=shot
    gear=tuple((slot,unit,1 if unit in ('compute_core','entanglement_relay','coherence_capacitor') else 2)
               for unit in ids[:state])
    return studio.render(tier,part=p.SLOTS[slot],size=size,yaw=angles[0],pitch=angles[1],
                         loadout=gear,travel=t,span=span,origin=center,aa=aa)

def mast(sheet,cn,subtitle):
    d=ImageDraw.Draw(sheet)
    d.rectangle((0,0,sheet.width,9),fill=INK)
    put(sheet,52,65,cn,46,INK,True)
    put(sheet,sheet.width-52,72,subtitle,25,GREY,False,'rm')
    d.line((52,117,sheet.width-52,117),'#aebac0',2)

def pairs(studio,out):
    sheet=Image.new('RGB',(2800,2210),'#f6f9f9')
    mast(sheet,'奇点迭代    /    八组联动机构','每组依次展示原甲面、单件、两件联动    ·    离线模型')
    for i,(title,desc,shot) in enumerate(COMBOS):
        tier,_,ids,*_=shot
        suit,_,accent,_=PALETTES[tier]
        x=52+(i%2)*1376
        y=173+(i//2)*511
        put(sheet,x,y,f'{i+1:02d}   {title}',36,accent,True)
        put(sheet,x+1320,y,desc,28,INK,False,'rm')
        for j,label in enumerate((suit+'  ·  原甲面','单件','组合')):
            loc=(x+443*j,y+50)
            card=p.paper((432,328))
            im=crop(studio,shot,card.size,.0,j)
            card.paste(im,mask=im)
            sheet.paste(card,loc)
            put(sheet,loc[0]+216,y+416,label,26,accent if j==2 else GREY,j==2,'mm')
        if i<6:ImageDraw.Draw(sheet).line((x,y+460,x+1319,y+460),'#c5cfd2',2)
    sheet.save(out/'couplings.png')

def lineup(studio,out):
    sheet=Image.new('RGB',(2720,2220),'#f6f9f9')
    mast(sheet,'奇点迭代    /    一体化装甲','三种装配示例    ·    同倍率离线渲染    ·    无辉光')
    for i,label in enumerate(('原始装甲','装配后','装配后背面','装配细节')):
        put(sheet,(435,963,1491,2224)[i],172,label,33,GREY,True,'mm')
    for i,tier in enumerate(('nano','quantum','advanced')):
        suit,kind,accent,_=PALETTES[tier]
        y=221+650*i
        put(sheet,42,y+290,suit,43,accent,True)
        put(sheet,42,y+355,f'{len(ps.example(tier))} 件',28,GREY)
        for j in range(3):
            im=studio.render(tier,size=(519,616),yaw=(26,26,-152)[j],pitch=8,
                             core='propulsion' if i==2 else None,pose='stand',span=40,
                             loadout=ps.example(tier) if j else ())
            p.place(sheet,im,(435+528*j,y+306))
        if i==0:
            crops=[((-153,5),(0,4.2,4.5),10,'chestplate'),((15,9),(0,16,-3),9,'leggings')]
        else:
            crops=[((68,6),(4.75,-6.16,-1.89),6.61,'helmet'),((68,10),(9.05,8.11,.12),6.2,'chestplate')]
        for j,(angle,center,span,part) in enumerate(crops):
            tile=p.paper((412,548))
            im=studio.render(tier,size=tile.size,part=part,yaw=angle[0],pitch=angle[1],
                             loadout=ps.example(tier),origin=center,span=span*1.42)
            tile.paste(im,mask=im)
            sheet.paste(tile,(1803+j*426,y+31))
        if i<2:ImageDraw.Draw(sheet).line((52,y+628,2668,y+628),'#c5cfd2',2)
    sheet.save(out/'integrated.png')

def actions(studio,out):
    background=Image.new('RGB',(1560,944),'#f6f9f9')
    d=ImageDraw.Draw(background)
    d.rectangle((0,0,1560,6),fill=INK)
    put(background,33,48,'奇点迭代    /    工作行程',32,INK,True)
    put(background,1526,52,'六处机械动作    ·    离线慢放    ·    无辉光',21,GREY,False,'rm')
    frames=[]
    for k in range(36):
        t=(1-math.cos(math.pi*k/18))*.5
        img=background.copy()
        for i,(name,action,shot) in enumerate(ACTIONS):
            x=33+(i%3)*505
            y=92+(i//3)*420
            tile=p.paper((484,338))
            im=crop(studio,shot,tile.size,t)
            tile.paste(im,mask=im)
            img.paste(tile,(x,y))
            suit,_,accent,_=PALETTES[shot[0]]
            put(img,x,y+372,suit+'   /   '+name,23,accent,True)
            put(img,x+483,y+372,action,21,GREY,False,'rm')
        frames.append(img)
    frames[18].save(out/'mechanics.png')
    # Keep endpoint pauses while travelling smoothly in between.
    frames[0].save(out/'mechanics.webp',save_all=True,append_images=frames[1:],loop=0,
                   duration=[450 if i in (0,18) else 68 for i in range(36)],quality=92,method=4)

if __name__=='__main__':
    cli=argparse.ArgumentParser(description=__doc__)
    cli.add_argument('--out',type=Path,required=True)
    cli.add_argument('--only',choices=('pairs','lineup','actions'))
    args=cli.parse_args()
    args.out.mkdir(exist_ok=True,parents=True)
    studio=p.Studio()
    for fn in (lineup,pairs,actions):
        if not args.only or args.only==fn.__name__:
            fn(studio,args.out)
