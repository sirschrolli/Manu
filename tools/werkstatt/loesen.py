# loesen.py DATEI WAHL … : löst Streitstellen einer Datei: je Stelle „a“ (Hauptzweig), „b“ (Zweig) oder „ab“ (beide nacheinander); schreibt /tmp/ab/geloest_<name>
import sys,re
rel,choice=sys.argv[1],sys.argv[2:]
s=open('/home/claude/manu/'+rel,encoding='utf-8').read()
pat=re.compile(r'<<<<<<< [^\n]*\n(.*?)=======\n(.*?)>>>>>>> [^\n]*\n',re.S)
n=0
def f(m):
    global n
    c=choice[n] if n<len(choice) else choice[-1]; n+=1
    return {'a':m[1],'b':m[2],'ab':m[1]+m[2]}[c]
s=pat.sub(f,s)
assert '<<<<<<<' not in s
out='/tmp/ab/geloest_'+rel.replace('/','_'); open(out,'w',encoding='utf-8').write(s); print(n,'Stellen ->',out)
