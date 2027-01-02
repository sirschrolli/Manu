// Hält die Welt an, während ein Monster mitten in einer Kunst steckt (im eigenen Spiel geschieht das, sobald man sie verlässt), kennt danach kein Script mehr diesen Kampf – das Monster aber
// ist gespeichert, wie es eben dastand (Nachprüfung vom 27.12.2026): festgehalten, mit gesenktem Kopf, in Stein, im Panzer. Kommt man wieder, muss es laufen und aussehen wie sonst auch.
// (Nachgestellt: Es wird festgehalten, wie eine Kunst es tut, sein Land wird entladen und wieder geladen. Die Kunst selbst läuft nicht, denn die Ticks gehen hier weiter und beendeten sie.)
import { world } from "@minecraft/server";
import { hasPose, pose } from "../core/body.js";
import { write } from "../core/store.js";
import { STYLE, fightOf } from "../mobs/fight.js";
import { pace } from "../mobs/pace.js";
import { withLoaded } from "../world/load.js";
import { settle } from "../world/places.js";
import { probe } from "./lib/probe.js";

const OWN = "kingdomsatwar:", STONE = `${OWN}stone`, SPOT = { x: 5200, y: 180, z: -5200 }, BOX = { x0: SPOT.x - 15, z0: SPOT.z - 15, x1: SPOT.x + 15, z1: SPOT.z + 15 };
/** Wesen -> die Haltung, die eine seiner Künste ihm gibt und an ihrem Ende wieder nimmt; sein eigenes Tempo, wenn der, der es rief, ihm eines gab (ein Rasender im Dungeon) */
const CAST = [["minecraft:zombie"], ["minecraft:wither_skeleton"], [`${OWN}night_ram`, "lowered"], [`${OWN}soul_heron`, "flying"], [`${OWN}basilisk`, "spread"], [`${OWN}yeti`, "holding"], [`${OWN}centaur`, "aim"],
  [`${OWN}frost_spirit`], [`${OWN}clockwork_soldier`, "flag_blend"], [`${OWN}frost_tortoise`, "flag_blend"], [`${OWN}gear_roller`, "flag_blend"], [`${OWN}bone_caller`], ["minecraft:husk", undefined, 1.25]];
const round = n => Math.round(n * 1e4) / 1e4;
const speeds = mob => ["minecraft:movement", "minecraft:flying_speed"].map(name => mob.getComponent(name)).map(part => (part ? round(part.currentValue ?? part.value) : null));

