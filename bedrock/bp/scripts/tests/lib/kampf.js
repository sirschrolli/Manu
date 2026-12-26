// Wie lange ein Kampf dauert und wie viele Treffer ein Held aushält: vier typische Gegner, allein und zu viert über einen Realm (sechs Ticks Weg).
//
// `numbers` misst einen Hieb des Helden und die gewöhnlichen Treffer des Bosses und hält sie gegen Javas Rechnung. `all` lässt Helden kämpfen, bis der Boss fällt – wie hier oder
// (`java`) mit Javas Zahlen: Schwerter schlagen dort nur voll ausgeholt zu, einen Punkt schwächer, und wer binnen vier Ticks nach einem Freund trifft, trifft nicht (group/Combos.java).
// Die Helden laufen zum Boss, schlagen zu, sobald er in Reichweite ist, schießen, wenn er fliegt, und weichen nie aus – mehr Treffer steckt niemand ein.
import { EnchantmentTypes, ItemStack } from "@minecraft/server";
import { armored } from "../../boss/core/health.js";
import { summonBoss } from "../../boss/core/index.js";
import { barOf, mettle } from "../../boss/core/mettle.js";
import { bodyPoint } from "../../boss/core/space.js";
import { through } from "../../core/armor.js";
import { afterDamage, onDamage } from "../../core/damage.js";
import { pretendLag } from "../../core/lag.js";
import { stage, steel } from "./boss.js";

const OWN = "kingdomsatwar:", LAG = 7;
const ARMOR = { iron: [15, 0], diamond: [20, 8], netherite: [20, 12] }, BLADE = { iron: 6, diamond: 7, netherite: 8 };
/** `bow`: So viel richtet ein voll gespannter Pfeil im Mittel aus (ohne Zauber, Stärke III, Stärke V). `blows`: seine gewöhnlichen Treffer: [Name, Grundschaden, Ursache]. */
export const CASES = [
  { who: "Verdantis (erster Drache; Diamant, Schutz II, Schärfe III)", id: "nature_dragon_boss", metal: "diamond", guard: 2, sharp: 3, bow: 15.5, blows: [["Biss", 18], ["Klaue", 15], ["Dornen", 7], ["Odem je Stoß", 4]] },
  { who: "Ignatius (erster Erzmagier; Diamant ohne Zauber)", id: "fire_mage", metal: "diamond", guard: 0, sharp: 0, bow: 8, blows: [["Feuerblitz", 5, "entityAttack"], ["Feuerkreis", 11], ["Meteor", 9, "entityAttack"]] },
  { who: "Gorrak (Mini-Boss; Eisen ohne Zauber)", id: "gorrak", metal: "iron", guard: 0, sharp: 0, bow: 8, blows: [["Hieb", 10], ["Stampfen", 9]] },
  { who: "Nyxar (am Ende; Netherit, Schutz IV, Schärfe V)", id: "shadow_dragon_boss", metal: "netherite", guard: 4, sharp: 5, bow: 23, blows: [["Biss", 20], ["Klaue", 14], ["Schattenklauen", 12], ["Odem je Stoß", 6]] },
];

/** Ein Hieb in Java: Klinge und Schärfe (mit dem Zuschlag der Mod) gegen die Rüstung des Bosses. */
const blade = ({ metal, sharp }) => BLADE[metal] + (sharp ? 0.75 * sharp + 0.5 : 0);
const blow = (it, body) => armored(blade(it), body.armor, body.toughness);
/** Derselbe Hieb hier: Schwerter schlagen einen Punkt härter zu, Schärfe zählt ein Viertel mehr je Stufe, in ganzen Punkten. */
const here = ({ metal, sharp }) => BLADE[metal] + 1 + Math.floor(1.25 * sharp);
/** Ein Treffer des Bosses in Java: Schwer (anderthalbfach) und Härte, dann die Rüstung, dann der Schutzzauber (die Mod rechnet jeden Punkt 1,15-fach). */
const wound = ({ metal, guard }, base, hard, cause) => {
  const [armor, tough] = ARMOR[metal], raw = base * 1.5 * hard;
  return raw * (cause === "magic" ? 1 : through(raw, armor, tough)) * (1 - 0.04 * Math.min(20, 4 * guard * 1.15));
};

