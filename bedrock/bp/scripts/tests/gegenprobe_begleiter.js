// Gegenprobe zu den Drachen (be_krieg): was beim Absteigen, Ausloggen, Weltwechsel und in der Ferne verloren ging, wie der Odem im Flug und vor der Nase
// eines Feindes gehorcht, Frost, gezielter Biss, Zurückweichen und Wache.
import { InputPermissionCategory, ItemStack, world } from "@minecraft/server";
import { alive, health } from "../core/combat.js";
import { level } from "../core/effects.js";
import { probe } from "./lib/probe.js";
import { giveBeast, giveDragon } from "../companions/admin.js";
import { companionsOf, ownerId } from "../companions/bond.js";
import { pretend } from "../companions/inputs.js";
import { mountOf, mountUp, passengers, ridingOn, tests } from "../companions/ride.js";
import { order, petOf, tame } from "../companions/pets.js";
import { command, riderBreath } from "../companions/dragon/index.js";
import { FOLLOW, SIT, flies, stateOf } from "../companions/dragon/data.js";
import { canIncubate } from "../companions/dragon/egg.js";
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

// Der Erddrache will es dunkel: Fels, Laub oder Wasser über dem Ei genügen (wie in Java), Glas nicht
probe("Gegenprobe Drachen: Himmel über dem Ei", async ({ equal, dimension, at, wait }) => {
  const egg = dimension.getBlock({ x: 0, y: at.y, z: 0 }), roof = dimension.getBlock({ x: 0, y: at.y + 6, z: 0 }), found = {};
  egg.setType("kingdomsatwar:earth_dragon_egg");
  for (const id of ["air", "stone", "oak_leaves", "oak_stairs", "glass"]) {
    roof.setType(`minecraft:${id}`);
    await wait(1);
    found[id] = !!canIncubate(egg);
  }
  roof.setType("minecraft:air");
  egg.setType("minecraft:air");
  equal(found, { air: false, stone: true, oak_leaves: true, oak_stairs: true, glass: false }, "brütet unter");
}, { seconds: 10 });

// Wer im Flug stirbt: Der Drache landet, wo er ist, und bleibt seiner; nach dem Wiederkommen ist nichts mehr gesperrt
probe("Gegenprobe Drachen: Tod im Sattel", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), until = untilOf(wait);
  const { dragon, state } = await aloft(me, "nature", 4, at, 12, wait), { id } = dragon, whole = health(dragon).currentValue;
  ok(mountOf(dragon)?.air && locked(me), "er fliegt nicht");
  me.applyDamage(1e5, { cause: "override" });
  ok(await until(() => !mountOf(dragon), 60, 2), "der Drache trägt einen Toten");
  await wait(20);
  await act("respawn");
  await wait(20);
  equal([locked(me), me.getDynamicProperty(tests.LOCKED) ?? null, alive(me)], [false, null, true], "nach dem Wiederkommen (gesperrt, Vermerk, lebt)");
  ok(await until(() => dragon.isValid && !flies(state) && dragon.isOnGround, 400), `er landet nicht (${dragon.isValid ? n(dragon.location.y - at.y) : "fort"} über dem Boden, ${state.lage})`);
  equal([dragon.id, state.saved.owner === me.id, state.saved.mode, health(dragon).currentValue >= whole], [id, true, FOLLOW, true], "derselbe Drache, sein Herr, folgt, unverletzt");
  me.teleport({ x: dragon.location.x + 2, y: at.y, z: dragon.location.z });
  ok(mountUp(dragon, me) && await until(() => ridingOn(me)?.id === id, 10, 1), "man kann nicht wieder aufsitzen");
  dragon.getComponent("minecraft:rideable").ejectRiders();
  await wait(4);
  ok(!locked(me), "am Boden abgestiegen und doch gesperrt");
  dragon.remove();
}, { seconds: 60 });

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
  // ---- Über den Wolken: Oberhalb der Welt (320) wirft das Spiel, wenn man dort nach Blöcken fragt – der Odem trifft trotzdem
  dragon.teleport({ x: 0.5, y: 318.4, z: 0.5 }, { rotation: { x: 0, y: 0 } });
  await wait(4);
  dimension.runCommand("fill -1 317 7 2 317 9 glass");
  const high = dimension.spawnEntity("minecraft:husk", { x: 0.5, y: 318, z: 8 });
  high.addEffect("fire_resistance", 200, { amplifier: 0, showParticles: false });
  let hits = 0;
  const count = world.afterEvents.entityHurt.subscribe(({ hurtEntity }) => void (hurtEntity.id === high.id && hits++));
  await wait(2);
  ok(riderBreath(me), "über den Wolken speit er nicht");
  ok(await until(() => hits > 0, 30, 1), `über den Wolken trifft er nicht (Feind auf ${n(high.isValid ? high.location.y : 0)}, Auge ${n(me.getHeadLocation().y)})`);
  world.afterEvents.entityHurt.unsubscribe(count);
  dimension.runCommand("fill -1 317 7 2 317 9 air");
  if (high.isValid) high.remove();
  await until(() => !state.breath && !state.cooldown, 140, 5);
  dragon.teleport({ x: 0.5, y: at.y + 2, z: 0.5 });
  await wait(4);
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
    const land = areas.getAllTickingAreas().map(a => a.identifier).filter(name => name.startsWith("kaw_drache"));
    ok(land.length <= 1, `zu viel Land unterwegs (${land})`);
    recallAll([state], me);
    ok(await until(() => world.getEntity(id)?.isValid && flat(world.getEntity(id).location, me.location) < 40, 200), "er kommt nach dem Rückruf nicht heim");
    await wait(30);
    ok(!areas.getAllTickingAreas().some(a => a.identifier.startsWith("kaw_drache")), "sein Land bleibt geladen");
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

