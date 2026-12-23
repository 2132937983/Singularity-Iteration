# SPDX-License-Identifier: Apache-2.0
"""Index existing shell planes. Geometry is built in local modelling pixels, including the right leg offset."""
import json
from collections import defaultdict
import numpy as np
from mesh import PIVOT
from reader import rot_matrix

SLOTS=dict(head='helmet',chest='chestplate',legs='leggings',feet='boots')
NORMAL=dict(north=(0,0,-1),south=(0,0,1),east=(1,0,0),west=(-1,0,0),up=(0,-1,0),down=(0,1,0))

def vec(p):
    return np.round(p,6).tolist()

class Builder:
    def __init__(self,frame):
        self.frame=frame
        self.records=[]
        self.faces=set()
        self.host=defaultdict(list)
        cubes={e['uuid']:e for e in frame.elems}
        for name,ids in frame.children.items():
            slot,bone,lock=name.split('__')
            if slot not in SLOTS.values(): continue
            for uid in ids:
                e=cubes[uid]
                side=-1 if e['origin'][0]>.0001 else 1
                self.host[slot,bone,side,e['name'].split()[0]].append((e,int(lock)))

    def __call__(self,unit,slot,bone,side,code,face,material,*,inset=0):
        stem,_,i=code.partition('#')
        key=SLOTS[slot],bone,side,stem
        assert key in self.host, (key,unit)
        element,lock=self.host[key][int(i or 0)]
        target=element['uuid'],face
        assert target not in self.faces,(key,unit,code,face)
        self.faces.add(target)
        return Panel(self,element,unit,slot,bone,side,lock,code,face,material,inset)

class Panel:
    def __init__(self,builder,e,unit,slot,bone,side,lock,code,face,material,inset):
        self.m=builder.frame
        self.bone,self.side,self.lock=bone,side,lock
        self.rec=dict(id=unit,slot=slot,part=bone,side=side,host=code,face=face,groups=[])
        self.index=len(builder.records)
        builder.records.append(self.rec)
        size=np.subtract(e['to'],e['from'])
        center=(np.array(e['origin'])*(-1,-1,1)+(0,24,0))-PIVOT[bone]
        self.rot=np.multiply(e['rotation'],(-1,-side,side)).tolist()
        R=np.array(rot_matrix(*np.multiply(self.rot,(1,side,side))))
        a=2 if face in ('east','west') else 0
        b=2 if face in ('up','down') else 1
        x,y=np.eye(3)[[a,b]]
        n=np.asarray(NORMAL[face])
        self.w,self.h=float(size[a]),float(size[b])
        self.axes=R @ np.diag([side,1,1]) @ np.column_stack([x,y,n])
        self.o=center+self.axes[:,2]*(size@abs(n))*.5
        if inset:
            # The original five walls remain. Only the inward-facing bed and
            # its inserts move down the surface normal, below the existing lip.
            assert 0<inset<(size@abs(n))
            self.rec.update(inset=inset,carrier=e['uuid'])
            center=center-self.axes[:,2]*inset
            self.o=self.o-self.axes[:,2]*inset
        self.rec['normal']=vec(self.axes[:,2])
        self.rec['center']=vec(self.o)
        self.rec['size']=[self.w,self.h]
        self.groups={}
        # An alternative, single-sided skin with the exact corners of the removed face.
        self.group({})
        self.m.cube(code+' / skin',*(center*[side,1,1]).tolist(),*size,None,self.rot,skin={face:material})

    def group(self,opts):
        sig=json.dumps(opts,sort_keys=True)
        if sig not in self.groups:
            name='panel_%s_%02d_%02d'%(self.rec['id'],self.index,len(self.groups))
            self.groups[sig]=name
            self.rec['groups'].append(dict(name=name,**opts))
        self.m.use(self.groups[sig],self.side,self.lock,self.bone,False)

    def __call__(self,label,x,y,w,h,d,mat,z=0,*,mk=0,pair=None,move=None,turn=None,lamp=False):
        opts={}
        if mk:opts['mk']=mk
        if pair:opts['pair']=pair
        if lamp:opts['lamp']=True
        if move is not None:opts['move']=vec(self.axes @ move)
        if turn is not None:
            angle,py,pz=turn
            axis=np.cross(self.axes[:,1],self.axes[:,2])
            opts['turn']=[float(angle),*vec(axis),*vec(self.o+self.axes @ [0,py,pz])]
        self.group(opts)
        pos=self.o+self.axes @ [x,y,z+d*.5]
        # Side lengths before the host's own rotation.
        a,b,c=np.abs(np.array(rot_matrix(*np.multiply(self.rot,(1,self.side,self.side)))).T @ self.axes) @ [w,h,d]
        return self.m.cube(label,*(pos*[self.side,1,1]),a,b,c,mat,self.rot)

def design(frame):
    b=Builder(frame)
    if frame.name=='nano':
        import nano_panels
        nano_panels.design(b)
    else:
        import quantum_panels
        quantum_panels.design(b,frame.name=='quantum_apex')
    return b.records

def attach(records,parts,extras):
    """Match by actual corners and normals. Never remove an equal-UV neighbour."""
    result=defaultdict(list)
    claimed=set()
    for panel in records:
        slot,part=SLOTS[panel['slot']],panel['part']
        for group in panel['groups']:
            group['quads']=extras.pop(group['name'])
        base=panel['groups'][0]['quads'][0]
        def key(q):
            return sorted(tuple(q['v'][i:i+3]) for i in range(0,20,5)),q['n']
        corners,normal=key(base)
        bias=np.array(normal)*panel.get('inset',0)
        target=(sorted(tuple(np.round(v+bias,6)) for v in corners),normal)
        index,=[i for i,q in enumerate(parts[slot][part]) if key(q)==target]
        assert (slot,part,index) not in claimed
        claimed.add((slot,part,index))
        panel['replace']=index
        assert len({g['pair'].lstrip('!') for g in panel['groups'] if 'pair' in g})<=1
        result[slot].append(panel)
        assert len(result[slot])<=31
    return result

if __name__=='__main__':
    import sys,shells
    for index in map(int,sys.argv[1:]):
        frame=shells.build(index)
        records=design(frame)
        print(frame.name,len(records),'faces',len(frame.elems),'cubes')
