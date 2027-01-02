// Wer zu wem gehört. Jedes gezähmte Wesen – eigene, Drachen und die Tiere mit Vanilla-Kennung – trägt die Kennung seines Herrn in der
// Eigenschaft „kaw:owner“ (andere Themen fragen core/owner.js: `ownerId(wesen)`). Das Buch der Gefährten merkt sich, wo jedes zuletzt war: So findet der
// Herr es im Hauptmenü wieder und kann es rufen, auch wenn seine Gegend gerade nicht geladen ist.
import { world } from "@minecraft/server";
import { answer, ask, emit, on } from "../core/bus.js";
import { alive } from "../core/combat.js";
import { everyone } from "../core/everyone.js";
import { menuEntry, openHub } from "../core/hub.js";
import { creatureIcon } from "../core/icons.js";
import { list } from "../core/menu.js";
import { stillThere } from "../core/moved.js";
import { ownerId } from "../core/owner.js";
import { mountBelow } from "../core/riding.js";
import { book } from "../core/store.js";
import { actionbar, join, t, tell } from "../core/text.js";
import { every, guard, later, now, report, wait } from "../core/time.js";
import { flat } from "../core/vec.js";
import { particle } from "../core/fx.js";
import { ARENAS } from "../data/arenas.js";
import { footing } from "../world/ground.js";
import { breedKey } from "./breeds.js";

const OWNER = "kaw:owner", OWNER_NAME = "kaw:owner_name";
const companions = book("kaw:companions", () => ({}));                       // Herr -> { Wesen -> { t, n, d, at, m } }

export { ownerId };
/** Was am Wesen selbst steht (für die Antwort an andere – `ownerId` fragt am Ende auch hier nach). */
const written = entity => (entity?.isValid ? entity.getDynamicProperty(OWNER) : undefined);
export const ownerName = entity => entity.getDynamicProperty(OWNER_NAME) ?? "?";
export const owns = (player, entity) => ownerId(entity) === player.id;
export const isTame = entity => ownerId(entity) !== undefined;
/** Der Herr, wenn er im Spiel ist (gleich wo). */
export const ownerOf = entity => {
  const id = ownerId(entity);
  return id === undefined ? undefined : everyone().find(player => player.id === id);
};
/** Der Herr, wenn er da ist: lebt, in derselben Welt, kein Zuschauer. */
export const presentOwner = entity => {
  const owner = ownerOf(entity);
  return owner && alive(owner) && owner.dimension.id === entity.dimension.id && owner.getGameMode() !== "Spectator" ? owner : undefined;
};

/** Name eines Wesens: der auf seinem Namensschild oder der seiner Rasse oder Art. */
export const nameOf = entity => entity.nameTag || { translate: breedKey(entity) ?? entity.localizationKey };

// ------------------------------------------------------------------------------------------- Freund und Feind
answer("owner", ({ entity }) => written(entity));
/** Wem gehört das Wesen – auch Soldaten und Bürger, die andere Themen verwalten? Ein Spieler gehört sich selbst. */
const lordOf = entity => (entity.typeId === "minecraft:player" ? entity.id : ownerId(entity));

/** Gehört `target` zur Seite von `entity` (sein Herr, dessen Tiere, Soldaten und Gruppe)? */
export function isAlly(entity, target) {
  const owner = ownerId(entity);
  if (owner === undefined || !target?.isValid) return false;
  const lord = lordOf(target);
  if (lord === undefined) return false;
  if (lord === owner) return true;
  const player = ownerOf(entity), other = everyone().find(p => p.id === lord);
  return !!player && !!other && ask("friends", { player, other }, false);
}

