// Der Takt der Fallen: Stachelfelder in Wellen, Pfeilschlitze in den Mauern, Düsen in zwei Gruppen, Platten, die über einer Grube wegbrechen. Wo sie
// liegen, folgt aus dem Grundriss (DungeonTraps.layout); sie arbeiten nur, solange jemand in der Nähe ist.
import { system, world } from "@minecraft/server";
import { ask, on } from "../core/bus.js";
import { gameTime } from "../core/clock.js";
import { alive, effect, hurt } from "../core/combat.js";
import { particle, sound } from "../core/fx.js";
import { every } from "../core/time.js";
import { floorMod } from "./java.js";
import { DungeonBane } from "./generated/bane.js";
import { DungeonRealm } from "./generated/plan.js";
import { DungeonTraps, DungeonTraps_Type as Type } from "./generated/rooms.js";
import { allDungeons, plays } from "./record.js";

const DART_PERIOD = 40, VENT_PERIOD = 80, CRUMBLE = { delay: 12, back: 160 };
const SPIKES = "kingdomsatwar:dungeon_spikes";

/** Dungeon -> Raum -> Falle (oder null) */
const layouts = new Map();
export function layoutOf(dungeon, room) {
  let own = layouts.get(dungeon.index);
  if (!own) layouts.set(dungeon.index, (own = new Map()));
  if (!own.has(room.id)) own.set(room.id, DungeonTraps.layout(dungeon.plan, room, dungeon.has(DungeonBane.TRAP_MASTER)));
  return own.get(room.id);
}
export const closeTraps = dungeon => layouts.delete(dungeon.index);

/** Schaden einer Falle; Talente und Schmuck lassen weniger davon durch (oder nichts). */
export function trapHurt(victim, amount, cause = "contact") {
  const factor = victim.typeId === "minecraft:player" ? ask("trap_factor", { player: victim }, 1) : 1;
  return factor > 0 && hurt(victim, amount * factor, undefined, cause);
}
const victims = (dungeon, at, radius) => dungeon.dimension.getEntities({ location: at, maxDistance: radius }).filter(e => e.getComponent("minecraft:health") && alive(e) && (e.typeId !== "minecraft:player" || plays(e)));

// ------------------------------------------------------------------------------------------------ Bröckelplatten
/** „x y z“ -> { dungeon, at, permutation, fall, back } */
const crumbling = new Map();
/** Diese Platte knirscht, bricht um `fall` weg und kommt um `back` wieder (Spielzeit). */
export function crumble(dungeon, at, fall, back) {
  const key = `${dungeon.index} ${at.x} ${at.y} ${at.z}`, block = dungeon.dimension.getBlock(at);
  if (crumbling.has(key) || !block || block.isAir) return;
  const permutation = block.permutation;
  crumbling.set(key, { dungeon, at, permutation, fall, back });
  // (schließt die Welt, bevor sie wiederkommt, setzt der nächste Start sie ein)
  dungeon.data.holes = [...(dungeon.data.holes ?? []), [at.x, at.y, at.z, permutation.type.id]];
  dungeon.save();
  burst(dungeon, at, permutation);
}
const burst = (dungeon, at, permutation) => {
  const middle = { x: at.x + 0.5, y: at.y + 0.9, z: at.z + 0.5 };
  particle(dungeon.dimension, "block", middle, { block: permutation.type.id, count: 10, spread: 0.3 });
  sound(dungeon.dimension, "GRAVEL_BREAK", middle, { volume: 0.6, pitch: 0.7 });
};
function restore({ dungeon, at, permutation }) {
  const { dimension } = dungeon;
  if (dimension.getEntitiesAtBlockLocation(at).some(e => e.getComponent("minecraft:health"))) return false;
  if (dimension.getBlock(at)?.isAir) dimension.setBlockPermutation(at, permutation);
  dungeon.data.holes = dungeon.data.holes?.filter(([x, y, z]) => x !== at.x || y !== at.y || z !== at.z);
  dungeon.save();
  return true;
}
function crumbleTick(now) {
  for (const [key, entry] of crumbling) {
    const { dungeon, at, fall, back, permutation } = entry;
    try {
      if (now >= back) {
        if (restore(entry)) crumbling.delete(key);
      } else if (now >= fall && !entry.fell) {
        entry.fell = true;
        burst(dungeon, at, permutation);
        dungeon.dimension.setBlockType(at, "minecraft:air");
      }
    } catch {
      // nicht geladen: Beim nächsten Blick
    }
  }
}
/** Löcher aus dem letzten Mal schließen, sobald die Gegend geladen ist. */
export function mendHoles(dungeon) {
  if (!dungeon.data.holes?.length || [...crumbling.values()].some(entry => entry.dungeon === dungeon)) return;
  dungeon.data.holes = dungeon.data.holes.filter(([x, y, z, id]) => {
    const block = dungeon.dimension.getBlock({ x, y, z });
    if (!block) return true;
    if (block.isAir) block.setType(id);
    return false;
  });
  dungeon.save();
}

