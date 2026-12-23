# SPDX-License-Identifier: Apache-2.0
"""Render the nano shell with its four hand-drawn inventory sprites at integer zoom."""
from pathlib import Path
import argparse
from PIL import Image, ImageDraw
from preview import ASSETS, Studio, label, place, paper, shadow

def render(target):
    sheet=paper((2160,1472))
    draw=ImageDraw.Draw(sheet)
    draw.line((68,137,2092,137),fill='#98a8a8',width=2)
    draw.rectangle((69,60,86,102),fill='#237338')
    label(sheet,(116,79),'墨脉   /   纳米装甲','NANOSUIT',44,bold=True)
    label(sheet,(2092,81),'奇点迭代     /     16×     ·     实体模型离线预览     ·     无辉光',
          'SINGULARITY ITERATION     /     16x     ·     NO GLOW',30,'rm','#364f50')
    studio=Studio(False)
    origin=(0,7,0)
    for x,yaw,cn,en in [(476,27,'正面','Front'),(1324,153,'背面','Back')]:
        shadow(sheet,x,760,'nano',yaw,8,39,origin,1276)
        model=studio.render('nano',(842,1276),yaw,8,span=39,pose='stand',origin=origin)
        place(sheet,model,(x,760))
        label(sheet,(x,1391),cn,en,33,'mm',bold=True)
    draw.line((1756,214,1756,1315),fill='#a9b8b7',width=2)
    for i,slot in enumerate(('helmet','chestplate','leggings','boots')):
        with Image.open(ASSETS/'textures/item'/('nano_'+slot+'.png')) as item:
            assert item.size==(16,16)
            sprite=item.convert('RGBA').resize((224,224),Image.Resampling.NEAREST)
            place(sheet,sprite,(1937,332+i*286))
    label(sheet,(1937,1391),'物品栏','Inventory',33,'mm',bold=True)
    target.parent.mkdir(exist_ok=True,parents=True)
    sheet.save(target)

if __name__=='__main__':
    cli=argparse.ArgumentParser(description=__doc__)
    cli.add_argument('target',type=Path)
    render(cli.parse_args().target)
