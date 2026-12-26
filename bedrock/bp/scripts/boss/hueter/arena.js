// Das Siegel der Arena der Prüfungen: Ringsum stehen sechs Käfige. Wer einem nahe kommt, weckt, was darin sitzt; ist es bezwungen, fließt ein Licht zum
// Siegel. Sind alle bezwungen, steigt Ventor aus dem Sand, sobald jemand hineintritt. Nach seinem Fall ruhen die Käfige eine halbe Stunde, dann kann man ihn
// noch einmal fordern. (Bedrocks Prüfungskäfige lassen sich beim Bauen nicht füllen – was herauskommt, bestimmt darum das Siegel, mit den Gruppen und Zahlen
// der Prüfungskammern: ArenaSealBlockEntity und TrialArena in Java.)
import { BlockVolume, Difficulty, GameMode, world } from "@minecraft/server";
import { gameTime } from "../../core/clock.js";
import { block } from "../../core/components.js";
import { everyone } from "../../core/everyone.js";
import { on } from "../../core/bus.js";
import { book } from "../../core/store.js";
import { actionbar, t } from "../../core/text.js";
import { dist, flat } from "../../core/vec.js";
import { allBosses, clear, fighter, fx, groundY, summonBoss } from "../core/index.js";
import { hang } from "../welten/common.js";
import { rand } from "./tools.js";

const CAGE = "minecraft:trial_spawner", WIND = 0x62dbe8, BRONZE = 0xd7b25e, STATE = "kaw:phase";
const NEAR = 14, REST = 36000, FAR = 18, MOST = 8, SAND = 13.5;
/** Was in den Käfigen sitzt (je Käfig eine Gruppe, reihum wie in Java): wie viele insgesamt, wie viele zugleich – je Mitstreiter mehr. */
const GROUPS = [
  { kinds: ["minecraft:zombie", "minecraft:husk", "minecraft:spider"], total: 6, plus: 2, crowd: 3 },
  { kinds: ["minecraft:zombie", "minecraft:cave_spider", "minecraft:silverfish", "minecraft:slime"], total: 6, plus: 2, crowd: 3, small: true },
  { kinds: ["minecraft:skeleton", "minecraft:stray", "minecraft:bogged"], total: 6, plus: 2, crowd: 3 },
];
const ORDER = [0, 1, 2, 0, 2, 1], BREEZE = { kinds: ["minecraft:breeze"], total: 2, plus: 1, crowd: 1 };

/** Je Siegel: { cages: [[x, y, z] …], won: [Zeit, ab der er wieder erwacht, oder 0], heart: [x, y, z] } – `won` negativ: bezwungen für diese Runde. */
const arenas = book("kaw:arenen", () => ({}));
/** Laufende Kämpfe an den Käfigen (nur im Gedächtnis): Käfig -> { left, crowd, next, mobs: Set } */
const running = new Map(), missing = new Map();
const keyOf = core => `${core.dimension.id}|${core.location.x},${core.location.y},${core.location.z}`;
const phaseOf = core => core.permutation.getState(STATE);
const setPhase = (core, phase) => void (phaseOf(core) !== phase && core.setPermutation(core.permutation.withState(STATE, phase)));
const middle = ([x, y, z]) => ({ x: x + 0.5, y: y + 0.5, z: z + 0.5 });
const bossAt = id => allBosses().find(b => b.lair === id);

/** Die Käfige ringsum, nach dem Winkel geordnet; der auf dem Siegel selbst zählt nicht mit. */
function scan(core) {
  const { x, y, z } = core.location, found = [];
  let heart;
  for (const at of core.dimension.getBlocks(new BlockVolume({ x: x - FAR, y: y - 3, z: z - FAR }, { x: x + FAR, y: y + 1, z: z + FAR }), { includeTypes: [CAGE] }, true).getBlockLocationIterator()) {
    if (at.x === x && at.y === y + 1 && at.z === z) heart = [at.x, at.y, at.z];
    else found.push([at.x, at.y, at.z]);
  }
  found.sort((a, b) => Math.atan2(a[2] - z, a[0] - x) - Math.atan2(b[2] - z, b[0] - x));
  const cages = found.slice(0, MOST);
  return { cages, won: cages.map(() => 0), heart, rest: 0 };
}
function show(dimension, [x, y, z], state) {
  const at = dimension.getBlock({ x, y, z });
  if (at?.typeId === CAGE && at.permutation.getState("trial_spawner_state") !== state) at.setPermutation(at.permutation.withState("trial_spawner_state", state));
}

