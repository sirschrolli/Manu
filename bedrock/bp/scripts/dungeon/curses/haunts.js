// Was einem im Dungeon folgt: Trugbilder, die bei Berührung zerstieben, der Verfolger, der eigene Schatten, der diebische Kobold, das Irrlicht und
// die Schatten im Rücken.
import { system, world } from "@minecraft/server";
import { hand } from "../../core/coins.js";
import { alive } from "../../core/combat.js";
import { onDamage } from "../../core/damage.js";
import { particle, sound } from "../../core/fx.js";
import { guard, later, report } from "../../core/time.js";
import { lock, unlock } from "../../core/vault.js";
import { standNear } from "../../core/walk.js";
import { bane, visitOf } from "../banes.js";
import { DungeonPlan_Kind as Kind } from "../generated/plan.js";
import { boxOf } from "../floors.js";
import { shade } from "../mirror/fight.js";
import { cellOf, cellsBetween, distances, goalOf, waypoints } from "../paths.js";
import { visited } from "../record.js";
import { creature } from "../spots.js";
import { TAG } from "../tags.js";
import { hint } from "../words.js";
import { whisper } from "./senses.js";

const PURSUER = "kaw_pursuer", THIEF = "kaw_thief", WISP = "kaw_guide_wisp", SHADOW = "kaw_shadow_behind", HAUNTS = [PURSUER, THIEF, WISP, SHADOW];
const mid = (entity, up = 1) => ({ x: entity.location.x, y: entity.location.y + up, z: entity.location.z });
const far = (a, b) => Math.hypot(a.x - b.x, a.y - b.y, a.z - b.z);
/** Ein Wesen zerstiebt. */
function puff(entity) {
  if (!entity?.isValid) return;
  particle(entity.dimension, "poof", mid(entity), { count: 14, spread: { x: 0.25, y: 0.4, z: 0.25 }, speed: 0.02 });
  sound(entity.dimension, "ILLUSIONER_MIRROR_MOVE", entity.location, { volume: 0.6, pitch: 1.4 });
  entity.remove();
}
// Trugbilder und Schatten verletzen niemanden und zerstieben bei jedem Treffer; den Verfolger und das Irrlicht trifft nichts
onDamage("Trugbilder", 2, hit => {
  if (!visited().length) return;
  const { target, attacker } = hit, fake = entity => entity?.isValid && (entity.hasTag(TAG.phantom) || entity.hasTag(SHADOW));
  if (fake(target)) {
    hit.cancel = true;
    system.run(() => puff(target));
  } else if (fake(attacker)) hit.cancel = true;
  else if (target.hasTag(PURSUER) || target.hasTag(WISP)) {
    hit.cancel = true;
    if (target.hasTag(PURSUER) && attacker?.typeId === "minecraft:player") system.run(() => target.isValid && sound(target.dimension, "SOUL_ESCAPE", target.location, { volume: 0.8, pitch: 1.2 }));
  }
});
bane("PHANTOMS", { tick({ player, dungeon }) {
  for (const fake of dungeon.dimension.getEntities({ location: player.location, maxDistance: 2, tags: [TAG.phantom] })) puff(fake);
} });
const summoned = (dungeon, type, at, tag) => {
  const entity = dungeon.dimension.spawnEntity(type, at, { initialPersistence: true });
  entity.addTag(tag);
  return entity;
};

// ------------------------------------------------------------------------------------------------ Der Verfolger
/** So lange nach dem Betreten erscheint er, so lange bleibt er nach einem Treffer fort. */
const DELAY = 600, AWAY = 400;
bane("THE_PURSUER", {
  tick(visit) {
    const { player, dungeon, memo, since } = visit, now = system.currentTick, trail = (memo.trail ??= []);
    if (player.isOnGround && (now - (memo.stepped ?? -20)) >= 20) {
      memo.stepped = now;
      trail.push(player.location);
      if (trail.length > 30) trail.shift();
    }
    const hunter = memo.pursuer;
    if (!hunter?.isValid) {
      if (now - since < DELAY || now < (memo.back ?? 0) || trail.length < 12) return;
      const at = trail[0];
      memo.pursuer = summoned(dungeon, "kingdomsatwar:shade_stalker", at, PURSUER);
      const speed = memo.pursuer.getComponent("minecraft:movement");
      speed?.setCurrentValue(speed.defaultValue * 0.7);
      particle(dungeon.dimension, "squid_ink", { ...at, y: at.y + 1 }, { count: 20, spread: { x: 0.3, y: 0.6, z: 0.3 }, speed: 0.02 });
      sound(dungeon.dimension, "SOUL_ESCAPE", at, { pitch: 0.5 });
      return;
    }
    // abgehängt (oder eine Ebene tiefer): Er tritt wieder auf die Spur, ein gutes Stück hinter dem Spieler
    if ((far(hunter.location, player.location) > 40 || Math.abs(hunter.location.y - player.location.y) > 8) && far(trail[0], player.location) > 10) hunter.teleport(trail[0]);
  },
  suffered({ player, memo }, { attacker }) {
    if (!attacker?.isValid || !attacker.hasTag(PURSUER)) return;
    // er hat getroffen und zerfließt
    memo.back = system.currentTick + AWAY;
    particle(player.dimension, "squid_ink", mid(attacker), { count: 30, spread: { x: 0.3, y: 0.8, z: 0.3 }, speed: 0.03 });
    sound(player.dimension, "ENDERMAN_TELEPORT", attacker.location, { volume: 0.8, pitch: 0.5 });
    system.run(() => attacker.isValid && attacker.remove());
  },
  leave: ({ memo }) => puff(memo.pursuer),
});

