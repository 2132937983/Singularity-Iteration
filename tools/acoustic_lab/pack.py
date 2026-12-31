# SPDX-License-Identifier: Apache-2.0
"""Makes the sound files of the JAR (src/main) out of the recordings (src/studio).

    python3 tools/acoustic_lab/pack.py           writes them, and the entries of sounds.json that change
    python3 tools/acoustic_lab/pack.py --check   says whether anything is out of date

A loop with a score (fit.py) gets no file: sounds.json names `modelled` for it. Every other loop is cut to the few seconds that
resemble all of it most; the mixer of the game wanders through them (dsp/Playhead). A single sound keeps every sample it has, only
the packing of its file is better (vorbis_pack.py). A voice of the radio has nothing above 11 kHz: it is kept at half the rate.
"""
import io, json, os, sys, hashlib
from sound import *
from fit import SCORES, bodies, files, period
from vorbis_pack import shrink

SECONDS, FADE = 6.0, 0.06
VOICES = 'tac/en/'          # half the rate: less than a 5000th of the power may lie above 11 kHz
OUT = os.path.join(ASSETS, 'sounds')
LIST = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'packed.json')     # what was made out of what

def encode(x,rate,quality):
    b=io.BytesIO(); f=sf.SoundFile(b,'w',rate,1,format='OGG',subtype='VORBIS',compression_level=1-quality)
    for i in range(0,len(x),4096): f.write(x[i:i+4096].astype('float32'))
    f.close(); return shrink(b.getvalue())

