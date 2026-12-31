# SPDX-License-Identifier: Apache-2.0
"""Turns recordings of steady machines into scores (assets/mio_icif/acoustics/scores.json).

    python3 tools/acoustic_lab/fit.py                   all that scores.json already names
    python3 tools/acoustic_lab/fit.py machine/saw/cut   one of them, or a new one
    python3 tools/acoustic_lab/fit.py --try all         only measure, change nothing

A tone is a line of the spectrum that stands alone; the rest is noise through resonances, found with non-negative least squares in the
very filters the synthesizer of the game has. What repeats becomes the stroke, what all bands do together the roughness. Every
candidate is performed by the code of the game (dsp/Performer, `./gradlew testClasses` first) and compared with the recording
by `sound.distance`; the best one stays.
"""
import json, os, subprocess, sys, tempfile, time, glob
from sound import *
from scipy.optimize import nnls
from scipy.ndimage import median_filter

SCORES = os.path.join(ASSETS, 'acoustics/scores.json')
DEEP = 2600         # below, the synthesizer runs at half the rate

# --- the filters of the synth
def bandpow(f,hz,q):
    rate=FS if hz>DEEP else FS/2
    w0=2*np.pi*hz/rate; al=np.sin(w0)/(2*q); w=2*np.pi*f/rate
    z=np.exp(-1j*w); H=(al*(1-z*z))/((1+al)-2*np.cos(w0)*z+(1-al)*z*z)
    P=np.abs(H)**2/(al/(1+al))
    P=np.where(f<rate/2,P,1e-12)
    return P   # density per unit: white of power 1 has density 1/(rate/2)
def ground(f,hz):
    w0=2*np.pi*hz/FS; al=np.sin(w0)/(2*.7071); z=np.exp(-2j*np.pi*f/FS)
    return np.abs((1+np.cos(w0))/2*(1-z)**2/((1+al)-2*np.cos(w0)*z+(1-al)*z*z))**2
def lid(f,top,steep):
    Q={1:[.7071],2:[.5412,1.3066],3:[.5176,.7071,1.9319]}[steep]; P=np.ones_like(f)
    for q in Q:
        w0=2*np.pi*top/FS; al=np.sin(w0)/(2*q); z=np.exp(-2j*np.pi*f/FS)
        P=P*np.abs((1-np.cos(w0))/2*(1+z)**2/((1+al)-2*np.cos(w0)*z+(1-al)*z*z))**2
    return P
CURVE=32
GROUPS=[(0,250),(250,1500),(1500,24000)]
def envs(x,edges,n=480,hop=240):
    X=np.abs(np.fft.rfft(frames(x,n,hop)*np.hanning(n),2048,axis=1))**2; f=np.arange(1025)*FS/2048
    return np.array([np.sqrt(X[:,(f>=a)&(f<b)].sum(1))+1e-9 for a,b in edges])
