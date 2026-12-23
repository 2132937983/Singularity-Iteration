# SPDX-License-Identifier: Apache-2.0
"""Create editable, stowed inspection copies with the actual loadout already installed."""
from collections import Counter
from pathlib import Path
import argparse
import json
from bake import SOURCES, MODELS, NAMES, SLOTS, load, save
import reader
import panel_state as ps

def rows(faces):
    return Counter((tuple(q['v']),tuple(q['n'])) for q in faces)

def equip(name, destination, items=None):
    source=SOURCES/(name+'.bbmodel')
    model=load(source)
    plans=load(SOURCES/(name+'.panels.json'))
    tier='advanced' if name=='quantum_apex' else name
    gear=ps.example(tier) if items is None else items
    levels={(s,key):mk for s,key,mk in gear}
    keys={key for _,key,mk in gear if mk}
    valid={(p['slot'],p['id']) for p in plans}
    if not levels.keys()<=valid: raise ValueError(levels.keys()-valid)
    active=set()
    inset_hosts={p['groups'][0]['name']:p['carrier'] for p in plans if p.get('inset')}
    for panel in plans:
        level=levels.get((panel['slot'],panel['id']),0)
        for g in panel['groups']:
            if ps.matches(g,level,keys):active.add(g['name'])
    if tier=='advanced':active.add('module_propulsion')
    groups={g['uuid']:g for g in model['groups']}
    cubes={e['uuid']:e for e in model['elements']}
    base={}
    retained=[]
    selected=set()
    for node in model['outliner']:
        group=groups[node['uuid']]
        kind,bone,_=group['name'].split('__')
        if kind not in active and not group['visibility']:continue
        group['visibility']=True
        retained.append(node)
        for uid in node['children']:
            block=cubes[uid]
            selected.add(uid)
            block['visibility']=True
            if kind in SLOTS:
                base[bone,tuple(block['from']),tuple(block['to'])]=block
    for node in retained:
        group=groups[node['uuid']]
        kind,bone,_=group['name'].split('__')
        for uid in node['children']:
            block=cubes[uid]
            if not block['name'].endswith(' / skin'): continue
            ref=inset_hosts.get(kind)
            carrier=cubes[ref] if ref else base[bone,tuple(block['from']),tuple(block['to'])]
            face,=[k for k,v in block['faces'].items() if v['texture'] is not None]
            assert carrier['faces'][face]['texture'] is not None
            carrier['faces'][face]['texture']=None
    model.update(name=name+'_equipped',groups=[groups[n['uuid']] for n in retained],outliner=retained,
                 elements=[x for x in model['elements'] if x['uuid'] in selected])
    destination.mkdir(exist_ok=True,parents=True)
    result=destination/(name+'_equipped.bbmodel')
    if result.resolve().parent==SOURCES.resolve():raise ValueError('Use a separate preview directory')
    save(result,model)
    expected=Counter()
    for slot in SLOTS:
        obj=load(MODELS/(name+'_'+slot+'.json'))
        for faces in ps.assemble(obj,gear).values():expected.update(rows(faces))
    if tier=='advanced':
        expected.update(rows(load(MODELS/'quantum_mounts.json')['parts']['module_propulsion']))
    actual=Counter()
    for faces in reader.read(result).values():actual.update(rows(faces))
    assert actual==expected, (result,sum((actual-expected).values()),sum((expected-actual).values()))
    print(result.name,len(model['elements']),'cubes',sum(expected.values()),'quads')
    return result

if __name__=='__main__':
    cli=argparse.ArgumentParser(description=__doc__)
    cli.add_argument('--out',type=Path,required=True)
    cli.add_argument('--model',choices=NAMES)
    cli.add_argument('--unit',action='append',help='slot/key/grade, repeatable')
    args=cli.parse_args()
    items=None
    if args.unit:
        if not args.model:cli.error('Use --model when choosing units')
        items=tuple((s,u,int(t)) for s,u,t in (v.split('/') for v in args.unit))
    for name in ([args.model] if args.model else NAMES):equip(name,args.out,items)