const has = (entity, family) => entity.getComponent("minecraft:type_family")?.hasTypeFamily(family) ?? false;
export const isFamily = has;
/** Wesen, die Monster sind, aber niemandem etwas tun, solange man sie in Ruhe lässt (NeutralMob in Java). */
const NEUTRAL = new Set(["enderman", "zombie_pigman", "bee", "iron_golem", "llama", "trader_llama", "wolf", "polar_bear", "panda", "goat", "dolphin"].map(id => `minecraft:${id}`));
/** Ein Ungeheuer, das man ohne Reue bekämpft: Monster und Banditen, keine Creeper, nichts Neutrales, nichts Gezähmtes. */
export const isMonster = entity => entity.typeId !== "minecraft:player" && has(entity, "monster") && !NEUTRAL.has(entity.typeId) && !has(entity, "kaw_realm") && ownerId(entity) === undefined;
/** Ein Räuber, der sich ergeben hat, gefesselt mitläuft oder im Kerker sitzt (war/bounty/captive.js): Dem tut kein Gefährte mehr etwas – das Kopfgeld gibt es für den Lebenden. */
export const hasYielded = entity => entity.getDynamicProperty("kaw:captive") !== undefined;
export const isFoe = entity => isMonster(entity) && !has(entity, "creeper") && !hasYielded(entity);
/** Wen ein Begleiter für seinen Herrn angreift – wie ein Wolf: keine Creeper, keine Rüstungsständer, keine zahmen Tiere, keine Mitspieler, keinen, der sich ergab. */
export const mayFight = (entity, target) => target.typeId !== "minecraft:player" && target.typeId !== "minecraft:armor_stand" && !has(target, "creeper") && !has(target, "inanimate")
  && written(target) === undefined && !target.hasComponent("minecraft:is_tamed") && !hasYielded(target) && !isAlly(entity, target);

// ------------------------------------------------------------------------------------------- Das Buch
const place = ({ x, y, z }) => [Math.round(x), Math.round(y), Math.round(z)];

/** Hält fest, wo ein Gefährte ist und wie es ihm geht. `mode`: 0 folgt, 1 sitzt, 2 streift umher. */
export function note(entity, mode) {
  const owner = ownerId(entity);
  if (owner === undefined || !entity.isValid) return;
  const mine = (companions.data[owner] ??= {}), old = mine[entity.id];
  const next = { t: entity.typeId, n: entity.nameTag, d: entity.dimension.id, at: place(entity.location), m: mode ?? old?.m ?? 0 };
  if (old && old.n === next.n && old.d === next.d && old.m === next.m && flat({ x: old.at[0], z: old.at[2] }, { x: next.at[0], z: next.at[2] }) < 4) return;
  mine[entity.id] = next;
  companions.touch();
}
export function forget(owner, id) {
  if (owner === undefined || !companions.data[owner]?.[id]) return;
  delete companions.data[owner][id];
  companions.touch();
}
/** Alle Gefährten eines Spielers: [[Kennung, Eintrag]]. */
export const companionsOf = player => Object.entries(companions.data[player.id] ?? {});
answer("companions", ({ player }) => companionsOf(player).length);

/** Dieses Wesen gehört ab jetzt `player`. */
export function bond(entity, player, mode = 0) {
  entity.setDynamicProperty(OWNER, player.id);
  entity.setDynamicProperty(OWNER_NAME, player.name);
  note(entity, mode);
}

/** Herzen (gelungen) oder Rauch (nur gefressen). */
export function feelings(entity, good) {
  const { x, y, z } = entity.location, high = entity.getAABB().extent.y * 2;
  for (let i = 0; i < 6; i++) {
    particle(entity.dimension, good ? "minecraft:heart_particle" : "minecraft:basic_smoke_particle", { x: x + Math.random() - 0.5, y: y + high * (0.6 + Math.random() * 0.6), z: z + Math.random() - 0.5 });
  }
}

/** Nach dem Zähmen: eine Zeile im Chat, darüber der Hinweis, wie man es sitzen lässt. `hint`: Schlüssel eines eigenen Hinweises. */
export function welcome(player, entity, hint) {
  tell(player, "§a", t("message.kingdomsatwar.companion.tamed", nameOf(entity)));
  if (hint) tell(player, "§7", t(hint));
  actionbar(player, "§7", t("kaw.begleiter.hint"));
}

// Tiere, die das Spiel selbst zähmt (Wolf, Katze, Papagei, Pferd …) und unsere, deren Verhalten es ihm überlässt
on("tamed", ({ player, entity }) => {
  if (written(entity) === undefined) bond(entity, player);
});

// Wer durch Aufsitzen zahm wird (Pferd, Esel, Mammut …), den meldet das Spiel nicht immer: Dann gehört er dem, der gerade oben sitzt oder daneben steht
world.afterEvents.dataDrivenEntityTrigger.subscribe(({ entity, eventId }) => {
  if (eventId !== "minecraft:on_tame" || !entity.isValid) return;
  const rider = entity.getComponent("minecraft:rideable")?.getRiders().find(r => r.typeId === "minecraft:player");
  later(3, () => {
    if (!entity.isValid || written(entity) !== undefined) return;
    const player = ownerOf(entity) ?? (rider?.isValid ? rider : undefined) ?? entity.dimension.getPlayers({ location: entity.location, maxDistance: 6, closest: 1 })[0];
    if (player) emit("tamed", { player, entity, id: entity.typeId });
  }, "zahm geworden");
});

