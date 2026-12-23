// Gesuchte Banden (Java: bounty/Bounties, Gangs, Gang): Auf jeder Steckbrieftafel hängen drei Steckbriefe, jede Woche neue und in jeder Gegend von 1024 Blöcken
// andere. Wer einen nimmt, bekommt ihn in die Hand – mit Richtung und Entfernung des Lagers. Fällt der Hauptmann, bleibt sein Siegelring; an einer Tafel
// abgegeben, bringt er das Kopfgeld. Wer ihn lebend fasst, liefert ihn im Kerker aus (jail.js).
//
//   offers(dimension, tafel)       die drei Steckbriefe: { key, first, epithet, face, x, z, reward, state (−1: noch zu haben) }
//   take(player, tafel, angebot)   nimmt einen: legt die Bande an und gibt den Steckbrief
//   robbed(dimension, tisch, …)    die Bande, die eine Karawane überfallen hat (Frage „robbed_caravan“), mit ihrer Beute
//
// Eine Bande (store.data.gangs[nummer]): { id, first, epithet, face, x, y, z, reward, loot, day, s: Zustand, captain, offer }
import { BiomeTypes, ItemStack, world } from "@minecraft/server";
import { answer, emit, on } from "../../core/bus.js";
import { give, hand, price as money } from "../../core/coins.js";
import { sound } from "../../core/fx.js";
import { loreLines } from "../../core/lore.js";
import { book } from "../../core/store.js";
import { actionbar, join, t, tell } from "../../core/text.js";
import { report } from "../../core/time.js";
import { placesNear } from "../../world/places.js";
import { Dice } from "../../world/random.js";
import { octant, rough } from "../compass.js";
import { allTowns, giveReputation } from "../links.js";

export const WAITING = 0, CAMPED = 1, BROKEN = 2, CLOSED = 3, CAPTURED = 4;
export const POSTER = "kingdomsatwar:wanted_poster", RING = "kingdomsatwar:captain_ring", OVER = "minecraft:overworld";
const OFFERS = 3, REGION = 1024, NEAREST = 350, FARTHEST = 1100, FACES = 3, FORGET = 56, KEY = "kaw:wanted";
const FIRST = "Ulf Jorg Hagen Bertram Konrad Lutz Wido Arno Gero Kunz Heinz Ebbo Rutger Volker Gunther Ortwin Diether Wolfram Siegbert Hartmut".split(" ");
/** Wo eine Bande lagert: offenes Land, kein Dschungel, kein Sumpf, kein Gipfel. */
const LAND = ["plains", "forest", "birch_forest", "taiga", "savanna", "sunflower_plains", "flower_forest", "meadow", "desert", "ice_plains", "cold_taiga", "cherry_grove", "extreme_hills"];

export const store = book("kaw:gangs", () => ({ next: 1, gangs: {}, taken: {}, camps: {} }));
export const save = () => store.touch();
export const today = () => Math.floor(world.getAbsoluteTime() / 24000);
export const gangOf = id => store.data.gangs[id];
export const gangs = () => Object.values(store.data.gangs);
/** „Ulf der Rote“ */
export const gangName = ({ first, epithet }) => t("bounty.kingdomsatwar.name", first, t(`bounty.kingdomsatwar.epithet.${epithet % 14}`));
/** Das Kopfgeld wächst mit der Entfernung des Lagers. */
export const reward = far => 18 + Math.floor(Math.max(0, far) / 40);
/** „etwa 340 Blöcke nordöstlich“ */
export const wayTo = (from, to) => t("bounty.kingdomsatwar.direction", rough(to.x - from.x, to.z - from.z), t(`bounty.kingdomsatwar.compass.${octant(to.x - from.x, to.z - from.z)}`));

