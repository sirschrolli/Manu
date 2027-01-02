// Leuchtfeuer auf unseren Blöcken. In Java zählen vierzehn Blöcke der Mod zu den Sockeln und zwölf ihrer Barren und Edelsteine zum Preis; das Leuchtfeuer
// von Bedrock kennt nur seine eigenen. Liegt einer unserer Blöcke im Sockel oder hält man eines unserer Stücke in der Hand, öffnet sich darum dieses
// Fenster, und die Kraft kommt von hier: Stufen, Reichweite und Dauer wie im Spiel, mit Lichtsäule, wo das Spiel selbst keine zeichnet.
import { BlockTypes, BlockVolume, world } from "@minecraft/server";
import { list } from "../core/menu.js";
import { book } from "../core/store.js";
import { actionbar, join, t } from "../core/text.js";
import { every, guard, soon } from "../core/time.js";
import { pillar } from "../magic/fx.js";
import { creative, inflict, snd } from "./lib.js";

const own = names => names.split(" ").map(name => `kingdomsatwar:${name}`), games = names => names.split(" ").map(name => `minecraft:${name}`);
/** Merkmal `beacon_base_blocks` und `beacon_payment_items` der Java-Mod. */
const OUR_BASE = own("moonsilver_block nightsteel_block abyssite_block sky_iron_block mithril_block sea_silver_block chaos_iron_block chronit_block fire_opal_block phasit_block echo_crystal_block steel_block gemstone_block draconium_block");
const OUR_PRICE = new Set(own("steel_ingot moonsilver_ingot nightsteel_ingot abyssite_ingot sky_iron_ingot mithril_ingot sea_silver_ingot chaos_iron_ingot chronit fire_opal phasit echo_crystal"));
/** Alle Sockelblöcke, die es in diesem Spiel gibt (eine unbekannte Kennung ließe die Suche scheitern). */
let base;
const allBase = () => (base ??= [...OUR_BASE, ...games("iron_block gold_block diamond_block emerald_block netherite_block")].filter(id => BlockTypes.get(id)));
const ourBase = () => allBase().filter(id => OUR_BASE.includes(id));
const PRICE = new Set([...OUR_PRICE, ...games("iron_ingot gold_ingot diamond emerald netherite_ingot")]);
/** Kraft -> [Stufe des Sockels, Text, Bild] (Text und Bild vom Spiel) */
const POWERS = {
  speed: [1, "potion.moveSpeed", "speed_effect"], haste: [1, "potion.digSpeed", "haste_effect"], resistance: [2, "potion.resistance", "resistance_effect"],
  jump_boost: [2, "potion.jump", "jump_boost_effect"], strength: [3, "potion.damageBoost", "strength_effect"],
};
const REGENERATION = "regeneration", PERIOD = 80;
/** „Welt|x,y,z“ -> [Kraft, zweite Kraft: „“, „regeneration“ oder dieselbe noch einmal (Stufe II)] */
const beacons = book("kaw:beacons", () => ({}));
const keyOf = ({ dimension, location: { x, y, z } }) => `${dimension.id}|${x},${y},${z}`;
const layer = ({ location: { x, y, z } }, n) => new BlockVolume({ x: x - n, y: y - n, z: z - n }, { x: x + n, y: y - n, z: z + n });

const has = (beacon, n, filter) => {
  try {
    return beacon.dimension.containsBlock(layer(beacon, n), filter, false);
  } catch {
    return undefined;          // zum Teil nicht geladen
  }
};
/** Wie hoch der Sockel ist (0 bis 4). */
function tiers(beacon) {
  let n = 0;
  while (n < 4 && has(beacon, n + 1, { excludeTypes: allBase() }) === false) n++;
  return n;
}
/** Liegt einer unserer Blöcke darin? Dann hält das Spiel das Leuchtfeuer für tot. */
const mixed = (beacon, levels) => [1, 2, 3, 4].slice(0, levels).some(n => has(beacon, n, { includeTypes: ourBase() }));
/** Glas, Laub und Wasser lassen das Licht durch. */
function open(beacon) {
  const top = beacon.dimension.getTopmostBlock({ x: beacon.x, z: beacon.z });
  for (let y = beacon.y + 1; top && y <= top.y; y++) {
    const block = beacon.above(y - beacon.y);
    if (block && !block.isAir && !block.isLiquid && !/glass|leaves|bedrock|_slab|_stairs|_fence|_wall|_pane|bars|chain|torch|rod|carpet/.test(block.typeId)) return false;
  }
  return true;
}

