# SPDX-License-Identifier: Apache-2.0
"""Prove the face lock is unchanged and the two side channels are independently selectable."""
from itertools import product
import json
import hashlib
import numpy as np
from bake import NAMES, MODELS, load
from panel_state import assemble
import preview

def signature(faces):
    return tuple(tuple(q['v']) for q in faces)

def audit(studio,name):
    tier='advanced' if name=='quantum_apex' else name
    obj=load(MODELS/(name+'_helmet.json'))
    assert 'visor' not in obj
    base=obj['parts']['head']
    old_front=signature(q for q in base if q['seg']==1)
    assert all(q['seg']==2 for p in obj['panels'] for g in p['groups'] for q in g['quads'])
    valid={p['id'] for p in obj['panels']}
    assert all(p['face'] in ('east','west','south','up') for p in obj['panels'])
    def image(kit,travel):
        return studio.render(tier,(512,512),0,0,part='helmet',span=15,origin=(0,-5,0),aa=2,
                             loadout=kit,travel=travel)
    bare=image((),0)
    all_units=tuple(('head',k,1 if k in ('blast_warning','quantum_bay_expander') else 2)
                    for k in sorted(valid))
    trials=[((s,k,v),) for s,k,v in all_units]+[all_units]
    # Simultaneous full installation is a visual stress case, independent of slot capacity.
    if name!='nano':
        for i,j in product(range(3),repeat=2):
            kit=tuple(('head',k,g) for k,g in (('ballistic',i),('smart_guidance',j)) if g)
            normal=signature(assemble(obj,kit)['head'])
            assert (normal!=signature(base))==bool(kit)
            for key,grade in (('ballistic',i),('smart_guidance',j)):
                assert (signature(assemble(obj,kit,{key:1.})['head'])!=normal)==bool(grade)
            for t,u in product((0.,.5,1.),repeat=2):
                rows=assemble(obj,kit,{'ballistic':t,'smart_guidance':u})['head']
                assert len(rows)==len(normal)==len(set(signature(rows)))
                assert signature(q for q in rows if q['seg']==1)==old_front
            trials.append(kit)
        for key in ('ballistic','smart_guidance'):
            assert {tuple(p['normal']) for p in obj['panels'] if p['id']==key}=={(-1.,0.,0.),(1.,0.,0.)}
    changed=0
    for kit in trials:
        for travel in (0.,.5,1.):
            rows=assemble(obj,kit,travel)['head']
            assert signature(q for q in rows if q['seg']==1)==old_front
            im=image(kit,travel)
            hits=np.count_nonzero(np.any(np.asarray(bare)!=np.asarray(im),axis=2))
            changed+=int(hits)
            assert hits==0,(name,kit,travel,hits)
    assert assemble(obj,())==obj['parts']
    return dict(front_quads=len(old_front),size=bare.size,rgba_sha256=hashlib.sha256(bare.tobytes()).hexdigest(),
                render_pairs=3*len(trials),changed_pixels=changed,
                independent_side_states=0 if name=='nano' else 81)

if __name__=='__main__':
    studio=preview.Studio()
    print(json.dumps({n:audit(studio,n) for n in NAMES},indent=2))
