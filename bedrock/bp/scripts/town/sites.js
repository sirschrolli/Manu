// Baustellen: Wo darf gebaut werden, was kostet es, wie wird eine Baustelle eingerichtet, vorgezogen, aufgegeben und fertig?
import { BlockVolume } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { give, pay, price } from "../core/coins.js";
import { particle, sound } from "../core/fx.js";
import { nameOf as itemName } from "../core/icons.js";
import { join, t, tell } from "../core/text.js";
import { changed } from "../core/walk.js";
import { settle } from "./beds.js";
import { bounds, designs, inside, meet, plan, planOf, put, spot, stands } from "./plans.js";
import { addReputation, discount, discounted } from "./reputation.js";
import { A, P, awake, contains, count, dimensionOf, greatSite, key, managedAt, now, person, radius, rulersOnline, save, standing, tier, towns } from "./state.js";
import { chests, countItem, hasStorage, stock } from "./storage.js";
import { BUILDINGS, GAIN, MATERIALS, materialName } from "./types.js";
import { workOf } from "./work.js";

export const MAX_SITES = 3;
const FAST_FROM = 1500;

// ------------------------------------------------------------------------------------------------ Namen und Preise
export const buildingName = type => t(`building.kingdomsatwar.${type}`);
/** Name eines Baus oder einer Baustelle: Burgbausteine heißen nach ihrem Entwurf, eigene Pläne nach sich selbst. */
export const nameOf = b => (b.plan ? planOf(b)?.name ?? "?" : b.type === "castle" ? t(`building.kingdomsatwar.castle.design.${b.d}`) : buildingName(b.type));
export const siteName = site => (site.kind === "build" ? nameOf(site) : t(`gui.kingdomsatwar.town.kind.${site.kind}`, nameOf(site)));

export function buildPrice(town, b, player) {
  if (town.crowned && town.owner === player.id) return 0;
  return discounted(b.plan ? planOf(b)?.price ?? 0 : BUILDINGS[b.type].price, discount(player));
}
/** „Kosten: 4 Silber“ über einem Entwurf. */
export const costLine = cost => (cost ? t("item.kingdomsatwar.blueprint.price", price(cost)) : t("kaw.town.build.free"));
/** Baustoffe: [Holz, Stein, Metall]; ein Lagerhaus kostet nichts. */
export const costs = b => (BUILDINGS[b.type]?.free ? [0, 0, 0] : planOf(b)?.cost ?? [0, 0, 0]);

// ------------------------------------------------------------------------------------------------ Der Burgplan: Bausteine rasten im Raster um das Banner ein
const PITCH = 24, TOWER = d => d === 0 || d === 1;
const front = (dx, dz) => (Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? 1 : 3) : dz > 0 ? 2 : 0);   // Vierteldrehung, mit der die Tür dorthin zeigt

function inward(i, j, fallback) {
  if (!i && !j) return fallback;
  if (Math.abs(i) > Math.abs(j)) return i > 0 ? 3 : 1;
  if (Math.abs(j) > Math.abs(i)) return j > 0 ? 0 : 2;
  return j > 0 ? 2 : 0;
}
export function snap(town, d, at, viewer) {
  const [ax, , az] = town.banner, dx = at[0] - ax, dz = at[2] - az;
  const other = [...town.buildings, ...town.sites].find(b => b.type === "castle"), y = other ? other.at[1] : at[1];
  if (TOWER(d)) {
    const i = Math.round(dx / PITCH), j = Math.round(dz / PITCH), x = ax + i * PITCH, z = az + j * PITCH;
    return { at: [x, y, z], r: inward(i, j, front(viewer.x - x, viewer.z - z)) };
  }
  const ix = Math.floor(dx / PITCH), jx = Math.round(dz / PITCH), iz = Math.round(dx / PITCH), jz = Math.floor(dz / PITCH);
  const alongX = (dx - (ix * PITCH + 12)) ** 2 + (dz - jx * PITCH) ** 2, alongZ = (dx - iz * PITCH) ** 2 + (dz - (jz * PITCH + 12)) ** 2;
  if (alongX <= alongZ) {
    const z = az + jx * PITCH;
    return { at: [ax + ix * PITCH + 12, y, z], r: inward(0, jx, viewer.z < z + 0.5 ? 0 : 2) };
  }
  const x = ax + iz * PITCH;
  return { at: [x, y, az + jz * PITCH + 12], r: inward(iz, 0, viewer.x < x + 0.5 ? 3 : 1) };
}

