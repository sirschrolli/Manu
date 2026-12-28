// Was Belagerungswaffen anrichten: Einschläge von Steinkugel und Brocken (Mauerwerk zerspringt, Wesen werden fortgeschleudert), Bolzen, die durch bis zu drei
// Gegner schlagen, und die Stöße des Rammbocks gegen Tore, Türen und Gitter (Java: siege/SiegeImpacts).
//
// Heil bleibt: die Siedlungen der Spieler, der Siegelkreis, das Reichsbanner hinter dem Thron einer Burg, Kampfwelten und Blöcke, die fester sind als der Stein.
// Es gibt keine Kettenreaktionen (TNT zerspringt nur), und Spielleiter können den Schaden an Blöcken ganz abstellen (`rules().blocks`).
import { emit } from "../../core/bus.js";
import { alive, hurt, players, push } from "../../core/combat.js";
import { particle, sound } from "../../core/fx.js";
import { LOCKED } from "../../core/locked.js";
import { book } from "../../core/store.js";
import { mountBelow } from "../../core/riding.js";
import { worldOption } from "../../core/world_options.js";
import { FIRM, PROOF } from "../../data/siege.js";
import { placesNear } from "../../world/places.js";
import { allTowns, townHere } from "../links.js";
import { allied, kindOf, sideOf } from "../sides.js";
import { SIEGE, typeOf } from "./types.js";

const store = book("kaw:siege", () => ({ blocks: true }));
export const rules = () => store.data;
export const setBlocks = on => {
  store.data.blocks = on;
  store.touch();
};
/** Schicken Reiche, mit denen man im Krieg liegt, Heerhaufen gegen die Siedlung? (Java: Einstellung `realmRaids`) */
export const setRaids = on => {
  store.data.raids = on;
  store.touch();
};
worldOption("siegeBlockDamage", { order: 40, value: true, read: () => rules().blocks, write: setBlocks });
worldOption("realmRaids", { order: 50, value: true, read: () => rules().raids !== false, write: setRaids });
const proof = new Set([...PROOF, LOCKED]), WORLDS = new Set(["minecraft:overworld", "minecraft:nether", "minecraft:the_end", "kingdomsatwar:shadow_world", "kingdomsatwar:fae_realm", "kingdomsatwar:the_void", "kingdomsatwar:the_abyss"]);
const gap = (a, b) => Math.hypot(a.x - b.x, a.y - b.y, a.z - b.z);

// ------------------------------------------------------------------------------------------------ Schutz
/** Was rund um diese Stelle heil bleibt: `ort` -> wahr – oder nichts, wenn hier gar nichts zu Bruch gehen darf. */
export function protection(dimension, at) {
  if (!rules().blocks || !WORLDS.has(dimension.id)) return undefined;
  let standard;
  for (const place of placesNear(dimension, at, 80)) {
    if (place.kind === "seal_circle" && Math.hypot(place.x - at.x, place.z - at.z) < 48) return undefined;
    if (place.kind === "realm_castle") standard = place.anchor("standard");
  }
  const towns = allTowns().length > 0;
  return p => !!standard && Math.hypot(p.x - standard.x, p.y - standard.y - 1, p.z - standard.z) <= 3.5 || towns && !!townHere(dimension.id, p);
}
export const breakable = (block, firm) => !!block && !block.isAir && !block.isLiquid && !proof.has(block.typeId) && (FIRM[block.typeId] ?? 0) <= firm;
/** Zerschlägt einen Block: laut (mit Bruchgeräusch und Splittern) oder leise; `drop`: Es bleibt etwas übrig. Truhen verlieren nie ihren Inhalt. */
export function smash(block, loud, drop) {
  const { dimension, location: { x, y, z }, typeId } = block, full = block.getComponent("minecraft:inventory");
  if (loud || drop || full) {
    dimension.runCommand(`setblock ${x} ${y} ${z} air ${drop || full ? "destroy" : "replace"}`);
    if (!(drop || full)) sound(dimension, "random.break", { x, y, z }, { volume: 0.5, pitch: 0.7 });
  } else block.setType("minecraft:air");
  if (!drop && !full) particle(dimension, "block", { x: x + 0.5, y: y + 0.5, z: z + 0.5 }, { block: typeId, count: 8, spread: 0.3, speed: 0.1 });
}

