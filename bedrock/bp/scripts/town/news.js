// Was die Reisenden in der Herberge erzählen – Richtung und Entfernung stimmen, und wohin es geht, zeichnen sie gegen Münzen auf eine Karte:
//   der Pilger, wo ein Bauwerk, ein Heiligtum oder ein Dungeon liegt, an dem er vorbeikam;
//   der Kaufmann, was die Reiche ringsum tun: wer mit wem im Krieg liegt, wessen Burg gefallen ist, wer verbündet ist, sonst Stärke und Schwäche;
//   der Söldner, wo ein gesuchter Hauptmann lagert (und was auf seinen Kopf ausgesetzt ist), sonst ein Räuberlager oder eine Raubritterburg.
import { ask } from "../core/bus.js";
import { price } from "../core/coins.js";
import { t } from "../core/text.js";
import { pick } from "../core/vec.js";
import { search } from "../finds/maps.js";
import { placeName } from "../story/places.js";
import { fullName, realmsAround, ruler, seatOf, trait } from "../war/realm/realms.js";
import { atWar, isConquered, isLordless, pactIf } from "../war/realm/state.js";
import { steps, toward } from "./rumors.js";

/** So weit reicht das, wovon ein Reisender gehört hat (Blöcke). */
const REACH = 3000, HOME = "minecraft:overworld";
/** Die Orte der Pilger: Dungeons, Hallen der Tiefe, Tempel, Klöster, Heiligtümer – und die Wunder der Oberwelt. */
const SITES = ("dungeon deep_dungeon mirror labyrinth crypt dwarf_hall troll_den brood_grotto serpent_temple buried_abbey silent_cathedral trial_arena fallen_star tide_shrine caravanserai "
  + "witch_tree frost_grotto sunken_temple sea_dragon aqueduct alchemist_tower apiary barrow hunting_lodge senn_hut crystal_grotto forgotten_vault smuggler_cove").split(" ");
const N = "traveler.kingdomsatwar.news.";

const goalOf = ({ x, y, z, id }) => ({ x: Math.round(x), y: y === undefined ? undefined : Math.round(y), z: Math.round(z), dimension: HOME, id });
const within = (from, place) => place && Math.hypot(place.x - from.x, place.z - from.z) <= REACH;

async function pilgrim(from, dimension) {
  const left = [...SITES];
  // drei Orte versucht er (zufällig gewählt): Der erste, den es in der Nähe gibt, ist seine Geschichte
  for (let i = 0; i < 3; i++) {
    const [site] = left.splice(Math.floor(Math.random() * left.length), 1), place = await search([site], dimension, from);
    if (!within(from, place)) continue;
    const name = placeName(site);
    return { line: t(`${N}pilgrim.${1 + Math.floor(Math.random() * 3)}`, name, toward(from, place), steps(from, place)), goal: goalOf(place), place: name };
  }
  return { line: t(`${N}pilgrim.none`) };
}

function merchant(from, player) {
  const near = realmsAround(from.x, from.z, REACH * 1.5).slice(0, 3);
  if (!near.length) return { line: t(`${N}merchant.none`) };
  // eines der drei nächsten Reiche – wovon man in den Schänken eben spricht
  const realm = pick(near), seat = seatOf(realm), name = fullName(realm), way = [toward(from, seat), steps(from, seat)], pact = pactIf(realm.id, player.id);
  const state = isConquered(realm.id) ? "conquered" : atWar(realm.id, player.id) ? "war" : isLordless(realm.id) ? "lord_fallen" : pact?.tributary ? "tribute" : pact?.treaty;
  let line;
  if (state) line = t(`${N}merchant.${state}`, name, ...way);
  else if (Math.random() < 0.5) line = t(`${N}merchant.traits`, name, ...way, trait(realm.strength), trait(realm.weakness));
  else line = t(`${N}merchant.ruler`, ruler(realm), name, ...way, trait(realm.strength));
  return { line, goal: goalOf({ x: seat.x, z: seat.z }), place: name };   // (seine Kennung ist die des Reichs, nicht die eines Bauwerks)
}

async function mercenary(from, dimension) {
  const wanted = ask("wanted", { from, radius: REACH });
  if (wanted) {
    return { line: t(`${N}mercenary.wanted`, wanted.name, price(wanted.reward), toward(from, wanted), steps(from, wanted)), goal: goalOf({ x: wanted.x, z: wanted.z }), place: t("traveler.kingdomsatwar.place.gang", wanted.name) };
  }
  for (const [site, key] of [["bandit_camp", "raeuberlager"], ["robber_castle", "raubritterburg"]]) {
    const place = await search([site], dimension, from);
    if (within(from, place)) return { line: t(`${N}mercenary.${key}`, toward(from, place), steps(from, place)), goal: goalOf(place), place: placeName(site) };
  }
  return { line: t(`${N}mercenary.none`) };
}

/** Was dieser Reisende zu erzählen hat: { line, goal, place } – ohne Ziel gibt es keine Karte. */
export async function tidings(kind, player, entity) {
  const from = { ...entity.location }, { dimension } = entity;
  if (dimension.id !== HOME) return { line: t(`${N}far_from_home`) };
  return kind === "pilgrim" ? pilgrim(from, dimension) : kind === "merchant" ? merchant(from, player) : mercenary(from, dimension);
}