// ------------------------------------------------------------------------------------------------ Gelände
const TREE = /(_log|_wood|_leaves|_leaves_flowered|_sapling|_stem|_hyphae|mangrove_roots|bee_nest|mushroom_block)$/;
const PLANT = /(grass|fern|flower|bush|vine|tulip|dandelion|poppy|orchid|allium|bluet|daisy|cornflower|lily|peony|lilac|snow_layer|deadbush|leaf_litter|petals|carpet|mushroom|reeds|pumpkin|melon_block|bamboo|cactus|wheat|torch)/;
export const isTree = id => TREE.test(id);
export const isGrowth = id => TREE.test(id) || PLANT.test(id) && !id.endsWith("grass_block") && !id.endsWith("mycelium");
export const isWater = id => id === "minecraft:water" || id === "minecraft:flowing_water";
/** Steht in diesem Block Wasser (auch um Tang und Seegras)? */
export const isWet = block => !!block && (isWater(block.typeId) || block.isWaterlogged || /kelp|seagrass|bubble_column/.test(block.typeId));

/** Der Boden einer Säule: { y: erste freie Lage darüber, water: steht mehr als eine Lage Wasser darüber? } – Bäume und Pflanzen zählen nicht.
 *  undefined: nicht geladen. */
export function groundAt(dimension, x, z) {
  try {
    let block = dimension.getTopmostBlock({ x, z });
    for (let i = 0; i < 40 && block; i++) {
      const id = block.typeId;
      if (id !== "minecraft:air" && !isWater(id) && !isGrowth(id)) break;
      block = block.below(1);
    }
    // (Die Suche von oben sieht durch Wasser hindurch bis auf den Grund: nachsehen, was darüber steht. Eine Pfütze stört nicht, wie in Java.)
    return block && { y: block.y + 1, water: isWet(block.above(1)) && isWet(block.above(2)) };
  } catch {
    // nicht geladen (am Rand des Geladenen gibt es den Block, aber er antwortet nicht)
    return undefined;
  }
}

/** Darf hier gebaut werden? „placed“ oder der Grund, warum nicht (Schlüssel wie in Java). `quick`: nur an wenigen Stellen messen (für die Vorschau). */
export function check(town, b, dimension, { quick = false } = {}) {
  if (!b.plan && tier(town) < BUILDINGS[b.type].tier) return "tier";
  if (town.sites.length >= MAX_SITES) return "limit";
  if (dimension.id !== dimensionOf(town).id) return "outside";
  const box = bounds(b), castle = b.type === "castle", dim = dimension.id, corners = [[box.x0, box.z0], [box.x1, box.z1], [box.x0, box.z1], [box.x1, box.z0]];
  if (castle) {
    if (!contains(town, dim, P(b.at))) return "outside";
  } else if (!corners.every(([x, z]) => contains(town, dim, { x, z }))) {
    if (!b.plan || Math.max(box.x1 - box.x0, box.z1 - box.z0) <= radius(town) * 1.4 || !touches(box, town.banner, radius(town))) return "outside";
    if (towns().some(other => other !== town && other.dim === town.dim && touches(box, other.banner, radius(other)))) return "foreign";
  }
  for (const other of [...town.buildings, ...town.sites]) if (meet(box, bounds(other), castle && other.type === "castle" ? 0 : 1)) return "overlap";
  if (town.up && inside(box, P(town.banner), 1)) return "overlap";
  if (chests(town).some(c => inside(box, c.at) || c.other && inside(box, c.other))) return "storage";
  const p = planOf(b);
  if (!p) return "unknown";
  let min = Infinity, max = -Infinity, wet = 0, n = 0;
  const columns = p.sample ?? p.foot, stride = quick ? Math.max(1, Math.floor(columns.length / 20)) : Math.max(1, Math.floor(columns.length / 400));
  for (let i = 0; i < columns.length; i += stride) {
    const at = spot(b, [columns[i][0], 0, columns[i][1]]), ground = groundAt(dimension, at.x, at.z);
    if (!ground) continue;
    n++;
    if (ground.water) wet++;
    min = Math.min(min, ground.y);
    max = Math.max(max, ground.y);
  }
  if (n && wet > n / 6) return "water";
  const slack = 5 + Math.max(box.x1 - box.x0 + 1, box.z1 - box.z0 + 1) / 12;
  if (n && (max - min > slack || b.at[1] - min > slack || max - b.at[1] > slack + 1)) return "uneven";
  return "placed";
}
function touches(box, center, r) {
  const dx = center[0] - Math.max(box.x0, Math.min(center[0], box.x1)), dz = center[2] - Math.max(box.z0, Math.min(center[2], box.z1));
  return dx * dx + dz * dz <= r * r;
}

