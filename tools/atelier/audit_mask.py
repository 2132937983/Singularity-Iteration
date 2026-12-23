# SPDX-License-Identifier: Apache-2.0
"""Read-only face audit. Run from the repo (or source kit), with the atelier.6 source ZIP.
Atlas coordinates may move. Every unchanged face must have the same positions, normals,
local UVs and complete texel rectangle, including alpha, glow and tint layers.
"""
import argparse
import base64
from collections import Counter, defaultdict
from hashlib import sha256
from io import BytesIO
import json
from pathlib import Path
import re
import sys
from zipfile import ZipFile

from PIL import Image

sys.dont_write_bytecode = True
SHA = 'b9a417733fd2dedeb8b048a513aad3c527bda3a325e5f6e1f4b8b6c11deffd27'
BB = 'tools/atelier/sources/'
RES = 'src/main/resources/'
ROOT = RES + 'assets/mio_icif/'
MD = ROOT + 'armor_models/'
TX = ROOT + 'textures/models/armor/'
ITEM = ROOT + 'textures/item/'
ICON = ITEM + 'nano_helmet.png'
LARGE = ITEM + 'armor/item_armor_nano_helmet.png'
SLOTS = ('helmet','chestplate','leggings','boots')
SOLAR = {f'solar_array_{i}': MD+f'attachments/solar_array_{i}_nano_helmet.json' for i in (1,2)}
VISOR = 'helmet__head__1'
EXCEPTIONS = {BB+'nano.bbmodel',BB+'nano_glow.png',BB+'nano_accent.png',ICON,LARGE,*SOLAR.values(),
              TX+'nano_modules.png', TX+'nano_modules_glow.png'}
for slot in SLOTS:
    EXCEPTIONS.add(MD+'nano_'+slot+'.json')
    EXCEPTIONS.update(TX+'nano_'+slot+suffix+'.png' for suffix in ('','_glow','_accent','_plating'))


def check(ok, why):
    if not ok:
        raise ValueError(str(why))


def current(path):
    return Path(path).read_bytes()


def image(raw, mode='RGBA'):
    with Image.open(BytesIO(raw)) as im:
        return im.convert(mode)


def omit(obj,*keys):
    return {k:v for k,v in obj.items() if k not in keys}


def layers(get, obj):
    base = image(base64.b64decode(obj['textures'][0]['source'].split(',')[1]))
    result = {'base':base}
    check(base.size == (128,128), 'Model atlas size')
    for suffix in ('','_glow','_accent','_plating'):
        key = suffix[1:] or 'base'
        for slot in SLOTS:
            tex = image(get(TX+'nano_'+slot+suffix+'.png'))
            check(tex.size == base.size and tex.tobytes()==result.setdefault(key,tex).tobytes(), (slot,key))
    check(get(TX+'nano_modules.png')==get(TX+'nano_helmet.png'), 'Module base texture')
    result['module_glow'] = image(get(TX+'nano_modules_glow.png'))
    for key in ('glow','accent'):
        alpha = image(get(BB+'nano_'+key+'.png'),'L')
        check(alpha.size==base.size and alpha.tobytes()==result[key].getchannel('A').tobytes(),(key,'source mask'))
    return result


def sample(q, atlas):
    """Local corner UVs preserve mirrors and quarter turns. Compare pixels directly, not a thumbnail."""
    v=q['v']
    xyz=tuple(tuple(v[i:i+3]) for i in range(0,20,5))
    uv=[(v[i+3]*128,v[i+4]*128) for i in range(0,20,5)]
    check(all(abs(t-round(t))<.0001 and 0<=t<=128 for p in uv for t in p),'Unexpected UV grid')
    x,y = zip(*[(round(u),round(w)) for u,w in uv])
    rect = (min(x),min(y),max(x),max(y))
    check(rect[2]>rect[0] and rect[3]>rect[1], 'Empty UV rectangle')
    local=tuple((a-rect[0],b-rect[1]) for a,b in zip(x,y))
    data=tuple(layer.crop(rect).tobytes() for layer in atlas.values())
    return xyz,tuple(q['n']),local,data


