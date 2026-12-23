# SPDX-License-Identifier: Apache-2.0
"""Pixel plates, hand-placed seams and optical masks. A texel spans one model pixel, as on a 16x block."""
from PIL import Image

# Dark to light, stepped and hue-shifted like the inventory sprites.
RAMPS = {
 'seal':'0c1019 141924 1b2330 293341 465665',
 'weave':'0b1118 161e26 212833 2c3640 40505a',
 'fibre':'111922 1b2731 2d3a43 40515a 546469',
 'tire':'0a1018 151922 1b202a 303440 505568',
 'dark':'101924 222b38 374453 4b5e6c 768b90',
 'alloy':'212630 3f4a57 687886 92a4ae cad3d3',
 'brushed':'202929 384243 677675 96a9a2 d3e0cf',
 'mint':'224c2a 488646 87c477 b5e792 deffcc',
 'carbon':'080b0d 13171b 22282e 394148 566269',
 'graphite':'0c1011 1b2223 303b3a 4a5754 747f77',
 'joint':'050808 0b0f10 14191b 23292b 384143',
 'cable':'040707 0b0e10 15191b 202728 333a3a',
 'basalt':'0b0d0f 161a1d 262e30 373e42 596368',
 'gunmetal':'111719 222a2b 414749 626e6a 98a59a',
 'malachite':'0a160d 102819 1e5426 40853b 7bbb47',
 'solar':'091417 102828 1b4443 397369 6daa86',
 'amber':'653326 aa5624 dd8b39 ffc55d ffe8a4',
 'cell':'020a06 07190d 103a1b 28652b 63a847',
 'jade':'13501e 239831 36cd39 5bf349 abff80',
 'ivory':'425675 8fa0af becbd0 dce6e5 fffef5',
 'white':'81929f a9babe d9e2dc f0f4eb fffff9',
 'ash':'263653 465a73 788ea3 a6b7c6 ccd7dc',
 'deep':'0a1123 131d36 243051 38476b 586d91',
 'void':'070d1f 101529 171f39 2b3253 404c70',
 'indigo':'13162c 262449 393964 505284 7375a4',
 'ink':'080f20 0f1e32 173451 24567a 407daa',
 'gold':'593526 975a2d d59c4b f7c971 fff1b1',
 'sun':'9b5622 c38336 edb550 ffdf8e fff5cd',
 'sky':'084475 107eb0 26c5ef 61eaff c9ffff',
 'ice':'186698 35aacc 81e5fc a6f7ff eeffff',
 'wave':'0a1b35 142d56 224a72 42739a 78b5d4',
 'phase':'171637 312e64 4f4c94 646bb5 8da4ed',
 'lilac':'372a66 594ba5 9f83ec c8b2ff eadbff',
 'pv':'0a142f 1c2254 2e438a 4b66ae 92a1df'
}
ALIAS={'rib':'dark','filter':'weave','lens':'cell','quench':'ink','filament':'sky','honey':'amber',
       'bronze':'amber','ceramic':'ivory','port':'sky'}
for key,tint in ALIAS.items(): RAMPS[key]=RAMPS[tint]
LIVE={'ice','sky','jade','lilac','filament'}
# Materials shared by hardware in the two families have a different finish on the nano suit.
NANO={'dark':'carbon','seal':'joint','weave':'cable','fibre':'basalt','alloy':'gunmetal',
      'amber':'malachite','bronze':'graphite','gold':'graphite','pv':'solar','tire':'joint'}
def tile(mat,u,v,face,nano=False):
    if nano:
        base,sep,pattern=mat.partition(':')
        mat=NANO.get(base,base)+sep+pattern
    w,h=max(1,int(u+.5)),max(1,int(v+.5))
    # Identical non-directional samples share one padded island across face orientations.
    flat={'port','rib','filter','weave','tire','fibre','cable','basalt','ink','lens','pv','solar','wave','phase'}
    shade=0 if mat.split(':')[0] in flat|LIVE else {'up':1,'down':-1}.get(face,0)
    return (mat,w,h,shade)

