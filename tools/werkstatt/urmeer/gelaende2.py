import sys; sys.path.insert(0,'/tmp/vs/urmeer')
import numpy as np
from rausch import Noise
from PIL import Image
SEED=int(sys.argv[1]) if len(sys.argv)>1 else 1
SEA=96; FLOOR=56
N=dict(reef=Noise(SEED+1,-9,1,.6,.3), veg=Noise(SEED+2,-8,1,.5), isl=Noise(SEED+3,-9,1,.7,.35), tr=Noise(SEED+4,-9,1,.5,.25), hills=Noise(SEED+5,-7,1,.55,.25), swell=Noise(SEED+6,-5,1,.5), spires=Noise(SEED+7,-4,1,.4),
       abyss=Noise(SEED+8,-10,1,.6,.35,.18), mounts=Noise(SEED+9,-7,1,.5), det=Noise(SEED+10,-5,1,.6,.3))
cm=lambda v,a,b,c,d: c+(d-c)*np.clip((v-a)/(b-a),0,1)
def teile(x,z):
    n={k:f(x,0,z) for k,f in N.items() if k!='det'}
    return n
def hoehe(x,z,n=None):
    n=n or teile(x,z)
    hills=n['hills']*11; swell=n['swell']*2.6
    isle=cm(n['isl'],.47-.08,.47+.12,0,1)
    lift=cm(n['reef'],.26-.1,.26+.1,0,1)
    a=n['abyss']
    # Hang in zwei Stufen: vom Schelf in die Tiefsee-Ebene, von dort in den Abgrund
    land=np.maximum(isle, lift*.8)
    k=a-.30*land                                            # unter Inseln und Riffen kein Abgrund
    s1=cm(k,-.02,.10,0,1); s2=cm(k,.20,.31,0,1)
    trench=cm(np.abs(n['tr']),.03,.09,1,0)*s1               # schmale Gräben durch die Ebene und den Abgrund
    base=FLOOR+hills*(1-.7*lift)*(1+1.1*s1)+swell+lift*(SEA-4-FLOOR)*(1-s1)+isle*(SEA+18-FLOOR)+isle*hills*.6
    base=base-205*s1-215*s2-trench*(70+75*s2)
    mount=cm(n['mounts'],.42,.95,0,1)*s1*(1-trench)*150
    return np.maximum(base+mount,-519), s1, s2, trench, lift, isle
if __name__=='__main__':
    g=6; w=640
    x,z=np.meshgrid(np.arange(w)*g,np.arange(w)*g)
    h,s1,s2,t,lift,isle=hoehe(x,z)
    h=np.maximum(h,-522)
    print('Anteile: Schelf %.2f Hang %.2f Ebene %.2f Abgrund %.2f tiefer als -400 %.2f tiefer als -480 %.3f'%((s1<=0).mean(),((s1>0)&(s1<1)).mean(),((s1>=1)&(s2<=0)).mean(),(s2>=1).mean(),(h<-400).mean(),(h<-480).mean()), 'min',h.min(),'max',h.max())
    # Karte
    stops=[(-522,(4,4,18)),(-400,(14,10,46)),(-300,(20,24,86)),(-150,(20,60,130)),(0,(30,110,170)),(50,(60,160,190)),(88,(190,220,190)),(96,(240,226,170)),(100,(110,170,80)),(130,(90,130,70))]
    col=np.stack([np.interp(h,[s[0] for s in stops],[s[1][c] for s in stops]) for c in range(3)],-1)
    gy,gx=np.gradient(h,g); sh=np.clip(1-(gx*.35+gy*.35),.45,1.5)
    Image.fromarray(np.clip(col*sh[...,None],0,255).astype(np.uint8)).save('/tmp/vs/urmeer/karte2.png')
    # drei Schnitte
    W=1400; rows=[]
    for zz in (700,1900,3100):
        xs=np.arange(W)*2.6
        hh,*_=hoehe(xs,np.full(W,float(zz)))
        ys=np.arange(150,-529,-2)[:,None]
        d=(hh[None]-ys)/8+(N['det'](xs[None],ys*1.3,zz)*.3)*(1+np.clip((40-ys)/120,0,1)*2.2)
        im=np.zeros((len(ys),W,3),np.uint8)
        im[:]=np.array([150,200,235])
        wasser=(ys<SEA)&(d<=0)
        tief=np.clip((SEA-ys)/600,0,1)
        im=np.where(np.broadcast_to(wasser,d.shape)[...,None],(np.stack([30-26*tief,110-104*tief,180-150*tief],-1)*np.ones((1,W,1))).astype(np.uint8),im)
        im=np.where((d>0)[...,None],np.array([104,98,92],np.uint8),im)
        im[(np.abs(ys[:,0]%100)<2)]=np.minimum(im[(np.abs(ys[:,0]%100)<2)].astype(int)+18,255)
        rows.append(im); rows.append(np.full((6,W,3),255,np.uint8))
    Image.fromarray(np.concatenate(rows).astype(np.uint8)).save('/tmp/vs/urmeer/schnitt2.png')
