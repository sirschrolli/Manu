// Die Dörfer gehören zu dem Reich, in dessen Land sie liegen: Auf dem Dorfplatz weht seine Fahne, wer das Dorf betritt, liest, wem es gehört, und seine
// Händler machen den Preis danach – Händlerreiche und Verbündete geben Rabatt, im Krieg wird es teurer, im eigenen Land gibt es ein Zehntel nach.
import { world } from "@minecraft/server";
import { answer, ask } from "../../core/bus.js";
import { everyone } from "../../core/everyone.js";
import { actionbar, t } from "../../core/text.js";
import { every } from "../../core/time.js";
import { placesNear } from "../../world/places.js";
import { marketRight } from "../links.js";
import { field } from "../reich/dynasty.js";
import { armsOf, bannerAt, isOld, poleTo, rehang } from "./banners.js";
import { discount } from "./diplomacy.js";
import { landAt } from "./land.js";
import { colored, fullName, realmAt, villageDiscount } from "./realms.js";
import { atWar, conqueror, isConquered } from "./state.js";

const OVER = "minecraft:overworld", NEAR = 80, INSIDE = 36, OWN = 10, MARKUP = 25;
const VILLAGE = /^village_(?!vampire)/, FENCE = { nordic: "spruce_fence", clay: "acacia_fence", stilt: "mangrove_fence" };
const rules = (town, id) => town.owner === id || town.rulers.some(r => r.id === id);

/** Wem ein Ort gehört und wie der Spieler dazu steht: { land } oder { realm, state: "yours", "conquered", "war", "" } */
export function ownership(player, at) {
  const land = landAt(OVER, at);
  if (land) return { land, mine: rules(land, player.id) };
  const realm = realmAt(at.x, at.z), by = realm && conqueror(realm.id);
  return { realm, state: !realm ? undefined : by ? (by === player.id ? "yours" : "conquered") : atWar(realm.id, player.id) ? "war" : "" };
}
/** Rabatt der Dorfhändler in Prozent (negativ: Aufschlag). */
export function villagePrice(player, at) {
  const { land, mine, realm, state } = ownership(player, at);
  if (land) return mine ? OWN + marketRight(land) : 0;
  if (!realm || state === "conquered") return 0;
  if (state === "yours") return OWN;
  if (field.blockaded(realm.id, player.id)) return -2 * MARKUP;                              // (die Handelssperre der Verbündeten, plans/wars.js)
  return state === "war" ? -MARKUP : villageDiscount(realm) + discount(realm, player.id);
}
answer("trade_discount", ({ player, trader }) => {
  if (trader.dimension.id !== OVER || !trader.getComponent("minecraft:type_family")?.hasTypeFamily("kaw_villager")) return undefined;
  return villagePrice(player, trader.location) || undefined;
});
answer("conquered", ({ realm }) => isConquered(realm) || undefined);

/** Die Zeile über der Schnellleiste, wenn man ein Dorf betritt. */
export function announceVillage(player, place) {
  const name = ask("village_name", { dimension: player.dimension, at: place }, "") || t("kaw.war.village"), { land, mine, realm, state } = ownership(player, place), V = (id, ...args) => t(`realm.kingdomsatwar.village${id}`, name, ...args);
  if (land) actionbar(player, mine ? "§6" : "§e", mine ? V(".own_land", land.name) : V(".town_land", land.name, land.ownerName ?? "?"));
  else if (realm) actionbar(player, { yours: "§6", conquered: "§7", war: "§c" }[state] ?? "§f", state ? V(`.${state}`, fullName(realm)) : V("", colored(realm)));
}