/** Trifft das eigene Leute? Der Schütze, die Seinen und seine Geräte bleiben verschont. */
export function friendly(shot, victim) {
  if (victim.id === shot.by?.id || victim.id === shot.engine) return true;
  const type = typeOf(victim);
  if (type) return !!shot.side.lord && victim.getDynamicProperty("kaw:siege_owner") === shot.side.lord;
  if (mountBelow(victim)?.id === shot.engine) return true;
  return allied(shot.side, sideOf(victim));
}
/** Schaden an einem Gerät (Bretter splittern, Pfeile bleiben stecken – siehe engine.js). */
export const wreck = { hurt: () => undefined };

/** Die Erde bebt für alle in der Nähe. */
function quake(dimension, at, strength, ticks, range) {
  for (const player of players(dimension, at, range)) player.camera.addShake({ type: "Rotational", intensity: Math.max(0.02, strength * 0.35 * (1 - gap(player.location, at) / range)), duration: ticks / 20 });
}

// ------------------------------------------------------------------------------------------------ Steinkugel und Brocken
/** `shot`: { type, side, by, engine }, `dir`: Flugrichtung, `direct`: wen er selbst getroffen hat. Gibt die Zahl der zerschlagenen Blöcke zurück. */
export function stone(dimension, shot, at, dir, direct) {
  const { type } = shot, heavy = type.id === "trebuchet";
  for (const e of dimension.getEntities({ location: at, maxDistance: type.blast + 2.5 })) {
    if (!e.isValid || e.typeId === "kingdomsatwar:siege_projectile" || friendly(shot, e)) continue;
    const { center, extent } = e.getAABB(), d = Math.hypot(Math.max(0, Math.abs(at.x - center.x) - extent.x), Math.max(0, Math.abs(at.y - center.y) - extent.y), Math.max(0, Math.abs(at.z - center.z) - extent.z));
    if (d > type.blast) continue;
    const near = Math.max(0.3, Math.min(1, 1 - d / type.blast * 0.7)), damage = type.damage * near * (e.id === direct?.id ? 1.25 : 1);
    if (typeOf(e)) {
      wreck.hurt(e, damage * 1.5);
      continue;
    }
    if (!e.getComponent("minecraft:health") || !alive(e) || kindOf(e).inanimate) continue;
    hurt(e, damage, shot.by, "blockExplosion", { death: "siege_stone" });
    push(e, at, (heavy ? 2.4 : 1.7) * near, (heavy ? 0.5 : 0.35) * near);
  }
  const broken = breach(dimension, shot, at, dir);
  // Krach, Staub und Splitter
  sound(dimension, "random.explode", at, { volume: heavy ? 1.6 : 0.9, pitch: heavy ? 1.05 : 1.4 });
  sound(dimension, "dig.stone", at, { volume: heavy ? 3 : 2, pitch: 0.5 });
  sound(dimension, "random.anvil_land", at, { volume: heavy ? 0.8 : 0.5, pitch: 0.5 });
  // (was getroffen wurde und die Brocken der Kugel selbst)
  particle(dimension, "block", at, { block: broken.struck ?? "minecraft:cobblestone", count: heavy ? 70 : 40, spread: { x: 0.6, y: 0.5, z: 0.6 }, speed: 0.25 });
  particle(dimension, "block", at, { block: "minecraft:cobblestone", count: heavy ? 30 : 16, spread: 0.4, speed: 0.3 });
  particle(dimension, "poof", at, { count: heavy ? 30 : 16, spread: { x: 0.8, y: 0.4, z: 0.8 }, speed: 0.05 });
  particle(dimension, "campfire_cosy_smoke", { ...at, y: at.y + 0.3 }, { count: heavy ? 8 : 4, spread: { x: 0.8, y: 0.3, z: 0.8 }, speed: 0.01 });
  if (heavy || broken.n) particle(dimension, "explosion", at, { count: heavy ? 2 : 1, spread: 0.3 });
  quake(dimension, at, heavy ? 0.9 : 0.45, heavy ? 14 : 8, heavy ? 28 : 16);
  if (broken.n) emit("wall_struck", { dimension, at, dir, side: shot.side, gate: false });
  return broken.n;
}
/** Mauerwerk um den Einschlag zerspringt: { n, struck } */
function breach(dimension, { type }, at, dir) {
  const core = { x: at.x + dir.x * 0.6, y: at.y + dir.y * 0.6, z: at.z + dir.z * 0.6 }, r = Math.ceil(type.breaks), list = [];
  let struck;
  try {
    struck = dimension.getBlock({ x: at.x + dir.x * 0.3, y: at.y + dir.y * 0.3, z: at.z + dir.z * 0.3 });
    struck = struck && !struck.isAir ? struck.typeId : undefined;
    const spared = protection(dimension, at);
    if (!spared) return { n: 0, struck };
    for (let x = -r; x <= r; x++) for (let y = -r; y <= r; y++) for (let z = -r; z <= r; z++) {
      const p = { x: Math.floor(core.x) + x, y: Math.floor(core.y) + y, z: Math.floor(core.z) + z }, d = gap({ x: p.x + 0.5, y: p.y + 0.5, z: p.z + 0.5 }, core);
      if (d <= type.breaks - Math.random() * 0.6) list.push([d, p]);
    }
    list.sort((a, b) => a[0] - b[0]);
    let n = 0;
    for (const [, p] of list) {
      const block = dimension.getBlock(p);
      if (!breakable(block, type.firm) || spared(p)) continue;
      struck ??= block.typeId;
      smash(block, n < 6, Math.random() < 0.3);
      n++;
    }
    return { n, struck };
  } catch {
    return { n: 0, struck };                                              // am Rand des Geladenen
  }
}

