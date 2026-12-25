// Gegenprobe zu den Drachen (be_krieg): was beim Absteigen, Ausloggen, Weltwechsel und in der Ferne verloren ging, wie der Odem im Flug und vor der Nase
// eines Feindes gehorcht, Frost, gezielter Biss, Zurückweichen und Wache.
import { InputPermissionCategory, world } from "@minecraft/server";
import { alive, health } from "../core/combat.js";
import { level } from "../core/effects.js";
import { probe } from "./lib/probe.js";
import { giveDragon } from "../companions/admin.js";
import { companionsOf } from "../companions/bond.js";
import { pretend } from "../companions/inputs.js";
import { mountOf, mountUp, passengers, ridingOn, tests } from "../companions/ride.js";
import { petOf, tame } from "../companions/pets.js";
import { command, riderBreath } from "../companions/dragon/index.js";
import { FOLLOW, SIT, flies, stateOf } from "../companions/dragon/data.js";
import { recallAll, strike } from "../companions/dragon/war.js";

const flat = (a, b) => Math.hypot(a.x - b.x, a.z - b.z), n = v => Math.round(v * 10) / 10;
const locked = player => !player.inputPermissions.isPermissionCategoryEnabled(InputPermissionCategory.Dismount);
const untilOf = wait => async (test, ticks, step = 5) => {
  for (let i = 0; i < ticks; i += step) {
    if (test()) return true;
    await wait(step);
  }
  return !!test();
};
/** Ein ausgewachsener Drache mit seinem Herrn im Sattel, `high` Blöcke über der Platte in der Luft. */
async function aloft(me, element, stage, at, high, wait) {
  const dragon = giveDragon(me, element, stage);
  await wait(6);
  dragon.teleport({ x: 0.5, y: at.y, z: 0.5 }, { rotation: { x: 0, y: 0 } });
  mountUp(dragon, me);
  await wait(4);
  pretend(me, { jump: true });
  await wait(3);
  pretend(me, {});
  dragon.teleport({ x: 0.5, y: at.y + high, z: 0.5 }, { rotation: { x: 0, y: 0 } });
  await wait(2);
  return { dragon, state: stateOf(dragon) };
}

