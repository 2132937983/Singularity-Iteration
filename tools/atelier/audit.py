# SPDX-License-Identifier: Apache-2.0
"""Offline geometry, texture, slot, assembly and packaging checks on the shipping files."""
import argparse
from collections import Counter
from itertools import combinations
from zipfile import ZipFile
import json
from pathlib import Path
import numpy as np
from PIL import Image
from bake import MODELS, TEX, ASSETS, NAMES, SOURCES, SLOTS, load

def faces(quads,texture):
    xyzuv=np.asarray([q['v'] for q in quads]).reshape(-1,4,5)
    normals=np.asarray([q['n'] for q in quads])
    xyz=xyzuv[:,:,:3]
    assert np.isfinite(xyzuv).all() and np.isfinite(normals).all()
    assert np.allclose(np.linalg.norm(normals,axis=1),1,atol=1e-5)
    for i,j,k in ((0,1,2),(2,3,0)):
        n=np.cross(xyz[:,j]-xyz[:,i],xyz[:,k]-xyz[:,i])
        assert ((normals*n).sum(1)>1e-8).all()
    uv=xyzuv[:,:,3:]
    assert (uv>=0).all() and (uv<=1).all()
    assert (np.ptp(uv,axis=1)>0).all()
    for row in uv:
        x,y=np.rint(row.min(0)*texture.shape[0]).astype(int)
        X,Y=np.rint(row.max(0)*texture.shape[0]).astype(int)
        assert X>x and Y>y and texture[y:Y,x:X,3].min()>0
    return xyz

def check_source(name):
    data=load(SOURCES/(name+'.bbmodel'))
    cubes=data['elements']
    assert all(e['type']=='cube' and min(np.subtract(e['to'],e['from']))>0 for e in cubes)
    assert len(set(e['uuid'] for e in cubes))==len(cubes)
    active=[e for e in cubes if e['visibility']]
    # In the neutral stance the opaque liner must overlap slightly at joints,
    # but two projecting faces with the same plane and normal would flicker.
    for a,b in combinations([e for e in active if not any(e['rotation'])],2):
        extent=[min(i,j)-max(u,v) for i,j,u,v in zip(a['to'],b['to'],a['from'],b['from'])]
        if min(extent)<=.00001:continue
        for k in ('from','to'):
            assert min(abs(i-j) for i,j in zip(a[k],b[k]))>.00099,(a['name'],b['name'])
    return len(cubes),len(active)

def density(quads,size):
    """Area-weighted linear texel density in the actual baked surfaces."""
    points=np.asarray([q['v'] for q in quads]).reshape(-1,4,5)
    a,b=points[:,1]-points[:,0],points[:,3]-points[:,0]
    area=np.linalg.norm(np.cross(a[:,:3],b[:,:3]),axis=1)
    texels=np.abs(a[:,3]*b[:,4]-a[:,4]*b[:,3])*size**2
    order=np.argsort(texels/area)
    idx=order[np.searchsorted(area[order].cumsum(),area.sum()/2)]
    return round(float(np.sqrt(texels[idx]/area[idx])),5)

