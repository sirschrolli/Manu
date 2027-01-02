import sys, subprocess, numpy as np
f=sys.argv[1]; W,H=320,180
p=subprocess.run(['ffmpeg','-v','error','-i',f,'-vf',f'scale={W}:{H}','-f','rawvideo','-pix_fmt','rgb24','-'],capture_output=True).stdout
a=np.frombuffer(p,np.uint8).reshape(-1,H,W,3).astype(int)
r=((a[...,0]>215)&(a[...,1]>105)&(a[...,1]<235)&(a[...,2]<140)).sum(axis=(1,2))
on=[i for i in range(1,len(r)) if r[i]-r[i-1]>60]
print('Feuer springt an bei Bild:',on); print([int(x) for x in r[:60:3]])
