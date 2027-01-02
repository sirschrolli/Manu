#!/usr/bin/env python3
"""fortschritt.py – legt die erzeugten Dateien neuer Fortschritte (node(...) in ModAdvancements.java, nur .when("x", p -> granted())) und ihre Texte im Repo an, wie runData es täte.
Aufruf: fortschritt.py kennung [kennung …]   (z. B. kingdoms/mercy)"""
import json,re,sys,os
R='/home/claude/manu/'; S=open(R+'src/main/java/io/github/sirschrolli/kingdomsatwar/datagen/ModAdvancements.java').read()
L={k:R+f'src/generated/resources/assets/kingdomsatwar/lang/{k}.json' for k in('en_us','de_de')}; T={k:json.load(open(p)) for k,p in L.items()}
def snake(x): return x.lower()
for id_ in sys.argv[1:]:
    m=re.search(r'node\("'+re.escape(id_)+r'", "([^"]+)", (.+?)\)((?:\.\w+\(\))*)\s*\.when\("(\w+)", p -> granted\(\)\)\s*\.text\((.+?)\);',S,re.S); assert m,id_
    parent,icon,mods,crit,texts=m.groups()
    v=re.search(r'Items\.([A-Z_0-9]+)',icon); it=re.findall(r'([A-Z_0-9]{3,})',icon)[-1].lower()
    ns='kingdomsatwar' if ('ModItems.' in icon or 'registry.' in icon) else 'minecraft'
    ts=[eval(x) for x in re.findall(r'"(?:[^"\\]|\\.)*"',texts)]; assert len(ts)==4,(id_,ts)
    key='advancements.kingdomsatwar.'+id_.replace('/','.')
    d={'parent':'kingdomsatwar:'+parent,'criteria':{crit:{'trigger':'minecraft:impossible'}},'display':{'description':{'translate':key+'.description'}}}
    fr=[f for f in('goal','challenge') if f'.{f}()' in mods]
    if fr: d['display']['frame']=fr[0]
    if '.hidden()' in mods: d['display']['hidden']=True
    d['display']['icon']={'id':f'{ns}:{it}'}; d['display']['title']={'translate':key+'.title'}
    d['requirements']=[[crit]]; d['sends_telemetry_event']=True
    p=R+f'src/generated/resources/data/kingdomsatwar/advancement/{id_}.json'
    os.makedirs(os.path.dirname(p),exist_ok=True)
    if not os.path.exists(p): open(p,'w').write(json.dumps(d,indent=2,ensure_ascii=False))
    for k,(t,b) in (('en_us',(ts[0],ts[2])),('de_de',(ts[1],ts[3]))): T[k][key+'.title']=t; T[k][key+'.description']=b
    print(id_,ns+':'+it,fr,ts[1])
for k,p in L.items():
    n=f'/tmp/vs/{k}.json'; open(n,'w').write(json.dumps(dict(sorted(T[k].items())),indent=2,ensure_ascii=False))
