// Für Spielleiter (Chronik → Spielleiter → Siedlung): Baustoffe schenken, einen Bau sofort fertigstellen, eine Stufe setzen, Leute holen, krönen.
import { ItemStack } from "@minecraft/server";
import { adminEntry, openAdmin } from "../core/admin.js";
import { confirm, list } from "../core/menu.js";
import { t, tell } from "../core/text.js";
import { job } from "../core/time.js";
import { dismiss, spawnCitizen } from "./citizens.js";
import { addReputation } from "./reputation.js";
import { nameOf } from "./sites.js";
import { P, dimensionOf, freeWorkplace, having, managedAt, save, tier } from "./state.js";
import { DEPTH, REACH, chests, containerAt, storeAll } from "./storage.js";
import { JOBS, JOB_IDS, TIERS, jobName, tierName } from "./types.js";
import { finishNow } from "./work.js";
import { settle } from "./beds.js";
import { rise } from "./reign.js";

const townOf = player => managedAt(player.id, player.dimension.id, player.location);
const GIFT = [["minecraft:oak_planks", 640], ["minecraft:cobblestone", 896], ["minecraft:iron_ingot", 128], ["minecraft:bread", 128], ["minecraft:coal", 64]];

/** Füllt das Lager; fehlt der Platz, stellt es Fässer neben das Banner. */
export function supply(town, goods = GIFT) {
  const dimension = dimensionOf(town);
  let left = storeAll(town, goods);
  const [x, y, z] = town.banner;
  for (let r = 2; r <= REACH && left.length; r++) {
    for (let dx = -r; dx <= r && left.length; dx++) {
      for (let dz = -r; dz <= r && left.length; dz++) {
        if (Math.max(Math.abs(dx), Math.abs(dz)) !== r) continue;
        for (let dy = 1; dy >= -DEPTH + 2; dy--) {
          const block = dimension.getBlock({ x: x + dx, y: y + dy, z: z + dz });
          if (!block?.isAir || block.below(1)?.isAir !== false || block.below(1).typeId === "minecraft:barrel") continue;
          block.setType("minecraft:barrel");
          const box = containerAt(dimension, block.location);
          left = left.map(([id, n]) => {
            while (n > 0) {
              const stack = new ItemStack(id, Math.min(64, n)), rest = box.addItem(stack);
              n -= Math.min(64, n) - (rest?.amount ?? 0);
              if (rest) break;
            }
            return [id, n];
          }).filter(([, n]) => n > 0);
          break;
        }
      }
    }
  }
  chests(town, true);
  return !left.length;
}

/** Setzt die Stufe: holt so viele Leute (mit den Berufen, für die es Arbeit gibt), bis sie erreicht ist – oder entlässt sie wieder. */
export function setTier(town, wanted) {
  const from = TIERS[wanted].people, to = (TIERS[wanted + 1]?.people ?? Infinity) - 1;
  for (let i = 0; town.people.length < from && i < 40; i++) {
    const free = JOB_IDS.filter(id => JOBS[id].place && freeWorkplace(town, id));
    if (!spawnCitizen(town, free[0] ?? JOB_IDS[i % JOB_IDS.length])) break;
  }
  while (town.people.length > to) dismiss(town, town.people[town.people.length - 1]);          // (was sie bei sich tragen, kommt ins Lager)
  settle(town);
  save();
  return tier(town) === wanted;
}
/** Eine kleinere Stufe heißt: Leute gehen, und zwar für immer. Das fragt er vorher. */
async function chooseTier(player, town, wanted) {
  const leave = town.people.length - (TIERS[wanted + 1]?.people ?? Infinity) + 1;
  if (leave > 0 && !(await confirm(player, { title: tierName(wanted), body: t("kaw.town.admin.tier.sure", leave), yes: t("kaw.town.yes"), no: t("kaw.town.no") }))) return void menu(player);
  setTier(town, wanted);
  tell(player, "§a", t("kaw.town.admin.done"));
}

async function menu(player) {
  const town = townOf(player);
  if (!town) return tell(player, "§c", t("message.kingdomsatwar.town.place.no_town"));
  const done = key => tell(player, "§a", t(key)), back = { text: t("kaw.admin.back"), run: () => menu(player) };
  return list(player, {
    title: t("kaw.town.admin"),
    body: t("kaw.town.admin.body", town.name, tierName(tier(town)), town.people.length),
    entries: [
      { text: t("kaw.town.admin.supply"), icon: "textures/blocks/barrel_side", run: () => (supply(town), done("kaw.town.admin.supplied")) },
      ...town.sites.map(site => ({ text: t("kaw.town.admin.finish", nameOf(site)), icon: "textures/items/iron_shovel", run: () => void job(finishNow(town, site), "Bau fertigstellen") })),
      { text: t("kaw.town.admin.tier"), icon: "textures/ui/FriendsDiversity", run: () => list(player, {
        title: t("kaw.town.admin.tier"),
        entries: [...TIERS.map((_, i) => ({ text: tierName(i), run: () => chooseTier(player, town, i) })), back],
      }) },
      { text: t("kaw.town.admin.citizen"), icon: "textures/ui/icon_steve", run: () => list(player, {
        title: t("kaw.town.admin.citizen"),
        entries: [...JOB_IDS.map(id => ({ text: jobName(id), icon: JOBS[id].icon, run: () => (spawnCitizen(town, id), done("kaw.town.admin.done")) })), back],
      }) },
      { text: t("kaw.town.admin.reputation"), icon: "textures/ui/permissions_member_star", run: () => (addReputation(player, 250), done("kaw.town.admin.done")) },
      { text: t(town.crowned ? "kaw.town.admin.uncrown" : "kaw.town.admin.crown"), icon: "textures/kaw/item/gemstone_crown", run: () => {
        town.crowned = !town.crowned;
        save();
        done("kaw.town.admin.done");
      } },
      { text: t("kaw.town.admin.rise"), icon: "textures/items/iron_sword", run: () => void rise(town) },
      { text: t("kaw.admin.back"), run: openAdmin },
    ],
  });
}
adminEntry({ order: 40, text: t("kaw.town.admin"), icon: "textures/kaw/item/gold_coin", run: menu });
export { P, having, menu as townAdmin };
