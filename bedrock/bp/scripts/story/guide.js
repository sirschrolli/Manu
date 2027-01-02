// Der Wegweiser: Er zeigt immer zum nächsten Ziel der Geschichte (am Anfang: zum nächsten Dorf) – oder zu einem Ort, den der Spieler in der Chronik wählt. Wer
// stirbt, den führt er zurück zu seinen Sachen. Zu sehen ist er als Stern auf der Ortungsleiste; wer die Chronik in der Hand hält, liest darüber Pfeil,
// Entfernung und Namen – oder, wo es keinen Ort dazu gibt, was als Nächstes zu tun ist.
import { LocationWaypoint, WaypointTexture, world } from "@minecraft/server";
import { ask, on } from "../core/bus.js";
import { gameTime } from "../core/clock.js";
import { alive } from "../core/combat.js";
import { everyone } from "../core/everyone.js";
import { actionbar, join, t, tell } from "../core/text.js";
import { every, guard, later } from "../core/time.js";
import { bearing, ELEMENTS, roundish } from "./chapters.js";
import * as icons from "./icons.js";
import { nearestVillage } from "./locate.js";
import { locate, placeName } from "./places.js";
import { current, defeated, lair, DEFEATED, own, seal } from "./state.js";
import { nextLine, stepTarget } from "./steps.js";
import { TARGETS } from "./track.js";

const OVERWORLD = "minecraft:overworld";
const full = dimension => (dimension.includes(":") ? dimension : ["overworld", "nether", "the_end"].includes(dimension) ? `minecraft:${dimension}` : `kingdomsatwar:${dimension}`);

/** Name eines Nests: genau, sobald man dort war, vorher nur das Gerücht. */
export const nestName = (player, element) => (own.of(player).found.includes(element) || lair(element).phase === DEFEATED ? t(`lair.kingdomsatwar.${element}.name`) : t(`lair.kingdomsatwar.${element}.unknown`));

/** Das nächstgelegene Nest eines Drachen, der noch nicht frei ist: { element, place }. */
export function nearestNest(player) {
  if (player.dimension.id !== OVERWORLD) return undefined;
  let best;
  for (const element of ELEMENTS) {
    if (lair(element).phase === DEFEATED) continue;
    const place = locate(`${element}_dragon_lair`, player.location, OVERWORLD);
    if (!place) continue;
    const { distance } = bearing(player.location, place);
    if (!best || distance < best.distance) best = { element, place, distance };
  }
  return best;
}

/** Trägt der Spieler einen Splitter, der noch in den Kreis gehört (oder sind mehr Drachen frei als Splitter gesetzt)? */
export const shardWaits = () => defeated() > seal.data.inserted.length && !seal.data.broken;

/** Wohin die Geschichte als Nächstes führt: { name, place } – `place` fehlt, wenn es hier keinen Ort dazu gibt. */
export function storyTarget(player) {
  const { id, dragon } = current(player);
  const here = player.dimension.id;
  const circle = () => ({ name: placeName("seal_circle"), place: here === OVERWORLD ? locate("seal_circle", player.location, here) : undefined });
  if (id === "kingdom") return stepTarget(player);
  if (id === "chronicle" || id === "seal") return circle();
  if (dragon) {
    if (shardWaits()) return circle();
    const nest = nearestNest(player);
    return nest && { name: nestName(player, nest.element), place: nest.place };
  }
  if (id === "crown") {
    const town = ask("town", { player });
    return town?.center && { name: t("kaw.story.guide.town"), place: { ...town.center, dimension: town.dimension ?? OVERWORLD } };
  }
  const place = TARGETS[here];
  return place && { name: placeName(place), place: locate(place, player.location, here) };
}

/** Das Ziel des laufenden Kapitels einer Questreihe (chains.js), wenn es eines hat. */
export function questTarget(player) {
  const quest = ask("quest_target", { player });
  return quest && { name: quest.name, place: { x: quest.x, y: quest.y ?? player.location.y, z: quest.z, dimension: OVERWORLD } };
}

/** Das gewählte Ziel des Spielers: ein Ort { name, x, z, dimension }; „off“; „story“ (nur die Geschichte) – sonst von selbst die Questreihe, dann die Geschichte. */
export function target(player) {
  const { guide } = own.of(player);
  if (guide === "off") return undefined;
  if (guide && typeof guide === "object") return { name: guide.place ? placeName(guide.place) : guide.name, place: { x: guide.x, y: guide.y ?? player.location.y, z: guide.z, dimension: full(guide.dimension) }, own: true };
  const found = (guide === "story" ? undefined : questTarget(player)) ?? storyTarget(player);
  return found?.place && { ...found, place: { ...found.place, dimension: full(found.place.dimension ?? OVERWORLD) } };
}

export function aim(player, guide) {
  own.of(player).guide = guide;
  own.touch(player);
  point(player);
}

/** Richtet den Wegweiser auf das nächste Dorf: Dort warten Aufträge, Händler und Söldner. Ist man da, zeigt er wieder zum Ziel der Geschichte. */
export async function toVillage(player) {
  const place = await nearestVillage(player.dimension, player.location);
  if (!player.isValid) return;
  if (!place) return void tell(player, "§7", t("kaw.story.guide.village.none"));
  aim(player, { place: place.kind, x: Math.round(place.x), z: Math.round(place.z), dimension: "overworld", once: true });
  player.playSound("lodestone_compass.link_compass_to_lodestone");
  tell(player, t("kaw.story.guide.set"), " ", pointer(player));
}
const THERE = 40;
function arrived(player) {
  const { guide } = own.of(player);
  if (guide?.once && player.dimension.id === full(guide.dimension) && bearing(player.location, guide).distance < (guide.near ?? THERE) || guide?.until < gameTime()) aim(player, guide.after ?? null);
}