// ------------------------------------------------------------------------------------------------ Der Fahnenmast
const SOFT = /short_grass|tall_grass|fern|dandelion|poppy|bush|snow_layer|flower|bluet|allium|orchid|tulip|daisy|petals|leaf_litter/, open = block => !!block && (block.isAir || !block.isLiquid && SOFT.test(block.typeId));
/** Ein Platz am Rand des Dorfplatzes: fester Boden, darüber fünf Blöcke frei, ringsum nichts im Weg. */
export function mastSpot(dimension, { x, y, z }) {
  for (let r = 4; r <= 14; r++) {
    const steps = Math.max(12, r * 6);
    for (let i = 0; i < steps; i++) {
      const a = i * Math.PI * 2 / steps + r * 0.61, ground = dimension.getTopmostBlock({ x: x + Math.round(Math.cos(a) * r), z: z + Math.round(Math.sin(a) * r) });
      if (!ground || ground.isLiquid || SOFT.test(ground.typeId) || Math.abs(ground.location.y - y) > 2 || /leaves|slab|stairs|fence|wall|bell|carpet|chest|table/.test(ground.typeId)) continue;
      if (![1, 2, 3, 4, 5].every(k => (k === 1 ? open(ground.above(k)) : ground.above(k)?.isAir))) continue;
      if ([ground.north(), ground.south(), ground.east(), ground.west()].every(side => side && open(side.above()) && open(side.above(2)))) return ground.above().location;
    }
  }
  return undefined;
}
const flagOf = (player, place) => {
  if (landAt(OVER, place)) return "army";
  const realm = realmAt(place.x, place.z);
  return !realm || isConquered(realm.id) ? "army" : realm.design;
};
/** Richtet den Mast auf oder hängt die neue Fahne daran, wenn das Dorf den Herrn gewechselt hat. */
export function hoist(player, place) {
  const { dimension, data } = place, flag = flagOf(player, place);
  if (data.mast === 0 || data.flag === flag && data.arms) return;         // (`arms`: Masten aus früheren Fassungen tragen noch eine Raute)
  if (!data.mast) {
    const foot = mastSpot(dimension, place);
    data.mast = foot ? [foot.x, foot.y, foot.z] : 0;                      // kein Platz: nicht jedes Mal neu suchen
    place.save();
    if (!foot) return;
    for (let k = 0; k < 3; k++) dimension.getBlock({ x: foot.x, y: foot.y + k, z: foot.z }).setType(`minecraft:${FENCE[place.info.style] ?? "dark_oak_fence"}`);
    dimension.getBlock({ x: foot.x, y: foot.y + 3, z: foot.z }).setPermutation(bannerAt(flag, poleTo(place.x - foot.x, place.z - foot.z)));      // zur Mitte des Platzes gewandt
  } else {
    const old = dimension.getBlock({ x: data.mast[0], y: data.mast[1] + 3, z: data.mast[2] });
    if (!old) return;
    if (data.arms ? armsOf(old.typeId) === data.flag : isOld(old, data.flag)) rehang(old, flag);      // (hat jemand es abgenommen oder ein anderes aufgesteckt, bleibt es dabei)
  }
  data.arms = 1;
  data.flag = flag;
  place.save();
}

const inside = new Map();
every(40, () => {
  for (const player of everyone()) {
    if (player.dimension.id !== OVER || player.getGameMode() === "Spectator") continue;
    const p = player.location;
    let here;
    for (const place of placesNear(player.dimension, p, NEAR)) {
      if (!VILLAGE.test(place.kind)) continue;
      try {
        hoist(player, place);
      } catch (error) {
        if (!/[Uu]nloaded/.test(`${error?.name}${error}`)) throw error;   // ein Stück des Platzes fehlt noch: nächstes Mal
      }
      if (Math.hypot(p.x - place.x, p.z - place.z) < INSIDE) here ??= place;
    }
    if (!here) {
      inside.delete(player.id);
      continue;
    }
    if (inside.get(player.id) === here.id) continue;
    inside.set(player.id, here.id);
    announceVillage(player, here);
  }
}, "Dörfer der Reiche");
world.afterEvents.playerLeave.subscribe(({ playerId }) => void inside.delete(playerId));