const near = (a, b, far) => Math.hypot(a.x - b.x, a.z - b.z) < far;
/** Ein Lagerplatz zwischen `low` und `high` Blöcken von hier: an Land, fern von Siedlungen, Dörfern und den anderen Banden. */
function campsite(dimension, from, dice, low, high, others, way) {
  let last;
  for (let i = 0; i < 10; i++) {
    const a = way ? way.angle + (dice.next() - 0.5) * 0.5 : dice.next() * Math.PI * 2, far = low + dice.next() * (high - low), guess = { x: Math.round(from.x + Math.cos(a) * far), z: Math.round(from.z + Math.sin(a) * far) };
    let at;
    for (const biome of dice.order(LAND.flatMap((id, n) => [id, n < 5 ? 4 : 1])).slice(0, 4)) {
      if (!BiomeTypes.get(`minecraft:${biome}`)) continue;
      try {
        at = dimension.calculateClosestBiomeFromSeed({ x: guess.x, y: 64, z: guess.z }, `minecraft:${biome}`, { boundingSize: { x: 192, y: 128, z: 192 } });
      } catch (error) {
        report("Lagerplatz", error);
      }
      if (at) break;
    }
    if (!at) continue;
    last = { x: Math.round(at.x), z: Math.round(at.z) };
    if (others.some(o => near(o, last, 200)) || allTowns().some(town => near(town, last, 220)) || placesNear(dimension, { ...last, y: 64 }, 160).length) continue;
    return last;
  }
  return last;
}

/** Die drei Steckbriefe einer Tafel. Ihre Lager liegen fest, sobald jemand zum ersten Mal hinsieht. */
export function offers(dimension, board) {
  const rx = Math.floor(board.x / REGION), rz = Math.floor(board.z / REGION), week = Math.floor(today() / 7), origin = { x: (rx + 0.5) * REGION, z: (rz + 0.5) * REGION }, { camps, taken } = store.data, out = [];
  for (let i = 0; i < OFFERS; i++) {
    const key = `${rx}:${rz}:${week}:${i}`, dice = new Dice(0xb0fa, rx, rz, week, i), gang = taken[key] && gangOf(taken[key]);
    const first = dice.pick(FIRST), epithet = dice.int(14), face = dice.int(FACES);
    if (gang) {
      out.push({ key, first: gang.first, epithet: gang.epithet, face: gang.face, x: gang.x, z: gang.z, reward: gang.reward, state: gang.s });
      continue;
    }
    if (camps[key] === undefined) {
      camps[key] = campsite(dimension, origin, dice, NEAREST, FARTHEST, out) ?? null;
      for (const old in camps) if (Number(old.split(":")[2]) < week - 1) delete camps[old];
      save();
    }
    const camp = camps[key];
    if (camp) out.push({ key, first, epithet, face, ...camp, reward: reward(Math.hypot(camp.x - origin.x, camp.z - origin.z)), state: taken[key] ? CLOSED : -1 });
  }
  return out;
}
/** Legt eine Bande an. */
function found(gang) {
  const own = store.data, id = own.next++, day = today();
  for (const old of gangs()) if (old.s === CLOSED && old.day < day - FORGET) delete own.gangs[old.id];
  for (const key in own.taken) if (Number(key.split(":")[2]) < Math.floor(day / 7) - 8) delete own.taken[key];
  own.gangs[id] = { id, loot: 0, day, s: WAITING, ...gang };
  save();
  return own.gangs[id];
}
export function take(player, board, offer) {
  const now = offers(player.dimension, board).find(o => o.key === offer.key);
  if (!now || now.state >= 0) {
    actionbar(player, "§6", t("message.kingdomsatwar.bounty.taken"));
    return undefined;
  }
  const gang = found({ first: now.first, epithet: now.epithet, face: now.face, x: now.x, z: now.z, reward: now.reward, offer: now.key });
  store.data.taken[now.key] = gang.id;
  save();
  hand(player, poster(gang));
  sound(player.dimension, "item.book.page_turn", board, { volume: 1, pitch: 0.8 });
  tell(player, "§6", t("message.kingdomsatwar.bounty.took", gangName(gang), money(gang.reward), wayTo(board, gang)));
  emit("feat", { player, id: "kingdoms/wanted" });
  return gang;
}

