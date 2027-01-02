// Wechselnde Waren: Nach jeder Pause hat ein Händler andere (Java: entity/villager/VillageTrades würfelt jeden Platz für sich). Die Tabelle data/town_trades.js
// kennt je Beruf ein Dutzend Bestände aus Läufen der Java-Mod. Daraus entsteht hier einer: jeder wechselnde Platz für sich, und die Bücher aus allem, womit
// Händler handeln. Derselbe Zufall (`seed`, shop.js merkt ihn sich am Händler) gibt immer denselben Bestand – bis zur Pause bleibt sein Angebot, wie es ist.
import { offer } from "../core/trade.js";
import { OFFERS, TRADERS } from "../data/town_trades.js";
import { RandomSource } from "../dungeon/java.js";

/** Womit Händler handeln, und die höchste Stufe (Java: das Merkmal „tradeable“). Nur den Schwungkraft-Hieb gibt es in Bedrock nicht. */
export const TRADED = {
  protection: 4, fire_protection: 4, feather_falling: 4, blast_protection: 4, projectile_protection: 4, respiration: 3, aqua_affinity: 1, thorns: 3, depth_strider: 3, sharpness: 5, smite: 5,
  bane_of_arthropods: 5, knockback: 2, fire_aspect: 2, looting: 3, efficiency: 5, silk_touch: 1, unbreaking: 3, fortune: 3, power: 5, punch: 2, flame: 1, infinity: 1, luck_of_the_sea: 3, lure: 3,
  loyalty: 3, impaling: 5, riptide: 3, channeling: 1, multishot: 1, quick_charge: 3, piercing: 4, density: 5, breach: 4, lunge: 3, binding_curse: 1, vanishing_curse: 1, frost_walker: 2, mending: 1,
  thunderstrike: 2, venom: 2, steadfast: 3, vitality: 3, owl_eye: 1, leaping: 2, angler: 3,
};
const NAMES = Object.keys(TRADED), BOOK = "minecraft:enchanted_book";
/** Schätze und Flüche kosten das Doppelte, mehr als 400 kostet keins. */
const DOUBLE = new Set(["binding_curse", "vanishing_curse", "frost_walker", "mending"]), DEAREST = 400;

/** Ein Buch, jede Verzauberung und jede Stufe gleich oft. */
export function book(random) {
  const id = NAMES[random.nextInt(NAMES.length)], level = 1 + random.nextInt(TRADED[id]);
  const coins = (20 + level * 25 + random.nextInt(level * 15 + 1)) * (DOUBLE.has(id) ? 2 : 1);
  return offer([null, Math.min(coins, DEAREST), [BOOK, 1, { e: { [id]: level } }], 0]);
}

/** Bei wem alle Bücher liegen können. (Gezeitensängerin und Seher der Umbrer führen nur, was zu ihnen passt: Das steht so in der Tabelle.) */
const SCRIBES = new Set(["villager/scribe", "traveler/merchant"]);
/** Der Maurer führt Terrakotta und glasierte Terrakotta in denselben Farben: Bei ihm gehören je zwei Plätze zusammen. */
const PAIRS = new Set(["villager/mason"]);
const same = found => JSON.stringify([found.give, found.get, found.special]);

/** Der Bestand eines Händlers zu diesem Zufall: Angebote wie von `offersOf`. */
export function freshStock(kind, seed) {
  const rows = TRADERS[kind] ?? [], random = RandomSource.create(seed), held = new Set(), out = [];
  let last;
  for (const [slot, first] of (rows[0] ?? []).entries()) {
    const steady = rows.every(row => row[slot] === first), books = SCRIBES.has(kind) && OFFERS[first][2]?.[0] === BOOK;
    let found;
    for (let i = 0; i < 12; i++) {
      if (steady) found = offer(OFFERS[first]);
      else if (books) found = book(random);
      else {
        last = PAIRS.has(kind) && slot % 2 && last ? last : rows[random.nextInt(rows.length)];
        found = offer(OFFERS[last[slot]]);
      }
      // (zweimal dasselbe führt keiner; ein doppeltes Buch bleibt in Java einfach weg)
      if (steady || books || PAIRS.has(kind) || !held.has(same(found))) break;
    }
    if (books && held.has(same(found))) continue;
    held.add(same(found));
    out.push(found);
  }
  return out;
}
