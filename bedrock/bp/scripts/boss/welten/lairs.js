// Die Horte der Weltenbosse: Kern, Kokon, Zauberzylinder, Glutamboss, Sternstein, Fehlerkern, Thron- und Hortsiegel … Wer nah genug kommt, weckt den Boss
// (mit seiner Kampfwelt: Alle am Hort werden hinübergezogen); wer noch weiter weg ist, bekommt eine Ahnung. Ist er besiegt, bleibt der Hort still, bis
// jemand die richtige Gabe bringt. Zahlen wie in Java (…BlockEntity, BossArenaBuilder).
//
// Der Block trägt den Baustein kingdomsatwar:boss_lair (bp/blocks/bosse2.patch.json) und meldet sich jede halbe Sekunde, solange er geladen ist. In welchem
// Zustand der Hort ist, steht in `horte` und, wo der Block ihn zeigen kann, in seinem Zustand „kaw:phase“.
import { Difficulty, EquipmentSlot, GameMode, world } from "@minecraft/server";
import { answer, ask, on } from "../../core/bus.js";
import { gameTime } from "../../core/clock.js";
import { block } from "../../core/components.js";
import { everyone } from "../../core/everyone.js";
import { book } from "../../core/store.js";
import { actionbar, t } from "../../core/text.js";
import { every, later, report } from "../../core/time.js";
import { ARENAS } from "../../data/arenas.js";
import { challengers } from "../core/arena.js";
import { NotNow } from "../../world/load.js";
import { allBosses, arenaWorld, fightAt, fighter, fx, joinArena, startArena, summonBoss, withArea } from "../core/index.js";
import { hang, shardAt } from "./common.js";

const OWN = "kingdomsatwar:", REST = 0, AWAKE = 1, BEATEN = 2, STATE = "kaw:phase", AGAIN = 900, POST = 48;
/**
 * Je Hort: `boss`; `before(core)`, `after(at, dimension, phase)`: was ringsum geschieht, wenn er erwacht und wenn es vorbei ist; `home`: sein Platz vom Block aus ([x, y, z], oder { ahead, up } in Blickrichtung des Blocks); `wake`/`warn`: [Halbmesser, tiefste,
 * höchste Lage] um diesen Platz (`at`: um einen anderen Punkt); `rest`: Ruhe nach dem Einschlafen; `phases`, `texts`: Zustände und Texte des Blocks;
 * `gift`: ruft ihn zurück; `posted`: Er ist schon da (er schläft, betet, schmiedet) und wartet; `arena`: Kampfwelt – `stage` (gebaut) oder `island` (Abbild
 * des Horts um `origin`), `center`: was dort die Mitte ist, `start`: wo er dort erscheint, `loot`: wohin die Beute heimkommt (alles vom Block aus).
 * `omen`: was der hört, dem die Ahnung gilt ([Klang, laut, hoch], oder eine Funktion), `fell`, `again`: wie der Hort klingt und aussieht, wenn sein Boss
 * besiegt ist und wenn die Gabe ihn neu weckt ([Klang, laut, hoch, Funken]), `watch(core, near, own)`: läuft bei jedem Blick mit, `ready(core, boss)`: Der Boss
 * steht (hier oder in seiner Kampfwelt; `core` ist der Block dort).
 * Wer mehr braucht (der Altar des Schöpfers): `touch(core, player)`, `show(own, phase)`: welchen Zustand der Block zeigt, `over(own, gewonnen)`, `join`: So
 * nah folgen Nachzügler den anderen.
 */