def piece(x):
    """The part of a long loop that has its statistics, closed to a loop."""
    n=x/np.sqrt(np.mean(x*x)); st=stats(n); per=period(n); L=int(SECONDS*FS); fade=int(FADE*FS)
    if per: L=int(round(max(5,round(SECONDS/per[0]))*per[0]*FS))        # five strokes at least, or one hears them come back
    if len(x)<L*1.3: return x
    best=None
    for a in np.linspace(0,len(x)-L-3*fade,16).astype(int):
        d=distance(st,stats(n[a:a+L]))
        if best is None or total(d)<best[0]: best=(total(d),a)
    a=best[1]; head=x[a:a+fade]; most=None
    for k in range(-fade//2,fade//2) if not per else range(-fade//8,fade//8):       # where the end goes on as the beginning does
        tail=x[a+L+k:a+L+k+fade]; c=float(np.dot(head,tail)/(np.linalg.norm(head)*np.linalg.norm(tail)+1e-9))
        if most is None or c>most[0]: most=(c,k)
    c,k=max(0,most[0]),most[1]; y=x[a:a+L+k].copy(); t=(np.arange(fade)+.5)/fade; tail=x[a+L+k:a+L+k+fade]
    y[:fade]=head*(t+(1-c)*(np.sin(t*np.pi/2)-t))+tail*(1-t+(1-c)*(np.cos(t*np.pi/2)-1+t)); return y

def texture(name):
    y=piece(load(name)); P=psd(y,8192); f=np.arange(4097)*FS/8192; rate=48000
    for r in (32000,24000,16000):
        if P[f>r*.44].sum()<P.sum()*1e-5: rate=r
    if rate!=FS:                    # round: the loop stays closed
        n=len(y)//(FS//1000)*(FS//1000); w=y[:n]; z=resample_poly(np.concatenate([w[-4800:],w,w[:4800]]),rate//1000,FS//1000); k=4800*rate//FS; y=z[k:k+n*rate//FS]
    y=y*min(1,.92/np.abs(y).max()); return encode(y,rate,.3)

def one(job):
    kind,name=job; data=open(os.path.join(STUDIO,'sounds',name+'.ogg'),'rb').read()
    if kind=='loop': return name,texture(name)
    if name.startswith(VOICES):
        x,rate=sf.read(io.BytesIO(data)); P=psd(x,4096); f=np.arange(2049)*rate/4096
        if P[f>rate*.23].sum()>P.sum()/5000: raise ValueError(name+' has more above than a voice')
        y=resample_poly(x,1,2); return name,encode(y*min(1,.95/np.abs(y).max()),rate//2,.5)
    small=shrink(data); a,b=(sf.read(io.BytesIO(x),dtype='float32')[0] for x in (data,small))       # libvorbis is stricter than the game
    if a.tobytes()!=b.tobytes(): raise ValueError(name+' does not sound the same')
    return name,small

def main(args):
    from multiprocessing import Pool
    scores=json.load(open(SCORES))['scores']; at=bodies(); of=files(scores); made=set(v['recording'] for v in scores.values() if isinstance(v,dict) and 'recording' in v)
    names=sorted(os.path.relpath(os.path.join(d,f),os.path.join(STUDIO,'sounds'))[:-4].replace(os.sep,'/') for d,_,fs in os.walk(os.path.join(STUDIO,'sounds')) for f in fs if f.endswith('.ogg'))
    jobs=[('loop' if any(e in at for e in of.get(n,[])) else 'once',n) for n in names if n not in made]; key={}
    tool=hashlib.sha1(b''.join(open(os.path.join(os.path.dirname(os.path.abspath(__file__)),f),'rb').read() for f in ('pack.py','vorbis_pack.py'))).hexdigest()[:12]
    for kind,n in jobs: key[n]=[kind,hashlib.sha1(open(os.path.join(STUDIO,'sounds',n+'.ogg'),'rb').read()).hexdigest()]
    known=json.load(open(LIST)) if os.path.exists(LIST) else {}
    stale=[j for j in jobs if known.get('files',{}).get(j[1])!=key[j[1]] or not os.path.exists(os.path.join(OUT,j[1]+'.ogg'))]
    have={os.path.relpath(os.path.join(d,f),OUT)[:-4].replace(os.sep,'/') for d,_,fs in os.walk(OUT) for f in fs}; extra=have-set(key)-{'modelled'}
    path=ASSETS+'/sounds.json'; raw=open(path,encoding='utf-8',newline='').read(); sounds=json.loads(raw); change=[]
    for e in scores:
        s=sounds[e]['sounds'][0]; want=dict(s if isinstance(s,dict) else {},name='mio_icif:modelled'); want.pop('stream',0); want=want if len(want)>1 else want['name']
        if s!=want or len(sounds[e]['sounds'])>1: change.append(e); sounds[e]['sounds']=[want]
    if '--check' in args:
        for what,l in (('to be made',[j[1] for j in stale]),('not needed',sorted(extra)),('sounds.json',change)): 
            if l: print(what,l)
        return 1 if stale or extra or change else 0
    if '--all' in args or known.get('tool')!=tool: stale=jobs
    if stale:
        with Pool(min(9,len(stale))) as p:
            for n,data in p.imap_unordered(one,stale,4):
                f=os.path.join(OUT,n+'.ogg'); os.makedirs(os.path.dirname(f),exist_ok=True)
                with open(f,'wb') as o: o.write(data)
    for n in extra: os.remove(os.path.join(OUT,n+'.ogg'))
    with open(OUT+'/modelled.ogg','wb') as o: o.write(encode(np.zeros(4800),FS,.1))
    json.dump(dict(tool=tool,files=key),open(LIST,'w'),indent=0,sort_keys=True)
    if change: open(path,'w',encoding='utf-8',newline='').write(json.dumps(sounds,indent=2,ensure_ascii=False).replace('\n','\r\n' if '\r\n' in raw else '\n')+('\n' if raw.endswith('\n') else ''))
    size=lambda k:sum(os.path.getsize(os.path.join(OUT,n+'.ogg')) for q,n in jobs if q==k)
    print('%d scores, %d loops %.0f KB, %d single sounds %.0f KB'%(len(made),sum(j[0]=='loop' for j in jobs),size('loop')/1024,sum(j[0]=='once' for j in jobs),size('once')/1024)); return 0
if __name__=='__main__': sys.exit(main(sys.argv[1:]))