// ------------------------------------------------------------------------------------------------ Steckbrief und Ring
const paper = (id, gang) => {
  const stack = new ItemStack(id);
  stack.setDynamicProperty(KEY, JSON.stringify({ gang: gang.id, first: gang.first, epithet: gang.epithet, face: gang.face, x: gang.x, z: gang.z, reward: gang.reward, loot: gang.loot }));
  return stack;
};
export const poster = gang => paper(POSTER, gang);
export const ring = gang => paper(RING, gang);
/** Was auf dem Papier (oder im Ring) steht; der Zustand kommt von der Bande selbst. */
export function wantedOn(stack) {
  const text = stack?.getDynamicProperty(KEY);
  if (typeof text !== "string") return undefined;
  const wanted = JSON.parse(text), gang = gangOf(wanted.gang);
  return { ...wanted, state: gang ? gang.s : wanted.done ? CLOSED : -1 };
}
loreLines("Steckbrief", 20, stack => {
  if (stack.typeId !== POSTER && stack.typeId !== RING) return [];
  const wanted = wantedOn(stack);
  if (!wanted) return stack.typeId === POSTER ? [join("§7", t("item.kingdomsatwar.wanted_poster.blank"))] : [];
  const lines = [join("§6", stack.typeId === POSTER ? t("item.kingdomsatwar.wanted_poster.name", gangName(wanted)) : t("item.kingdomsatwar.captain_ring.of", gangName(wanted))), join("§7", t("item.kingdomsatwar.wanted_poster.reward"), " ", money(wanted.reward))];
  if (wanted.loot > 0) lines.push(join("§7", t("item.kingdomsatwar.wanted_poster.loot"), " ", money(wanted.loot)));
  lines.push(stack.typeId === RING ? join("§8", t("item.kingdomsatwar.captain_ring.hint")) : wanted.state === CLOSED ? join("§a", t("item.kingdomsatwar.wanted_poster.done")) : join("§8", t("kaw.bounty.poster.hint")));
  return lines;
});

// ------------------------------------------------------------------------------------------------ Das Ende der Bande und das Kopfgeld
export function setState(gang, state) {
  if (!gang || gang.s === state || gang.s >= BROKEN && state === BROKEN || gang.s === CLOSED) return;
  gang.s = state;
  save();
}
/** Zahlt das Kopfgeld aus – bei einer überfallenen Karawane dazu ihre Beute zurück. */
export function pay(player, gang) {
  setState(gang, CLOSED);
  give(player, gang.reward + gang.loot, "bounty");
  giveReputation(player, gang.loot > 0 ? 6 : 4, "bounty");
  tell(player, "§a", gang.loot > 0 ? t("message.kingdomsatwar.bounty.reward_loot", gangName(gang), money(gang.reward), money(gang.loot)) : t("message.kingdomsatwar.bounty.reward", gangName(gang), money(gang.reward)));
  if (gang.loot > 0) emit("feat", { player, id: "kingdoms/avenged" });
  emit("feat", { player, id: "kingdoms/bounty" });
  sound(player.dimension, "block.chain.hit", player.location, { volume: 0.7, pitch: 1.5 });
}
/** Der Ring des Hauptmanns, an einer Tafel abgegeben. Gibt wahr zurück, wenn er angenommen wurde. */
export function turnIn(player, stack) {
  const gang = gangOf(wantedOn(stack)?.gang);
  if (!gang || gang.s === CLOSED) {
    actionbar(player, "§6", gang ? t("message.kingdomsatwar.bounty.paid", gangName(gang)) : t("message.kingdomsatwar.bounty.unknown"));
    return false;
  }
  pay(player, gang);
  return true;
}

