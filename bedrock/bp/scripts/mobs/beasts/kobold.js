// Kobolde (3.4.2): kleine Diebe der Tiefe. Sie kämpfen nicht, sie stehlen: Fackeln von Wand und Boden und offenliegendes Erz, das sie mit der kleinen Hacke herausschlagen. Seit Java 1.1
// rennen sie immer davon – vor jedem, der ihnen nahe kommt, ob er sie ansieht oder nicht –, und hören nicht auf, solange jemand in der Nähe ist. (Vorher schlichen sie einem nach und erstarrten,
// wenn man sich umdrehte.) Ihre Beute holen sie sich, wenn gerade keiner da ist; die Fackel am Weg nehmen sie auch im Vorbeirennen mit, und wem sie dabei in die Quere kommen, dem greifen sie in
// die Tasche und zwicken. Zwanzig Sekunden nach dem ersten Diebstahl graben sie sich mit allem ein. Wer sie trifft, schüttelt etwas aus dem Sack; wer sie erwischt, bekommt alles.
import { BlockTypes, BlockVolume, EntityDamageCause, ItemStack, system, world } from "@minecraft/server";
import { play, pose } from "../../core/body.js";
import { afterDamage, onDamage } from "../../core/damage.js";
import { dooms } from "../../core/combat.js";
import { epitaph } from "../../core/epitaph.js";
import { kind } from "../../core/kinds.js";
import { face, go, mind, bodyOf, nudge, stroll } from "../../core/mind.js";
import { read, write } from "../../core/store.js";
import { changed, course, escape, standNear, stopWalk, walkAlong, walkTo } from "../../core/walk.js";
import { chance, dist, flat, pick, rand, randInt } from "../../core/vec.js";
import { players, sees } from "../foes.js";
import { groundDust, own } from "../fx.js";
import { deal } from "../strike.js";

const KOBOLD = "kingdomsatwar:kobold", SACK = "kaw:sack", LIMIT = 32, SEARCH = 8, DIG = 50, FLEE = 100, GETAWAY = 400, BURY = 36, EMERGE = 30;
/** So nah (Blöcke) erschrickt er: wer ihn sehen könnte, und wen er durch den Fels hört. Einmal aufgeschreckt, gibt er erst Ruhe, wenn alle weiter fort sind als `CALM` – auch hinter der nächsten Biegung. */
const SCARE = 16, HEAR = 7, CALM = 20;
/** Tempo in Blöcken je Tick, wie in Java gemessen: sonst; auf der Flucht mit Abstand 4,9 Blöcke je Sekunde, dicht verfolgt 5,5 (ein Spieler rennt 5,6), nach einem Schlag oder Griff 6,4. */
const WALK = 0.15, RUN = 0.245, DASH = 0.275, SCURRY = 0.32, CLOSE = 8;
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

// ------------------------------------------------------------------------------------------- Vor wem er davonläuft
/** Alle, vor denen er davonläuft (sie leben und spielen mit), die nächsten zuerst. */
const around = (mob, reach) => players().filter(p => p.fair && p.player.isValid && p.dimension === mob.dimension.id && dist(p.at, mob.location) < reach).sort((a, b) => dist(a.at, mob.location) - dist(b.at, mob.location));
/** Wer ihn gerade aufschreckt: der Nächste, den er hört oder der freie Sicht zu ihm hat – nicht der im Gang nebenan, zehn Blöcke Fels weiter. */
export const frightener = mob => around(mob, SCARE).find(({ player }) => dist(player.location, mob.location) < HEAR || sees(mob, player))?.player;
const hunterOf = mob => frightener(mob) ?? around(mob, CALM)[0]?.player;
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

