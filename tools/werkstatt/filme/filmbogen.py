"""Kontaktbogen eines Films: filmbogen.py FILM AUS SPALTEN BREITE SCHRITT [VON BIS]"""
import subprocess, sys
import numpy as np
from PIL import Image, ImageDraw
film, aus, sp, br, schritt = sys.argv[1], sys.argv[2], int(sys.argv[3]), int(sys.argv[4]), int(sys.argv[5])
von, bis = (int(sys.argv[6]), int(sys.argv[7])) if len(sys.argv) > 7 else (0, 10 ** 6)
w, h = map(int, subprocess.run(["ffprobe", "-v", "error", "-select_streams", "v", "-show_entries", "stream=width,height", "-of", "csv=p=0", film], capture_output=True, text=True).stdout.strip().split(",")[:2])
hh = int(br * h / w) // 2 * 2
roh = subprocess.run(["ffmpeg", "-v", "error", "-i", film, "-vf", f"scale={br}:{hh}", "-f", "rawvideo", "-pix_fmt", "rgb24", "-"], capture_output=True).stdout
b = np.frombuffer(roh, np.uint8).reshape(-1, hh, br, 3)
nr = [i for i in range(len(b)) if von <= i < bis and (i - von) % schritt == 0]
ze = (len(nr) + sp - 1) // sp
t = Image.new("RGB", (sp * (br + 3), ze * (hh + 3)), (16, 16, 20))
d = ImageDraw.Draw(t)
for k, i in enumerate(nr):
    x, y = (k % sp) * (br + 3), (k // sp) * (hh + 3)
    t.paste(Image.fromarray(b[i]), (x, y))
    d.text((x + 4, y + 3), str(i), fill=(255, 255, 0))
t.save(aus, quality=88)
print(len(b), "Bilder", t.size)
