import subprocess,sys
from PIL import Image, ImageDraw
def bogen(film,aus,bilder,x,y,w,h,spalten,breite):
    sel='+'.join(f'eq(n,{b})' for b in bilder)
    hh=round(h*breite/w/2)*2
    p=subprocess.run(['ffmpeg','-v','error','-i',film,'-vf',f"select='{sel}',crop={w}:{h}:{x}:{y},scale={breite}:{hh}:flags=lanczos",'-fps_mode','passthrough','-f','rawvideo','-pix_fmt','rgb24','-'],capture_output=True).stdout
    n=len(p)//(breite*hh*3); zeilen=(n+spalten-1)//spalten; im=Image.new('RGB',(spalten*breite,zeilen*hh))
    for i in range(n):
        t=Image.frombytes('RGB',(breite,hh),p[i*breite*hh*3:(i+1)*breite*hh*3]); ImageDraw.Draw(t).text((3,2),str(bilder[i]),fill=(255,255,0)); im.paste(t,((i%spalten)*breite,(i//spalten)*hh))
    im.save(aus,quality=88); print(aus,im.size,n)
if __name__=='__main__':
    film,aus,x,y,w,h,sp,br=sys.argv[1],sys.argv[2],*map(int,sys.argv[3:9]); b=[]
    for t in sys.argv[9:]:
        if '-' in t:
            a,r=t.split('-'); e,s=(r.split(':')+['1'])[:2]; b+=list(range(int(a),int(e)+1,int(s)))
        else: b.append(int(t))
    bogen(film,aus,b,x,y,w,h,sp,br)
