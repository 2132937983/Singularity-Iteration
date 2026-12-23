# SPDX-License-Identifier: Apache-2.0
"""Default: read edited .bbmodel sources. --design reconstructs them from recipes."""
import argparse
import base64
from collections import defaultdict
from io import BytesIO
import json
from pathlib import Path
from PIL import Image
import shells, fittings, reader, surface, icons, panels
from mesh import DIR, SLOTS

ROOT=DIR.parents[1]
ASSETS=ROOT/'src/main/resources/assets/mio_icif'
MODELS=ASSETS/'armor_models'
TEX=ASSETS/'textures/models/armor'
NAMES=('nano','quantum','quantum_apex')
SOURCES=DIR/'sources'
SOURCE='tools/atelier/sources/'
BY_SLOT=dict(head='helmet',chest='chestplate',legs='leggings',feet='boots')

def save(path,obj,pretty=False):
    payload=json.dumps(obj,ensure_ascii=False,allow_nan=False,**(dict(indent=2) if pretty else dict(separators=(',',':'))))
    path.write_text(payload+'\n',encoding='utf8',newline='\n')

def model(name,parts,source,n,changes=None):
    save(MODELS/(name+'.json'),dict(format='mio_icif:baked_armor/1',texture_size=[n,n],
         source=SOURCE+source+'.bbmodel',gimmicks=False,parts=parts,panels=changes or []))

def load(path):
    return json.loads(path.read_bytes())

def design(rows):
    SOURCES.mkdir(exist_ok=True)
    frames=[shells.build(i) for i in range(3)]
    for i,m in enumerate(frames):
        if i==0:
            for tier in (1,2):
                key='solar_array_'+str(tier)
                m.lands[key]=('head',False)
                fittings.solar(m,tier,key,True)
        else:
            for row in rows:
                m.lands[row['name']]=(row['part'],row['kind'] not in ('unit','bay','frame_core'))
            fittings.flight(m)
            for tier in (1,2,3): fittings.solar(m,tier,'module_solar_array_'+str(tier))
        save(SOURCES/(m.name+'.panels.json'),panels.design(m),True)
    for family in (frames[:1],frames[1:]):
        textures,charts=surface.atlas(family)
        for frame in family:
            frame.save(SOURCES/(frame.name+'.bbmodel'),textures['base'],charts)
            print(frame.name,len(frame.elems),'cubes,',sum(e['visibility'] for e in frame.elems),'visible')
        for layer in ('glow','mount','accent'):
            if layer=='mount' and family[0].name=='nano':continue
            textures[layer].getchannel('A').save(SOURCES/(family[0].name+'_'+layer+'.png'))

def unpack(name):
    path=SOURCES/(name+'.bbmodel')
    data=load(path)
    image=Image.open(BytesIO(base64.b64decode(data['textures'][0]['source'].split(',')[-1]))).convert('RGBA')
    assert image.size==(data['resolution']['width'],data['resolution']['height'])
    pieces={slot:defaultdict(list) for slot in SLOTS}
    extra=defaultdict(list)
    for key,quads in reader.read(path).items():
        role,bone,seg=key.split('__')
        if role in SLOTS: pieces[role][bone].extend(quads)
        else: extra[role].extend(quads)
    return image,pieces,extra

def textures(name,base):
    rgb=base.convert('RGB')
    from PIL import ImageChops
    r,g,b=rgb.split()
    mono=ImageChops.lighter(ImageChops.lighter(r,g),b).convert('RGBA')
    def mask(s):
        return Image.open(SOURCES/(name+'_'+s+'.png')).convert('L')
    def apply(alpha):
        # Preserve transparent black for additive passes with no alpha discard.
        result=Image.new('RGBA',base.size)
        result.paste(mono,(0,0),alpha)
        return result
    accent=mask('accent')
    return dict(base=base,plating=apply(ImageChops.subtract(base.getchannel('A'),accent)),
                accent=apply(accent),glow=apply(mask('glow')),mount=apply(mask('mount')) if name=='quantum' else None)

