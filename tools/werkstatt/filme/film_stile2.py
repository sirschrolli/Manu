"""Drei Fassungen übereinander, im Gleichschritt, 60 Bilder je Sekunde; danach die Hiebe noch einmal halb so schnell."""
import subprocess, sys
from pathlib import Path
sys.path.insert(0,'/home/claude/manu/tools/wesen'); sys.path.insert(0,'/tmp/vs'); sys.dont_write_bytecode=True
from ansehen import SCHRIFT
from filmton import *
from PIL import Image, ImageDraw, ImageFont
B='/home/claude/werk/bilder_java/'
Q=dict(a='st21',b='st22',c='st23',v='st24')
for x in sys.argv[2:]:
    k,v=x.split('='); Q[k]=v
F=[(B+Q[s]+f'/film_stil_{s}.mp4') for s in 'abc']
V=[(B+Q['v']+f'/film_vorn_{s}.mp4') for s in 'abc']
T=[('A','Wie Minecraft, butterweich','Gerade Arme und Beine'),('B','Weiche Gelenke','Alles biegt sich rund'),('C','Wie ein Actionspiel','Weite Ausholer, Drehung, Sprung')]
W,H=1080,608
tmp=Path('/tmp/vs/stilfilm'); tmp.mkdir(exist_ok=True)
def schild(i,zusatz=''):
    im=Image.new('RGBA',(W,H),(0,0,0,0)); d=ImageDraw.Draw(im)
    for y in range(120): d.line((0,y,W,y),fill=(8,8,12,int(170*(1-y/120)**1.2)))
    d.rounded_rectangle((22,18,96,92),14,fill=[(236,196,96),(120,200,150),(236,120,96)][i]+(255,))
    f=ImageFont.truetype(SCHRIFT.format('ExtraBold'),56); b=d.textbbox((0,0),T[i][0],font=f)
    d.text((59-(b[0]+b[2])/2,55-(b[1]+b[3])/2),T[i][0],font=f,fill=(20,18,22,255))
    d.text((114,14),T[i][1],font=ImageFont.truetype(SCHRIFT.format('ExtraBold'),38),fill=(255,244,224,255))
    d.text((115,60),T[i][2]+zusatz,font=ImageFont.truetype(SCHRIFT.format('Medium'),25),fill=(228,220,208,255))
    p=tmp/f's{i}{"l" if zusatz else ""}.png'; im.save(p); return p
def teil(aus,a,b,tempo,zusatz='',filme=None,schnitt=''):
    """Bilder a…b (60 je Sekunde gedreht) mit diesem Tempo."""
    n=b-a
    cmd=['ffmpeg','-v','error','-y']
    for f in filme or F: cmd+=['-i',f]
    for i in range(3): cmd+=['-loop','1','-i',str(schild(i,zusatz))]
    fc=''
    for i in range(3):
        fc+=(f"[{i}:v]trim=start_frame={a}:end_frame={b},setpts=(N/60/TB)/{tempo},{schnitt}scale={W}:{H}:flags=lanczos,format=yuv420p[v{i}];[v{i}][{i+3}:v]overlay=0:0:shortest=1[o{i}];")
    fc+=f"[o0][o1][o2]vstack=inputs=3,pad={W}:1824+96:0:48:color=0x101014,fps=60,fade=t=in:st=0:d=0.2,fade=t=out:st={n/60/tempo-0.3}:d=0.3[x]"
    cmd+=['-filter_complex',fc,'-map','[x]','-t',f'{n/60/tempo:.3f}','-r','60','-c:v','libx264','-preset','medium','-crf','24','-maxrate','6500k','-bufsize','13000k','-pix_fmt','yuv420p',str(aus)]
    subprocess.run(cmd,check=True); return n/60/tempo
def main(ziel):
    A,Bi=12,478
    d1=teil(tmp/'t1.mp4',A,Bi,1.0)
    a2,b2=(94-3)*3,(133+14)*3
    d2=teil(tmp/'t2.mp4',a2-240,b2-240,0.4,' · Zeitlupe',V,'crop=896:504:90:52,')
    # Ton: Schritte (gedämpft), Hiebe, Treffer
    s=Spur(d1+d2)
    def z1(t): return (t*3-A)/60
    def z2(t): return d1+(t*3-a2)/60/0.4
    for i,t in enumerate((94,107,120,133)):
        s.setze(z1(t),'entity/troop/swing'+str(1+i%3),.7,1.0); s.setze(z1(t+2),dumpf(i),.7,1.0); s.setze(z1(t+2),'entity/castle/robber_knight_lance_hit'+str(1+i%3),.35,1.2)
        s.setze(z2(t),'entity/troop/swing_heavy'+str(1+i%3),.5,.62); s.setze(z2(t+2),dumpf(i,55,.3),.6,.7)
    s.setze(z1(82),'item/arms/klinge1',.8,1.0)
    s.setze(0,lade('ambient/loop/birds_far'),.4)
    s.musik('music/battle_warrior_1',0,d1+d2,.17,ab=1.0,ein=1.0,aus=1.6)
    s.raum(.08); s.schreibe(tmp/'ton.wav')
    (tmp/'l.txt').write_text(f"file '{tmp}/t1.mp4'\nfile '{tmp}/t2.mp4'\n")
    subprocess.run(['ffmpeg','-v','error','-y','-f','concat','-safe','0','-i',str(tmp/'l.txt'),'-i',str(tmp/'ton.wav'),'-c:v','copy','-c:a','aac','-b:a','128k','-shortest','-movflags','+faststart',ziel],check=True)
    print(ziel,f'{d1+d2:.1f} s',Path(ziel).stat().st_size//1000,'kB')
main(sys.argv[1])
