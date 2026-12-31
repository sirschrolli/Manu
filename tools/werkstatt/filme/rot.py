import sys, subprocess, numpy as np
f=sys.argv[1]; W,H=320,180
p=subprocess.run(['ffmpeg','-v','error','-i',f,'-vf',f'scale={W}:{H}','-f','rawvideo','-pix_fmt','rgb24','-'],capture_output=True).stdout
a=np.frombuffer(p,np.uint8).reshape(-1,H,W,3).astype(int)
r=((a[...,0]>150)&(a[...,1]<105)&(a[...,2]<110)).sum(axis=(1,2))
on=[]
for i in range(2,len(r)):
    if r[i]-min(r[i-1],r[i-2])>140 and (not on or i-on[-1]>7): on.append(i)
print(len(a),'Bilder; Treffer (Ticks):',[round(i/2,1) for i in on]); print('Rot:',[int(x) for x in r[::12]])
