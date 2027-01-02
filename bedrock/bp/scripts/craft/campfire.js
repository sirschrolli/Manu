// Lagerfeuer: Etwa jede dritte Nacht flackert in der Ferne ein Feuer, daran sitzt ein Wanderer. Wer sich zu ihm setzt, hört eine Sage – von einem Ort,
// den es wirklich gibt – und bekommt ihn auf eine Sagenkarte gezeichnet (finds/maps.js hört auf „saga_heard“). Alle Sagen stehen danach im Hauptmenü, und
// von dort führt auf Wunsch auch ohne Karte ein Pfeil hin. Am Morgen packt der Wanderer zusammen. Regeln: Java campfire/*.
//
// Wo ein Ort liegt, wissen die Bauwerke (`ask("locate", …)`) – antwortet niemand, erzählt der Wanderer vom Drachensiegel.
import { BlockPermutation, system, world } from "@minecraft/server";
import { DIAL } from "../data/craft_glyphs.js";
import { ask, emit } from "../core/bus.js";
import { gameTime } from "../core/clock.js";
import { everyone, everyoneIn } from "../core/everyone.js";
import { sound } from "../core/fx.js";
import { menuEntry } from "../core/hub.js";
import { all, kind } from "../core/kinds.js";
import { list } from "../core/menu.js";
import { playerBook, read, write } from "../core/store.js";
import { actionbar, join, t, tell } from "../core/text.js";
import { every, guard } from "../core/time.js";
import { dist, flat, pick, rand, randInt } from "../core/vec.js";
import { playing } from "./play.js";
import { mainhand } from "./station.js";
import { talk } from "./talk.js";

const WANDERER = "kingdomsatwar:wanderer", CAMP = "kaw:camp";
const FROM = 13000, UNTIL = 18000, NEAR = 16, FAR = 28, CROWD = 96, GREET = 10, DAWN = 23000, DUSK = 12000;
/** Worüber es Sagen gibt: Name in den Texten -> Kennung des Bauwerks. */
const PLACES = { sternensturz: "fallen_star", hexenbaum: "witch_tree", trollhoehle: "troll_den", zwergenhalle: "dwarf_hall", gruft: "crypt", schlangentempel: "serpent_temple",
  verschuettetes_kloster: "buried_abbey", stille_kathedrale: "silent_cathedral", labyrinth: "labyrinth", frostgrotte: "frost_grotto", versunkener_tempel: "sunken_temple",
  seedrachengebeine: "sea_dragon", geisterdorf: "ghost_village", basiliskenbrunnen: "basilisk_well", raubritterburg: "robber_castle", schatzinsel: "treasure_isle", totenacker: "graveyard" };
export const SITES = Object.keys(PLACES);
const REACH = 2500, FOUND = 48, KEEPER = 7;
/** Drei Gesichter wie in Java, das letzte eine Frau. */
const FACES = 3;
const MEN = ["Alrik", "Bertram", "Ekkehard", "Falk", "Gerold", "Hagen", "Isenbart", "Konrad", "Lothar", "Ruprecht", "Thorwald", "Wendel", "Yorick"];
const WOMEN = ["Adelheid", "Friedlind", "Gerlind", "Hiltrud", "Mechthild", "Roswitha", "Walburga"];

/** Ist das eine Nacht, in der dieser Spieler auf ein Lager trifft? Ausgelost aus Spieler und Tag, darum immer dieselbe Antwort. */
export function night(id, day) {
  let h = 2166136261 ^ Math.imul(day + 1, 0x9e3779b1);
  for (const c of String(id)) h = Math.imul(h ^ c.charCodeAt(0), 16777619);
  h ^= h >>> 13;
  h = Math.imul(h, 0x5bd1e995);
  return ((h ^ h >>> 15) >>> 0) % 3 === 0;
}

