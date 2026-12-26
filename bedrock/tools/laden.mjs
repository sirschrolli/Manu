// Lädt main.js eines gebauten Pakets wirklich – mit einer Attrappe des Spiels. link.mjs sieht nur, ob es jeden eingeführten Namen gibt; hier zeigt sich, ob er beim
// Laden auch schon fertig ist. Führen zwei Dateien im Kreis einander ein und nimmt eine davon gleich beim Laden etwas von der anderen, bricht das Spiel mit
// „… is not initialized“ ab, und kein Script läuft. Aufruf: node --experimental-vm-modules --no-warnings laden.mjs ORDNER/bp/scripts
import { existsSync, readFileSync } from "node:fs";
import { dirname, join, relative, resolve } from "node:path";
import vm from "node:vm";

const root = resolve(process.argv[2]);
/** Etwas, das alles sein kann: rufen, anlegen, durchlaufen, abfragen – es kommt immer wieder so etwas heraus. */
function dummy() {
  const fn = function () {};
  return new Proxy(fn, {
    get(_, key) {
      if (key === Symbol.toPrimitive) return () => 1;
      if (key === Symbol.iterator) return function* () {};
      if (key === "then") return undefined;                                // kein Versprechen
      if (key === "prototype") return fn.prototype;
      if (key === "length") return 0;
      return dummy();
    },
    apply: () => dummy(),
    construct: () => dummy(),
    has: () => true,
  });
}
const quiet = { log() {}, warn() {}, error() {}, info() {} }, context = vm.createContext({ console: quiet, Math, Date });
const cache = new Map();
/** Was jede Datei vom Spiel haben will – nur diese Namen muss die Attrappe herausgeben. */
const wanted = new Map();
function game(name) {
  const list = [...(wanted.get(name) ?? [])];
  return new vm.SyntheticModule(list, function () {
    for (const item of list) this.setExport(item, dummy());
  }, { context, identifier: name });
}
function read(file) {
  if (cache.has(file)) return cache.get(file);
  if (!existsSync(file)) throw new Error(`${relative(root, file)} gibt es nicht`);
  const source = readFileSync(file, "utf8");
  for (const [, names, from] of source.matchAll(/import\s*\{([^}]*)\}\s*from\s*["'](@minecraft\/[^"']+)["']/g)) {
    if (!wanted.has(from)) wanted.set(from, new Set());
    for (const one of names.split(",")) if (one.trim()) wanted.get(from).add(one.trim().split(/\s+as\s+/)[0]);
  }
  const module = new vm.SourceTextModule(source, { context, identifier: relative(root, file), importModuleDynamically: () => dummy() });
  cache.set(file, module);
  for (const [, from] of source.matchAll(/^\s*(?:import\s*|(?:import|export)\b[^"';]*?\bfrom\s*)["'](\.[^"']+)["']/gm)) read(resolve(dirname(file), from));
  return module;
}
try {
  const main = read(join(root, "main.js")), stubs = new Map();
  await main.link((from, by) => {
    if (from.startsWith(".")) return read(resolve(dirname(join(root, by.identifier)), from));
    if (!stubs.has(from)) stubs.set(from, game(from));
    return stubs.get(from);
  });
  await main.evaluate();
  console.log(`${cache.size} Scripts geladen, kein Fehler`);
  process.exit(0);
} catch (error) {
  console.log(`LÄDT NICHT: ${error.name}: ${error.message}\n${String(error.stack).split("\n").filter(line => /\.js:\d/.test(line)).slice(0, 4).join("\n")}`);
  process.exit(1);
}
