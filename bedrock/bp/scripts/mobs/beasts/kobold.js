// Kobolde (3.4.2): kleine Diebe der Tiefe. Sie kämpfen nicht – sie nehmen Fackeln von der Wand, schlagen offenliegendes Erz heraus und schleichen dem
// nach, der etwas davon bei sich trägt: Dreht man sich um, erstarren sie; sind sie unbemerkt da, greifen sie in die Tasche, zwicken und rennen. Zwanzig
// Sekunden nach dem ersten Diebstahl graben sie sich mit allem ein. Wer sie trifft, schüttelt etwas aus dem Sack; wer sie erwischt, bekommt alles.
import { BlockTypes, BlockVolume, EntityDamageCause, ItemStack, system, world } from "@minecraft/server";
import { play, pose } from "../../core/body.js";
import { afterDamage, onDamage } from "../../core/damage.js";
import { dooms } from "../../core/combat.js";
import { epitaph } from "../../core/epitaph.js";
import { kind } from "../../core/kinds.js";
import { face, go, mind, bodyOf, nudge, stroll } from "../../core/mind.js";
import { clear } from "../../core/ray.js";
import { read, write } from "../../core/store.js";
import { changed, standNear, stopWalk, walkTo } from "../../core/walk.js";
import { chance, dist, dot, facing, flat, norm, pick, rand, randInt, sub, yawTo } from "../../core/vec.js";
import { players } from "../foes.js";
import { groundDust, own } from "../fx.js";
import { deal } from "../strike.js";

const KOBOLD = "kingdomsatwar:kobold", SACK = "kaw:sack", LIMIT = 32, SEARCH = 8, DIG = 50, FLEE = 100, GETAWAY = 400, BURY = 36, EMERGE = 30;
/** Tempo in Blöcken je Tick, wie es sich in Java aus 0,28 und den Faktoren ergibt. */
const SNEAK = 0.075, WALK = 0.15, TROT = 0.22, DASH = 0.34;
const TORCH = /^minecraft:(soul_|copper_)?torch$/;
const isLoot = id => TORCH.test(id) || /_ore$/.test(id) || /:(coal|charcoal|raw_(iron|gold|copper|moonsilver|nightsteel|sky_iron|mithril|sea_silver|chaos_iron|meteoric_iron|tin|titanium)|ancient_debris)$/.test(id);

// ------------------------------------------------------------------------------------------- Der Sack
const sackOf = mob => read(mob, SACK, []);
const fill = sack => sack.reduce((sum, [, count]) => sum + count, 0);
function keep(mob, sack) {
  write(mob, SACK, sack.length ? sack : undefined);
  pose(mob, "sack", sack.length > 0);
  // Eine der gestohlenen Fackeln trägt er in der Hand
  const torch = sack.find(([id]) => TORCH.test(id))?.[0];
  pose(mob, "carry", !!torch);
  if ((mob.getDynamicProperty("kaw:torch") ?? "") !== (torch ?? "")) {
    mob.setDynamicProperty("kaw:torch", torch);
    mob.runCommand(`replaceitem entity @s slot.weapon.mainhand 0 ${torch ?? "air"}`);
  }
  if (sack.length) mob.triggerEvent("kaw:keep");
}
function stash(mob, id, count) {
  const sack = sackOf(mob), known = sack.find(([other]) => other === id);
  if (known) known[1] += count;
  else if (sack.length < 9) sack.push([id, count]);
  else return void drop(mob, id, count);
  keep(mob, sack);
}
const drop = (mob, id, count) => {
  for (let left = count; left > 0; left -= 64) mob.dimension.spawnItem(new ItemStack(id, Math.min(64, left)), { ...mob.location, y: mob.location.y + 0.4 });
};
const canCarry = mob => fill(sackOf(mob)) < LIMIT;

// ------------------------------------------------------------------------------------------- Sehen und gesehen werden
/** Sieht dieser Spieler gerade zu ihm hin? */
function watched(mob, player) {
  const eye = player.getHeadLocation(), at = { ...mob.location, y: mob.location.y + 0.6 }, to = sub(at, eye);
  return dot(player.getViewDirection(), norm(to)) > 0.5 && clear(mob.dimension, eye, at);
}
const near = (mob, reach) => players().filter(p => p.fair && p.player.isValid && p.dimension === mob.dimension.id && dist(p.at, mob.location) < reach).sort((a, b) => dist(a.at, mob.location) - dist(b.at, mob.location));
function pockets(player) {
  const bag = player.getComponent("minecraft:inventory")?.container, found = [];
  for (let i = 0; i < (bag?.size ?? 0); i++) if (isLoot(bag.getItem(i)?.typeId ?? "")) found.push(i);
  return { bag, found };
}

