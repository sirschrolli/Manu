// Probe: Rassen – Wer ein Tier zähmt, liest seine Rasse beim Namen (und nichts als Buchstabensalat); Kaltblut, Falbe und Pony haben ihr eigenes Tempo, auch neu geladen.
import { probe } from "./lib/probe.js";
import { BREED_PACE, breedPace } from "../companions/beasts/horse.js";
import { nameOf } from "../companions/bond.js";
import { breedKey, horseBreed } from "../companions/breeds.js";

const say = (...x) => console.warn("[KAW] Rassen:", ...x.map(v => (typeof v === "string" ? v : JSON.stringify(v))));
const BREEDS = ["wolf", "cat", "horse", "parrot", "llama", "fox", "donkey", "mule"];

probe("Rassen", async ({ ok, dimension, at, wait }) => {
  const seen = {};
  for (const id of BREEDS) {
    const all = [];
    for (let i = 0; i < 14; i++) all.push(dimension.spawnEntity(`minecraft:${id}`, { x: 0.5 + (i % 5), y: at.y, z: -11.5 - (i % 3) }));
    await wait(4);
    for (const beast of all) {
      if (!beast.isValid) continue;
      const key = breedKey(beast);
      (seen[id] ??= {})[key] = (seen[id][key] ?? 0) + 1;
      ok(!!key && !key.includes("undefined") && key.startsWith(`entity.kingdomsatwar.${id}.`), `${id}: Name ${key}`);
      ok(nameOf(beast)?.translate === key, `${id}: Das Buch nennt ihn ${JSON.stringify(nameOf(beast))}`);
    }
    all.forEach(beast => beast.isValid && beast.remove());
  }
  say(seen);

  // ---- Tempo: Was das Spiel ausgelost hat, mal dem, was seine Rasse ausmacht
  const horses = [];
  for (let i = 0; i < 40; i++) horses.push(dimension.spawnEntity("minecraft:horse", { x: 0.5 + (i % 6), y: at.y, z: -12.5 - (i % 5) }));
  const before = horses.map(horse => horse.getComponent("minecraft:movement").currentValue);
  await wait(8);
  const paces = {};
  horses.forEach((horse, i) => {
    if (!horse.isValid) return;
    const breed = horseBreed(horse), legs = horse.getComponent("minecraft:movement"), share = legs.currentValue / before[i];
    (paces[breed] ??= []).push([before[i], legs.currentValue, legs.defaultValue].map(v => Math.round(v * 1000) / 1000));
    ok(Math.abs(share - (BREED_PACE[breed] ?? 1)) < 0.02, `Rasse ${breed}: Tempo mal ${share.toFixed(3)} statt ${BREED_PACE[breed] ?? 1}`);
    const now = legs.currentValue;
    breedPace(horse);
    ok(Math.abs(legs.currentValue - now) < 1e-6, `Rasse ${breed}: beim zweiten Mal noch langsamer`);
  });
  say(Object.fromEntries(Object.entries(paces).map(([k, v]) => [k, v.slice(0, 3)])));
  horses.forEach(horse => horse.isValid && horse.remove());
});