/** Eine Stelle neben dem Käfig, an der jemand stehen kann. */
function spot(dimension, cage) {
  const c = middle(cage);
  for (let i = 0; i < 12; i++) {
    const a = rand(0, Math.PI * 2), r = rand(1.4, 4), p = { x: c.x + Math.cos(a) * r, y: c.y, z: c.z + Math.sin(a) * r }, y = groundY(dimension, p, 1.5, 4);
    if (y !== undefined && clear(dimension, { ...p, y: y + 0.2 }, { ...p, y: y + 1.9 }) && clear(dimension, { ...p, y: y + 1 }, { x: c.x + Math.cos(a) * 0.8, y: c.y + 0.4, z: c.z + Math.sin(a) * 0.8 })) return { ...p, y };
  }
  return undefined;
}
/** Jeder Mitstreiter bekommt etwas aus dem Käfig geworfen: einen Schlüssel oder eine Stärkung. */
function reward(dimension, cage, guests) {
  const { x, y, z } = middle(cage);
  for (let i = 0; i < Math.max(1, guests); i++) {
    try {
      dimension.runCommand(`loot spawn ${x} ${y + 0.8} ${z} loot "spawners/trial_chamber/${Math.random() < 0.5 ? "key" : "consumables"}"`);
    } catch {
      // Die Tabelle gibt es in dieser Fassung nicht: Dann bleibt es beim Licht
    }
  }
}

/** Ein Käfig: erwacht, wenn jemand nah ist, schickt nach und nach alle heraus; `true`, sobald er bezwungen ist. */
function cage(core, at, group, guests) {
  const { dimension } = core, id = `${keyOf(core)}|${at}`, c = middle(at), now = gameTime();
  const near = guests.filter(p => dist(p.location, c) < NEAR);
  let fight = running.get(id);
  if (!fight) {
    if (!near.length) return void show(dimension, at, 1);
    fight = { left: group.total + group.plus * (near.length - 1), crowd: group.crowd + near.length - 1, next: now + 30, mobs: new Set(), guests: new Set(), kind: group.kinds[Math.abs(at[0] * 7 + at[2] * 13) % group.kinds.length] };
    running.set(id, fight);
    show(dimension, at, 2);
    fx.sound(dimension, "block.trial_spawner.detect_player", c, 1.4, 1);
    fx.burst(dimension, "flame", c, { n: 30, radius: 0.7, speed: 2 });
  }
  for (const p of near) fight.guests.add(p.id);
  for (const mob of fight.mobs) if (!mob.isValid) fight.mobs.delete(mob);
  if (!guests.some(p => dist(p.location, c) < 40)) {                     // niemand mehr da: Es war nichts
    for (const mob of fight.mobs) mob.remove();
    running.delete(id);
    return undefined;
  }
  if (fight.left > 0 && fight.mobs.size < fight.crowd && now >= fight.next) {
    const p = spot(dimension, at);
    if (p) {
      try {
        const mob = dimension.spawnEntity(fight.kind, p);
        if (group.small && fight.kind === "minecraft:zombie") mob.triggerEvent("minecraft:as_baby");
        fight.mobs.add(mob);
        fight.left--;
        fx.burst(dimension, "flame", { ...p, y: p.y + 0.8 }, { n: 20, radius: 0.5, speed: 2 });
        fx.sound(dimension, "block.trial_spawner.spawn_mob", p, 1.2, 1);
      } catch {
        // gerade nicht geladen
      }
    }
    fight.next = now + 30;
  }
  if (fight.left > 0 || fight.mobs.size) return undefined;
  running.delete(id);
  show(dimension, at, 5);
  reward(dimension, at, fight.guests.size);
  return true;
}

const announce = (core, color, text) => everyone().filter(p => p.dimension.id === core.dimension.id && dist(p.location, core.location) < 40).forEach(p => actionbar(p, color, text));
const progress = arena => t("block.kingdomsatwar.arena_seal.progress", arena.won.filter(w => w < 0).length, arena.cages.length);
/** Was es zu sagen gibt, wenn man das Siegel berührt. */
function tell(core, player) {
  const arena = arenas.data[keyOf(core)], phase = phaseOf(core);
  if (phase === "awake") actionbar(player, fx.chatColor(WIND), t("block.kingdomsatwar.arena_seal.awake"));
  else if (phase === "ready") actionbar(player, fx.chatColor(WIND), t("block.kingdomsatwar.arena_seal.ready"));
  else if (phase === "conquered" && !arena?.won.some(w => w < 0)) actionbar(player, "§7", t("block.kingdomsatwar.arena_seal.conquered"));
  else if (arena) actionbar(player, fx.chatColor(BRONZE), progress(arena));
}

/** Über dem Spawner der Böen schwebt je Käfig ein kupfernes Windsiegel, ihm zugewandt: matt, bis er bezwungen ist; sind es alle, kreisen sie. */
function hover({ dimension, location: { x, y, z } }, arena, ready) {
  const at = { x: x + 0.5, y: y + 2.85, z: z + 0.5 };
  arena.cages.forEach(([cx, , cz], i) => hang(dimension, "wind_seal", at, { a: Math.atan2(cz - z, cx - x) * 180 / Math.PI, i, lit: ready || arena.won[i] < 0 ? 1 : 0, ready: ready ? 1 : 0 }));
}