every(100, () => {
  for (const player of everyone()) {
    for (const [id] of companionsOf(player)) {
      const entity = world.getEntity(id);
      if (entity?.isValid) note(entity);
    }
  }
}, "Gefährten");

// Verschwindet einer mit seiner Gegend, gilt die Stelle, an der er wirklich war: Die Runde oben kommt nur alle fünf Sekunden und nur, solange sein Herr im
// Spiel ist – ein Drache ist in dieser Zeit hundert Blöcke weiter, ein streunender in einer Nacht am anderen Ende des Tals. Der nächste Ruf fände ihn nicht.
world.beforeEvents.entityRemove.subscribe(guard("Gefährte außer Sicht", ({ removedEntity: entity }) => {
  for (const mine of Object.values(companions.data)) {
    const entry = mine[entity.id];
    if (!entry) continue;
    Object.assign(entry, { d: entity.dimension.id, at: place(entity.location) });
    companions.touch();
    stillThere(entity.id, there => note(there));                              // (ging er nur in eine andere Welt, gilt, wo er dort steht)
  }
}));

// (was sein Herr dazu liest: farewell.js)
world.afterEvents.entityDie.subscribe(({ deadEntity }) => void (deadEntity.isValid && forget(ownerId(deadEntity), deadEntity.id)));

// ------------------------------------------------------------------------------------------- Rufen
const SOFT = /short_grass|tall_grass|fern|flower|tulip|dandelion|poppy|orchid|allium|bluet|daisy|carpet|snow_layer|sapling|torch|rail$|roots|bush|petals|leaf_litter/;
/** Hindurchgehen: Luft und niedrige Pflanzen. */
export const isOpen = block => !!block && (block.isAir || !block.isLiquid && SOFT.test(block.typeId));
/** Passt sein ganzer Leib (`half`: halbe Größe) hierher, ohne in einer Wand zu stecken? Laub ist keine. */
function fits(dimension, { x, y, z }, half) {
  for (let h = Math.floor(y + 0.5); h < y + 2 * half.y - 0.1; h++) for (let a = Math.floor(x - half.x + 0.1); a <= x + half.x - 0.1; a++) for (let b = Math.floor(z - half.z + 0.1); b <= z + half.z - 0.1; b++) {
    try {
      const block = dimension.getBlock({ x: a, y: h, z: b });
      if (block && !isOpen(block) && !block.isLiquid && !/leaves/.test(block.typeId)) return false;
    } catch {
      // über dem Dach der Welt oder nicht geladen: Dort ist keine Wand
    }
  }
  return true;
}
/** Ein freier Platz auf festem Boden, gut `distance` Blöcke neben `at` (sonst `at` selbst). `start`: in welcher Richtung zuerst nachgesehen wird (Bogenmaß, Osten ist null);
 *  `may(platz)`: Ist er auch sonst recht? */
export function besides(dimension, at, distance = 2, height = 2, start = Math.random() * Math.PI * 2, may = () => true) {
  for (let i = 0; i < 12; i++) {
    const a = start + (i % 2 ? -1 : 1) * Math.ceil(i / 2) * Math.PI / 6;
    for (let dy = 2; dy >= -3; dy--) {
      const spot = { x: Math.floor(at.x + Math.cos(a) * distance) + 0.5, y: Math.floor(at.y) + dy, z: Math.floor(at.z + Math.sin(a) * distance) + 0.5 };
      try {
        const ground = dimension.getBlock({ ...spot, y: spot.y - 1 });
        if (!ground || ground.isAir || ground.isLiquid) continue;
        let free = true;
        for (let h = 0; h < height && free; h++) free = isOpen(dimension.getBlock({ ...spot, y: spot.y + h }));
        if (free && may(spot)) return spot;
      } catch {
        // nicht geladen
      }
    }
  }
  return { ...at };
}

const callers = [];
/** Manche Gefährten brauchen beim Rufen etwas Eigenes (Drachen stehen auf und landen): `fn(entity, player)`. */
export const onCall = fn => void callers.push(fn);
const lastCall = new Map();
export const CALL_PAUSE = 600;