// ------------------------------------------------------------------------------------------- das Lager
const SOFT = /^minecraft:(air|short_grass|tallgrass|tall_grass|fern|large_fern|dead_?bush|snow_layer|.*flower|dandelion|poppy|.*tulip|azure_bluet|allium|oxeye_daisy|cornflower|lily_of_the_valley|blue_orchid|leaf_litter|bush|firefly_bush|wildflowers)$/;
const BAD_GROUND = /leaves|ice$|slab|glass|torch|rail|vine|sign|door|button|lever|web$|cactus|plant|sapling|mushroom$|kelp|coral|slab|stairs|fence|farmland|path|carpet|_log$/;
/** Fünf mal fünf Blöcke eben, fest und frei? */
export function level(dimension, at) {
  for (let dx = -2; dx <= 2; dx++) for (let dz = -2; dz <= 2; dz++) {
    const ground = dimension.getBlock({ x: at.x + dx, y: at.y - 1, z: at.z + dz });
    if (!ground || ground.isAir || ground.isLiquid || SOFT.test(ground.typeId) || BAD_GROUND.test(ground.typeId)) return false;
    for (let dy = 0; dy < 2; dy++) if (!SOFT.test(dimension.getBlock({ x: at.x + dx, y: at.y + dy, z: at.z + dz })?.typeId ?? "?")) return false;
  }
  return true;
}
export function spot(dimension, around) {
  for (let i = 0; i < 20; i++) {
    const a = Math.random() * Math.PI * 2, far = randInt(NEAR, FAR), x = Math.floor(around.x + Math.cos(a) * far), z = Math.floor(around.z + Math.sin(a) * far);
    try {
      let top = dimension.getTopmostBlock({ x, z });
      while (top && SOFT.test(top.typeId)) top = top.below();
      if (top && level(dimension, { x, y: top.y + 1, z })) return { x, y: top.y + 1, z };
    } catch {
      // (dort ist das Land nicht geladen)
    }
  }
  return undefined;
}

/** Baut das Lager und setzt den Wanderer ans Feuer. `stay`: so viele Ticks bleibt er auf jeden Fall, auch am Tag (Spielleiter). */
export function camp(dimension, fire, stay = 0) {
  const placed = [];
  const put = (dx, dz, id, states) => {
    const block = dimension.getBlock({ x: fire.x + dx, y: fire.y, z: fire.z + dz });
    if (!block || !SOFT.test(block.typeId)) return;
    block.setPermutation(BlockPermutation.resolve(id, states));
    placed.push([block.x, block.y, block.z, id]);
  };
  put(0, 0, "minecraft:campfire", { extinguished: false });
  for (const dx of [-1, 0]) put(dx, 2, "minecraft:stripped_spruce_log", { pillar_axis: "x" });
  for (const dz of [-1, 0]) put(-2, dz, "minecraft:brown_carpet");
  const seat = { x: fire.x + 0.5, y: fire.y, z: fire.z - 1.1 };
  const wanderer = dimension.spawnEntity(WANDERER, seat), face = randInt(0, FACES - 1);
  wanderer.setProperty("kingdomsatwar:look", face);
  wanderer.nameTag = pick(face === FACES - 1 ? WOMEN : MEN);
  wanderer.setRotation({ x: 0, y: 0 });
  write(wanderer, CAMP, { fire, seat, placed, told: [], ...(stay ? { until: gameTime() + stay } : {}) });
  sit(wanderer);
  return wanderer;
}
/** Er sitzt (oder steht auf) – die Haltung steht als Eigenschaft am Wesen, darum sieht sie auch, wer später kommt. */
const sit = (wanderer, on = true) => wanderer.setProperty("kingdomsatwar:rest", on ? 2 : 0);
/** Eine Geste der Leute: „wave“ (heranwinken), „talk“ (erzählen), „nod“ (nicken). */
const gesture = (wanderer, name) => wanderer.playAnimation(`animation.kaw.people.${name}`, { controller: `kaw_${name}`, blendOutTime: 0.3 });
const voice = wanderer => sound(wanderer.dimension, `entity.human_${wanderer.getProperty("kingdomsatwar:look") === FACES - 1 ? "female" : "male"}.ambient`, wanderer.location, { volume: 0.7, pitch: rand(0.94, 1.06) });

export function packUp(wanderer) {
  const own = read(wanderer, CAMP, undefined), camp_ = (own?.placed ?? []).map(([x, y, z, id]) => [wanderer.dimension.getBlock({ x, y, z }), id]);
  if (camp_.some(([block]) => !block)) return;                          // ein Teil liegt noch in entladenem Land: Ginge er jetzt, bliebe das für immer stehen
  for (const [block, id] of camp_) if (block.typeId === id) block.setType("minecraft:air");
  wanderer.remove();
}