// ------------------------------------------------------------------------------------------------------------------ Zurück zu den eigenen Sachen
/** So nah (Blöcke) muss er kommen; so lange (Ticks) zeigt der Stern dorthin, danach wieder zum vorigen Ziel. Aus einer Kampfwelt oder einem Dungeon führt kein Weg zurück. */
const PICK_UP = 6, FADES = 12000, OPEN = /^minecraft:|:(shadow_world|fae_realm|the_void|the_abyss|urmeer)$/;
/** Merkt sich, wo er gefallen ist – in seinem Buch: Mancher verlässt die Welt, noch ehe er wieder aufsteht. */
function fell(player, at) {
  own.of(player).fallen = at;
  own.touch(player);
}
on("player_died", ({ player }) => {
  const { x, y, z } = player.location, { id: dimension, heightRange } = player.dimension;
  // (wer in die Leere stürzt, hat alles verloren)
  if (!world.gameRules.keepInventory && OPEN.test(dimension) && y > heightRange.min) fell(player, { x: Math.floor(x), y: Math.floor(y), z: Math.floor(z), dimension });
});
world.afterEvents.playerSpawn.subscribe(guard("Zurück zu den Sachen", ({ player }) => {
  // (erst sagt das Spiel, dass er noch schwach ist)
  if (own.of(player).fallen) later(60, () => {
    const at = player.isValid && alive(player) && own.of(player).fallen;
    if (!at) return;
    fell(player);
    if (!["Survival", "Adventure"].includes(player.getGameMode())) return;
    const { guide } = own.of(player), found = bearing(player.location, at), here = player.dimension.id === at.dimension, dropped = { name: t("kaw.story.guide.fallen"), ...at };
    if (here && found.distance < PICK_UP) return;
    if (guide !== "off") aim(player, { ...dropped, once: true, near: PICK_UP, until: gameTime() + FADES, after: guide?.near ? guide.after : guide });
    tell(player, "§e", !here ? t("kaw.story.guide.fallen.elsewhere") : found.here ? t("kaw.story.guide.fallen.near")
      : t("kaw.story.guide.fallen.far", roundish(found.distance), t(`direction.kingdomsatwar.${found.direction}`)), guide === "off" || !here ? "" : join(" ", t("kaw.story.guide.fallen.star")));
  }, "Zurück zu den Sachen");
}));

/** „Siegelkreis · 340 Blöcke“ mit einem Pfeil, der sich mit dem Blick dreht. */
export function pointer(player, found = target(player)) {
  if (!found) return undefined;
  if (found.place.dimension !== player.dimension.id) return t("kaw.story.guide.elsewhere", found.name);
  const { distance, here } = bearing(player.location, found.place, 12);
  if (here) return { rawtext: [{ text: `${icons.PIN} §6` }, found.name, { text: " §7– " }, t("kaw.story.guide.here")] };
  return { rawtext: [{ text: `${arrow(player, found.place)} §6` }, found.name, { text: " §7– " }, t("kaw.story.guide.blocks", roundish(distance))] };
}
/** Der Pfeil, der von dort, wohin er schaut, zum Ziel weist. */
function arrow(player, { x, z }) {
  const yaw = Math.atan2(player.location.x - x - 0.5, z + 0.5 - player.location.z) * 180 / Math.PI;
  return icons.arrow((yaw - player.getRotation().y) / 45);
}
/** Dasselbe kurz genug für einen Knopf: „↗ 410 · Fachwerkdorf“. */
export function brief(player, found) {
  if (found.place.dimension !== player.dimension.id) return found.name;
  const { distance, here } = bearing(player.location, found.place, 12);
  return join(here ? `${icons.PIN} ` : `${arrow(player, found.place)} ${roundish(distance)} · `, found.name);
}

// ------------------------------------------------------------------------------------------------------------------ Ortungsleiste
const stars = new Map();        // Spieler -> { key, waypoint }
function point(player) {
  const found = target(player);
  const shown = found?.place.dimension === player.dimension.id ? found : undefined;
  const key = shown ? `${Math.round(shown.place.x)},${Math.round(shown.place.z)},${shown.place.dimension}` : "";
  const old = stars.get(player.id);
  if ((old?.key ?? "") === key) return;
  if (old?.waypoint?.isValid) player.locatorBar.removeWaypoint(old.waypoint);
  stars.delete(player.id);
  if (!shown || player.locatorBar.count >= player.locatorBar.maxCount) return;
  const { x, z } = shown.place;
  const waypoint = new LocationWaypoint({ dimension: player.dimension, x, y: shown.place.y ?? 64, z }, { textureBoundsList: [{ texture: WaypointTexture.SmallStar, lowerBound: 0 }] }, { red: 0.95, green: 0.76, blue: 0.35 });
  player.locatorBar.addWaypoint(waypoint);
  stars.set(player.id, { key, waypoint });
}

every(40, () => {
  for (const player of everyone()) {
    if (ask("waiting", { player })) continue;
    arrived(player);
    point(player);
  }
}, "Wegweiser");
const BOOK = "kingdomsatwar:chronicle";
every(8, () => {
  for (const player of everyone()) {
    if (player.getComponent("minecraft:equippable")?.getEquipment("Mainhand")?.typeId !== BOOK) continue;
    const text = pointer(player), next = text ? undefined : nextLine(player);
    if (text) actionbar(player, text);
    else if (next) actionbar(player, "§e", next);
  }
}, "Wegweiser in der Hand");
world.afterEvents.playerLeave.subscribe(({ playerId }) => void stars.delete(playerId));
