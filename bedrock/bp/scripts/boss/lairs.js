// Die Nester der sechs Drachen und Nyxars Thronhof: Dort schläft der Boss, bis jemand nah genug kommt (fünf Blöcke neben seinem Schlafplatz), warnt
// vorher, und ruht wieder, wenn alle fort sind. Ist er besiegt, bleibt das Nest still. (DragonLairCoreBlockEntity, ShadowThroneCoreBlockEntity in Java)
//
// Woran das Nest zu erkennen ist: am Kernblock unter seiner Mitte. Er meldet sich selbst, sobald er geladen ist (Baustein kingdomsatwar:lair); welcher
// Drache es ist, sagt der Fels ringsum – oder das Verzeichnis der Bauwerke (`place_built`, `place_entered` mit `place.info.element`).
import { world } from "@minecraft/server";
import { ask, on } from "../core/bus.js";
import { gameTime } from "../core/clock.js";
import { everyone } from "../core/everyone.js";
import { block } from "../core/components.js";
import { book } from "../core/store.js";
import { actionbar, t } from "../core/text.js";
import { every } from "../core/time.js";
import { allBosses, fighter, fx, summonBoss } from "./core/index.js";

const REST = 0, AWAKE = 1, BEATEN = 2;
/**
 * Mitte über (und neben) dem Kern, so weit reicht der Schlafplatz (die Drachen wecken fünf Blöcke davor), Höhe darunter und darüber, Warnung ab diesem
 * Abstand und so oft (Ticks), Ruhe nach dem Einschlafen.
 */
const NESTS = {
  fire: { up: 7, sleep: 8 }, ice: { up: 7, sleep: 4.5 }, lightning: { up: 8, sleep: 4 }, nature: { up: 7, sleep: 8.5 }, earth: { up: 12, sleep: 6.5 }, water: { up: 18, sleep: 15, low: -2.5 },
  shadow: { up: 4, ahead: 25, sleep: 19, low: -4, high: 18, warn: 110, again: 900, rest: 1200, text: "citadel.kingdomsatwar.warning" },
};
/** Fels und Boden, an denen man das Nest erkennt. */
const ROCK = { fire: /basalt|magma/, ice: /rime_stone|packed_ice|blue_ice/, lightning: /stormstone/, water: /abyssal_/, nature: /moss|grove|root|leaves|_log|_wood/ };

const lairs = book("kaw:lairs", () => ({}));
const key = (dimension, at) => `${dimension.id}|${at.x},${at.y},${at.z}`;
const spot = lair => ({ x: lair.c[0], y: lair.c[1], z: lair.c[2] });
const warned = new Map();

export const allLairs = () => Object.entries(lairs.data).map(([id, lair]) => ({ id, ...lair, center: spot(lair) }));

/** Trägt ein Nest ein (oder berichtigt, wessen es ist). */
export function lairFound(dimension, core, element, center) {
  const id = key(dimension, core), known = lairs.data[id], nest = NESTS[element];
  if (!nest || (known && known.e === element)) return known;
  const c = center ?? { x: core.x, y: core.y + nest.up, z: core.z + (nest.ahead ?? 0) };
  lairs.data[id] = { e: element, d: dimension.id, c: [c.x, c.y, c.z], phase: known?.phase ?? REST, until: known?.until ?? 0 };
  lairs.touch();
  return lairs.data[id];
}

/** Welcher Drache schläft hier? Zählt den Fels um den Kern und über der Mitte. */
function guess(dimension, { x, y, z }) {
  const votes = {};
  const look = (r, dy) => {
    for (let a = -r; a <= r; a += Math.max(1, r)) {
      for (let b = -r; b <= r; b += Math.max(1, r)) {
        const id = dimension.getBlock({ x: x + a, y: y + dy, z: z + b })?.typeId ?? "";
        for (const element in ROCK) if (ROCK[element].test(id)) votes[element] = (votes[element] ?? 0) + 1;
      }
    }
  };
  for (const dy of [-1, 0, 1]) look(1, dy);
  const near = Object.entries(votes).sort((a, b) => b[1] - a[1])[0];
  if (near && near[1] >= 3) return near[0];
  for (const r of [6, 12]) for (const dy of [4, 6, 8]) look(r, dy);
  return (votes.nature ?? 0) >= 4 ? "nature" : "earth";
}