/** Spieler -> für welchen Tag schon entschieden ist */
const checked = new Map();
const outdoors = player => {
  const { dimension, location } = player;
  if (dimension.id !== "minecraft:overworld" || player.isInWater || location.y < 58) return false;
  const top = dimension.getTopmostBlock({ x: location.x, z: location.z });
  if (top && top.y > location.y) return false;
  return !dimension.getEntities({ location, maxDistance: 48, families: ["villager"] }).length && !dimension.getEntities({ location, maxDistance: 48, families: ["kaw_villager"] }).length;
};
every(200, () => {
  const time = world.getTimeOfDay();
  if (time < FROM || time >= UNTIL) return;
  const day = world.getDay();
  for (const player of everyone()) {
    if (checked.get(player.id) === day || player.getGameMode() === "Spectator") continue;
    if (!night(player.id, day)) {
      checked.set(player.id, day);
      continue;
    }
    if (!outdoors(player)) continue;
    checked.set(player.id, day);
    if (all(WANDERER).some(w => w.dimension.id === player.dimension.id && dist(w.location, player.location) < CROWD)) continue;
    const fire = spot(player.dimension, player.location);
    if (!fire) continue;
    camp(player.dimension, fire);
    actionbar(player, "§6", t("message.kingdomsatwar.campfire.far"));
  }
}, "Lagerfeuer");

/** Wanderer -> wen er schon herangewinkt hat; … -> bis zu welchem Tick er noch erschrocken ist */
const greeted = new Map(), startled = new Map();
kind(WANDERER, {
  every: 20,
  tick(wanderer) {
    const own = read(wanderer, CAMP, undefined), time = world.getTimeOfDay();
    if (!own?.seat) return;                                             // einer ohne Lager (aus dem Ei) hat sich höchstens gemerkt, wem er schon erzählt hat
    if ((time >= DAWN || time < DUSK) && !(own.until > gameTime())) return packUp(wanderer);
    if (startled.get(wanderer.id) > system.currentTick) return;
    if (startled.delete(wanderer.id) || dist(wanderer.location, own.seat) > 0.8) wanderer.teleport(own.seat, { rotation: { x: 0, y: 0 } });
    sit(wanderer);
    const known = greeted.get(wanderer.id) ?? new Set();
    for (const player of wanderer.dimension.getPlayers({ location: wanderer.location, maxDistance: GREET })) {
      if (known.has(player.id) || own.told.includes(player.id)) continue;
      known.add(player.id);
      gesture(wanderer, "wave");
      voice(wanderer);
      actionbar(player, "§6", t("message.kingdomsatwar.campfire.greet", wanderer.nameTag));
    }
    greeted.set(wanderer.id, known);
  },
  hurt(wanderer) {                                                      // aufgeschreckt: Er springt auf und läuft davon; nach einer Weile sitzt er wieder am Feuer
    startled.set(wanderer.id, system.currentTick + 160);
    if (wanderer.isValid) sit(wanderer, false);
  },
});
world.afterEvents.entityRemove.subscribe(({ removedEntityId }) => (greeted.delete(removedEntityId), startled.delete(removedEntityId)));

// ------------------------------------------------------------------------------------------- Sagen
/** Je Spieler die Sagen, die er gehört hat: { site, x, z, found } */
const legends = playerBook("kaw:legends", () => []);
export const legendsOf = player => legends.of(player);
const WINDS = ["north", "northeast", "east", "southeast", "south", "southwest", "west", "northwest"];
/** Himmelsrichtung von `from` nach `to` (0 Norden, im Uhrzeigersinn). */
export const wind = (from, to) => Math.round((Math.atan2(to.x - from.x, from.z - to.z) / (Math.PI / 4)) + 8) % 8;
export const steps = (from, to) => Math.round(flat(from, to) / 50) * 50;

/** Das nächste Bauwerk dieser Sage, wenn es nicht zu weit ist. */
async function find(site, dimension, from) {
  const place = await ask("locate", { id: PLACES[site], from, dimension: dimension.id });
  return place && flat(place, from) <= REACH ? place : undefined;
}

/** Der Wanderer erzählt; gibt die Sage zurück (oder `undefined`: die vom Siegel). */
export async function tellSaga(player, teller, from) {
  const known = legends.of(player), open = SITES.filter(site => !known.some(l => l.site === site)).sort(() => Math.random() - 0.5);
  tell(player, "§3", t("legend.kingdomsatwar.intro", teller));
  sound(player.dimension, "item.book.page_turn", player.location, { volume: 0.8, pitch: 0.9 });
  let legend;
  for (const site of open.slice(0, 4)) {
    const place = await find(site, player.dimension, from);
    if (!player.isValid) return undefined;
    if (!place) continue;
    legend = { site, x: Math.round(place.x), z: Math.round(place.z), found: false };
    break;
  }
  if (!legend) {
    tell(player, "§6§o", t("legend.kingdomsatwar.seal.title"));
    tell(player, "§7", t("legend.kingdomsatwar.seal"));
  } else {
    tell(player, "§6§o", t(`legend.kingdomsatwar.${legend.site}.title`));
    tell(player, "§7", t(`legend.kingdomsatwar.${legend.site}`, t(`direction.kingdomsatwar.${WINDS[wind(from, legend)]}`), steps(from, legend)));
    tell(player, "§8", t("kaw.saga.noted", teller));
    known.push(legend);
    legends.touch(player);
  }
  emit("saga_heard", { player, site: legend?.site, count: known.length, keeper: known.length >= KEEPER });
  return legend;
}