/** Eine Karawane wurde überfallen: Die Bande lagert am Weg, ihr Steckbrief liegt beim Kartentisch. `target`: wohin sie wollte, `loot`: was sie dabeihatte (Bronze). */
export function robbed(dimension, table, target, loot) {
  const dx = target.x - table.x, dz = target.z - table.z, long = Math.max(1, Math.hypot(dx, dz)), dice = new Dice(0xca7a, table.x, table.z, today(), store.data.next), others = gangs().filter(g => g.s < BROKEN);
  const camp = campsite(dimension, table, dice, Math.min(360, long * 0.3), Math.min(1200, Math.max(420, long * 0.6)), others, { angle: Math.atan2(dz, dx) }) ?? { x: Math.round(table.x + dx / long * Math.min(600, long * 0.4)), z: Math.round(table.z + dz / long * Math.min(600, long * 0.4)) };
  return found({ first: dice.pick(FIRST), epithet: dice.int(14), face: dice.int(FACES), ...camp, reward: reward(Math.hypot(camp.x - table.x, camp.z - table.z)), loot: Math.max(0, Math.round(loot)) });
}
answer("robbed_caravan", ({ dimension, table, target, loot }) => poster(robbed(dimension, table, target, loot)));
// Der Kartentisch meldet den Überfall bei der Heimkehr (town/maptable.js): Dann liegt der Steckbrief der Bande auf dem Tisch, sobald jemand davorsteht
on("caravan_robbed", ({ dimension, at, x, z, lost }) => {
  const gang = robbed(dimension, at, { x, z }, lost);
  (store.data.mail ??= []).push({ gang: gang.id, d: dimension.id, x: at.x, y: at.y, z: at.z });
  save();
});
/** Legt wartende Steckbriefe auf die Kartentische, vor denen jemand steht. `players`: alle, die da sind. */
export function deliverPosters(players) {
  const { mail } = store.data;
  if (!mail?.length) return;
  const waits = mail.filter(({ gang: id, d, x, y, z }) => {
    const gang = gangOf(id);
    if (!gang || gang.s >= BROKEN) return false;
    if (!players.some(p => p.dimension.id === d && Math.hypot(p.location.x - x, p.location.y - y, p.location.z - z) < 12)) return true;
    const dimension = world.getDimension(d), spot = { x: x + 0.5, y: y + 1.15, z: z + 0.5 };
    dimension.spawnItem(poster(gang), spot).clearVelocity();
    sound(dimension, "item.book.page_turn", spot, { volume: 1, pitch: 0.8 });
    return false;
  });
  if (waits.length === mail.length) return;
  store.data.mail = waits;
  save();
}
/** Der nächste gesuchte Hauptmann ringsum, ob sein Steckbrief noch hängt oder ihn schon jemand jagt – davon erzählt der Söldner in der Schänke. */
answer("wanted", ({ from, radius }) => {
  const far = o => Math.hypot(o.x - from.x, o.z - from.z), [next] = [...offers(world.getDimension(OVER), from), ...gangs().map(gang => ({ ...gang, state: gang.s }))].filter(o => o.state < BROKEN && far(o) < radius).sort((a, b) => far(a) - far(b));
  return next && { name: gangName(next), reward: next.reward, x: next.x, z: next.z };
});
// Der Spürhund nimmt die Fährte auf (companions/beasts/bloodhound.js)
answer("trail", ({ player, poster: paper }) => {
  const stack = paper ?? player.getComponent("minecraft:equippable")?.getEquipment("Mainhand"), gang = gangOf(wantedOn(stack)?.gang);
  return gang && gang.s < BROKEN ? { x: gang.x, z: gang.z, name: gangName(gang), gang: gang.id } : undefined;
});
answer("trail_open", ({ gang: id }) => {
  const gang = gangOf(id);
  return gang && gang.s < BROKEN ? { x: gang.x, z: gang.z } : false;
});