// Junge: Wen man füttert, der findet zueinander (dem Greif fehlte der Trieb dazu); die Jungen zahmer Eltern tragen deren Gestalt und gehören deren Herrn.
// Jäger und Beute getrennt – sonst flieht sie, statt sich zu paaren.
const FAMILIES = {
  Begleiter: [
    ["kingdomsatwar:griffin", "minecraft:rabbit", 1], ["kingdomsatwar:snow_leopard", "minecraft:rabbit", 1], ["kingdomsatwar:truffle_pig", "minecraft:brown_mushroom", 2],
    ["kingdomsatwar:bloodhound", "minecraft:beef", 1], ["kingdomsatwar:ember_salamander", "minecraft:magma_cream", 1], ["kingdomsatwar:giant_turtle", "minecraft:seagrass", null],
  ],
  "Reittiere und Jäger": [
    ["kingdomsatwar:mammoth", "minecraft:golden_carrot"], ["kingdomsatwar:primeval_elk", "minecraft:golden_apple"], ["minecraft:donkey", "minecraft:golden_carrot"],
    ["kingdomsatwar:wildcat", "minecraft:cod"], ["minecraft:fox", "minecraft:sweet_berries"],
  ],
  Weide: [
    ["kingdomsatwar:goose", "minecraft:wheat"], ["kingdomsatwar:deer", "minecraft:apple"], ["kingdomsatwar:wild_boar", "minecraft:carrot"], ["kingdomsatwar:giant_crab", "minecraft:kelp"],
    ["minecraft:goat", "minecraft:wheat"], ["minecraft:cow", "minecraft:wheat"], ["minecraft:pig", "minecraft:carrot"], ["minecraft:sheep", "minecraft:wheat"],
    ["minecraft:chicken", "minecraft:wheat_seeds"],
  ],
};
for (const [title, families] of Object.entries(FAMILIES)) probe(`Gegenprobe Nachwuchs: ${title}`, async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), until = untilOf(wait), LOOK = "kingdomsatwar:look", bag = me.getComponent("minecraft:inventory").container;
  const herds = families.map(([id, food, look], i) => {
    const x = -10 + 5 * (i % 5), z = -5 + 9 * Math.floor(i / 5);
    return { id, food, look, pair: [-0.9, 0.9].map(d => dimension.spawnEntity(id, { x: x + d, y: at.y, z })) };
  });
  const everyone = herds.flatMap(({ pair, look }) => pair.map(beast => ({ beast, look })));
  await wait(2);
  for (const { beast } of everyone) {
    if (beast.hasComponent("minecraft:is_baby")) beast.triggerEvent("minecraft:ageable_grow_up");
    beast.addEffect("resistance", 2400, { amplifier: 4, showParticles: false });
  }
  await wait(3);
  for (const { beast, look } of everyone) {
    if (look !== undefined) {
      if (look !== null) beast.setProperty(LOOK, look);
      tame(petOf(beast), me, FOLLOW);
    } else beast.getComponent("minecraft:tamemount")?.tameToPlayer(false, me);
    if (beast.typeId.endsWith("wildcat")) beast.triggerEvent("kaw:trust");
  }
  await wait(6);
  me.selectedSlotIndex = 0;
  // (die Kleinen sind noch schutzlos: Fuchs und Leopard holten sie, ehe hier jemand nachsieht)
  const born = new Map(), watch = world.afterEvents.entitySpawn.subscribe(({ entity, cause }) => {
    if (cause !== "Born" || !entity.isValid) return;
    entity.addEffect("resistance", 2400, { amplifier: 4, showParticles: false });
    born.set(entity.typeId, entity);
  });
  const child = ({ id }) => born.get(id);
  for (let round = 0; round < 4 && herds.some(herd => !child(herd)); round++) {
    for (const herd of herds) if (!child(herd)) for (const beast of herd.pair) {
      if (!beast.isValid) continue;
      bag.setItem(0, new ItemStack(herd.food, 16));
      me.isSneaking = /:(deer|fox)$/.test(beast.typeId);                     // (vor einem, der aufrecht kommt, laufen sie davon)
      me.teleport({ x: beast.location.x, y: at.y, z: beast.location.z - beast.getAABB().extent.z - 1 }, { facingLocation: beast.location });
      await wait(1);
      if (beast.isValid) await act("interactEntity", beast.id);
    }
    await until(() => herds.every(child), 160);
  }
  await wait(8);
  world.afterEvents.entitySpawn.unsubscribe(watch);
  me.isSneaking = false;
  for (const herd of herds) {
    const young = child(herd), name = herd.id.split(":")[1], parent = herd.pair.find(beast => beast.isValid);
    if (!ok(!!young?.isValid, `${name}: kein Junges (${herd.pair.filter(beast => beast.isValid).length} Eltern, ${young ? "geboren und fort" : "keines geboren"})`)) continue;
    const [pace, usual] = [young, parent ?? young].map(beast => beast.getComponent("minecraft:movement").currentValue);
    ok(pace < usual * 1.5, `${name}: Das Junge rast davon (Tempo ${n(pace)} statt ${n(usual)})`);
    if (parent?.hasComponent("minecraft:is_tamed") && herd.look === undefined) {                // Reittiere: Ein Fohlen will selbst gezähmt sein, sonst trüge es nie einen Sattel
      young.triggerEvent("minecraft:ageable_grow_up");
      await wait(3);
      const mount = young.getComponent("minecraft:tamemount"), born = mount?.isTamed;
      mount?.tameToPlayer(false, me);
      await wait(3);
      equal([born, young.hasComponent("minecraft:is_tamed"), !!young.getComponent("minecraft:inventory")], [false, true, true], `${name}: Fohlen von Geburt zahm, danach gezähmt, trägt einen Sattel`);
    }
    if (herd.look === undefined) continue;
    equal([herd.look === null ? null : young.getProperty(LOOK), ownerId(young) === me.id, young.hasComponent("minecraft:is_tamed")], [herd.look, true, true], `${name}: Gestalt, Herr, zahm`);
  }
}, { seconds: 100 });

