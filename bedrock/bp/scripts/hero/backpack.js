// Der Rucksack. In Java öffnet ein Rechtsklick sein Fach; hier kann ein Script kein Fenster mit Plätzen öffnen – aber das Spiel tut es, wenn man ein
// Wesen mit Fach antippt. Darum stellt „Benutzen“ den Rucksack vor den Spieler hin, einmal antippen öffnet ihn, und sobald das Fenster zugeht,
// ist er wieder verschwunden. Den Inhalt verwahrt pack_store.js.
//
//   openPack(player)       den vom Rücken (oder, wenn dort keiner hängt, den ersten im Gepäck)
//   Benutzen: hinstellen · Schleichen + Benutzen: auf den Rücken (worn.js)
import { CommandPermissionLevel, CustomCommandStatus, system, world } from "@minecraft/server";
import { alive } from "../core/combat.js";
import { command } from "../core/components.js";
import { sound } from "../core/fx.js";
import { menuEntry } from "../core/hub.js";
import { loreLines, relore } from "../core/lore.js";
import { actionbar, join, t } from "../core/text.js";
import { every, guard, later, report, soon } from "../core/time.js";
import { dist } from "../core/vec.js";
import { cloud } from "./light.js";
import { heroEntry } from "./menu_window.js";
import { bring, idOf, inside, isPack, KINDS, known, label, newest, OPEN, packId, store, used, usedOf } from "./pack_store.js";
import { replace, showPack, worn } from "./worn.js";
import { packAction } from "./worn_window.js";

/** So lange wartet der hingestellte Rucksack darauf, geöffnet zu werden (Ticks), und so weit darf sein Besitzer weggehen. */
const PATIENCE = 400, LEASH = 6;
/** Solange er offen ist, wird er so oft gesichert (Ticks). */
const SAFE = 40;
/** Was nicht hineinpasst: andere Rucksäcke, Shulkerkisten und Bündel. */
const BANNED = /backpack$|shulker_box$|bundle$/;
const ICON = "textures/kaw/item/backpack";

/** Kennung des Rucksacks -> { id, player, entity, back: hängt am Rücken, since, open, seen: Inhalt beim letzten Sichern, saved } */
const sessions = new Map();
export const sessionOf = player => [...sessions.values()].find(own => own.player.id === player.id);

const bagOf = player => player.getComponent("minecraft:inventory").container;
const slotOf = (player, test) => {
  const bag = bagOf(player);
  for (let slot = 0; slot < bag.size; slot++) if (test(bag.getItem(slot))) return slot;
  return undefined;
};

// ------------------------------------------------------------------------------------------------ Beschreibung am Gegenstand
const USED = "kaw:pack_used";
loreLines("rucksack", 10, stack => {
  const n = isPack(stack) ? stack.getDynamicProperty(USED) : undefined;
  if (!n) return [];
  const { size } = KINDS[stack.typeId];
  return [join(n >= size ? "§c" : "§7", t("item.kingdomsatwar.backpack.slots", n, size))];
});
/** Schreibt an den Rucksack, wie voll er ist – wo immer der Spieler ihn gerade hat. */
function mark(player, id) {
  if (!player.isValid) return;
  const write = stack => {
    stack.setDynamicProperty(USED, usedOf(id) || undefined);
    return relore(stack);
  };
  const slot = slotOf(player, stack => isPack(stack) && packId(stack) === id);
  if (slot !== undefined) {
    const stack = bagOf(player).getItem(slot);
    if ((stack.getDynamicProperty(USED) ?? 0) !== usedOf(id)) bagOf(player).setItem(slot, write(stack));
  } else if (worn(player)[0]?.own?.["kaw:pack"] === id) replace(player, 0, write);
}

// ------------------------------------------------------------------------------------------------ Hinstellen
/** Vor den Füßen des Spielers, wo Platz ist, sonst so nah wie möglich; auf dem Boden oder, wenn keiner da ist, in der Luft. */
function spotFor(player) {
  const { dimension, location: at } = player, yaw = (player.getRotation().y * Math.PI) / 180, way = { x: -Math.sin(yaw), y: 0, z: Math.cos(yaw) };
  let far = 1.6;
  for (const height of [0.4, 1.4]) {
    const hit = dimension.getBlockFromRay({ ...at, y: at.y + height }, way, { maxDistance: 2.2, includePassableBlocks: false });
    if (hit) far = Math.min(far, dist({ ...at, y: at.y + height }, { x: hit.block.x + hit.faceLocation.x, y: at.y + height, z: hit.block.z + hit.faceLocation.z }) - 0.45);
  }
  const spot = { x: at.x + way.x * Math.max(0.5, far), y: at.y, z: at.z + way.z * Math.max(0.5, far) };
  const ground = dimension.getBlockBelow({ ...spot, y: at.y + 0.6 }, { maxDistance: 3, includePassableBlocks: false });
  if (ground) spot.y = Math.max(ground.y + 1, at.y - 2);
  return spot;
}