// ------------------------------------------------------------------------------------------------ Einrichten
export const place = key => t(`message.kingdomsatwar.town.place.${key}`);

/** Ein Spieler setzt einen Bauplan: prüft, bezahlt, richtet die Baustelle ein und sagt, was sie braucht. Gibt „placed“ oder den Grund zurück. */
export function placeSite(player, b) {
  const dimension = player.dimension, town = managedAt(player.id, dimension.id, P(b.at));
  if (!town) return "no_town";
  if (b.type === "castle") Object.assign(b, snap(town, b.d, b.at, player.location));
  const result = check(town, b, dimension);
  if (result !== "placed") return result;
  const cost = buildPrice(town, b, player);
  if (!pay(player, cost, "building")) return "not_enough";
  startSite(town, b).paid = cost;
  sound(dimension, "WOOD_PLACE", P(b.at), { pitch: 0.8 });
  const builder = count(town, "builder") > 0;
  tell(player, builder ? "§a" : "§6", t(`message.kingdomsatwar.town.${builder ? "project_started" : "project_no_builder"}`, nameOf(b)));
  tellCosts(player, town, b);
  return "placed";
}

/** Was der Bau an Baustoffen braucht und was davon schon im Lager liegt (Fehlendes rot). */
export function tellCosts(player, town, b) {
  const need = costs(b), have = stock(town);
  if (!need.some(Boolean) && !b.plan) return;
  const parts = need.map((n, m) => join(have[m] >= n ? "§7" : "§c", t("message.kingdomsatwar.town.material", n, materialName(m), have[m]), "§7"));
  tell(player, "§7", t(`message.kingdomsatwar.town.${hasStorage(town) ? "materials" : "materials_no_storage"}`, ...parts));
  // kostbare Blöcke eines eigenen Plans: jeder für sich, denn sie müssen genau so im Lager liegen
  const dear = new Map();
  for (const [id, n] of (b.plan && planOf(b).precious) || []) dear.set(id, (dear.get(id) ?? 0) + n);
  for (const [id, n] of [...dear].slice(0, 8)) tell(player, countItem(town, id) >= n ? "§7" : "§c", t("message.kingdomsatwar.town.precious", n, itemName(id), countItem(town, id)));
}

export function startSite(town, b, kind = "build") {
  const site = { type: b.type, at: b.at, r: b.r, d: b.d, plan: b.plan, kind, n: 0, begun: false, since: now() };
  if (kind === "build" && b.plan && (greatSite(site) || planOf(b).n >= FAST_FROM)) site.fast = true;      // ein großer eigener Plan gleich abschnittsweise
  town.sites.push(site);
  save();
  return site;
}

/** Hat schon jemand Hand angelegt? (`n` zählt auch, was von vornherein richtig dastand; Baustellen aus einer früheren Fassung kennen nur `n`.) */
export const begun = site => site.begun ?? (site.n > 0 || site.part > 0);

