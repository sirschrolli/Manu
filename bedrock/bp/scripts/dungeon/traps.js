// Der Takt der Fallen: Stachelfelder in Wellen, Pfeilschlitze in den Mauern, Düsen in zwei Gruppen, Platten, die über einer Grube wegbrechen. Wo sie
// liegen, folgt aus dem Grundriss (DungeonTraps.layout); sie arbeiten nur, solange jemand in der Nähe ist.
import { ask } from "../core/bus.js";
import { gameTime } from "../core/clock.js";
import { alive, effect, hurt } from "../core/combat.js";
import { particle, sound } from "../core/fx.js";
import { stat } from "../core/stats.js";
import { every } from "../core/time.js";
import { chill } from "../mobs/frost.js";
import { onEmpty } from "./construction.js";
import { dart } from "./darts.js";
import { floorMod } from "./java.js";
import { DungeonBane } from "./generated/bane.js";
import { DungeonPlan_Kind as Kind, DungeonRealm } from "./generated/plan.js";
import { DungeonTraps, DungeonTraps_Type as Type } from "./generated/rooms.js";
import { visited } from "./record.js";
import { TAG } from "./tags.js";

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
onEmpty(({ index }) => void (layouts.delete(index), watched.delete(index)));

/** Schaden einer Falle; Talente und Schmuck lassen weniger davon durch (oder nichts). */
export function trapHurt(victim, amount, cause = "contact", death = "dungeon_trap") {
  const factor = victim.typeId === "minecraft:player" ? ask("trap_factor", { player: victim }, 1) : 1;
  return factor > 0 && hurt(victim, amount * factor, undefined, cause, { death });
}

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
  // (wer mit ihr in die Grube stürzte und starb, ist jetzt daheim, und hier ist nichts mehr geladen: Sie kommt wieder, sobald jemand zurückkehrt)
  if (!dimension.isChunkLoaded(at)) return dungeon.collapsed;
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
  if (dart(dimension, from, facing) && !silent) sound(dimension, "DISPENSER_LAUNCH", from, { volume: 0.5, pitch: 1.4 });
}
/** Was aus den Düsen kommt, je Art: wie es aussieht (Teilchen, Angaben dazu), klingt und wirkt. */
const lift = (e, up) => (e.typeId === "minecraft:player" ? e.applyKnockback({ x: 0, z: 0 }, up) : e.applyImpulse({ x: 0, y: up, z: 0 }));
const VENT = {
  crypt: { look: ["dust", { color: 0x6fa83a, size: 1.6 }], sound: "SOUL_ESCAPE", hit: e => { effect(e, "poison", 80, 1); trapHurt(e, 1); } },
  forge: { look: ["flame"], sound: "BLAZE_SHOOT", hit: e => { e.setOnFire(4, true); trapHurt(e, 2); } },
  ice: { look: ["snowflake"], sound: "POWDER_SNOW_BREAK", hit: e => { chill(e, 40, 60); effect(e, "slowness", 60, 2); trapHurt(e, 2); } },
  sunken: { look: ["cloud"], sound: "FIRE_EXTINGUISH", hit: e => { if (trapHurt(e, 2)) lift(e, 0.9); } },
  tomb: { look: ["block", { block: "minecraft:sand" }], sound: "SAND_BREAK", hit: e => { effect(e, "blindness", 50); trapHurt(e, 2); } },
  nest: { look: ["item_cobweb"], sound: "kingdomsatwar:entity.spiderling.ambient", hit: e => { effect(e, "slowness", 60, 3); effect(e, "poison", 40); trapHurt(e, 1); } },
  fungal: { look: ["dust", { color: 0x9a7a4a, size: 1.6 }], sound: "PUFFER_FISH_BLOW_OUT", hit: e => { effect(e, "nausea", 120); effect(e, "slowness", 50, 1); trapHurt(e, 1); } },
  clockwork: { look: ["cloud"], sound: "LAVA_EXTINGUISH", hit: e => { if (trapHurt(e, 2)) { effect(e, "weakness", 60); lift(e, 0.5); } } },
};
const immune = victim => victim.typeId === "minecraft:player" && ask("trap_factor", { player: victim }, 1) <= 0;
function vent(dungeon, at, warn, silent, now, bodies) {
  const kind = VENT[dungeon.theme.id()], middle = { x: at.x + 0.5, y: at.y + 1.1, z: at.z + 0.5 };
  const [look, more] = kind.look;
  if (warn) return particle(dungeon.dimension, look === "flame" ? "smoke" : look, middle, { count: 2, spread: 0.15, speed: 0.01, ...more });
  particle(dungeon.dimension, look, { ...middle, y: middle.y + 1 }, { count: 8, spread: { x: 0.15, y: 0.8, z: 0.15 }, speed: 0.02, ...more });
  if (!silent && now % 8 === 0) sound(dungeon.dimension, kind.sound, middle, { volume: 0.4, pitch: 0.8 + Math.random() * 0.3 });
  for (const { entity, at: { x, y, z } } of bodies) if (Math.abs(x - middle.x) < 0.8 && Math.abs(z - middle.z) < 0.8 && y < middle.y + 2.9 && y > middle.y - 2 && !immune(entity)) kind.hit(entity);
}