/** Er greift ihm in die Tasche, wenn darin etwas ist, das ihn lockt. */
function rob(body, player) {
  const mob = body.entity, { bag, found } = pockets(player);
  if (!found.length) return false;
  const slot = pick(found), item = bag.getItem(slot), want = TORCH.test(item.typeId) ? randInt(2, 6) : randInt(1, 3);
  const count = Math.min(want, item.amount, LIMIT - fill(sackOf(mob)));
  if (count <= 0) return false;
  if (item.amount > count) item.amount -= count, bag.setItem(slot, item);
  else bag.setItem(slot, undefined);
  stash(mob, item.typeId, count);
  play(mob, "snatch");
  pinch(mob, player);
  body.giggles = undefined;
  body.cackles = system.currentTick + 5;
  fled(body, FLEE, randInt(300, 600));
  hurry(body);
  return true;
}
/** Er nimmt eine Fackel weg und steckt sie ein. */
function takeTorch(body, block) {
  const mob = body.entity, id = block.typeId;
  block.setType("minecraft:air");
  changed(mob.dimension, block);
  play(mob, "snatch");
  stash(mob, id, 1);
  body.giggles = system.currentTick + 12;
  body.rest = system.currentTick + randInt(40, 100);
  hurry(body);
}
/** Alles, was Erz ist – auch das der Mod. */
const TORCHES = ["minecraft:torch", "minecraft:soul_torch", "minecraft:copper_torch"];
let ores;
const prizes = () => (ores ??= [...BlockTypes.getAll().map(type => type.id).filter(id => /_ore$/.test(id)), "minecraft:ancient_debris", ...TORCHES]);
const reach = (mob, block) => {
  const at = mob.location, up = block.y + 0.5 - at.y;
  return flat(at, { x: block.x + 0.5, z: block.z + 0.5 }) < 1.7 && up > -1.2 && up < 2.6;
};
/** Die Blöcke dieser Arten in einem Kasten um seine Füße (von … bis, in Blöcken). */
function blocksNear(mob, from, to, includeTypes) {
  const { x, y, z } = mob.location, at = { x: Math.floor(x), y: Math.floor(y), z: Math.floor(z) };
  try {
    const box = new BlockVolume({ x: at.x + from.x, y: at.y + from.y, z: at.z + from.z }, { x: at.x + to.x, y: at.y + to.y, z: at.z + to.z });
    return [...mob.dimension.getBlocks(box, { includeTypes }, true).getBlockLocationIterator()];
  } catch {
    return [];                                                               // (am Rand des geladenen Lands)
  }
}
/** Was am Weg liegt, nimmt er im Vorbeirennen mit: wem er in die Quere kommt, dem greift er in die Tasche (hat er schon Beute, nicht mehr), sonst die Fackel in Reichweite. */
function grab(body, hunter) {
  const mob = body.entity, at = mob.location, to = hunter.location;
  if (!steals(body)) return;
  if (body.away === undefined && flat(at, to) < 1.5 && Math.abs(to.y - at.y) < 1.5 && rob(body, hunter)) return;
  if (system.currentTick < (body.looks ?? 0)) return;
  body.looks = system.currentTick + 4;
  const spot = blocksNear(mob, { x: -1, y: -1, z: -1 }, { x: 1, y: 2, z: 1 }, TORCHES).find(block => reach(mob, block)), block = spot && mob.dimension.getBlock(spot);
  if (block) takeTorch(body, block);
}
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
  const at = mob.location, found = [];
  const spots = blocksNear(mob, { x: -SEARCH, y: -2, z: -SEARCH }, { x: SEARCH, y: 3, z: SEARCH }, prizes()).sort((a, b) => dist(a, at) - dist(b, at));
  for (const spot of spots.slice(0, 24)) {
    const block = mob.dimension.getBlock(spot);
    if (prize(mob, block) && found.push(block) >= 3) break;
  }
  return found;
}
const ROCK = id => (/deepslate|deep_/.test(id) ? "minecraft:deepslate" : /nether|debris|blackstone/.test(id) ? "minecraft:netherrack" : "minecraft:stone");

