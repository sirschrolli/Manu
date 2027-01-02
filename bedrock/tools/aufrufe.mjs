// Passen die Aufrufe zu den Funktionen? Nennt jede Stelle, die einer eigenen Funktion eine Angabe mitgibt, die diese gar nicht liest (`{ colour: … }` statt
// `{ color: … }`), oder mehr Werte, als sie nimmt. So etwas meldet weder das Spiel noch eine Probe: Die Angabe fehlt einfach.
//
//   node --expose-internals tools/aufrufe.mjs ZIEL/bp/scripts          (den Zerleger acorn bringt Node mit; check.py ruft das hier auf)
//
// Gelesen wird nur, was sich ohne Raten sagen lässt: benannte Funktionen, über Einfuhren hinweg, deren Parameter zerlegt ist und keinen Rest hat.
import { createRequire } from "node:module";
import fs from "node:fs";
import path from "node:path";

const require = createRequire(import.meta.url);
const acorn = require("internal/deps/acorn/acorn/dist/acorn"), walk = require("internal/deps/acorn/acorn-walk/dist/walk");
const root = path.resolve(process.argv[2]), mods = new Map(), lines = [];
const isFunction = node => /Function/.test(node?.type ?? "");

/** Schlüssel, die ein zerlegter Parameter kennt; nichts, wenn er nicht zerlegt ist oder den Rest einsammelt. */
function keysOf(param) {
  const pattern = param.type === "AssignmentPattern" ? param.left : param;
  if (pattern.type !== "ObjectPattern" || pattern.properties.some(p => p.type === "RestElement")) return undefined;
  return new Set(pattern.properties.map(p => p.key.name ?? p.key.value));
}
function describe(fn) {
  let open = fn.params.some(p => p.type === "RestElement");
  walk.simple(fn.body, { Identifier: node => void (open ||= node.name === "arguments") });
  return { keys: fn.params.map(keysOf), most: open ? Infinity : fn.params.length };
}
function* names(pattern) {
  if (!pattern) return;
  if (pattern.type === "Identifier") yield pattern.name;
  else if (pattern.type === "AssignmentPattern") yield* names(pattern.left);
  else if (pattern.type === "RestElement") yield* names(pattern.argument);
  else if (pattern.type === "ArrayPattern") for (const p of pattern.elements) yield* names(p);
  else if (pattern.type === "ObjectPattern") for (const p of pattern.properties) yield* names(p.type === "RestElement" ? p : p.value);
}

function read(file) {
  const ast = acorn.parse(fs.readFileSync(file, "utf8"), { ecmaVersion: "latest", sourceType: "module", locations: true });
  const m = { ast, own: new Map(), out: new Map(), imports: new Map(), stars: [], changed: new Set() };
  for (const node of ast.body) {
    const exported = node.type === "ExportNamedDeclaration", d = exported && node.declaration ? node.declaration : node;
    if (d.type === "FunctionDeclaration") {
      m.own.set(d.id.name, describe(d));
      if (exported) m.out.set(d.id.name, { local: d.id.name });
    } else if (d.type === "VariableDeclaration") {
      for (const v of d.declarations) if (v.id.type === "Identifier") {
        if (d.kind === "const" && isFunction(v.init)) m.own.set(v.id.name, describe(v.init));      // (mit `let` ist es ein Platzhalter, den jemand austauscht)
        if (exported) m.out.set(v.id.name, { local: v.id.name });
      }
    } else if (node.type === "ImportDeclaration") {
      for (const s of node.specifiers) m.imports.set(s.local.name, { from: node.source.value, name: s.type === "ImportNamespaceSpecifier" ? "*" : s.imported?.name ?? "default" });
    } else if (node.type === "ExportAllDeclaration" && !node.exported) m.stars.push(node.source.value);
    if (exported) for (const s of node.specifiers) m.out.set(s.exported.name, node.source ? { from: node.source.value, name: s.local.name } : { local: s.local.name });
  }
  mods.set(file, m);
}
(function list(folder) {
  for (const entry of fs.readdirSync(folder, { withFileTypes: true })) {
    const file = path.join(folder, entry.name);
    if (entry.isDirectory()) entry.name !== "data" && entry.name !== "generated" && list(file);
    else if (file.endsWith(".js")) read(file);
  }
})(root);

const target = (file, spec) => (spec.startsWith(".") ? path.resolve(path.dirname(file), spec) : undefined);
function find(file, name, depth = 0) {
  const m = mods.get(file), out = m?.out.get(name);
  if (!m || depth > 8) return undefined;
  if (!out) {
    for (const star of m.stars) {
      const found = find(target(file, star), name, depth + 1);
      if (found) return found;
    }
    return undefined;
  }
  return out.from ? find(target(file, out.from), out.name, depth + 1) : local(file, out.local, depth + 1);
}
function local(file, name, depth = 0) {
  const m = mods.get(file), way = m?.imports.get(name);
  if (m?.own.has(name)) return { ...m.own.get(name), file };
  return way && way.name !== "*" ? find(target(file, way.from), way.name, depth + 1) : undefined;
}

for (const [file, m] of mods) {
  const where = path.relative(root, file);
  // Namen, die innen noch einmal vergeben sind (Parameter, Vereinbarungen in Funktionen): je Funktion, damit ein Aufruf nicht der falschen zugeordnet wird
  const inner = new Map();
  walk.ancestor(m.ast, {
    Function: node => inner.set(node, new Set([...inner.get(node) ?? [], ...node.params.flatMap(p => [...names(p)])])),
    VariableDeclarator(node, _, up) {
      const fn = up.findLast(isFunction);
      if (fn) inner.set(fn, new Set([...inner.get(fn) ?? [], ...names(node.id)]));
    },
  });
  walk.ancestor(m.ast, {
    CallExpression(node, _, up) {
      const { callee } = node;
      let name, fn;
      if (callee.type === "Identifier") {
        ({ name } = callee);
        if (!m.own.has(name) && !m.imports.has(name) || up.some(a => inner.get(a)?.has(name))) return;
        fn = local(file, name);
      } else if (callee.type === "MemberExpression" && !callee.computed && callee.object.type === "Identifier") {
        const way = m.imports.get(callee.object.name);
        if (way?.name !== "*" || up.some(a => inner.get(a)?.has(callee.object.name))) return;
        name = `${callee.object.name}.${callee.property.name}`;
        fn = find(target(file, way.from), callee.property.name);
      }
      if (!fn) return;
      const spread = node.arguments.findIndex(a => a.type === "SpreadElement"), here = `${where}:${node.loc.start.line}: ${name}`;
      if (spread < 0 && node.arguments.length > fn.most) lines.push(`${here} nimmt ${fn.most} Werte und bekommt ${node.arguments.length}`);
      node.arguments.forEach((given, i) => {
        const keys = (spread < 0 || i < spread) && given.type === "ObjectExpression" && fn.keys[i];
        if (!keys) return;
        for (const p of given.properties) {
          const key = p.type === "Property" && !p.computed && (p.key.name ?? p.key.value);
          if (key && !keys.has(key)) lines.push(`${here} liest die Angabe „${key}“ nicht (nur ${[...keys].join(", ")})`);
        }
      });
    },
  });
}
for (const line of lines.sort()) console.log(line);