// ------------------------------------------------------------------------------------------- Stehlen
const steals = body => system.currentTick >= body.rest && !body.leaves && canCarry(body.entity) && world.gameRules.mobGriefing;
function fled(body, ticks, rest) {
  const now = system.currentTick;
  body.flees = Math.max(body.flees, now + ticks);
  if (rest) body.rest = now + rest;
}
/** Nach dem ersten Diebstahl bleibt ihm nicht viel Zeit. */
const hurry = body => void (body.away ??= system.currentTick + GETAWAY);

/** Er zwickt: genau ein halbes Herz – durch Rüstung und Schild, gleich wie schwer die Welt ist. */
let pinching = false;
onDamage("Kobold: zwickt", 290, hit => void (pinching && (hit.amount = 1)));
export function pinch(mob, player) {
  pinching = true;
  try {
    const done = dooms("kobold_pinch", () => deal(mob, player, 1, { cause: EntityDamageCause.override }));
    epitaph(player, "kobold_pinch", mob);
    return done;
  } finally {
    pinching = false;
  }
}

function rob(body, player) {
  const mob = body.entity, { bag, found } = pockets(player);
  if (!found.length) return;
  const slot = pick(found), item = bag.getItem(slot), want = TORCH.test(item.typeId) ? randInt(2, 6) : randInt(1, 3);
  const count = Math.min(want, item.amount, LIMIT - fill(sackOf(mob)));
  if (count <= 0) return;
  if (item.amount > count) item.amount -= count, bag.setItem(slot, item);
  else bag.setItem(slot, undefined);
  stash(mob, item.typeId, count);
  face(mob, player.location);
  play(mob, "snatch");
  pinch(mob, player);
  body.cackles = system.currentTick + 5;
  fled(body, FLEE, randInt(300, 600));
  hurry(body);
}
/** Alles, was Erz ist – auch das der Mod. */
let ores;
const prizes = () => (ores ??= [...BlockTypes.getAll().map(type => type.id).filter(id => /_ore$/.test(id)), "minecraft:ancient_debris", "minecraft:torch", "minecraft:soul_torch", "minecraft:copper_torch"]);
const reach = (mob, block) => {
  const at = mob.location, up = block.y + 0.5 - at.y;
  return flat(at, { x: block.x + 0.5, z: block.z + 0.5 }) < 1.7 && up > -1.2 && up < 2.6;
};
const SIDES = [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]];
function prize(mob, block) {
  if (!block?.isValid || TORCH.test(block.typeId)) return !!block?.isValid;
  if (!/_ore$|ancient_debris/.test(block.typeId)) return false;
  const at = mob.location;
  if (block.x === Math.floor(at.x) && block.z === Math.floor(at.z) && block.y === Math.floor(at.y) - 1) return false;
  return SIDES.some(([x, y, z]) => block.offset({ x, y, z })?.isAir);
}
/** Die drei nächsten Fackeln und Erze ringsum, an die er herankommen könnte. */
function findPrizes(mob) {
  const at = mob.location, x = Math.floor(at.x), y = Math.floor(at.y), z = Math.floor(at.z);
  let volume;
  try {
    volume = mob.dimension.getBlocks(new BlockVolume({ x: x - SEARCH, y: y - 2, z: z - SEARCH }, { x: x + SEARCH, y: y + 3, z: z + SEARCH }), { includeTypes: prizes() }, true);
  } catch {
    return [];
  }
  const spots = [...volume.getBlockLocationIterator()].sort((a, b) => dist(a, at) - dist(b, at)), found = [];
  for (const spot of spots.slice(0, 24)) {
    const block = mob.dimension.getBlock(spot);
    if (prize(mob, block) && found.push(block) >= 3) break;
  }
  return found;
}
const ROCK = id => (/deepslate|deep_/.test(id) ? "minecraft:deepslate" : /nether|debris|blackstone/.test(id) ? "minecraft:netherrack" : "minecraft:stone");