// ------------------------------------------------------------------------------------------------ Der Takt
/** Zustände der Stacheln (Zustand aus, Zustand draußen). */
let spikes;
/** Wer auf ausgefahrenen Stacheln steht: verletzt und gebremst (mit Fallengespür an den Stiefeln bremsen sie nicht). */
export function impale(victim) {
  if (!immune(victim) && trapHurt(victim, 3) && !(victim.typeId === "minecraft:player" && stat(victim, "ench_trap_sense"))) effect(victim, "slowness", 25, 1);
}
/** Fährt diese Stacheln aus oder ein; gibt die Orte zurück, an denen wirklich welche stehen. */
function raise({ dimension, corner }, list, out) {
  return list.map(({ x, y, z }) => ({ x: corner.x + x, y, z: corner.z + z })).filter(at => {
    const block = dimension.getBlock(at);
    if (block?.typeId !== SPIKES) return false;
    spikes ??= [block.permutation.withState("kaw:extended", false), block.permutation.withState("kaw:extended", true)];
    if (block.permutation.getState("kaw:extended") !== out) block.setPermutation(spikes[+out]);
    return true;
  });
}
/**
 * Eine Welle rückt um eine Reihe weiter: Sechs Reihen wechseln sich ab, zwei davon sind draußen. Angefasst werden nur die zwei Reihen, die sich ändern –
 * alle nachgesehen wird, wenn gerade niemand hier war, und sonst jede halbe Minute.
 */
function wave({ dimension, corner }, layout, step) {
  const out = r => floorMod(r - step, 6) < 2;
  if (layout.step !== step - 1 || step % 64 === 0) {
    layout.rows = Array.from({ length: 6 }, (_, r) => raise({ dimension, corner }, layout.spikes.filter(local => floorMod(local.x + local.z, 6) === r), out(r)));
  } else {
    for (const r of [floorMod(step + 1, 6), floorMod(step + 5, 6)]) for (const at of layout.rows[r]) dimension.setBlockPermutation(at, spikes[+out(r)]);
  }
  layout.step = step;
  return layout.rows.some((row, r) => out(r) && row.length);
}
const inside = ({ x0, x1, y0, z0, z1 }, { corner }, { x, y, z }) => x > corner.x + x0 - 0.4 && x < corner.x + x1 + 1.4 && z > corner.z + z0 - 0.4 && z < corner.z + z1 + 1.4 && y > y0 - 3 && y < y0 + 5;
function run(dungeon, layout, now, bodies) {
  const { dimension, corner } = dungeon, silent = dungeon.has(DungeonBane.SILENT_TRAPS), at = local => ({ x: corner.x + local.x, y: local.y, z: corner.z + local.z });
  if (layout.type === Type.SPIKE_FIELD || layout.type === Type.CORRIDOR) {
    let any = false;
    if (layout.type === Type.CORRIDOR) {
      const out = now % 60 < 25;
      if (layout.out !== out) any = raise(dungeon, layout.spikes, (layout.out = out)).length > 0 && out;
    } else if (now % 8 === 0) any = wave(dungeon, layout, now >> 3);
    if (any && !silent) sound(dimension, "IRON_TRAPDOOR_OPEN", at({ x: (layout.x0 + layout.x1) / 2, y: layout.y0, z: (layout.z0 + layout.z1) / 2 }), { volume: 0.35, pitch: 0.6 });
    if (now % 4 === 0) {
      for (const { entity, at: place } of bodies) {
        const block = inside(layout, dungeon, place) ? dimension.getBlock(place) : undefined;
        if (block?.typeId === SPIKES && block.permutation.getState("kaw:extended")) impale(entity);
      }
    }
  } else if (layout.type === Type.VENTS && now % 4 === 0) {
    const beat = now % VENT_PERIOD, near = bodies.filter(body => inside(layout, dungeon, body.at));
    for (const local of layout.ventsA) if (beat < 30 || beat >= 70) vent(dungeon, at(local), beat >= 70, silent, now, near);
    for (const local of layout.ventsB) if (beat >= 30 && beat < 70) vent(dungeon, at(local), beat < 40, silent, now, near);
  } else if (layout.type === Type.PIT) {
    for (const { entity, at: { x, y, z } } of bodies) {
      const below = { x: Math.floor(x), y: Math.floor(y - 0.1), z: Math.floor(z) };
      if (entity.typeId !== "minecraft:player" || below.y !== layout.y0 - 1 || !layout.crumble.some(c => c.x + corner.x === below.x && c.z + corner.z === below.z) || !entity.isOnGround) continue;
      crumble(dungeon, below, now + CRUMBLE.delay, now + CRUMBLE.delay + CRUMBLE.back);
    }
  }
  if (!layout.darts.length) return;
  let volley = false;
  if (layout.plate) {
    const plate = at(layout.plate), key = `${dungeon.index} ${layout.room}`;
    for (const { entity, at: { x, y, z } } of bodies) {
      if (Math.floor(x) !== plate.x || Math.floor(z) !== plate.z || Math.abs(y - plate.y) > 0.6 || entity.typeId !== "minecraft:player" || now - (volleys.get(key) ?? -100) < DART_PERIOD) continue;
      volleys.set(key, now);
      volley = true;
      if (!silent) sound(dimension, "STONE_PRESSURE_PLATE_CLICK_ON", plate, { volume: 0.6, pitch: 0.6 });
    }
  }
  for (const dart of layout.darts) if (volley || (now + dart.phase) % DART_PERIOD < 2) shoot(dungeon, at(dart.pos), dart.facing, silent);
}