probe("Gegenprobe Drachen: nichts geht verloren", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), { me: friend } = await player(), until = untilOf(wait), areas = world.tickingAreaManager;
  const nether = world.getDimension("minecraft:nether");
  const { dragon, state } = await aloft(me, "fire", 5, at, 14, wait), { id } = dragon;
  try {
    // ---- Zu zweit: Auch wer hinten sitzt, fällt nicht hinunter
    ok(mountUp(dragon, friend), "Mitreiter: kein Platz hinter dem Herrn");
    await wait(8);
    ok(passengers(dragon).length === 2 && mountOf(dragon)?.rider.id === me.id && locked(me) && locked(friend), `Mitreiter: ${passengers(dragon).length} sitzen, gesperrt ${locked(me)} ${locked(friend)}`);
    dragon.getComponent("minecraft:rideable").ejectRider(friend);
    await wait(12);
    ok(!locked(friend) && !!friend.getEffect("slow_falling"), "Mitreiter: stürzt ab");
    ok(await until(() => friend.isOnGround, 240), "Mitreiter: kommt nicht unten an");
    equal(health(friend).currentValue, 20, "Mitreiter: Leben nach dem Sturz");
    ok(mountOf(dragon)?.air && locked(me), "der Herr fliegt nicht weiter");
    // ---- Er sitzt schon, wenn das Tier geladen wird: Das Spiel meldet es nicht
    tests.forget(dragon);
    ok(await until(() => mountOf(dragon)?.air, 40, 2), "wer schon oben sitzt, lenkt nicht");
    // ---- Im Flug aus dem Spiel: Beim Wiederkommen holt ihn der Drache ab
    dragon.teleport({ x: 0.5, y: at.y + 30, z: 0.5 });
    await wait(6);
    equal(me.getDynamicProperty(tests.LOCKED), id, "im Flug ist nicht vermerkt, worauf er sitzt");
    dragon.getComponent("minecraft:rideable").ejectRiders();
    await wait(8);
    equal([locked(me), me.getDynamicProperty(tests.LOCKED) ?? null], [false, null], "nach dem Absteigen");
    dragon.teleport({ x: 8, y: at.y, z: 8 });
    me.teleport({ x: 0.5, y: at.y + 40, z: 0.5 });
    await tests.pickUp(me, id);
    ok(await until(() => ridingOn(me)?.id === id && mountOf(dragon)?.air, 20, 2), `sein Drache holt ihn nicht ab (${ridingOn(me)?.typeId}, Höhe ${n(me.location.y - at.y)})`);
    ok(me.location.y > at.y + 25, `er sitzt erst unten wieder auf (${n(me.location.y - at.y)})`);
    // ---- Im Sattel in eine andere Welt
    await areas.createTickingArea("kaw_probe_nether", { dimension: nether, from: { x: -16, y: 64, z: -16 }, to: { x: 16, y: 64, z: 16 } });
    nether.runCommand("fill -12 70 -12 12 84 12 air");
    nether.runCommand("fill -12 69 -12 12 69 12 obsidian");
    me.teleport({ x: 0.5, y: 70, z: 0.5 }, { dimension: nether });
    ok(await until(() => world.getEntity(id)?.isValid && world.getEntity(id).dimension.id === nether.id, 160), `der Drache bleibt in der alten Welt (${world.getEntity(id)?.dimension.id})`);
    await wait(10);
    const came = world.getEntity(id);
    ok(came?.isValid && flat(came.location, me.location) < 14 && !locked(me), `er ist nicht bei mir (${came?.isValid ? n(flat(came.location, me.location)) : "fort"}, gesperrt ${locked(me)})`);
    ok(stateOf(came).saved.stage === 5 && stateOf(came).saved.mode === FOLLOW, "er ist nicht mehr derselbe");
    me.teleport(at, { dimension });
    ok(await until(() => world.getEntity(id)?.isValid && world.getEntity(id).dimension.id === dimension.id, 160), "zurück kommt er nicht mit, wenn man eben erst abgestiegen ist");
    // ---- Außer Sicht: Das Buch weiß, wo er wirklich ist
    const far = { x: 640.5, y: 200, z: 640.5 };
    await areas.createTickingArea("kaw_probe_fern", { dimension, from: { x: 560, y: 0, z: 624 }, to: { x: 655, y: 0, z: 655 } });
    const lost = world.getEntity(id);
    command(stateOf(lost), SIT);
    lost.teleport(far);
    await until(() => companionsOf(me).find(([key]) => key === id)?.[1].at[0] > 600, 160);
    lost.teleport({ ...far, x: 570.5 });
    await wait(3);
    areas.removeTickingArea("kaw_probe_fern");
    ok(await until(() => !world.getEntity(id)?.isValid, 200), "das Land des Drachen ist noch geladen");
    const entry = companionsOf(me).find(([key]) => key === id)?.[1];
    ok(!!entry && Math.abs(entry.at[0] - 570) <= 2, `das Buch schickt den Ruf an die falsche Stelle (${JSON.stringify(entry?.at)} statt 570)`);
  } finally {
    for (const name of ["kaw_probe_nether", "kaw_probe_fern"]) if (areas.hasTickingArea(name)) areas.removeTickingArea(name);
    if (me.dimension.id !== dimension.id) me.teleport(at, { dimension });
    pretend(me);
    world.getEntity(id)?.remove();
  }
}, { seconds: 120 });