/** Zweimal in der Sekunde. */
export function watchArena(core) {
  const id = keyOf(core), { dimension, location: l } = core, seal = { x: l.x + 0.5, y: l.y + 1, z: l.z + 0.5 };
  const here = everyone().filter(p => p.isValid && p.dimension.id === dimension.id && dist(p.location, seal) < 48), guests = here.filter(fighter);
  if (!here.some(p => p.getGameMode() !== GameMode.Spectator)) return;
  let arena = arenas.data[id];
  if (!arena?.cages.length) {
    // erst, wenn die ganze Arena geladen ist – sonst fehlten Käfige (nicht nur die Ecken: Dazwischen liegen noch Chunks, und mancher Käfig steht dort)
    const steps = [-FAR, -FAR / 3, FAR / 3, FAR];
    if (!steps.every(a => steps.every(b => dimension.getBlock({ x: l.x + a, y: l.y, z: l.z + b })))) return;
    arena = arenas.data[id] = scan(core);
    arenas.touch();
    if (!arena.cages.length) return;
  }
  const phase = phaseOf(core), now = gameTime();
  if (phase !== "awake") hover(core, arena, phase === "ready");
  if (world.getDifficulty() === Difficulty.Peaceful) return;
  if (phase === "awake") {
    if (bossAt(id)) return void missing.delete(id);
    const times = (missing.get(id) ?? 0) + 1;
    missing.set(id, times);
    if (times >= 6) missing.delete(id), setPhase(core, "ready");
    return;
  }
  if (phase === "ready") {
    if (guests.some(p => flat(p.location, seal) < SAND && p.location.y > seal.y - 5 && p.location.y < seal.y + 7)) rise(core);
    return;
  }
  arena.cages.forEach((at, i) => {
    if (arena.won[i] < 0) return;
    if (arena.won[i] > now) return void show(dimension, at, 5);
    if (!cage(core, at, GROUPS[ORDER[i % ORDER.length]], guests)) return;
    arena.won[i] = -1;
    arenas.touch();
    const from = middle(at), to = { ...seal, y: seal.y + 0.8 };
    fx.line(dimension, "glow", from, to, { n: 60, color: WIND, size: 0.24, ticks: 30, spread: 0.1 });
    fx.burst(dimension, "star", to, { n: 20, radius: 0.4, speed: 3, color: WIND });
    fx.sound(dimension, "kingdomsatwar:block.arena_seal.cage", seal, 2.5, 0.9 + arena.won.filter(w => w < 0).length * 0.05);
    announce(core, fx.chatColor(BRONZE), progress(arena));
  });
  // der Käfig in der Mitte gehört nicht zur Prüfung, aber leer ist er nicht
  if (arena.heart && !(arena.rest > now) && cage(core, arena.heart, BREEZE, guests)) {
    arena.rest = now + REST;
    arenas.touch();
  }
  if (!arena.won.every(w => w < 0)) return;
  setPhase(core, "ready");
  fx.sound(dimension, "kingdomsatwar:block.arena_seal.ready", seal, 4, 1);
  fx.helix(dimension, "cloud", seal, { height: 6, r0: 0.6, r1: 3, n: 60, ticks: 26 });
  announce(core, fx.chatColor(WIND), t("block.kingdomsatwar.arena_seal.ready"));
}
/** Ventor steigt aus dem Siegel. */
function rise(core) {
  const { x, y, z } = core.location, p = { x: x + 0.5, y: y + 1, z: z + 0.5 }, at = { ...p, y: groundY(core.dimension, { ...p, y: y + 2.6 }, 0.5, 4) ?? y + 2 };
  const near = everyone().filter(e => fighter(e) && e.dimension.id === core.dimension.id).sort((a, b) => dist(a.location, at) - dist(b.location, at))[0];
  const yaw = near ? Math.atan2(at.x - near.location.x, near.location.z - at.z) * 180 / Math.PI : 180;
  if (summonBoss("kingdomsatwar:ventor", core.dimension, at, { home: at, yaw, lair: keyOf(core), awaken: true, target: near })) setPhase(core, "awake");
}

block("kingdomsatwar:arena", {
  onTick: ({ block: core }) => watchArena(core),
  onPlayerInteract: ({ block: core, player }) => player && tell(core, player),
});

on("boss_defeated", ({ lair, id }) => {
  if (id !== "kingdomsatwar:ventor" || typeof lair !== "string" || !arenas.data[lair]) return;
  const arena = arenas.data[lair], [dimension, spotText] = lair.split("|"), [x, y, z] = spotText.split(",").map(Number);
  arena.won = arena.cages.map(() => gameTime() + REST);
  arenas.touch();
  try {
    const core = world.getDimension(dimension).getBlock({ x, y, z });
    if (core?.typeId === "kingdomsatwar:arena_seal") setPhase(core, "conquered");
  } catch {
    // nicht geladen: Beim nächsten Blick steht es auf „wach“ ohne Ventor und wird wieder bereit
  }
});
