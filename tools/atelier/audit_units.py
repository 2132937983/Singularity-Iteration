# SPDX-License-Identifier: Apache-2.0
"""Offline socket checks against the final Cubes, including mutually exclusive loadouts."""
import json
import re
import numpy as np
from PIL import Image
import check_ports as cp
from bake import NAMES,MODELS,TEX,SOURCES,ROOT,load
import panel_state as state
from mesh import SLOTS

SHARED={'blast_warning','threat_sensor','self_repair','hydrophobic','kinetic_generator','toxin_filter'}
SINGLE={'blast_warning','threat_sensor','coherence_capacitor','entanglement_relay','compute_core'}
BAY='quantum_bay_expander'


def registered():
    src=(ROOT/'src/main/java/com/miophas/singularity_iteration/common/suit/SuitModuleType.java').read_text(encoding='utf8')
    rx=r'\bunit\("([a-z_0-9]+)", *0x[0-9a-fA-F]+, *([A-Z, ]+)\)(.*?)(?:\),\n|\);\n)'
    found=re.findall(rx,src,re.S)
    assert len(found)==33
    assert {i for i,_,tail in found if '.shared(' in tail}==SHARED
    assert {i for i,_,tail in found if '.mk2(' not in tail}==SINGLE
    data={'nano':set(),'quantum':set()}
    for i,slots,tail in found:
        for fam in data:
            if i in SHARED or (('.nano(' in tail)==(fam=='nano')):
                data[fam].update((i,sl.strip().lower()) for sl in slots.split(','))
    return data

def edges(boxes):
    centers=np.asarray([b.center for b in boxes])
    half=np.asarray([np.abs(b.rotation)@b.half for b in boxes])
    return centers-half,centers+half

def pairs(first,second):
    a,b=edges(first)
    c,d=edges(second)
    depth=(np.minimum(b[:,None],d[None])-np.maximum(a[:,None],c[None])).min(2)
    for i,j in zip(*np.where(depth>1e-5)):
        one,two=first[i],second[j]
        plain=np.allclose(one.rotation,two.rotation,atol=1e-8)
        dz=depth[i,j] if plain and abs(one.rotation[0,0]*one.rotation[1,1]*one.rotation[2,2])>.9999999 else -cp.gap(one,two)
        if dz>1.e-5:
            same=False
            if plain:
                delta=one.rotation.T @ (one.center-two.center)
                diff=one.half-two.half
                same=min(abs(delta-diff).min(),abs(delta+diff).min())<.0001
            yield i,j,float(dz),bool(same)


def check(name,manifest):
    family='nano' if name=='nano' else 'quantum'
    actual,second,moved,linked,owned=set(),set(),set(),set(),set()
    sample=0
    count=0
    lit=0
    for slot in SLOTS:
        piece=load(MODELS/f'{name}_{slot}.json')
        assert state.assemble(piece,())==piece['parts']
        assert 0<len(piece['panels'])<=31
        glow=np.array(Image.open(TEX/f'{family}_{slot}_glow.png'))[:,:,3]
        for p in piece['panels']:
            key=(p['id'],p['slot'])
            actual.add(key)
            target=(slot,p['part'],p['replace'])
            assert target not in owned
            owned.add(target)
            original=piece['parts'][p['part']][p['replace']]
            skin=p['groups'][0]['quads'][0]
            assert skin['n']==original['n']
            restored=np.array(skin['v']).reshape(4,5)[:,:3]+np.array(skin['n'])*p.get('inset',0)
            np.testing.assert_allclose(restored,np.array(original['v']).reshape(4,5)[:,:3],atol=1e-6,rtol=0)
            assert len({g['pair'].lstrip('!') for g in p['groups'] if 'pair' in g})<=1
            for g in p['groups']:
                if g.get('mk')==2:second.add(key)
                if 'pair' in g:linked.add((key[0],g['pair'].lstrip('!')))
                if 'turn' in g or 'move' in g:
                    moved.add(key[0])
                    assert state.pose(g,1.)!=g['quads']
                    assert state.pose(g,0.)==g['quads']
                for face in g['quads']:
                    count+=1
                    assert face.get('seg')==original.get('seg')
                    uv=np.rint(np.array(face['v']).reshape(4,5)[:,3:]*len(glow)).astype(int)
                    x,y=uv.min(0)
                    X,Y=uv.max(0)
                    light=bool(glow[y:Y,x:X].any())
                    assert light==g.get('lamp',False),(name,key,g['name'])
                    lit+=int(light)
        for unit,part in {(v['id'],v['slot']) for v in piece['panels']}:
            a=state.assemble(piece,((part,unit,1),))
            b=state.assemble(piece,((part,unit,2),))
            assert a!=piece['parts'] and (a==b)==(unit in SINGLE|{BAY}),unit
            assert state.assemble(piece,())==piece['parts']
        sample+=sum(map(len,state.assemble(piece,state.example('advanced' if name=='quantum_apex' else name)).values()))
    expected=set(manifest)
    if family=='quantum':expected.update((BAY,s) for s in ('head','chest','legs','feet'))
    assert actual==expected,actual^expected
    assert second=={k for k in expected if k[0] not in SINGLE|{BAY}}
    pairs0=state.PAIRS[:3] if family=='nano' else state.PAIRS[3:]
    assert linked=={k for a,b in pairs0 for k in ((a,b),(b,a))},linked
    return dict(host_faces=len(owned),mounts=len(manifest),mk2=len(second),pairs=len(pairs0),
                moving=sorted(moved),quads_including_alternatives=count,lit_quads=lit,
                sample_equipped_quads=sample)

if __name__=='__main__':
    registry=registered()
    result={name:check(name,registry['nano' if name=='nano' else 'quantum']) for name in NAMES}
    print(json.dumps(result,indent=2))
