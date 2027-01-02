import struct, sys, numpy as np
from pathlib import Path
class In:
    def __init__(s,b): s.b=b; s.i=0
    def r(s,f):
        n=struct.calcsize('>'+f); v=struct.unpack_from('>'+f,s.b,s.i); s.i+=n; return v
    def utf(s):
        n=s.r('H')[0]; t=s.b[s.i:s.i+n].decode('utf8'); s.i+=n; return t
def lies(p):
    d=In(Path(p).read_bytes()); assert d.r('i')[0]==0x4B524C32; kopf=d.utf()
    bones=[]
    for _ in range(d.r('B')[0]):
        n=d.utf(); par=d.r('b')[0]; xyz=d.r('fff'); m=d.r('b')[0]; bones.append((n,par,xyz,m))
    moved=max([b[3] for b in bones])+1
    for _ in range(2): [d.utf() for _ in range(d.r('B')[0])]
    for _ in range(d.r('B')[0]): d.r('B6fB')
    for _ in range(d.r('B')[0]):
        d.r('BB'); 
        for _ in range(d.r('B')[0]): d.utf(); d.r('7f')
        d.r('8f')
    clips={}
    for _ in range(d.r('H')[0]):
        name=d.utf(); t,=d.r('f'); loop,=d.r('b'); st,=d.r('f'); fr,=d.r('H'); hides=[(d.utf(),*d.r('ff')) for _ in range(d.r('B')[0])]
        T=[]
        for _b in bones:
            n=1 if d.r('b')[0]==0 else fr; T.append(np.array(d.r(f'{n*4}h'),float).reshape(n,4)/32767)
        M=[]
        for _b in range(moved):
            n=1 if d.r('b')[0]==0 else fr; M.append(np.array(d.r(f'{n*3}h'),float).reshape(n,3)/512)
        clips[name]=dict(t=t,loop=bool(loop),stride=st,frames=fr,hides=hides,T=T,M=M)
    assert d.i==len(d.b),(d.i,len(d.b)); return kopf,bones,clips
if __name__=='__main__':
    for p in sys.argv[1:]:
        k,b,c=lies(p); ix={x[0]:i for i,x in enumerate(b)}; zahl=0; bsp=[]
        for n,cl in c.items():
            for g in ('forearm_r','forearm_l','shin_r','shin_l'):
                if g not in ix: continue
                q=cl['T'][ix[g]]
                if len(q)<2: continue
                a=q if not cl['loop'] else np.vstack([q,q[:1]])
                w=np.degrees(np.arccos(np.clip(np.abs((a[1:]*a[:-1]).sum(1)),0,1))*2)
                for i in np.where(w>90)[0]: zahl+=1; bsp.append(f'{n}@{i/2:.1f}:{g}={w[i]:.0f}')
        print(Path(p).name,len(c),'Bewegungen, Umklappen',zahl,' '.join(bsp[:4]))