// ------------------------------------------------------------------------------------------------ Der eigene Schatten
/** Wo in diesem Saal er dem Spieler gegenübertritt: jenseits der Mitte. */
export function facingSpot(dungeon, room, player, aside = 0) {
  const { x0, x1, z0, z1 } = boxOf(dungeon.index, room), { x, y, z } = player.location, cx = (x0 + x1) / 2 + 0.5, cz = (z0 + z1) / 2 + 0.5, dx = cx - x, dz = cz - z, long = Math.hypot(dx, dz);
  const ahead = long < 1 ? [0, 0] : [dx / long, dz / long];
  return standNear(dungeon.dimension, { x: cx + ahead[0] * 4 - ahead[1] * aside, y, z: cz + ahead[1] * 4 + ahead[0] * aside }, { to: 3, up: 2, down: 2 });
}
bane("DOPPELGANGER", { tick({ player, dungeon, memo }) {
  const room = dungeon.roomAt(player.location), halls = (memo.halls ??= new Set());
  if (room?.kind !== Kind.HALL || halls.has(room)) return;
  halls.add(room);
  const at = facingSpot(dungeon, room, player);
  if (at) shade(dungeon, player, at);
} });

// ------------------------------------------------------------------------------------------------ Langfinger
const FIRST = 1200, ESCAPE = 3000, AGAIN = 3600, THIEF_SPEED = 0.26, WISP_SPEED = 0.32;
/** So viel Leben hat der Kobold. */
const FRAIL = 6;
/** Ein Platz im Gepäck (nicht die Schnellleiste, nichts am Leib), aus dem er greift. */
function pocket(player) {
  const { container } = player.getComponent("minecraft:inventory"), full = [];
  for (let i = 9; i < container.size; i++) if (container.getItem(i)?.lockMode === "none") full.push(i);       // (Gebundenes, die Chronik, bekommt er nicht los)
  return full[Math.floor(Math.random() * full.length)];
}
/** Wohin er flieht: ans Ende der Ebene, das über die Gänge am weitesten vom Spieler liegt. */
function flee(dungeon, thief, player) {
  const floor = dungeon.floorOf(player.location), from = cellOf(dungeon, thief.location), danger = cellOf(dungeon, player.location);
  if (floor < 0 || !from || !danger) return [];
  const away = distances(dungeon, floor, danger), reach = distances(dungeon, floor, from);
  let best = from, score = -1;
  for (const [key, steps] of reach) {
    const [i, j] = key.split(" ").map(Number), room = dungeon.plan.roomAt(floor, i, j), worth = (away.get(key) ?? 99) * 4 + steps;
    if (!room || !dungeon.built(room) || room.kind === Kind.STAIRS || room.kind === Kind.LANDING || room.kind === Kind.SECRET || worth <= score) continue;
    [best, score] = [[i, j], worth];
  }
  return waypoints(dungeon, floor, cellsBetween(dungeon, floor, from, best), 1.6);
}
/**
 * Was er gerade hat, liegt zugleich als kleines Bauwerk in der Welt, und beim Bestohlenen steht, unter welchem Namen: Schließt die Welt mitten in der Flucht (ein
 * Update, ein Neustart) oder geht er selbst, bekommt er es beim Wiederkommen genau so zurück. (Java speichert den Kobold mit der Sache in der Hand.)
 * Es steckt dabei im Fach desselben Wesens, das auch den Inhalt der Rucksäcke bewahrt (hero/pack_store.js).
 */