const LAIRS = {
  atoll_core: { boss: "reef_colossus", omen: ["BUBBLE_COLUMN_WHIRLPOOL_AMBIENT", 1, 0.5], home: [0, 3, 0], wake: [8, -4, 12], warn: [56, -30, 60], text: "atoll.kingdomsatwar.warning", color: 0x3fe0c0, rest: 1200, yaw: 0,
    before: core => mound(core.dimension, core.location, false), after: (dimension, at, phase) => phase === REST && mound(dimension, at, true) },
  kraken_core: { boss: "kraken", home: [0, 72, 0], wake: [30, -76, 40], warn: [72, -70, 70], text: "kraken.kingdomsatwar.warning", color: 0x5ad8e8, rest: 1200, yaw: 180,
    omen: ["AMBIENT_UNDERWATER_LOOP_ADDITIONS_ULTRA_RARE", 1.2, 0.5] },
  moth_cocoon: { boss: "moth_queen", home: [0, 0, 0], gift: "fae_dust", quiet: true, color: 0xe6c8ff,
    before: core => tear(core), after: (dimension, at) => cocoon(dimension, at) },
  stage_hat: { boss: "miss_mystik", omen: tune, watch: music, fell: ["AMETHYST_BLOCK_CHIME", 2, 0.6, "star"], again: [`${OWN}entity.miss_mystik.card_trick`, 2, 1.2, "star"], home: [0, 0, 0], wake: [10, -5, 10], warn: [40, -30, 30], phases: ["waiting", "show", "empty"], texts: ["hint", "show", "empty"], gift: "fae_dust", color: 0xe88aff,
    arena: { world: "moon_stage", island: { radius: 31, below: 18, above: 32, salt: 11, taper: 0.86 }, origin: [0, -3, 6], loot: [0, 0, 3] } },
  glut_anvil: { boss: "glutschmied", fell: ["FIRE_EXTINGUISH", 2, 0.6, "smoke"], again: [`${OWN}entity.glutschmied.stoke`, 2, 1.2, "flame"], ready: spear, home: { ahead: 2 }, wake: [7, -3, 8], warn: [40, -50, 20], phases: ["dormant", "awake", "cold"], texts: ["hint", "awake", "cold"], gift: "minecraft:netherite_ingot", posted: true, color: 0xff8a2a,
    arena: { world: "ember_forge", island: { radius: 40, below: 12, above: 58, salt: 23, taper: 0.6, jagged: true }, origin: { ahead: -6, up: -47 }, loot: { ahead: 3, up: 0.5 } } },
  starstone: { boss: "asteria", omen: wanderer, fell: ["AMETHYST_BLOCK_BREAK", 2, 0.5, "star"], again: [`${OWN}entity.asteria.constellation`, 2, 1.2, "star"], home: [0, -1, 0], wake: [9, -5, 14], warn: [40, -40, 40], phases: ["dormant", "awake", "dim"], texts: ["hint", "awake", "dim"], gift: "minecraft:end_crystal", color: 0x9ad8ff,
    arena: { world: "star_canopy", island: { radius: 37, below: 30, above: 48, salt: 37 }, origin: [0, -2, 0], loot: [0, -1, 3] } },
  error_core: { boss: "anni_troll", omen: [`${OWN}entity.anni_troll.lag`, 1, 0.8], watch: hum, fell: [`${OWN}block.error_core.off`, 2, 1, "pixel"], again: [`${OWN}block.error_core.on`, 2, 1, "pixel"], home: [0, -1, 4], wake: [12, -8, 12], warn: [44, -30, 30], phases: ["waiting", "running", "crashed"], texts: ["hint", "running", "crashed"], gift: "minecraft:redstone_block", color: 0x20e8ff,
    arena: { world: "error_space", island: { radius: 34, below: 18, above: 38, salt: 41, taper: 0.84 }, origin: [0, -2, 0], loot: [0, -1, 4], core: true } },
  throne_seal: { boss: "shattered_king", omen: ["AMETHYST_BLOCK_RESONATE", 1, 0.5], home: [0, 4, 17], wake: [18, -3, 14], warn: [70, -40, 60], text: "throne.kingdomsatwar.warning", color: 0xd8c4ff,
    arena: { world: "throne_realm", stage: "0", center: [0, 3, 17], start: [0, 5, 10.5], yaw: 0, loot: [0, 4, 19] } },
  hoard_seal: { boss: "world_eater", omen: ["WARDEN_HEARTBEAT", 1.4, 0.4], watch: chains, home: [0, 4, 19], wake: [28, -3, 16], inner: 9, warn: [110, -60, 60], text: "hoard.kingdomsatwar.warning", color: 0xff5a3a,
    arena: { world: "world_maw", stage: "0", center: [0, 3, 19], start: [0, 4, 19], loot: [0, 4, 41] } },
};
/** Karkinos' Hügel: Sand und Kies, oben schaut die Kuppel seines Gehäuses heraus, schräg darin der Speer (AtollPiece). */
function mound(dimension, core, up) {
  const y0 = core.y + 3, set = (x, y, z, id) => dimension.getBlock({ x: core.x + x, y, z: core.z + z })?.setType(id);
  for (let x = -5; x <= 5; x++) for (let z = -5; z <= 5; z++) {
    const d = Math.hypot(x, z);
    if (!up) {
      if (d <= 5.2) for (let y = y0 + 6; y >= y0; y--) if (!/air$|water$/.test(dimension.getBlock({ x: core.x + x, y, z: core.z + z })?.typeId ?? "air")) set(x, y, z, "minecraft:air");
      continue;
    }
    if (d > 4.6) continue;
    const top = y0 + Math.floor(3.4 * (1 - (d / 4.6) ** 2)), odd = (Math.abs(x) + Math.abs(z)) % 2;
    for (let y = y0; y <= top; y++) {
      set(x, y, z, "minecraft:" + (d < 2.6 && y === top ? (d < 1 ? "gold_block" : odd ? "dark_prismarine" : "prismarine_bricks") : d < 2.2 && y === top - 1 ? "prismarine_bricks" : (((x * 7 + z * 13 + y) % 9) + 9) % 9 ? "sand" : "gravel"));
    }
    const k = (((x * 31 + z * 17) % 23) + 23) % 23;
    if (d > 2.6 && d < 4.2 && k < 3) set(x, top, z, ["minecraft:fire_coral_block", "minecraft:brain_coral_block", "minecraft:horn_coral_block"][k]);
    else if (d > 2.6 && k === 5) set(x, top + 1, z, `${OWN}whelk_shells`);
  }
  if (up) set(0, y0 + 4, 0, `${OWN}embedded_tide_spear`);
}
// ---- Was man von einem Hort schon von Weitem hört und sieht
/** Die Spieluhr der Zauberbühne: ein kleiner Walzer (Halbtöne über dem tiefsten Fis des Notenblocks, je Achtel einer; `null`: Pause). */
const WALTZ = [1, 6, 10, 13, null, 10, 11, null, 8, 6, null, 5, 3, 6, 8, 11, null, 8, 10, null, 5, 6];
function tune(core) {
  const { dimension } = core, at = spot(core, [0, 1.4, 0]);
  WALTZ.forEach((n, i) => n !== null && later(i * 5, () => fx.sound(dimension, "NOTE_BLOCK_CHIME", at, 2.4, 0.5 * 2 ** (n / 12)), "Spieluhr"));
}
const playing = new Map();
/** Solange die Bühne auf ihr Publikum wartet, weht die Musik alle halbe Minute über die Lichtung. */
function music(core, near, own) {
  const id = keyOf(core), home = spot(core);
  if (own.p !== REST || !near.some(p => within(p.location, home, LAIRS.stage_hat.warn))) return void playing.delete(id);
  const next = playing.get(id) ?? gameTime() + 200;
  if (gameTime() < next) return void playing.set(id, next);
  playing.set(id, gameTime() + 600);
  tune(core);
}
/** Über der Sternwarte zieht ein Stern gegen den Himmel: aus dem Sternstein empor und davon. */
function wanderer(core, player) {
  const { dimension } = core, from = spot(core, [0, 1.6, 0]), a = Math.random() * Math.PI * 2, on = k => ({ x: from.x + Math.cos(a) * k * k * 0.05, y: from.y + k * 1.9, z: from.z + Math.sin(a) * k * k * 0.05 });
  fx.sound(dimension, "AMETHYST_BLOCK_CHIME", player.location, 1, 0.6);
  for (let k = 0; k < 20; k++) {
    later(k * 2, () => {
      fx.line(dimension, "glow", on(k), on(k + 1), { n: 7, size: 0.5, ticks: 16, spread: 0.05, color: 0xeaf6ff });
      if (k % 2) fx.burst(dimension, "star", on(k), { n: 5, radius: 0.3, speed: 0.8, lift: -0.6, ticks: 30, color: 0x9ad8ff });
    }, "Wanderstern");
  }
}
/** Der Fehlerkern brummt leise, solange er läuft. */
function hum(core, near, own) {
  const at = spot(core, [0, 0.5, 0]);
  if (own.p !== BEATEN && Math.random() < 0.12 && near.some(p => within(p.location, at, [16, -16, 16]))) fx.sound(core.dimension, `${OWN}block.error_core.hum`, at, 0.8, 0.8 + Math.random() * 0.4);
}
/**
 * Über jeder Druse am Schlund schwebt ein Kronensplitter, bis der Weltenfresser sie zerspringen lässt. Solange er schläft, halten ihn Lichtketten von allen sieben
 * zum Siegelstern hoch über dem Schlund (SealShardRenderer, HoardSealBlockEntity.chains).
 */