// ------------------------------------------------------------------------------------------- Was er tut
/** Ist keiner in der Nähe, holt er sich Fackeln und Erz. */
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
      takeTorch(body, block);
      return void nudge(body);
    }
    // Erz: zweieinhalb Sekunden mit der Hacke
    pose(mob, "dig", true);
    try {
      for (let t = 0; t < DIG; t += 10) {
        if (!prize(mob, block)) break;
        play(mob, "hit", { quiet: true });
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

/** Führt der Weg, auf dem er gerade ist, dem Verfolger geradewegs in die Arme? */
function meets(mob, danger) {
  const walk = course(mob), next = walk?.points?.[Math.min(walk.index, walk.points.length - 1)], far = dist(mob.location, danger);
  return !!next && far < 10 && dist(next, danger) ** 2 < far * far * 0.8;
}
/** Fort, solange jemand in der Nähe ist. Er bleibt nie stehen: Der nächste Weg wird gesucht, während er noch auf dem alten läuft. */
function* run(body) {
  const mob = body.entity;
  // (`cornered`: Weiter fort geht es nicht, er rennt an der Wand entlang oder an ihm vorbei – das zieht er durch, sonst zitterte er in der Ecke nur hin und her)
  let goal, think = 0, until = 0, cornered = false;
  try {
    for (;;) {
      const hunter = hunterOf(mob);
      if (!hunter) return;
      voices(body);
      grab(body, hunter);
      const now = system.currentTick, at = mob.location, danger = hunter.location, speed = now < body.flees ? SCURRY : dist(at, danger) < CLOSE ? DASH : RUN;
      const way = goal && walkTo(mob, goal, { speed, reach: 0.5, jump: false });
      if (now >= think && (way !== "going" || now > until || !cornered && (dist(at, goal) < 2.5 || meets(mob, danger)))) {
        const points = yield* escape(mob.dimension, at, danger);
        if (!mob.isValid) return;
        goal = points.length > 1 ? walkAlong(mob, points, { speed, reach: 0.5 }) : undefined;
        cornered = !!goal && dist(goal, danger) < dist(at, danger) + 1;
        think = system.currentTick + 5;
        until = system.currentTick + (cornered ? 40 : 100);
      }
      if (body.giggles === undefined && chance(1 / 100)) body.giggles = now;      // im Rennen kichert er
      yield 2;
    }
  } finally {
    if (mob.isValid) stopWalk(mob);
  }
}
/** Etwas hat ihm wehgetan, und niemand ist da (Feuer, ein Sturz): Er rennt kopflos umher. */
function* panic(body) {
  const at = body.entity.location, spot = standNear(body.entity.dimension, { x: at.x + rand(-6, 6), y: at.y, z: at.z + rand(-6, 6) }, { to: 2, up: 3, down: 4 });
  if (spot) yield* go(body, spot, { speed: SCURRY, jump: false, patience: 40 });
  yield 2;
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
  nudge(body);
}
const idle = body => stroll(body, body.entity.location, 7, { pauses: [40, 140] });

/** Kichern und dreckig lachen, wenn es so weit ist. */
function voices(body) {
  const now = system.currentTick, mob = body.entity;
  if (body.cackles && now >= body.cackles) body.cackles = undefined, own(mob, "cackle", 1);
  if (body.giggles && now >= body.giggles) body.giggles = undefined, own(mob, "giggle", 1);
}

const FRESH = "kaw:emerging";
mind(KOBOLD, {
  adopt(mob) {
    const now = system.currentTick, sack = sackOf(mob), comes = mob.hasTag(FRESH);
    mob.removeTag(FRESH);
    if (sack.length) keep(mob, sack);
    // (endete die Welt, während er grub – oder, bis 1.0.12, schlich –, stünde er sonst weiter so da)
    for (const stance of ["prowl", "dig"]) pose(mob, stance, false);
    mob.triggerEvent("kaw:heard");
    return { rest: now, flees: 0, away: sack.length ? now + GETAWAY : undefined, searchAt: now + randInt(10, 60), comes, leaves: false };
  },
  decide(body) {
    const mob = body.entity, now = system.currentTick;
    if (body.comes) return ["kommt", emerge];
    // (in der Luft und im Wasser gräbt er sich erst ein, wenn er wieder Boden hat)
    if (body.leaves || body.away !== undefined && now >= body.away && mob.isOnGround && !mob.isInWater) return (body.leaves = true), ["gräbt sich ein", bury];
    voices(body);
    if (body.doing === "flieht" ? hunterOf(mob) : frightener(mob)) return ["flieht", run];
    if (now < body.flees) return ["rennt umher", panic];
    if (!steals(body)) return ["bummelt", idle];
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
/** Was ihn nicht unterbrechen kann: Er kommt oder geht gerade, oder er rennt schon. */
const SET = new Set(["flieht", "kommt", "gräbt sich ein"]);
kind(KOBOLD, {
  // Sein Kopf wird nur einmal je Sekunde gefragt; erschrecken muss er gleich
  every: 4,
  tick(mob) {
    const body = bodyOf(mob);
    if (body && !SET.has(body.doing) && frightener(mob)) nudge(body);
  },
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
