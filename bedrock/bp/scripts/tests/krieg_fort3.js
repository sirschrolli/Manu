// Ein Räuberlager, das alle verlassen (tests/krieg_fort.js, dritter Teil): Hauptmann, Leute und der Gefesselte stehen danach genau einmal da, und kein geworfenes Messer steckt für immer dort.
import { system, world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { BANDITS, BOUND, bind, captiveOf } from "../war/bounty/captive.js";
import { CLOSED, gangOf, setState, wantedOn } from "../war/bounty/gangs.js";
import { settleCamp } from "../war/bounty/hideout.js";
import { throwKnife } from "../war/bounty/knives.js";
import { stage } from "./lib/boss.js";
import { probe } from "./lib/probe.js";

const Y = 120, Z = 300, say = (...x) => console.warn(`[KAW] Fort 3: ${x.map(v => (typeof v === "string" ? v : JSON.stringify(v))).join(" ")}`), wait = ticks => system.waitTicks(ticks);
const there = (dimension, at) => {
  try {
    return !!dimension.getBlock(at);
  } catch {
    return false;
  }
};
async function until(ticks, done) {
  for (let i = 0; i <= ticks; i += 2) {
    if (done()) return i;
    await wait(2);
  }
  return undefined;
}

probe("Fort 3: Räuberlager", async ({ ok, equal, player, dimension }) => {
  const { me } = await player(), x = 9600, field = await stage(dimension, { x, y: Y, z: Z, size: 32 }), folk = () => BANDITS.flatMap(type => dimension.getEntities({ type })), seat = { x: x + 9.5, y: Y, z: Z + 0.5 };
  me.addEffect("resistance", 20000, { amplifier: 255, showParticles: false });
  me.teleport(seat);
  const gang = gangOf(wantedOn(ask("robbed_caravan", { dimension, table: { x, y: Y, z: Z }, target: { x: x + 1500, z: Z }, loot: 0 }))?.gang), knives = () => dimension.getEntities({ type: "kingdomsatwar:thrown_knife" }).length;
  const spots = all => all.map(one => [one.typeId.slice(14), ...["x", "y", "z"].map(key => Math.round(one.location[key] - { x, y: Y, z: Z }[key]))]);
  const fallen = [], by = ({ damagingEntity, damagingProjectile, cause }) => `${cause} ${(damagingProjectile?.typeId ?? "").slice(14)} von ${(damagingEntity?.typeId ?? "niemandem").split(":").at(-1)}`;
  const falls = world.afterEvents.entityDie.subscribe(({ deadEntity, damageSource }) => void (BANDITS.includes(deadEntity.typeId) && fallen.push(`${deadEntity.typeId.slice(14)}: ${by(damageSource)}`)));
  try {
    if (!ok(gang, "keine Bande")) return;
    Object.assign(gang, { x, z: Z });
    if (!ok(settleCamp(dimension, gang), "kein Lager")) return;
    await wait(20);
    const crew = folk().map(one => ({ id: one.id, type: one.typeId.slice(14) })), chiefs = () => folk().filter(one => one.typeId.endsWith("_captain")).length;
    bind(folk().find(one => one.typeId === "kingdomsatwar:bandit"), me);
    await wait(40);
    const tied = () => folk().map(one => captiveOf(one)?.s).filter(s => s === BOUND).length;
    equal([chiefs(), tied()], [1, 1], "Hauptmann und Gefesselter");
    // der Hauptmann wirft noch zwei Messer, da gehen alle
    const chief = folk().find(one => one.typeId.endsWith("_captain")), thrown = [me, me].map(target => throwKnife(chief, target).id);
    await wait(12);
    say("beim Gehen", spots(folk()), "Messer", thrown.map(id => !!world.getEntity(id)?.isValid));
    field.drop();
    me.teleport({ x: 0.5, y: Y, z: 0.5 });
    ok(await until(1600, () => !there(dimension, field.at)) !== undefined, "das Land wird nicht entladen");
    await wait(200);                                                       // (länger, als ein Messer liegen bleibt)
    field.claim();
    ok(await until(1000, () => there(dimension, field.at)) !== undefined, "das Land kommt nicht wieder");
    await wait(10);
    say("gleich danach", spots(folk()), "Messer", thrown.map(id => !!world.getEntity(id)?.isValid), knives());
    equal([folk().length, chiefs(), tied()], [crew.length, 1, 1], "nach der Rückkehr (Räuber, Hauptleute, Gefesselte)");
    // (immer wieder an denselben Fleck: Ihre Hiebe schöben ihn sonst zum Rand des Platzes, und wer ihm folgt, fiele hinunter)
    for (let i = 0; i < 20; i++) {
      me.teleport(seat);
      await wait(20);
    }
    say("später", spots(folk()), "fehlt", crew.filter(({ id }) => !world.getEntity(id)?.isValid).map(({ type }) => type), "gefallen", fallen);
    equal([chiefs(), tied(), crew.length - folk().length], [1, 1, fallen.length], "zwanzig Sekunden später (Hauptleute, Gefesselte, wer fehlt, ist gefallen)");
    equal(thrown.filter(id => world.getEntity(id)?.isValid).length, 0, "Messer, die für immer im Boden stecken");
  } finally {
    world.afterEvents.entityDie.unsubscribe(falls);
    if (gang) setState(gang, CLOSED);
    field.clean();
  }
}, { seconds: 120 });
