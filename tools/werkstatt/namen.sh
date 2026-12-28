#!/usr/bin/env bash
# namen.sh [ORDNER] – sucht in allen Scripts des Bedrock-Addons nach Namen, die es nicht gibt (und nach doppelten Schlüsseln, unerreichbaren Zeilen …). `node --check` sieht das nicht, eine
# Probe nur, wenn sie genau dort vorbeikommt: So stand am 28.12.2026 nach dem Zusammenführen zweier Zweige ein „LIMIT“ im Handelsfenster, das es nicht mehr gab.
# Braucht beim ersten Mal das Netz (npm: eslint). ORDNER: sonst der Hauptzweig.
set -uo pipefail
Q=${1:-/home/claude/manu}/bedrock/bp/scripts; L=/home/claude/werk/neu/lint; mkdir -p "$L"; cd "$L" || exit 2
[ -d node_modules/eslint ] || { npm init -y > /dev/null 2>&1; npm i --silent eslint globals > npm.log 2>&1 || { tail -3 npm.log; exit 2; }; }
[ -s eslint.config.mjs ] || cat > eslint.config.mjs <<'K'
import globals from "globals";
export default [{ files: ["**/*.js"], languageOptions: { ecmaVersion: 2024, sourceType: "module", globals: { console: "readonly", ...globals.es2021 } },
  rules: Object.fromEntries(["no-undef", "no-dupe-keys", "no-dupe-args", "no-unreachable", "no-const-assign", "no-import-assign", "no-redeclare", "no-dupe-else-if", "no-self-assign", "no-unsafe-negation", "use-isnan",
    "valid-typeof", "no-func-assign", "no-class-assign", "no-this-before-super", "getter-return", "no-setter-return", "no-duplicate-case", "no-loss-of-precision"].map(name => [name, "error"])) }];
K
cd "$Q" && "$L/node_modules/.bin/eslint" --config "$L/eslint.config.mjs" . && echo "$(find . -name '*.js' | wc -l) Dateien, kein Name ohne Bedeutung"