function chains(core, near, own) {
  const home = spot(core, LAIRS.hoard_seal.home), hub = { ...home, y: home.y + 5.5 }, { dimension } = core, asleep = own.p === REST;
  if (!near.some(p => within(p.location, home, [72, -40, 60]))) return;
  for (let k = 0; k < 7; k++) {
    const at = shardAt(home, k);
    if (dimension.getBlock(at)?.typeId !== `${OWN}seal_shard`) continue;
    const crystal = { x: at.x + 0.5, y: at.y + 2.2, z: at.z + 0.5 };
    hang(dimension, "seal_crystal", { ...crystal, y: crystal.y + 0.275 }, { i: k });
    fx.burst(dimension, "glow", crystal, { n: 1, radius: 0, speed: 0, size: 1.7, ticks: 13, color: 0xb27cff });
    if (asleep) fx.line(dimension, "glow", { ...crystal, y: crystal.y + 0.3 }, hub, { n: 10, size: 0.16, ticks: 14, spread: 0.05, color: 0xc8a8ff });
  }
  if (asleep) fx.burst(dimension, "star", hub, { n: 5, radius: 0.4, speed: 0.4, ticks: 16, color: 0xe8dcff });
}
/** Der Glutspeer liegt auf dem Amboss, bis der Schmied ihn im Erwachen herunternimmt (GlutAnvilBlockEntity.onSpearTaken). */
function spear(core, boss) {
  const show = phase => core.isValid && core.typeId === `${OWN}glut_anvil` && core.setPermutation(core.permutation.withState(STATE, phase));
  show("dormant");
  boss.data.tookSpear = () => {
    show("awake");
    fx.sound(core.dimension, "ANVIL_PLACE", spot(core), 0.7, 0.6);
    fx.burst(core.dimension, "flame", spot(core, [0, 1, 0]), { n: 14, radius: 0.4, speed: 2, lift: 2 });
  };
}
/** Der Hort klingt und funkelt: Sein Boss ist besiegt (`fell`), oder die Gabe weckt ihn (`again`). */
function sign(core, [id, volume, pitch, sprite]) {
  const at = spot(core, [0, 1, 0]);
  fx.sound(core.dimension, id, at, volume, pitch);
  fx.burst(core.dimension, sprite, at, { n: 40, radius: 0.5, speed: 3, color: sprite === "smoke" ? undefined : LAIRS[nameOf(core)].color });
}