// ------------------------------------------------------------------------------------------- Was er tut
function* raid(body) {
  const mob = body.entity, { dimension } = mob;
  for (const block of body.prizes ?? []) {
    const middle = { x: block.x + 0.5, y: block.y + 0.5, z: block.z + 0.5 };
    const stand = reach(mob, block) ? mob.location : standNear(dimension, { x: middle.x, y: block.y, z: middle.z }, { from: 0, to: 1, up: 1, down: 2 });
    if (!stand || !prize(mob, block)) continue;
    if (!reach(mob, block)) {
      yield* go(body, stand, { speed: WALK, reach: 0.9, jump: false, strict: true, patience: GETAWAY });
      if (!reach(mob, block)) continue;
    }
    face(mob, middle);
    if (!prize(mob, block)) continue;
    const id = block.typeId;
    if (TORCH.test(id)) {
      block.setType("minecraft:air");
      changed(dimension, block);
      play(mob, "snatch");
      stash(mob, id, 1);
      body.giggles = system.currentTick + 12;
      body.rest = system.currentTick + randInt(40, 100);
      hurry(body);
      return void nudge(body);
    }
    // Erz: zweieinhalb Sekunden mit der Hacke
    pose(mob, "dig", true);
    try {
      for (let t = 0; t < DIG; t += 10) {
        if (!prize(mob, block)) break;
        own(mob, "dig", 0.8, rand(0.9, 1.1));
        dimension.playSound("hit.stone", middle, { volume: 0.7, pitch: 0.8 });
        groundDust(dimension, { x: middle.x, y: block.y + 1, z: middle.z }, 6, 0.4, 1);
        yield 10;
      }
    } finally {
      if (mob.isValid) pose(mob, "dig", false);
    }
    if (!prize(mob, block) || block.typeId !== id) continue;
    const loot = world.getLootTableManager().generateLootFromBlock(block, new ItemStack("minecraft:iron_pickaxe")) ?? [];
    dimension.playSound("dig.stone", middle, { volume: 1, pitch: 0.8 });
    groundDust(dimension, { x: middle.x, y: block.y + 1, z: middle.z }, 24, 0.5, 1.6);
    block.setType(ROCK(id));
    changed(dimension, block);
    for (const stack of loot) stash(mob, stack.typeId, stack.amount);
    body.giggles = system.currentTick + 8;
    body.rest = system.currentTick + randInt(60, 140);
    hurry(body);
    return void nudge(body);
  }
  body.searchAt = system.currentTick + 200;
  body.prizes = undefined;
}

/** Ochs am Berg: Er schleicht heran, solange man nicht hinsieht. */
function* stalk(body) {
  const mob = body.entity, { victim } = body;
  pose(mob, "prowl", true);
  mob.triggerEvent("kaw:hush");                                          // auf Zehenspitzen hört ihn auch kein Sculk
  try {
    for (let t = 0; t < 600; t += 4) {
      if (!victim?.isValid || victim.dimension.id !== mob.dimension.id || dist(victim.location, mob.location) > 24) break;
      if (watched(mob, victim)) {
        stopWalk(mob);
        if (dist(victim.location, mob.location) < 6) {
          fled(body, 40);
          return void nudge(body);
        }
      } else {
        const at = victim.location, back = facing(victim.getRotation().y);
        if (flat(at, mob.location) < 1.7 && Math.abs(at.y - mob.location.y) < 1.5) {
          stopWalk(mob);
          rob(body, victim);
          return void nudge(body);
        }
        walkTo(mob, { x: at.x - back.x * 0.9, y: at.y, z: at.z - back.z * 0.9 }, { speed: SNEAK, reach: 0.5, jump: false });
      }
      yield 4;
    }
  } finally {
    if (mob.isValid) pose(mob, "prowl", false), mob.triggerEvent("kaw:heard"), stopWalk(mob);
  }
}

function* run(body) {
  const mob = body.entity;
  while (true) {
    const [from] = near(mob, 12);
    if (!from) {
      yield 20;
      continue;
    }
    const away = yawTo(from.player.location, mob.location), close = dist(from.player.location, mob.location) < 7;
    let spot;
    for (const turn of [0, 40, -40, 80, -80, 120, -120]) {
      const way = facing(away + turn), at = mob.location;
      spot = standNear(mob.dimension, { x: at.x + way.x * 9, y: at.y, z: at.z + way.z * 9 }, { to: 2, up: 3, down: 4 });
      if (spot) break;
    }
    if (spot) yield* go(body, spot, { speed: close ? DASH : TROT, reach: 1.5, jump: false, patience: 50 });
    yield 4;
  }
}

