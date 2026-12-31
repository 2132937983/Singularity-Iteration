# SPDX-License-Identifier: Apache-2.0
"""What every recording is, what is wrong with it and what became of it: docs/dev/resonance/audio_audit.tsv.

    python3 tools/acoustic_lab/audit.py

One line for each file of src/studio: which events name it, who plays them, length, rate, bits a second, loudness (LUFS; of a single
sound its loudest tenth of a second), true peak, how far the peak stands above the loudness, the frequency half of the energy lies
below, highest frequency that matters, seam of a loop (dB of the jump against the usual step), DC, the file most like it, and what the
JAR has in its place. KB are those in the archive.
"""
import collections, glob, json, os, sys, zlib
from sound import *

COLUMNS=['file','role','events','seconds','kHz','kbit/s','KB before','LUFS','true peak','peak over loudness','half below Hz','up to Hz','seam dB','DC','most alike','alike','now','KB in the JAR']

def listed(x): return x if isinstance(x,list) else [x]
def roles():
    """{event: who plays it}"""
    A=os.path.join(ASSETS,'acoustics'); r={}
    for file,kinds in (('machines','kinds'),('crafts','crafts')):
        for name,k in json.load(open(os.path.join(A,file+'.json')))[kinds].items():
            for l in k.get('layers',[]):
                for s in listed(l['sound']): r.setdefault(s,'loop')
            if 'simple' in k: r.setdefault(k['simple'],'loop, one voice')
            for e in k.get('events',{}).values():
                for s in listed(e['sound']): r.setdefault(s,'once')
    return r
def deflated(path): b=open(path,'rb').read(); c=zlib.compressobj(6,8,-15); return min(len(b),len(c.compress(b)+c.flush()))/1024

def look(a):
    file,role,events=a; p=os.path.join(STUDIO,'sounds',file+'.ogg'); raw,rate=sf.read(p,dtype='float32',always_2d=True); ch=raw.shape[1]; x=raw.mean(1); loop=role.startswith('loop')
    c=checks(x.astype(float),rate,loop); P=np.abs(np.fft.rfft(x.astype(float)))**2; f=np.fft.rfftfreq(len(x),1/rate); run=np.cumsum(P); run/=run[-1]
    seam=20*np.log10((abs(float(x[0]-x[-1]))+1e-6)/(np.median(np.abs(np.diff(x)))+1e-6)) if loop else 0
    edges=np.geomspace(40,16000,33); shape=np.array([10*np.log10(P[(f>=a)&(f<b)].sum()/P.sum()+1e-9) for a,b in zip(edges[:-1],edges[1:])])
    n=max(1,len(x)//24); env=np.array([np.sqrt(np.mean(x[i*n:(i+1)*n]**2)) for i in range(24)]); env/=env.max()+1e-9; print_=np.concatenate([np.maximum(shape,-60)/6,env*4*(not loop)])
    now=os.path.join(ASSETS,'sounds',file+'.ogg'); size=os.path.getsize(p)
    form='score' if not os.path.exists(now) else 'short loop' if loop else 'half the rate' if file.startswith('tac/en/') else 'the same samples'
    return [file,role,' '.join(events),round(len(x)/rate,2),rate/1000,round(size*8/1000*rate/len(x)),round(deflated(p),1),round(c['lufs'],1),c['true_peak'],round(c['true_peak']-c['lufs'],1),
        round(float(f[np.searchsorted(run,.5)])),round(float(f[np.searchsorted(run,.999)])),round(seam,1),round(c['dc'],5),'','',form,round(deflated(now),1) if os.path.exists(now) else 0],print_,(loop,round(len(x)/rate,1))

def main(args):
    from concurrent.futures import ProcessPoolExecutor
    who=roles(); used=collections.defaultdict(set); every=json.load(open(os.path.join(ASSETS,'sounds.json'))); scores=json.load(open(os.path.join(ASSETS,'acoustics/scores.json')))['scores']
    for event,e in every.items():
        for s in e['sounds']:
            n=(s if isinstance(s,str) else s['name']).split(':')[-1]
            if n=='modelled':
                k=scores.get(event); n=(k if isinstance(k,dict) else scores.get(k,{}) if isinstance(k,str) else {}).get('recording','') if k else ''
            if n: used[n].add(event)
    jobs=[]
    for p in sorted(glob.glob(os.path.join(STUDIO,'sounds/**/*.ogg'),recursive=True)):
        n=os.path.relpath(p,os.path.join(STUDIO,'sounds'))[:-4].replace(os.sep,'/'); ev=sorted(used.get(n,())); r=[who.get(e,'once') for e in ev]
        jobs.append((n,'unused' if not ev else 'loop' if 'loop' in r else 'loop, one voice' if 'loop, one voice' in r else 'once',ev))
    with ProcessPoolExecutor(max(1,(os.cpu_count() or 4)-3)) as pool: got=list(pool.map(look,jobs,chunksize=8))
    rows=[g[0] for g in got]; V=np.array([g[1] for g in got])
    for i,row in enumerate(rows):       # the most alike of the same role; 0 is the same sound
        d=np.sqrt(((V-V[i])**2).mean(1)); d[i]=9; d[[k for k in range(len(rows)) if rows[k][1][:4]!=row[1][:4]]]=9; k=int(d.argmin()); row[14],row[15]=rows[k][0],round(float(d[k]),2)
    to=os.path.join(REPO,'docs/dev/resonance/audio_audit.tsv'); os.makedirs(os.path.dirname(to),exist_ok=True)
    with open(to,'w') as f: f.write('\t'.join(COLUMNS)+'\n'+''.join('\t'.join(map(str,r))+'\n' for r in rows))
    t=collections.defaultdict(lambda:[0,0,0,0])
    for r in rows: a=t[r[1]+' -> '+r[16]]; a[0]+=1; a[1]+=r[3]; a[2]+=r[6]; a[3]+=r[17]
    print('%-40s %5s %9s %11s %9s'%('','files','seconds','KB before','KB now'))
    for k,a in sorted(t.items(),key=lambda x:-x[1][2]): print('%-40s %5d %9.0f %11.0f %9.0f'%(k,*a))
    print('unused:',[r[0] for r in rows if r[1]=='unused']); print('peaks over -0.1 dB:',sum(r[8]>-.1 for r in rows),' DC over 0.002:',[r[0] for r in rows if abs(r[13])>.002][:8],' alike under 0.12:',[(r[0],r[14],r[15]) for r in rows if r[15]<.12][:16])
if __name__=='__main__': main(sys.argv[1:])
