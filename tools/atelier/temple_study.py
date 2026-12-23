# SPDX-License-Identifier: Apache-2.0
"""Camera study of the actual worn and paired head panels, with diffuse textures only."""
import argparse
from pathlib import Path
import math
from PIL import Image, ImageDraw
import preview as p
import panel_state as ps
from module_plates import put, PALETTES, INK, GREY

PAPER='#f4f7f8'
FIRE=('ballistic','smart_guidance')
LINK=('entity_esp','behavior_predictor')
KIT=FIRE+LINK
BACK=('holomap','grid_telemetry','self_repair','quantum_bay_expander')
NANO=('blast_warning','toxin_filter','self_repair')
NAPE=('recon_cloud','micro_capacitor','jammer')
TIERS=('nano','quantum','advanced')
HEAD=(0,-5.08,0)
BAY=(4.75,-7.64,-2.19)
def units(ids):
    return tuple(('head',k,1 if k in ('blast_warning','quantum_bay_expander') else 2) for k in ids)
def render(studio,tier,ids,angle,size,span,origin=HEAD,travel=0.,aa=2):
    return studio.render(tier,size,*angle,part='helmet',origin=origin,span=span,aa=aa,loadout=units(ids),travel=travel)
def paste(sheet,im,x,y):
    sheet.paste(im,(x-im.width//2,y-im.height//2),im if im.mode=="RGBA" else None)
def header(size,title,note):
    sheet=Image.new('RGB',size,PAPER)
    w,h=size
    d=ImageDraw.Draw(sheet)
    d.rectangle((0,0,w,8),fill=INK)
    put(sheet,44,61,title,38,INK,True)
    put(sheet,w-44,64,note,23,GREY,False,'rm')
    d.line((44,113,w-44,113),'#bfcdd0',2)
    return sheet
def label(sheet,tier,y):
    title,_,accent,_=PALETTES[tier]
    put(sheet,42,y,title,38,accent,True)

def overview(studio,out):
    sheet=header((2240,1670),'奇点迭代   /   头盔装配','侧面与后脑分别选取一组装配    ·    同倍率离线模型')
    for k,t in enumerate(('装配后正面','侧前方','侧面机构','后脑机构')):
        put(sheet,402+510*k,170,t,30,INK,True,'mm')
    for j,tier in enumerate(TIERS):
        y=438+475*j
        label(sheet,tier,y)
        for col,angle in enumerate(((0,0),(44,7),(90,1),(158,7))):
            ids=(NANO if col<3 else NAPE) if not j else (KIT if col<3 else BACK)
            if j==0 and col==2:angle=(-90,1)
            im=render(studio,tier,ids,angle,(503,451),15.03,travel=1. if col>=2 else 0.)
            paste(sheet,im,402+col*510,y)
        if j!=2:ImageDraw.Draw(sheet).line((42,y+233,2198,y+233),'#c6d5d7',2)
    sheet.save(out/'helmets.png')

def front(studio,out):
    sheet=header((1860,1684),'奇点迭代   /   正面复核','同角度、同倍率、基础色    ·    无辉光')
    for k,t in enumerate(('原始头盔','装配待机','机构工作')):
        put(sheet,430+k*556,172,t,31,INK,True,'mm')
    for j,tier in enumerate(TIERS):
        y=444+j*475
        label(sheet,tier,y)
        for i in range(3):
            im=render(studio,tier,(NANO if not j else KIT) if i else (),(0,0),(510,460),14.55,travel=float(i==2))
            paste(sheet,im,430+556*i,y)
        if j<2:ImageDraw.Draw(sheet).line((42,y+234,1818,y+234),'#c6d5d7',2)
    sheet.save(out/'front-proof.png')

def detail(studio,out):
    sheet=header((2356,1118),'奇点迭代   /   太阳穴火控舱','同一处甲片    ·    单件、配对与工作行程')
    d=ImageDraw.Draw(sheet)
    for i,t in enumerate(('弹道计算机','智能诱导','组合待机','组合锁定')):
        put(sheet,430+544*i,172,t,29,INK,True,'mm')
    for j,tier in enumerate(TIERS[1:]):
        y=418+j*443
        label(sheet,tier,y)
        for k,kit in enumerate((FIRE[:1],FIRE[1:],FIRE,FIRE)):
            tile=p.paper((526,385))
            im=render(studio,tier,kit,(81,4),tile.size,4.06,BAY,float(k==3),aa=3)
            tile.paste(im,mask=im)
            paste(sheet,tile,430+k*544,y)
        if j==0:d.line((42,y+219,2314,y+219),'#c6d5d7',2)
    sheet.save(out/'temple.png')

def rear(studio,out):
    sheet=header((2080,1490),'奇点迭代   /   侧颊与后脑','舱门、过滤百叶和传感器    ·    分部位示例')
    for i,t in enumerate(('耳座与侧颊','百叶收拢','后脑待机','后脑工作')):
        put(sheet,380+477*i,172,t,30,INK,True,'mm')
    for j,tier in enumerate(TIERS):
        y=408+422*j
        label(sheet,tier,y)
        for i in range(4):
            if i<2:
                gear=NANO if not j else ('toxin_filter','blast_warning')+LINK
                angle=(-80,4)
                origin=(-5,-3.67,-.43)
                span=10.36
            else:
                gear=NAPE if not j else BACK
                angle=(169,2)
                origin=(0,-4.26,4.5)
                span=11.58
            tile=p.paper((455,376))
            im=render(studio,tier,gear,angle,tile.size,span,origin,float(i%2))
            tile.paste(im,mask=im)
            paste(sheet,tile,380+477*i,y)
        if j!=2:ImageDraw.Draw(sheet).line((42,y+207,2038,y+207),'#c6d5d7',2)
    sheet.save(out/'nape.png')

def motion(studio,out):
    # Yaw changes the camera only. No geometry crossfade between installations.
    board=header((1536,1016),'奇点迭代   /   侧置火控','左侧整盔旋转    ·    右侧太阳穴近景    ·    离线慢放')
    for i,tier in enumerate(TIERS[1:]):
        label(board,tier,336+398*i)
    d=ImageDraw.Draw(board)
    d.line((43,530,1493,530),'#c6d5d7',2)
    frames=[]
    def ease(f,a,b):
        x=max(0,min(1,(f-a)/(b-a)))
        return x*x*(3.-2.*x)
    for f in range(128):
        sheet=board.copy()
        yaw=86*ease(f,6,48)*(1-ease(f,90,126))
        tilt=5*yaw/86
        if f<16:word='待机'
        elif f<49:word='搜索'
        elif f<70:word='测距与捕获'
        elif f<95:word='锁定'
        else:word='复位'
        fall=1-ease(f,95,114)
        range_pos=ease(f,41,70)*fall
        search=(.27+.15*math.sin((f-16)*math.pi/18))*ease(f,16,26)
        lock=ease(f,48,70)
        pos=(search*(1-lock)+lock)*fall
        travel={'ballistic':range_pos,'smart_guidance':pos,'entity_esp':range_pos,'behavior_predictor':lock*fall}
        for j,tier in enumerate(TIERS[1:]):
            y=333+j*400
            item=p.load(p.MODELS/(p.piece(tier,'head')+'.json'))
            rows=ps.assemble(item,units(KIT),travel)['head']
            geometry=[('quantum_helmet','head',p.batch(rows))]
            def frame(size,angle,origin,span):
                return studio.render(tier,size,*angle,part='helmet',origin=origin,span=span,aa=2,geometry=geometry)
            im=frame((512,386),(yaw,tilt),HEAD,14.75)
            paste(sheet,im,398,y)
            tile=p.paper((808,362))
            crop=frame(tile.size,(82,4),BAY,2.96 if j==0 else 3.22)
            tile.paste(crop,mask=crop)
            paste(sheet,tile,1090,y)
        d=ImageDraw.Draw(sheet)
        d.rectangle((0,998,1535,1015),fill=INK)
        put(sheet,153,958,word,26,INK,True,'mm')
        for i,(s,k) in enumerate((('测距',range_pos),('追踪',pos))):
            x=493+i*550
            put(sheet,x,957,s,22,GREY)
            d.rectangle((x+86,952,x+414,963),fill='#c1d1d4')
            if k>0:d.rectangle((x+86,952,x+86+round(328*k),963),fill='#147c88' if i==0 else '#4a547b')
        frames.append(sheet)
    frames[0].save(out/'temple.webp',save_all=True,append_images=frames[1:],duration=80,loop=0,quality=92,method=3)
    try:
        import imageio_ffmpeg as ffmpeg
    except ImportError:return
    enc=ffmpeg.write_frames(str(out/'temple.mp4'),board.size,fps=12.5,macro_block_size=2,quality=9,output_params=['-movflags','+faststart'])
    enc.send(None)
    for im in frames:enc.send(im.tobytes())
    enc.close()

if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--out',type=Path,required=True)
    parser.add_argument('--only',choices=('plates','motion'))
    args=parser.parse_args()
    args.out.mkdir(exist_ok=True,parents=True)
    bench=p.Studio()
    if args.only!='motion':
        for fn in (overview,front,detail,rear):fn(bench,args.out)
    if args.only!='plates':motion(bench,args.out)
