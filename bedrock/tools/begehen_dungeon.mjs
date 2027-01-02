// Baut Dungeons ohne das Spiel: Die Baumeister des Pakets (scripts/dungeon) rechnen Raum für Raum, gesetzt wird in ein Feld im Speicher. begehen.py geht darin herum.
//
//     node begehen_dungeon.mjs PAKET/bp/scripts ZIEL [--samen 1] [--ebenen 9]        je Bauform ein Dungeon, alle Arten der Reihe nach
//
// Je Dungeon entsteht ZIEL/<Art>_<Bauform>.json (Kasten, Zustände in den Worten von Java und Bedrock, Räume, Truhen, Eingänge) und .bin (Nummern der Zustände, x, darin y, darin z).
// `parts`: Java-Zustand -> Nummer seiner Kachel dungeon/teil. vergleiche_java.py hält die Zustände und Kacheln gegeneinander.
import { mkdirSync, readFileSync, readdirSync, writeFileSync } from "node:fs";
import { register } from "node:module";
import { join, resolve } from "node:path";
import { pathToFileURL } from "node:url";

const root = resolve(process.argv[2]), out = resolve(process.argv[3]), option = (name, usual) => {
  const at = process.argv.indexOf(`--${name}`);
  return at < 0 ? usual : Number(process.argv[at + 1]);
};
mkdirSync(out, { recursive: true });

// Eine Attrappe des Spiels, die alles sein kann; herausgeben muss sie nur die Namen, die jemand haben will
const wanted = {};
for (const file of readdirSync(root, { recursive: true }).filter(f => f.endsWith(".js") && !f.startsWith("tests"))) {
  for (const [, names, from] of readFileSync(join(root, file), "utf8").matchAll(/import\s*\{([^}]*)\}\s*from\s*["'](@minecraft\/[^"']+)["']/g)) {
    for (const name of names.split(",").map(n => n.trim().split(/\s+as\s+/)[0]).filter(Boolean)) (wanted[from] ??= new Set()).add(name);
  }
}
const dummy = `function dummy() { return new Proxy(function () {}, { get(t, key) { return key === Symbol.toPrimitive ? () => 1 : key === Symbol.iterator ? function* () {} : key === "then" ? undefined
  : key === "prototype" ? t.prototype : key === "length" ? 0 : dummy(); }, apply: () => dummy(), construct: () => dummy(), has: () => true }); }\n`;
const sources = Object.fromEntries(Object.entries(wanted).map(([from, names]) => [from, dummy + [...names].map(n => `export const ${n} = dummy();`).join("\n")]));
register(`data:text/javascript,${encodeURIComponent(`
  const sources = ${JSON.stringify(sources)};
  export async function resolve(name, context, next) { return name in sources ? { url: "kaw:" + name, shortCircuit: true } : next(name, context); }
  export async function load(url, context, next) { return url.startsWith("kaw:") ? { format: "module", source: sources[url.slice(4)], shortCircuit: true } : next(url, { ...context, format: url.endsWith(".js") ? "module" : context.format }); }
`)}`);
console.warn = () => {};

const load = name => import(pathToFileURL(join(root, "dungeon", name)).href);
const { Ground } = await load("ground.js"), { master, raise, roomsInOrder } = await load("floors.js"), { planOf } = await load("plans.js"), { THEMES } = await load("theme.js");
const { DungeonBuilder } = await load("generated/rooms.js"), { DungeonRealm, DungeonShape, DungeonPlan_Kind: Kind } = await load("generated/plan.js");
const { STATES, translate } = await load("state.js"), { B } = await load("generated/blocks.js");

/** Die Welt unter dem Dungeon, im Speicher */
class Field extends Ground {
  cells = new Map();
  constructor() {
    super({});
  }
  static key = (x, y, z) => ((x + 40000) * 256 + y) * 80000 + z + 40000;
  read(x, y, z) {
    const number = this.cells.get(Field.key(x, y, z));
    return number ? STATES[number] : B.air.base;
  }
  *roof() {}
  *write(site) {
    for (const [y, layer] of site.layers) for (let i = 0; i < layer.length; i++) if (layer[i]) this.cells.set(Field.key(Math.floor(i / site.deep) + site.x0, y, (i % site.deep) + site.z0), layer[i]);
  }
}

