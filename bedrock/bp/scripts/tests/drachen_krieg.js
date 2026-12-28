// Der eigene Drache im Krieg (Abendrunde vom 27.12.2026): Was befiehlt das Horn, und kommt er dort an, wohin es ihn schickt – und wieder zurück?
import { ItemStack, world } from "@minecraft/server";
import { giveDragon } from "../companions/admin.js";
import { companionsOf } from "../companions/bond.js";
import { FOLLOW, SIT, stateOf } from "../companions/dragon/data.js";
import { command } from "../companions/dragon/index.js";
import { horn, nearestEnemy, recallAll, strike } from "../companions/dragon/war.js";
import { summonBoss } from "../boss/core/define.js";
import { reports } from "../core/press.js";
import { probe } from "./lib/probe.js";

const n = v => Math.round(v * 100) / 100;
const flat = (a, b) => Math.hypot(a.x - b.x, a.z - b.z);

probe("Drachen: Horn", async ({ equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), bag = me.getComponent("minecraft:inventory").container;
  const dragon = giveDragon(me, "earth", 4), state = stateOf(dragon);
  await wait(6);
  dragon.teleport({ x: 12.5, y: at.y, z: 12.5 });
  command(state, SIT);
  me.selectedSlotIndex = 0;
  bag.setItem(0, new ItemStack("kingdomsatwar:dragon_horn"));
  me.teleport({ x: -12.5, y: at.y, z: -12.5 }, { rotation: { x: -80, y: 0 } });
  await wait(4);
  await act("use", 0);
  for (let i = 0; i < 200 && flat(me.location, dragon.location) > 14; i += 5) await wait(5);
  const entry = companionsOf(me).find(([key]) => key === dragon.id)?.[1];
  equal([flat(me.location, dragon.location) <= 14, state.saved.mode, entry?.m], [true, FOLLOW, FOLLOW], `„kehrt zu dir zurück“: Er kommt auch, wenn er saß (${n(flat(me.location, dragon.location))} Blöcke, ${state.lage})`);
  // Ein langer Druck ist ein Befehl: Er zeigt auf den Boden, hält fest und hebt dabei den Kopf
  dragon.teleport({ x: 12.5, y: at.y, z: 12.5 });
  me.teleport({ x: -12.5, y: at.y, z: -12.5 });
  await wait(40);
  me.setRotation({ x: 25, y: -45 });
  await wait(2);
  const look = me.getViewDirection();
  await act("use", 0);
  await wait(2);
  const told = !!state.order?.at;
  // (so dicht meldet nur ein Gerät eine gehaltene Taste, ein Probenspieler höchstens alle zehn Ticks: Darum sagt es die Probe selbst, und wie das Spiel schweigt sie, solange das Horn ruht)
  const stack = bag.getItem(0);
  for (let i = 0; i < 20; i++) {
    me.setRotation({ x: -80, y: 0 });
    if (!stack.getComponent("minecraft:cooldown")?.getCooldownTicksRemaining(me)) reports({ source: me, itemStack: stack });
    await wait(4);
  }
  equal([told, !!state.order?.at], [true, true], `beim Festhalten des Horns widerruft er seinen eigenen Befehl (Luftangriff befohlen, danach noch gültig; Blick ${n(look.x)} ${n(look.y)} ${n(look.z)})`);
  await wait(20);
  await act("use", 0);
  await wait(4);
  equal(!!state.order, false, "neu gedrückt ruft er ihn zurück");
  // Beim Luftangriff auf einen Ort weckt er keinen Boss, der dort schläft (wie in Java 1.1); ein Zombie daneben ist trotzdem dran
  const place = { x: 6.5, y: at.y, z: 6.5 }, sleeper = summonBoss("kingdomsatwar:fire_mage", dimension, place, { awaken: false }), before = nearestEnemy(state, place, 20)?.typeId ?? "niemand";
  const zombie = dimension.spawnEntity("minecraft:zombie", { x: 2.5, y: at.y, z: 9.5 });
  await wait(2);
  equal([sleeper?.state, before, nearestEnemy(state, place, 20)?.id === zombie.id], ["sleep", "niemand", true], "ein schlafender Boss ist kein Ziel");
  zombie.remove();
  if (sleeper?.valid) sleeper.entity.remove();
  dragon.remove();
  // Zu jung: ein eigener Satz (fehlte der Text, stünde es im Protokoll)
  const young = giveDragon(me, "earth", 1);
  await wait(34);
  equal(horn(me), "none", "ein Schlüpfling zieht nicht in den Krieg");
  bag.setItem(0, undefined);
  young.remove();
}, { seconds: 60 });

// Der Weg führt über Land, das niemand geladen hält: Am Rand springt er hinüber (companions/dragon/errand.js). Über dem Ziel kreist er in etwa 24 Blöcken Abstand. Mit dem wandernden
// Land von 1.0.12 hing er auf drei von acht Flügen 52 bis 66 Blöcke davor in der Luft, auch „weit fort“ in gegenprobe_begleiter war deshalb mal rot, mal grün.
probe("Drachen: Kriegsflug in die Ferne", async ({ equal, player, at, wait }) => {
  const { me } = await player(), { id } = giveDragon(me, "water", 5), out = [], hung = [];
  let spent = 0, most = 0;
  /** Wartet, bis er näher als `reach` an `place` ist: [nächster Abstand, Ticks] */
  const until = async (place, reach, limit) => {
    let near = Infinity, ticks = 0;
    for (; ticks < limit && near >= reach; ticks += 5) {
      await wait(5);
      const dragon = world.getEntity(id), areas = world.tickingAreaManager.getAllTickingAreas().filter(area => area.identifier.startsWith("kaw_drache"));
      if (dragon?.isValid) near = Math.min(near, flat(dragon.location, place));
      most = Math.max(most, areas.reduce((sum, area) => sum + area.chunkCount, 0));
    }
    spent += ticks;
    return [n(near), ticks];
  };
  await wait(6);
  for (const [x, z] of [[150.5, 0.5], [0.5, 150.5], [-150.5, 0.5], [0.5, -150.5], [105.5, 105.5], [-105.5, 105.5], [-105.5, -105.5], [105.5, -105.5]]) {
    const place = { x, y: at.y, z }, dragon = world.getEntity(id);
    if (spent > 2700 || !dragon?.isValid) break;
    dragon.teleport({ x: 0.5, y: at.y + 6, z: 0.5 });
    await wait(4);
    strike([stateOf(dragon)], place, me);
    const there = await until(place, 32, 400), away = world.getEntity(id);
    if (away?.isValid) recallAll([stateOf(away)], me);
    const back = await until(me.location, 40, 400);
    out.push([there, back]);
    if (there[0] >= 32 || back[0] >= 40) hung.push([x, z, there, back]);
  }
  await wait(30);
  const left = world.tickingAreaManager.getAllTickingAreas().map(area => area.identifier).filter(name => name.startsWith("kaw_drache"));
  console.warn("[KAW] Hand: Kriegsflug in die Ferne, je Flug [hin: Abstand, Ticks], [zurück: Abstand, Ticks]", JSON.stringify(out), "höchstens geladene Chunks", most, "danach", JSON.stringify(left));
  equal([out.length >= 5, hung, left], [true, [], []], "mindestens fünf Flüge, keiner bleibt unterwegs hängen, danach bleibt kein Land geladen");
  world.getEntity(id)?.remove();
}, { seconds: 220 });
