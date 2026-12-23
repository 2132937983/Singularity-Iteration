# SPDX-License-Identifier: Apache-2.0
"""Editable Blockbench 5 per-face Cubes. Units in the authoring recipes are MC pixels."""
import base64
import io
import json
import uuid
from collections import defaultdict
from pathlib import Path
from surface import tile

DIR=Path(__file__).resolve().parent
PIVOT={'head':(0,0,0),'body':(0,0,0),
       'right_arm':(-5,2,0),'left_arm':(5,2,0),'right_hand':(-5,2,0),'left_hand':(5,2,0),
       'right_leg':(-1.9,12,0),'left_leg':(1.9,12,0)}
SIDES=((1,'left'),(-1,'right'))
SLOTS=('helmet','chestplate','leggings','boots')

def uid(s):
    return str(uuid.uuid5(uuid.NAMESPACE_URL,'mio_icif/atelier/'+s))

def bb(x,y,z):
    return list(map(lambda n:round(n,6),(-x,24-y,z)))

class Mesh:
    def __init__(self,name):
        self.name=name
        self.groups={}
        self.children=defaultdict(list)
        self.elems=[]
        self.cuts=[]
        self.seams=[]
        self.lands={}

    def use(self,name,s=1,seg=0,part=None,visible=None):
        self.s=s
        part0,show=self.lands.get(name,(None,True))
        self.part=part or part0
        if not self.part: raise ValueError(name)
        self.show=show if visible is None else visible
        self.section=f'{name}__{self.part}__{seg}'
        if self.section not in self.groups:
            key=uid(self.name+'/'+self.section)
            self.groups[self.section]=dict(name=self.section,uuid=key,origin=bb(*PIVOT[self.part]),rotation=[0,0,0],
                children=[],visibility=self.show,export=True,isOpen=False)
        return self

    def cube(self,label,x,y,z,w,h,d,mat,rot=(0,0,0),skin=None):
        assert min(w,h,d)>0
        key=uid(f'{self.name}/{self.section}/{len(self.children[self.section])}/{label}')
        self.children[self.section].append(key)
        px,py,pz=PIVOT[self.part]
        # Vanilla pivots are only 3.8 pixels apart. Offset the right liner
        # by 1/32 so the two inflated skins never share a depth at rest.
        if self.part=='right_leg' and self.section.split('__')[0] in ('leggings','boots'):
            y+=1/32
            z-=1/32
        q=bb(px+self.s*x,py+y,pz+z)
        lo=[round(i-a/2,6) for i,a in zip(q,(w,h,d))]
        hi=[round(i+a/2,6) for i,a in zip(q,(w,h,d))]
        faces={}
        for face,u,v in [('north',w,h),('south',w,h),('up',w,d),('down',w,d),('east',d,h),('west',d,h)]:
            tint=(skin or {}).get(face,mat)
            # A left-arm +X face is BB west. Reverse the two mirrored UV coordinates on the cap.
            bbface={'east':'west','west':'east'}.get(face,face) if self.s==1 else face
            faces[bbface]={'texture':None,'uv':[0,0,0,0]}
            if tint is not None:
                token=tile(tint,u,v,face,self.name=='nano')
                self.cuts.append((faces[bbface],token,self.s==-1))
        self.elems.append(dict(type='cube',name=label,uuid=key,box_uv=False,autouv=0,
            origin=q,rotation=[-rot[0],-rot[1]*self.s,rot[2]*self.s],faces=faces,
            visibility=self.show,export=True,**{'from':lo,'to':hi}))
        return self.elems[-1]

    def seam(self,a,b):
        # A joint between two axis-aligned sections with identical x/z footprints.
        assert a['from'][1]==b['to'][1] and a['rotation']==b['rotation']==[0,0,0]
        for i,j in ((0,1),(1,5),(5,4),(4,0)):
            edge=[[a['to' if k&(1<<axis) else 'from'][axis] for axis in range(3)] for k in (i,j)]
            self.seams.append(dict(id=a['name']+'/'+b['name']+'/'+str(len(self.seams)),a=a['uuid'],b=b['uuid'],
                                   edge_a=[i,j],edge_b=[i+2,j+2],expected_edge=edge))

    def save(self,path,texture,uv):
        for face,key,flip in self.cuts:
            x,y,w,h=uv[key]
            face.update(texture=0,uv=[x+w,y,x,y+h] if flip else [x,y,x+w,y+h])
        raw=io.BytesIO()
        texture.save(raw,'PNG')
        data='data:image/png;base64,'+base64.b64encode(raw.getvalue()).decode()
        n=texture.width
        tex=dict(name=self.name+'.png',id='0',uuid=uid(self.name+'/tex'),internal=True,visible=True,
                 width=n,height=n,uv_width=n,uv_height=n,source=data)
        tree=[dict(uuid=g['uuid'],children=self.children[g['name']],isOpen=False) for g in self.groups.values()]
        model=dict(meta=dict(format_version='5.0',model_format='free',box_uv=False),name=self.name,
                   resolution=dict(width=n,height=n),elements=self.elems,groups=list(self.groups.values()),
                   outliner=tree,textures=[tex],animations=[])
        path.write_text(json.dumps(model,separators=(',',':'))+'\n',encoding='utf8',newline='\n')
        manifest=dict(rotation_order='ZYX',tolerance=1e-5,seams=self.seams)
        path.with_suffix('.seams.json').write_text(json.dumps(manifest,indent=2)+'\n',encoding='utf8',newline='\n')