const STOLEN = "kaw:diebesgut", KEEP = 3600, CARRIER = "kingdomsatwar:open_backpack";
const shelfOf = player => `${STOLEN}_${player.id.replace("-", "m")}_`, inside = entity => entity.getComponent("minecraft:inventory").container;
function deposit(player, loot, at) {
  const name = shelfOf(player) + Date.now().toString(36);
  let carrier;
  try {
    carrier = player.dimension.spawnEntity(CARRIER, at);
    inside(carrier).setItem(0, loot);
    lock(name, carrier);
    player.setDynamicProperty(STOLEN, name);
  } catch (error) {
    report("Diebesgut", error);
  } finally {
    if (carrier?.isValid) carrier.remove();
  }
}
/** Er hat es wieder, oder es ist endgültig fort. (Das Bauwerk bleibt noch drei Minuten liegen: Nach einem Absturz ist sein Gepäck älter als alles, was hier steht.) */
function settled(player) {
  const name = player.isValid && player.getDynamicProperty(STOLEN);
  if (!name) return;
  player.setDynamicProperty(STOLEN, undefined);
  later(KEEP, () => world.structureManager.delete(name), "Diebesgut vergessen");
}
/** Gibt ihm zurück, was noch für ihn aufgehoben ist. Ist das Land um ihn noch nicht ganz da, kommt nichts heraus: dann gleich noch einmal, zwanzig Sekunden lang. */
export function reclaim(player, tries = 20) {
  const name = player.isValid && player.getDynamicProperty(STOLEN);
  if (!name || visitOf(player)?.memo.loot) return undefined;
  let carrier, trouble = "kam nicht heraus";
  try {
    carrier = unlock(name, player.dimension, player.location, found => found.typeId === CARRIER);
  } catch (error) {
    trouble = error;
  }
  // (klappt es gar nicht, bleibt der Vermerk stehen: Beim nächsten Mal versucht er es wieder)
  if (!carrier) return void (tries > 0 ? later(20, () => reclaim(player, tries - 1), "Diebesgut") : report("Diebesgut", `${name}: ${trouble}`));
  const stack = inside(carrier).getItem(0);
  carrier.remove();
  settled(player);
  if (stack) hand(player, stack);
  return stack;
}
world.afterEvents.playerSpawn.subscribe(guard("Diebesgut", ({ player, initialSpawn }) => {
  if (!initialSpawn) return;
  // (schloss die Welt in den drei Minuten danach, liegt noch etwas da, das niemand mehr braucht)
  const name = player.getDynamicProperty(STOLEN), shelf = shelfOf(player);
  for (const id of world.structureManager.getWorldStructureIds()) if (id.startsWith(shelf) && id !== name) world.structureManager.delete(id);
  if (name) later(20, () => reclaim(player), "Diebesgut");
}));