/** In eine Kampfwelt folgt niemand, wie in Java: Am Ende des Kampfs räumt sie alles fort, was kein Kämpfer ist – auch einen ausgewachsenen Drachen (bis 1.0.10 war er dann verloren). */
function refused(player) {
  if (!(player.dimension.id.replace("kingdomsatwar:", "") in ARENAS)) return false;
  actionbar(player, "§5", t("message.kingdomsatwar.boss_arena.forbidden"));
  return true;
}

/** So weit um die Stelle im Buch wird gesucht, erst nah, dann weit (Blöcke). Weiter kommt ein Tier nicht, das sich noch regte, als niemand mehr hinsah. */
const SEARCH = [16, 56];
/** Wer Flügel hat, den trägt auch die Luft. */
const WINGS = /_dragon$|[:_](griffin|raven|owl|parrot|pigeon)$/;
/** Wo ein Gerufener hinkommt – oder nichts, wenn es ihm dort schlecht bekäme. */
function spotFor(entity, { dimension, location: at }) {
  const size = entity.getAABB().extent, distance = 2.5 + size.x * 2, height = Math.ceil(size.y * 2);
  let spot = besides(dimension, at, distance, height);
  if (spot.x !== at.x || spot.z !== at.z) return spot;
  // Neben ihm ist kein Platz. Sitzt er auf seinem Drachen, ist dort nur Luft: Wer keine Flügel hat, kommt auf den Grund darunter, sonst stürzte der Wolf zu Tode
  spot = { x: Math.floor(at.x) + 0.5, y: at.y, z: Math.floor(at.z) + 0.5 };
  if (!WINGS.test(entity.typeId)) {
    const below = footing(dimension, spot, 400);
    if (!below || /lava$/.test(below.typeId)) return undefined;
    spot.y = Math.min(at.y, below.y + 1);
  }
  // Steht er in einem engen Stollen, steckte ein großer Drache in der Wand und erstickte
  return fits(dimension, spot, size) ? spot : undefined;
}
/** Holt einen Gefährten an die Seite seines Herrn und gibt ihn zurück – auch aus einer Gegend oder Welt, die gerade nicht geladen ist (`search`: dann vorher rufen).
 *  `undefined`: Er ist nirgends zu finden; `false`: Dort ist kein Platz für ihn. */
export async function bringTo(player, id, search) {
  const entry = companions.data[player.id]?.[id], areas = world.tickingAreaManager;
  if (!entry) return undefined;
  let entity = world.getEntity(id), area;
  const drop = () => {
    if (area && areas.hasTickingArea(area)) areas.removeTickingArea(area);
    area = undefined;
  };
  if (!entity?.isValid) search?.();
  for (const reach of SEARCH) {
    if (entity?.isValid) break;
    drop();
    area = `kaw_ruf_${id}_${reach}`;
    const [x, y, z] = entry.at;
    try {
      // (auf 1.26.71 kommt ein Chunk manchmal nie an: nicht ewig darauf warten)
      await Promise.race([areas.createTickingArea(area, { dimension: world.getDimension(entry.d), from: { x: x - reach, y, z: z - reach }, to: { x: x + reach, y, z: z + reach } }), wait(200)]);
    } catch (error) {
      report("Gefährten suchen", error);
    }
    for (let i = 0; i < 24 && !entity?.isValid; i++) {
      await wait(5);
      entity = world.getEntity(id);
    }
  }
  if (!entity?.isValid || !player.isValid || refused(player)) return void drop();      // (vielleicht zog ihn ein Hort zu sich, während wir suchten)
  const spot = spotFor(entity, player);
  if (!spot) {
    actionbar(player, "§c", t("siege.kingdomsatwar.no_room", nameOf(entity)));
    lastCall.delete(player.id);
    drop();
    return false;
  }
  // Sitzt noch jemand oben (der Freund, der hinten mitflog, als sein Herr durchs Tor ging), lässt das Spiel ein Tier nicht in eine andere Welt: Es geschieht einfach nichts, auch noch
  // in dem Tick, in dem er absteigt
  const saddle = entity.getComponent("minecraft:rideable");
  if (saddle?.getRiders().length) {
    saddle.ejectRiders();
    await wait(2);
    if (!entity.isValid || !player.isValid) return void drop();
  }
  entity.teleport(spot, { dimension: player.dimension, facingLocation: player.location });
  await wait(2);
  drop();
  entity = world.getEntity(id) ?? entity;
  if (!entity.isValid || !player.isValid || entity.dimension.id !== player.dimension.id) return undefined;
  for (const fn of callers) fn(entity, player);
  note(entity);
  return entity;
}
/** Ruft einen Gefährten (Knopf im Hauptmenü). */
export async function call(player, id) {
  const entry = companions.data[player.id]?.[id];
  if (!entry || refused(player)) return false;
  const left = (lastCall.get(player.id) ?? -CALL_PAUSE) + CALL_PAUSE - now();
  if (left > 0) {
    actionbar(player, "§7", t("kaw.begleiter.call.wait", Math.ceil(left / 20)));
    return false;
  }
  // (sitzt er schon auf ihm, hörte der Drache sonst auf, ihm zu gehorchen, und folgte ihm)
  const mount = mountBelow(player);
  if (mount?.id === id) return actionbar(player, "§a", t("kaw.begleiter.call.came", nameOf(mount))), true;
  lastCall.set(player.id, now());
  const entity = await bringTo(player, id, () => actionbar(player, "§7", t("kaw.begleiter.call.search")));
  if (!player.isValid) return false;
  if (entity) actionbar(player, "§a", t("kaw.begleiter.call.came", nameOf(entity)));
  else if (entity === undefined && !refused(player)) tell(player, "§c", t("kaw.begleiter.call.lost", entry.n || { translate: `entity.${entry.t.replace("minecraft:", "")}.name` }));
  return !!entity;
}

