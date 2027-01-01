import sys; sys.path.insert(0,'/tmp/vs/urmeer')
import numpy as np
from rausch import Noise
from PIL import Image
import importlib.util
spec=importlib.util.spec_from_file_location('g2','/tmp/vs/urmeer/gelaende2.py'); sys.argv=['x',sys.argv[1] if len(sys.argv)>1 else '1']
g2=importlib.util.module_from_spec(spec); spec.loader.exec_module(g2)
S=g2.SEED; A=Noise(S+11,-7,1,.5); B=Noise(S+12,-7,1,.5); cm=g2.cm; N=g2.N
def hoehe(x,z):
    n=g2.teile(x,z); h,s1,s2,t,lift,isle=g2.hoehe(x,z,n)
    sp=cm(n['spires'],.6,.68,0,1); reach=cm(n['swell'],-.5,.5,.45,1)
    co=cm(n['spires'],.40,.74,0,1)**2
    return np.maximum(h+reach*(sp*np.maximum(89-h,0)*(1-s1)+co*s2*(1-t)*80),-519), n['abyss']-.30*np.maximum(isle,lift*.8)
def dichte(x,y,z,h,k):
    d=(h-y)/8+N['det'](x,y*1.3,z)*(.3+.66*np.clip((40-y)/120,0,1))
    tube=np.maximum(np.abs(A(x,y*1.4,z)),np.abs(B(x,y*1.4,z)))
    gr=(tube-.07)*16+cm(y,-70,10,0,12)+cm(y,-522,-502,12,0)+cm(k,-.10,-.04,12,0)
    return np.minimum(d,gr)
rows=[]
W=1300
for zz in (700,1900,3100):
    xs=np.arange(W)*1.3+700; hh,kk=hoehe(xs,np.full(W,float(zz))); ys=np.arange(130,-529,-1.3)[:,None]
    d=dichte(xs[None]*np.ones_like(ys),ys*np.ones((1,W)),float(zz),hh[None],kk[None])
    im=np.zeros((len(ys),W,3),np.uint8); im[:]=np.array([150,200,235])
    tief=np.clip((96-ys)/600,0,1)
    im=np.where(np.broadcast_to((ys<96)&(d<=0),d.shape)[...,None],(np.stack([30-26*tief,110-104*tief,180-150*tief],-1)*np.ones((1,W,1))).astype(np.uint8),im)
    im=np.where((d>0)[...,None],np.array([104,98,92],np.uint8),im)
    rows.append(im); rows.append(np.full((6,W,3),255,np.uint8))
Image.fromarray(np.concatenate(rows)).save('/tmp/vs/urmeer/grotten2.jpg',quality=85)
