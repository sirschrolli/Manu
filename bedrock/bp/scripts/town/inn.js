// Die Herberge: Am Gästebuch mietet man für eine Nacht ein Zimmer – eines der Betten ringsum – und bekommt dessen Schlüssel. In einem Gästebett
// schläft nur, wer es gemietet hat. Wer darin die Nacht durchschläft, wacht ausgeruht auf: Einen Tag lang heilt er schneller (hero/rules/hardness.js)
// und bekommt ein Viertel mehr Erfahrung. Danach ist das Zimmer wieder frei, der Schlüssel bleibt beim Wirt. Die Reisenden: travelers.js.
import { BlockVolume, ItemStack, world } from "@minecraft/server";
import { emit, on } from "../core/bus.js";
import { hand, pay, price } from "../core/coins.js";
import { culprit } from "../core/combat.js";
import { block } from "../core/components.js";
import { give, level } from "../core/effects.js";
import { everyone } from "../core/everyone.js";
import { sound } from "../core/fx.js";
import { weatherNow } from "../core/sky.js";
import { playerBook } from "../core/store.js";
import { actionbar, t, tell } from "../core/text.js";
import { every, guard, soon } from "../core/time.js";
import { dist } from "../core/vec.js";
import { xpOf, xpOfBoss } from "../craft/gear.js";
import { bedAt } from "./people.js";
import { A, clock, key, now, P, same } from "./state.js";
import { DAY } from "./types.js";

export const REGISTER = "kingdomsatwar:inn_register";
const KEY = "kingdomsatwar:room_key", BED = "minecraft:bed";
/** So weit (und so hoch oder tief) vom Gästebuch stehen seine Betten. */
export const RANGE = 12, HEIGHT = 4;
/** Ein Zimmer kostet so viel Bronze; so lange ist man danach ausgeruht; so lange nach dem Morgen gilt es noch (damit das Aufwachen es noch sieht). */
export const PRICE = 6, RESTED = 24000;
const GRACE = 600;

/** Spieler -> { room: { d: Welt, at: [x, y, z] des Kopfteils, until, n } } */
const rooms = playerBook("kaw:inn", () => ({}));
/** Wer sonst noch ein Bett für sich hat: `claims.push((dimension, bett) => true)` – die Reisenden. */
export const claims = [];

const around = (dimension, at, type) => dimension.getBlocks(new BlockVolume({ x: at.x - RANGE, y: at.y - HEIGHT, z: at.z - RANGE }, { x: at.x + RANGE, y: at.y + HEIGHT, z: at.z + RANGE }), { includeTypes: [type] }, true).getBlockLocationIterator();
const head = (dimension, at) => {
  const found = dimension.getBlock(at);
  return found?.typeId === BED && found.permutation.getState("head_piece_bit") ? found : undefined;
};
/** Die Betten eines Gästebuchs ([x, y, z] des Kopfteils), von unten nach oben und von Nord nach Süd: So haben die Zimmer feste Nummern. */
export const beds = (dimension, register) => [...around(dimension, register, BED)].filter(at => head(dimension, at)).map(A).sort((a, b) => a[1] - b[1] || a[2] - b[2] || a[0] - b[0]);
/** Das Gästebuch, zu dem dieses Bett gehört – oder nichts: ein gewöhnliches Bett. */
export const registerFor = (dimension, bed) => [...around(dimension, bed, REGISTER)][0];

/** Das Zimmer dieses Spielers, solange es gilt. */
export function roomOf(player, dimension = player.dimension) {
  const { room } = rooms.of(player);
  return room && room.d === dimension.id && now() <= room.until + GRACE ? room : undefined;
}
/** Ist dieses Bett frei: liegt niemand darin, hat es kein Spieler gemietet und kein Reisender für sich? */
export function free(dimension, bed) {
  const found = head(dimension, P(bed));
  if (!found || found.permutation.getState("occupied_bit")) return false;
  if (everyone().some(p => p.isValid && same(roomOf(p, dimension)?.at ?? [NaN], bed))) return false;
  return !claims.some(taken => taken(dimension, bed));
}

/** Nur er sieht die grünen Funken über seinem Bett. */
function show(player, [x, y, z]) {
  for (let i = 0; i < 14; i++) player.spawnParticle("minecraft:villager_happy", { x: x + 0.1 + Math.random() * 0.8, y: y + 0.6 + Math.random() * 0.5, z: z + 0.1 + Math.random() * 0.8 });
}
/** Nimmt ihm alle Zimmerschlüssel ab; wahr, wenn er welche hatte. */
function takeKeys(player, fits = () => true) {
  const bag = player.getComponent("minecraft:inventory").container;
  let found = false;
  for (let i = 0; i < bag.size; i++) {
    const slot = bag.getSlot(i);
    if (!slot.hasItem() || slot.typeId !== KEY || !fits(slot)) continue;
    slot.setItem();
    found = true;
  }
  return found;
}
function keyFor(number, until) {
  const key = new ItemStack(KEY);
  key.setDynamicProperty("kaw:until", until);
  key.setLore([{ rawtext: [{ text: "§r§6" }, t("item.kingdomsatwar.room_key.number", number)] }, { rawtext: [{ text: "§r§7" }, t("item.kingdomsatwar.room_key.until")] }]);
  return key;
}