# A few luminous pixels share a face with the casing. Masks follow individual pixels.
def signal(pattern,x,y,w,h):
    if pattern in ('pulse','meter'):return y==h//2 and 0<x<w-1
    if pattern=='key':return x==w//2 and y in (1,2)
    if pattern=='relay':return y%2==0 and y!=h-1
    if pattern=='shoulder':return y==1 and 1<=x<=w-2
    if pattern=='ankle':return y==1 and 1<=x<=2
    if pattern=='toe':return x in (1,2)
    if pattern=='tag':return y==h//2 and h>2
    if pattern=='shin':return x==w-1 and y==1
    if pattern=='mark':return y in (1,2)
    return False

def paint(key,nano):
    mat,w,h,light=key
    base,_,pattern=mat.partition(':')
    colors=[tuple(bytes.fromhex(s)) for s in RAMPS[base].split()]
    img=Image.new('RGBA',(w,h))
    accent=Image.new('L',(w,h))
    lamp='jade' if nano else ('ice' if base in ('deep','phase') else 'sky')
    emissive=[tuple(bytes.fromhex(s)) for s in RAMPS[lamp].split()]
    for y in range(h):
        for x in range(w):
            i=2+light
            if base in LIVE or base=='port':
                i=4 if x==1 and w>=3 and y==0 else (2 if (y==h-1 and h>1) or (w>=3 and x==w-1) else 3)
            elif base in ('weave','tire','fibre','cable','basalt'):
                i=1+((x+y//2)%3==0)
                if base in ('fibre','basalt') and (x//2+y)%4==0:i+=1
            elif base in ('rib','filter'):
                i=(1,3,2,1)[y%4]
                if base=='filter' and x%3==0:i=0
            elif base in ('ink','lens','pv','solar','wave','phase'):
                i=1+int(x+y<h+1)+int((x+y)%9==2)
                if base in ('pv','solar'):i=3 if (x%4==3 or y%5==0) else (1+x//4%2)
                if base in ('wave','phase'):i=2 if (x+y//2)%4==1 else 1
            else:
                if w>2 and h>2:
                    if y==0 or x==0:i+=1
                    if y==h-1 or x==w-1:i-=1
                    if x==1 and y==0 and w>=5:i+=1
                    if x==w-1 and y==0:i-=1
                if base in ('gold','sun','alloy') and (x+y)%7 in (1,2):i+=1
            if pattern=='bolt' and h>=5 and w>=5 and x in (1,w-2) and y in (1,h-2):i=0
            if pattern=='cell' and (x+(y//2)*2)%5==0 and y%2:i=1
            if pattern=='vent' and w>3 and 0<x<w-1 and 0<y<h-1:i=0 if y%2 else 1
            if pattern=='stair' and x+y//2>=w-1 and y>1:i=1
            if pattern=='loop':
                u,v=abs(2*x-w+1),abs(2*y-h+1)
                if u+v<w-2:i=1
                if u+v==w-1:i=4
            if pattern=='stripe' and y==h-2:i=0
            if pattern=='register' and h>=4 and w>=4 and y==h-2 and x==w-2:i=1
            if pattern=='jaw' and x in (w//2-1,w//2) and 0<y<h-1:i=0
            if pattern=='tread' and y%3==1 and 0<x<w-1:i=0
            if pattern=='vents' and 0<y<h-1 and x%2==1:i=0
            if pattern=='cap' and 0<y<h-1 and x in (2,w-3):i=1 if y>2 else 0
            if pattern=='cap' and x in (1,w-2) and 1<=y<=4:i=3
            if pattern=='brow' and h>1:
                i=3 if y==0 else 2
                if (x==1 or x==w-2) and y==1:i=0
            if pattern=='epaulette':
                i=(3 if y==0 else 2) if x>0 and y<h-1 else 1
                if x>=w-2 and y in (1,2):i=1
            if pattern=='veil':
                # A single tapered plate. The outer corners fall away into
                # the jaw, with no dark horizontal break under the eyes.
                i=int(('22322','12221','12221','01210')[y][x])
            if pattern=='cheek':
                i=int(('332','321','101','110')[y][x])
            if pattern in ('thigh','shin','ribplate','knee'):
                # A beveled corner and a hard lower lip, mirrored on the opposite limb.
                i=3 if y==0 or (x==w-1 and y==1) else 2
                if y==h-1 or (x==0 and y>=h-2):i=1
                if x==w-1 and y==h-1:i=0
                if pattern=='ribplate' and y==1 and x==w-1:i=4
                if pattern=='knee' and y==1 and x==1:i=1
            if pattern=='pulse' and y==h//2 and x in (0,w-1):i=1
            if pattern=='tag':i=0 if y==0 or y==h-1 else 2
            if pattern=='register' and base in ('ivory','white','indigo','deep') and w>=3 and h>=3:
                if y==0:i=3
                if x==w-1 and y==h-2:i=1
                if x==0 and y==0:i=4
            if pattern=='stair' and w>=3 and h>=3 and x==0 and y==0:i=4
            rgb=colors[min(4,max(0,i))]
            if pattern=='meter' and x==0 and y<2:rgb=(151,169,164)
            lit=signal(pattern,x,y,w,h)
            if lit:rgb=emissive[2 if (x+y)%3==2 else 3]
            img.putpixel((x,y),rgb+(255,))
            if lit or base in LIVE:accent.putpixel((x,y),255)
    return img,accent

def atlas(frames,n=128):
    keys=sorted({key for m in frames for _,key,_ in m.cuts},key=lambda k:(-k[2],-k[1],k[0],k[3]))
    out={s:Image.new('RGBA',(n,n)) for s in ('base','accent','glow','mount')}
    x=y=1
    line=0
    uv={}
    used={}
    # A crop of a constant-colour island has exactly the same padded texels.
    # Keep the actual w x h texel span instead of rescaling the UVs.
    flat={}
    for key in keys:
        mat,w,h,_=key
        im,accent=paint(key,frames[0].name=='nano')
        # Suppress variants that cannot show a pattern on a one-pixel bevel.
        sig=(mat=='port',w,h,im.tobytes(),accent.tobytes())
        if sig in used:
            uv[key]=used[sig]
            continue
        colour=None
        if len(im.getcolors() or ())==len(accent.getcolors() or ())==1:
            colour=(mat=='port',im.getpixel((0,0)),accent.getpixel((0,0)))
            crop=next(((a,b,w,h) for a,b,u,v in flat.get(colour,[]) if u>=w and v>=h),None)
            if crop:
                uv[key]=crop
                continue
        if x+w>=n:
            y+=line+2
            x=1
            line=0
        if y+h>=n:
            if n>=256: raise ValueError('Too many UV islands')
            return atlas(frames,256)
        uv[key]=used[sig]=(x,y,w,h)
        if colour:flat.setdefault(colour,[]).append(uv[key])
        line=max(h,line)
        pad=Image.new('RGBA',(w+2,h+2))
        mask=Image.new('L',pad.size)
        for v in range(h+2):
            for u in range(w+2):
                pos=min(w-1,max(0,u-1)),min(h-1,max(0,v-1))
                pad.putpixel((u,v),im.getpixel(pos))
                mask.putpixel((u,v),accent.getpixel(pos))
        pos=x-1,y-1
        out['base'].paste(pad,pos)
        for name in ('accent','glow','mount'):
            out[name].paste(pad,pos,None if name=='mount' and mat=='port' else mask)
        x+=w+2
    print('UV',len(used),'islands in',n,'x',y+line)
    return out,uv