/** Der Kokon reißt auf: Seide platzt, die Schale knackt, Funken und zwanzig Wölkchen stieben davon (MothCocoonBlock). */
function tear(core) {
  const { dimension } = core;
  fx.sound(dimension, "WOOL_BREAK", spot(core, [0, 0.5, 0]), 2, 0.6);
  fx.sound(dimension, "SNIFFER_EGG_CRACK", spot(core, [0, 0.5, 0]), 2, 0.7);
  fx.burst(dimension, "star", spot(core, [0, 1, 0]), { n: 60, radius: 0.8, speed: 1.6, size: 0.22, ticks: 26, color: 0xe6c8ff });
  fx.burst(dimension, "cloud", spot(core, [0, 0.8, 0]), { n: 20, radius: 0.6, speed: 0.5, size: 0.35, ticks: 22 });
  core.setType("minecraft:air");
}
/** Noctuas Kokon spinnt sich nach jedem Kampf neu – an der alten Stelle, wenn dort Platz ist. */
function cocoon(dimension, at) {
  const block = dimension.getBlock(at);
  if (block?.isAir) block.setType(`${OWN}moth_cocoon`);
}

const YAW = { south: 0, west: 90, north: 180, east: -90 }, FACE = { south: [0, 1], west: [-1, 0], north: [0, -1], east: [1, 0] };

