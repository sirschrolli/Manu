# jedit(datei, [(alt, neu), …]) – ersetzt jede Stelle genau einmal und schreibt das Ergebnis nach /tmp/ab/j_<Name> (dann setze.sh)
import os
J='src/main/java/io/github/sirschrolli/kingdomsatwar/'
def jedit(rel,pairs,root='/home/claude/manu/'):
    p=root+rel if rel.startswith('src') or rel.startswith('bedrock') else root+J+rel
    s=open(p,encoding='utf-8').read()
    for a,b in pairs:
        assert s.count(a)==1,(rel,s.count(a),a[:90]); s=s.replace(a,b)
    os.makedirs('/tmp/ab',exist_ok=True)
    out='/tmp/ab/j_'+os.path.basename(p); open(out,'w',encoding='utf-8').write(s); print(rel,out)