const words = states => Object.entries(states).map(([k, v]) => `${k}=${v}`).join(","), named = (name, states) => (words(states) ? `${name}[${words(states)}]` : name);
const shapes = DungeonShape.values?.() ?? Object.values(DungeonShape).filter(s => s instanceof DungeonShape), index = 40, count = option("samen", 1), deepest = option("ebenen", 9);
let made = 0;
for (const [n, shape] of shapes.entries()) for (let k = 0; k < count; k++) {
  let seed = 9000 + n * 1000 + k * 137;
  while (planOf(seed).shape !== shape) seed++;
  const theme = THEMES[(n + k * 5) % THEMES.length], plan = planOf(seed), ground = new Field(), corner = DungeonRealm.corner(index), rooms = [], chests = [], entrances = [];
  const arrival = DungeonBuilder.arrival(index, plan);
  entrances.push([arrival.x, arrival.y, arrival.z]);
  for (let floor = 0; floor < Math.min(plan.floors, deepest); floor++) {
    const d = master(ground, { theme, index, seed }, floor);
    for (const room of roomsInOrder(d)) {
      const steps = raise(ground, d, room);
      let step = steps.next();
      while (!step.done) step = steps.next();
      for (const { at, loot } of step.value.chests) chests.push([at.x, at.y, at.z, String(loot)]);
      const y0 = DungeonBuilder.y0(room), kind = Object.keys(Kind).find(name => Kind[name] === room.kind) ?? String(room.kind);
      rooms.push([kind, String(room.form?.id?.() ?? room.form), floor, corner.x + DungeonBuilder.x0(room), y0, corner.z + DungeonBuilder.z0(room), corner.x + DungeonBuilder.x1(room), y0 + DungeonBuilder.height(room),
        corner.z + DungeonBuilder.z1(room), Boolean(room.form?.upper), room.variant, room.furnish]);
    }
  }
  const box = [Infinity, Infinity, Infinity, -Infinity, -Infinity, -Infinity], used = new Map();
  for (const key of ground.cells.keys()) {
    const z = key % 80000 - 40000, rest = Math.floor(key / 80000), y = rest % 256, x = Math.floor(rest / 256) - 40000;
    [x, y, z].forEach((v, i) => ((box[i] = Math.min(box[i], v)), (box[i + 3] = Math.max(box[i + 3], v))));
  }
  const [sx, sy, sz] = [0, 1, 2].map(i => box[i + 3] - box[i] + 1), field = new Uint16Array(sx * sy * sz);
  for (const [key, number] of ground.cells) {
    const z = key % 80000 - 40000, rest = Math.floor(key / 80000), y = rest % 256, x = Math.floor(rest / 256) - 40000;
    if (!used.has(number)) used.set(number, used.size + 1);
    field[((x - box[0]) * sy + y - box[1]) * sz + z - box[2]] = used.get(number);
  }
  const parts = {}, states = [...used.keys()].map(number => {
    const state = STATES[number], known = translate(state);
    if (known.entity !== undefined) parts[state] = known.entity;
    return [String(state), named(known.name, { ...known.states, ...(state.water && !state.block.wet ? { waterlogged: true } : {}) })];
  });
  const word = thing => String(typeof thing.id === "function" ? thing.id() : thing.id ?? thing), name = `${word(theme)}_${word(shape)}${count > 1 ? `_${k}` : ""}`.toLowerCase().replaceAll(/[^a-z0-9_]/g, "_");
  writeFileSync(join(out, `${name}.json`), JSON.stringify({ name, seed, floors: plan.floors, box, states, parts, rooms, chests, entrances }));
  writeFileSync(join(out, `${name}.bin`), field);
  console.log(`${name}: Samen ${seed}, ${plan.floors} Ebenen, ${rooms.length} Räume, ${chests.length} Truhen, ${sx} × ${sy} × ${sz}`);
  made++;
}
console.log(`${made} Dungeons`);
process.exit(0);
