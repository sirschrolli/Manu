#!/usr/bin/env bash
# setze_in.sh ARBEITSORDNER DATEI NEU – wie setze.sh, nur in einem anderen Arbeitsordner
cd "$1" || exit 1; f=$2; n=$3; [ -s "$n" ] || { echo "leer: $n"; exit 1; }
case $f in *.js) cp "$n" /tmp/pruef_$$.mjs; node --check /tmp/pruef_$$.mjs || exit 1;; *.py) python3 -c "import ast,sys;ast.parse(open(sys.argv[1],encoding='utf-8').read())" "$n" || exit 1;; esac
m=100644; [ -x "$f" ] && m=100755
h=$(git hash-object -w "$n") && git update-index --add --cacheinfo "$m,$h,$f" && git checkout-index -f -- "$f" && echo "gesetzt: $f"
