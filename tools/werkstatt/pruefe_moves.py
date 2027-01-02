"""Sucht Sprünge: Zwischen zwei gespeicherten Bildern mischt das Spiel die Drehungen der Knochen; weicht die Waffe dabei von ihrem Weg ab?"""
import sys; sys.dont_write_bytecode=True; sys.path.insert(0,'/home/claude/manu/tools')
import numpy as np
from entitygen.held import weich as w
from entitygen.held.moves import RATE
def pruefe(clips, grenze=14.0, knochen=('weapon_r','forearm_r','forearm_l','shin_r','shin_l')):
    vr=w.Vorrat(clips); mist=[]
    for c in clips:
        vr.bei(c.name,0); P=vr.posen[c.name]; n=len(P); W=[w.lagen(w.als_matrix(p)) for p in P]
        for i in range(n if c.loop else n-1):
            j=(i+1)%n
            M=w.lagen(w.als_matrix(w.kurve(P[(i-1)%n if c.loop else max(0,i-1)],P[i],P[j],P[(j+1)%n if c.loop else min(n-1,j+1)],0.5)))
            for b in knochen:
                a=W[i][b][0]; e=W[j][b][0]; m=M[b][0]
                # Drehung zwischen den Bildern und Abweichung der Mitte
                achse=1 if b.startswith('weapon') else 1
                da=np.degrees(np.arccos(np.clip(a[:,achse]@e[:,achse],-1,1)))
                soll=a[:,achse]+e[:,achse]; soll=soll/max(1e-6,np.linalg.norm(soll))
                ab=np.degrees(np.arccos(np.clip(soll@m[:,achse],-1,1)))
                if ab>grenze: mist.append((round(ab),c.name,round(i/RATE,1),b,round(da)))
                loc=np.degrees(np.arccos(np.clip(abs(np.asarray(P[i][b][0])@np.asarray(P[j][b][0])),0,1))*2)
                if loc>100: mist.append((round(loc),c.name,round(i/RATE,1),b+' örtlich',round(da)))
    mist.sort(key=lambda x:-x[0]); return mist
if __name__=='__main__':
    from entitygen.held import waffen
    for a in sys.argv[1:]:
        m=pruefe(getattr(waffen,a)())
        print(a,len(m)); [print('  ',*x) for x in m[:12]]