/** Stellt den Rucksack vor den Spieler. `slot`: sein Platz im Gepäck; ohne ihn der vom Rücken. */
export function place(player, slot) {
  const back = slot === undefined;
  if (back && !worn(player)[0]) return void actionbar(player, "§7", t("message.kingdomsatwar.backpack.none"));
  const other = sessionOf(player);
  let id, typeId;
  if (back) {
    replace(player, 0, stack => {
      id = label(stack);
      ({ typeId } = stack);
      return stack;
    });
  }
  else {
    const stack = bagOf(player).getItem(slot);
    if (!isPack(stack)) return undefined;
    const fresh = !packId(stack);
    ({ typeId } = stack);
    id = label(stack);
    if (fresh) bagOf(player).setItem(slot, stack);
  }
  if (sessions.has(id) && sessions.get(id) !== other) return void actionbar(player, "§c", t("kaw.hero.backpack.busy"));
  if (other) finish(other);
  const { dimension } = player, at = spotFor(player);
  let entity;
  try {
    entity = bring(id, KINDS[typeId].entity, dimension, at);
  } catch (error) {
    report("Rucksack hinstellen", error);
    return void actionbar(player, "§c", t("kaw.hero.backpack.failed"));
  }
  const name = back ? worn(player)[0].name : bagOf(player).getItem(slot).nameTag;
  if (name) entity.nameTag = name;
  entity.setRotation({ x: 0, y: player.getRotation().y + 180 });
  const own = { id, player, entity, back, since: system.currentTick, open: false, saved: system.currentTick, seen: content(entity) };
  sessions.set(id, own);
  if (back) showPack(player, false);
  sound(dimension, "item.armor.equip_leather", at, { volume: 0.8, pitch: 0.9 + Math.random() * 0.2 });
  cloud(dimension, "poof", { ...at, y: at.y + 0.2 }, 4, { x: 0.3, y: 0.1, z: 0.3 }, 0.01);
  actionbar(player, "§e", t("kaw.hero.backpack.tap"));
  return own;
}

/** Den vom Rücken – oder, wenn dort keiner hängt, den ersten im Gepäck. */
export function openPack(player) {
  const slot = worn(player)[0] ? undefined : slotOf(player, isPack);
  return place(player, slot);
}

// ------------------------------------------------------------------------------------------------ Offen und wieder zu
/** Der Inhalt als kurzer Text: nur, um zu merken, ob sich etwas änderte. */
function content(entity) {
  const bag = inside(entity);
  let text = "";
  if (bag.emptySlotsCount < bag.size) for (let slot = 0; slot < bag.size; slot++) {
    const stack = bag.getItem(slot);
    if (stack) text += `${slot}:${stack.typeId}*${stack.amount};`;
  }
  return text;
}

/** Was nicht hineingehört, kommt zurück zum Spieler. */
function sortOut({ entity, player }) {
  const bag = inside(entity);
  let n = 0;
  if (bag.emptySlotsCount === bag.size) return n;
  for (let slot = 0; slot < bag.size; slot++) {
    const stack = bag.getItem(slot);
    if (!stack || !BANNED.test(stack.typeId)) continue;
    n++;
    const rest = player.isValid && alive(player) ? bag.transferItem(slot, bagOf(player)) : stack;
    if (rest) {
      entity.dimension.spawnItem(rest, player.isValid ? player.location : entity.location);
      bag.setItem(slot, undefined);
    }
  }
  if (n && player.isValid) actionbar(player, "§c", t("kaw.hero.backpack.banned"));
  return n;
}

/** Klappt ihn zu: sichern, wegräumen, anschreiben, wie voll er ist. Geht das Sichern nicht, bleibt das Wesen stehen, und wir versuchen es wieder. */
export function finish(own) {
  if (own.over) return;
  const { id, entity, player } = own;
  if (entity.isValid) {
    sortOut(own);
    if (!store(entity)) {
      own.closing = true;
      return;
    }
    own.over = true;
    cloud(entity.dimension, "poof", { ...entity.location, y: entity.location.y + 0.3 }, 4, { x: 0.3, y: 0.2, z: 0.3 }, 0.01);
    sound(entity.dimension, "item.armor.equip_leather", entity.location, { volume: 0.7, pitch: 1.2 });
    entity.remove();
  }
  sessions.delete(id);
  if (!player.isValid) return;
  mark(player, id);
  if (own.back) showPack(player, true);
}

