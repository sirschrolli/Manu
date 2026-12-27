// Wer im Sattel sitzt und von einem Script in eine andere Welt gesetzt wird, den zieht sein Tier im nächsten Tick an seine alten Koordinaten – nur eben in der neuen Welt (gemessen, Nachprüfung
// vom 27.12.2026): im Fels, über dem Nichts, tausend Blöcke neben der Bühne. Darum steigt er vor jeder Reise ab; hier zu Pferd durch die eigenen Tore und auf den Heimweg.
import { BlockVolume, world } from "@minecraft/server";
import { bond, bringTo } from "../companions/bond.js";
import { mountUp, ridingOn } from "../companions/ride.js";
import { homeward, travel } from "../worlds/arrive.js";
import { probe } from "./lib/probe.js";

const n = v => Math.round(v * 10) / 10;
const where = entity => `${entity.dimension.id.split(":")[1]} ${Object.values(entity.location).map(n)}`;
const say = (...x) => console.warn("[KAW] Reiter reist:", ...x.map(v => (typeof v === "string" ? v : JSON.stringify(v))));

async function saddle({ me, dimension, at, wait }) {
  const horse = dimension.spawnEntity("minecraft:horse", { x: at.x, y: at.y, z: at.z + 1 }, { initialPersistence: true });
  await wait(3);
  horse.triggerEvent("minecraft:ageable_grow_up");
  horse.getComponent("minecraft:tamemount")?.tameToPlayer(false, me);
  bond(horse, me);
  return horse;
}

probe("Reiter: durch die eigenen Tore", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player(), home = { x: 0.5, y: at.y, z: 0.5 };
  try {
    // hinaus in die Schattenwelt, dann von dort wieder heim
    for (const [name, go] of [["in die Schattenwelt", () => travel(me, "shadow", { x: 300, y: 64, z: 300 })], ["von dort heim", () => homeward(me)]]) {
      const from = me.dimension, horse = await saddle({ me, dimension: from, at: me.location, wait });
      // (gleich nach der Ankunft wirft das Spiel ihn manchmal wieder ab: noch einmal aufsitzen, wie ein Mensch es täte)
      let tries = 0;
      do {
        mountUp(horse, me);
        await wait(10);
      } while (ridingOn(me)?.id !== horse.id && ++tries < 5);
      if (tries) say(name, "saß erst beim", `${tries + 1}. Mal`);
      if (!ok(ridingOn(me)?.id === horse.id, `${name}: er sitzt nicht oben`)) return;
      const spot = await go();
      await wait(10);
      const far = spot ? Math.hypot(me.location.x - spot.x, me.location.y - spot.y, me.location.z - spot.z) : Infinity;
      say(name, "soll nach", spot ? [spot.x, spot.y, spot.z].map(n) : "?", "steht", where(me), "das Pferd", horse.isValid ? where(horse) : "fort");
      ok(far < 4, `${name}: Er steht ${n(far)} Blöcke neben dem Platz, an den er sollte`);
      ok(!horse.isValid || horse.dimension.id === from.id, `${name}: das Pferd kam mit`);
      if (horse.isValid) horse.remove();
    }
  } finally {
    me.teleport(home, { dimension });
  }
}, { seconds: 120 });

// Der Hund wartet daheim im Boot, und sein Herr ruft ihn aus einer anderen Welt
probe("Gefährten: aus dem Boot in eine andere Welt gerufen", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player(), nether = world.getDimension("minecraft:nether"), areas = world.tickingAreaManager, area = "kaw_probe_boot", there = { x: 200.5, y: 70, z: 200.5 };
  await areas.createTickingArea(area, { dimension: nether, from: { x: 184, y: 0, z: 184 }, to: { x: 216, y: 0, z: 216 } });
  nether.fillBlocks(new BlockVolume({ x: 190, y: 70, z: 190 }, { x: 210, y: 76, z: 210 }), "minecraft:air");
  nether.fillBlocks(new BlockVolume({ x: 190, y: 69, z: 190 }, { x: 210, y: 69, z: 210 }), "minecraft:obsidian");
  const boat = dimension.spawnEntity("minecraft:boat", { x: 6.5, y: at.y, z: 6.5 }), wolf = dimension.spawnEntity("minecraft:wolf", { x: 6.5, y: at.y, z: 5.5 }, { initialPersistence: true }), { id } = wolf;
  try {
    wolf.getComponent("minecraft:tameable")?.tame(me);
    bond(wolf, me, 1);
    await wait(4);
    boat.getComponent("minecraft:rideable")?.addRider(wolf);
    await wait(10);
    if (!ok(ridingOn(wolf)?.id === boat.id, `der Hund sitzt nicht im Boot (${ridingOn(wolf)?.typeId})`)) return;
    me.teleport(there, { dimension: nether });
    await wait(20);
    const came = await bringTo(me, id);
    await wait(20);
    const dog = world.getEntity(id);
    say("aus dem Boot gerufen:", came?.isValid === true, "der Hund", dog?.isValid ? where(dog) : "fort", "sein Herr", where(me));
    ok(dog?.isValid && dog.dimension.id === nether.id && Math.hypot(dog.location.x - me.location.x, dog.location.z - me.location.z) < 12, `der Hund ist nicht bei ihm (${dog?.isValid ? where(dog) : "fort"})`);
  } finally {
    me.teleport({ x: 0.5, y: at.y, z: 0.5 }, { dimension });
    world.getEntity(id)?.remove();
    if (boat.isValid) boat.remove();
    areas.removeTickingArea(area);
  }
}, { seconds: 40 });

// In derselben Welt geht es von selbst gut? (nur gemessen)
probe("Reiter: in derselben Welt versetzt", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player(), horse = await saddle({ me, dimension, at, wait }), goal = { x: -11.5, y: at.y, z: -11.5 };
  mountUp(horse, me);
  await wait(10);
  me.teleport(goal);
  const steps = [];
  for (let i = 0; i < 10; i++) {
    const now = `${where(me)}${ridingOn(me) ? " im Sattel" : ""}`;
    if (steps.at(-1)?.[1] !== now) steps.push([i, now]);
    await wait(1);
  }
  say("in derselben Welt nach", [goal.x, goal.y, goal.z], steps, "das Pferd", where(horse));
  ok(Math.hypot(me.location.x - goal.x, me.location.z - goal.z) < 3, `Er steht nicht, wo er sollte (${where(me)})`);
  horse.remove();
}, { seconds: 20 });