/** Vorziehen: Die Baumeister machen immer erst eine Baustelle fertig, dann die nächste. */
export function prefer(town, site) {
  const i = town.sites.indexOf(site);
  if (i <= 0) return false;
  town.sites.splice(i, 1);
  town.sites.unshift(site);
  save();
  return true;
}

// ------------------------------------------------------------------------------------------------ Fertig, aufgegeben, abgerissen
const SCAFFOLD = "kingdomsatwar:builder_scaffold";
/** Räumt alle Gerüste rund um einen Bau (oder einen Abschnitt davon) weg. */
export function clearScaffolds(town, b, box = bounds(b)) {
  const dimension = dimensionOf(town), STEP = 32;                         // (mehr als 32768 Blöcke auf einmal fasst das Spiel nicht an)
  for (let y = box.y0 - 2; y <= box.y1 + 6; y += 16) {
    for (let x = box.x0 - 6; x <= box.x1 + 6; x += STEP) {
      for (let z = box.z0 - 6; z <= box.z1 + 6; z += STEP) {
        try {
          dimension.fillBlocks(new BlockVolume({ x, y, z }, { x: Math.min(x + STEP - 1, box.x1 + 6), y: Math.min(y + 15, box.y1 + 6), z: Math.min(z + STEP - 1, box.z1 + 6) }), "minecraft:air",
            { blockFilter: { includeTypes: [SCAFFOLD] }, ignoreChunkBoundErrors: true });
        } catch {
          // nicht geladen
        }
      }
    }
  }
}

export function celebrate(dimension, at) {
  const x = Math.floor(at.x) + 0.5, z = Math.floor(at.z) + 0.5;
  sound(dimension, "BELL_BLOCK", at);
  particle(dimension, "happy_villager", { x, y: at.y + 1.5, z }, { count: 24, spread: { x: 1.2, y: 1, z: 1.2 } });
  particle(dimension, "firework", { x, y: at.y + 2.5, z }, { count: 30, spread: { x: 0.6, y: 0.8, z: 0.6 }, speed: 0.08 });
}

/** Letzte Handgriffe: Was beim Bauen verrutscht oder vergessen ist (wenige Blöcke), wird nachgesetzt. */
export function touchUp(town, b) {
  if (planOf(b).parts) return 0;                                          // auf einer Großbaustelle sieht der Baumeister in jedem Abschnitt selbst nach
  const p = planOf(b), dimension = dimensionOf(town), most = Math.max(8, Math.floor(p.n / 50));
  let fixed = 0;
  for (let i = 0; i < p.n && fixed < most; i++) {
    const piece = p.piece(i), at = spot(b, [p.x[i], p.y[i], p.z[i]]), block = dimension.getBlock(at);
    if (piece.air || !block || stands(block, piece, b.r)) continue;
    if (put(dimension, at, piece, b.r)) fixed++;
    changed(dimension, at);
  }
  return fixed;
}

/** `box` und `foot`: der Kasten und die Grundfläche des letzten Abschnitts (Großbaustelle), sonst alles. */
export function completeSite(town, site, box = undefined, foot = undefined) {
  const i = town.sites.indexOf(site);
  if (i < 0) return;
  town.sites.splice(i, 1);
  standing.delete(key(site.at));
  const dimension = dimensionOf(town), name = nameOf(site), rulers = rulersOnline(town);
  clearScaffolds(town, site, box);
  const door = spot(site, planOf(site).door ?? [0, 0, 0]);
  if (site.kind === "build") {
    touchUp(town, site);
    town.buildings.push({ type: site.type, at: site.at, r: site.r, d: site.d, plan: site.plan, print: planOf(site).print });
    settle(town);
    celebrate(dimension, door);
    for (const player of rulers) tell(player, "§a", t("message.kingdomsatwar.town.project_done", name, town.name));
    const owner = rulers.find(p => p.id === town.owner);
    if (owner) addReputation(owner, GAIN.building);
    emit("town_building", { town: town.id, player: owner, id: site.type, level: tier(town), name: site.type, at: site.at });
  } else {
    settle(town);
    sound(dimension, "block.bell.hit", door, { volume: 0.8, pitch: site.kind === "repair" ? 1 : 0.7 });
    for (const player of rulers) tell(player, "§a", t(`message.kingdomsatwar.town.${site.kind === "repair" ? "repaired" : "torn_down"}`, name, town.name));
    if (site.kind !== "repair") tidy(town, site, foot, box);
  }
  save();
}

