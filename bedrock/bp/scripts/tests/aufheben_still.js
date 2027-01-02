// Ist der Letzte eben gegangen, steht sein Land noch eine Weile da, aber still (Nachprüfung vom 27.12.2026). Was ein Script dort als Bauwerk aufheben will (core/vault.js), bleibt leer, ohne
// jeden Fehler: Die Brieftaube, die gerade anflog, war samt Brief und Beilage für immer fort, der Rucksack danach leer.
import { BlockVolume, ItemStack, world } from "@minecraft/server";
import { companionsOf } from "../companions/bond.js";
import { FOLLOW, petOf, tame } from "../companions/pets.js";
import { DELIVERING, HOMEWARD, OUTBOUND, PIGEON, flights, flightsOf } from "../companions/pigeon/ledger.js";
import { send } from "../companions/pigeon/window.js";
import { lock, unlock } from "../core/vault.js";
import { finish, openPack, place, sessionOf } from "../hero/backpack.js";
import { inside, stampOf } from "../hero/pack_store.js";
import { bag, count, sweepUp } from "./lib/hero.js";
import { probe } from "./lib/probe.js";

const say = (...x) => console.warn("[KAW] Still:", ...x.map(v => (typeof v === "string" ? v : JSON.stringify(v))));
const CARRIER = "kingdomsatwar:open_backpack", AREA = "kaw_probe_still";

/** Ein Stück Land weit fort: { land: verlangen, release: freigeben, still: warten, bis es stillsteht } */
async function far(dimension, wait, { x, z }) {
  const areas = world.tickingAreaManager, at = { x: x + 0.5, y: 150, z: z + 0.5 };
  const land = () => areas.createTickingArea(AREA, { dimension, from: { x: x - 32, y: 0, z: z - 32 }, to: { x: x + 32, y: 0, z: z + 32 } });
  const release = () => areas.hasTickingArea(AREA) && areas.removeTickingArea(AREA);
  await land();
  dimension.fillBlocks(new BlockVolume({ x: x - 8, y: 149, z: z - 8 }, { x: x + 8, y: 149, z: z + 8 }), "minecraft:stone");
  await wait(5);
  return { at, land, release, async still() {
    release();
    for (let i = 0; i < 600 && dimension.isChunkLoaded(at); i++) await wait(1);
  } };
}

// Woran erkennt man es? Je Tick nach dem Gehen: Ist das Land geladen, gibt es dort Blöcke, sieht man das Wesen – und kommt es aus dem Bauwerk auch wieder heraus?
probe("Still: ab wann ein Bauwerk leer bleibt", async ({ equal, player, dimension, wait }) => {
  const { me } = await player(), WHOLE = { includeBlocks: false, includeEntities: true }, wrong = [];
  for (const [n, how] of ["Gebiet freigegeben", "letzter Spieler fort"].entries()) {
    const place = await far(dimension, wait, { x: 640, z: 1600 + 320 * n }), carrier = dimension.spawnEntity(CARRIER, place.at), home = { x: 0.5, y: 120, z: 0.5 }, steps = [];
    inside(carrier).setItem(0, new ItemStack("minecraft:emerald", 7));
    if (n) me.teleport({ ...place.at, x: place.at.x + 3 });
    await wait(20);
    if (n) {
      place.release();
      await wait(30);
      me.teleport(home);
    } else place.release();
    for (let i = 0; i < 8 && carrier.isValid; i++) {
      const seen = fn => {
        try {
          return !!fn();
        } catch {
          return "wirft";
        }
      };
      const spot = { x: Math.floor(carrier.location.x), y: Math.floor(carrier.location.y), z: Math.floor(carrier.location.z) }, name = `kaw:probe_tick_${n}_${i}`, near = { x: 4, y: 120, z: 4 };
      const loaded = seen(() => dimension.isChunkLoaded(carrier.location)), block = seen(() => dimension.getBlock(spot)), found = seen(() => dimension.getEntities({ type: CARRIER, location: carrier.location, maxDistance: 2 }).length);
      let out;
      try {
        world.structureManager.createFromWorld(name, dimension, spot, spot, { ...WHOLE, saveMode: "World" });
        world.structureManager.place(name, dimension, near, WHOLE);
        const back = dimension.getEntities({ type: CARRIER, location: near, maxDistance: 4 });
        out = back.length > 0;
        back.forEach(one => one.remove());
      } catch (error) {
        out = error?.constructor?.name;
      }
      if (world.structureManager.get(name)) world.structureManager.delete(name);
      steps.push([i, loaded, block, found, out]);
      if (loaded === true && out === false) wrong.push([how, i]);
      await wait(1);
    }
    say(how, "je Tick (geladen, Block, Wesen zu sehen, kommt aus dem Bauwerk):", steps);
    if (carrier.isValid) carrier.remove();
    place.release();
    await wait(5);
  }
  equal(wrong, [], "das Land gilt als geladen, und doch blieb das Bauwerk leer");
}, { seconds: 60 });