// Der Glutsalamander läuft über Lava wie über festen Boden und folgt seinem Herrn hinüber; Wasser bekommt ihm nicht
probe("Gegenprobe Tiere: über die Lava", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player(), until = untilOf(wait), y = at.y - 1;
  const fill = (from, to, block) => dimension.runCommand(`fill ${from.join(" ")} ${to.join(" ")} ${block}`);
  fill([-16, y - 1, -4], [16, y - 1, 4], "stone");
  fill([-16, y, -2], [16, y, 2], "lava");
  try {
    const beast = dimension.spawnEntity("kingdomsatwar:ember_salamander", { x: 0.5, y: at.y + 0.3, z: 0.5 });
    await wait(2);
    if (beast.hasComponent("minecraft:is_baby")) beast.triggerEvent("minecraft:ageable_grow_up");
    tame(petOf(beast), me, SIT);
    const whole = health(beast).currentValue, heights = [];
    for (let i = 0; i < 100; i++) {
      await wait(1);
      heights.push(beast.location.y - y);
    }
    const usual = heights.slice(40).sort((a, b) => a - b)[30];
    console.warn("[KAW] Glut: Höhe über dem Grund der Lava", heights.filter((h, i) => i % 5 === 0).map(n).join(" "));
    ok(usual > 0.6 && health(beast).currentValue >= whole, `er sinkt in die Lava ein (${n(usual)} über ihrem Grund, Leben ${whole} → ${n(health(beast).currentValue)})`);
    // hinüber zu ihrem Herrn: vier nebeneinander (weiter als zwölf Blöcke fort holt sie das Spiel mit einem Sprung)
    me.teleport({ x: 0.5, y: at.y, z: 7.4 });
    const herd = [beast, ...[-3.5, -1.2, 2.2].map(x => dimension.spawnEntity("kingdomsatwar:ember_salamander", { x, y: at.y, z: -3.5 }))];
    beast.teleport({ x: 0.5, y: at.y, z: -3.5 });
    await wait(2);
    for (const one of herd) {
      if (one.hasComponent("minecraft:is_baby")) one.triggerEvent("minecraft:ageable_grow_up");
      if (one !== beast) tame(petOf(one), me, FOLLOW);
      else order(petOf(one), FOLLOW);
    }
    const ways = herd.map(() => []);
    await until(() => {
      herd.forEach((one, i) => one.isValid && ways[i].push(one.location.z));
      return herd.every(one => one.location.z > 3.5);
    }, 400, 2);
    // (wer drüben war, darf dort auch wieder umherstreifen)
    const walked = ways.filter(way => Math.max(...way) > 3.5 && way.filter(z => Math.abs(z - 0.5) < 2).length > 4);
    ok(walked.length >= 3, `über die Lava kamen nur ${walked.length} von 4 (${ways.map(way => way.filter((z, i) => i % 12 === 0).map(n).join(" ")).join(" | ")})`);
    ok(herd.every(one => alive(one)) && health(beast).currentValue >= whole, "die Lava verbrennt sie");
    herd.slice(1).forEach(one => one.remove());
    // Wasser
    const dry = health(beast).currentValue;
    fill([-1, at.y, 6], [2, at.y, 8], "water");
    beast.teleport({ x: 0.5, y: at.y, z: 7.5 });
    ok(await until(() => !alive(beast) || health(beast).currentValue < dry, 60), "Wasser schadet ihm nicht");
    fill([-6, at.y, 1], [7, at.y, 15], "air");
    beast.remove();
  } finally {
    fill([-16, y, -2], [16, y, 2], "stone");
  }
}, { seconds: 40 });

// Jedes siebte Reittier erscheint als Junges: Vom Spielleiter bekommt man es trotzdem groß und zahm
probe("Gegenprobe Spielleiter: Reittiere", async ({ equal, player, wait }) => {
  const { me } = await player();
  const beasts = ["mammoth", "primeval_elk", "donkey", "griffin"].flatMap(name => Array.from({ length: 6 }, () => giveBeast(me, name)));
  await wait(12);
  const wrong = beasts.filter(beast => !beast.hasComponent("minecraft:is_tamed") || beast.hasComponent("minecraft:is_baby") || ownerId(beast) !== me.id);
  equal(wrong.map(beast => beast.typeId), [], "nicht groß und zahm");
  beasts.forEach(beast => beast.remove());
  me.getComponent("minecraft:inventory").container.clearAll();
}, { seconds: 20 });