block("kingdomsatwar:lair", {
  onTick({ block: core }) {
    const { dimension, location } = core;
    if (!lairs.data[key(dimension, location)]) lairFound(dimension, location, core.typeId === "kingdomsatwar:shadow_throne_core" ? "shadow" : guess(dimension, location));
  },
});
for (const name of ["place_built", "place_entered"]) {
  on(name, ({ place }) => {
    const element = place?.info?.element;
    if (element && NESTS[element]) for (const core of place.marks?.("dragon_lair_core") ?? []) lairFound(place.dimension, { x: core.x, y: core.y, z: core.z }, element);
  });
}

/** Lässt den Boss eines Nests erwachen (auch für Proben und Befehle). */
export function awakenLair(id, target) {
  const lair = lairs.data[id];
  if (!lair) return undefined;
  const c = spot(lair), home = { x: c.x + 0.5, y: c.y, z: c.z + 0.5 }, dimension = world.getDimension(lair.d);
  if (!dimension.isChunkLoaded(home)) return undefined;                    // (wer schnell heranfliegt, ist vor dem Land da: gleich noch einmal)
  const boss = summonBoss(`kingdomsatwar:${lair.e}_dragon_boss`, dimension, home, { home, lair: { nest: id, element: lair.e }, yaw: lair.e === "shadow" ? 0 : undefined, target });
  if (!boss) return undefined;
  Object.assign(lair, { phase: AWAKE, missing: 0 });
  lairs.touch();
  return boss;
}
/** Legt ein Nest wieder schlafen – auch ein besiegtes. */
export function resetLair(id) {
  allBosses().find(boss => boss.lair?.nest === id)?.leave();
  Object.assign(lairs.data[id] ?? {}, { phase: REST, until: 0, missing: 0 });
  lairs.touch();
}

every(10, () => {
  const all = Object.entries(lairs.data);
  if (!all.length) return;
  const now = gameTime(), looked = new Set(), here = new Set();
  for (const boss of allBosses()) {
    const id = boss.lair?.nest, own = lairs.data[id];
    if (!own) continue;
    here.add(id);
    // Er lag so lange im Speicher, dass sein Nest schon wieder ruhte: Es ist seines, und kein zweiter erwacht. Ist es besiegt, ist er übrig (so blieb es bis 1.0.9 manchmal zurück)
    if (own.phase === REST) Object.assign(own, { phase: AWAKE, missing: 0 }), lairs.touch();
    else if (own.phase === BEATEN && boss.state !== "dying") boss.leave();
  }
  for (const player of everyone()) {
    if (!fighter(player)) continue;
    const { x, y, z } = player.location;
    for (const [id, lair] of all) {
      if (lair.phase === BEATEN || lair.d !== player.dimension.id) continue;
      const nest = NESTS[lair.e], [cx, cy, cz] = lair.c, d = Math.hypot(x - cx - 0.5, z - cz - 0.5), up = y - cy;
      if (d > (nest.warn ?? 64) || up < -40 || up > 80) continue;
      if (lair.phase === AWAKE) {
        // verschwunden, ohne besiegt zu sein (etwa per Befehl): nach einer halben Minute ruht das Nest wieder – gleich, wie viele danebenstehen
        if (looked.has(id)) continue;
        looked.add(id);
        lair.missing = here.has(id) ? 0 : (lair.missing ?? 0) + 1;
        if (lair.missing > 60) Object.assign(lair, { phase: REST, until: now + 200, missing: 0 }), lairs.touch();
        continue;
      }
      if (now < lair.until) continue;
      if (d <= nest.sleep + 5 && up > (nest.low ?? -5) && up < (nest.high ?? 10)) {
        // der Reihe nach: Die Geschichte sagt ihm, was er vorher tun muss
        if (ask("may_fight", { player, id: `kingdomsatwar:${lair.e}_dragon_boss` }, true)) awakenLair(id, player);
        continue;
      }
      const last = warned.get(`${player.id}|${id}`) ?? -1e9;
      if (now - last < (nest.again ?? 600)) continue;
      warned.set(`${player.id}|${id}`, now);
      actionbar(player, fx.chatColor(fx.COLORS[lair.e]), t(nest.text ?? `lair.kingdomsatwar.${lair.e}.warning`));
      if (lair.e === "shadow") fx.sound(player.dimension, "WARDEN_HEARTBEAT", player.location, 1, 0.5);
    }
  }
}, "Nester");

on("boss_defeated", ({ lair }) => {
  const own = lairs.data[lair?.nest];
  if (!own) return;
  own.phase = BEATEN;
  lairs.touch();
});
on("boss_asleep", ({ lair }) => {
  const own = lairs.data[lair?.nest];
  if (!own || own.phase === BEATEN) return;
  Object.assign(own, { phase: REST, until: gameTime() + (NESTS[own.e].rest ?? 600) });
  lairs.touch();
});
