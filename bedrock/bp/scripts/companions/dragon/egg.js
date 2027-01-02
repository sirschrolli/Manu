// Dracheneier (ElementalDragonEggBlock): Liegt eines am richtigen Ort und ist ein Spieler in der Nähe, brütet es – Funken steigen auf, nach und nach
// kommen Risse, dann schlüpft der Drache und gehört dem, der dabei war. Ein Drache schlüpft nie allein.
//   Feuer: nahe Lava, Feuer, Magma, Lagerfeuer · Eis: neben Eis oder Schnee · Blitz: Gewitter unter freiem Himmel oder Blitzableiter
//   Natur: hell, auf Erde, Pflanzen in der Nähe · Erde: ohne Himmel auf Stein · Wasser: unter Wasser
import { world } from "@minecraft/server";
import { particle, sound } from "../../core/fx.js";
import { openSky } from "../../core/sky.js";
import { book } from "../../core/store.js";
import { actionbar, t } from "../../core/text.js";
import { every, guard, later, soon } from "../../core/time.js";
import { chance, dist, rand } from "../../core/vec.js";
import { TYPES } from "./data.js";

const EGG = /^kingdomsatwar:(fire|ice|lightning|nature|earth|water)_dragon_egg$/;
export const eggElement = id => EGG.exec(id)?.[1];
/** So weit darf der Spieler höchstens entfernt sein (der Schlüpfling gehört ihm). */
export const WITNESS_RANGE = 24;
const eggs = book("kaw:dragon_eggs", () => []);                              // [{ d, x, y, z }]
const weather = book("kaw:thunder", () => ({ thunder: false }));
world.afterEvents.weatherChange.subscribe(({ dimension, newWeather }) => {
  if (!dimension.endsWith("overworld")) return;
  weather.data.thunder = newWeather === "Thunder";
  weather.touch();
});

const any = (...ids) => {
  const set = new Set(ids.map(id => (id.includes(":") ? id : `minecraft:${id}`)));
  return block => set.has(block.typeId);
};
const lit = block => /campfire$/.test(block.typeId) && !block.permutation.getState("extinguished");
const HOT = any("magma", "fire", "soul_fire", "lava", "flowing_lava");
const COLD = any("ice", "packed_ice", "blue_ice", "frosted_ice", "snow", "snow_layer", "powder_snow", "kingdomsatwar:glacier_ice");
const GREEN = block => /leaves|flower|sapling|moss|tulip|dandelion|poppy|orchid|allium|bluet|daisy|lily_of_the_valley|rose_bush|peony|lilac|azalea|petals|torchflower|wildflowers/.test(block.typeId) && !/potted|carpet.*dye/.test(block.typeId);
const SOIL = any("grass_block", "dirt", "coarse_dirt", "dirt_with_roots", "podzol", "mycelium", "moss_block", "pale_moss_block", "mud", "muddy_mangrove_roots", "kingdomsatwar:glowing_moss", "kingdomsatwar:fae_moss", "kingdomsatwar:glimmer_moss");
const STONE = any("stone", "granite", "diorite", "andesite", "tuff", "deepslate", ...["volcanic_rock", "rime_stone", "shale", "stormstone", "deep_shadow_stone", "shadow_stone", "faestone"].map(n => `kingdomsatwar:${n}`));
const ROD = block => block.typeId.endsWith("lightning_rod");

function nearby(block, radius, test) {
  const { min, max } = block.dimension.heightRange;                         // (unter dem Boden der Welt gibt es nichts nachzusehen: Der Fehler hielt auch alle Eier danach auf)
  for (let y = Math.max(-radius, min - block.y); y <= Math.min(radius, max - 1 - block.y); y++) for (let x = -radius; x <= radius; x++) for (let z = -radius; z <= radius; z++) {
    if (!x && !y && !z) continue;
    const other = block.offset({ x, y, z });
    if (other && !other.isAir && test(other)) return true;
  }
  return false;
}
/** (wie `canSeeSky` in Java: Auch Laub, Wasser und Eis verdecken den Himmel) */
const underSky = block => openSky(block.dimension, { x: block.x + 0.5, y: block.y + 1, z: block.z + 0.5 });

const PLACE = {
  fire: block => nearby(block, 2, b => HOT(b) || lit(b)),
  ice: block => nearby(block, 1, COLD),
  lightning: block => (weather.data.thunder && underSky(block)) || nearby(block, 3, ROD),
  nature: block => (block.above()?.getLightLevel() ?? 0) >= 9 && SOIL(block.below()) && nearby(block, 2, GREEN),
  earth: block => !underSky(block) && STONE(block.below()),
  water: block => block.isWaterlogged || block.above()?.isLiquid,
};
/** Liegt das Ei an einem Ort, an dem es brüten kann? */
export const canIncubate = block => PLACE[eggElement(block.typeId)](block);
const middle = block => ({ x: block.x + 0.5, y: block.y + 0.5, z: block.z + 0.5 });
/** Der Spieler, dem der Schlüpfling gehören wird. */
export const witness = block => block.dimension.getPlayers({ location: middle(block), maxDistance: WITNESS_RANGE }).filter(p => p.getGameMode() !== "Spectator")
  .sort((a, b) => dist(a.location, middle(block)) - dist(b.location, middle(block)))[0];