const horte = book("kaw:horte", () => ({}));
const warned = new Map(), missing = new Map();
const nameOf = core => core.typeId.slice(OWN.length);
const keyOf = core => `${core.dimension.id}|${core.location.x},${core.location.y},${core.location.z}`;
const parse = id => /^(.+)\|(-?\d+),(-?\d+),(-?\d+)$/.exec(typeof id === "string" ? id : "");
const facing = core => core.permutation.getState("minecraft:cardinal_direction") ?? "south";
const bossAt = id => allBosses().find(b => b.lair === id);
const peaceful = () => world.getDifficulty() === Difficulty.Peaceful;
/** Weitere Horte anmelden (Kraken, Schöpfer …). */
export const lair = (name, spec) => void (LAIRS[name] = spec);

/** Ein Punkt vom Block aus (Mitte seines Bodens). */
export function spot(core, offset = [0, 0, 0]) {
  const { x, y, z } = core.location;
  if (Array.isArray(offset)) return { x: x + 0.5 + offset[0], y: y + offset[1], z: z + 0.5 + offset[2] };
  const [a, b] = FACE[facing(core)] ?? FACE.south, far = offset.ahead ?? 0;
  return { x: x + 0.5 + a * far, y: y + (offset.up ?? 0), z: z + 0.5 + b * far };
}
const stateOf = (id, name) => (horte.data[id] ??= { n: name, p: REST, until: 0 });
export const phaseOf = core => stateOf(keyOf(core), nameOf(core)).p;
/** Was dieser Hort sich merkt (`id`: seine Kennung); nach einer Änderung `setPhase` rufen. */
export function noted(core) {
  const id = keyOf(core), own = stateOf(id, nameOf(core));
  own.id = id;
  horte.touch();
  return own;
}
export function setPhase(core, phase, until = 0) {
  const id = keyOf(core), own = stateOf(id, nameOf(core)), spec = LAIRS[nameOf(core)];
  if (own.p !== phase || own.until !== until) {
    Object.assign(own, { p: phase, until });
    horte.touch();
  }
  const shown = spec?.show ? spec.show(own, phase) : spec?.phases?.[phase];
  if (shown && core.permutation.getState(STATE) !== shown) core.setPermutation(core.permutation.withState(STATE, shown));
}
const within = (p, c, [radius, low, high]) => Math.hypot(p.x - c.x, p.z - c.z) <= radius && p.y - c.y > low && p.y - c.y < high;
const say = (core, player, text, color) => actionbar(player, color, t(text.includes(".") ? text : `block.kingdomsatwar.${nameOf(core)}.${text}`));