const HOLLOW = ["minecraft:air", "minecraft:water", "minecraft:flowing_water", "minecraft:lava", "minecraft:flowing_lava", SCAFFOLD];
/**
 * Nach dem Abriss: Schacht und Keller werden zugeschüttet (sonst fällt noch jemand hinein), und über das Fundament wächst wieder Gras – oder es liegt Sand
 * darauf wie ringsum in der Wüste. `foot` und `box`: Grundfläche und Kasten, um die es geht (ein Abschnitt einer Großbaustelle).
 */
export function tidy(town, b, foot = [...planOf(b).foot, ...planOf(b).yard], box = bounds(b)) {
  const p = planOf(b), dimension = dimensionOf(town), top = b.at[1] - 1, STEP = 32, door = spot(b, p.door ?? [0, 0, 0]);
  const turf = [0, 1, 2].map(d => dimension.getBlock({ ...door, y: door.y - d })?.typeId).find(id => /:(red_)?sand$/.test(id ?? "")) ?? "minecraft:grass_block";
  const fill = (y0, y1, type) => {
    for (let x = box.x0; x <= box.x1; x += STEP) {
      for (let z = box.z0; z <= box.z1; z += STEP) {
        try {
          dimension.fillBlocks(new BlockVolume({ x, y: y0, z }, { x: Math.min(x + STEP - 1, box.x1), y: y1, z: Math.min(z + STEP - 1, box.z1) }), type, { blockFilter: { includeTypes: HOLLOW }, ignoreChunkBoundErrors: true });
        } catch {
          // nicht geladen
        }
      }
    }
  };
  for (let y = box.y0; y < top; y += STEP) fill(y, Math.min(y + STEP, top) - 1, "minecraft:dirt");
  if (box.y0 <= top) fill(top, top, turf);
  for (const [x, z] of foot) {
    const block = dimension.getBlock(spot(b, [x, -1, z]));
    if (block && ["minecraft:dirt", "minecraft:coarse_dirt", "minecraft:grass_path", p.base.type.id].includes(block.typeId) && block.above(1)?.isAir) block.setType(turf);
  }
}

/** Gibt eine Baustelle auf. Ist noch nichts gebaut, kommt das ganze Geld zurück, sonst die Hälfte – und der Baumeister räumt den Rest weg. */
export function cancelSite(player, town, site) {
  const i = town.sites.indexOf(site);
  if (i < 0) return undefined;
  town.sites.splice(i, 1);
  clearScaffolds(town, site, greatSite(site) ? workOf(town, site).place : undefined);
  save();
  if (site.kind !== "build") {
    if (site.kind === "demolish") {
      town.buildings.push({ type: site.type, at: site.at, r: site.r, d: site.d, plan: site.plan, print: site.print });
      settle(town);
    }
    return "cancelled";
  }
  // (höchstens, was er gekostet hat: Dem gekrönten Herrn baut man umsonst, und sein Mitregent bekäme sonst Münzen dafür, die nie jemand bezahlt hat)
  const price = Math.min(site.paid ?? Infinity, buildPrice(town, site, player)), started = begun(site);
  give(player, started ? Math.floor(price / 2) : price, "refund");
  if (!started) return "cancelled";
  const rest = startSite(town, site, "clear");
  if (greatSite(site)) rest.part = rest.from = site.part ?? 0;            // der letzte Abschnitt zuerst
  return "clearing";
}

export { designs, plan, person, awake, A, MATERIALS };