// ------------------------------------------------------------------------------------------------ Pfeile und Düsen
const volleys = new Map();
export function shoot(dungeon, at, facing, silent) {
  const { dimension } = dungeon, from = { x: at.x + 0.5 + facing.x * 0.7, y: at.y + 0.45, z: at.z + 0.5 + facing.z * 0.7 };
  if (!dimension.isChunkLoaded(from)) return;
  const arrow = dimension.spawnEntity("minecraft:arrow", from);
  arrow.addTag("kaw_trap_arrow");
  arrow.getComponent("minecraft:projectile")?.shoot({ x: facing.x * 1.8, y: 0.03, z: facing.z * 1.8 }, { uncertainty: 1.5 });
  system.runTimeout(() => arrow.isValid && arrow.remove(), 60);
  if (!silent) sound(dimension, "DISPENSER_LAUNCH", from, { volume: 0.5, pitch: 1.4 });
}
/** Was aus den Düsen kommt, je Art: wie es aussieht (Teilchen, Angaben dazu), klingt und wirkt. */
const lift = (e, up) => (e.typeId === "minecraft:player" ? e.applyKnockback({ x: 0, z: 0 }, up) : e.applyImpulse({ x: 0, y: up, z: 0 }));
const VENT = {
  crypt: { look: ["dust", { color: 0x6fa83a, size: 1.6 }], sound: "SOUL_ESCAPE", hit: e => { effect(e, "poison", 80, 1); trapHurt(e, 1); } },
  forge: { look: ["flame"], sound: "BLAZE_SHOOT", hit: e => { e.setOnFire(4, true); trapHurt(e, 2); } },
  ice: { look: ["snowflake"], sound: "POWDER_SNOW_BREAK", hit: e => { effect(e, "slowness", 60, 2); trapHurt(e, 2); } },
  sunken: { look: ["cloud"], sound: "FIRE_EXTINGUISH", hit: e => { if (trapHurt(e, 2)) lift(e, 0.9); } },
  tomb: { look: ["block", { block: "minecraft:sand" }], sound: "SAND_BREAK", hit: e => { effect(e, "blindness", 50); trapHurt(e, 2); } },
  nest: { look: ["item_cobweb"], sound: "kingdomsatwar:entity.spiderling.ambient", hit: e => { effect(e, "slowness", 60, 3); effect(e, "poison", 40); trapHurt(e, 1); } },
  fungal: { look: ["dust", { color: 0x9a7a4a, size: 1.6 }], sound: "PUFFER_FISH_BLOW_OUT", hit: e => { effect(e, "nausea", 120); effect(e, "slowness", 50, 1); trapHurt(e, 1); } },
  clockwork: { look: ["cloud"], sound: "LAVA_EXTINGUISH", hit: e => { if (trapHurt(e, 2)) { effect(e, "weakness", 60); lift(e, 0.5); } } },
};
const immune = victim => victim.typeId === "minecraft:player" && ask("trap_factor", { player: victim }, 1) <= 0;
function vent(dungeon, at, warn, silent, now) {
  const kind = VENT[dungeon.theme.id()], middle = { x: at.x + 0.5, y: at.y + 1.1, z: at.z + 0.5 };
  const [look, more] = kind.look;
  if (warn) return particle(dungeon.dimension, look === "flame" ? "smoke" : look, middle, { count: 2, spread: 0.15, speed: 0.01, ...more });
  particle(dungeon.dimension, look, { ...middle, y: middle.y + 1 }, { count: 8, spread: { x: 0.15, y: 0.8, z: 0.15 }, speed: 0.02, ...more });
  if (!silent && now % 8 === 0) sound(dungeon.dimension, kind.sound, middle, { volume: 0.4, pitch: 0.8 + Math.random() * 0.3 });
  for (const victim of victims(dungeon, middle, 3)) {
    const { x, y, z } = victim.location;
    if (Math.abs(x - middle.x) < 0.8 && Math.abs(z - middle.z) < 0.8 && y < middle.y + 2.9 && !immune(victim)) kind.hit(victim);
  }
}