talk(WANDERER, (wanderer, player) => {
  const own = read(wanderer, CAMP, { told: [] });
  if (own.told.includes(player.id)) {
    gesture(wanderer, "nod");
    return tell(player, "§7", t("message.kingdomsatwar.campfire.nothing", wanderer.nameTag || t("entity.kingdomsatwar.wanderer")));
  }
  own.told.push(player.id);
  write(wanderer, CAMP, own);
  gesture(wanderer, "talk");
  voice(wanderer);
  tellSaga(player, wanderer.nameTag || t("entity.kingdomsatwar.wanderer"), own.fire ?? wanderer.location);
  return undefined;
});

/** Ist er da, wo eine Sage spielt? */
export function arrive(player) {
  for (const legend of legends.of(player)) {
    if (legend.found || flat(player.location, legend) > FOUND) continue;
    legend.found = true;
    legends.touch(player);
    if (guides.get(player.id) === legend.site) guides.delete(player.id);
    tell(player, "§6", t("message.kingdomsatwar.legend.true", t(`legend.kingdomsatwar.${legend.site}.title`), t(`place.kingdomsatwar.${legend.site}`)));
    sound(player.dimension, "random.levelup", player.location, { volume: 0.6, pitch: 0.8 });
    emit("saga_true", { player, site: legend.site });
  }
}

// ------------------------------------------------------------------------------------------- der Pfeil zum Ort (wer die Karte nicht bei sich trägt)
const guides = new Map();
export const guide = (player, site) => (site ? guides.set(player.id, site) : guides.delete(player.id));
every(10, () => {
  if (!guides.size) return;
  for (const player of everyoneIn("minecraft:overworld")) {
    const site = guides.get(player.id);
    if (!site || playing(player) || /_(map|chart)$/.test(mainhand(player)?.typeId)) continue;      // eine Karte in der Hand zeigt selbst, wohin
    const legend = legends.of(player).find(l => l.site === site);
    if (!legend || legend.found) {
      guides.delete(player.id);
      continue;
    }
    const yaw = player.getRotation().y, to = Math.atan2(player.location.x - legend.x, legend.z - player.location.z) * 180 / Math.PI;
    const turn = ((to - yaw) % 360 + 360) % 360, arrow = DIAL.target[Math.round(turn / 45) % 8];
    actionbar(player, arrow, " §6", t(`place.kingdomsatwar.${site}`), "§7 · ", `${steps(player.location, legend) || "< 50"} m`);
  }
}, "Sagenpfeil");
every(40, () => everyone().forEach(guard("Sagen", player => legends.of(player).some(legend => !legend.found) && player.dimension.id === "minecraft:overworld" && arrive(player))), "Sagen");
world.afterEvents.playerLeave.subscribe(({ playerId }) => (guides.delete(playerId), checked.delete(playerId)));

menuEntry({
  order: 62, text: t("kaw.saga.menu"), icon: "textures/kaw/item/chronicle", show: player => legends.of(player).length > 0,
  run: player => list(player, {
    title: t("kaw.saga.menu"), body: t("kaw.saga.body", legends.of(player).length, SITES.length),
    entries: legends.of(player).map(legend => ({
      text: t(`place.kingdomsatwar.${legend.site}`),
      info: legend.found ? join("§2", t("kaw.saga.found")) : join("§8", t(`direction.kingdomsatwar.${WINDS[wind(player.location, legend)]}`), `, ${steps(player.location, legend)} m`, guides.get(player.id) === legend.site ? join(" · ", t("kaw.saga.guiding")) : ""),
      run: () => {
        if (!legend.found) guide(player, guides.get(player.id) === legend.site ? undefined : legend.site);
        tell(player, "§6§o", t(`legend.kingdomsatwar.${legend.site}.title`));
        tell(player, "§7", t(`legend.kingdomsatwar.${legend.site}`, t(`direction.kingdomsatwar.${WINDS[wind(player.location, legend)]}`), steps(player.location, legend)));
      },
    })),
  }),
});
