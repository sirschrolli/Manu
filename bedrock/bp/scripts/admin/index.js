// Was Spielleiter brauchen (core/admin.js): die Welt wechseln, Bauwerke finden, Bosse herbeirufen, Heldenerfahrung geben.
import { EntityTypes, world } from "@minecraft/server";
import { adminEntry, openAdmin } from "../core/admin.js";
import { creatureIcon } from "../core/icons.js";
import { emit } from "../core/bus.js";
import { form, list } from "../core/menu.js";
import { entityName, t, tell } from "../core/text.js";
import { report } from "../core/time.js";
import { standNear } from "../core/walk.js";
import { STORY } from "../data/story.js";
import { placeName } from "../story/places.js";
import { nearest, realize } from "../world/plan.js";
import { SITES, WORLDS } from "../world/places.js";
import { bring } from "./landing.js";
import "./oldworld.js";

const back = { text: t("kaw.admin.back"), run: openAdmin };

// ---- Welten
const NAMES = { overworld: "oberwelt", nether: "nether", end: "end", shadow: "schattenwelt", void: "leere", abyss: "abgrund", urmeer: "urmeer", fae: "feenreich" };
/** Die kleinen Bilder der Welten aus dem Fischbuch; die Leere hat dort keins. */
const LOOKS = { overworld: "rivers", urmeer: "sea" }, lookOf = name => (name === "void" ? "textures/items/ender_eye" : `textures/kaw/gui/fenster/wasser_${LOOKS[name] ?? name}`);
async function travel(player, id, at) {
  let dimension;
  try {
    dimension = world.getDimension(id);
  } catch {
    return tell(player, t("kaw.admin.no_world"));
  }
  tell(player, t("kaw.admin.travel"));
  await bring(player, dimension, at);
}
adminEntry({ order: 10, text: t("kaw.admin.worlds"), icon: "textures/kaw/item/rift_key", run: player => list(player, {
  title: t("kaw.admin.worlds"), entries: [...Object.entries(WORLDS).map(([name, id]) => ({ text: t(`kaw.admin.world.${NAMES[name] ?? name}`), icon: lookOf(name), run: () => travel(player, id) })), back],
}) });

// ---- Bauwerke
/** Die Chronik führt sie nicht (story/places.js), einen Namen brauchen sie hier trotzdem. */
const UNLISTED = { castle_ruin: "burgruine", mirror_hall: "spiegelhalle" };
const siteName = kind => (STORY.places[kind] ? placeName(kind) : t(`kaw.admin.site.${UNLISTED[kind]}`));
/** Danach sind sie geordnet: Bei über sechzig sucht man nach dem Namen, der da steht, nicht nach der Kennung. */
const sorted = kind => STORY.places[kind] ?? UNLISTED[kind] ?? kind;
function places(player) {
  const here = Object.entries(WORLDS).find(([, id]) => id === player.dimension.id)?.[0];
  const kinds = Object.keys(SITES).filter(kind => (SITES[kind].world ?? "overworld") === here).sort((a, b) => (sorted(a) < sorted(b) ? -1 : 1));
  if (!kinds.length) return tell(player, t("kaw.admin.no_places"));
  return list(player, { title: t("kaw.admin.places"), body: t("kaw.admin.places.body"), entries: [...kinds.map(kind => ({ text: siteName(kind), run: () => find(player, kind) })), back] });
}
async function find(player, kind) {
  tell(player, t("kaw.admin.search"));
  const place = await nearest(kind, player.dimension, player.location, { reach: 8192 });
  if (!place) return tell(player, t("kaw.admin.not_found"));
  // (was erst vorgemerkt ist, entsteht gleich – sonst stünde er vor einer leeren Wiese)
  const at = (await realize(place)) ?? place;
  tell(player, t("kaw.admin.found", siteName(kind), Math.round(at.x), Math.round(at.z)));
  return list(player, { title: siteName(kind), entries: [{ text: t("kaw.admin.go"), icon: "textures/kaw/item/dragon_compass_icon", run: () => travel(player, player.dimension.id, { x: at.x, y: at.y ?? 80, z: at.z - 40 }) }, back] });
}
adminEntry({ order: 20, text: t("kaw.admin.places"), icon: "textures/kaw/item/dragon_compass_icon", run: places });

// ---- Bosse
function summon(player, id) {
  const look = player.getViewDirection(), flat = Math.hypot(look.x, look.z) || 1, { x, y, z } = player.location;
  const ahead = { x: x + look.x / flat * 12, y, z: z + look.z / flat * 12 };
  try {
    // auf dem Boden dort, nicht im Berg und nicht über dem Abhang; was dann geschieht, weiß das Gerüst der Bosse (boss/core/home.js, `appear`)
    player.dimension.spawnEntity(id, standNear(player.dimension, ahead, { to: 4, up: 10, down: 24 }) ?? { ...ahead, y: y + 1 });
  } catch (error) {
    report(`Spielleiter ${id}`, error);
    tell(player, t("kaw.admin.no_boss"));
  }
}
adminEntry({ order: 30, text: t("kaw.admin.bosses"), icon: "textures/kaw/item/fire_seal_shard", run: player => list(player, {
  title: t("kaw.admin.bosses"), body: t("kaw.admin.bosses.body"), entries: [...Object.values(STORY.bosses).flat().filter(id => EntityTypes.get(id)).map(id => ({ text: entityName(id), icon: creatureIcon(id), run: () => summon(player, id) })), back],
}) });

// ---- Held
adminEntry({ order: 40, text: t("kaw.admin.hero"), icon: "textures/kaw/item/heart_crystal", run: async player => {
  const values = await form(player, { title: t("kaw.admin.hero"), fields: [{ type: "slider", label: t("kaw.admin.hero.xp"), min: 0, max: 200, step: 10, value: 50 }] });
  if (values?.[0]) emit("hero_xp", { player, amount: values[0] * 1000, reason: "admin" });
} });