probe("Gegenprobe Drachen: Odem und Biss", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), until = untilOf(wait);
  const { dragon, state } = await aloft(me, "ice", 4, at, 3, wait);
  // ---- Ein Feind dicht vor dem Reiter, zu weit für den Hieb: trotzdem Odem
  const near = dimension.spawnEntity("minecraft:husk", { x: 0.5, y: at.y + 5, z: 5 });
  near.addEffect("slow_falling", 400, { amplifier: 0, showParticles: false });
  near.addEffect("slowness", 400, { amplifier: 10, showParticles: false });
  await wait(1);
  const eye = me.getHeadLocation(), to = near.location;
  me.setRotation({ x: Math.atan2(eye.y - to.y - 1, Math.hypot(to.x - eye.x, to.z - eye.z)) * 180 / Math.PI, y: 0 });
  await act("attack");
  ok(await until(() => state.breath > 0, 6, 1), `dicht vor einem Feind speit er nicht (${n(Math.hypot(to.x - eye.x, to.y - eye.y, to.z - eye.z))} Blöcke)`);
  if (near.isValid) near.remove();
  // ---- Frost: Wer ein paar Treffer abbekommt, erstarrt
  const cold = dimension.spawnEntity("minecraft:ravager", { x: 0.5, y: at.y, z: 8 });
  cold.addEffect("slowness", 200, { amplifier: 10, showParticles: false });
  // (dicht über dem Boden: Ein simulierter Reiter behält hier seinen Blick geradeaus, `setRotation` hin oder her)
  dragon.teleport({ x: 0.5, y: at.y + 0.3, z: 0.5 }, { rotation: { x: 0, y: 0 } });
  ok(await until(() => level(cold, "chilled") > 0, 40, 2), `der Odem des Eisdrachen lässt niemanden erstarren (Treffer ${state.frost?.get(cold.id) ?? 0}, Leben ${cold.isValid ? health(cold).currentValue : "tot"})`);
  if (cold.isValid) cold.remove();
  // ---- Zu früh zugeschlagen: Es gilt, sobald er wieder Luft hat – lange vorher sagt er es
  await until(() => !state.breath, 60, 1);
  ok(state.cooldown > 20 && !riderBreath(me) && !state.eager, `er speit ohne Pause (${state.cooldown})`);
  await until(() => state.cooldown <= 8, 100, 1);
  ok(!riderBreath(me) && state.eager > 0, "ein Schlag kurz vor der Zeit wird nicht vermerkt");
  ok(await until(() => state.breath > 0, 14, 1), "und er speit danach nicht von selbst");
  await until(() => !state.breath && !state.cooldown, 140, 5);
  // ---- In voller Fahrt: Der Strahl trifft, was der Reiter ansieht
  dragon.getComponent("minecraft:rideable").ejectRiders();
  pretend(me);
  await wait(4);
  dragon.teleport({ x: 0.5, y: at.y, z: -6 }, { rotation: { x: 0, y: 0 } });
  me.teleport({ x: -13, y: at.y, z: -13 });
  await until(() => !flies(state), 120);
  command(state, FOLLOW);
  // ---- Einer unter dem Hals: ein paar Schritte zurück
  const small = dimension.spawnEntity("minecraft:zombie", { x: dragon.location.x, y: at.y, z: dragon.location.z + 1.4 });
  for (const effect of ["fire_resistance", "resistance"]) small.addEffect(effect, 600, { amplifier: 3, showParticles: false });
  small.addEffect("slowness", 600, { amplifier: 10, showParticles: false });
  await wait(2);
  small.applyDamage(1, { cause: "entityAttack", damagingEntity: me });
  ok(await until(() => state.foe?.id === small.id, 20, 1), "er stellt sich nicht, wenn sein Herr kämpft");
  const from = flat(dragon.location, small.location);
  let most = from;
  for (let i = 0; i < 60 && alive(small); i++) {
    await wait(1);
    most = Math.max(most, flat(dragon.location, small.location));
  }
  ok(most > from + 0.6, `er weicht nicht zurück (${n(from)} → ${n(most)})`);
  if (small.isValid) small.remove();
  await wait(4);
  // ---- Wache: ein Schütze, der von fern auf den Herrn zielt
  me.teleport({ x: 0.5, y: at.y, z: -13.5 }, { rotation: { x: 0, y: 0 } });
  dragon.teleport({ x: 5, y: at.y, z: -12 });
  me.addEffect("resistance", 400, { amplifier: 4, showParticles: false });
  await until(() => !state.foe, 40);
  const archer = dimension.spawnEntity("minecraft:skeleton", { x: 0.5, y: at.y, z: 2.5 }, { initialRotation: 180 });
  archer.addEffect("fire_resistance", 600, { amplifier: 0, showParticles: false });
  const whole = health(me).currentValue, life = health(archer).currentValue;
  let warned = false;
  for (let i = 0; i < 160 && alive(archer) && !warned; i++) {
    await wait(1);
    warned = state.foe?.id === archer.id;
  }
  ok(warned, `er bemerkt den Schützen nicht (${n(flat(me.location, archer.isValid ? archer.location : me.location))} Blöcke, Leben ${whole} → ${health(me).currentValue})`);
  ok(await until(() => !alive(archer) || health(archer).currentValue < life, 200), "er tut ihm nichts");
  if (archer.isValid) archer.remove();
}, { seconds: 90 });

