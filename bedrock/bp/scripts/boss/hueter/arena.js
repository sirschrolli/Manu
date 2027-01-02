// Das Siegel der Arena der Prüfungen: Ringsum stehen sechs Käfige, in jedem ein Prüfungsspawner. Das Siegel sieht ihnen nur zu: Rückt einer seine
// Belohnung heraus, ist er bezwungen, und ein Licht fließt zum Siegel. Sind es alle, steigt Ventor aus dem Sand, sobald jemand hineintritt. Nach seinem Fall
// zählt ein Käfig erst wieder, wenn seine Prüfung neu begonnen hat (er ruht eine halbe Stunde) und noch einmal bezwungen ist. (ArenaSealBlockEntity in Java;
// wer in den Käfigen sitzt, steht wie dort in den Blockdaten der Vorlage. Von hier aus rührt ihre Zustände niemand an: Ein Spawner, den man von Hand auf
// „kämpft“ stellt, hält sich für fertig und zahlt ohne Kampf aus.)
import { BlockVolume, Difficulty, GameMode, world } from "@minecraft/server";
import { block } from "../../core/components.js";
import { everyone } from "../../core/everyone.js";
import { on } from "../../core/bus.js";
import { book } from "../../core/store.js";
import { actionbar, t } from "../../core/text.js";
import { dist, flat } from "../../core/vec.js";
import { allBosses, fighter, fx, groundY, summonBoss } from "../core/index.js";
import { hang } from "../welten/common.js";

const CAGE = "minecraft:trial_spawner", WIND = 0x62dbe8, BRONZE = 0xd7b25e, STATE = "kaw:phase";
const FAR = 18, MOST = 8, SAND = 13.5;
/** `trial_spawner_state`: Er hält die Belohnung bereit, wirft sie aus, ruht. */
const HOLDS = 3, PAYS = 4, RESTS = 5;

/**
 * Je Siegel: { cages: [[x, y, z] …], won: […], fought } – `won` je Käfig: 0 offen, −1 bezwungen, mehr als 0: sein Sieg hat schon für einen Kampf gezählt;
 * `fought`: Ventor ist hier schon einmal gefallen; `fell`: eben, und das Siegel war nicht geladen.
 */
const arenas = book("kaw:arenen", () => ({}));
const missing = new Map();
const keyOf = core => `${core.dimension.id}|${core.location.x},${core.location.y},${core.location.z}`;
const phaseOf = core => core.permutation.getState(STATE);
const setPhase = (core, phase) => void (phaseOf(core) !== phase && core.setPermutation(core.permutation.withState(STATE, phase)));
const middle = ([x, y, z]) => ({ x: x + 0.5, y: y + 0.5, z: z + 0.5 });
const bossAt = id => allBosses().find(b => b.lair === id);

/** Die Käfige ringsum, nach dem Winkel geordnet; der Spawner der Böen auf dem Siegel selbst zählt nicht mit. */
function scan({ dimension, location: { x, y, z } }) {
  const around = new BlockVolume({ x: x - FAR, y: y - 3, z: z - FAR }, { x: x + FAR, y: y + 1, z: z + FAR });
  const cages = [...dimension.getBlocks(around, { includeTypes: [CAGE] }, true).getBlockLocationIterator()].filter(p => p.x !== x || p.y !== y + 1 || p.z !== z)
    .map(p => [p.x, p.y, p.z]).sort((a, b) => Math.atan2(a[2] - z, a[0] - x) - Math.atan2(b[2] - z, b[0] - x)).slice(0, MOST);
  return { cages, won: cages.map(() => 0), fought: false };
}

/** Ist Käfig `i` eben bezwungen worden? Vor dem ersten Kampf zählt auch einer, der schon ruht; hat sein Sieg schon gezählt, muss er erst wieder erwachen. */
function beaten(dimension, arena, i) {
  const [x, y, z] = arena.cages[i], state = dimension.getBlock({ x, y, z })?.permutation.getState("trial_spawner_state");
  if (state === undefined || arena.won[i] < 0) return false;
  const pays = state === HOLDS || state === PAYS;
  if (!arena.won[i]) return pays || state === RESTS && !arena.fought;
  arena.fought = true;                                                     // (ältere Stände kennen nur die Zeit, bis zu der er ruhen sollte)
  if (!pays && state !== RESTS) arena.won[i] = 0, arenas.touch();
  return false;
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
  const here = everyone().filter(p => p.isValid && p.dimension.id === dimension.id && dist(p.location, seal) < 48);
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
  if (arena.fell) {
    delete arena.fell;
    arenas.touch();
    setPhase(core, "conquered");
  }
  const phase = phaseOf(core), boss = bossAt(id);
  if (boss) {
    missing.delete(id);
    // (war er nur nicht geladen, als das Siegel schon wieder bereitstand, kämpft er weiter; ist er besiegt, ist er übrig – aus Fassungen bis 1.0.9)
    if (phase !== "conquered") setPhase(core, "awake");
    else if (boss.state !== "dying") boss.leave();
    return;
  }
  if (phase === "awake") {
    const times = (missing.get(id) ?? 0) + 1;
    missing.set(id, times);
    if (times >= 6) missing.delete(id), setPhase(core, "ready");
    return;
  }
  hover(core, arena, phase === "ready");
  if (phase === "ready") {
    if (world.getDifficulty() !== Difficulty.Peaceful && here.some(p => fighter(p) && flat(p.location, seal) < SAND && p.location.y > seal.y - 5 && p.location.y < seal.y + 6)) rise(core);
    return;
  }
  arena.cages.forEach((at, i) => {
    if (!beaten(dimension, arena, i)) return;
    arena.won[i] = -1;
    arenas.touch();
    const from = middle(at), to = { ...seal, y: seal.y + 0.8 };
    fx.line(dimension, "glow", from, to, { n: 60, color: WIND, size: 0.24, ticks: 30, spread: 0.1 });
    fx.burst(dimension, "star", to, { n: 20, radius: 0.4, speed: 3, color: WIND });
    fx.sound(dimension, "kingdomsatwar:block.arena_seal.cage", seal, 2.5, 0.9 + arena.won.filter(w => w < 0).length * 0.05);
    announce(core, fx.chatColor(BRONZE), progress(arena));
  });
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
  arena.won = arena.cages.map(() => 1);
  arena.fought = true;
  let core;
  try {
    core = world.getDimension(dimension).getBlock({ x, y, z });
  } catch {
    // nicht geladen
  }
  if (!core) arena.fell = 1;                               // (das Siegel erfährt es, sobald es wieder da ist: Sonst stünde es auf „wach“ ohne Ventor und riefe gleich den nächsten)
  else if (core.typeId === "kingdomsatwar:arena_seal") setPhase(core, "conquered");
  arenas.touch();
});