world.beforeEvents.playerInteractWithBlock.subscribe(guard("Leuchtfeuer", event => {
  const { player, block, itemStack: stack } = event;
  if (block.typeId !== "minecraft:beacon" || player.isSneaking && stack) return;
  if (!OUR_PRICE.has(stack?.typeId) && !mixed(block, tiers(block))) return;
  event.cancel = true;
  if (event.isFirstEvent) soon(() => player.isValid && block.isValid && openBeacon(player, block), "Leuchtfeuer");
}));

/** Der Platz, von dem bezahlt wird: erst die Hand, dann das Gepäck. */
function purse(player) {
  const bag = player.getComponent("minecraft:inventory").container, slots = [player.selectedSlotIndex, ...Array(bag.size).keys()];
  return slots.map(i => bag.getSlot(i)).find(slot => slot.hasItem() && PRICE.has(slot.typeId));
}
async function openBeacon(player, beacon) {
  const levels = tiers(beacon), title = t("container.beacon"), slot = purse(player), pays = slot || creative(player);
  if (!levels) return void actionbar(player, "§7", t("kaw.ausruestung.beacon.none"));
  if (!open(beacon)) return void actionbar(player, "§7", t("kaw.ausruestung.beacon.covered"));
  const now = beacons.data[keyOf(beacon)], choices = Object.entries(POWERS).filter(([, [level]]) => level <= levels);
  const button = (id, suffix = "") => ({ text: join(t(POWERS[id]?.[1] ?? "potion.regeneration"), suffix), icon: `textures/ui/${POWERS[id]?.[2] ?? "regeneration_effect"}`, run: () => id });
  const power = await list(player, {
    title, body: join(t("kaw.ausruestung.beacon.tiers", levels, 10 * levels + 10), "\n", pays ? t("kaw.ausruestung.beacon.price") : join("§c", t("kaw.ausruestung.beacon.poor"), "§r")),
    entries: [{ header: t("tile.beacon.primary") }, ...choices.map(([id]) => (pays ? button(id, now?.[0] === id ? " <" : "") : { text: t(POWERS[id][1]) }))],
  });
  if (!power || !player.isValid) return undefined;
  const second = levels < 4 ? "" : await list(player, { title, entries: [{ header: t("tile.beacon.secondary") }, button(REGENERATION), { ...button(power, " II"), run: () => power }] });
  if (second === undefined || !player.isValid || !beacon.isValid || beacon.typeId !== "minecraft:beacon") return undefined;
  const from = purse(player);
  if (!creative(player)) {
    if (!from) return undefined;
    from.amount > 1 ? from.amount-- : from.setItem();
  }
  beacons.data[keyOf(beacon)] = [power, second];
  beacons.touch();
  snd(beacon.dimension, "BEACON_POWER_SELECT", beacon.center(), 1, 1);
  shine(beacon);
  return true;
}

/** Gibt allen in Reichweite, was dieses Leuchtfeuer gibt. Gibt zurück, wie viele es waren. */
export function shine(beacon) {
  const [power, second] = beacons.data[keyOf(beacon)] ?? [], levels = tiers(beacon), { dimension, location: { x, y, z } } = beacon;
  if (!power || levels < POWERS[power][0] || !open(beacon)) return 0;
  const reach = 10 * levels + 10, ticks = (9 + 2 * levels) * 20, double = levels === 4 && second === power ? 1 : 0;
  const near = dimension.getPlayers().filter(({ location: p }) => Math.abs(p.x - x - 0.5) <= reach + 0.5 && Math.abs(p.z - z - 0.5) <= reach + 0.5 && p.y >= y - reach);
  for (const player of near) {
    inflict(player, power, ticks, double);
    if (levels === 4 && second === REGENERATION) inflict(player, REGENERATION, ticks);
  }
  if (mixed(beacon, levels)) {
    pillar(dimension, { x: x + 0.5, y: y + 1, z: z + 0.5 }, 0.2, 60, PERIOD + 6, 0xffffff);
    snd(dimension, "BEACON_AMBIENT", beacon.center(), 1, 1);
  }
  return near.length;
}
const turn = guard("Leuchtfeuer", key => {
  const [id, at] = key.split("|"), [x, y, z] = at.split(",").map(Number), dimension = world.getDimension(id);
  if ([-4, 4].some(d => !dimension.isChunkLoaded({ x: x + d, y, z: z + d }) || !dimension.isChunkLoaded({ x: x + d, y, z: z - d }))) return;
  const block = dimension.getBlock({ x, y, z });
  if (!block) return;
  if (block.typeId === "minecraft:beacon") return void shine(block);
  delete beacons.data[key];
  beacons.touch();
});
every(PERIOD, () => Object.keys(beacons.data).forEach(turn), "Leuchtfeuer");
