import sys, runpy
sys.argv=['maenner.py','/tmp/x.jpg','b']
import importlib.util
spec=importlib.util.spec_from_file_location('mm','/tmp/vs/schrolli/maenner.py'); M=importlib.util.module_from_spec(spec); spec.loader.exec_module(M)
from PIL import Image, ImageDraw, ImageFont
sys.path.insert(0,'/home/claude/manu/tools/wesen')
from ansehen import SCHRIFT
f=lambda s,a='ExtraBold': ImageFont.truetype(SCHRIFT.format(a),s)
# Tafel der Köpfe
k=Image.open('/tmp/vs/schrolli/m56.png').convert('RGB'); d=ImageDraw.Draw(k)
T=(('A','Kurzes Haar, glatt rasiert'),('B','Kurzes Haar, kurzer Bart'),('C','Dunkles Haar, voller Bart'),('D','Weißes Haar, langer Bart'))
for i,(b,t) in enumerate(T):
    x,y=(i%2)*900,(i//2)*1000
    d.rounded_rectangle((x+26,y+26,x+146,y+146),22,fill=(20,28,58)); d.text((x+86,y+86),b,font=f(92),fill=(255,226,150),anchor='mm')
    w=d.textlength(t,font=f(40,'SemiBold')); d.rounded_rectangle((x+26,y+914,x+66+w,y+976),16,fill=(20,28,58)); d.text((x+46,y+945),t,font=f(40,'SemiBold'),fill=(255,250,236),anchor='lm')
d.line((900,0,900,2000),fill=(20,28,58),width=8); d.line((0,1000,1800,1000),fill=(20,28,58),width=8)
k.save('/home/claude/werk/ausgabe/schrolli/Schrolli als Mann Koepfe A bis D.jpg',quality=90)
m,img,glow=M.fertig('b')
P=M.pose(M.RUHE,M.OFFEN)
a=M.bild(m,img,glow,(20,4,7.2,(0,-3.0,0)),1000,1350,P); b=M.bild(m,img,glow,(-6,2,4.0,(0,0.5,0)),800,1350,P)
s=Image.new('RGB',(1800,1350)); s.paste(a,(0,0)); s.paste(b,(1000,0)); s.save('/home/claude/werk/ausgabe/schrolli/Schrolli als Mann ganzer Koerper.jpg',quality=90); print(s.size)
