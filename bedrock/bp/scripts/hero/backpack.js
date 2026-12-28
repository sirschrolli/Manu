// Der Rucksack. In Java öffnet ein Rechtsklick sein Fach; hier kann ein Script kein Fenster mit Plätzen öffnen – aber das Spiel tut es, wenn man ein
// Wesen mit Fach antippt. Zwei Wege führen dorthin:
//   In der Hand      Solange er ihn hält, ist er schon da: unsichtbar, genau um die Augen seines Besitzers. Sein Fadenkreuz liegt also immer auf ihm, und ein einziger Klick öffnet ihn, wie in
//                    Java. Schaut er auf eine Truhe, eine Tür oder jemanden oder duckt er sich, macht er Platz: Dann gilt der Klick denen.
//   Auf dem Rücken   Die Kachel im Menü stellt ihn vor den Spieler hin, einmal antippen öffnet ihn, und sobald das Fenster zugeht, ist er wieder verschwunden. Genauso geht es, wenn der Klick
//                    mit ihm in der Hand doch einmal ins Leere ging (im Laufen hinkt das Wesen über einen Realm hinterher).
// Den Inhalt verwahrt pack_store.js; was am Boden und am Amboss mit ihm geschieht, steht in pack_guard.js.
//
//   openPack(player)       den vom Rücken (oder, wenn dort keiner hängt, den ersten im Gepäck)
//   Benutzen: öffnen · Schleichen + Benutzen: auf den Rücken (worn.js)
import { CommandPermissionLevel, CustomCommandStatus, system, world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { alive } from "../core/combat.js";
import { command } from "../core/components.js";
import { everyone } from "../core/everyone.js";
import { sound } from "../core/fx.js";
import { handy } from "../core/handy.js";
import { menuEntry } from "../core/hub.js";
import { lagOf } from "../core/lag.js";
import { loreLines, relore } from "../core/lore.js";
import { list, windowOpen } from "../core/menu.js";
import { onUse, stillHeld } from "../core/press.js";
import { groundY, lookedAt, struck } from "../core/ray.js";
import { mountBelow } from "../core/riding.js";
import { actionbar, join, lines, t } from "../core/text.js";
import { every, guard, later, report, soon } from "../core/time.js";
import { dist } from "../core/vec.js";
import { footing } from "../world/ground.js";
import { cloud } from "./light.js";
import { heroEntry } from "./menu_window.js";
import { bring, current, forgetPack, ID, idOf, INSIDE, inside, isPack, KINDS, label, listOf, OPEN, owe, owed, packId, stampOf, store, stray, used, USED, usedOf, VERSION } from "./pack_store.js";
import { equip, replace, showPack, worn } from "./worn.js";
import { packAction } from "./worn_window.js";

/** So lange wartet der hingestellte Rucksack darauf, geöffnet zu werden (Ticks), und so weit darf sein Besitzer weggehen. */
const PATIENCE = 400, LEASH = 6;
/** Was nicht hineinpasst: andere Rucksäcke, Shulkerkisten und Bündel. */
const BANNED = /backpack$|shulker_box$|bundle$/;
const ICON = "textures/kaw/item/backpack";

/** Kennung des Rucksacks -> { id, player, entity, back: hängt am Rücken, near: liegt unsichtbar bereit, solange er ihn in der Hand hält (`slot`: dort), since, open, seen: Inhalt beim letzten Sichern,
 *  touched: im Gepäck bewegte sich etwas } */
const sessions = new Map();
export const sessionOf = player => [...sessions.values()].find(own => own.player.id === player.id);

export const bagOf = player => player.getComponent("minecraft:inventory").container;
export const slotOf = (player, test) => {
  const bag = bagOf(player);
  for (let slot = 0; slot < bag.size; slot++) if (test(bag.getItem(slot))) return slot;
  return undefined;
};

// ------------------------------------------------------------------------------------------------ Was am Gegenstand steht
loreLines("rucksack", 10, stack => {
  const n = isPack(stack) ? usedOf(stack) : 0;
  if (!n) return [];
  const { size } = KINDS[stack.typeId], list = JSON.parse(stack.getDynamicProperty(INSIDE) ?? "[]");
  // darunter wie in Java, was obenauf liegt: die ersten fünf Stapel, und wie viele es noch sind
  return [
    join(n >= size ? "§c" : "§7", t("item.kingdomsatwar.backpack.slots", n, size)),
    ...list.map(([name, count]) => join("§7", ...(name[0] === "=" ? ["§o", name.slice(1), "§r§7"] : [t(name)]), ` ×${count}`)),
    ...(list.length && n > list.length ? [join("§7§o", t("kaw.hero.backpack.more", n - list.length))] : []),
  ];
});
/** Schreibt Fassung, Füllstand und was obenauf liegt an einen Rucksack. */
export function inscribe(stack, v, n, list) {
  stack.setDynamicProperty(VERSION, v);
  stack.setDynamicProperty(USED, n || undefined);
  stack.setDynamicProperty(INSIDE, list?.length ? JSON.stringify(list) : undefined);
  return relore(stack);
}
/** … wo immer dieser Spieler ihn gerade hat; `false`: Er hat ihn nicht. */
export function stampAt(player, id, v, n, list) {
  if (!player.isValid) return false;
  const slot = slotOf(player, stack => isPack(stack) && packId(stack) === id);
  if (slot !== undefined) bagOf(player).setItem(slot, inscribe(bagOf(player).getItem(slot), v, n, list));
  else if (worn(player)[0]?.own?.[ID] === id) replace(player, 0, stack => inscribe(stack, v, n, list));
  else return false;
  owe(id);
  return true;
}
/** Ist er nirgends zu finden (am Zeiger, gerade weggeworfen), merkt es sich die Welt, bis er wieder auftaucht (pack_guard.js). */
function stamp({ id, player, entity }) {
  const v = current(id), n = used(entity), list = listOf(entity);
  if (!stampAt(player, id, v, n, list)) owe(id, v, n, list);
}
/** Trägt nach, was die Welt sich gemerkt hat. */
export function repay(player) {
  const bag = bagOf(player), ids = [worn(player)[0]?.own?.[ID]];
  for (let slot = 0; slot < bag.size; slot++) if (isPack(bag.getItem(slot))) ids.push(packId(bag.getItem(slot)));
  for (const id of ids) if (id && owed(id)) stampAt(player, id, owed(id).v, owed(id).n, owed(id).list);
}

// ------------------------------------------------------------------------------------------------ Hinstellen
/** Vor den Füßen des Spielers, wo Platz ist, sonst so nah wie möglich; auf dem Boden oder, wenn keiner da ist, in der Luft. */
function spotFor(player) {
  const { dimension, location: at } = player, yaw = (player.getRotation().y * Math.PI) / 180, way = { x: -Math.sin(yaw), y: 0, z: Math.cos(yaw) };
  let far = 1.6;
  for (const height of [0.4, 1.4]) {
    const hit = struck(dimension, { ...at, y: at.y + height }, way, 2.2);
    if (hit) far = Math.min(far, hit.far - 0.45);
  }
  const spot = { x: at.x + way.x * Math.max(0.5, far), y: at.y, z: at.z + way.z * Math.max(0.5, far) };
  const ground = footing(dimension, { ...spot, y: at.y + 0.6 }, 3);
  // (die wirkliche Oberkante: Auf einer Stufe oder einem Trampelpfad schwebte er sonst)
  if (ground && !ground.isLiquid) spot.y = Math.max(groundY(dimension, { ...spot, y: at.y }, 0.6, 4) ?? ground.y + 1, at.y - 2);
  return spot;
}

/** Sichtbar und hörbar: Da steht er. */
function appear(own, at) {
  const { player, entity } = own, { dimension } = entity;
  entity.setRotation({ x: 0, y: player.getRotation().y + 180 });
  sound(dimension, "item.armor.equip_leather", at, { volume: 0.8, pitch: 0.9 + Math.random() * 0.2 });
  cloud(dimension, "poof", { ...at, y: at.y + 0.2 }, 4, { x: 0.3, y: 0.1, z: 0.3 }, 0.01);
  actionbar(player, "§e", t("kaw.hero.backpack.tap"));
  return own;
}
/** Der in der Hand lag schon bereit, aber der Klick traf ihn nicht: Jetzt steht er vor ihm. */
function stand(own) {
  const at = spotFor(own.player);
  own.near = false;
  own.since = system.currentTick;
  own.entity.triggerEvent("kaw:stand");
  own.entity.teleport(at);
  return appear(own, at);
}
/** Stellt den Rucksack vor den Spieler. `slot`: sein Platz im Gepäck; ohne ihn der vom Rücken. */
export function place(player, slot) {
  const other = sessionOf(player);
  if (other?.near && other.slot === slot && holding(other)) return stand(other);
  const own = call(player, slot);
  return own && appear(own, own.entity.location);
}

/** Holt ihn als Wesen herbei. `near`: unsichtbar an die Augen seines Besitzers statt vor seine Füße. */
function call(player, slot, near = false) {
  const back = slot === undefined;
  if (back && !worn(player)[0]) return void actionbar(player, "§7", t("message.kingdomsatwar.backpack.none"));
  const other = sessionOf(player);
  if (other) finish(other);
  let stack = back ? undefined : bagOf(player).getItem(slot);
  if (!back && !isPack(stack)) return undefined;
  if (back) replace(player, 0, piece => (label(stack = piece), piece));
  else {
    const had = packId(stack);
    if (label(stack) !== had) bagOf(player).setItem(slot, stack);
  }
  const own = { id: packId(stack), player, back, near, slot, since: system.currentTick, open: false };
  if (sessions.has(own.id)) return void (near || actionbar(player, "§c", t("kaw.hero.backpack.busy")));
  const { dimension } = player, at = near ? atEyes(player) : spotFor(player);
  try {
    own.entity = bring(own.id, stampOf(stack), KINDS[stack.typeId].entity, dimension, at);
  } catch (error) {
    report("Rucksack hinstellen", error);
    return void (near || actionbar(player, "§c", t("kaw.hero.backpack.failed")));
  }
  own.entity.triggerEvent(near ? "kaw:near" : "kaw:stand");
  sessions.set(own.id, own);
  own.seen = content(own.entity);
  if (stack.nameTag) own.entity.nameTag = stack.nameTag;
  if (back) showPack(player, false);
  return own;
}

// ------------------------------------------------------------------------------------------------ In der Hand: schon da, ehe er klickt
/** So lange (Ticks) hält er ihn, ehe das Fach bereitliegt: Wer nur durch die Leiste blättert, holt nichts herbei. */
const SETTLED = 6;
/** So weit (Blöcke) reicht die Hand; so hoch über ihm wartet er, solange der Klick anderen gilt; so hoch ist er selbst um die Augen herum. */
const REACH = 5, ASIDE = 2.6, HALF = 0.4;
/** Auf die klickt niemand. */
const LOOSE = /:(item|xp_orb|arrow|thrown_trident|\w+_arrow)$/;
/** Spieler -> { slot, since }: welchen Platz er seit wann in der Hand hält */
const holds = new Map();
/** Um die Augen seines Besitzers. Läuft er, eilt es ihm voraus: Bis sein Gerät davon weiß, ist er schon weiter. */
function atEyes(player) {
  const { x, y, z } = player.getHeadLocation(), way = player.getVelocity(), ticks = Math.min(lagOf(player) + 3, 2.4 / Math.max(0.01, Math.hypot(way.x, way.z)));
  return { x: x + way.x * ticks, y: y - HALF, z: z + way.z * ticks };
}
/** Hält er ihn noch in der Hand? */
const holding = ({ player, slot, id }) => {
  if (player.selectedSlotIndex !== slot) return false;
  const stack = bagOf(player).getItem(slot);
  return isPack(stack) && packId(stack) === id;
};
/** Gilt sein Klick gerade etwas anderem: dem Rücken (geduckt), einer Truhe, einer Tür, einem Wesen? */
function elsewhere(player, entity) {
  if (player.isSneaking || player.isGliding || mountBelow(player)) return true;
  if (player.getEntitiesFromViewDirection({ maxDistance: REACH }).some(({ entity: seen }) => seen.id !== entity?.id && seen.id !== player.id && !LOOSE.test(seen.typeId))) return true;
  const block = lookedAt(player, REACH, { passable: true })?.block;
  return !!block && handy(player, block);
}
let offers = true;
/** Nur für Proben: Liegt er in der Hand schon bereit? (Die meisten zählen nach, was dasteht.) */
export const atHand = on => void (offers = on);
every(4, () => {
  if (!offers) return;
  const now = system.currentTick;
  for (const player of everyone()) {
    if (!player.isValid || !alive(player)) continue;
    const hand = player.getComponent("minecraft:equippable")?.getEquipmentSlot("Mainhand"), slot = player.selectedSlotIndex;
    if (!hand?.hasItem() || !(hand.typeId in KINDS)) {
      holds.delete(player.id);
      continue;
    }
    const own = holds.get(player.id);
    if (own?.slot !== slot) holds.set(player.id, { slot, since: now });
    // (kommt er gerade nicht heraus oder hat ihn ein anderer offen, erst nach einer Weile wieder)
    else if (now - own.since >= SETTLED && !sessionOf(player) && !windowOpen(player) && !elsewhere(player) && !call(player, slot, true)) own.since = now + 60;
  }
}, "Rucksack in der Hand");
every(1, () => {
  if (!sessions.size) return;
  for (const own of sessions.values()) {
    const { player, entity } = own;
    if (!own.near || own.open || own.closing || !player.isValid || !entity.isValid || player.dimension.id !== entity.dimension.id) continue;
    if (system.currentTick % 2 === 0) own.aside = elsewhere(player, entity);
    const at = atEyes(player);
    if (own.aside) at.y += ASIDE;
    if (!own.at || dist(own.at, at) > 0.04) entity.teleport((own.at = at));
  }
}, "Rucksack in der Hand");
world.afterEvents.playerLeave.subscribe(({ playerId }) => holds.delete(playerId));

/** Den vom Rücken – oder, wenn dort keiner hängt, den ersten im Gepäck. */
export function openPack(player) {
  const slot = worn(player)[0] ? undefined : slotOf(player, isPack);
  return place(player, slot);
}

// ------------------------------------------------------------------------------------------------ Offen und wieder zu
/** Der Inhalt als kurzer Text: Daran sehen wir, ob sich etwas änderte. (Tauscht jemand zwei gleiche Stücke, meldet es sein Gepäck, siehe unten.) */
function content(entity) {
  const bag = inside(entity);
  let text = "";
  if (bag.emptySlotsCount < bag.size) for (let slot = 0; slot < bag.size; slot++) {
    const stack = bag.getItem(slot);
    if (stack) text += `${slot}:${stack.typeId}*${stack.amount};`;
  }
  return text;
}

/** Was nicht hineingehört, kommt zurück zum Spieler (ist sein Gepäck voll, vor seine Füße). */
function sortOut({ entity, player }) {
  const bag = inside(entity);
  let n = 0;
  if (bag.emptySlotsCount === bag.size) return n;
  for (let slot = 0; slot < bag.size; slot++) {
    const stack = bag.getItem(slot);
    if (!stack || !BANNED.test(stack.typeId) && stack.lockMode === "none") continue;
    n++;
    if (player.isValid && alive(player) && bagOf(player).emptySlotsCount > 0) bag.transferItem(slot, bagOf(player));
    if (!bag.getItem(slot)) continue;
    bag.setItem(slot, undefined);
    entity.dimension.spawnItem(stack, player.isValid ? player.location : entity.location);
  }
  if (n && player.isValid) actionbar(player, "§c", t("kaw.hero.backpack.banned"));
  return n;
}

/** Sichert, wenn sich etwas geändert hat, und trägt die neue Nummer am Gegenstand nach. `false`: Es ging gerade nicht. */
function save(own) {
  const seen = content(own.entity);
  if (!own.touched && seen === own.seen) return true;
  if (!store(own.entity)) return false;
  own.seen = seen;
  own.touched = false;
  stamp(own);
  return true;
}

/** Klappt ihn zu: sichern, wegräumen. Geht das Sichern nicht, bleibt er stehen, und wir versuchen es gleich noch einmal. */
export function finish(own) {
  if (own.over) return;
  const { id, entity, player } = own;
  if (entity.isValid && alive(entity)) {
    sortOut(own);
    if (!save(own)) {
      own.closing = true;
      return;
    }
    if (!own.near) {
      cloud(entity.dimension, "poof", { ...entity.location, y: entity.location.y + 0.3 }, 4, { x: 0.3, y: 0.2, z: 0.3 }, 0.01);
      sound(entity.dimension, "item.armor.equip_leather", entity.location, { volume: 0.7, pitch: 1.2 });
    }
    entity.remove();
  }
  own.over = true;
  sessions.delete(id);
  if (player.isValid && own.back) showPack(player, true);
}

world.beforeEvents.playerInteractWithEntity.subscribe(guard("Rucksack", event => {
  if (!OPEN.includes(event.target.typeId)) return;
  const own = sessions.get(idOf(event.target)), { player } = event;
  if (own?.player.id === player.id) {
    // geduckt gilt der Klick dem Rücken (worn.js), auch wenn das Wesen noch im Weg war
    if (!own.near || !player.isSneaking) return;
    event.cancel = true;
    return void soon(() => {
      finish(own);
      if (player.isValid && isPack(bagOf(player).getItem(own.slot))) equip(player, own.slot);
    }, "Rucksack auf den Rücken");
  }
  event.cancel = true;
  soon(() => player.isValid && actionbar(player, "§c", t("kaw.hero.backpack.not_yours")));
}));
const sessionAt = entity => (entity.isValid && OPEN.includes(entity.typeId) ? sessions.get(idOf(entity)) : undefined);
world.afterEvents.entityContainerOpened.subscribe(guard("Rucksack offen", ({ entity, openSource }) => {
  const own = sessionAt(entity), who = openSource.entity;
  if (!own) return;
  if (!who || who.id === own.player.id) {
    own.open = own.touched = true;
    if (own.near) sound(entity.dimension, "item.armor.equip_leather", entity.location, { volume: 0.8, pitch: 0.9 + Math.random() * 0.2 });
    return;
  }
  // doch ein Fremder? Dann klappt er zu, ehe jemand etwas nehmen kann
  finish(own);
  if (who.isValid) actionbar(who, "§c", t("kaw.hero.backpack.not_yours"));
}));
/** Sein Fenster ging zu. */
export function shut(own) {
  if (!own.near) return void finish(own);
  // in der Hand liegt er weiter bereit: sichern, und der nächste Klick öffnet ihn wieder
  const { entity } = own;
  own.open = false;
  own.since = system.currentTick;
  sound(entity.dimension, "item.armor.equip_leather", entity.location, { volume: 0.7, pitch: 1.2 });
  sortOut(own);
  if (!save(own)) own.closing = true;
}
world.afterEvents.entityContainerClosed.subscribe(guard("Rucksack zu", ({ entity }) => {
  const own = sessionAt(entity);
  if (own) shut(own);
}));
// Was hinein- oder herausgeht, geht durch sein Gepäck: im selben Augenblick sichern, damit beides zusammenpasst, wann immer das Spiel stirbt
world.afterEvents.playerInventoryItemChange.subscribe(guard("Rucksack und Gepäck", ({ player, itemStack }) => {
  if (!sessions.size) return;
  const own = sessionOf(player);
  if (!own?.open || isPack(itemStack) && packId(itemStack) === own.id) return;
  own.touched = true;
}));

let turn = 0;
every(2, () => {
  if (!sessions.size) return;
  turn++;
  const now = system.currentTick;
  for (const own of [...sessions.values()]) {
    const { player, entity } = own;
    if (!entity.isValid) {
      // nicht mehr geladen oder fortgenommen: Die letzte Fassung gilt
      own.over = true;
      sessions.delete(own.id);
      if (player.isValid && own.back) showPack(player, true);
      continue;
    }
    const idle = !own.open && (own.near ? !holding(own) : now - own.since > PATIENCE);
    if (own.closing || !player.isValid || !alive(player) || player.dimension.id !== entity.dimension.id || dist(player.location, entity.location) > LEASH || idle) {
      finish(own);
      continue;
    }
    if (own.near && !own.open) continue;
    if (turn % 4 === 0) sortOut(own);
    if (own.touched || turn % 2 === 0) save(own);
  }
}, "Rucksack");
world.beforeEvents.playerLeave.subscribe(({ player }) => {
  const own = sessionOf(player);
  if (own) soon(() => finish(own), "Rucksack beim Gehen");
});
world.afterEvents.entityDie.subscribe(guard("Rucksack beim Tod", ({ deadEntity }) => {
  if (deadEntity.typeId === "minecraft:player") {
    const own = sessionOf(deadEntity);
    if (own) finish(own);
    return;
  }
  if (!OPEN.includes(deadEntity.typeId)) return;
  // jemand räumte mit /kill auf: Das Spiel wirft den Inhalt hin, also darf ihn der Rucksack nicht noch einmal enthalten
  const own = sessionAt(deadEntity), id = idOf(deadEntity);
  if (own) {
    own.over = true;
    sessions.delete(id);
    if (own.player.isValid && own.back) showPack(own.player, true);
  }
  if (own || current(id) !== undefined) forgetPack(id);
}));

// ------------------------------------------------------------------------------------------------ Vergessene einsammeln (nach einem Absturz)
function collect(entity) {
  if (!entity.isValid || !OPEN.includes(entity.typeId) || sessions.get(idOf(entity))?.entity.id === entity.id) return;
  if (stray(entity)) entity.remove();
}
world.afterEvents.entityLoad.subscribe(({ entity }) => {
  if (entity.isValid && OPEN.includes(entity.typeId)) soon(() => collect(entity), "Rucksack eingesammelt");
});
/** Nur für Proben: als wäre das Spiel abgestürzt – das Wesen steht noch da, aber niemand weiß mehr davon. */
export function abandon(player) {
  const own = sessionOf(player);
  sessions.delete(own?.id);
  return own?.entity;
}
/** Für alles, was vor den Scripts geladen war. */
export const gather = () => {
  for (const id of ["overworld", "nether", "the_end"]) for (const entity of world.getDimension(id).getEntities({ families: ["backpack"] })) collect(entity);
};
world.afterEvents.playerSpawn.subscribe(({ initialSpawn }) => initialSpawn && later(20, gather, "Rucksäcke suchen"));

// ------------------------------------------------------------------------------------------------ Benutzen, Fenster, Befehl
onUse(guard("Rucksack", ({ source: player, itemStack }) => {
  // (wer die Taste länger hält oder doppelt klickt, räumte ihn sonst mit dem zweiten Mal wieder fort – und wer ihn eben geöffnet hat, dem klappte er vor der Nase zu)
  if (!isPack(itemStack) || player.isSneaking || sessionOf(player)?.open || stillHeld(player)) return;
  // (kam der Klick hier an statt beim Fach, das schon bereitlag, dann stellt er ihn eben sichtbar hin)
  const slot = player.selectedSlotIndex;
  soon(() => player.isValid && isPack(bagOf(player).getItem(slot)) && place(player, slot), "Rucksack hinstellen");
}));
const hasOne = player => !!worn(player)[0] || slotOf(player, isPack) !== undefined;
const words = join("§l", t("kaw.hero.backpack.open"));
const tileText = player => {
  const piece = worn(player)[0];
  return piece ? lines(t("item.kingdomsatwar:backpack"), `§7${piece.own?.[USED] ?? 0}/${KINDS[piece.id].size}`) : t("item.kingdomsatwar:backpack");
};
heroEntry({ order: 40, text: words, icon: ICON, run: openPack, show: hasOne, tile: tileText, info: player => {
  const piece = worn(player)[0];
  return join("§8", piece ? t("item.kingdomsatwar.backpack.slots", piece.own?.[USED] ?? 0, KINDS[piece.id].size) : t("kaw.hero.backpack.in_bag"));
} });
packAction(player => ({ text: join("§2§l", t("kaw.hero.backpack.open")), icon: ICON, run: () => place(player) }));
/** Wer noch keinen hat, liest hier, wie man einen macht. */
const openHow = player => list(player, { title: t("item.kingdomsatwar:backpack"), entries: [],
  body: lines(t("kaw.hero.backpack.how"), "", join("§7", t("kaw.hero.backpack.how.wear"), "§r"), "", join("§7", t("kaw.hero.backpack.how.large", KINDS["kingdomsatwar:large_backpack"].size))) });
menuEntry({
  order: 12, text: words, icon: ICON, show: hasOne, faint: player => !ask("waiting", { player }, false), run: player => (hasOne(player) ? openPack(player) : openHow(player)),
  tile: tileText,
  pale: lines(join("§8", t("item.kingdomsatwar:backpack")), join("§8", t("kaw.hero.backpack.none"))),
});
command({ name: "kingdomsatwar:rucksack", description: "Rucksack öffnen / Open backpack", permissionLevel: CommandPermissionLevel.Any, cheatsRequired: false }, origin => {
  const player = origin.sourceEntity;
  if (player?.typeId !== "minecraft:player") return { status: CustomCommandStatus.Failure };
  soon(() => openPack(player), "Rucksack");
  return { status: CustomCommandStatus.Success };
});