world.beforeEvents.playerInteractWithEntity.subscribe(event => {
  if (!OPEN.includes(event.target.typeId)) return;
  const own = sessions.get(idOf(event.target)), { player } = event;
  if (own?.player.id === player.id) return;
  event.cancel = true;
  soon(() => player.isValid && actionbar(player, "§c", t("kaw.hero.backpack.not_yours")));
});
world.afterEvents.entityContainerOpened.subscribe(guard("Rucksack offen", ({ entity, openSource }) => {
  const own = entity.isValid && OPEN.includes(entity.typeId) && sessions.get(idOf(entity)), who = openSource.entity;
  if (!own) return;
  if (!who || who.id === own.player.id) return void (own.open = true);
  // doch ein Fremder? Dann klappt er zu, ehe jemand etwas nehmen kann
  finish(own);
  if (who.isValid) actionbar(who, "§c", t("kaw.hero.backpack.not_yours"));
}));
world.afterEvents.entityContainerClosed.subscribe(guard("Rucksack zu", ({ entity }) => {
  const own = entity.isValid && OPEN.includes(entity.typeId) && sessions.get(idOf(entity));
  if (own) finish(own);
}));

every(10, () => {
  if (!sessions.size) return;
  const now = system.currentTick;
  for (const own of [...sessions.values()]) {
    const { player, entity } = own;
    if (!entity.isValid) {
      // nicht mehr geladen: Die letzte Fassung gilt (höchstens zwei Sekunden alt), das Wesen selbst wird beim nächsten Laden eingesammelt
      sessions.delete(own.id);
      if (player.isValid && own.back) showPack(player, true);
      continue;
    }
    if (own.closing || !player.isValid || !alive(player) || player.dimension.id !== entity.dimension.id || dist(player.location, entity.location) > LEASH || !own.open && now - own.since > PATIENCE) {
      finish(own);
      continue;
    }
    sortOut(own);
    if (now - own.saved < SAFE) continue;
    own.saved = now;
    const seen = content(entity);
    if (seen !== own.seen && store(entity)) own.seen = seen;
  }
}, "Rucksack");
world.beforeEvents.playerLeave.subscribe(({ player }) => {
  const own = sessionOf(player);
  if (own) soon(() => finish(own), "Rucksack beim Gehen");
});
world.afterEvents.entityDie.subscribe(guard("Rucksack beim Tod", ({ deadEntity }) => {
  const own = deadEntity.typeId === "minecraft:player" && sessionOf(deadEntity);
  if (own) finish(own);
}));

// ------------------------------------------------------------------------------------------------ Vergessene einsammeln (nach einem Absturz)
/** Ein Rucksack, den niemand offen hat: Ist er die neueste Fassung, wird er gesichert, sonst ist er nur noch ein Schatten. */
function collect(entity) {
  if (!entity.isValid || !OPEN.includes(entity.typeId)) return;
  const id = idOf(entity);
  if (sessions.get(id)?.entity.id === entity.id) return;
  if (id && !sessions.has(id) && (known(id) ? newest(entity) : used(entity)) && !store(entity)) return;       // es ging nicht: beim nächsten Laden wieder
  entity.remove();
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
world.afterEvents.itemUse.subscribe(guard("Rucksack", ({ source: player, itemStack }) => {
  if (!isPack(itemStack) || player.isSneaking) return;
  const slot = player.selectedSlotIndex;
  soon(() => player.isValid && isPack(bagOf(player).getItem(slot)) && place(player, slot), "Rucksack hinstellen");
}));
const hasOne = player => !!worn(player)[0] || slotOf(player, isPack) !== undefined;
const words = join("§l", t("kaw.hero.backpack.open"));
heroEntry({ order: 40, text: words, info: player => join("§8", worn(player)[0] ? t("item.kingdomsatwar.backpack.slots", usedOf(worn(player)[0].own?.["kaw:pack"]), KINDS[worn(player)[0].id].size) : t("kaw.hero.backpack.in_bag")),
  icon: ICON, run: openPack, show: hasOne });
packAction(player => ({ text: join("§2§l", t("kaw.hero.backpack.open")), icon: ICON, run: () => place(player) }));
menuEntry({ order: 12, text: words, icon: ICON, run: openPack, show: hasOne });
command({ name: "kingdomsatwar:rucksack", description: "Rucksack öffnen / Open backpack", permissionLevel: CommandPermissionLevel.Any, cheatsRequired: false }, origin => {
  const player = origin.sourceEntity;
  if (player?.typeId !== "minecraft:player") return { status: CustomCommandStatus.Failure };
  soon(() => openPack(player), "Rucksack");
  return { status: CustomCommandStatus.Success };
});
