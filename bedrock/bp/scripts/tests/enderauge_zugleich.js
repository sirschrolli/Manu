// Der erste Wurf in einer Gegend muss den nächsten Sternensturz erst suchen, und das dauert gut vier Sekunden. Wer inzwischen noch einmal wirft oder etwas anderes in die Hand nimmt,
// hat danach trotzdem nicht mehr Augen als vorher: Es fliegt nur eins, das auch aus der Hand genommen wurde.
import { ItemStack, system, world } from "@minecraft/server";
import { placesNear, strike } from "../world/places.js";
import { until } from "./lib/dungeon.js";
import { probe } from "./lib/probe.js";

const EYE = "minecraft:ender_eye", STAR = "fallen_star";

probe("Enderauge: ein anderer Griff, ehe es fliegt", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), bag = me.getComponent("minecraft:inventory").container, stars = () => placesNear(dimension, me.location, 2700, STAR, true);
  const eyes = () => dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 40 }).filter(e => e.getComponent("minecraft:item").itemStack.typeId === EYE);
  // (als hätte hier noch niemand gesucht; was schon steht, bleibt)
  for (const { standing, key } of stars()) if (!standing) strike("overworld", ...key.split("/")[0].split(",").map(Number), key.split("/")[1]);
  if (!ok(!stars().length, "Hier steht schon ein Sternensturz – dann prüft diese Probe nichts")) return;
  bag.setItem(0, new ItemStack(EYE, 1));
  me.selectedSlotIndex = 0;
  await wait(5);
  let throws = 0, most = 0;
  const begin = system.currentTick, listener = world.beforeEvents.itemUse.subscribe(({ itemStack }) => void (itemStack?.typeId === EYE && throws++));
  const look = () => void (most = Math.max(most, eyes().length));
  // ungeduldig: Es geschieht ja nichts
  for (let i = 0; i < 3; i++) {
    act("use", 0);
    await wait(3);
    act("stopUse");
    await wait(3);
    look();
  }
  me.selectedSlotIndex = 1;
  ok(throws > 0 && !most, `Es flog schon, ehe er die Hand wechselte (${throws} Würfe, ${most} Augen) – dann prüft diese Probe nichts`);
  ok(await until(() => stars().length > 0, 1200), "Kein Sternensturz gefunden");
  const took = system.currentTick - begin;
  for (let i = 0; i < 20; i++) look(), await wait(2);
  console.warn(`[KAW] MESS Enderauge: ${throws} Würfe, die Suche dauerte ${took} Ticks, danach ${most} Augen in der Luft und ${bag.getItem(0)?.amount ?? 0} im Gepäck`);
  equal([most, bag.getItem(0)?.amount ?? 0], [0, 1], "Augen in der Luft, Augen im Gepäck (er hatte eins)");
  // Jetzt weiß die Welt, wohin: Der nächste Wurf fliegt sofort und kostet eins
  most = 0;
  me.selectedSlotIndex = 0;
  await wait(5);
  act("use", 0);
  for (let i = 0; i < 20; i++) look(), await wait(2);
  world.beforeEvents.itemUse.unsubscribe(listener);
  equal([most, bag.getItem(0)?.amount ?? 0], [1, 0], "und beim nächsten Wurf");
}, { seconds: 90 });
