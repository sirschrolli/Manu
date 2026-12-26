// Prüft, ob alle Scripts eines gebauten Pakets zueinander passen: Jeder Name, den eine Datei einführt, muss es in der anderen geben. Sonst lädt das Spiel
// KEIN einziges Script („Could not find export …“). Aufruf: node --experimental-vm-modules --no-warnings link.mjs ORDNER/bp/scripts
import { readdirSync, readFileSync, existsSync } from "node:fs";
import { dirname, join, relative, resolve } from "node:path";
import vm from "node:vm";

const root = resolve(process.argv[2]), wrong = [];
const files = readdirSync(root, { recursive: true }).filter(f => f.endsWith(".js")).map(f => join(root, f));
const IMPORT = /^\s*(?:import|export)\s*(?:(\*\s*as\s+\w+|\*)|(?:\w+\s*,\s*)?\{([^}]*)\}|(\w+))\s*from\s*["']([^"']+)["']/gm;

/** Was eine Datei einführt: Ziel → Namen. */
function wants(source) {
  const map = new Map();
  for (const [, , names, single, from] of source.matchAll(IMPORT)) {
    const list = map.get(from) ?? map.set(from, new Set()).get(from);
    for (const name of (names ?? "").split(",")) if (name.trim()) list.add(name.trim().split(/\s+as\s+/)[0]);
    if (single) list.add("default");
  }
  return map;
}

const known = new Map();                       // Datei → Namen, die sie herausgibt
async function gives(file) {
  if (known.has(file)) return known.get(file);
  const source = readFileSync(file, "utf8"), needs = wants(source), names = new Set();
  known.set(file, names);
  try {
    const module = new vm.SourceTextModule(source, { identifier: file });
    await module.link(from => {
      const stub = [...(needs.get(from) ?? [])];
      return new vm.SyntheticModule(stub, () => {});
    });
    for (const name of Reflect.ownKeys(module.namespace)) if (typeof name === "string") names.add(name);
    for (const [, from] of source.matchAll(/^\s*export\s*\*\s*from\s*["']([^"']+)["']/gm)) for (const name of await gives(resolve(dirname(file), from))) names.add(name);
  } catch (error) {
    wrong.push(`${relative(root, file)}: ${error.message}`);
  }
  return names;
}

for (const file of files) {
  await gives(file);
  for (const [from, names] of wants(readFileSync(file, "utf8"))) {
    if (!from.startsWith(".")) continue;
    const target = resolve(dirname(file), from);
    if (!existsSync(target)) {
      wrong.push(`${relative(root, file)}: ${from} gibt es nicht`);
      continue;
    }
    const there = await gives(target);
    for (const name of names) if (!there.has(name)) wrong.push(`${relative(root, file)}: „${name}“ gibt es in ${relative(root, target)} nicht`);
  }
}
for (const line of wrong) console.log(line);
console.log(`${files.length} Scripts, ${wrong.length} Fehler`);
process.exit(wrong.length ? 1 : 0);