/** Aufs Gästebuch getippt: Wer hier schon ein Zimmer hat, dem zeigt es sein Bett; sonst mietet man eines. */
export function sign(player, register) {
  const { dimension } = player, at = register.location ?? register;
  sound(dimension, "item.book.page_turn", at, { volume: 0.8 });
  const all = beds(dimension, at), mine = roomOf(player), number = mine ? all.findIndex(bed => same(bed, mine.at)) : -1;
  if (number >= 0) {
    show(player, mine.at);
    return void tell(player, "§6", t("inn.kingdomsatwar.your_room", number + 1));
  }
  if (!all.length) return void tell(player, "§c", t("inn.kingdomsatwar.no_beds"));
  const bed = all.find(one => free(dimension, one));
  if (!bed) return void tell(player, "§c", t("inn.kingdomsatwar.full"));
  if (!pay(player, PRICE, "inn")) return void tell(player, "§c", t("inn.kingdomsatwar.price", price(PRICE)));
  const n = all.indexOf(bed) + 1, until = (Math.floor(now() / DAY.length) + 1) * DAY.length;
  rooms.of(player).room = { d: dimension.id, at: bed, until, n };
  rooms.now(player);
  takeKeys(player);
  hand(player, keyFor(n, until));
  show(player, bed);
  sound(dimension, "note.bell", at, { volume: 0.7, pitch: 1.6 });
  tell(player, "§a", t("inn.kingdomsatwar.rented", n, price(PRICE)));
}
/** Gästebücher, von denen wir wissen: „x,y,z“ -> Ort (travelers.js sucht abends die übrigen) */
export const registers = new Map();
block(REGISTER, {
  onPlayerInteract: ({ player, block: register }) => player && sign(player, register),
  onPlace: ({ block: register }) => register.dimension.id === "minecraft:overworld" && registers.set(key(A(register.location)), register.location),
});

// ------------------------------------------------------------------------------------------------ Schlafen und Aufwachen
/** Lässt Minecraft jetzt überhaupt jemanden schlafen? (Am Tag merkt sich ein Bett nur, wo man wieder aufwacht: Das darf jeder.) */
const bedtime = () => clock() >= 12000 || weatherNow() === "Thunder";
/** Warum er in diesem Bett nicht schlafen darf – oder nichts. */
export function refusal(player, at) {
  if (player.getGameMode() === "Creative" || !bedtime()) return undefined;
  const bed = bedAt(player.dimension, at)?.head;
  if (!bed || !registerFor(player.dimension, bed)) return undefined;
  const mine = roomOf(player);
  return mine && same(mine.at, A(bed)) ? undefined : t(`inn.kingdomsatwar.${mine ? "not_your_bed" : "guest_bed"}`);
}
world.beforeEvents.playerInteractWithBlock.subscribe(guard("Gästebett", event => {
  if (event.block.typeId !== BED || event.player.isSneaking) return;
  const text = refusal(event.player, event.block.location);
  if (!text) return;
  event.cancel = true;
  if (event.isFirstEvent) soon(() => event.player.isValid && actionbar(event.player, "§c", text));
}));

/** Die Nacht ist vorbei: ausgeruht, das Zimmer wieder frei, der Schlüssel beim Wirt. */
export function wake(player) {
  give(player, "well_rested", RESTED);
  delete rooms.of(player).room;
  rooms.now(player);
  takeKeys(player);
  tell(player, "§6", t("inn.kingdomsatwar.rested"));
  sound(player.dimension, "note.chime", player.location, { volume: 0.6, pitch: 1.4 });
  emit("feat", { player, id: "adventure/inn_rest" });
}
/** Wer gerade in seinem gemieteten Bett liegt. */
const asleep = new Map();
/** Sieht nach, wer schläft und wer aufgewacht ist. Wer vor dem Morgen aufsteht, ist nicht ausgeruht. */
export function watch(player, lying = player.isSleeping) {
  const mine = roomOf(player);
  if (lying) {
    if (mine && dist(player.location, { x: mine.at[0] + 0.5, y: mine.at[1] + 0.5, z: mine.at[2] + 0.5 }) < 2.5) asleep.set(player.id, mine.until);
    return;
  }
  const until = asleep.get(player.id);
  if (until === undefined) return;
  asleep.delete(player.id);
  if (mine && now() >= until - 20) wake(player);
}
let beat = 0;
every(10, () => {
  beat++;
  for (const player of everyone()) {
    if (!player.isValid) continue;
    watch(player);
    if (beat % 4) continue;
    // Ist die Nacht vorbei, gibt man den Schlüssel ab
    const { room } = rooms.of(player);
    if (room && now() > room.until + GRACE) {
      delete rooms.of(player).room;
      rooms.touch(player);
    } else if (room || beat % 40) continue;
    if (takeKeys(player, slot => now() > (slot.getDynamicProperty("kaw:until") ?? 0) + GRACE)) actionbar(player, "§7", t("inn.kingdomsatwar.key_returned"));
  }
}, "Herberge");

/** Ausgeruht: ein Viertel mehr Erfahrung von jedem, den man besiegt, aufgerundet – auch von Tieren (Java: Inn.onExperience). Das Mehr legen wir dazu. */
const MORE_XP = 1.25;
function restedXp(killer, xp, at, dimension) {
  if (xp > 0 && killer?.typeId === "minecraft:player" && killer.isValid && level(killer, "well_rested")) dimension.spawnXp(at, Math.ceil(xp * MORE_XP) - xp);
}
world.afterEvents.entityDie.subscribe(guard("Ausgeruht", ({ deadEntity, damageSource }) => {
  if (deadEntity.isValid) restedXp(culprit(damageSource), xpOf(deadEntity), deadEntity.location, deadEntity.dimension);
}));
// … und von Bossen: Deren Erfahrung legt ihr Gerüst hin (boss/core/reward.js), am Wesen selbst steht keine
on("boss_defeated", ({ id, killer, at, dimension }) => at && restedXp(culprit({ damagingEntity: killer }), xpOfBoss(id), { x: at.x, y: at.y + 1, z: at.z }, dimension));