// ------------------------------------------------------------------------------------------- Im Hauptmenü
const commands = [];
/** Weitere Knöpfe für bestimmte Arten: `fn(entity, player)` gibt { text, run } oder nichts zurück. */
export const companionButton = fn => void commands.push(fn);
const MODES = ["kaw.begleiter.mode.follow", "kaw.begleiter.mode.sit", "kaw.begleiter.mode.roam"];
const entryName = entry => entry.n || { translate: `entity.${entry.t.replace("minecraft:", "")}.name` };

function where(player, entry) {
  if (entry.d !== player.dimension.id) return t("kaw.begleiter.elsewhere");
  return t("kaw.begleiter.distance", Math.round(flat(player.location, { x: entry.at[0], z: entry.at[2] })));
}

const extras = [];
/** Wer gerade nicht in der Welt ist und trotzdem dazugehört (Brieftauben unterwegs): `fn(player)` gibt [{ text, info }] zurück. */
export const extraCompanions = fn => void extras.push(fn);

export async function openCompanions(player) {
  const mine = companionsOf(player).sort(([, a], [, b]) => a.t.localeCompare(b.t)), away = extras.flatMap(fn => fn(player));
  return list(player, {
    title: t("kaw.begleiter.menu"),
    body: t(mine.length || away.length ? "kaw.begleiter.body" : "kaw.begleiter.none"),
    entries: [
      ...mine.map(([id, entry]) => ({ text: entryName(entry), info: join("§8", t(MODES[entry.m]), " · ", where(player, entry)), icon: creatureIcon(entry.t), run: () => openCompanion(player, id) })),
      ...away.map(({ text, info }) => ({ text: join(text, " – ", info) })),
      { text: t("kaw.begleiter.back"), run: openHub },
    ],
  });
}

async function openCompanion(player, id) {
  const entry = companions.data[player.id]?.[id];
  if (!entry) return openCompanions(player);
  const entity = world.getEntity(id), near = entity?.isValid ? entity : undefined;
  const health = near?.getComponent("minecraft:health");
  const more = near ? commands.map(fn => fn(near, player)).flat().filter(Boolean) : [];
  return list(player, {
    title: entryName(entry), picture: creatureIcon(entry.t),
    body: join(health ? join(t("kaw.begleiter.health", Math.ceil(health.currentValue), Math.ceil(health.effectiveMax)), "\n") : "", ...more.filter(m => m.line).flatMap(m => [m.line, "\n"]),
      t(MODES[entry.m]), "\n", where(player, entry)),
    entries: [
      { text: t("kaw.begleiter.call"), run: () => call(player, id) },
      ...more.filter(m => m.run),
      { text: t("kaw.begleiter.back"), run: () => openCompanions(player) },
    ],
  });
}

menuEntry({ order: 45, text: t("kaw.begleiter.menu"), icon: "textures/kaw/item/dragon_food", run: openCompanions });