// ------------------------------------------------------------------------------------------------ Der Takt
/** Zustände der Stacheln (Zustand aus, Zustand draußen). */
let spikes;
function impale(victim) {
  if (!immune(victim) && trapHurt(victim, 3)) effect(victim, "slowness", 25, 1);
}
function run(dungeon, layout, now) {
  const { dimension, corner } = dungeon, silent = dungeon.has(DungeonBane.SILENT_TRAPS), at = local => ({ x: corner.x + local.x, y: local.y, z: corner.z + local.z });
  if (layout.type === Type.SPIKE_FIELD || layout.type === Type.CORRIDOR) {
    if (now % 2 === 0 && (layout.type === Type.SPIKE_FIELD ? now % 8 === 0 : now % 60 === 0 || now % 60 === 26 || layout.fresh === undefined)) {
      layout.fresh = true;
      const step = now >> 3;
      let any = false;
      for (const local of layout.spikes) {
        const out = layout.type === Type.CORRIDOR ? now % 60 < 25 : floorMod(local.x + local.z - step, 6) < 2, block = dimension.getBlock(at(local));
        if (block?.typeId !== SPIKES || block.permutation.getState("kaw:extended") === out) continue;
        spikes ??= [block.permutation.withState("kaw:extended", false), block.permutation.withState("kaw:extended", true)];
        block.setPermutation(spikes[+out]);
        any ||= out;
      }
      if (any && !silent) sound(dimension, "IRON_TRAPDOOR_OPEN", at({ x: (layout.x0 + layout.x1) / 2, y: layout.y0, z: (layout.z0 + layout.z1) / 2 }), { volume: 0.35, pitch: 0.6 });
    }
    if (now % 4 === 0) {
      const middle = at({ x: (layout.x0 + layout.x1) / 2, y: layout.y0, z: (layout.z0 + layout.z1) / 2 });
      for (const victim of victims(dungeon, middle, (layout.x1 - layout.x0 + layout.z1 - layout.z0) / 2 + 2)) {
        const block = dimension.getBlock(victim.location);
        if (block?.typeId === SPIKES && block.permutation.getState("kaw:extended")) impale(victim);
      }
    }
  } else if (layout.type === Type.VENTS && now % 4 === 0) {
    const beat = now % VENT_PERIOD;
    for (const local of layout.ventsA) if (beat < 30 || beat >= 70) vent(dungeon, at(local), beat >= 70, silent, now);
    for (const local of layout.ventsB) if (beat >= 30 && beat < 70) vent(dungeon, at(local), beat < 40, silent, now);
  } else if (layout.type === Type.PIT) {
    for (const player of dungeon.party) {
      if (!player.isOnGround) continue;
      const { x, y, z } = player.location, below = { x: Math.floor(x), y: Math.floor(y - 0.1), z: Math.floor(z) };
      if (below.y === layout.y0 - 1 && layout.crumble.some(c => c.x + corner.x === below.x && c.z + corner.z === below.z)) crumble(dungeon, below, now + CRUMBLE.delay, now + CRUMBLE.delay + CRUMBLE.back);
    }
  }
  if (!layout.darts.length) return;
  let volley = false;
  if (layout.plate) {
    const plate = at(layout.plate), key = `${dungeon.index} ${layout.room}`;
    for (const player of dungeon.party) {
      const { x, y, z } = player.location;
      if (Math.floor(x) !== plate.x || Math.floor(z) !== plate.z || Math.abs(y - plate.y) > 0.6 || now - (volleys.get(key) ?? -100) < DART_PERIOD) continue;
      volleys.set(key, now);
      volley = true;
      if (!silent) sound(dimension, "STONE_PRESSURE_PLATE_CLICK_ON", plate, { volume: 0.6, pitch: 0.6 });
    }
  }
  for (const dart of layout.darts) if (volley || (now + dart.phase) % DART_PERIOD < 2) shoot(dungeon, at(dart.pos), dart.facing, silent);
}

