// Der Rand der Siedlung für den, der einen Bauplan in der Hand hält: eine goldene Linie, die rings um sie auf dem Boden liegt und jede Stufe mitgeht, darüber ein Schleier (in Java
// client/architect/TownEdgeLine). Nur er sieht sie. Den Boden misst sie von ihm aus Stück für Stück: Um eine Stadt herum sind es fünfhundert Säulen, zu viele für einen Augenblick.
import { MolangVariableMap, system, world } from "@minecraft/server";
import { rgb } from "../core/fx.js";
import { t } from "../core/text.js";
import { GOLD as TONE, LABEL, label } from "./ink.js";
import { groundAt, isWet } from "./sites.js";
import { radius } from "./state.js";

/** So weit (Blöcke) sieht er sie, auf dem letzten Stück vergeht sie (in Java 104: So weit ist hier nichts geladen, und der Boden bliebe unbekannt). */
const SEEN = 72, FADE = 22;
/** So nah muss er ihr sein, damit dasteht, wessen Rand es ist. */
const NAMED = 28;
/** Alle so viele Ticks wird sie neu gezeichnet, und so lange lebt sie: ein wenig länger, damit nichts blinkt. */
const EVERY = 20, LIFE = 25;
/** So viele Säulen misst sie höchstens auf einmal, und so lange (Ticks) gilt ein Maß. */
const MEASURES = 40, KNOWN = 300;
/** Ein Stück ist höchstens vier Blöcke lang: Auf dem kleinsten Kreis weicht es keine sieben Hundertstel vom Bogen ab. */
const PIECE = 4, STEP = 0.5;
const GOLD = rgb(TONE), SOFT = 0, SEAMED = 1, LIFT = 0.1;
/** Für Proben: `strip(player, from, to, tile, alpha)` hört mit. */
export const spy = {};

/** Säule -> { y: worauf man dort steht, at: wann gemessen } */
const heights = new Map();
/** Spieler -> { key, points, drawn } */
const views = new Map();
world.afterEvents.playerLeave.subscribe(({ playerId }) => void views.delete(playerId));

/** Der Kreis um das Banner, alle halben Blöcke ein Punkt: durch die Außenkante der letzten Säulen, die noch dazugehören. */
function circle(cx, cz, r) {
  const n = Math.ceil(2 * Math.PI * r / STEP);
  return Array.from({ length: n }, (_, i) => {
    const angle = 2 * Math.PI * i / n, x = cx + Math.cos(angle) * r, z = cz + Math.sin(angle) * r;
    return { x, z, column: `${Math.floor(x)},${Math.floor(z)}` };
  });
}

/** Wie hoch der Boden unter den Punkten liegt, die er sieht (undefined: zu weit weg, nicht geladen oder noch nicht gemessen) – von dem aus, der ihm am nächsten ist (`first`). */
function survey(player, points, first) {
  const { dimension, location: p } = player, n = points.length, now = system.currentTick, found = new Array(n);
  let left = MEASURES;
  const look = i => {
    const q = points[i];
    if (Math.hypot(q.x - p.x, q.z - p.z) > SEEN) return false;
    const key = `${dimension.id} ${q.column}`, known = heights.get(key);
    found[i] = known?.y;
    if ((!known || now - known.at > KNOWN) && left > 0) {
      left--;
      if (heights.size > 4000) heights.clear();
      heights.set(key, { y: (found[i] = surface(dimension, Math.floor(q.x), Math.floor(q.z))), at: now });
    }
    return true;
  };
  look(first);
  // (je weiter von diesem Punkt weg, desto weiter von ihm weg: Ist es zu beiden Seiten zu weit, ist es das überall)
  for (let k = 1; k <= n / 2; k++) if (!look((first + k) % n) & !look((first - k + n) % n)) break;
  return found;
}
const SEA = 62;
/** Worauf die Linie in dieser Säule liegt: auf dem Boden, auf der Schneedecke, auf dem Wasser. */
function surface(dimension, x, z) {
  const ground = groundAt(dimension, x, z);
  if (!ground) return undefined;
  try {
    const at = y => dimension.getBlock({ x, y, z }), above = at(ground.y);
    if (above?.typeId === "minecraft:snow_layer") return ground.y + (above.permutation.getState("height") + 1) / 8;
    if (!ground.water) return ground.y;
    if (ground.y <= SEA && isWet(at(SEA)) && !isWet(at(SEA + 1))) return SEA + 1;
    let y = ground.y + 1;
    while (y < ground.y + 40 && isWet(at(y))) y++;
    return y;
  } catch {
    return ground.y;                                                      // (am Rand des Geladenen gibt es den Block, aber er antwortet nicht)
  }
}