/** Dungeon -> { key: wo alle stehen, until, list: die Fallen ringsum }: neu gesucht wird nur, wenn jemand ein anderes Feld betritt – und jede Sekunde, denn es entstehen noch Räume. */
const watched = new Map();
function trapsAround(dungeon, people, now) {
  let key = "";
  const cells = [];
  for (const player of people) {
    const at = player.location, cell = DungeonRealm.cell(dungeon.index, at.x, at.z);
    if (!cell) continue;
    cells.push([at, cell]);
    key += `${cell[0]} ${cell[1]} ${at.y >> 2} `;
  }
  const old = watched.get(dungeon.index);
  if (old?.key === key && old.until > now) return old.list;
  const rooms = new Set();
  for (const [at, [ci, cj]] of cells) {
    const floor = dungeon.floorOf(at);
    if (floor < 0) continue;
    const beside = (i, j) => dungeon.plan.roomAt(floor, ci + i, cj + j), here = beside(0, 0);
    for (let i = -1; i <= 1; i++) for (let j = -1; j <= 1; j++) {
      // (über Eck führt keine Tür, außer aus demselben großen Raum: Dorthin sieht niemand, und jede Welle zeichnet jedem Gerät den Raum neu)
      if (i && j && beside(i, 0) !== here && beside(0, j) !== here) continue;
      const room = beside(i, j);
      if (room && (room.kind === Kind.TRAP || room.kind === Kind.PASSAGE) && dungeon.built(room)) rooms.add(room);
    }
  }
  const list = [...rooms].map(room => layoutOf(dungeon, room)).filter(layout => layout);
  watched.set(dungeon.index, { key, until: now + 20, list });
  return list;
}
/** Wen die Fallen treffen könnten, samt Ort: die Spieler, alle zwölf Ticks auch die Gegner in ihrer Nähe (öfter tut ihnen ohnehin nichts weh). */
function bodiesOf(dungeon, now) {
  const found = new Map(dungeon.party.map(entity => [entity.id, { entity, at: entity.location }]));
  if (now % 12 === 0) for (const { at } of [...found.values()]) for (const entity of dungeon.dimension.getEntities({ location: at, maxDistance: 26, tags: [TAG.mob] })) if (!found.has(entity.id) && alive(entity)) found.set(entity.id, { entity, at: entity.location });
  return [...found.values()];
}

every(2, () => {
  const now = gameTime() & ~1;
  if (crumbling.size) crumbleTick(now);
  for (const dungeon of visited()) {
    if (dungeon.collapsed) continue;
    const list = trapsAround(dungeon, dungeon.people, now);
    if (!list.length) continue;
    const bodies = bodiesOf(dungeon, now);
    for (const layout of list) {
      try {
        run(dungeon, layout, now, bodies);
      } catch (error) {
        // (ein Raum am Rand, dessen Gegend gerade geht: Beim nächsten Blick werden alle Reihen nachgesehen)
        layout.step = layout.out = undefined;
        if (!/unloaded/i.test(String(error))) throw error;
      }
    }
  }
}, "Fallen");

// ------------------------------------------------------------------------------------------------ Fallen sehen
const COLOR = { spikes: 0xff3b30, darts: 0xff9f0a, vents: 0xbf5af2, crumble: 0xffd60a };
/** Alle Fallen um jemanden: [{ at, color }] (gezeigt werden sie in signs.js) */
export function trapsNear(dungeon, player, radius) {
  const out = [], { corner, plan } = dungeon, { x, y, z } = player.location, floor = dungeon.floorOf(player.location), cell = DungeonRealm.cell(dungeon.index, x, z);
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