/** Weckt den Boss dieses Horts – in seiner Kampfwelt, wenn er eine hat. */
export async function rouseLair(core, player) {
  const name = nameOf(core), spec = LAIRS[name], id = keyOf(core), { dimension } = core, home = spot(core, spec.home), typeId = OWN + spec.boss;
  if (fightAt(id)) return undefined;
  const sleeper = bossAt(id);
  if (!spec.arena) {
    setPhase(core, AWAKE);
    if (sleeper) {
      if (sleeper.state === "sleep") sleeper.awaken(), sleeper.target = player;
      return sleeper;
    }
    spec.before?.(core);
    const yaw = spec.yaw ?? (Array.isArray(spec.home) ? undefined : YAW[facing(core)] + 180);
    const boss = summonBoss(typeId, dimension, home, { home, lair: id, awaken: true, yaw, target: player });
    if (!boss) {
      spec.after?.(dimension, core.location, REST);
      setPhase(core, REST, gameTime() + 100);
    }
    return boss;
  }
  // was der Block verrät, wird jetzt gelesen: Sind alle in der Kampfwelt, ist er nicht mehr geladen (der Glutschmied kam dann nie, und der Hort holte die Heimkehrer gleich wieder)
  const { arena } = spec, center = spot(core, arena.center), { x, y, z } = center, begin = arena.start && spot(core, arena.start), kind = core.typeId;
  const yaw = arena.yaw ?? (Array.isArray(spec.home) ? undefined : YAW[facing(core)] + 180);
  setPhase(core, AWAKE);
  // von weit her getroffen (ein Pfeil), und niemand steht nah genug, um mitgezogen zu werden: Dann kämpft er hier
  if (sleeper && !challengers(dimension, center, ARENAS[arena.world].pull).length) {
    spec.ready?.(core, sleeper);
    sleeper.awaken();
    sleeper.target = player;
    return sleeper;
  }
  sleeper?.leave();
  const fight = await startArena({
    world: arena.world, stage: arena.stage, island: arena.island && { ...arena.island, origin: spot(core, arena.origin) }, dimension, focus: center, lair: id, loot: spot(core, arena.loot),
    prepare: arena.core && ((to, c) => to.getBlock(c)?.setType(kind)),
    boss(to, c) {
      // dieselbe Stelle in der Kampfwelt: vom Mittelpunkt aus gerechnet
      const at = p => ({ x: c.x - 0.5 + p.x - Math.floor(x), y: c.y - 1 + p.y - Math.floor(y), z: c.z - 0.5 + p.z - Math.floor(z) });
      const place = at(home), start = begin ? at(begin) : place;
      const boss = summonBoss(typeId, to, start, { home: place, lair: id, awaken: true, yaw });
      const twin = spec.ready && to.getBlock({ x: c.x, y: c.y - 1, z: c.z });
      if (boss && twin) spec.ready(twin, boss);
      return boss;
    },
  });
  if (!fight) rest(id, gameTime() + 60);
  return fight;
}
/** Der Hort ruht bis dahin – auch wenn er gerade nicht geladen ist (den Block zieht `watch` nach). */
function rest(id, until) {
  const own = horte.data[id], core = coreOf(id);
  if (!own) return;
  Object.assign(own, { p: REST, until });
  horte.touch();
  if (core) setPhase(core, REST, until);
}
/** Jede halbe Sekunde, solange der Hort geladen ist. */
export function watch(core) {
  const spec = LAIRS[nameOf(core)], { dimension } = core;
  if (!spec || arenaWorld(dimension)) return;
  const id = keyOf(core), own = stateOf(id, nameOf(core)), now = gameTime(), home = spot(core, spec.home), near = everyone().filter(p => p.isValid && p.dimension.id === dimension.id), boss = bossAt(id);
  spec.watch?.(core, near, own);
  if (own.p === BEATEN) {
    // (alle waren in der Kampfwelt: Sie sehen und hören es, sobald sie wieder hier stehen)
    if (own.fresh && near.some(p => within(p.location, home, [POST, -POST, POST]))) {
      own.fresh = undefined;
      horte.touch();
      if (spec.fell) sign(core, spec.fell);
    }
    // (wer jetzt noch zu ihm gehört, lag im Speicher, als er besiegt wurde: So blieb bis 1.0.9 manchmal einer zurück)
    if (boss && boss.state !== "dying") boss.leave();
    return setPhase(core, BEATEN);
  }
  const fight = fightAt(id);
  if (fight) {                                           // Nachzügler folgen den anderen
    for (const p of near) if (fighter(p) && within(p.location, home, spec.join ?? spec.wake ?? [8, -5, 10])) joinArena(fight, p);
    return;
  }
  if (boss) {
    missing.delete(id);
    if (boss.state !== "awakening" || !spec.ready) setPhase(core, boss.state === "sleep" ? REST : AWAKE);      // (im Erwachen zeigt `ready`, wie weit es ist)
    if (boss.state !== "sleep") return;
    boss.data.rouse ??= player => void rouseLair(core, player);     // ein Schlag weckt ihn ebenso
  } else if (own.p === AWAKE) {
    // verschwunden, ohne besiegt zu sein: Nach einer halben Minute ruht der Hort wieder
    const times = (missing.get(id) ?? 0) + 1;
    missing.set(id, times);
    if (times > 60 && near.length) {
      missing.delete(id);
      spec.after?.(dimension, core.location, REST);
      setPhase(core, REST, now + 200);
    }
    return;
  } else setPhase(core, REST, own.until);
  if (now < own.until || peaceful()) return;
  if (!boss && spec.posted) {
    if (near.some(p => p.getGameMode() !== GameMode.Spectator && within(p.location, home, [POST, -60, 40]))) post(core, spec, id, home);
    return;
  }
  for (const player of near) {
    if (!fighter(player)) continue;
    const l = player.location;
    if (spec.wake && within(l, home, spec.wake) && !(spec.inner && Math.hypot(l.x - home.x, l.z - home.z) < spec.inner && l.y < home.y - 1)) {
      if (ask("may_fight", { player, id: OWN + spec.boss }, true)) return void rouseLair(core, player).catch(error => report(`Hort ${nameOf(core)}`, error));
      continue;
    }
    const mark = `${player.id}|${id}`;
    if (!spec.warn || !within(l, home, spec.warn) || now - (warned.get(mark) ?? -AGAIN) < AGAIN) continue;
    warned.set(mark, now);
    say(core, player, spec.text ?? "warning", fx.chatColor(spec.color));
    if (typeof spec.omen === "function") spec.omen(core, player);
    else if (spec.omen) fx.sound(dimension, spec.omen[0], l, spec.omen[1], spec.omen[2]);
  }
}
/** Er wartet dort schon: schlafend, betend, am Werk. */
function post(core, spec, id, home) {
  const boss = summonBoss(OWN + spec.boss, core.dimension, home, { home, lair: id, awaken: false, yaw: (YAW[facing(core)] ?? 0) + 180 });
  if (!boss) return;
  boss.data.rouse = player => void rouseLair(core, player);
  boss.data.anvil = spot(core, [0, 1, 0]);
}

