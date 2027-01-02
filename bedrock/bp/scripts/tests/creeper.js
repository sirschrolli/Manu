// Soldaten gegen Creeper (Java 1.1.4: DodgeFuseGoal, dort: Fix114GameTests): Sie greifen ihn von sich aus an, springen zurück, sobald die Lunte brennt, und erledigen ihn, bevor er in die Luft geht –
// der Schwertkämpfer wie der Schütze und der Krieger eines Reichs. (Der Söldner aus der Herberge: town_inn.js)
import { system, world } from "@minecraft/server";
import { life as heart } from "./lib/fight.js";
import { dist } from "../core/vec.js";
import { fullLife, life } from "../war/fighter.js";
import { dismiss, raise } from "../war/army/men.js";
import { muster } from "../war/realm/warriors.js";
import { realmOf } from "../war/realm/realms.js";
import { probe } from "./lib/probe.js";

const CREEPER = "minecraft:creeper", round = n => Math.round(n * 10) / 10;
/** Sieht dem Kampf zu: wie lange er dauert, ob er knallt, wie nah der Kämpfer war, als die Lunte am längsten brannte. */
async function duel(dimension, fighter, creeper, wait, most = 1200) {
  const seen = { ticks: 0, seen: false, hisses: 0, boom: false, close: Infinity, back: 0 }, { id } = creeper;
  let since = 0;
  const spark = world.afterEvents.dataDrivenEntityTrigger.subscribe(({ entity, eventId }) => {
    if (entity.id !== id) return;
    if (eventId === "minecraft:stop_exploding") since = 0;
    else if (!since) since = system.currentTick, seen.hisses++;
  }, { entityTypes: [CREEPER], eventTypes: ["minecraft:start_exploding", "minecraft:stop_exploding"] });
  const boom = world.afterEvents.explosion.subscribe(({ source }) => void (seen.boom ||= source?.id === id));
  try {
    for (; seen.ticks < most && creeper.isValid && heart(creeper) > 0; seen.ticks++) {
      await wait(1);
      if (!creeper.isValid || !fighter.entity.isValid) break;
      const far = dist(creeper.location, fighter.entity.location);
      seen.seen ||= fighter.target?.id === id;
      if (since && system.currentTick - since > 26) seen.close = Math.min(seen.close, far);
      if (since) seen.back = Math.max(seen.back, far);
    }
  } finally {
    world.afterEvents.dataDrivenEntityTrigger.unsubscribe(spark);
    world.afterEvents.explosion.unsubscribe(boom);
  }
  return { ...seen, close: round(seen.close), back: round(seen.back), dead: !creeper.isValid || heart(creeper) <= 0 };
}

for (const type of ["swordsman", "shieldbearer", "archer"]) {
  probe(`creeper_${type}`, async ({ ok, player, dimension, at, wait }) => {
    const { me } = await player({ at: { x: at.x - 13.5, y: at.y, z: at.z - 13.5 } }), post = [Math.floor(at.x), at.y, Math.floor(at.z)];
    me.runCommand("gamemode creative @s");                                   // (er soll dem Creeper nicht als Ziel dienen)
    const f = raise(me, type, dimension, { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { more: { m: 1, p: post } });
    await wait(10);
    const creeper = dimension.spawnEntity(CREEPER, { x: at.x + 9.5, y: at.y, z: at.z + 0.5 }), full = fullLife(f);
    const seen = await duel(dimension, f, creeper, wait), left = f.entity.isValid ? life(f) : 0;
    console.warn(`[KAW] CREEPER ${type}: ${JSON.stringify(seen)}, Leben ${round(left)} von ${round(full)}`);
    ok(seen.seen, "er nimmt den Creeper nicht ins Visier");
    ok(seen.dead && !seen.boom, seen.boom ? "der Creeper ist in die Luft gegangen, statt vorher zu fallen" : `der Creeper lebt nach ${seen.ticks} Ticks noch`);
    ok(left > full * 0.5, `er ist schwer verletzt: ${round(left)} von ${round(full)}`);
    if (creeper.isValid) creeper.remove();
    dismiss(f.me);
  }, { seconds: 80 });
}

probe("creeper_reich", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player({ at: { x: at.x - 13.5, y: at.y, z: at.z - 13.5 } });
  me.runCommand("gamemode creative @s");
  const f = muster(dimension, "footman", realmOf("dornfels"), { x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  await wait(10);
  if (!ok(f?.entity.isValid, "kein Krieger")) return;
  const creeper = dimension.spawnEntity(CREEPER, { x: at.x + 7.5, y: at.y, z: at.z + 0.5 });
  const seen = await duel(dimension, f, creeper, wait), left = f.entity.isValid ? life(f) : 0;
  console.warn(`[KAW] CREEPER Krieger: ${JSON.stringify(seen)}, Leben ${round(left)} von ${round(fullLife(f))}`);
  ok(seen.seen && seen.dead && !seen.boom, `der Krieger eines Reichs: ${JSON.stringify(seen)}`);
  if (creeper.isValid) creeper.remove();
  if (f.entity.isValid) f.entity.remove();
}, { seconds: 80 });
