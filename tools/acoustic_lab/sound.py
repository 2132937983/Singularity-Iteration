# SPDX-License-Identifier: Apache-2.0
"""What the acoustic lab measures: spectra, texture statistics, loudness, seams, clicks.

Two pieces of the same steady sound never agree sample by sample; what the ear remembers of them are statistics of the envelopes
in its frequency bands (McDermott and Simoncelli, "Sound texture perception via statistics of the auditory periphery", 2011).
`distance` compares those. Its yardstick is the distance of the first half of a recording from its second half.
"""
import json, os, warnings
os.environ.setdefault('VECLIB_MAXIMUM_THREADS', '1'); os.environ.setdefault('OPENBLAS_NUM_THREADS', '1')
warnings.filterwarnings('ignore', category=RuntimeWarning)
import numpy as np, soundfile as sf
from scipy.signal import resample_poly, lfilter

REPO = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
STUDIO = os.path.join(REPO, 'src/studio/resources/assets/mio_icif')      # the recordings as they were made
ASSETS = os.path.join(REPO, 'src/main/resources/assets/mio_icif')        # what goes into the JAR
FS = 48000

def load(name):
    x,r=sf.read(os.path.join(STUDIO,'sounds',name+'.ogg'),dtype='float32',always_2d=True); x=x.mean(1)
    if r!=FS: x=resample_poly(x,FS//300,r//300)
    return x-np.mean(x)
def frames(x,n,hop):
    k=1+(len(x)-n)//hop
    return np.lib.stride_tricks.sliding_window_view(x,n)[::hop][:k]
def psd(x,n):
    w=np.hanning(n+1)[:-1]; P=0;c=0
    for i in range(0,len(x)-n+1,n//4):
        P=P+np.abs(np.fft.rfft(x[i:i+n]*w))**2; c+=1
    return P/c/(np.sum(w*w))*2/n   # sum over bins = power
# --- texture statistics
EDGES=50*2**(np.arange(0,25)/3.)   # 50 .. 12800, thirds
def stats(x):
    n,hop=1024,240
    X=np.abs(np.fft.rfft(frames(x,n,hop)*np.hanning(n),axis=1))**2
    f=np.arange(n//2+1)*FS/n; E=[]
    for a,b in zip(EDGES[:-1],EDGES[1:]):
        m=(f>=a)&(f<b)
        if not m.any(): m[np.argmin(abs(f-np.sqrt(a*b)))]=True
        E.append(X[:,m].sum(1))
    E=np.array(E)+1e-14; mean=10*np.log10(E.mean(1))
    e=np.sqrt(E); e=e/e.mean(1,keepdims=True); d=e-1; sd=d.std(1)
    skew=(d**3).mean(1)/sd**3; kurt=(d**4).mean(1)/sd**4
    M=np.abs(np.fft.rfft(d*np.hanning(d.shape[1]),axis=1))**2; mf=np.arange(M.shape[1])*(FS/hop)/d.shape[1]
    ed=[0.4,1,2,4,8,16,32,64]; mod=np.array([M[:,(mf>=a)&(mf<b)].sum(1) for a,b in zip(ed[:-1],ed[1:])]).T
    mod=10*np.log10(mod/M[:,1:].sum(1,keepdims=True)*1+1e-4)
    c=np.corrcoef(d)
    mean=third(x)
    return dict(mean=mean,sd=20*np.log10(sd+1e-3),kurt=np.log2(kurt),mod=mod,corr=c)
def distance(a,b):
    # only bands that matter: within 45 dB of the loudest
    w=(a['mean']>a['mean'].max()-45)
    c=np.sqrt(EDGES[:-1]*EDGES[1:]); f2=c*c; A=20*np.log10(12194**2*f2*f2/((f2+20.6**2)*np.sqrt((f2+107.7**2)*(f2+737.9**2))*(f2+12194**2)))+2
    l=np.maximum(a['mean'],b['mean'])+0.6*A; ww=np.clip((l-l.max()+45)/30,0,1); s=np.abs(a['mean']-b['mean'])
    return np.array([(s*ww).sum()/ww.sum(),np.abs(a['sd'][w]-b['sd'][w]).mean(),np.abs(a['kurt'][w]-b['kurt'][w]).mean(),np.abs(a['mod'][w]-b['mod'][w]).mean(),np.abs(a['corr'][np.ix_(w,w)]-b['corr'][np.ix_(w,w)]).mean()])

def total(d):
    """One number out of the five of `distance`; 1.0 to 2.9 between the two halves of one recording."""
    return float(d[0]/1.5+d[1]/1.5+d[2]/.4+d[3]/2+d[4]/.1)

def third(x,edges=EDGES):
    """dB in each third of an octave."""
    P=psd(x,16384); f=np.arange(8193)*FS/16384
    return np.array([10*np.log10(P[(f>=a)&(f<b)].sum()+1e-14) for a,b in zip(edges[:-1],edges[1:])])

def lufs(x,rate=FS,once=False):
    """ITU-R BS.1770 without the gate; of a single sound its loudest tenth of a second."""
    w0=2*np.pi*1681.97/rate; A=10**(3.99984/40); al=np.sin(w0)/(2*.7071752); c=np.cos(w0); q=2*np.sqrt(A)*al
    b=[A*((A+1)+(A-1)*c+q),-2*A*((A-1)+(A+1)*c),A*((A+1)+(A-1)*c-q)]; a=[(A+1)-(A-1)*c+q,2*((A-1)-(A+1)*c),(A+1)-(A-1)*c-q]
    y=lfilter(b,a,x); w0=2*np.pi*38.135/rate; al=np.sin(w0)/(2*.5003270); c=np.cos(w0)
    y=lfilter([(1+c)/2,-(1+c),(1+c)/2],[1+al,-2*c,1-al],y); p=np.mean(y*y)
    if once and len(y)>rate//10: p=max(p,max(np.mean(y[i:i+rate//10]**2) for i in range(0,len(y)-rate//10+1,rate//20)))
    return -0.691+10*np.log10(p+1e-14)

def true_peak(x): return 20*np.log10(np.abs(resample_poly(x,4,1)).max()+1e-9)

def checks(x,rate=FS,loop=False):
    """What may be wrong with a file: {name: value}."""
    o=dict(finite=bool(np.isfinite(x).all()),dc=float(np.mean(x)),true_peak=round(true_peak(x),2),lufs=round(lufs(x,rate,not loop),2),clipped=int((np.abs(x)>=0.999).sum()))
    d=np.abs(np.diff(x)); k=np.sort(d)[int(len(d)*.999)]+1e-6; o['largest_step']=round(float(d.max()/k),2)
    if loop:   # the step over the seam against the usual step, and the level before and after it
        o['seam']=round(float(abs(x[0]-x[-1])/(np.mean(d)+1e-9)),2); n=rate//20
        o['seam_db']=round(float(20*np.log10((np.sqrt(np.mean(x[:n]**2))+1e-9)/(np.sqrt(np.mean(x[-n:]**2))+1e-9))),2)
    else: o['tail_db']=round(float(20*np.log10(np.abs(x[-rate//200:]).max()+1e-9)),1)
    return o