/** Jemand berührt den Hort: Er sagt, wie es um seinen Boss steht – und wer die Gabe bringt, ruft ihn zurück. */
export function touch(core, player) {
  const spec = LAIRS[nameOf(core)];
  if (!spec || arenaWorld(core.dimension)) return undefined;
  if (spec.touch) return spec.touch(core, player);
  if (!spec.texts && !spec.quiet) return undefined;
  const phase = phaseOf(core), hand = player.getComponent("minecraft:equippable"), stack = hand?.getEquipment(EquipmentSlot.Mainhand), gift = spec.gift?.includes(":") ? spec.gift : OWN + spec.gift;
  const brings = spec.gift && stack?.typeId === gift;
  if (spec.quiet ? !brings : phase !== BEATEN || !brings) return say(core, player, spec.quiet ? "hint" : spec.texts[phase], phase === BEATEN ? "§7" : fx.chatColor(spec.color));
  if (peaceful()) return say(core, player, "peaceful", "§7");
  if (bossAt(keyOf(core)) || fightAt(keyOf(core)) || (spec.quiet && allBosses().some(b => b.id === OWN + spec.boss && b.dimension.id === core.dimension.id && Math.hypot(b.pos.x - core.location.x, b.pos.z - core.location.z) < 64))) return undefined;
  if (fighter(player) && !ask("may_fight", { player, id: OWN + spec.boss }, true)) return undefined;
  if (player.getGameMode() !== GameMode.Creative) {
    const left = stack.amount - 1;
    if (left) stack.amount = left;
    hand.setEquipment(EquipmentSlot.Mainhand, left ? stack : undefined);
  }
  if (spec.again) sign(core, spec.again);
  else fx.burst(core.dimension, "star", spot(core, [0, 1.2, 0]), { n: 40, radius: 0.5, speed: 3, color: spec.color });
  setPhase(core, REST);
  // Der Kokon bricht auf; bei den anderen steht der Boss gleich da, wo er wartet – wer am Hort steht, weckt ihn damit
  if (spec.quiet || fighter(player)) rouseLair(core, player).catch(error => report(`Hort ${nameOf(core)}`, error));
  return undefined;
}

block("kingdomsatwar:boss_lair", {
  onTick: ({ block: core }) => watch(core),
  onPlayerInteract: ({ block: core, player }) => player && touch(core, player),
});

/** Der Block zu einer Kennung, wenn er geladen ist. */
function coreOf(id) {
  const [, dimension, x, y, z] = parse(id) ?? [];
  if (!dimension) return undefined;
  try {
    const core = world.getDimension(dimension).getBlock({ x: +x, y: +y, z: +z });
    return core && LAIRS[nameOf(core)] ? core : undefined;
  } catch {
    return undefined;
  }
}
/**
 * Was nach dem Kampf an seinen Platz zurückgehört (Noctuas Kokon, der Hügel). Ist das Land dort gerade nicht geladen, wird es dafür geholt. Und es bleibt gemerkt (`due`), bis wieder
 * jemand dort steht: Gehen alle im Augenblick des Sieges, kommt das Land nicht mehr – oder es ist schon gespeichert, und was jetzt noch gesetzt wird, ist beim nächsten Laden fort.
 * Dann hinge der Kokon nie wieder da, und kein Block könnte danach sehen.
 */