function arm(me, { metal, guard, sharp }) {
  const worn = me.getComponent("minecraft:equippable");
  const put = (slot, id, name, level) => {
    const stack = new ItemStack(`minecraft:${metal}_${id}`);
    if (level) stack.getComponent("minecraft:enchantable").addEnchantment({ type: EnchantmentTypes.get(name), level });
    worn.setEquipment(slot, stack);
  };
  for (const [slot, piece] of [["Head", "helmet"], ["Chest", "chestplate"], ["Legs", "leggings"], ["Feet", "boots"]]) put(slot, piece, "protection", guard);
  put("Mainhand", "sword", "sharpness", sharp);
}
const round = (n, k = 1) => Math.round(n * 10 ** k) / 10 ** k;

export async function numbers(t) {
  for (const [i, it] of CASES.entries()) {
    const x = 300 + 150 * i, place = await stage(t.dimension, { x, size: 24 }), { at } = place, { me, act } = await t.player({ name: `Zahl${x}`, at: { x: at.x + 8, y: at.y, z: at.z } }), body = steel(me);
    const boss = summonBoss(OWN + it.id, t.dimension, at, { home: at, awaken: true });
    for (let k = 0; k < 90 && !boss.fighting; k++) await t.wait(5);
    arm(me, it);
    boss.def = { ...boss.def, move: b => b.stop() };
    const still = () => {
      if (boss.attack) boss.endAttack();
      boss.idle = boss.data.hazard = boss.data.next = 1e6;
      boss.fury?.hold(1e6);
      boss.setMode(boss.still);
      boss.place(at, -90);
      me.teleport({ x: at.x + 8, y: at.y, z: at.z + 3 });
    };
    still();
    await t.wait(30);
    // sein Hieb: dreimal im Stand, mit dem wirklichen Schwert
    const from = boss.health.currentValue;
    for (let k = 0; k < 3; k++) {
      await act("lookAt", { x: at.x, y: at.y + 1.5, z: at.z });
      await act("attack", boss.entity.id);
      await t.wait(12);
    }
    const mine = (from - boss.health.currentValue) * boss.tough / 3, java = blow(it, boss.body), want = armored(here(it), boss.body.armor, boss.body.toughness);
    t.ok(Math.abs(mine - want) < 0.35, `${it.id}: ein Hieb nimmt ${mine.toFixed(2)} statt ${want.toFixed(2)}`);
    // … und was er dafür bekommt
    const lines = [];
    for (const [name, base, cause] of it.blows) {
      still();
      await t.wait(14);
      body.heal();
      body.take();
      boss.hurt(me, base, cause);
      await t.wait(3);
      const got = body.take().reduce((a, b) => a + b, 0), due = wound(it, base * boss.power, mettle(boss).blow, cause ?? boss.def.cause);
      t.ok(Math.abs(got - due) < Math.max(0.15, due * 0.03), `${it.id}, ${name}: ${got.toFixed(2)} statt ${due.toFixed(2)}`);
      lines.push(`${name} ${round(got)} (Java ${round(due)}, hält ${Math.ceil(20 / got)} aus)`);
    }
    console.warn(`[KAW] KAMPF ${it.who}: ein Hieb ${round(mine, 2)} (Java ${round(java, 2)}); ${lines.join(", ")}`);
    boss.leave();
    place.clean();
  }
}

// ------------------------------------------------------------------------------------------------------------ Ganze Kämpfe
/** Boss -> { it, java, hits, dealt, shots, shot, chain, hurtAt } */
const fights = new Map();
onDamage("Kampfdauer: Takt", 1, hit => {
  const fight = fights.get(hit.target.id), { attacker, now } = hit;
  if (!fight || attacker?.typeId !== "minecraft:player") return;
  fight.shot = !!hit.projectile;
  if (hit.projectile) return void (hit.amount = fight.it.bow);
  if (!fight.java) return;
  // Javas Trefferfenster: Zehn Ticks lang gilt kein zweiter Treffer – außer ein anderer trifft, und der letzte Wechsel ist vier Ticks her
  const { chain } = fight;
  if (!chain || now - chain.at > 50) fight.chain = { last: attacker.id, at: now };
  else if (chain.last !== attacker.id && now - chain.at >= 4) fight.chain = { last: attacker.id, at: now };
  else if (now - fight.hurtAt < 10) return void (hit.cancel = true);
  fight.hurtAt = now;
  hit.amount *= blade(fight.it) / here(fight.it);
});
afterDamage("Kampfdauer: Zähler", hit => {
  const fight = fights.get(hit.target.id);
  if (!fight || hit.attacker?.typeId !== "minecraft:player") return;
  fight[fight.shot ? "shots" : "hits"]++;
  fight.dealt += hit.amount;
});

