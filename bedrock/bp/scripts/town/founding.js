// Gründen: Wer das Stadtbanner aufstellt, gründet eine Siedlung (oder stellt sein Banner wieder auf). Antippen öffnet das Fenster der Siedlung.
import { system, world } from "@minecraft/server";
import { answer, emit } from "../core/bus.js";
import { block } from "../core/components.js";
import { t, tell } from "../core/text.js";
import { bounds, middle } from "./plans.js";
import { celebrate } from "./sites.js";
import { direction, paces } from "./life.js";
import { A, P, addTown, byBanner, dimensionOf, ownTown, radius, removeTown, rulersOnline, rules, save, today, towns } from "./state.js";
import { newTownName } from "./types.js";
import { citizensOf } from "./citizens.js";
import { guard } from "../core/time.js";

const BANNER = "kingdomsatwar:town_banner";
const SPACING = 48, REACH = 84, CAMP_REACH = 32;
/** Womit das Banner sein Fenster öffnet (windows.js trägt sich ein). */
export const window = { open: () => {} };

const lower = block => (block.permutation.getState("minecraft:multi_block_part") === 1 ? block.below(1) : block);
const flat = (a, b) => Math.hypot(a.x - b.x, a.z - b.z);
const stands = town => {
  try {
    return dimensionOf(town).getBlock(P(town.banner))?.typeId === BANNER;
  } catch {
    return undefined;                                                     // nicht geladen: wir wissen es nicht
  }
};

/** Darf dieser Spieler hier ein Banner aufstellen? { result, town, where } – Texte: message.kingdomsatwar.town.found.* */
export function mayFound(player, dimension, at) {
  const own = ownTown(player.id), here = own && own.dim === dimension.id;
  if (own) {
    if (own.up && !(here && flat(P(own.banner), at) < 0.5 && own.banner[1] === at.y) && stands(own) !== false) return { result: here ? "has_banner" : "other_world", town: own, where: P(own.banner) };
    if (!here) return { result: "other_world", town: own };
    const houses = [...own.buildings, ...own.sites].map(b => middle(bounds(b))).sort((a, b) => flat(a, at) - flat(b, at));
    if (houses.length && flat(houses[0], at) > REACH && flat(P(own.banner), at) > CAMP_REACH) return { result: "too_far", town: own, where: houses[0] };
  }
  const near = towns().find(other => other !== own && other.dim === dimension.id && flat(P(other.banner), at) < radius(other) + SPACING);
  if (near) return { result: "too_close", town: own, near };
  return { result: own ? "moved" : "founded", town: own };
}

/** Das Banner steht: Siedlung gründen oder dorthin umziehen. */
export function found(player, dimension, at) {
  const { result, town: own } = mayFound(player, dimension, at);
  if (result === "moved") {
    const far = flat(P(own.banner), at) > 128;
    own.banner = A(at);
    own.up = true;
    own.ownerName = player.name;
    save();
    tell(player, "§a", t(`message.kingdomsatwar.town.found.${far && own.people.length ? "moved_away" : "moved"}`, own.name));
    emit("town_moved", { player, town: own.id });
    return own;
  }
  if (result !== "founded") return undefined;
  const made = addTown({ owner: player.id, ownerName: player.name, name: newTownName(), dim: dimension.id, banner: A(at) });
  made.life.settlerDay = today();
  celebrate(dimension, at);
  tell(player, "§e", t("kaw.town.founded", `§6${made.name}§e`));
  emit("town_founded", { player, town: made.id });
  return made;
}

/** Gehört von diesem Kasten schon etwas einer Siedlung (samt einem Rand für den nächsten Rang)? Der Bauhof der Welt fragt, bevor er dort etwas hinstellt. */
const RIM = 16;
answer("claimed", ({ dimension, x0, z0, x1, z1 }) => towns().some(town => {
  if (dimensionOf(town).id !== dimension.id) return false;
  const [x, , z] = town.banner;
  return Math.hypot(Math.max(x0 - x, 0, x - x1), Math.max(z0 - z, 0, z - z1)) < radius(town) + RIM;
}) || undefined);

/** Löst eine Siedlung auf (Befehl, Untergang); die Häuser bleiben stehen. */
export function disband(town) {
  for (const body of citizensOf(town)) body.entity.remove();
  removeTown(town.id);
  emit("town_disbanded", { town: town.id });
}

block(BANNER, {
  beforeOnPlayerPlace(event) {
    const { player, dimension } = event, at = event.block.location;
    if (!player) return;
    const { result, town, where, near } = mayFound(player, dimension, at);
    if (result === "founded" || result === "moved") {
      system.runTimeout(() => {
        if (player.isValid && dimension.getBlock(at)?.typeId === BANNER) found(player, dimension, at);
      }, 1);
      return;
    }
    event.cancel = true;
    const p = player.location;
    system.run(() => {
      if (!player.isValid) return;
      tell(player, "§c", t(`message.kingdomsatwar.town.found.${result}`, town?.name ?? "", ...(where ? [paces(p, where), direction(p, where)] : [])));
      // Neben der Siedlung eines Freundes geht keine zweite, aber mitregieren darf er
      if (near && !town && !rules(near, player.id)) tell(player, "§7", t("kaw.step.town.friend", near.name, near.ownerName));
    });
  },
  onPlayerInteract(event) {
    const town = byBanner(event.dimension.id, lower(event.block).location);
    if (!town) return void (event.player && tell(event.player, "§7", t("message.kingdomsatwar.town.no_town")));
    window.open(event.player, town);
  },
  onBreak(event) {
    if (event.brokenBlockPermutation.getState("minecraft:multi_block_part") === 1) return;
    const town = byBanner(event.dimension.id, event.block.location);
    if (!town) return;
    town.up = false;
    save();
    for (const player of rulersOnline(town)) tell(player, "§6", t("message.kingdomsatwar.town.banner_removed", town.name));
  },
});

// Nur der Gründer kann das Banner seiner Siedlung abbauen
world.beforeEvents.playerBreakBlock.subscribe(guard("Gründung", event => {
  if (event.block.typeId !== BANNER || event.player.getGameMode() === "Creative") return;
  const town = byBanner(event.dimension.id, lower(event.block).location);
  if (town && town.owner !== event.player.id) event.cancel = true;
}));