const underway = new Set();
/** Steht jemand dort, und ist das Land da? */
function witnessed(id) {
  const [, dimension, x, , z] = parse(id) ?? [];
  return !!dimension && everyone().some(p => p.dimension.id === dimension && Math.hypot(p.location.x - x, p.location.z - z) < 64) && world.getDimension(dimension).isChunkLoaded({ x: +x, y: 64, z: +z });
}
function restore(id, seen = witnessed(id)) {
  const own = horte.data[id], spec = LAIRS[own?.n], [, dimension, x, y, z] = parse(id) ?? [];
  if (!own?.due || !spec?.after || !dimension || underway.has(id)) return;
  const land = world.getDimension(dimension), at = { x: +x, y: +y, z: +z };
  const show = () => land.getBlock(at) && spec.after(land, at, own.p);
  if (seen) {
    show();
    delete own.due;
    horte.touch();
  } else if (land.isChunkLoaded(at)) show();
  else {
    underway.add(id);
    withArea(land, at, 8, async () => show()).catch(error => error instanceof NotNow || report(`Hort ${own.n}`, error)).finally(() => underway.delete(id));
  }
}
every(100, () => {
  for (const [id, own] of Object.entries(horte.data)) if (own.due && own.p !== AWAKE && witnessed(id)) restore(id, true);
}, "Horte: was noch zurückgehört");

/** Merkt den Ausgang, auch wenn der Hort gerade nicht geladen ist (den Block zieht `watch` nach). */
function settle(id, phase) {
  const own = horte.data[id], spec = LAIRS[own?.n], [, dimension] = parse(id) ?? [];
  if (!own || !spec || !dimension) return;
  const next = spec.quiet || spec.over ? REST : phase;    // der Kokon ist nach jedem Kampf wieder da, der Altar wartet auf einen neuen Funken
  spec.over?.(own, phase === BEATEN);
  Object.assign(own, { p: next, until: next === REST ? gameTime() + (spec.rest ?? 200) : 0, fresh: next === BEATEN ? 1 : undefined });
  horte.touch();
  if (spec.after) {
    own.due = 1;
    restore(id);
  }
  const core = coreOf(id);
  if (core) setPhase(core, next, own.until);
}
on("boss_defeated", ({ lair: id }) => settle(id, BEATEN));
on("boss_asleep", ({ lair: id }) => horte.data[id]?.p === AWAKE && settle(id, REST));
// (Noctua, fort durch einen Befehl oder die Leere: Ihr Kokon ist kein Block mehr, der nach ihr sehen könnte)
on("boss_left", ({ lair: id, gone }) => gone && LAIRS[horte.data[id]?.n]?.quiet && settle(id, REST));
on("arena_over", ({ lair: id, won }) => settle(id, won ? BEATEN : REST));

// Das Gezeitenhorn: Liegt der Boss hier besiegt am Boden, und kommt er für eine Gabe wieder?
const nearby = (dimension, at, boss) => Object.entries(horte.data).map(([id]) => ({ id, core: coreOf(id) })).find(({ id, core }) => core && parse(id)[1] === dimension.id && LAIRS[nameOf(core)].boss === boss
  && Math.hypot(core.location.x - at.x, core.location.z - at.z) < 48);
answer("defeated_here", ({ id, at, dimension }) => {
  const found = nearby(dimension, at, id.replace(OWN, ""));
  return found ? phaseOf(found.core) === BEATEN : undefined;
});
answer("recall_boss", ({ player, id, at, dimension }) => {
  const found = nearby(dimension, at, id.replace(OWN, ""));
  if (!found || phaseOf(found.core) !== BEATEN || peaceful()) return undefined;
  setPhase(found.core, REST);
  rouseLair(found.core, player).catch(error => report("Boss zurückrufen", error));
  return true;
});
