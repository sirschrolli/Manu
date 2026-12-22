// Zahlen, die über einen Spieler etwas aussagen (wie `Meters` in Java). Eigene Zähler führt watch.js; was andere Themen wissen, erfragen wir
// mit `ask("meter", { player, id })` – die Kennungen heißen wie hier: town_tier, residents, building/house, fish_species, fish_habitat/lava,
// hearts, mana, branch/miner, spell/fire, staff, army, castles, jewels_worn, recipes …
import { ask } from "../core/bus.js";
import { total } from "../core/coins.js";
import { STORY } from "../data/story.js";
import { chapter } from "../story/chapters.js";
import { current } from "../story/state.js";
import { catalogue } from "./catalogue.js";
import { count, done } from "./store.js";

const HOUR = 72000, DAY = 24000;

/** Wie viele Einträge einer Sorte schon erreicht sind. */
const reached = (player, test) => {
  const { byMark } = catalogue();
  let n = 0;
  for (const mark of done(player)) {
    const entry = byMark.get(mark);
    if (entry && test(entry)) n++;
  }
  return n;
};
const town = (player, read) => {
  const found = ask("town", { player });
  return found ? read(found) ?? 0 : 0;
};

const METERS = {
  hours: player => count(player, "played") / HOUR,
  days_alive: player => count(player, "alive") / DAY,
  coins: total,
  level: player => ask("hero_level", { player }, 0),
  reputation: player => ask("reputation", { player }, 0),
  army: player => ask("army", { player }, 0),
  lands: player => reached(player, entry => entry.kind === "l" && entry.name.startsWith("land_")),
  places: player => reached(player, entry => entry.name.startsWith("place_")),
  jewels: player => reached(player, entry => entry.name.startsWith("jewel_")),
  tasted: player => reached(player, entry => entry.tab === "kitchen" && /^(dish|taste)_/.test(entry.name)),
  advancements: player => done(player).size,
  bosses: player => Object.values(STORY.bosses ?? {}).flat().reduce((sum, id) => sum + count(player, `k ${id}`), 0),
  branches: player => ask("meter", { player, id: "branches" }, 0),
  trades: player => count(player, "#trade"),
  town_tier: player => town(player, found => found.tier),
  residents: player => town(player, found => found.residents),
  beds: player => town(player, found => found.beds),
  buildings: player => town(player, found => found.buildings),
  crowned: player => town(player, found => (found.crowned ? 1 : 0)),
  co_rulers: player => town(player, found => found.coRulers),
};

/** Zahlen, die andere Themen führen (siehe oben) – die eigenen Zähler melden sich von selbst. */
const ASKED = new Set(["quests", "group", "vassals", "castles", "hearts", "mana", "staff", "recipes", "jewels_worn", "fish_best", "fish_species", "fish_total", "fish_treasures"]);
/** Muss man diese Zahl ab und zu erfragen? */
export const asked = name => !!METERS[name] || ASKED.has(name) || (name.includes("/") && !name.startsWith("#"));

/** Der Stand einer Zahl. */
export function value(player, name) {
  const told = ask("meter", { player, id: name });
  if (typeof told === "number") return told;
  if (METERS[name]) return Number(METERS[name](player)) || 0;
  if (name.startsWith("chapter/")) return current(player).index >= (chapter(name.slice(8))?.index ?? Infinity) ? 1 : 0;
  return count(player, name);
}
