# SPDX-License-Identifier: Apache-2.0
"""Makes small Ogg Vorbis files smaller without changing one sample of what they decode to.

Every Vorbis file carries the code books of its encoder, 3 to 4 KB, made for all the music of the world. A click of a tenth of a
second is shorter than that. This tool reads all code words of a file, drops the books, entries, floors and modes nobody uses, and
gives the rest the Huffman codes that fit this one file. The result is an ordinary Ogg Vorbis file. Mono only.

    python3 tools/acoustic_lab/vorbis_pack.py in.ogg out.ogg
"""
import heapq, struct, sys

class Reader:
    def __init__(s,data): s.v=int.from_bytes(data,'little'); s.n=len(data)*8; s.at=0
    def bits(s,n):
        if s.at+n>s.n: raise EOFError
        x=(s.v>>s.at)&((1<<n)-1); s.at+=n; return x
class Writer:
    def __init__(s): s.v=0; s.n=0; s.parts=[]
    def bits(s,x,n):
        assert 0<=x<(1<<n) or n==0; s.v|=x<<s.n; s.n+=n
        if s.n>=4096: k=s.n//8; s.parts.append((s.v&((1<<8*k)-1)).to_bytes(k,'little')); s.v>>=8*k; s.n-=8*k
    def bytes(s): return b''.join(s.parts)+s.v.to_bytes((s.n+7)//8,'little')

def ilog(x): return x.bit_length()

# ------------------------------------------------------------------ Ogg
TABLE=[]
for i in range(256):
    r=i<<24
    for _ in range(8): r=((r<<1)^0x04c11db7 if r&0x80000000 else r<<1)&0xffffffff
    TABLE.append(r)
def crc(b):
    r=0
    for x in b: r=((r<<8)&0xffffffff)^TABLE[(r>>24)^x]
    return r
def pages(b):
    """[(flags, granule, [(packet part, complete)])]"""
    at=0; out=[]
    while at<len(b):
        assert b[at:at+4]==b'OggS'; flags=b[at+5]; granule=struct.unpack('<q',b[at+6:at+14])[0]; serial=b[at+14:at+18]; ns=b[at+26]; seg=b[at+27:at+27+ns]; p=at+27+ns; parts=[]; cur=b''
        for i,s in enumerate(seg):
            cur+=b[p:p+s]; p+=s
            if s<255 or i==ns-1: parts.append((cur,s<255)); cur=b''
        out.append((flags,granule,serial,parts)); at=p
    return out
def page(flags,granule,serial,number,packets):
    seg=b''.join(b'\xff'*(len(p)//255)+bytes([len(p)%255]) for p in packets); assert len(seg)<256
    h=b'OggS\0'+bytes([flags])+struct.pack('<q',granule)+serial+struct.pack('<I',number)+b'\0\0\0\0'+bytes([len(seg)])+seg; b=h+b''.join(packets)
    return b[:22]+struct.pack('<I',crc(b))+b[26:]

# ------------------------------------------------------------------ code books
def words(lengths):
    """The code words of the specification: each entry takes the lowest free leaf of its depth. {(length, word): entry}, [word]"""
    marker=[0]*33; out=[None]*len(lengths)
    for i,l in enumerate(lengths):
        if not l: continue
        e=marker[l]
        if l<32 and e>>l: raise ValueError('too many codes')
        out[i]=e
        for j in range(l,0,-1):
            if marker[j]&1:
                if j==1: marker[1]+=1
                else: marker[j]=marker[j-1]<<1
                break
            marker[j]+=1
        for j in range(l+1,33):
            if marker[j]>>1==e: e=marker[j]; marker[j]=marker[j-1]<<1
            else: break
    return out
class Book:
    def __init__(s,r=None):
        s.count={}
        if r is None: return
        assert r.bits(24)==0x564342; s.dim=r.bits(16); n=s.entries=r.bits(24); s.len=[0]*n
        if r.bits(1):
            l=r.bits(5)+1; i=0
            while i<n:
                k=r.bits(ilog(n-i))
                for j in range(k): s.len[i+j]=l
                i+=k; l+=1
        else:
            sparse=r.bits(1)
            for i in range(n):
                if not sparse or r.bits(1): s.len[i]=r.bits(5)+1
        s.map=r.bits(4)
        if s.map:
            s.low=r.bits(32); s.delta=r.bits(32); s.bits=r.bits(4)+1; s.seq=r.bits(1); q=s.quant(n) if s.map==1 else n*s.dim; s.val=[r.bits(s.bits) for _ in range(q)]
        w=words(s.len); s.tree={(l,x):i for i,(l,x) in enumerate(zip(s.len,w)) if l}
    def quant(s,n):
        q=int(round(n**(1/s.dim)))+1
        while q**s.dim>n: q-=1
        return q
    def read(s,r):
        x=0; l=0
        while True:
            x=x<<1|r.bits(1); l+=1; e=s.tree.get((l,x))
            if e is not None: s.count[e]=s.count.get(e,0)+1; return e
            if l>32: raise ValueError('no such code')
    def vector(s,e):
        """The indices of the values of an entry."""
        if s.map==2: return s.val[e*s.dim:(e+1)*s.dim]
        q=len(s.val); out=[]
        for _ in range(s.dim): out.append(s.val[e%q]); e//=q
        return out
    def fitted(s,whole):
        """The smallest book for what was used; `whole`: libvorbis wants an entry for each thinkable class. .new: {old entry: (word, length)}"""
        used=dict(s.count)
        for e in range(s.entries):      # a tree of one leaf is not a tree for every decoder
            if len(used)>=2: break
            if s.len[e]: used.setdefault(e,0)
        heap=[(max(1,c)+ (0 if c else 0),i,(e,)) for i,(e,c) in enumerate(sorted(used.items()))]; heapq.heapify(heap); depth=dict.fromkeys(used,0); k=len(heap)
        while len(heap)>1:
            a=heapq.heappop(heap); b=heapq.heappop(heap)
            for e in a[2]+b[2]: depth[e]+=1
            heapq.heappush(heap,(a[0]+b[0],k,a[2]+b[2])); k+=1
        assert max(depth.values())<=32
        best=None
        for way in ('keep','list'):
            b=Book(); b.dim=s.dim; b.map=s.map
            if s.map: b.low,b.delta,b.bits,b.seq=s.low,s.delta,s.bits,s.seq
            if way=='keep':
                n=s.entries if s.map==1 or whole else max(used)+1; at={e:e for e in used}
                if s.map: b.val=s.val if s.map==1 else s.val[:n*s.dim]
            else:
                if not s.map: continue
                n=len(used); at={e:i for i,e in enumerate(sorted(used))}; b.map=2; b.val=[v for e in sorted(used) for v in s.vector(e)]
            b.entries=n; b.len=[0]*n
            for e,i in at.items(): b.len[i]=depth[e]
            w=words(b.len); b.new={e:(w[i],b.len[i]) for e,i in at.items()}; o=Writer(); b.write(o); size=len(o.bytes())*8
            if best is None or size<best[0]: best=(size,b)
        return best[1]
    def write(s,o):
        o.bits(0x564342,24); o.bits(s.dim,16); o.bits(s.entries,24); o.bits(0,1); sparse=0 in s.len; o.bits(int(sparse),1)
        for l in s.len:
            if sparse: o.bits(int(l>0),1)
            if l: o.bits(l-1,5)
        o.bits(s.map,4)
        if s.map:
            o.bits(s.low,32); o.bits(s.delta,32); o.bits(s.bits-1,4); o.bits(s.seq,1)
            for v in s.val: o.bits(v,s.bits)

# ------------------------------------------------------------------ the other parts of the setup
class Floor:
    def __init__(s,r):
        assert r.bits(16)==1; s.parts=[r.bits(4) for _ in range(r.bits(5))]; s.cls=[]
        for _ in range(max(s.parts,default=-1)+1):
            dim=r.bits(3)+1; sub=r.bits(2); master=r.bits(8) if sub else None; s.cls.append([dim,sub,master,[r.bits(8)-1 for _ in range(1<<sub)]])
        s.mult=r.bits(2)+1; s.range=r.bits(4); s.x=[r.bits(s.range) for c in s.parts for _ in range(s.cls[c][0])]
    def write(s,o,book):
        o.bits(1,16); o.bits(len(s.parts),5)
        for p in s.parts: o.bits(p,4)
        for dim,sub,master,books in s.cls:
            o.bits(dim-1,3); o.bits(sub,2)
            if sub: o.bits(book.get(master,0),8)
            for b in books: o.bits(book[b]+1 if b in book else 0,8)
        o.bits(s.mult-1,2); o.bits(s.range,4)
        for x in s.x: o.bits(x,s.range)
class Residue:
    def __init__(s,r):
        s.type=r.bits(16); s.begin=r.bits(24); s.end=r.bits(24); s.size=r.bits(24)+1; n=r.bits(6)+1; s.master=r.bits(8); c=[]
        for _ in range(n): low=r.bits(3); c.append(low|(r.bits(5)<<3 if r.bits(1) else 0))
        s.books=[[r.bits(8) if x>>j&1 else None for j in range(8)] for x in c]
    def write(s,o,book):
        if s.master not in book:        # nobody reads it: one class of nothing, or libvorbis misses the entries of the other classes
            o.bits(s.type,16); o.bits(0,24); o.bits(0,24); o.bits(0,24); o.bits(0,6); o.bits(0,8); o.bits(0,4); return
        o.bits(s.type,16); o.bits(s.begin,24); o.bits(s.end,24); o.bits(s.size-1,24); o.bits(len(s.books)-1,6); o.bits(book.get(s.master,0),8)
        left=[[b if b in book else None for b in row] for row in s.books]
        for row in left:
            c=sum(1<<j for j,b in enumerate(row) if b is not None); o.bits(c&7,3); o.bits(int(c>7),1)
            if c>7: o.bits(c>>3,5)
        for row in left:
            for b in row:
                if b is not None: o.bits(book[b],8)

def shrink(data):
    """The same sound in fewer bytes; the data itself when that is not possible."""
    pg=pages(data); packets=[]; ends=[]; cur=b''
    for n,(flags,granule,serial,parts) in enumerate(pg):
        for part,whole in parts:
            cur+=part
            if whole: packets.append(cur); ends.append(n); cur=b''
    ident,setup=packets[0],packets[2]
    if ident[11]!=1: return data
    sizes=[1<<(ident[28]&15),1<<(ident[28]>>4)]; r=Reader(setup[7:]); assert setup[:7]==b'\x05vorbis'
    books=[Book(r) for _ in range(r.bits(8)+1)]
    for _ in range(r.bits(6)+1): assert r.bits(16)==0
    floors=[Floor(r) for _ in range(r.bits(6)+1)]; residues=[Residue(r) for _ in range(r.bits(6)+1)]; maps=[]
    for _ in range(r.bits(6)+1):
        assert r.bits(16)==0 and r.bits(1)==0 and r.bits(1)==0 and r.bits(2)==0; r.bits(8); maps.append((r.bits(8),r.bits(8)))
    modes=[(r.bits(1),r.bits(32),r.bits(8)) for _ in range(r.bits(6)+1)]; assert r.bits(1)==1
    mb=ilog(len(modes)-1); streams=[]; used=set()
    for p in packets[3:]:       # every packet becomes a list of (value, bits) and (book, entry)
        q=Reader(p); out=[]
        try:
            if not p or q.bits(1): return data
            m=q.bits(mb); used.add(m); long,_,mp=modes[m]; out.append(('mode',m))
            if long: out.append((q.bits(2),2))
            n=sizes[long]//2; fl,rs=floors[maps[mp][0]],residues[maps[mp][1]]; on=q.bits(1); out.append((on,1))
            if on:
                b=ilog([256,128,86,64][fl.mult-1]-1); out+=[(q.bits(b),b),(q.bits(b),b)]
                for c in fl.parts:
                    dim,sub,master,bk=fl.cls[c]; v=0
                    if sub: v=books[master].read(q); out.append((master,v,0))
                    for _ in range(dim):
                        k=bk[v&((1<<sub)-1)]; v>>=sub
                        if k>=0: out.append((k,books[k].read(q),0))
                begin,end=min(rs.begin,n),min(rs.end,n); parts=(end-begin)//rs.size; dim=books[rs.master].dim; cl=[0]*(parts+dim)
                for pas in range(8):
                    i=0
                    while i<parts:
                        if pas==0:
                            v=books[rs.master].read(q); out.append((rs.master,v,0))
                            for j in range(dim-1,-1,-1): cl[i+j]=v%len(rs.books); v//=len(rs.books)
                        for _ in range(dim):
                            if i>=parts: break
                            k=rs.books[cl[i]][pas]
                            if k is not None:
                                for _ in range(rs.size//books[k].dim): out.append((k,books[k].read(q),0))
                            i+=1
        except EOFError: return data     # it ends inside a code word: leave it alone
        if q.n-q.at>=8: return data
        streams.append(out)
    # what is left of the setup
    keep=[i for i,b in enumerate(books) if b.count] or [0]; at={b:i for i,b in enumerate(keep)}; fit={b:books[b].fitted(any(x.master==b for x in residues)) for b in keep}
    um=sorted(used); up=sorted({modes[m][2] for m in um}); uf=sorted({maps[p][0] for p in up}); ur=sorted({maps[p][1] for p in up})
    o=Writer(); o.bits(len(keep)-1,8)
    for b in keep: fit[b].write(o)
    o.bits(0,6); o.bits(0,16); o.bits(len(uf)-1,6)
    for f in uf: floors[f].write(o,at)
    o.bits(len(ur)-1,6)
    for x in ur: residues[x].write(o,at)
    o.bits(len(up)-1,6)
    for p in up: o.bits(0,16); o.bits(0,4); o.bits(0,8); o.bits(uf.index(maps[p][0]),8); o.bits(ur.index(maps[p][1]),8)
    o.bits(len(um)-1,6)
    for m in um: o.bits(modes[m][0],1); o.bits(modes[m][1],32); o.bits(up.index(modes[m][2]),8)
    o.bits(1,1); new=[ident,b'\x03vorbis'+struct.pack('<II',0,0)+b'\x01',b'\x05vorbis'+o.bytes()]; mb=ilog(len(um)-1)
    for s in streams:
        o=Writer(); o.bits(0,1)
        for t in s:
            if len(t)==3: w,l=fit[t[0]].new[t[1]]; o.bits(int(format(w,'0%db'%l)[::-1],2),l)
            elif t[0]=='mode': o.bits(um.index(t[1]),mb)
            else: o.bits(*t)
        new.append(o.bytes())
    # pages as full as they may be; a page tells the time of its last packet, known where a page of the old file ended
    serial=pg[0][2]; time={}
    for i,n in enumerate(ends): time[n]=i
    known={i:pg[n][1] for n,i in time.items()}; out=[page(2,0,serial,0,[new[0]]),page(0,0,serial,1,new[1:3])]; bunch=[]; seg=0; number=2; last=len(new)-1
    for i in range(3,len(new)):
        bunch.append(new[i]); seg+=len(new[i])//255+1
        after=0; j=i+1
        while j<=last:
            after+=len(new[j])//255+1
            if j in known: break
            j+=1
        if i in known and (i==last or seg+after>255): out.append(page(4 if i==last else 0,known[i],serial,number,bunch)); bunch=[]; seg=0; number+=1
    if bunch: return data
    out=b''.join(out); return out if len(out)<len(data) else data

if __name__=='__main__':
    a=open(sys.argv[1],'rb').read(); b=shrink(a); open(sys.argv[2],'wb').write(b); print(len(a),'->',len(b))
