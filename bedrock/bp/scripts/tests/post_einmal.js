// Taubenpost, genau einmal (Nachprüfung vom 27.12.2026): Der Empfänger bekommt seine Post und ist im nächsten Augenblick fort – abgemeldet, gestorben, in einen Bosskampf gezogen –, und
// mit ihm sein Land, in dem die Taube gerade erst wieder aufsteigt. Bis 1.0.10 brachte die Taube dem Absender dann alles noch einmal heim (im Buch lag noch die Fassung mit der Post), und lud
// jemand das Land später wieder, stand dort eine zweite.
import { BlockVolume, ItemStack, system, world } from "@minecraft/server";
import { companionsOf } from "../companions/bond.js";
import { creatureOf } from "../companions/creatures.js";
import { FOLLOW, petOf, tame } from "../companions/pets.js";
import { PIGEON, flights, flightsOf, travels } from "../companions/pigeon/ledger.js";
import { send } from "../companions/pigeon/window.js";
import { probe } from "./lib/probe.js";

const say = (...x) => console.warn("[KAW] Post:", ...x.map(v => (typeof v === "string" ? v : JSON.stringify(v))));
const FAR = { x: 640.5, y: 150, z: 640.5 };

probe("Taubenpost: genau einmal", async ({ ok, equal, player, dimension, at, wait }) => {
  const areas = world.tickingAreaManager, bag = who => who.getComponent("minecraft:inventory").container;
  const until = async (test, ticks, step = 1) => {
    for (let i = 0; i < ticks; i += step) {
      if (test()) return true;
      await wait(step);
    }
    return !!test();
  };
  const count = (who, id) => [...Array(bag(who).size).keys()].reduce((sum, i) => sum + (bag(who).getItem(i)?.typeId === id ? bag(who).getItem(i).amount : 0), 0);
  const land = () => areas.createTickingArea("kaw_probe_fern", { dimension, from: { x: FAR.x - 40, y: 0, z: FAR.z - 40 }, to: { x: FAR.x + 40, y: 0, z: FAR.z + 40 } });
  const release = () => areas.hasTickingArea("kaw_probe_fern") && areas.removeTickingArea("kaw_probe_fern");
  const there = () => dimension.getEntities({ type: PIGEON, location: FAR, maxDistance: 80 });
  const { me } = await player();
  try {
    await land();
    dimension.fillBlocks(new BlockVolume({ x: FAR.x - 10, y: FAR.y - 1, z: FAR.z - 10 }, { x: FAR.x + 10, y: FAR.y - 1, z: FAR.z + 10 }), "minecraft:stone");
    const { me: friend, act } = await player({ name: "Fern", at: FAR });
    const pigeon = dimension.spawnEntity(PIGEON, { x: 2.5, y: at.y, z: 0.5 });
    pigeon.triggerEvent("minecraft:ageable_grow_up");
    await wait(2);
    tame(petOf(pigeon), me, FOLLOW);
    await wait(4);
    me.selectedSlotIndex = 0;
    bag(me).setItem(0, new ItemStack("minecraft:paper"));
    bag(me).setItem(5, new ItemStack("minecraft:diamond", 16));
    const flight = send(me, pigeon, { id: friend.id, name: friend.name }, { gift: { slot: 5, id: "minecraft:diamond", amount: 16 } });
    if (!ok(flight?.id, "nicht abgeschickt")) return;
    ok(await until(() => !pigeon.isValid && !!flight.s, 90), "sie fliegt nicht fort");
    flight.due = 0;
    if (!ok(await until(() => count(friend, "minecraft:diamond") === 16, 300), "die Post kommt nicht an")) return;
    // Er ist fort, und sein Land mit ihm; sie ist eben erst aufgestiegen
    const bird = world.getEntity(flight.e), begun = system.currentTick, first = flight.v;
    say("übergeben, Abschnitt", flight.stage, "Fassung", first, "Taube", !!bird?.isValid);
    release();
    await act("leave");
    // (auf einem Realm verschwindet das Land schnell genug; hier hält sie diese Probe so lange in der Luft)
    const state = bird?.isValid ? creatureOf(bird) : undefined;
    if (state?.errand) state.errand.ticks = -400;
    let gone;
    await until(() => (gone ??= bird?.isValid ? undefined : system.currentTick - begun) !== undefined, 400);
    say("ihr Land war fort nach", gone, "Ticks, verstaut:", flight.v > first, "Fassung", flight.v);
    // Heimweg: Der Absender bekommt nichts zurück
    flight.due = 0;
    ok(await until(() => !flightsOf(me).length, 500, 2), `kommt nicht heim (Abschnitt ${flight.stage})`);
    await wait(4);
    equal([count(me, "minecraft:diamond"), count(me, "minecraft:paper")], [0, 0], "die Post ist angekommen und kommt nicht noch einmal zurück (Diamanten, Papier)");
    const home = dimension.getEntities({ type: PIGEON, location: at, maxDistance: 60 });
    equal([home.length, home.some(travels), companionsOf(me).length], [1, false, 1], "daheim (Tauben, noch unterwegs, im Buch)");
    // Lädt jemand das Land dort wieder: keine zweite
    await wait(20);
    await land();
    await until(() => !!dimension.getBlock(FAR), 200);
    await wait(60);
    equal([there().length, flights().length], [0, 0], "wo der Empfänger war (Tauben, offene Reisen)");
  } finally {
    release();
    for (const one of there()) one.remove();
  }
}, { seconds: 100 });