def check():
    report={}
    for name in NAMES:
        total,visible=check_source(name)
        family='nano' if name=='nano' else 'quantum'
        pieces={}
        lit=0
        surfaces=[]
        for slot in SLOTS:
            prefix=family+'_'+slot
            obj=load(MODELS/(name+'_'+slot+'.json'))
            tex,plates,accent,glow=[np.array(Image.open(TEX/(prefix+suffix+'.png')).convert('RGBA'))
                                     for suffix in ('','_plating','_accent','_glow')]
            assert tex.shape==plates.shape==glow.shape==accent.shape==(*obj['texture_size'],4)
            assert np.array_equal(tex[:,:,3].astype(int),plates[:,:,3].astype(int)+accent[:,:,3])
            assert (glow[:,:,3]>=accent[:,:,3]).all() and not glow[glow[:,:,3]==0].any()
            for panel in obj['panels']:
                for g in panel['groups']:faces(g['quads'],tex)
            parts=obj['parts']
            required={'head'} if slot=='helmet' else {'body','left_arm','left_hand','right_arm','right_hand'} if slot=='chestplate' else {'left_leg','right_leg'}
            assert set(parts)==required
            pieces[slot]=sum(map(len,parts.values()))
            for part,quads in parts.items():
                assert len(quads)>=6
                xyz=faces(quads,tex)
                surfaces.extend(quads)
                if part in ('head','body'):
                    assert {q.get('seg') for q in quads}=={1,2}
                assert len({tuple(q['v']) for q in quads})==len(quads)
                if slot=='boots':
                    soles=xyz[xyz[:,:,1]>10.5][:,2]
                    assert -soles.min()>soles.max()
                if part.endswith(('_hand','_arm')):
                    for width in (3,4):
                        for scale in (0,.25):
                            low=np.array([1-width if part.startswith('right') else -1,-2,-2])-scale
                            high=np.array([1 if part.startswith('right') else width-1,10,2])+scale
                            for j in range(3):
                                for edge in (low[j],high[j]):
                                    match=np.all(abs(xyz[:,:,j]-edge)<.001,axis=1)
                                    for q in xyz[match]:
                                        assert any(q[:,d].max()<=low[d] or q[:,d].min()>=high[d] for d in range(3) if d!=j),(name,part,j,edge,q,low,high)
                for q in quads:
                    # A status light can occupy just one corner of a wide plate.
                    uv=np.array(q['v']).reshape(4,5)[:,3:]*len(glow)
                    x,y=np.floor(uv.min(0)+1e-4).astype(int)
                    X,Y=np.ceil(uv.max(0)-1e-4).astype(int)
                    region=glow[y:Y,x:X]
                    lit+=int(np.any((region[:,:,3]>0)&(region[:,:,:3].max(axis=2)>8)))
        quads=sum(pieces.values())
        median=density(surfaces,len(glow))
        assert .95<=median<=1.05,(name,median)
        report[name]=dict(atlas_size=len(glow),median_texels_per_unit=median,cubes=total,visible=visible,hidden=total-visible,quads=quads,pieces=pieces,
                          triangles=2*quads,vertices=4*quads,glow_faces=lit,float_payload_bytes=23*4*quads)
    for prefix in ('nano_modules','quantum_mounts'):
        obj=load(MODELS/(prefix+'.json'))
        tx=np.asarray(Image.open(TEX/('nano_modules.png' if prefix=='nano_modules' else 'quantum_helmet.png')))
        for part,quads in obj['parts'].items(): faces(quads,tx)
        if prefix=='nano_modules':
            lamps=np.asarray(Image.open(TEX/'nano_modules_glow.png'))
            active=lamps[:,:,3]>0
            assert active.any() and not lamps[~active].any()
            assert np.array_equal(lamps[active],tx[active])
            assert (lamps[:,:,1][active]>lamps[:,:,0][active]).all()
            assert (lamps[:,:,1][active]>lamps[:,:,2][active]).all()
            report[prefix]=dict(bindings=len(obj['panels']))
        else:
            assert set(obj['parts'])=={e['name'] for e in obj['segments']}
            report[prefix]=dict(kinds=dict(Counter(e['kind'] for e in obj['segments'])),
                optional_quads={k:len(v) for k,v in obj['parts'].items() if k.startswith(('module_solar','module_propulsion','module_graviton'))})
    return report

def package(path):
    with ZipFile(path) as jar:
        assert jar.testzip() is None
        paths=[p for p in list(MODELS.rglob('*.json'))+list(TEX.glob('*.png'))+
               [ASSETS/'geo/quantum_armor.geo.json']]
        for family in ('nano','quantum'):
            for slot in SLOTS:
                paths.extend([ASSETS/'textures/item'/(family+'_'+slot+'.png'),
                              ASSETS/'textures/item/armor'/('item_armor_'+family+'_'+slot+'.png')])
        for p in paths:
            assert jar.read(p.relative_to(ASSETS.parents[1]).as_posix())==p.read_bytes(),p
        assert not any(p.endswith(('.py','.bbmodel')) for p in jar.namelist())
        for cls in ('suit/ModulePanels','suit/TargetingDrive','suit/ModuleSignals','suit/QuantumRig','suit/SuitShell','suit/SuitHandRenderer','render/BakedArmorModel',
                    'suit/QuantumWornMounts','armory/ArmoryPieceRenderer','suit/flight/ThrustLight'):
            assert 'com/miophas/singularity_iteration/common/client/'+cls+'.class' in jar.namelist()
        return dict(resources_checked=len(paths),bytes=path.stat().st_size,
                    resources_bytes=sum(p.stat().st_size for p in paths),
                    png_bytes=sum(p.stat().st_size for p in paths if p.suffix=='.png'))

if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--jar',type=Path)
    args=parser.parse_args()
    result=check()
    if args.jar:result['jar']=package(args.jar)
    print(json.dumps(result,indent=2))
