// Glieder: Quetzaras Leib und der des Weltenfressers bestehen hier aus eigenen Wesen, in Java sind sie ein Leib mit dem Boss. Ein Treffer darauf zählt darum genau einmal –
// was der Schlagende dazutut, nicht am Glied und am Boss noch einmal – und bleibt, was er war: ein Hieb, der auslöst, was ein Hieb auslöst, ein Pfeil, ein Funke.
import { armored } from "../boss/core/health.js";
import { summonBoss } from "../boss/core/index.js";
import { rescale } from "../boss/core/party.js";
import { hurt } from "../core/combat.js";
import { afterDamage, onDamage } from "../core/damage.js";
import { stage, steel } from "./lib/boss.js";
import { probe } from "./lib/probe.js";

const OWN = "kingdomsatwar:", round = v => Math.round(v * 100) / 100;
const say = (...parts) => console.warn(`[KAW] MESSUNG ${parts.map(p => (typeof p === "string" ? p : JSON.stringify(p))).join(" ")}`);
/** Ein Glied aus der Mitte, wie viel ein Treffer darauf zählt, und ob sein Leib erst beim Erwachen entsteht. */
const BODIES = {
  quetzara: [boss => boss.data.leib?.limbs[5]?.body?.entity, 0.5],
  world_eater: [boss => boss.data.leib?.parts[3]?.prop?.entity, 0.55, true],
};

probe("glieder", async ({ ok, equal, player, dimension, wait }) => {
  // (so weit, wie der Weltenfresser kreist: Seine Glieder wachsen nur, wo die Welt geladen ist)
  const place = await stage(dimension, { x: 700, size: 72 }), { at } = place, { me } = await player({ at: { x: at.x, y: at.y, z: at.z - 30 } }), body = steel(me);
  let watching = false, weighed = [], landed = [];
  onDamage("Probe: Zuschlag des Schlagenden", 45, hit => {
    if (!watching || hit.attacker?.id !== me.id) return;
    weighed.push(hit.target.typeId.replace(OWN, ""));
    hit.amount *= 2;
  });
  afterDamage("Probe: angekommen", hit => watching && hit.attacker?.id === me.id && landed.push([hit.target.typeId.replace(OWN, ""), hit.cause, hit.melee, hit.scripted, hit.quiet]));
  const arrow = limb => {
    const l = limb.location, shot = dimension.spawnEntity("minecraft:arrow", { x: l.x, y: l.y + 5, z: l.z }), flight = shot.getComponent("minecraft:projectile");
    flight.owner = me;
    flight.shoot({ x: 0, y: -1.6, z: 0 });
  };
  const strikes = {
    Hieb: [limb => limb.applyDamage(20, { cause: "entityAttack", damagingEntity: me }), 20, "entityAttack", true, false, false],
    Funke: [limb => hurt(limb, 20, me, "magic", { quiet: true }), 20, "magic", false, true, true],
    Pfeil: [arrow, undefined, "projectile", false, false, false],
  };
  for (const [name, [limbOf, share, wakes = false]] of Object.entries(BODIES)) {
    const boss = summonBoss(OWN + name, dimension, at, { home: at, awaken: wakes, target: me });
    for (let i = 0; i < 100 && wakes && !boss.fighting; i++) {
      body.heal();
      await wait(5);
    }
    if (!boss.fighting) boss.begin();
    rescale(boss, true, 1);
    // sie bleibt, wo sie ist, und tut nichts
    const calm = () => {
      if (boss.attack) boss.endAttack();
      boss.idle = 1e6;
      boss.fury?.hold(1e6);
    };
    for (let i = 0; i < 100 && !limbOf(boss)?.isValid; i++) {
      calm();
      await wait(1);
    }
    const { x, y, z } = boss.pos, there = boss.data.leib?.parts?.length;
    if (!ok(limbOf(boss)?.isValid, `${name}: kein Glied (${boss.state}, ${[x, y, z].map(Math.round)}, ${there} da)`)) {
      boss.leave();
      continue;
    }
    for (const [what, [strike, base, cause, melee, scripted, quiet]] of Object.entries(strikes)) {
      calm();
      body.heal();
      await wait(12);
      [weighed, landed, watching] = [[], [], true];
      const before = boss.health.currentValue;
      strike(limbOf(boss));
      await wait(what === "Pfeil" ? 8 : 4);
      watching = false;
      const lost = before - boss.health.currentValue, full = base * share * 2, due = (cause === "magic" ? full : armored(full, boss.body.armor, boss.body.toughness)) / boss.tough;
      say(name, what, "kostet", round(lost), "Java", base ? round(due) : "", "Zuschläge an", weighed, "gemeldet", landed);
      equal(weighed, [name], `${name}, ${what}: Der Zuschlag zählt einmal, und zwar am Boss`);
      equal(landed, [[name, cause, melee, scripted, quiet]], `${name}, ${what}: angekommen`);
      if (base) ok(Math.abs(lost - due) < 0.02 * due + 0.05, `${name}, ${what}: ${round(lost)} statt ${round(due)}`);
      else ok(lost > 0, `${name}, ${what}: richtet nichts aus`);
    }
    boss.leave();
    await wait(4);
  }
  body.heal();
  place.clean();
}, { seconds: 240 });                                                          // (bis der große Platz geladen ist, vergehen im Gesamtlauf bis zu zwei Minuten)