def snapshot(get, reader):
    obj=json.loads(get(BB+'nano.bbmodel'))
    atlas=layers(get,obj)
    elements={c['uuid']:c for c in obj['elements']}
    groups={g['uuid']:g for g in obj['groups']}
    check(len(elements)==len(obj['elements']) and len(groups)==len(obj['groups']),'Duplicate UUID')
    metadata=[omit(obj,'textures','outliner','elements'),[omit(t,'source') for t in obj['textures']]]
    static, editable, streams = {}, defaultdict(list), {}
    seen=set()
    counts=Counter()
    for node in obj['outliner']:
        g=groups[node['uuid']]
        section=g['name']
        role,bone,lock=section.split('__')
        check(section not in streams and g.get('export',True), section)
        streams[section]=[]
        static[section]=[]
        for uid in node['children']:
            check(uid not in seen,(section,uid))
            seen.add(uid)
            cube=elements[uid]
            code=cube['name'].split()[0]
            allowed=section==VISOR and re.fullmatch(r'V(?:04|05|13|1[4-9]|[2-9][0-9])',code)
            check(cube['type']=='cube' and cube['export'] and not cube['box_uv'],cube['name'])
            transforms=reader._rotation(cube)+reader._rotation(g)
            faces=[]
            for corners,normal in reader.gecko_quads(cube,128,128):
                q=reader._quad(corners,normal,transforms,reader.PIVOT[bone],int(lock))
                check(q is not None,cube['name'])
                streams[section].append(q)
                face=sample(q,atlas)
                faces.append(face)
                if allowed:
                    check(min(p[1] for p in face[0])>=-4.330001,('Above lower eye edge',cube['name']))
                else:
                    counts['faces']+=1
                    counts['texels']+=len(face[-1][0])//4
                    counts['module_faces']+=int(role.startswith('panel_'))
                    counts['helmet_faces']+=int(role=='helmet')
            check(faces, (section,cube['name']))
            # Index-derived UUIDs shift after a new grille cube is inserted. Compare authored values.
            row=(omit(cube,'faces','uuid'),faces)
            if allowed:
                editable[code].append(row)
                counts['editable_faces']+=len(faces)
            else:
                static[section].append(row)
                counts['cubes']+=1
    check(seen==elements.keys() and len(streams)==len(groups),'Unbound source geometry')
    # Each BB section must reproduce its shipped local quads exactly, including normals and UV.
    expected=defaultdict(lambda:defaultdict(list))
    extras={}
    for name,faces in streams.items():
        role,bone,lock=name.split('__')
        if role in SLOTS:
            expected[role][bone].extend(faces)
        else:
            check(role not in extras,role)
            extras[role]=faces
    for slot in SLOTS:
        piece=json.loads(get(MD+'nano_'+slot+'.json'))
        check(piece['parts']==expected[slot],(slot,'baked geometry differs from Blockbench'))
        metadata.append(omit(piece,'parts','panels'))
        for p in piece['panels']:
            for group in p['groups']:
                check(group.pop('quads')==extras.pop(group['name']),group['name'])
            metadata.append(p)
            counts['module_hosts']+=1
    for name,path in SOLAR.items():
        item=json.loads(get(path))
        faces=extras.pop(name)
        for seg,chunk in zip(item['segments'],(faces[:18],faces[18:]),strict=True):
            check(seg.pop('quads')==chunk, (name,seg['name']))
        metadata.append(item)
    check(not extras,'Extra BB groups')
    return metadata,static,dict(editable),dict(counts)


def inventory(old):
    pictures=[]
    for get in (old,current):
        lo,hi=image(get(ICON)),image(get(LARGE))
        check(lo.size==(16,16) and hi.size==(32,32),'Item icon dimensions')
        check(lo.resize(hi.size,Image.Resampling.NEAREST).tobytes()==hi.tobytes(),'32x icon inconsistent')
        pictures.append(lo)
    changed=[(x,y) for y in range(16) for x in range(16)
             if pictures[0].getpixel((x,y))!=pictures[1].getpixel((x,y))]
    check(all(y>=8 for x,y in changed),('Item upper half changed',changed))
    return dict(changed_16=len(changed),changed_32=4*len(changed),rows_16=sorted({y for _,y in changed}))


def compare(archive,jar=None):
    check(sha256(archive.read_bytes()).hexdigest()==SHA,'Invalid baseline')
    with ZipFile(archive) as z:
        files={k for k in z.namelist() if k.startswith((BB,RES,'src/main/java/'))}
        frozen=files-EXCEPTIONS
        frozen.update(('tools/atelier/reader.py','tools/gen_suit_armor.py'))
        check(EXCEPTIONS<=files,'Baseline incomplete')
        for path in sorted(frozen):
            check(z.read(path)==current(path),('Changed frozen file',path))
        sys.path.insert(0,str(Path('tools/atelier').resolve()))
        import reader
        original,prior,edits0,before=snapshot(z.read,reader)
        updated,after,edits1,stats=snapshot(current,reader)
        check(original==updated,'Group, item metadata or module mapping changed')
        check(prior.keys()==after.keys(),'BB group set changed')
        for group in prior:
            a,b=prior[group],after[group]
            check(len(a)==len(b),('Unexpected cube count',group))
            for i,(u,v) in enumerate(zip(a,b)):
                check(u[0]==v[0],(group,i,u[0]['name'],'Cube parameters changed'))
                check(len(u[1])==len(v[1]),(group,i,u[0]['name'],'Face count changed'))
                for j,(x,y) in enumerate(zip(u[1],v[1])):
                    for k,label in enumerate(('XYZ','normal','local UV','sampled texels')):
                        check(x[k]==y[k],(group,i,u[0]['name'],j,label))
        changed=sorted(k for k in edits0.keys()|edits1.keys() if edits0.get(k)!=edits1.get(k))
        icons=inventory(z.read)
        runtime=sorted(k for k in files if k.startswith(RES))
        if jar:
            with ZipFile(jar) as build:
                for k in runtime:
                    check(build.read(k[len(RES):])==current(k),('JAR mismatch',k))
        return dict(result='pass',baseline_sha256=SHA,changed_group=VISOR if changed else None,
                    changed_codes=changed,editable_faces=[before.pop('editable_faces'),stats.pop('editable_faces')],
                    frozen=stats,bb_groups=len(prior),texture_layers=['base','glow','accent','plating','module_glow'],
                    quantum_frozen_files=sum('quantum' in Path(k).name for k in frozen if k.startswith((BB,RES))),
                    icons=icons,jar_assets_checked=len(runtime) if jar else 0)


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--archive',type=Path,required=True)
    parser.add_argument('--jar',type=Path)
    parser.add_argument('--out',type=Path)
    opt=parser.parse_args()
    answer=json.dumps(compare(opt.archive,opt.jar),indent=2)+'\n'
    if opt.out:
        opt.out.write_text(answer,encoding='utf-8')
    print(answer,end='')