/** Die Linie in Stücken: [{ a, b, y, from }] – von Punkt a nach Punkt b auf der Höhe y; `from`: Auf dieser Höhe kam das Stück davor hier an. */
export function pieces(points, found) {
  const n = points.length, out = [], between = i => {
    const p = points[(i + n) % n], q = points[(i + 1 + n) % n];
    return { x: (p.x + q.x) / 2, z: (p.z + q.z) / 2 };
  };
  for (let i = 0; i < n;) {
    const y = found[i];
    if (y === undefined) {
      i++;
      continue;
    }
    let j = i;
    while (j + 1 < n && found[j + 1] === y && (j + 1 - i) * STEP < PIECE) j++;
    const from = found[(i - 1 + n) % n];
    out.push({ a: between(i - 1), b: between(j), y, from: from === y ? undefined : from });
    i = j + 1;
  }
  return out;
}

/** Ein gemalter Streifen von hier bis hier, der sich zu ihm dreht (das Teilchen der Warnlinien, boss/core/fx.js). */
function strip(player, from, to, tile, wide, alpha) {
  const dir = { x: to.x - from.x, y: to.y - from.y, z: to.z - from.z }, map = new MolangVariableMap();
  spy.strip?.(player, from, to, tile, alpha);
  map.setVector3("variable.dir", dir);
  map.setColorRGB("variable.color", GOLD);
  for (const [name, value] of Object.entries({ tile, n: 1, far: Math.hypot(dir.x, dir.y, dir.z), size: wide, life: LIFE / 20, alpha })) map.setFloat(`variable.${name}`, value);
  try {
    player.spawnParticle("kingdomsatwar:boss_beam", from, map);
  } catch {
    // nicht geladen
  }
}

/** Zeichnet ihm den Rand dieser Siedlung. Alle paar Ticks aufrufen, solange er den Bauplan hält. */
export function showEdge(player, town) {
  const [bx, , bz] = town.banner, cx = bx + 0.5, cz = bz + 0.5, r = radius(town) + 0.5, key = `${town.id} ${bx} ${bz} ${r}`;
  let view = views.get(player.id);
  if (view?.key !== key) views.set(player.id, (view = { key, points: circle(cx, cz, r), drawn: -EVERY }));
  const now = system.currentTick, p = player.location, n = view.points.length, out = Math.hypot(p.x - cx, p.z - cz);
  const first = Math.round((Math.atan2(p.z - cz, p.x - cx) / (2 * Math.PI) + 1) * n) % n, found = survey(player, view.points, first);
  // an der Stelle, die ihm am nächsten ist: wessen Rand es ist
  if (out >= 1 && Math.abs(out - r) <= NAMED && found[first] !== undefined)
    label(player, "edge", { x: cx + (p.x - cx) / out * r, y: found[first] + 2.2, z: cz + (p.z - cz) / out * r }, t("gui.kingdomsatwar.town.edge", town.name), LABEL, 0.45);
  if (now - view.drawn < EVERY) return;
  view.drawn = now;
  for (const { a, b, y, from } of pieces(view.points, found)) {
    // (in Java ist die Linie überall gleich viele Bildpunkte breit: je weiter weg, desto breiter in Blöcken)
    const away = Math.hypot((a.x + b.x) / 2 - p.x, (a.z + b.z) / 2 - p.z), strength = Math.min(1, (SEEN - away) / FADE), wide = Math.max(0.06, Math.min(0.3, away * 0.005));
    if (strength <= 0.05) continue;
    strip(player, { ...a, y: y + LIFT }, { ...b, y: y + LIFT }, SEAMED, wide, strength);
    strip(player, { ...a, y: y + 0.6 }, { ...b, y: y + 0.6 }, SOFT, 0.6, 0.34 * strength);
    if (from !== undefined) strip(player, { ...a, y: Math.min(from, y) + LIFT }, { ...a, y: Math.max(from, y) + LIFT }, SEAMED, wide, strength);
  }
}