probe("Gegenprobe Drachen: weit fort", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player(), until = untilOf(wait), areas = world.tickingAreaManager;
  const dragon = giveDragon(me, "water", 5), { id } = dragon, state = stateOf(dragon);
  try {
    await wait(6);
    // ---- Er fliegt noch, und sein Herr ist längst weiter: nachkommen
    await areas.createTickingArea("kaw_probe_weit", { dimension, from: { x: -80, y: 0, z: -16 }, to: { x: 16, y: 0, z: 16 } });
    dragon.teleport({ x: 0.5, y: at.y + 12, z: 0.5 });
    command(state, FOLLOW);
    dragon.triggerEvent("kaw:be_flying");
    state.lage = "flying";
    me.teleport({ x: -70, y: at.y + 20, z: 0.5 });
    me.addEffect("slow_falling", 400, { amplifier: 0, showParticles: false });
    ok(await until(() => flat(dragon.location, me.location) < 40, 80), `im Flug kommt er nicht nach (${n(flat(dragon.location, me.location))} Blöcke, ${state.lage})`);
    me.teleport(at);
    areas.removeTickingArea("kaw_probe_weit");
    ok(await until(() => flat(dragon.location, me.location) < 40, 120), "und nicht zurück");
    // ---- Luftangriff auf einen Ort, an dem niemand ist: Er kommt an, nicht nur bis an den Rand des geladenen Landes
    const place = { x: 150.5, y: at.y, z: 0.5 };
    strike([state], place, me);
    let near = Infinity;
    ok(await until(() => {
      if (dragon.isValid) near = Math.min(near, flat(dragon.location, place));
      return near < 24;
    }, 600), `der Drache kommt nur bis auf ${n(near)} Blöcke heran (${dragon.isValid ? n(dragon.location.x) : "fort"})`);
    const land = areas.getAllTickingAreas().map(a => a.identifier).filter(name => name.startsWith("kaw_drache_"));
    ok(land.length <= 3, `zu viel Land unterwegs (${land})`);
    recallAll([state], me);
    ok(await until(() => world.getEntity(id)?.isValid && flat(world.getEntity(id).location, me.location) < 40, 200), "er kommt nach dem Rückruf nicht heim");
    await wait(30);
    ok(!areas.getAllTickingAreas().some(a => a.identifier.startsWith("kaw_drache_")), "sein Land bleibt geladen");
  } finally {
    if (areas.hasTickingArea("kaw_probe_weit")) areas.removeTickingArea("kaw_probe_weit");
    world.getEntity(id)?.remove();
  }
}, { seconds: 90 });

probe("Gegenprobe Greif: ohne Eingabe tiefer", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player(), until = untilOf(wait);
  const griffin = dimension.spawnEntity("kingdomsatwar:griffin", { x: 0.5, y: at.y, z: 0.5 }, { initialRotation: 0 });
  griffin.triggerEvent("minecraft:ageable_grow_up");
  await wait(2);
  tame(petOf(griffin), me, FOLLOW);
  griffin.triggerEvent("kaw:saddle_on");
  await wait(3);
  mountUp(griffin, me);
  await wait(4);
  pretend(me, { jump: true });
  await wait(3);
  pretend(me, {});
  griffin.teleport({ x: 0.5, y: at.y + 6, z: 0.5 });
  await wait(20);
  const high = griffin.location.y;
  await wait(40);
  const sunk = high - griffin.location.y;
  ok(sunk > 1.2 && sunk < 3.5, `er sinkt ${n(sunk)} Blöcke in zwei Sekunden (in Java gut zwei)`);
  ok(await until(() => !mountOf(griffin)?.air, 160, 2), "er setzt nicht von selbst auf");
  pretend(me);
  griffin.remove();
}, { seconds: 40 });