/** Der Kobold greift zu; gibt ihn zurück (oder undefined: Es war nichts zu holen). */
export function steal(visit) {
  const { player, dungeon, memo } = visit, slot = pocket(player), now = system.currentTick;
  if (slot === undefined) return void (memo.thiefNext = now + 600);
  const { container } = player.getComponent("minecraft:inventory"), loot = container.getItem(slot), look = player.getViewDirection(), head = player.getHeadLocation();
  container.setItem(slot, undefined);
  const at = { x: head.x - look.x * 1.2, y: head.y, z: head.z - look.z * 1.2 }, thief = summoned(dungeon, "minecraft:allay", at, THIEF);
  thief.getComponent("minecraft:health").setCurrentValue(FRAIL);
  thief.runCommand(`replaceitem entity @s slot.weapon.mainhand 0 ${loot.typeId}`);
  deposit(player, loot, at);
  Object.assign(memo, { thief, loot, gone: now + ESCAPE, path: flee(dungeon, thief, player), step: 0 });
  particle(dungeon.dimension, "poof", at, { count: 10, spread: 0.2 });
  sound(dungeon.dimension, "ALLAY_ITEM_TAKEN", at, { pitch: 1.3 });
  sound(dungeon.dimension, "WITCH_CELEBRATE", at, { volume: 0.6, pitch: 1.8 });
  hint(player, "§6", "thief", loot.nameTag ?? { translate: loot.localizationKey });
  start();
  return thief;
}
bane("LIGHT_FINGERS", {
  tick(visit) {
    const { player, dungeon, memo } = visit, now = system.currentTick;
    memo.thiefNext ??= now + FIRST + Math.floor(Math.random() * 2400);
    const { thief } = memo;
    if (thief?.isValid && alive(thief)) {
      if (now >= memo.gone) {
        hint(player, "§4", "thief_gone", memo.loot.nameTag ?? { translate: memo.loot.localizationKey });
        sound(dungeon.dimension, "WITCH_CELEBRATE", thief.location, { volume: 0.8, pitch: 1.6 });
        memo.loot = undefined;
        settled(player);
        thief.runCommand("replaceitem entity @s slot.weapon.mainhand 0 air");
        puff(thief);
        memo.thiefNext = now + AGAIN;
      } else if (memo.step >= memo.path.length && far(thief.location, player.location) < 7) {
        // man ist ihm auf den Fersen: weiter, ans andere Ende
        Object.assign(memo, { path: flee(dungeon, thief, player), step: 0 });
        sound(dungeon.dimension, "ALLAY_AMBIENT_WITHOUT_ITEM", thief.location, { volume: 0.8, pitch: 1.5 });
      }
    } else if (memo.loot) {
      // (er ist fort, ohne dass jemand ihn erschlug: Dann ist die Sache wieder da)
      giveBack(visit);
    } else if (now >= memo.thiefNext) steal(visit);
  },
  leave: visit => giveBack(visit),
});
function giveBack(visit, at, player = visit.player) {
  const { dungeon, memo } = visit, { loot, thief } = memo;
  memo.loot = undefined;
  memo.thiefNext = system.currentTick + AGAIN;
  if (thief?.isValid) {
    thief.runCommand("replaceitem entity @s slot.weapon.mainhand 0 air");
    puff(thief);
  }
  if (!loot) return;
  // (ist der Bestohlene selbst gegangen, wartet es auf ihn: `reclaim`)
  settled(visit.player);
  if (at) dungeon.dimension.spawnItem(loot, at);
  else if (player.isValid) {
    const rest = player.getComponent("minecraft:inventory").container.addItem(loot);
    if (rest) player.dimension.spawnItem(rest, player.location);
  }
}
world.beforeEvents.entityHurt.subscribe(guard("Fluch: Verfolger", event => {
  // (Bedrock lässt das Wesen beim Tod manchmal eine Abschrift dessen fallen, was es in der Hand hält – darum stirbt es am letzten Hieb gar nicht erst, es verpufft)
  const thief = event.hurtEntity;
  if (thief?.typeId !== "minecraft:allay" || !thief.hasTag(THIEF)) return;
  const life = thief.getComponent("minecraft:health");
  if (life.currentValue > 0) return;
  const at = thief.location, visit = all().find(({ memo }) => memo.thief?.id === thief.id);
  if (!visit) return;
  event.cancel = true;
  system.run(() => giveBack(visit, at));
}));
/** Mit leerer Hand nimmt man ihm die Sache wieder ab. (Das Spiel gäbe nur eine Abschrift davon her – und dem Kobold das, was man selbst in der Hand hält.) */
export function snatch(player, thief) {
  const visit = all().find(({ memo }) => memo.thief?.id === thief.id);
  if (!visit?.memo.loot) return false;
  sound(player.dimension, "ALLAY_ITEM_TAKEN", player.location, { pitch: 1.1 });
  giveBack(visit, undefined, player);
  return true;
}
world.beforeEvents.playerInteractWithEntity.subscribe(guard("Kobold", event => {
  const { player, target, itemStack } = event;
  if (target.typeId !== "minecraft:allay" || !target.hasTag(THIEF)) return;
  event.cancel = true;
  if (!itemStack) system.run(() => player.isValid && target.isValid && snatch(player, target));
}));
const all = () => visited().flatMap(dungeon => dungeon.people.map(visitOf).filter(visit => visit));