// ------------------------------------------------------------------------------------------------ Bolzen
const SHATTERS = /glass|^minecraft:ice$|leaves/;
/** Zerspringt dieser Block unter einem Bolzen (Glas, Eis, Laub)? Dann fliegt er weiter. */
export const shatters = block => !!block && SHATTERS.test(block.typeId);
/** Ein Bolzen trifft ein Wesen; falsch: Er fliegt an einem der Seinen vorbei. */
export function bolt(shot, target, v) {
  if (friendly(shot, target)) return false;
  const speed = Math.hypot(v.x, v.y, v.z) || 1, damage = SIEGE.ballista.damage * Math.max(0.5, Math.min(1.2, speed / SIEGE.ballista.max)), at = target.getAABB().center, { dimension } = target;
  if (typeOf(target)) wreck.hurt(target, damage * 1.5);
  else if (hurt(target, damage, shot.by, "projectile", { death: "ballista_bolt" }) && alive(target)) push(target, { x: at.x - v.x, y: at.y, z: at.z - v.z }, 2, 0.25);
  sound(dimension, "item.trident.hit", at, { volume: 1.4, pitch: 0.7 });
  sound(dimension, "game.player.attack.critical", at, { volume: 1, pitch: 0.8 });
  particle(dimension, "crit", at, { count: 12, spread: 0.3, speed: 0.3 });
  return true;
}

