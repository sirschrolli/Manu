// Probe: Taubenpost – Brot zum Mitspieler und die Taube wieder heim, ein Brief, Post ins Leere und zurück, Post in die Truhe am Bett.
import { ItemStack } from "@minecraft/server";
import { on } from "../core/bus.js";
import { answers, probe } from "./lib/probe.js";
import { companionsOf, ownerId } from "../companions/bond.js";
import { creatureOf } from "../companions/creatures.js";
import { FOLLOW, petOf, tame } from "../companions/pets.js";
import { PIGEON, flights, flightsOf, travels } from "../companions/pigeon/ledger.js";
import { offer } from "../companions/pigeon/window.js";

const say = (...x) => console.warn("[KAW] Taube:", ...x.map(v => (typeof v === "string" ? v : JSON.stringify(v))));
const feats = [];
on("feat", ({ id, player }) => feats.push(`${player.id} ${id}`));

probe("Taubenpost", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const { me: friend, act: friendDoes } = await player({ at: { x: 12.5, y: at.y, z: 12.5 } });
  const bag = me.getComponent("minecraft:inventory").container, his = friend.getComponent("minecraft:inventory").container;
  const until = async (test, ticks, step = 5) => {
    for (let i = 0; i < ticks; i += step) {
      if (test()) return true;
      await wait(step);
    }
    return !!test();
  };
  const has = (container, id) => [...Array(container.size).keys()].map(i => container.getItem(i)).find(item => item?.typeId === id);
  const pigeons = () => dimension.getEntities({ type: PIGEON, location: at, maxDistance: 60 });
  const hold = stack => {
    me.selectedSlotIndex = 0;
    bag.setItem(0, stack);
  };
  me.teleport({ x: 0.5, y: at.y, z: 0.5 });
  let pigeon = dimension.spawnEntity(PIGEON, { x: 2.5, y: at.y, z: 0.5 });
  pigeon.triggerEvent("minecraft:ageable_grow_up");
  await wait(2);
  pigeon.nameTag = "Hedwig";
  tame(petOf(pigeon), me, FOLLOW);
  await wait(4);
  // ---- Papier mit Beilage, gewählt im Fenster, das beim Antippen aufgeht
  hold(new ItemStack("minecraft:paper"));
  bag.setItem(5, new ItemStack("minecraft:bread", 20));
  answers(me, [friend.name, ["Guten Appetit", 1]]);
  await act("lookAtEntity", pigeon.id);
  await act("interactEntity", pigeon.id);
  await wait(6);
  const [flight] = flightsOf(me);
  if (!ok(!!flight && !bag.getItem(0) && travels(pigeon) && pigeon.getProperty("kingdomsatwar:cargo") === 2, `abgeschickt (${bag.getItem(0)?.typeId}, ${flights().length} Reisen)`)) return;
  equal(bag.getItem(5)?.amount, 4, "Beilage: sechzehn von zwanzig Broten");
  ok(feats.includes(`${me.id} adventure/pigeon_send`), "Fortschritt: abgeschickt");
  ok(await until(() => !pigeon.isValid && !!flight.s, 90), "sie ist nach drei Sekunden nicht fort");
  equal(pigeons().length, 0, "unterwegs sieht man sie nicht");
  flight.due = 0;                                                            // (sonst flöge sie wenigstens fünf Sekunden)
  ok(await until(() => pigeons().length === 1, 60, 2), "kommt beim Empfänger nicht an");
  ok(await until(() => has(his, "minecraft:bread"), 200, 2), `gibt die Post nicht ab (${JSON.stringify(pigeons()[0]?.location)})`);
  equal([has(his, "minecraft:bread")?.amount, has(his, "minecraft:paper")?.getRawLore().length], [16, 2], "Brot und Brief");
  his.clearAll();
  ok(feats.includes(`${friend.id} adventure/pigeon_receive`), "Fortschritt: bekommen");
  ok(await until(() => !pigeons().length, 90), "fliegt nicht wieder heim");
  flight.due = 0;
  ok(await until(() => !flightsOf(me).length, 260, 2), `kommt nicht heim (Abschnitt ${flight.stage})`);
  await wait(3);
  [pigeon] = pigeons();
  if (!ok(!!pigeon, "daheim ist keine Taube")) return;
  equal([pigeon.nameTag, ownerId(pigeon) === me.id, travels(pigeon), companionsOf(me).some(([id]) => id === pigeon.id)], ["Hedwig", true, false, true], "daheim: dieselbe Taube");
  // ---- Ein Brief
  bag.clearAll();
  hold(new ItemStack("minecraft:paper", 2));
  answers(me, [friend.name, ["Hallo aus der Burg! Bring bitte Brot mit, die Vorräte gehen zur Neige."]]);
  await offer(me, pigeon);
  const [letter] = flightsOf(me);
  equal(bag.getItem(0)?.amount, 1, "ein Blatt fort");
  if (!ok(!!letter, "Brief nicht abgeschickt")) return;
  await until(() => !pigeon.isValid, 90);
  letter.due = 0;
  ok(await until(() => has(his, "minecraft:paper"), 260, 2), "Brief kommt nicht an");
  say("Brief", has(his, "minecraft:paper")?.getRawLore());
  ok((has(his, "minecraft:paper")?.getRawLore().length ?? 0) >= 2, "auf dem Brief steht nichts");
  await until(() => !pigeons().length, 90);
  letter.due = 0;
  await until(() => !flightsOf(me).length, 260, 2);
  [pigeon] = pigeons();
  // ---- Niemand da: mit der Post zurück
  hold(new ItemStack("minecraft:writable_book"));
  answers(me, [friend.name]);
  await offer(me, pigeon);
  const [lost] = flightsOf(me);
  if (!ok(!!lost, `Buch nicht abgeschickt (Taube ${pigeon?.isValid}, unterwegs ${pigeon?.isValid && travels(pigeon)}, in der Hand ${bag.getItem(0)?.typeId}, ${flights().length} Reisen, Freund ${friend.isValid} ${friend.name})`)) return;
  await friendDoes("leave");
  await until(() => !pigeon.isValid, 90);
  Object.assign(lost, { due: 0, until: 0 });
  ok(await until(() => lost.stage === 2, 60), "gibt nicht auf");
  lost.due = 0;
  ok(await until(() => has(bag, "minecraft:writable_book"), 260, 2), "bringt das Buch nicht zurück");
  await wait(10);
  [pigeon] = pigeons();
  // ---- In die Truhe am Bett
  dimension.setBlockType({ x: 6, y: at.y, z: 6 }, "minecraft:chest");
  me.setSpawnPoint({ dimension, x: 4, y: at.y, z: 4 });
  hold(new ItemStack("minecraft:paper"));
  answers(me, ["kaw.begleiter.post.bed", [""]]);
  await offer(me, pigeon);
  const [home] = flightsOf(me);
  if (ok(!!home?.p, "Post nach Hause nicht abgeschickt")) {
    await until(() => !pigeon.isValid, 90);
    home.due = 0;
    const chest = dimension.getBlock({ x: 6, y: at.y, z: 6 }).getComponent("minecraft:inventory").container;
    ok(await until(() => has(chest, "minecraft:paper"), 300), "die Post liegt nicht in der Truhe");
    home.due = 0;
    ok(await until(() => !flightsOf(me).length, 300, 2), "kommt vom Bett nicht zurück");
  }
  me.setSpawnPoint(undefined);
  // ---- Mitten im Flug „neu geladen“: zurück ins Buch, kein Doppel
  [pigeon] = pigeons();
  hold(new ItemStack("minecraft:paper"));
  answers(me, ["Probe", [""]]);
  const { me: other } = await player({ at: { x: -10.5, y: at.y, z: -10.5 } });
  await offer(me, pigeon);
  const [cut] = flightsOf(me);
  if (ok(!!cut, "letzte Post nicht abgeschickt")) {
    creatureOf(pigeon).errand = undefined;
    creatureOf(pigeon).ready = false;
    ok(await until(() => !pigeon.isValid && !!cut.s, 60), "eine verwaiste Taube bleibt stehen");
    cut.due = 0;
    // Bleibt sie dann im Anflug hängen, holt das Buch sie nach einer halben Minute zurück, und sie kommt noch einmal
    if (ok(await until(() => cut.stage === 1 && pigeons().length === 1, 60, 1), "kommt nicht in Sicht")) creatureOf(pigeons()[0]).errand = undefined;
    ok(await until(() => cut.stage === 0, 700), `eine hängende Taube wird nicht zurückgeholt (Abschnitt ${cut.stage})`);
    ok(await until(() => has(other.getComponent("minecraft:inventory").container, "minecraft:paper"), 500, 2), "danach kommt die Post nicht mehr an");
    await until(() => !pigeons().length, 90);
    cut.due = 0;
    await until(() => !flightsOf(me).length, 260, 2);
  }
  equal([flights().length, pigeons().length], [0, 1], "am Ende: keine Reise offen, eine Taube");
}, { seconds: 210 });
