# SPDX-License-Identifier: Apache-2.0
"""Makes PNG files smaller without changing a pixel: the smallest colour type that holds all colours, the best line filter, the best
deflate. Colours under full transparency are pixels too and stay as they are.

    python3 tools/png_pack.py [--check] src/main/resources/assets/mio_icif/textures ...

Reads what the textures of this mod are: 1 to 8 bits a channel, not interlaced; any other file is left alone. Needs numpy.
"""
import os, struct, sys, zlib
import numpy as np

HEAD = b'\x89PNG\r\n\x1a\n'

def chunks(b):
    p=8
    while p<len(b):
        n,t=struct.unpack('>I4s',b[p:p+8]); yield t,b[p+8:p+8+n]; p+=n+12
def chunk(t,d): return struct.pack('>I',len(d))+t+d+struct.pack('>I',zlib.crc32(t+d))

def read(b):
    """RGBA, height x width x 4, or None."""
    if b[:8]!=HEAD: return None
    c={}; data=b''
    for t,d in chunks(b):
        if t==b'IDAT': data+=d
        elif t==b'acTL': return None
        else: c[t]=d
    w,h,depth,kind,_,_,lace=struct.unpack('>IIBBBBB',c[b'IHDR'])
    if lace or depth>8: return None
    n={0:1,2:3,3:1,4:2,6:4}[kind]; bpp=max(1,n*depth//8); line=(w*n*depth+7)//8; raw=np.frombuffer(zlib.decompress(data),np.uint8).reshape(h,line+1); out=np.zeros((h,line),np.uint8); up=np.zeros(line,np.uint8)
    for y in range(h):
        f=raw[y,0]; x=raw[y,1:]
        if f==0: r=x.copy()
        elif f==2: r=x+up
        elif f==1: r=np.zeros(line,np.uint8); r[:]=x; r=np.stack([np.cumsum(np.pad(r,(0,-line%bpp)).reshape(-1,bpp).astype(np.uint32),0)]).astype(np.uint8).reshape(-1)[:line]
        else:
            r=[0]*line; X=x.tolist(); U=up.tolist()
            for i in range(line):
                a=r[i-bpp] if i>=bpp else 0; q=U[i]
                if f==3: v=(a+q)//2
                else:
                    cc=U[i-bpp] if i>=bpp else 0; e=a+q-cc; pa,pb,pc=abs(e-a),abs(e-q),abs(e-cc); v=a if pa<=pb and pa<=pc else q if pb<=pc else cc
                r[i]=(X[i]+v)&255
            r=np.array(r,np.uint8)
        out[y]=up=r
    if depth<8:
        bits=np.unpackbits(out,axis=1).reshape(h,-1,depth)[:,:w*n]; out=(bits*(1<<np.arange(depth-1,-1,-1))).sum(2).astype(np.uint8)
    px=out.reshape(h,w,n); a=np.full((h,w,1),255,np.uint8); s=c.get(b'tRNS')
    if kind==3:
        pal=np.frombuffer(c[b'PLTE'],np.uint8).reshape(-1,3); al=np.full(len(pal),255,np.uint8)
        if s: al[:len(s)]=np.frombuffer(s,np.uint8)
        return np.concatenate([pal[px[...,0]],al[px[...,0]][...,None]],2)
    if s and kind in(0,2): 
        key=np.array(struct.unpack('>%dH'%n,s)); a[(px==key).all(2)]=0
    if kind==0 or kind==4:
        g=px[...,:1].astype(int)*255//((1<<depth)-1); g=g.astype(np.uint8); return np.concatenate([g,g,g,px[...,1:] if kind==4 else a],2)
    return np.concatenate([px[...,:3],px[...,3:] if kind==6 else a],2)

def filtered(px,bpp):
    """The lines with each of the five filters, and with the one of the least sum for each line."""
    h,l=px.shape; x=px.astype(np.int16); left=np.pad(x,((0,0),(bpp,0)))[:,:l]; up=np.pad(x,((1,0),(0,0)))[:h]; ul=np.pad(left,((1,0),(0,0)))[:h]; e=left+up-ul
    pa,pb,pc=abs(e-left),abs(e-up),abs(e-ul); paeth=np.where((pa<=pb)&(pa<=pc),left,np.where(pb<=pc,up,ul)); all=[x,x-left,x-up,x-(left+up)//2,x-paeth]; all=[(v&255).astype(np.uint8) for v in all]
    out=[np.concatenate([np.full((h,1),i,np.uint8),v],1).tobytes() for i,v in enumerate(all)]
    cost=np.stack([np.minimum(v,256-v.astype(int)).sum(1) for v in all]); best=cost.argmin(0); out.append(b''.join(bytes([best[y]])+all[best[y]][y].tobytes() for y in range(h))); return out

def pack(b):
    px=read(b)
    if px is None: return b
    h,w,_=px.shape; flat=px.reshape(-1,4); keys=flat.astype(np.uint32)@np.array([1<<24,1<<16,1<<8,1],np.uint32); colours,first,index=np.unique(keys,return_index=True,return_inverse=True); kinds=[]; opaque=(flat[:,3]==255).all()
    if len(colours)<=256:
        rgba=flat[first]; orders=[np.argsort(rgba[:,3],kind='stable')]                       # transparent ones first: a short tRNS
        used=np.bincount(index.reshape(-1)); orders.append(np.lexsort((-used,rgba[:,3]==255)))
        for o in orders:
            to=np.empty(len(o),np.uint8); to[o]=np.arange(len(o)); ix=to[index.reshape(-1)].reshape(h,w); depth=next(d for d in(1,2,4,8) if len(o)<=1<<d); row=ix
            if depth<8: q=np.pad(ix,((0,0),(0,-w%(8//depth)))).reshape(h,-1,8//depth); row=(q<<(np.arange(8//depth-1,-1,-1)*depth)).sum(2).astype(np.uint8)
            al=rgba[o][:,3]; n=int((al<255).sum()); extra=chunk(b'PLTE',rgba[o][:,:3].tobytes())+(chunk(b'tRNS',al[:n].tobytes()) if n else b''); kinds.append((3,depth,row,1,extra))
    kinds.append((2,8,px[...,:3].reshape(h,-1),3,b'') if opaque else (6,8,px.reshape(h,-1),4,b'')); best=b
    for kind,depth,row,bpp,extra in kinds:
        for lines in dict.fromkeys(filtered(row,bpp)):
            for how in (0,1,3):
                for mem in (8,9):
                    c=zlib.compressobj(9,8,15,mem,how); d=c.compress(lines)+c.flush(); n=HEAD+chunk(b'IHDR',struct.pack('>IIBBBBB',w,h,depth,kind,0,0,0))+extra+chunk(b'IDAT',d)+chunk(b'IEND',b'')
                    if len(n)<len(best): best=n
    if best is not b: assert np.array_equal(read(best),px)
    return best

def one(f):
    b=open(f,'rb').read(); n=pack(b); return f,len(b),n

def main(args):
    from multiprocessing import Pool
    dry='--check' in args; files=[]
    for a in args:
        if a.startswith('--'): continue
        files+=[a] if os.path.isfile(a) else [os.path.join(d,f) for d,_,fs in os.walk(a) for f in fs if f.endswith('.png')]
    before=after=less=0
    with Pool(max(1,(os.cpu_count() or 4)-3)) as p:
        for f,n,b in p.imap_unordered(one,files,8):
            before+=n; after+=len(b); less+=len(b)<n
            if len(b)<n and not dry: open(f,'wb').write(b)
    print('%d files, %d smaller, %.1f KB -> %.1f KB'%(len(files),less,before/1024,after/1024))
if __name__=='__main__': main(sys.argv[1:])
