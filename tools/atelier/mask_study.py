# SPDX-License-Identifier: Apache-2.0
"""Show two generations of the Nanosuit at the same camera distance."""
import argparse
import io
import json
from functools import lru_cache
from pathlib import Path
from zipfile import ZipFile

from PIL import Image, ImageDraw
import preview as p
from module_plates import put

ROOT='src/main/resources/assets/mio_icif/'
GREEN='#166447'
INK='#162d2e'
MUTED='#506966'

class Study(p.Studio):
    def baseline(self,path):
        with ZipFile(path) as z:
            self.png=z.read(ROOT+'textures/models/armor/nano_helmet.png')
            data=json.loads(z.read(ROOT+'armor_models/nano_helmet.json'))
        return [('original','head',p.batch(data['parts']['head']))]

    @lru_cache(None)
    def texture(self,key):
        if key!='original':return super().texture(key)
        with Image.open(io.BytesIO(self.png)) as im:
            tx=self.ctx.texture(im.size,4,im.convert('RGBA').tobytes())
        tx.filter=p.gl.NEAREST,p.gl.NEAREST
        tx.repeat_x=tx.repeat_y=False
        return tx

def place(bg,im,x,y):
    x0,y0,x1,y1=im.getbbox()
    assert min(x0,y0,im.width-x1,im.height-y1)>0
    bg.paste(im,(x-im.width//2,y-im.height//2),im)

def make(archive,out):
    engine=Study()
    original=engine.baseline(archive)
    current=[g for g in p.suit('nano','idle',None) if g[1]=='head']
    im=Image.new('RGB',(2072,1184),'#f6f8f8')
    d=ImageDraw.Draw(im)
    d.rectangle((0,686,2072,1184),fill='#e6f2eb')
    d.rectangle((58,46,72,89),fill=GREEN)
    d.rectangle((79,60,93,89),fill='#56ad63')
    put(im,121,65,'墨脉   /   纳米头盔',43,INK,True)
    put(im,2016,66,'同一比例    ·    基础光照    ·    无选装模块',27,MUTED,False,'rm')
    d.line((56,124,2016,124),'#b7cac3',2)
    for x,label in [(523,'正面'),(1114,'侧前方'),(1574,'远看'),(1892,'物品栏')]:
        put(im,x,176,label,29,MUTED,True,'mm')
    for i,geo in enumerate((original,current)):
        y=449+i*481
        colour=GREEN if i else INK
        put(im,54,y-41,('原呼吸器','封闭面罩')[i],41,colour,True)
        put(im,55,y+30,('atelier.6','atelier.8')[i],29,MUTED)
        for x,w,yaw,pitch,span in [(523,522,0,0,12.55),(1114,654,33,8,12.55),(1574,235,0,0,39.5)]:
            cut=engine.render('nano',(w,465),yaw,pitch,geometry=geo,aa=3,origin=(0,-4.2,0),span=span)
            place(im,cut,x,y)
        path=ROOT+'textures/item/nano_helmet.png'
        if not i:
            with ZipFile(archive) as z:source=io.BytesIO(z.read(path))
        else:source=p.ASSETS/'textures/item/nano_helmet.png'
        with Image.open(source) as tile:
            tile=tile.convert('RGBA').resize((208,208),Image.Resampling.NEAREST)
            im.paste(tile,(1892-104,y-104),tile)
    d.line((53,686,2016,686),'#b7cac3',2)
    out.parent.mkdir(parents=True,exist_ok=True)
    im.save(out)

if __name__=='__main__':
    cli=argparse.ArgumentParser(description=__doc__)
    cli.add_argument('--archive',type=Path,required=True)
    cli.add_argument('--out',type=Path,required=True)
    args=cli.parse_args()
    make(args.archive,args.out)