every(2, () => {
  const now = gameTime() & ~1;
  if (crumbling.size) crumbleTick(now);
  for (const dungeon of allDungeons()) {
    const { people } = dungeon;
    if (!people.length || dungeon.collapsed) continue;
    // die Räume um jeden Spieler: sein eigener und die Nachbarn auf seiner Ebene
    const active = new Set();
    for (const player of people) {
      const floor = DungeonRealm.floorOf(player.location.y + 0.1), cell = DungeonRealm.cell(dungeon.index, player.location.x, player.location.z);
      if (floor < 0 || !cell) continue;
      for (let i = -1; i <= 1; i++) for (let j = -1; j <= 1; j++) {
        const room = dungeon.plan.roomAt(floor, cell[0] + i, cell[1] + j);
        if (room && (room.kind.name() === "TRAP" || room.kind.name() === "PASSAGE") && dungeon.built(room)) active.add(room);
      }
    }
    for (const room of active) {
      const layout = layoutOf(dungeon, room);
      if (layout) run(dungeon, layout, now);
    }
  }
}, "Fallen");
/** Pfeile aus der Wand treffen wie eine Falle, nicht wie ein Schütze. */
world.afterEvents.projectileHitEntity.subscribe(({ projectile }) => projectile?.isValid && projectile.hasTag("kaw_trap_arrow") && projectile.remove());

// ------------------------------------------------------------------------------------------------ Fallen sehen
const COLOR = { spikes: 0xff3b30, darts: 0xff9f0a, vents: 0xbf5af2, crumble: 0xffd60a };
/** Alle Fallen um jemanden: [{ at, color }] */
export function trapsNear(dungeon, player, radius) {
  const out = [], { corner, plan } = dungeon, { x, y, z } = player.location, floor = DungeonRealm.floorOf(y + 0.1), cell = DungeonRealm.cell(dungeon.index, x, z);
  if (floor < 0 || !cell) return out;
  const add = (p, dx, dy, dz, color) => {
    const at = { x: corner.x + p.x + dx, y: p.y + dy, z: corner.z + p.z + dz };
    if ((at.x - x) ** 2 + (at.y - y) ** 2 + (at.z - z) ** 2 <= radius * radius) out.push({ at, color });
  };
  const reach = Math.ceil(radius / DungeonRealm.CELL) + 1, seen = new Set();
  for (let i = -reach; i <= reach; i++) for (let j = -reach; j <= reach; j++) {
    const room = plan.roomAt(floor, cell[0] + i, cell[1] + j);
    if (!room || seen.has(room)) continue;
    seen.add(room);
    const layout = layoutOf(dungeon, room);
    if (!layout) continue;
    for (const p of layout.spikes) add(p, 0.5, 0.2, 0.5, COLOR.spikes);
    for (const d of layout.darts) add(d.pos, 0.5 + d.facing.x * 0.62, 0.45, 0.5 + d.facing.z * 0.62, COLOR.darts);
    for (const p of [...layout.ventsA, ...layout.ventsB]) add(p, 0.5, 1.08, 0.5, COLOR.vents);
    for (const p of layout.crumble) add(p, 0.5, 1.06, 0.5, COLOR.crumble);
    if (layout.plate) add(layout.plate, 0.5, 0.12, 0.5, COLOR.darts);
  }
  return out;
}
/** Seelenglocke und Fallenfinder-Amulett: Die Fallen ringsum leuchten auf. */
on("reveal_traps", ({ player, ticks = 200, radius = 24 }) => {
  const dungeon = allDungeons().find(d => d.contains(player));
  if (!dungeon) return;
  for (let k = 0; k < ticks; k += 20) system.runTimeout(() => {
    if (player.isValid) for (const { at, color } of trapsNear(dungeon, player, radius).slice(0, 60)) particle(player, "dust", at, { color, size: 1.1 });
  }, k);
});