// ------------------------------------------------------------------------------------------------ Das Irrlicht
bane("WILL_O_WISP", {
  tick(visit) {
    const { player, dungeon, memo } = visit, floor = dungeon.floorOf(player.location), from = cellOf(dungeon, player.location);
    if (!memo.wisp?.isValid) {
      memo.wisp = summoned(dungeon, "kingdomsatwar:will_o_wisp", { ...player.getHeadLocation(), y: player.getHeadLocation().y + 0.6 }, WISP);
      start();
    }
    const goal = floor >= 0 && floor < dungeon.plan.floors ? goalOf(dungeon, floor) : undefined, path = goal && from ? waypoints(dungeon, floor, cellsBetween(dungeon, floor, from, goal), 2.2) : [];
    memo.guide = path.length > 1 ? path.slice(1) : path;
  },
  leave: ({ memo }) => puff(memo.wisp),
});
/** Es schwebt zum ersten Punkt des Wegs, der mehr als dreieinhalb Blöcke vor dem Spieler liegt. */
function lead({ player, memo }, now) {
  const { wisp, guide = [] } = memo, head = player.getHeadLocation();
  if (far(wisp.location, player.location) > 24) return wisp.teleport({ x: head.x, y: head.y + 0.6, z: head.z });
  const ahead = guide.find(p => far(p, player.location) > 3.5) ?? guide.at(-1) ?? { x: head.x, y: head.y + 0.9, z: head.z }, goal = { ...ahead, y: ahead.y + Math.sin(now * 0.12) * 0.15 };
  return fly(wisp, goal, far(wisp.location, goal) > 6 ? WISP_SPEED * 1.6 : WISP_SPEED);
}
/** Ein Stück auf dieses Ziel zu; gibt den Abstand danach zurück. */
function fly(entity, goal, speed) {
  const from = entity.location, left = far(from, goal);
  if (left <= speed) entity.teleport(goal);
  else entity.teleport({ x: from.x + ((goal.x - from.x) / left) * speed, y: from.y + ((goal.y - from.y) / left) * speed, z: from.z + ((goal.z - from.z) / left) * speed }, { facingLocation: goal });
  return Math.max(0, left - speed);
}
let flying;
const start = () => (flying ??= system.runInterval(guard("Irrlicht und Kobold", move), 2));
function move() {
  const now = system.currentTick;
  let any = false;
  for (const visit of all()) {
    const { memo } = visit;
    if (memo.wisp?.isValid) {
      any = true;
      lead(visit, now);
    }
    if (!memo.thief?.isValid || !memo.loot) continue;
    any = true;
    if (memo.step < memo.path.length && fly(memo.thief, memo.path[memo.step], THIEF_SPEED * 2) < 0.4) memo.step++;
  }
  if (any) return;
  system.clearRun(flying);
  flying = undefined;
}

// ------------------------------------------------------------------------------------------------ Schatten im Rücken
const FACES = { crypt: "zombie", forge: "wither_skeleton", ice: "stray", sunken: "drowned", tomb: "husk", nest: "spider", fungal: "shroom_walker", clockwork: "clockwork_soldier" };
/** Für einen Augenblick steht hinter ihm ein Gegner, der nicht da ist – dreht er sich um, zerfließt er. */
export function lurk({ player, dungeon }) {
  const look = player.getViewDirection(), long = Math.hypot(look.x, look.z);
  if (long < 0.1) return undefined;
  const { x, y, z } = player.location, { dimension } = dungeon, at = { x: x - (look.x / long) * 2.3, y: Math.floor(y + 0.2), z: z - (look.z / long) * 2.3 };
  if (!dimension.getBlock(at)?.isAir || !dimension.getBlock({ ...at, y: at.y + 1 })?.isAir || dimension.getBlock({ ...at, y: at.y - 1 })?.isAir !== false) return undefined;
  const ghost = dimension.spawnEntity(creature(FACES[dungeon.theme.id()]), at, { initialRotation: player.getRotation().y }), born = system.currentTick;
  ghost.addTag(SHADOW);
  ghost.addEffect("slowness", 60, { amplifier: 250, showParticles: false });
  whisper(player, "ZOMBIE_AMBIENT", at, 0.7, 0.6);
  const watch = system.runInterval(() => {
    const seen = player.isValid && ghost.isValid && (() => {
      const head = player.getHeadLocation(), view = player.getViewDirection(), d = { x: at.x - head.x, y: at.y + 1 - head.y, z: at.z - head.z }, l = Math.hypot(d.x, d.y, d.z) || 1;
      return (view.x * d.x + view.y * d.y + view.z * d.z) / l > 0.55;
    })();
    if (!seen && player.isValid && ghost.isValid && system.currentTick - born < 30) return;
    system.clearRun(watch);
    if (!ghost.isValid) return;
    particle(dimension, "large_smoke", mid(ghost), { count: 16, spread: { x: 0.25, y: 0.5, z: 0.25 }, speed: 0.02 });
    sound(dimension, "SOUL_ESCAPE", at, { volume: 0.8, pitch: 0.6 });
    ghost.remove();
  }, 1);
  return ghost;
}
bane("SHADOW_BEHIND", { tick: visit => void (Math.random() * 90 < 1 && lurk(visit)) });

// Was ein Neustart übrig ließ, hat keinen Herrn mehr
world.afterEvents.entityLoad.subscribe(guard("Spuk", ({ entity }) => {
  if (!entity.isValid || !HAUNTS.some(tag => entity.hasTag(tag))) return;
  if (!all().some(({ memo }) => [memo.pursuer, memo.thief, memo.wisp].some(own => own?.id === entity.id))) entity.remove();
}));