def period(x):
    hop=240; acs=[]; E=envs(x,[(40,120),(120,300),(300,700),(700,1500),(1500,3000),(3000,8000)])
    pw=(E**2).mean(1); E=E[pw>pw.max()*10**-4.5]
    for e in E:
        e=np.log(e+0.02*e.mean()); L=1001
        e=e-np.convolve(np.pad(e,L//2,'edge'),np.ones(L)/L,'valid')
        F=np.fft.rfft(e,2*len(e)); ac=np.fft.irfft(np.abs(F)**2)[:len(e)]; ac/=ac[0]; acs.append(ac*len(e)/(len(e)-np.arange(len(e))))
    ac=np.mean(sorted(acs,key=lambda a:-a[12:1000].max())[:3],0); hi=min(900,len(ac)//5)
    best=None
    for k in range(13,hi):   # a comb: it must come back at 1, 2, 3 and 4 lengths, and not in between
        if not(ac[k]>=ac[k-1] and ac[k]>=ac[k+1]): continue
        on=[ac[int(round(m*k))-(m>1):int(round(m*k))+2].max() for m in (1,2,3,4)]; off=[ac[int(round((m+.5)*k))] for m in range(4)]
        v=np.mean(on)-0.5*max(0,np.mean(off)) ; low=ac[6:k].min()
        if min(on)<0.15 or ac[k]-low<0.2: continue
        if best is None or v>best[0]*1.12: best=(v,k,np.mean(on))
    if best is None or best[2]<0.22: return None
    k=best[1]; P=float(k); m=2
    while m*P<len(ac)*0.6:
        c=int(round(m*P)); q=max(1,int(P*0.1)); seg=ac[c-q:c+q+1]
        if seg.max()<0.12: break
        P=(c-q+np.argmax(seg))/m; m*=2
    return P*hop/FS,best[2]
def common(x,sc,rd):
    """What all bands do together: the cross spectra of bands far apart know nothing of the noise in each."""
    ed=[(60*2**(k/2),60*2**((k+1)/2)) for k in range(16)]
    def cross(x):
        E=envs(x,ed,960,480); lv=20*np.log10(E+1e-9); pw=(E**2).mean(1); on=pw>pw.max()*1e-4
        lv=lv-lv.mean(1,keepdims=True); n=512; w=np.hanning(n); F=np.array([np.fft.rfft(frames(l,n,n//2)*w,axis=1) for l in lv])/np.sqrt((w*w).sum()*n/2)
        C=np.einsum('ikf,jkf->ijf',F,F.conj()).real/F.shape[1]; return C,on
    C,on=cross(x); idx=np.flatnonzero(on); f=np.arange(C.shape[2])*100/512.
    pairs=[(i,j) for i in idx for j in idx if j-i>=2]
    if len(pairs)<3: return None
    m=np.mean([C[i,j] for i,j in pairs],0)      # power per bin of the common part, dB^2
    a=(f>0.15)&(f<3); b=(f>=3)&(f<45)
    vs,vq=max(0,m[a].sum()),max(0,m[b].sum())
    if vs+vq<0.35: return None
    fs=float(np.clip((np.maximum(m[a],0)*f[a]).sum()/max(vs,1e-9)*0.7,0.2,3)); fq=float(np.clip((np.maximum(m[b],0)*f[b]).sum()/max(vq,1e-9)*0.6,3,30))
    tot=np.maximum(m,0); give={}
    t=(f>0.15)&(f<45)
    for i in idx:   # how much each band takes part
        o=[j for j in idx if abs(j-i)>=2]; give[i]=np.mean([C[i,j][t].sum() for j in o])/max(1e-9,m[t].sum()) if o else 1
    hz=[np.sqrt(ed[i][0]*ed[i][1]) for i in idx]; gv=np.clip([give[i] for i in idx],0,2.5)
    return [round(np.sqrt(vs),2),round(fs,2),round(np.sqrt(vq),2),round(fq,1)],np.log(hz),gv
def curves(x,T):
    E=envs(x,GROUPS)**2; ph=((np.arange(E.shape[1])*240+240)/FS/T)%1; out=[]
    for e in E:
        cur=np.zeros(CURVE)
        for i in range(CURVE):
            d=(ph*CURVE-i+CURVE/2)%CURVE-CURVE/2; w=np.clip(1-np.abs(d),0,1); cur[i]=(e*w).sum()/max(1e-9,w.sum())
        out.append([round(float(v),2) for v in np.maximum(np.sqrt(cur/cur.mean()),0.05)])
    return out
def flatten(x,sc):
    n,hop=1024,256; T=1/sc['cycle']['hz']; w=np.hanning(n+1)[:-1]; F=np.fft.rfft(frames(np.pad(x,n//2),n,hop)*w,axis=1); fr=np.arange(n//2+1)*FS/n; ph=(np.arange(F.shape[0])*hop/FS/T)%1
    for (a,b),cur in zip(GROUPS,sc['cycle']['curves']): F[:,(fr>=a)&(fr<b)]*=(1/np.interp(ph*CURVE,np.arange(CURVE+1),np.append(cur,cur[0])))[:,None]
    y=np.zeros(F.shape[0]*hop+n); nrm=np.zeros_like(y); Y=np.fft.irfft(F,axis=1)*w
    for i in range(F.shape[0]): y[i*hop:i*hop+n]+=Y[i]; nrm[i*hop:i*hop+n]+=w*w
    return (y/np.maximum(nrm,1e-3))[n//2:n//2+len(x)]
def fit(x,cyc=True,merge=0,maxtones=28,maxbands=18):
    rms=np.sqrt(np.mean(x*x)); x=x/rms; sc={}; per=period(x) if cyc else None; f=np.arange(65537//2+1)*0
    groups=GROUPS
    if per:
        T,clear=per; sc['cycle']=dict(hz=round(1/T,4),even=round(float(np.clip(0.75+0.25*clear,0,1)),2),curves=curves(x,T)); flat=flatten(x,sc)
    else: flat=x
    N=65536; P=psd(flat,N); f=np.arange(N//2+1)*FS/N; df=FS/N
    # tones
    R=P.copy(); cand=[]
    LP=np.log(P+1e-16)
    from scipy.ndimage import median_filter
    back=np.exp(median_filter(LP,size=int(30/df)|1))
    lo=int(25/df)
    i=lo
    pk=[i for i in range(lo,int(12000/df)) if P[i]>P[i-1] and P[i]>=P[i+1] and P[i]>12*back[i]]
    for i in sorted(pk,key=lambda i:-P[i]):
        if any(abs(i-j)<4 for j,_,_ in cand): continue
        L=P[i]; wd=np.sum(P[i-6:i+7]>L*0.1)
        if wd>5: continue
        p=P[i-3:i+4].sum()-7*back[i]
        if p<=0: continue
        a,b,c=np.log(P[i-1:i+2]+1e-20); off=0.5*(a-c)/(a-2*b+c) if a-2*b+c else 0
        cand.append((i,(i+off)*df,p))
    # audible ones: against the noise around within a critical band
    keep=[]
    for i,h,p in cand:
        cb=max(100,h*0.2); m=(f>h-cb/2)&(f<h+cb/2); keep.append((p/ (back[m].sum()+1e-15),i,h,p))
    keep=[k for k in keep if k[0]>0.05]; keep.sort(key=lambda k:-k[3]*(1 if k[2]>80 else 0.5)); keep=keep[:maxtones]
    if merge:
        out=[]
        for k in keep:   # strongest first: a wavering tone is one tone
            m=next((o for o in out if abs(o[2]-k[2])<merge),None)
            if m: m[3]+=k[3]
            else: out.append(list(k))
        for k in keep: R[k[1]-4:k[1]+5]=np.minimum(R[k[1]-4:k[1]+5],back[k[1]])
        keep=out
    for _,i,h,p in keep: R[i-4:i+5]=np.minimum(R[i-4:i+5],back[i])
    # bands on a log grid
    g=20*2**(np.arange(0,10*18)/18.); pts=[];
    ed=np.append(g*2**(-1/36.),g[-1]*2**(1/36.)); T=np.array([R[(f>=a)&(f<b)].mean() if ((f>=a)&(f<b)).any() else np.interp(np.sqrt(a*b),f,R) for a,b in zip(ed[:-1],ed[1:])])/df  # density
    ok=(g>28)&(g<20000)&(T>T.max()*1e-9)
    wt=np.ones(len(g)); A=10*np.log10(T+1e-20); A-=A.max(); wt=np.clip((A+75)/45,0.12,1)
    best=None
    hz=25*2**(np.arange(0,36)/4.); qs=[0.6,1.5,4,10]
    KK=[(h,q) for h in hz for q in qs]+[(k[2],q) for k in keep[:12] for q in (6,15,40) if k[2]>40]
    D=np.array([bandpow(g,h,q)/((FS if h>DEEP else FS/2)/2) for h,q in KK]).T; K=KK
    # steepest fall
    tops=[(0,2)]+[(t,3) for t in 400*2**(np.arange(0,11)/2.)]
    tops=list(tops)
    base=0
    for top,st in tops:
        if len(tops)==12 and (top,st)==tops[-1] and best[1]: tops+= [(best[1]*z,q) for z,q in ((.7,2),(.84,3),(1.19,3),(1,2),(1,1))]
        L=lid(g,top,st) if top else np.ones_like(g)
        M=(D*L[:,None]/T[:,None]*wt[:,None])[ok]; y=wt[ok]
        c,_=nnls(M,y,maxiter=4000)
        err=np.abs(10*np.log10(np.maximum(M@c,1e-6)/y))*wt[ok]; e=err.mean()
        if best is None or e<best[0]: best=(e,top,st,c,M,y)
    for hz_ in (60,120,200,350,600,1000,1700):
        top,st=best[1:3]; L=(lid(g,top,st) if top else np.ones_like(g))*ground(g,hz_); M=(D*L[:,None]/T[:,None]*wt[:,None])[ok]; c,_=nnls(M,y,maxiter=4000)
        e=(np.abs(10*np.log10(np.maximum(M@c,1e-6)/y))*wt[ok]).mean()
        if e<best[0]*0.93: best=(e,top,st,c,M,y); base=hz_
    if base: sc['base']=base
    e,top,st,c,M,y=best; use=np.flatnonzero(c>0)
    while len(use)>maxbands:   # drop what is missed least
        cost=[]
        for j in use:
            u=use[use!=j]; cc,_=nnls(M[:,u],y); cost.append((np.abs(np.log(np.maximum(M[:,u]@cc,1e-6)/y))*wt[ok]).mean())
        n=max(1,(len(use)-maxbands)//4); drop=np.argsort(cost)[:n]; use=np.delete(use,drop); 
    cc,_=nnls(M[:,use],y)
    grp=lambda h:next(i for i,(a,b) in enumerate(groups) if a<=h<b)
    G=(lambda h:[grp(h)]) if per else (lambda h:[])
    tl=lambda h:(10*np.log10(max(1e-6,lid(np.array([h]),top,st)[0])) if top else 0)+(10*np.log10(max(1e-4,ground(np.array([h]),base)[0])) if base else 0)
    sc['top']=[round(top),st] if top else []
    sc['tones']=[[round(h,2),round(10*np.log10(p)-tl(h),1),0,0,0]+G(h) for _,i,h,p in sorted(keep,key=lambda k:k[2])]
    sc['bands']=[[round(K[j][0],1),K[j][1],round(10*np.log10(v),1),0,0,0]+(G(K[j][0]) or [-1])+[0] for j,v in zip(use,cc) if v>0]
    return sc,x
def slow(x):  # std in dB of the power over a third of a second, in 8 octaves
    n=16384; F=np.abs(np.fft.rfft(frames(x,n,n//2)*np.hanning(n),axis=1))**2; f=np.arange(n//2+1)*FS/n; o=[]
    for k in range(8):
        a=50*2**k; e=F[:,(f>=a)&(f<2*a)].sum(1); o.append(np.std(10*np.log10(e+1e-14)))
    return np.array(o)
def refine(sc,x,rd,rounds=3):
    c=common(x if 'cycle' not in sc else flatten(x,sc),sc,rd)
    if c:
        sc['rough']=c[0]
        for r in sc['bands']: r[7]=round(float(np.interp(np.log(r[0]),c[1],c[2])),2)
    y=rd(sc,30); a,b=slow(x),slow(y); ex=np.sqrt(np.maximum(0,a*a-b*b))
    for L in ('tones','bands'):
        for r in sc[L]:
            k=int(np.clip(np.log2(r[0]/50),0,7)); r[3]=round(float(min(4,ex[k]*(1.3 if L=='bands' else 1.0))),1)
    return heard(sc,third(x,DEEPER),rd,rounds)

DEEPER=50*2**(np.arange(-4,25)/3.)     # down to 20 Hz, or a resonance down there is set by what is missing at 50
def heard(sc,want,rd,rounds,only=1e9):
    """What it is heard as against what it should be, in thirds of an octave: moves the levels of all below `only` Hz."""
    c=np.sqrt(DEEPER[:-1]*DEEPER[1:])
    for i in range(rounds):
        y=rd(sc,30,seed=11+i); d=np.clip(want-third(y,DEEPER),-9,9); d=np.convolve(np.pad(d,1,'edge'),[.2,.6,.2],'valid')
        for L in ('tones','bands'):
            for r in sc.get(L,[]):
                j=1 if L=='tones' else 2
                if r[0]<only: r[j]=round(r[j]+float(np.interp(np.log(r[0]),np.log(c),d))*(0.5 if L=='tones' else 0.9),1)
    return sc
def grounded(sc,x,rd):
    """Every recording ends steeply towards the bottom, the skirts of wide resonances do not: the `base` that ends them where it ends."""
    x=x/np.sqrt(np.mean(x*x)); want=third(x,DEEPER); st=stats(x); best=None; now=sc.get('base',0); at=lambda h,b:10*np.log10(max(1e-4,ground(np.array([float(h)]),b)[0])) if b else 0
    for base in [now]+[b for b in (0,30,36,43,51,61,73,87,104,124) if abs(b-now)>4]:
        t=json.loads(json.dumps(sc)); t.pop('base',None)
        if base: t['base']=base
        for L,j in (('tones',1),('bands',2)):
            for r in t.get(L,[]): r[j]=round(r[j]+float(np.clip(at(r[0],now)-at(r[0],base),-9,9)),1)
        heard(t,want,rd,3,90); y=rd(t,30); have=third(y,DEEPER); w=np.clip((np.maximum(want,have)-want.max()+50)/25,.05,1)[:7]
        e=float((abs(want-have)[:7]*w).sum()/w.sum())+total(distance(st,stats(y)))
        if best is None or e<best[0]-.1: best=(e,t)
    return best[1]

def total(d): return float(d[0]/1.5+d[1]/1.5+d[2]/.4+d[3]/2+d[4]/.1)

class Performer:
    """The synthesizer of the game in a process of its own."""
    def __init__(s):
        java=os.path.join(os.environ['JAVA_HOME'],'bin/java') if 'JAVA_HOME' in os.environ else 'java'
        path=os.environ.get('LAB_CLASSES') or ':'.join([REPO+'/build/classes/java/main',REPO+'/build/classes/java/test',glob.glob(os.path.expanduser('~/.gradle/caches/modules-2/files-2.1/com.google.code.gson/gson/*/*/gson-*[0-9].jar'))[0]])
        s.dir=tempfile.mkdtemp(); s.p=subprocess.Popen([java,'-Xmx300m','-cp',path,'com.miophas.singularity_iteration.common.client.acoustics.dsp.Performer'],stdin=subprocess.PIPE,stdout=subprocess.PIPE,text=True)
    def __call__(s,score,sec=20,turn=1,work=1,seed=5):
        a,b=s.dir+'/score.json',s.dir+'/out.f32'
        with open(a,'w') as f: json.dump(score,f)
        s.p.stdin.write(f'{a} {b} {sec} {turn} {work} {seed}\n'); s.p.stdin.flush()
        if s.p.stdout.readline().strip()!='ok': raise RuntimeError('the performer failed')
        return np.fromfile(b,'<f4')

def one(name):
    global rd
    if 'rd' not in globals(): rd=Performer()
    raw=load(name); h=len(raw)//2; n=raw/np.sqrt(np.mean(raw*raw)); st=stats(n); base=distance(stats(n[:h]),stats(n[h:])); seen=set(); best=None
    for cyc in (True,False):
        for merge in (0,7):
            sc,x=fit(raw,cyc,merge); key=('cycle' in sc,len(sc['tones']))
            if key in seen: continue
            seen.add(key); sc=grounded(refine(sc,x,rd),x,rd); d=distance(st,stats(rd(sc,30)))
            if best is None or total(d)<total(best[1]): best=(sc,d)
    return name,best[0],best[1].tolist(),base.tolist()

# --- what the numbers of a recording do not say: what turns, and what a load does
def bodies():
    """{sound event: (body, by)} of every loop."""
    out={}; m=json.load(open(ASSETS+'/acoustics/machines.json')); c=json.load(open(ASSETS+'/acoustics/crafts.json'))
    for kinds,craft in ((m['kinds'],False),(c['crafts'],True)):
        for k in kinds.values():
            for l in k['layers']:
                for s in ([l['sound']] if isinstance(l['sound'],str) else l['sound']): out.setdefault(s,('craft' if craft else k['body'],l.get('by','run')))
    return out

# Tones moved onto the chord of the halls (docs/design/acoustics_assets.md, batch H), where a "pitch" in machines.json would move other sounds as well.
CHORD={'machine/workshop/roll':75/78.45}

def annotate(sc,body,by):
    turns=body in ('turbine','mill','engine','press','field','flow','craft'); air=by in ('wind','speed') and body=='craft'
    sc=json.loads(json.dumps(sc)); low=min([t[0] for t in sc['tones']] or [100])
    if turns: sc['wander']={'turbine':.0015,'mill':.004,'engine':.007,'press':.005,'field':.001,'flow':.003,'craft':.002}[body]; sc['casing']=.6
    if by in ('heat',): turns=False
    for t in sc['tones']:          # under load the overtones come forward
        t[2]=1 if turns else 0; t[4]=round(min(5,1+1.6*np.log2(max(1,t[0]/low))),1)
    for b in sc['bands']:          # the casing stays, the rushing of the blades goes with them
        b[3]=.7 if air else round(float(np.clip((np.log2(b[0])-9)*.22,0,.5)),2) if turns else 0; b[5]=round(float(np.clip((np.log2(b[0])-6.5)*.6,.5,3.5)),1)
    sc['bands']=[b for b in sc['bands'] if b[2]>max(q[2] for q in sc['bands'])-75]
    for b in sc['bands']:
        if 'rough' not in sc or b[7]==1: del b[7:]
        while len(b)>3 and (b[-1]==0 or len(b)==7 and b[-1]==-1) and not (len(b)==8): b.pop()
    for t in sc['tones']:
        while len(t)>2 and t[-1]==0 and len(t)<6: t.pop()
    if not sc['top']: del sc['top']
    if not sc['tones']: del sc['tones']
    return sc

def files(scores):
    """{recording: the sound events that play it}, whether it lies in the JAR or only in the studio pack."""
    out={}
    for e,d in json.load(open(ASSETS+'/sounds.json')).items():
        v=scores.get(e); v=scores.get(v,v) if isinstance(v,str) else v
        for f in [v['recording']] if v else [(q if isinstance(q,str) else q['name']).split(':')[1] for q in d['sounds']]: out.setdefault(f,[]).append(e)
    return out

def write(scores,path=SCORES):
    with open(path,'w') as f:
        f.write('{\n  "scores": {\n'+',\n'.join('    '+json.dumps(k)+': '+json.dumps(v,separators=(',',':')) for k,v in sorted(scores.items()))+'\n  }\n}\n')

def main(args):
    from multiprocessing import Pool
    dry='--try' in args; names=[a for a in args if not a.startswith('--')]
    scores=json.load(open(SCORES))['scores'] if os.path.exists(SCORES) else {}; at=bodies(); of=files(scores)
    if not names: names=[v['recording'] for v in scores.values() if isinstance(v,dict) and 'recording' in v]
    if names==['all']: names=[k for k,v in of.items() if any(e in at for e in v)]
    done={}
    with Pool(min(max(1,(os.cpu_count() or 4)-3),len(names))) as p:
        for name,sc,d,base in p.imap(one,names):
            done[name]=sc; print('%-36s %5.2f (halves %4.2f)  spectrum %.2f dB, unsteady %.2f dB, tails %.2f, rhythm %.2f dB, together %.2f'%(name,total(d),total(base),*d),flush=True)
            first=next((e for e in of.get(name,[]) if e in at),None)
            if first is None: print('  no machine and no craft uses it'); continue
            for t in sc['tones']: t[0]=round(t[0]*CHORD.get(name,1),2)
            scores[first]=dict(recording=name,**annotate(sc,*at[first]))
            for e in of[name]:
                if e!=first: scores[e]=first
    if not dry: write(scores)
    return done
if __name__=='__main__': main(sys.argv[1:])
