# SPDX-License-Identifier: Apache-2.0
"""Standalone inspection copies at the Blockbench viewport centre. Never overwrite the wearables."""
from pathlib import Path
import argparse
from collections import Counter
from tempfile import TemporaryDirectory
import reader
from equip import equip
from bake import load,save,MODELS
from panel_state import assemble

# As worn in helmets.png and nape.png, with two additional single fire-control configurations.
def variants(name):
    if name=='nano':
        yield 'side',('blast_warning','toxin_filter','self_repair')
        yield 'rear',('recon_cloud','micro_capacitor','jammer')
    else:
        yield 'side',('ballistic','smart_guidance','entity_esp','behavior_predictor')
        yield 'rear',('holomap','grid_telemetry','self_repair','quantum_bay_expander')
        yield 'vent',('toxin_filter','blast_warning','entity_esp','behavior_predictor')
        yield 'ballistic',('ballistic',)
        yield 'guidance',('smart_guidance',)

def key(q,shift):
    v=list(q['v'])
    for i in range(1,20,5):v[i]=round(v[i]-shift,6)
    return tuple(v),tuple(q['n'])

def copies(out):
    out.mkdir(parents=True,exist_ok=True)
    with TemporaryDirectory(dir=out) as work:
        for model in ('nano','quantum','quantum_apex'):
            obj=load(MODELS/(model+'_helmet.json'))
            for variant,ids in variants(model):
                gear=tuple(('head',u,1 if u in ('quantum_bay_expander','blast_warning') else 2) for u in ids)
                path=equip(model,Path(work),gear)
                data=load(path)
                groups=[g for g in data['groups'] if g['name'].split('__')[1]=='head']
                group_keys={g['uuid'] for g in groups}
                nodes=[n for n in data['outliner'] if n['uuid'] in group_keys]
                wanted={k for n in nodes for k in n['children']}
                cubes=[c for c in data['elements'] if c['uuid'] in wanted]
                for elem in groups+cubes:
                    for field in ('from','to','origin'):
                        if field in elem:elem[field][1]=round(elem[field][1]-20,6)
                target=out/(model+'-'+variant+'.bbmodel')
                data.update(name=target.stem,elements=cubes,outliner=nodes,groups=groups)
                save(target,data)
                before=Counter(key(q,0) for q in assemble(obj,gear)['head'])
                after=Counter(key(q,20) for group in reader.read(target).values() for q in group)
                assert before==after,(target,len(before),len(after))
                print(target.name,len(cubes),'cubes',sum(after.values()),'quads')

if __name__=='__main__':
    cli=argparse.ArgumentParser(description=__doc__)
    cli.add_argument('--out',required=True,type=Path)
    copies(cli.parse_args().out)