probe("Still: aufgehoben, wo niemand mehr ist", async ({ ok, player, dimension, wait }) => {
  const { me } = await player(), place = await far(dimension, wait, { x: 640, z: 320 }), name = "kaw:probe_still";
  const carrier = dimension.spawnEntity(CARRIER, place.at);
  inside(carrier).setItem(0, new ItemStack("minecraft:emerald", 7));
  carrier.setDynamicProperty("kaw:pack", "probe");
  await wait(3);
  await place.still();
  const there = carrier.isValid;
  let threw;
  try {
    lock(name, carrier);
  } catch (error) {
    threw = `${error?.constructor?.name}: ${error?.message}`;
  }
  const back = threw ? undefined : unlock(name, dimension, me.location, found => found.typeId === CARRIER);
  say("das Wesen steht noch da:", there, "aufheben wirft:", threw ?? "nichts", "herausgekommen:", !!back, "darin", back && (inside(back).getItem(0)?.amount ?? 0));
  ok(!there || threw || back, "das Bauwerk ist leer, ohne jeden Fehler");
  back?.remove();
  if (carrier.isValid) carrier.remove();
  if (!threw) world.structureManager.delete(name);
}, { seconds: 60 });

probe("Still: Taube im Anflug, und der Empfänger geht", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), place = await far(dimension, wait, { x: 640, z: 640 });
  const { me: friend, act } = await player({ name: "Fern", at: place.at });
  try {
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
    for (let i = 0; i < 90 && (pigeon.isValid || !flight.s); i++) await wait(1);
    flight.due = 0;
    for (let i = 0; i < 100 && flight.stage !== DELIVERING; i++) await wait(1);
    if (!ok(flight.stage === DELIVERING, `sie fliegt nicht an (Abschnitt ${flight.stage})`)) return;
    await wait(3);
    // Sie ist im Anflug – und er ist fort, und sein Land mit ihm
    const bird = world.getEntity(flight.e);
    place.release();
    await act("leave");
    for (let i = 0; i < 900 && bird?.isValid; i++) await wait(1);
    say("nachdem er ging: Abschnitt", flight.stage, "Fassung", flight.v, "Taube noch da", !!bird?.isValid);
    // Niemand nimmt die Post an: Sie kommt mit ihr heim
    flight.until = 0;
    for (let i = 0; i < 1200 && flightsOf(me).length; i++) {
      if (i % 20 === 0 && (flight.stage === OUTBOUND || flight.stage === HOMEWARD)) flight.due = Math.min(flight.due, 1);      // (im Anflug nicht: Dann kehrte sie wieder um)
      await wait(1);
    }
    await wait(4);
    equal([flightsOf(me).length, count(me, "minecraft:diamond"), count(me, "minecraft:paper"), companionsOf(me).length], [0, 16, 1, 1], "wieder daheim (noch unterwegs, Diamanten, Brief, Taube)");
    // Lädt jemand das Land dort wieder: keine zweite
    await place.land();
    await wait(60);
    equal([dimension.getEntities({ type: PIGEON, location: place.at, maxDistance: 80 }).length, dimension.getEntities({ type: PIGEON, location: at, maxDistance: 60 }).length, flights().length], [0, 1, 0], "Tauben dort, Tauben daheim, offene Reisen");
  } finally {
    for (const one of [place.at, at]) for (const bird of dimension.isChunkLoaded(one) ? dimension.getEntities({ type: PIGEON, location: one, maxDistance: 80 }) : []) bird.remove();
    place.release();
  }
}, { seconds: 120 });

probe("Still: der Rucksack steht offen, und sein Besitzer reist fort", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), spot = await far(dimension, wait, { x: 640, z: 960 }), home = { ...me.location };
  try {
    bag(me).setItem(0, new ItemStack("kingdomsatwar:backpack"));
    me.teleport(spot.at);
    await wait(6);
    const own = place(me, 0);
    inside(own.entity).setItem(0, new ItemStack("minecraft:emerald", 5));
    await wait(8);
    const saved = stampOf(bag(me).getItem(0));
    spot.release();                                                           // (jetzt hält nur noch er selbst sein Land)
    await wait(20);
    const there = own.entity.isValid && sessionOf(me) === own;
    // Er legt noch etwas hinein und ist im selben Augenblick fort
    if (there) inside(own.entity).setItem(1, new ItemStack("minecraft:diamond", 3));
    me.teleport(home);
    let ticks = 0;
    const alive = [];
    for (; ticks < 900 && sessionOf(me); ticks++) {
      if (ticks < 6) alive.push([dimension.isChunkLoaded(spot.at), own.entity.isValid]);
      await wait(1);
    }
    say("zugeklappt nach", ticks, "Ticks; sein Land (geladen, Rucksack da) je Tick:", alive);
    const again = openPack(me), list = again ? [...Array(inside(again.entity).size).keys()].map(i => inside(again.entity).getItem(i)).filter(Boolean).map(stack => `${stack.typeId.split(":")[1]}*${stack.amount}`) : undefined;
    say("offen, als das Land still stand:", there, "Fassung vorher", saved, "danach", stampOf(bag(me).getItem(0)), "darin", list);
    ok(list?.includes("emerald*5"), `der Rucksack ist leer (${JSON.stringify(list)})`);
    if (again) finish(again);
    equal(sessionOf(me), undefined, "steht noch offen da");
  } finally {
    spot.release();
    sweepUp(dimension, at);
  }
}, { seconds: 100 });