let hatchling = () => {};
/** `fn(element, dimension, ort, spieler)`: Hier schlüpft einer. */
export const onHatch = fn => void (hatchling = fn);

/** Bringt das Brüten um `steps` Risse voran; danach schlüpft der Drache (nur, wenn jemand dabei ist). */
export function advance(block, steps = 1) {
  const element = eggElement(block.typeId);
  if (!element) return;
  const old = block.permutation.getState("kaw:hatch"), next = old + steps, player = witness(block);
  if (next <= 3 || !player) {
    if (old < 3) {
      block.setPermutation(block.permutation.withState("kaw:hatch", Math.min(3, next)));
      sound(block.dimension, "kaw.block.dragon_egg.crack", middle(block), { volume: 0.8, pitch: rand(0.9, 1.1) });
    }
    return;
  }
  const { dimension } = block, at = middle(block), wet = block.isWaterlogged || block.above()?.isLiquid;
  block.setType(wet ? "minecraft:water" : "minecraft:air");
  sound(dimension, "kaw.block.dragon_egg.hatch", at);
  for (let i = 0; i < 10; i++) sparks(dimension, element, { x: at.x + rand(-0.4, 0.4), y: at.y + rand(-0.2, 0.5), z: at.z + rand(-0.4, 0.4) }, 1.6);
  forgetEgg(dimension.id, block);
  hatchling(element, dimension, { ...at, y: at.y - 0.5 }, player);
}
export function sparks(dimension, element, at, lift = 0.8) {
  particle(dimension, TYPES[element].spark, at, { "variable.aim": { x: rand(-0.3, 0.3), y: 1, z: rand(-0.3, 0.3) }, "variable.range": lift, "variable.size": 0.25, "variable.count": 1 });
}

const same = (egg, d, at) => egg.d === d && egg.x === at.x && egg.y === at.y && egg.z === at.z;
export function rememberEgg(block) {
  const at = block.location, d = block.dimension.id;
  if (eggs.data.some(egg => same(egg, d, at))) return;
  eggs.data.push({ d, x: at.x, y: at.y, z: at.z });
  eggs.touch();
}
function forgetEgg(d, at) {
  const i = eggs.data.findIndex(egg => same(egg, d, at));
  if (i < 0) return;
  eggs.data.splice(i, 1);
  eggs.touch();
}

/** Sagt ihm, ob das Ei hier brütet – und wenn nicht, was ihm fehlt. (Was er da liest, soll auch stimmen: Ein Ei, das niemand gesetzt hat, fehlte bis 1.0.11 im Buch und schlüpfte nie.) */
export function tellPlace(player, block) {
  if (!player.isValid || !block.isValid || !eggElement(block.typeId)) return;
  rememberEgg(block);
  const good = canIncubate(block);
  actionbar(player, good ? "§a" : "§e", good ? t("kaw.begleiter.egg.warm") : t(`lore.kingdomsatwar.${eggElement(block.typeId)}_dragon_egg.3`));
}
world.afterEvents.playerPlaceBlock.subscribe(guard("Drachenei", ({ block, player }) => {
  if (!eggElement(block.typeId)) return;
  rememberEgg(block);
  later(4, () => tellPlace(player, block), "Platz fürs Ei");
}));
// (gleich, was er in der Hand hält: Kaum einer legt sein Schwert weg, um ein Ei zu befühlen – und wer Magma danebensetzt, liest, dass es jetzt warm genug ist)
world.beforeEvents.playerInteractWithBlock.subscribe(guard("Drachenei antippen", ({ block, player, isFirstEvent }) => {
  if (isFirstEvent && eggElement(block.typeId)) later(2, () => tellPlace(player, block), "Platz fürs Ei");
}));
world.afterEvents.entitySpawn.subscribe(({ entity }) => {
  // Ein Blitzschlag bis sechs Blöcke weit bringt Blitzdrachen-Eier voran
  if (!entity.isValid || entity.typeId !== "minecraft:lightning_bolt") return;
  const at = entity.location, d = entity.dimension;
  soon(() => {
    for (const egg of [...eggs.data]) {
      if (egg.d !== d.id || Math.max(Math.abs(egg.x - at.x), Math.abs(egg.y - at.y), Math.abs(egg.z - at.z)) > 6.5) continue;
      const block = d.isChunkLoaded(egg) ? d.getBlock(egg) : undefined;
      if (block && eggElement(block.typeId) === "lightning") advance(block);
    }
  }, "Blitz und Ei");
});

// Java: ein Zufallstick je 1365 Ticks, jeder zweite bringt es voran – gut neun Minuten bis zum Schlüpfen
const EVERY = 40, CHANCE = EVERY / 2730;
export function brood(haste = 1) {
  for (const egg of [...eggs.data]) {
    const dimension = world.getDimension(egg.d);
    if (!dimension.isChunkLoaded(egg)) continue;
    const block = dimension.getBlock(egg);
    if (!block) continue;
    const element = eggElement(block.typeId);
    if (!element) {
      forgetEgg(egg.d, egg);
      continue;
    }
    if (!witness(block) || !canIncubate(block)) continue;
    sparks(dimension, element, { x: egg.x + rand(0.25, 0.75), y: egg.y + rand(0.9, 1.2), z: egg.z + rand(0.25, 0.75) });
    if (chance(CHANCE * haste)) advance(block);
  }
}
every(EVERY, () => brood(), "Dracheneier");