function* bury(body) {
  const mob = body.entity;
  stopWalk(mob);
  pose(mob, "dig", true);
  mob.playAnimation("animation.kaw.combat.sink", { controller: "kaw_combat" });
  own(mob, "cackle", 1);
  for (let t = 0; t < BURY; t += 3) {
    groundDust(mob.dimension, mob.location, 8, 0.25, 1.2);
    if (t % 6 === 0) own(mob, "dig", 0.9, rand(0.8, 1));
    yield 3;
  }
  groundDust(mob.dimension, mob.location, 20, 0.4, 1.4);
  mob.dimension.playSound("break.dirt_with_roots", mob.location, { volume: 0.8, pitch: 0.8 });
  mob.remove();
}
function* emerge(body) {
  const mob = body.entity;
  mob.playAnimation("animation.kaw.combat.emerge", { controller: "kaw_combat" });
  for (let t = 0; t < EMERGE; t += 3) {
    groundDust(mob.dimension, mob.location, 8, 0.25, 1.2);
    if (t % 9 === 0) own(mob, "dig", 0.8, rand(0.85, 1.05));
    yield 3;
  }
  body.comes = false;
  body.giggles = system.currentTick + 4;
}
const idle = body => stroll(body, body.entity.location, 7, { pauses: [40, 140] });

const FRESH = "kaw:emerging";
mind(KOBOLD, {
  adopt(mob) {
    const now = system.currentTick, sack = sackOf(mob), comes = mob.hasTag(FRESH);
    mob.removeTag(FRESH);
    if (sack.length) keep(mob, sack);
    // (endete die Welt, während er schlich oder grub, stünde er sonst weiter so da)
    for (const stance of ["prowl", "dig"]) pose(mob, stance, false);
    mob.triggerEvent("kaw:heard");
    return { rest: now, flees: 0, away: sack.length ? now + GETAWAY : undefined, searchAt: now + randInt(10, 60), comes, leaves: false };
  },
  decide(body) {
    const mob = body.entity, now = system.currentTick;
    if (body.comes) return ["kommt", emerge];
    if (body.leaves || body.away !== undefined && now >= body.away) return (body.leaves = true), ["gräbt sich ein", bury];
    if (body.cackles && now >= body.cackles) body.cackles = undefined, own(mob, "cackle", 1);
    if (body.giggles && now >= body.giggles) body.giggles = undefined, own(mob, "giggle", 1);
    const around = near(mob, 24);
    if (!around.length) return ["bummelt", idle];
    if (now < body.flees || around.some(p => dist(p.at, mob.location) < 6 && watched(mob, p.player))) {
      if (now >= body.flees) fled(body, 30);
      return ["flieht", run];
    }
    if (body.away !== undefined && dist(around[0].at, mob.location) < 10) return ["flieht", run];
    if (!steals(body)) return ["bummelt", idle];
    if (body.away === undefined) {
      const victim = around.find(p => dist(p.at, mob.location) < 16 && pockets(p.player).found.length)?.player;
      if (victim) return (body.victim = victim), ["schleicht", stalk];
    }
    if (now >= body.searchAt && !body.prizes) {
      body.searchAt = now + 60;
      const found = findPrizes(mob);
      if (found.length) body.prizes = found;
    }
    return body.prizes ? ["stiehlt", raid] : ["bummelt", idle];
  },
});

// ------------------------------------------------------------------------------------------- Haltet den Dieb!
afterDamage("Kobold", hit => {
  if (hit.target.typeId !== KOBOLD || !hit.target.isValid) return;
  const mob = hit.target, body = bodyOf(mob);
  if (body) fled(body, FLEE), nudge(body);
  const sack = sackOf(mob);
  if (hit.attacker?.typeId !== "minecraft:player" || !sack.length || chance(0.5) || (mob.getComponent("minecraft:health")?.currentValue ?? 0) <= 0) return;
  const part = pick(sack), count = Math.max(1, Math.floor(part[1] / 2));
  part[1] -= count;
  drop(mob, part[0], count);
  keep(mob, sack.filter(([, left]) => left > 0));
});
kind(KOBOLD, {
  die(mob) {
    for (const [id, count] of sackOf(mob)) drop(mob, id, count);
    write(mob, SACK, undefined);
  },
});

/** Setzt einen Kobold, der sich gerade aus dem Boden gräbt (für burrows.js und Proben). */
export function digUp(dimension, spot, yaw = rand(0, 360)) {
  const mob = dimension.spawnEntity(KOBOLD, spot);
  mob.addTag(FRESH);
  mob.setRotation({ x: 0, y: yaw });
  return mob;
}