/** So weit ist es vom Auge bis zum nächsten Trefferkasten. */
function gap({ body, pos, yaw, flying }, eye) {
  const { width, height, zones = [] } = body, box = Math.round(yaw / 45) * 45;
  const boxes = [[{ x: pos.x, y: pos.y + height / 2, z: pos.z }, width, height], ...zones.map(z => [bodyPoint(pos, box, ...((flying && z.air) || z.at)), z.w, z.h])];
  return Math.min(...boxes.map(([c, w, h]) => Math.hypot(...[["x", w], ["y", h], ["z", w]].map(([k, wide]) => Math.max(0, Math.abs(eye[k] - c[k]) - wide / 2)))));
}

async function duel(t, it, x, count, java, limit) {
  const place = await stage(t.dimension, { x, size: 36 }), { at } = place, heroes = [];
  for (let i = 0; i < count; i++) {
    const hero = await t.player({ name: `Held${x}n${i}`, at: { x: at.x + 9, y: at.y, z: at.z + 3 * i - 4 } });
    arm(hero.me, it);
    pretendLag(hero.me, count > 1 ? LAG : 1);
    heroes.push({ ...hero, body: steel(hero.me), next: 0, shoot: 0, near: 0, wounds: [] });
  }
  for (const hero of heroes) hero.body.heal();
  const boss = summonBoss(OWN + it.id, t.dimension, at, { home: at, awaken: true });
  for (let i = 0; i < 90 && !boss.fighting; i++) await t.wait(5);
  const fight = { it, java, hits: 0, shots: 0, dealt: 0, hurtAt: -99 };
  fights.set(boss.entity.id, fight);
  let ticks = 0, air = 0, last = 1, was = boss.state;
  const healed = {}, states = [];                                                 // wodurch er heilte (Anteil), und wann er seinen Zustand wechselte (Sekunde)
  if (count > 1) for (const hero of heroes) boss.join(hero.me);                    // (sonst zählte jeder erst ab seinem ersten Treffer)
  fight.life = barOf(boss);
  for (; ticks < limit && boss.valid && boss.state !== "dying"; ticks++) {
    await t.wait(1);
    if (!boss.valid || boss.state === "dying") break;
    if (boss.flying) air++;
    const { share } = boss, by = boss.scene ? "Szene" : boss.attack?.name ?? boss.state;
    if (share > last + 1e-4) healed[by] = (healed[by] ?? 0) + share - last;
    last = share;
    if (boss.state !== was) states.push(`${boss.state} ${round(ticks / 20, 0)}${boss.state === "returning" ? ` (${heroes.map(({ me }) => (me.isValid ? `${round(Math.hypot(me.location.x - boss.home.x, me.location.z - boss.home.z), 0)}/${round(me.location.y - boss.home.y, 0)} ${me.dimension.id === boss.dimension.id ? "" : me.dimension.id} ${me.getGameMode()} ${Math.round(me.getComponent("minecraft:health").currentValue)}` : "fort")).join("; ")})` : ""}`);
    was = boss.state;
    for (const [i, hero] of heroes.entries()) {
      const { me, act, body } = hero;
      if (!me.isValid) continue;
      const l = me.location, eye = me.getHeadLocation(), far = gap(boss, eye);
      if (ticks % 40 === i) {
        hero.wounds.push(...body.take().filter(n => n > 0.05));
        body.heal();
      }
      // (weiter fort als seine Reichweite gilt keiner als Gegner, und er gäbe auf: In der Sphäre und den Kampfwelten kommt dort niemand hin)
      if (l.y < at.y - 3 || Math.hypot(l.x - at.x, l.z - at.z) > Math.min(34, boss.reach - 3)) me.teleport({ x: at.x + 6, y: at.y, z: at.z + 2 * i });
      if (far <= 3) {
        hero.near++;
        if (ticks < hero.next) continue;
        // hier genügt es, fünfmal je Sekunde zu klicken; in Java holt man voll aus (12,5 Ticks) und trifft den Augenblick auf zwei Ticks genau
        hero.next = ticks + (java ? 13 + Math.floor(Math.random() * 3) : 4);
        act("lookAt", boss.center);
        act("attack", boss.entity.id);
      } else {
        if (ticks % 8 === i) act("goto", { x: boss.pos.x + (l.x > boss.pos.x ? 1 : -1) * boss.body.width * 0.5, y: at.y, z: boss.pos.z }, 1);
        if (far < 7 && !boss.flying || far > 45 || ticks < hero.shoot) continue;
        // voll gespannt: alle 25 Ticks ein Pfeil, mit Vorhalt
        hero.shoot = ticks + 25;
        const c = boss.center, time = Math.hypot(c.x - eye.x, c.y - eye.y, c.z - eye.z) / 2.9, aim = { x: c.x + boss.vel.x * time - eye.x, y: c.y + boss.vel.y * time + 0.025 * time * time - eye.y, z: c.z + boss.vel.z * time - eye.z };
        const way = Math.hypot(aim.x, aim.y, aim.z), dir = { x: aim.x / way, y: aim.y / way, z: aim.z / way };
        const flight = t.dimension.spawnEntity("minecraft:arrow", { x: eye.x + dir.x, y: eye.y + dir.y, z: eye.z + dir.z }).getComponent("minecraft:projectile");
        flight.owner = me;
        flight.shoot({ x: dir.x * 3, y: dir.y * 3, z: dir.z * 3 }, { uncertainty: 0 });
      }
    }
  }
  for (const hero of heroes) hero.wounds.push(...hero.body.take().filter(n => n > 0.05));
  const won = !boss.valid || boss.state === "dying", left = won ? 0 : boss.share, seconds = ticks / 20, wounds = heroes.flatMap(h => h.wounds), sum = wounds.reduce((a, b) => a + b, 0);
  // Fiel er bis zum Ende der Zeit nicht, reicht sein Rest für die Hochrechnung
  const whole = won ? seconds : seconds / Math.max(0.05, 1 - left);
  console.warn(`[KAW] KAMPF ${java ? "Java" : "hier"} ${count === 1 ? "allein" : `zu ${count}`}, ${it.id}: ${won ? "" : `nach ${round(seconds, 0)} s noch ${Math.round(left * 100)} %, also `}${round(whole, 0)} s, in der Luft ${Math.round(air / ticks * 100)} %, in Reichweite ${Math.round(heroes.reduce((n, h) => n + h.near, 0) / count / ticks * 100)} %; ${
    fight.hits} Hiebe, ${fight.shots} Pfeile, zusammen ${Math.round(fight.dealt)} von ${Math.round(fight.life)}; je Held ${round(wounds.length / count / seconds * 60)} Treffer je Minute zu ${round(sum / Math.max(1, wounds.length))}, Leben je Minute ${round(sum / count / seconds * 60)}, größter ${round(Math.max(0, ...wounds))}; geheilt ${
    Object.entries(healed).filter(([, n]) => n > 0.005).map(([name, n]) => `${name} ${Math.round(n * 100)} %`).join(", ") || "nichts"}${states.length ? `; ${states.slice(0, 12).join(", ")}` : ""}`);
  t.ok(won || left < 0.75, `${it.id}: Der Kampf kommt nicht voran (${Math.round(left * 100)} %)`);
  fights.delete(boss.entity?.id);
  if (boss.valid) boss.leave();
  place.clean();
}

/** Acht Kämpfe nebeneinander: jeder Gegner allein und zu viert, `rounds`-mal nacheinander. */
export const all = (t, java, { limit = 7200, rounds = 2, only, shift = 0 } = {}) => Promise.all(CASES.filter(it => !only || it.id === only).flatMap((it, i) => [1, 4].map(async count => {
  for (let k = 0; k < rounds; k++) await duel(t, it, (count > 1 ? 3400 : 1000) + 300 * i + 1200 * k + shift, count, java, limit);
})));
