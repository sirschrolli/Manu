// Bereitet einen Probenbau zum Wiegen vor: Jedes Modul gibt danach über `globalThis.__zustand` Auskunft, was seine Veränderlichen auf oberster Ebene gerade halten.
// Die Probe tests/lang/speicher_wo.js liest das und schreibt auf, wer wie viel Speicher belegt und wessen Merkzettel wächst. Nie auf ein Paket anwenden, das hinausgeht.
//
//   node tools/zustand.mjs ORDNER/bp/scripts        (braucht das Paket „typescript“ von npm, für alle eingerichtet: Es liest die Namen genau)
import { execSync } from "node:child_process";
import { readdirSync, readFileSync, renameSync, writeFileSync } from "node:fs";
import { createRequire } from "node:module";
import { join, relative, resolve } from "node:path";

const ts = createRequire(`${execSync("npm root -g").toString().trim()}/`)("typescript"), root = resolve(process.argv[2]);
/** Alle Namen links vom Gleichheitszeichen, auch aus { a, b: [c] } */
const bound = (name, out) => (ts.isIdentifier(name) ? out.push(name.text) : name.elements.forEach(e => e.name && bound(e.name, out)));
let modules = 0, count = 0;
for (const path of readdirSync(root, { recursive: true }).filter(f => f.endsWith(".js")).map(f => join(root, f))) {
  const name = relative(root, path);
  if (/^tests\/|^(main|themes)\.js$/.test(name)) continue;
  const text = readFileSync(path, "utf8"), names = [];
  for (const statement of ts.createSourceFile(path, text, ts.ScriptTarget.Latest, true, ts.ScriptKind.JS).statements) {
    if (!ts.isVariableStatement(statement)) continue;
    for (const { name: left, initializer: right } of statement.declarationList.declarations) {
      if (!right || !(ts.isArrowFunction(right) || ts.isFunctionExpression(right) || ts.isNumericLiteral(right))) bound(left, names);
    }
  }
  if (!names.length || text.includes("globalThis.__zustand")) continue;
  // (ersetzen, nicht überschreiben: Die Datei kann mit dem Grundpaket geteilt sein)
  writeFileSync(`${path}.neu`, `${text.trimEnd()}\n(globalThis.__zustand ??= new Map()).set(${JSON.stringify(name)}, () => ({ ${names.join(", ")} }));\n`);
  renameSync(`${path}.neu`, path);
  modules++;
  count += names.length;
}
console.log(`${modules} Module, ${count} Namen`);
