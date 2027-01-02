// Was übersteht einen Absturz? Der Server stirbt mitten im Umräumen (kill -9, tools/bds.sh) und startet mit derselben Welt neu – zweimal so, einmal
// ordentlich. Danach darf weder ein Diamant fehlen noch einer zu viel sein. Nur mit TESTS=absturz_held.
//
// Das Gepäck eines simulierten Spielers sichert das Spiel nicht; darum steht hier eine Kiste für ihn ein: In ihr liegen der Rucksack und die Diamanten,
// die gerade nicht darin sind – beides wird wie bei einem echten Gepäck im selben Augenblick gesichert.
import { ItemStack, StructureSaveMode, world } from "@minecraft/server";
import { book, crashed } from "../../core/store.js";
import { finish, openPack, place, sessionOf } from "../../hero/backpack.js";
import { inside, isPack, packId, stampOf, versions } from "../../hero/pack_store.js";
import { bag } from "../lib/hero.js";
import { probe } from "../lib/probe.js";

// In welcher Runde wir sind, darf den Absturz nicht vergessen – das kann nur ein Bauwerk (es steht sofort auf der Platte).
const ALL = 40, ROUND = "kaw:absturz_runde_", BAD = "kaw:absturz_schlecht_", GOAL = "kaw:absturz_ziel";
const markers = start => world.structureManager.getWorldStructureIds().filter(name => name.startsWith(start));
const note = name => world.structureManager.get(name) ?? world.structureManager.createEmpty(name, { x: 1, y: 1, z: 1 }, StructureSaveMode.World);
/** Wie jede Runde endet und wie viele Umräum-Schritte (zu je fünf Ticks) sie dauert */
const ENDS = [["ABSTURZ", 190], ["NEUSTART", 60], ["ABSTURZ", 26]];
const counter = book("kaw:absturz_buch", () => ({ n: 0 }));

probe("Held: Absturz", async ({ ok, equal, player, dimension, at, wait }) => {
  const phase = markers(ROUND).length, spot = { x: at.x + 20, y: at.y, z: at.z + 20 };
  for (let i = 0; i < 100 && !dimension.isChunkLoaded(spot); i++) await wait(5);
  const { me } = await player();
  const chest = () => dimension.getBlock(spot).getComponent("minecraft:inventory").container;
  const count = container => {
    let n = 0;
    for (let i = 0; i < container.size; i++) if (container.getItem(i)?.typeId === "minecraft:diamond") n += container.getItem(i).amount;
    return n;
  };
  const check = (text, is, wanted) => {
    const good = JSON.stringify(is) === JSON.stringify(wanted);
    console.warn(`[KAW] BEFUND ${good ? "gut" : "SCHLECHT"}: ${text}${good ? "" : `: ${JSON.stringify(is)} statt ${JSON.stringify(wanted)}`}`);
    if (!good) note(`${BAD}${phase}_${Math.floor(Math.random() * 1e6)}`);
  };
  if (!phase) {
    dimension.setBlockType(spot, "minecraft:chest");
    chest().setItem(0, new ItemStack("kingdomsatwar:backpack"));
    chest().setItem(1, new ItemStack("minecraft:diamond", ALL));
    counter.data.n = 0;
  } else {
    const [how] = ENDS[phase - 1], pack = chest().getItem(0), outside = count(chest());
    bag(me).setItem(0, pack);
    const before = versions(packId(pack) ?? "?").join(","), own = place(me, 0), within = own ? count(inside(own.entity)) : "geht nicht auf";
    const standing = dimension.getEntities({ families: ["backpack"] }).filter(e => e.id !== own?.entity.id).length;
    check(`nach ${how}: ${outside} draußen, ${within} im Rucksack (Fassung ${stampOf(pack)} von ${before})`, outside + within, ALL);
    check(`nach ${how}: herrenlose Rucksäcke`, standing, 0);
    // (ging die Welt vor dem ersten Selbstsichern unter, ist es, als hätte es den Lauf nie gegeben)
    if (phase < 3) check(`nach ${how}: Absturz erkannt`, crashed(), how === "ABSTURZ");
    const late = world.getDynamicProperty(GOAL) - counter.data.n;
    check(`nach ${how}: Buch der Welt ${counter.data.n} von ${world.getDynamicProperty(GOAL)}`, how === "ABSTURZ" ? late <= 12 : late === 0, true);
    if (own) finish(own);
    bag(me).setItem(0, undefined);
  }
  if (phase >= ENDS.length) {
    equal(markers(BAD).length, 0, "Befunde aus den Runden davor (siehe BEFUND)");
    ok(true, "alle Runden überstanden");
    for (const name of [...markers(ROUND), ...markers(BAD)]) world.structureManager.delete(name);
    const pack = chest().getItem(0);
    if (isPack(pack)) for (const v of versions(packId(pack))) world.structureManager.delete(`kaw:pack_${packId(pack)}_${v}`);
    dimension.setBlockType(spot, "minecraft:air");
    for (const key of [GOAL, "kaw:absturz_buch"]) world.setDynamicProperty(key, undefined);
    return;
  }
  // Umräumen: hinein und heraus, den Rucksack bald offen, bald zu
  const [how, steps] = ENDS[phase];
  bag(me).setItem(0, chest().getItem(0));
  let inPack = ALL - count(chest());
  note(`${ROUND}${phase}`);
  for (let step = 1; step <= steps; step++) {
    const own = sessionOf(me) ?? openPack(me);
    const more = Math.floor(Math.random() * (ALL + 1));
    inside(own.entity).setItem(step % 27, undefined);
    inside(own.entity).clearAll();
    if (more) inside(own.entity).setItem(step % 27, new ItemStack("minecraft:diamond", more));
    inPack = more;
    counter.data.n++;
    counter.touch();
    world.setDynamicProperty(GOAL, counter.data.n);
    if (step % 9 === 0) finish(own);
    await wait(5);
    // jetzt trägt der Gegenstand seine Nummer: Rucksack und Diamanten zusammen in die Kiste, im selben Augenblick
    chest().setItem(0, bag(me).getItem(0));
    chest().setItem(1, ALL - inPack ? new ItemStack("minecraft:diamond", ALL - inPack) : undefined);
  }
  console.warn(`[KAW] ${how}`);
  await wait(4000);
}, { seconds: 400 });
