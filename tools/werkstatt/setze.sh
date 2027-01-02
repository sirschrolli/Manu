#!/usr/bin/env bash
# setze.sh DATEI NEU – Git schreibt den Inhalt von NEU an die Stelle DATEI (relativ zum Repo) und merkt sie vor.
cd /home/claude/manu || exit 1
f=$1; n=$2; [ -s "$n" ] || { echo "leer: $n"; exit 1; }
case $f in
  *.js) cp "$n" /tmp/pruef.mjs; node --check /tmp/pruef.mjs || exit 1;;
  *.py) python3 -c "import ast,sys;ast.parse(open(sys.argv[1],encoding='utf-8').read())" "$n" || exit 1;;
esac
m=100644; [ -x "$f" ] && m=100755
h=$(git hash-object -w "$n") && git update-index --add --cacheinfo "$m,$h,$f" && git checkout-index -f -- "$f" && echo "gesetzt: $f"
