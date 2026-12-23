// Jeden Klang und jedes Teilchen, das ein Script spielt, muss es geben: Zu einem falschen Namen schweigt das Spiel. Darum hören die Proben bei jedem Aufruf mit –
// auch bei zusammengesetzten Namen und solchen aus Tabellen, die tools/klangnamen.py beim Bauen nicht sehen kann.
//
// Nebenbei zählen sie, was ein Handy davon zu zeichnen hätte: je Probe die lebhafteste Sekunde (`tally`, im Protokoll „[KAW] LAST …“).
import { Dimension, MolangVariableMap, Player, system } from "@minecraft/server";
import { everyoneIn } from "../../core/everyone.js";
import { PARTICLES, SOUNDS, WEIGHTS } from "../../data/names.js";

const strange = new Set();
function watch(kind, method, known, what, also) {
  const real = kind.prototype[method];
  kind.prototype[method] = function (id, ...rest) {
    if (known.size && !known.has(id) && !strange.has(id)) {
      strange.add(id);
      console.error(`[KAW] ${what} FEHLT: ${id}\n${new Error().stack}`);
    }
    also?.(this, id, rest[0], rest[1]);
    return real.call(this, id, ...rest);
  };
}

// ------------------------------------------------------------------------------------------------------------------ Zählen
/** Was ein Script in die Variablen schreibt: `count` (bei den Bossen `n`) und `life` sagen, wie viele es werden und wie lange sie leben. */
const wishes = new WeakMap();
const setFloat = MolangVariableMap.prototype.setFloat;
MolangVariableMap.prototype.setFloat = function (name, value) {
  if (/^variable\.(count|n|life)$/.test(name)) wishes.set(this, { ...wishes.get(this), [name === "variable.life" ? "life" : "count"]: value });
  return setFloat.call(this, name, value);
};
let second, alive, peak, dying = new Map(), passed = 0;
const fresh = () => ({ at: Math.floor(system.currentTick / 20), calls: 0, born: 0, by: {} });
function reset() {
  second = fresh();
  dying.clear();
  alive = 0;
  passed = system.currentTick;
  peak = { calls: 0, born: 0, alive: 0, by: {}, sum: 0, since: system.currentTick };
}
reset();
function advance() {
  for (const now = system.currentTick; passed < now;) {
    alive -= dying.get(++passed) ?? 0;
    dying.delete(passed);
  }
  if (second.at === Math.floor(system.currentTick / 20)) return;
  if (second.calls > peak.calls) peak.calls = second.calls;
  if (second.born > peak.born) [peak.born, peak.by] = [second.born, second.by];
  second = fresh();
}
/** Sieht das jemand? */
const seen = (where, { x, y, z }) => where instanceof Player || everyoneIn(where.id).some(({ location: l }) => Math.abs(l.x - x) < 64 && Math.abs(l.y - y) < 64 && Math.abs(l.z - z) < 64);
function count(where, id, at, map) {
  if (!seen(where, at)) return;
  advance();
  const [n, each, time, stretch] = WEIGHTS[id] ?? [1, 0, 1, 0], wish = map && wishes.get(map);
  const born = Math.max(1, n + each * (wish?.count ?? 1)), life = Math.max(0.05, time + stretch * (wish?.life ?? 1)), end = system.currentTick + Math.ceil(Math.min(20, life) * 20);
  second.calls++;
  second.born += born;
  second.by[id] = (second.by[id] ?? 0) + born;
  peak.sum += born;
  alive += born;
  dying.set(end, (dying.get(end) ?? 0) + born);
  if (alive > peak.alive) peak.alive = alive;
}
/** Schreibt, was seit dem letzten Mal zu zeichnen war, und beginnt von vorn. */
export function tally(name) {
  advance();
  if (peak.sum > 40) {
    const top = Object.entries(peak.by).sort((a, b) => b[1] - a[1]).slice(0, 4).map(([id, n]) => `${id.replace("kingdomsatwar:", "")} ${Math.round(n)}`), seconds = Math.max(1, (system.currentTick - peak.since) / 20);
    console.warn(`[KAW] LAST ${name}: je Sekunde höchstens ${Math.round(peak.born)} neue Teilchen (${peak.calls} Aufrufe), im Mittel ${Math.round(peak.sum / seconds)}, zugleich höchstens ${Math.round(peak.alive)}; vor allem ${top.join(", ")}`);
  }
  reset();
}

for (const kind of [Dimension, Player]) {
  watch(kind, "playSound", SOUNDS, "KLANG");
  watch(kind, "spawnParticle", PARTICLES, "TEILCHEN", count);
}
for (const method of ["playMusic", "queueMusic"]) watch(Player, method, SOUNDS, "KLANG");
