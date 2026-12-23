# SPDX-License-Identifier: Apache-2.0
"""Offline counterpart of ModulePanels. Input is the baked mesh, not design recipes."""
from copy import deepcopy
import numpy as np

PAIRS=(('myofiber','kinetic_generator'),('thermoregulator','heat_sink_fins'),
       ('optical_camo','thermal_camo'),('ballistic','smart_guidance'),
       ('entity_esp','behavior_predictor'),('phase_jump_drive','coherence_capacitor'),
       ('ore_scanner','resonance_field'),('compute_core','entanglement_relay'))
EXAMPLES={
 'nano':(('blast_warning','toxin_filter','recon_cloud'),('emp_emitter','heat_sink_fins','thermoregulator'),
         ('myofiber','kinetic_generator','heat_sink_fins'),('gecko_setae','shock_gel','self_repair')),
 'quantum':(('entity_esp','behavior_predictor','ballistic','smart_guidance'),
            ('compute_core','entanglement_relay','deflector'),('phase_jump_drive','coherence_capacitor'),
            ('ore_scanner','resonance_field')),
 'advanced':(('entity_esp','behavior_predictor','ballistic','smart_guidance'),
            ('compute_core','entanglement_relay','phase_modulator'),('phase_jump_drive','coherence_capacitor'),
            ('ore_scanner','resonance_field'))}

def example(tier):
    return tuple((slot,unit,2) for slot,ids in zip(('head','chest','legs','feet'),EXAMPLES[tier]) for unit in ids)

def matches(g,grade,active):
    if not grade or g.get('mk',grade)!=grade: return False
    pair=g.get('pair')
    return not pair or ((pair.lstrip('!') in active) != pair.startswith('!'))

def matrix(g,t):
    m=np.eye(3)
    shift=np.multiply(g.get('move',(0,0,0)),float(t))
    if 'turn' in g:
        turn=g['turn']
        angle=np.deg2rad(turn[0]*t)
        x,y,z=turn[1:4]
        r=np.array([[0,-z,y],[z,0,-x],[-y,x,0]])
        m=m+np.sin(angle)*r+(1-np.cos(angle))*r@r
        pivot=np.array(turn[4:])
        shift+=pivot-m@pivot
    return m,shift

def pose(g,t):
    if not t or ('move' not in g and 'turn' not in g):
        return g['quads']
    m,d=matrix(g,t)
    faces=deepcopy(g['quads'])
    for q in faces:
        row=np.array(q['v'],dtype=float).reshape(4,5)
        row[:,:3]=row[:,:3]@m.T+d
        q['v']=row.ravel().tolist()
        q['n']=(m@q['n']).tolist()
    return faces

def assemble(piece,loadout,travel=0,combo=True):
    panels=piece.get('panels',())
    levels={(s,u):mk for s,u,mk in loadout}
    active={u for s,u,mk in loadout if mk} if combo else set()
    parts=dict(piece['parts'])
    replaced=set()
    for p in panels:
        grade=levels.get((p['slot'],p['id']))
        if not grade: continue
        bone,target=p['part'],p['replace']
        assert (bone,target) not in replaced
        replaced.add((bone,target))
        if parts[bone] is piece['parts'][bone]:parts[bone]=list(parts[bone])
        parts[bone][target]=None
        t=travel.get(p['id'],0) if isinstance(travel,dict) else travel
        for g in p['groups']:
            if matches(g,grade,active):parts[bone].extend(pose(g,t))
    for bone in {b for b,_ in replaced}:
        parts[bone]=[q for q in parts[bone] if q is not None]
    return parts