probe("Monster: neu geladen", async ({ ok, equal, dimension, wait }) => {
  for (const cx of [-1, 0, 1]) for (const cz of [-1, 0, 1]) settle("overworld", Math.floor(SPOT.x / 256) + cx, Math.floor(SPOT.z / 256) + cz);
  const herd = [];
  await withLoaded(dimension, BOX, async () => {
    dimension.runCommand(`fill ${SPOT.x - 14} ${SPOT.y - 1} ${SPOT.z - 14} ${SPOT.x + 14} ${SPOT.y - 1} ${SPOT.z + 14} stone`);
    CAST.forEach(([id, stance, share = 1], i) => {
      const mob = dimension.spawnEntity(id, { x: SPOT.x - 10.5 + (i % 4) * 7, y: SPOT.y, z: SPOT.z - 7.5 + Math.floor(i / 4) * 7 }, { initialPersistence: true }), legs = mob.getComponent("minecraft:movement");
      if (share !== 1) legs.setCurrentValue(legs.defaultValue * share);
      herd.push({ id: mob.id, name: id.split(":")[1], mob, stance, share });
    });
    await wait(4);
    for (const { mob } of herd) fightOf(mob)?.setStyle({ temper: "RASEND", move: null, tempo: 1 }), write(mob, STYLE, { temper: "RASEND", move: null, tempo: 1 });
    await wait(8);
    equal(herd.filter(({ mob }) => mob.getDynamicProperty("kaw:pace") !== undefined).map(({ name }) => name), herd.some(({ mob }) => mob.getDynamicProperty("kaw:pace")) ? ["husk"] : [], "ein eigenes Tempo gemerkt");
    for (const one of herd) {
      one.before = speeds(one.mob);
      pace(one.mob, "Kunst", 0);
      if (one.stance) pose(one.mob, one.stance, true);
    }
    herd.find(one => one.name === "basilisk").mob.setProperty(STONE, 1);
    await wait(3);
    for (const one of herd) one.during = speeds(one.mob);
  }, "probe");
  for (let i = 0; i < 60 && herd.some(({ id }) => world.getEntity(id)); i++) await wait(10);
  if (!equal(herd.filter(({ id }) => world.getEntity(id)).map(({ name }) => name), [], "noch geladen")) return;
  await withLoaded(dimension, BOX, async () => {
    for (let i = 0; i < 200 && herd.some(one => !one.first); i++) {
      for (const one of herd) {
        const mob = one.first ? undefined : world.getEntity(one.id);
        if (mob?.isValid) Object.assign(one, { mob, first: speeds(mob) });
      }
      await wait(1);
    }
    await wait(40);
    const there = herd.filter(({ mob, first }) => first && mob.isValid);
    equal(there.length, herd.length, "wieder da");
    for (const one of there) one.after = speeds(one.mob);
    console.warn("[KAW] NEU GELADEN [laufen, fliegen] vorher, dabei, beim Laden, danach:", JSON.stringify(there.map(({ name, before, during, first, after }) => [name, before, during, first, after])));
    equal(there.filter(({ before, after }) => before.some((n, i) => n && after[i] < n * 0.75)).map(({ name }) => name), [], "wie angewurzelt");
    const { mob: frantic, share } = there.find(one => one.share !== 1) ?? {}, legs = frantic?.getComponent("minecraft:movement");
    ok(legs && Math.abs(legs.currentValue / legs.defaultValue - share) < 0.03, `der Rasende läuft nur noch wie alle anderen: ${round(legs?.currentValue / legs?.defaultValue)} statt ${share}`);
    equal(there.filter(({ mob, stance }) => stance && hasPose(mob, stance)).map(({ name, stance }) => `${name} ${stance}`), [], "noch in der Haltung einer Kunst");
    ok(!there.find(({ name }) => name === "basilisk")?.mob.getProperty(STONE), "der Basilisk ist noch zu Stein");
    for (const { mob } of there) mob.remove();
    dimension.runCommand(`fill ${SPOT.x - 14} ${SPOT.y - 1} ${SPOT.z - 14} ${SPOT.x + 14} ${SPOT.y - 1} ${SPOT.z + 14} air`);
  }, "probe");
}, { seconds: 90 });

// Eine Riesenkrabbe beruhigt sich nach fünfzehn Sekunden – auch die, die beim Verlassen der Welt gerade zornig war (dass sie sich beruhigen sollte, wusste nur das Script).
probe("Riesenkrabbe: zornig gespeichert", async ({ ok, player, dimension, at, wait }) => {
  const spot = { x: SPOT.x, y: SPOT.y + 40, z: SPOT.z }, floor = block => dimension.runCommand(`fill ${spot.x - 6} ${spot.y - 1} ${spot.z - 6} ${spot.x + 6} ${spot.y - 1} ${spot.z + 6} ${block}`);
  let id;
  await withLoaded(dimension, BOX, async () => {
    floor("stone");
    const crab = dimension.spawnEntity(`${OWN}giant_crab`, { x: spot.x + 0.5, y: spot.y, z: spot.z + 0.5 }, { initialPersistence: true });
    await wait(5);
    if (crab.hasComponent("minecraft:is_baby")) crab.triggerEvent("minecraft:ageable_grow_up");
    crab.triggerEvent("kaw:anger");
    await wait(5);
    ({ id } = crab);
  }, "probe");
  for (let i = 0; i < 60 && world.getEntity(id); i++) await wait(10);
  if (!ok(!world.getEntity(id), "Krabbe noch geladen")) return;
  await withLoaded(dimension, BOX, async () => {
    for (let i = 0; i < 100 && !world.getEntity(id); i++) await wait(2);
    const crab = world.getEntity(id);
    if (!ok(crab, "Krabbe wieder da")) return;
    await wait(20);
    const { me } = await player(), life = me.getComponent("minecraft:health");
    me.teleport({ x: spot.x + 4.5, y: spot.y, z: spot.z + 0.5 });
    for (let i = 0; i < 20; i++) await wait(10), me.location.y < spot.y - 3 && me.teleport({ x: spot.x + 4.5, y: spot.y, z: spot.z + 0.5 });
    console.warn("[KAW] KRABBE Leben des Spielers nach zehn Sekunden neben ihr:", life.currentValue);
    ok(life.currentValue >= 20, `sie greift jemanden an, der ihr nichts getan hat (Leben ${life.currentValue})`);
    me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
    if (crab.isValid) crab.remove();
    floor("air");
  }, "probe");
}, { seconds: 90 });