def bake(reset=False):
    rows=load(DIR/'sockets.json')
    rows=[e for e in rows if e['kind'] not in ('unit','bay')]
    for e in rows:
        if e['kind']=='mach_rail':e['moving']=True
    if reset:design(rows)
    nm,one,nparts=unpack('nano')
    qm,two,qparts=unpack('quantum')
    am,three,aparts=unpack('quantum_apex')
    plan={family:panels.attach(load(SOURCES/(family+'.panels.json')),body,extras)
          for family,body,extras in zip(NAMES,(one,two,three),(nparts,qparts,aparts))}
    if qm.tobytes()!=am.tobytes() or aparts!=qparts:
        raise ValueError('Quantum shells must share a texture and motion hardware. Update both sources.')
    for e in rows:
        body=qparts[e['name']]
        assert body,e
        if e['moving'] or e['kind'] in ('hover_strip','rcs'):
            for pieces in (two,three):
                pieces[BY_SLOT[e['slot']]][e['part']].extend(body)
    save(MODELS/'quantum_mounts.json',dict(segments=rows,parts=qparts))
    for name,pieces,texture in zip(NAMES,(one,two,three),(nm,qm,am)):
        for slot,parts in pieces.items():model(name+'_'+slot,parts,name,texture.width,plan[name][slot])
        print(name,sum(len(q) for p in pieces.values() for q in p.values()),'quads')
        if name!='quantum_apex':
            maps=textures(name,texture)
            for slot in SLOTS:
                for channel in ('base','plating','accent','glow'):
                    maps[channel].save(TEX/(name+'_'+slot+('' if channel=='base' else '_'+channel)+'.png'))
            if name=='quantum':
                maps['mount'].save(TEX/'quantum_mounts_glow.png')
            else:
                nm.save(TEX/'nano_modules.png')
                # Module lamps take a white intensity multiplier. Keep their own green.
                lamps=Image.new('RGBA',nm.size)
                lamps.paste(nm,(0,0),maps['glow'].getchannel('A'))
                lamps.save(TEX/'nano_modules_glow.png')
    icons.write(ASSETS/'textures/item')
    for tier in (1,2):
        faces=nparts.pop('solar_array_'+str(tier))
        segments=[dict(name='base',part='head',emissive=False,quads=faces[:18]),
                  dict(name='leaves',part='head',emissive=False,glow='solar',quads=faces[18:],
                       anim=dict(type='deploy',axis=[1,0,0],pivot=[0,-9.74,5.24],open=0,closed=-9,drive='solar'))]
        save(MODELS/'attachments'/f'solar_array_{tier}_nano_helmet.json',
             dict(format='mio_icif:core_attachment/1',source=SOURCE+'nano.bbmodel',base='nano_helmet',
                  texture='mio_icif:textures/models/armor/nano_modules.png',texture_size=list(nm.size),segments=segments))
    # Keep a small compatibility index at the original resource path.
    assert not nparts
    index=defaultdict(list)
    for records in plan['nano'].values():
        for p in records:
            index[p['id']+'_'+p['slot']].append({k:p[k] for k in ('part','host','face','side')})
    save(MODELS/'nano_modules.json',dict(format='mio_icif:panel_index/1',parts={},panels=index))
    path=MODELS/'quantum_bindings.json'
    bind=load(path)
    pivots={o['name']:o['pivot'] for o in load(ASSETS/'geo/quantum_armor.geo.json')['minecraft:geometry'][0]['bones'] if 'pivot' in o}
    for socket in bind['flight']['sockets']:
        normal=[i*j for i,j in zip(socket['outward'],(1,-1,1))]
        face=next(q for q in qparts[socket['bone']] if q['n']==normal)
        x,y=[[round(v*qm.width,3) for v in face['v'][i::5]] for i in (3,4)]
        socket['atlas_rect']=[min(x),min(y),max(x)-min(x),max(y)-min(y)]
        socket['pivot']=pivots[socket['bone']]
    bind['source_mod_version']='0.1.11.444'
    bind['flight']['boost']='The slide rails and pod shells share a rigid hinge. Both are visible at rest and move with the boost clip.'
    save(path,bind,True)
    for name,core in (('advanced_quantum_chestplate','module_propulsion'),('heavy_quantum_chestplate','module_graviton')):
        parts=dict(three['chestplate'])
        parts['body']=parts['body']+qparts[core]
        model(name,parts,'quantum_apex',am.width)
        am.save(TEX/(name+'.png'))
        lum=am.convert('L').convert('RGBA')
        lum.putalpha(am.getchannel('A'))
        lum.save(TEX/(name+'_lum.png'))

if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--design',action='store_true',help='overwrite editable sources using recipes')
    bake(parser.parse_args().design)