// ------------------------------------------------------------------------------------------------ Rammbock
/** Wie viele Stöße dieser Block aushält (0: dem Rammbock gewachsen – Mauerwerk ist Sache der Wurfmaschinen). */
export function ramHits({ typeId }) {
  const id = typeId.slice(typeId.indexOf(":") + 1);
  if (id === "iron_door" || /_wall$|cobblestone_wall/.test(id)) return 4;
  if (/trapdoor/.test(id)) return /iron|copper/.test(id) ? 3 : 1;
  if (/door$/.test(id)) return /copper/.test(id) ? 3 : 2;
  if (/^(iron|.*copper)_bars$|portcullis|_grate$/.test(id)) return 3;
  if (/fence|chain$/.test(id)) return 2;
  if (/glass/.test(id)) return 1;
  if (/_log$|_wood$|stripped_|_stem$|_hyphae$/.test(id)) return 4;
  if (/planks|(oak|spruce|birch|jungle|acacia|dark_oak|mangrove|cherry|bamboo|crimson|warped|pale_oak|wooden|enderwood|ancient)_(double_)?(slab|stairs)/.test(id)) return 3;
  return 0;
}
/** Die Blöcke vor dem Widderkopf: drei breit, drei hoch. */
export function ahead(dimension, head, dir, wide = 1) {
  const out = [];
  for (let h = -1; h <= 1; h++) {
    for (let l = -wide; l <= wide; l++) {
      const block = dimension.getBlock({ x: head.x + dir.x * 0.55 - dir.z * l, y: head.y + h, z: head.z + dir.z * 0.55 + dir.x * l });
      if (block && !block.isAir && !block.isLiquid) out.push([block, !h && !l]);
    }
  }
  return out;
}
/** Der Widder schlägt zu. `blow(block, anteil)` merkt sich die Schläge und gibt wahr zurück, wenn der Block bricht. */
export function ram(dimension, shot, head, dir, blow) {
  for (const e of dimension.getEntities({ location: { x: head.x + dir.x * 0.6, y: head.y - 0.8, z: head.z + dir.z * 0.6 }, maxDistance: 1.9 })) {
    if (!e.isValid || friendly(shot, e)) continue;
    if (typeOf(e)) wreck.hurt(e, 14);
    else if (e.getComponent("minecraft:health") && alive(e) && hurt(e, SIEGE.battering_ram.damage, shot.by, undefined, { death: "battering_ram" })) push(e, { x: e.location.x - dir.x, y: 0, z: e.location.z - dir.z }, 2.6, 0.35);
  }
  const hit = { x: head.x + dir.x * 0.5, y: head.y, z: head.z + dir.z * 0.5 }, spared = protection(dimension, head);
  let struck, thud, broke = 0;
  for (const [block, middle] of ahead(dimension, head, dir)) {
    if (!struck || middle) struck = block.typeId;
    const hits = ramHits(block);
    if (!hits || !spared || !breakable(block, 1199) || spared(block.location)) continue;
    thud = /iron|copper|chain|portcullis/.test(block.typeId) ? "entity.zombie.attack_iron_door" : "mob.zombie.wood";
    if (blow(block, 1 / hits)) {
      smash(block, true, true);
      broke++;
    }
  }
  if (!struck) {
    sound(dimension, "SoundEvents.PLAYER_ATTACK_SWEEP", hit, { volume: 1, pitch: 0.5 });
    return { broke, struck };
  }
  sound(dimension, thud ?? "random.anvil_land", hit, { volume: thud ? 1.4 : 0.7, pitch: thud ? 0.7 : 0.45 });
  if (broke) sound(dimension, "mob.zombie.woodbreak", hit, { volume: 1.4, pitch: 0.8 });
  particle(dimension, "block", hit, { block: struck, count: 24, spread: { x: 0.5, y: 0.6, z: 0.5 }, speed: 0.15 });
  particle(dimension, "poof", hit, { count: 6, spread: 0.4, speed: 0.02 });
  quake(dimension, hit, 0.35, 6, 10);
  if (broke) emit("wall_struck", { dimension, at: hit, dir, side: shot.side, gate: true });
  return { broke, struck };
}
