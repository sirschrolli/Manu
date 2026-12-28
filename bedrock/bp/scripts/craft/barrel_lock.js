// Fässer mit Schloss (Java: lock/BarrelLocks, client/lock/BarrelPinScreen): Mit einem Fassschloss in der Hand auf ein Fass geklickt, wählt man vier Ziffern – danach ist es zu, und JEDES Öffnen
// fragt nach ihnen, auch den, der sie gewählt hat. Fünfmal falsch, und man wartet eine halbe Minute. Abbauen kann es nur, wer es verschlossen hat (Inhalt und Schloss fallen heraus: Eine
// vergessene PIN kostet also nichts); keine fremde Hand, keine Explosion, kein Kolben und kein Trichter kommt daran.
//
// Minecrafts Fass kann in Bedrock niemand so schützen: Trichter lassen sich nicht belauschen, Kolben schieben es fort. Darum wird beim Verschließen ein eigener Block daraus
// (`kingdomsatwar:locked_barrel`, tools/kaw/locks.py), mit demselben Aussehen und einem Schloss davor. Er hat einen eigenen Behälter, den Trichter nicht kennen, und in demselben Blockwesen stehen
// Besitzer und PIN (`memory`): Inhalt und Schloss werden also immer zusammen gesichert, nach einem Absturz passt beides zueinander. Wird das Schloss abgenommen, steht wieder Minecrafts Fass da.
// Der Inhalt zieht jedes Mal im selben Augenblick um (`swap`): Er ist nie zweimal da und nie fort.
//
// Einen Behälter kann ein Script niemandem öffnen. „Öffnen“ heißt hier darum: Das Schloss ist für ihn auf, sein nächster Klick auf das Fass öffnet es – einmal.
import { BlockPermutation, GameMode, ItemStack, system, world } from "@minecraft/server";
import { arenaWorld } from "../boss/core/arena.js";
import { leads } from "../core/admin.js";
import { answer, ask } from "../core/bus.js";
import { hand } from "../core/coins.js";
import { alive } from "../core/combat.js";
import { block as component } from "../core/components.js";
import { sound } from "../core/fx.js";
import { LOCKED, isLocked } from "../core/locked.js";
import { drawn, form, grid, list } from "../core/menu.js";
import { soundId } from "../core/sounds.js";
import { actionbar, free, join, t, tell } from "../core/text.js";
import { guard, later, report, soon } from "../core/time.js";
import { PAGES } from "../data/windows.js";
import { memory } from "./station.js";
import { opened, spilled } from "./treasure.js";

export const LOCK = "kingdomsatwar:barrel_lock", BARREL = "minecraft:barrel";
/** So oft darf man falsch liegen, dann wartet man so lange (Ticks). So lange steht das Fass nach der richtigen PIN für einen Klick offen; so weit darf man davon weg sein. */
export const TRIES = 5, PAUSE = 600, AJAR = 300, REACH = 8;
const FACING = "kaw:facing", OPEN = "kaw:open";

const noise = (block, name, pitch) => sound(block.dimension, soundId(name), block.center(), { volume: 0.8, pitch });
const spotOf = block => ({ world: block.dimension.id, x: block.x, y: block.y, z: block.z });
const same = (a, b) => !!a && !!b && a.world === b.world && a.x === b.x && a.y === b.y && a.z === b.z;
/** Eine kurze Auskunft über der Schnellleiste. Spricht dort gerade der Erzähler, kommt sie in den Chat: Sonst wüsste er nicht, wie es weitergeht. */
const note = (player, ...parts) => (free(player) ? actionbar : tell)(player, ...parts);
/** Das Schloss an diesem Fass: { owner, pin } – oder nichts. */
export const lockOf = block => (isLocked(block) ? memory(block).get("lock") : undefined);
/** Ein Spielleiter im Kreativmodus (Java: canUseGameMasterBlocks) */
const master = player => player.getGameMode() === GameMode.Creative && leads(player);
export const mayBreak = (player, lock) => lock.owner === player.id || master(player);
/** Darf er hier etwas anbringen? */
const mayBuild = (player, block) => ![GameMode.Adventure, GameMode.Spectator].includes(player.getGameMode()) && (player.getGameMode() === GameMode.Creative || !arenaWorld(player.dimension))
  && ask("may_break", { player, block }, true);

/** Der Block an dieser Stelle, wenn er noch in Reichweite steht (sonst hat er sich entfernt, oder das Land ist fort). */
function at(player, spot) {
  if (!player.isValid || !alive(player) || player.dimension.id !== spot.world) return undefined;
  const { x, y, z } = player.location;
  if (Math.hypot(x - spot.x - 0.5, y + 1 - spot.y - 0.5, z - spot.z - 0.5) > REACH) return undefined;
  try {
    return player.dimension.getBlock(spot);
  } catch {
    return undefined;
  }
}

// ------------------------------------------------------------------------------------------- Der Inhalt zieht um
const bagOf = block => block.getComponent("minecraft:inventory")?.container;
const stacksOf = bag => Array.from({ length: bag.size }, (_, i) => bag.getItem(i));
const drop = (block, stack) => stack && block.dimension.spawnItem(stack, { x: block.x + 0.5, y: block.y + 1.1, z: block.z + 0.5 });
/** Legt alles an dieselben Plätze; was dort nicht ankam, liegt vor dem Fass (das sollte nie geschehen). */
function fill(block, stacks) {
  const bag = bagOf(block);
  stacks.forEach((stack, i) => {
    if (!stack) return;
    try {
      if (bag && i < bag.size) bag.setItem(i, stack);
    } catch (error) {
      report("Fassschloss: Umzug", error);
    }
    const there = bag && i < bag.size ? bag.getItem(i) : undefined;
    if (there?.typeId !== stack.typeId || there.amount !== stack.amount) {
      if (there) bag.setItem(i);
      drop(block, stack);
    }
  });
}
/** Aus dem einen Fass wird das andere, mit allem, was darin liegt. Geht es nicht, steht danach wieder das alte da. */
function swap(block, next) {
  const before = block.permutation, bag = bagOf(block), stacks = stacksOf(bag);
  bag.clearAll();                                                          // (sonst fiele der Inhalt mit dem alten Block heraus)
  try {
    block.setPermutation(next);
  } catch (error) {
    if (block.typeId !== before.type.id) block.setPermutation(before);
    fill(block, stacks);
    throw error;
  }
  fill(block, stacks);
}
/** Manches Fass eines Bauwerks füllt das Spiel erst, wenn es jemand öffnet; ein Script sieht es leer, und mit dem Block verschwände die Beute für immer. Darum brechen wir ein leeres Fass auf,
 *  heben auf, was dabei herausfällt, und stellen es wieder hin. */
function unpack(block) {
  const bag = bagOf(block);
  if (bag.emptySlotsCount < bag.size) return;
  const { dimension, permutation, location } = block, middle = block.center(), lying = () => dimension.getEntities({ type: "minecraft:item", location: middle, maxDistance: 3 });
  const before = new Set(lying().map(({ id }) => id)), stacks = [], { gameRules } = world, drops = gameRules.doTileDrops;
  if (!drops) gameRules.doTileDrops = true;                                // (wo Blöcke nichts fallen lassen, fiele auch die Beute nicht heraus)
  dimension.runCommand(`setblock ${location.x} ${location.y} ${location.z} air destroy`);
  if (!drops) gameRules.doTileDrops = false;
  spilled(dimension, location);                                            // (ein Zettel für geborgte Beute wird dabei zu dieser Beute: craft/treasure.js)
  let own = true;
  for (const entity of lying()) {
    if (before.has(entity.id)) continue;
    const stack = entity.getComponent("minecraft:item").itemStack;
    entity.remove();
    if (own && stack.typeId === BARREL) {
      own = false;                                                         // (das Fass selbst)
      if (stack.amount === 1) continue;
      stack.amount--;
    }
    stacks.push(stack);
  }
  block.setPermutation(permutation);
  const box = bagOf(block);
  for (const stack of stacks) drop(block, box.addItem(stack));
}

/** Schaut gerade ein anderer in dieses Fass? Den Deckel zuschlagen kann ihm kein Script, er behielte auch das verschlossene vor sich offen: Dann wartet das Schloss, bis er fertig ist.
 *  (Dass Minecrafts Fass offen steht, zeigt sein Deckel. Wer schon hineinsah, als hier noch ein Schloss hing, steht in `looking`.) */
function peeked(player, block) {
  const spot = spotOf(block), near = other => other?.isValid && other.id !== player.id && other.dimension.id === spot.world
    && Math.hypot(other.location.x - spot.x, other.location.y - spot.y, other.location.z - spot.z) < 12;
  let busy = block.permutation.getState("open_bit") === true && world.getAllPlayers().some(near);
  for (const [id, own] of looking) {
    if (id === player.id || !same(own, spot)) continue;
    if (near(world.getEntity(id))) busy = true;
    else looking.delete(id);                                               // (er ging fort, und das Spiel sagte nichts)
  }
  if (busy) note(player, "§c", t("kaw.lock.busy"));
  return busy;
}
/** Bringt ein Schloss mit diesen Ziffern an. Falsch: Es ging nicht (jemand war schneller oder schaut hinein, das Schloss ist nicht mehr da, hier darf man nicht). */
export function lock(player, spot, pin) {
  const block = at(player, spot), slot = lockIn(player);
  if (block?.typeId !== BARREL || !slot || !mayBuild(player, block) || peeked(player, block)) return false;
  unpack(block);
  opened(player, block, false);                                            // (liegt noch ein Zettel für geborgte Beute darin, wird er jetzt zu dieser Beute)
  swap(block, BlockPermutation.resolve(LOCKED, { [FACING]: block.permutation.getState("facing_direction") ?? 1 }));
  memory(block).set("lock", { owner: player.id, pin });
  if (player.getGameMode() !== GameMode.Creative) {
    if (slot.amount > 1) slot.amount--;
    else slot.setItem(undefined);
  }
  noise(block, "IRON_TRAPDOOR_CLOSE", 1.4);
  noise(block, "CHAIN_PLACE", 1.2);
  note(player, "§6", t("lock.kingdomsatwar.locked"));
  return true;
}
/** Das Fassschloss in seiner Hand – oder sonst eines bei ihm: Mit den Zifferntasten wechselt er im Fenster auch den Platz in der Schnellleiste. */
function lockIn(player) {
  const { container } = player.getComponent("minecraft:inventory"), order = [player.selectedSlotIndex, ...Array(container.size).keys()];
  return order.map(i => container.getSlot(i)).find(slot => slot.hasItem() && slot.typeId === LOCK);
}
/** Nimmt das Schloss ab: Es steht wieder Minecrafts Fass da. Wer die PIN eben wusste, für den ist es damit wieder zu – hier hängt vielleicht gleich ein anderes Schloss. */
export function unlock(block) {
  const here = spotOf(block);
  for (const [id, own] of ajar) if (same(own.spot, here)) ajar.delete(id);
  swap(block, BlockPermutation.resolve(BARREL, { facing_direction: block.permutation.getState(FACING) }));
}

// ------------------------------------------------------------------------------------------- Die PIN
/** Wer zuletzt falsch lag: { count, last (Tick), spot: das Fass, wenn es immer dasselbe war }. Nur für die laufende Welt; nach PAUSE Ticks ist es vergessen. */
const fails = new Map();
/** Spieler -> { spot, until }: Für ihn steht dieses Fass gerade offen; Spieler -> Fass (mit oder ohne Schloss), in das er gerade schaut */
const ajar = new Map(), looking = new Map();
function failsOf(player) {
  const own = fails.get(player.id);
  if (own && system.currentTick >= own.last + PAUSE) fails.delete(player.id);
  return fails.get(player.id);
}
/** So viele Sekunden muss er noch warten (0: Er darf es versuchen). */
export function waits(player) {
  const own = failsOf(player);
  return own?.count >= TRIES ? Math.ceil((own.last + PAUSE - system.currentTick) / 20) : 0;
}
/** Prüft eine PIN: "right", "wait" (er muss warten) oder so viele Versuche, wie ihm noch bleiben. */
export function check(player, block, pin) {
  if (waits(player)) return "wait";
  const own = failsOf(player), here = spotOf(block);
  if (lockOf(block)?.pin !== pin) {
    noise(block, "CHEST_LOCKED", 1);
    const count = (own?.count ?? 0) + 1;
    fails.set(player.id, { count, last: system.currentTick, spot: !own || same(own.spot, here) ? here : undefined });
    return count >= TRIES ? "wait" : TRIES - count;
  }
  // Die richtige PIN macht nur die Fehler an diesem Fass gut: Sonst stellte man sein eigenes daneben, öffnete es nach jedem vierten Versuch und probierte am fremden ohne Pause weiter
  if (own && same(own.spot, here)) fails.delete(player.id);
  noise(block, "IRON_TRAPDOOR_OPEN", 1.6);
  ajar.set(player.id, { spot: here, until: system.currentTick + AJAR });
  return "right";
}
/** Steht dieses Fass gerade für ihn offen? */
export const isAjar = (player, block) => same(ajar.get(player.id)?.spot, spotOf(block)) && system.currentTick <= ajar.get(player.id).until;

// ------------------------------------------------------------------------------------------- Das PIN-Fenster
const L = "gui.kingdomsatwar.lock.", KEYS = [1, 2, 3, 4, 5, 6, 7, 8, 9, "back", 0, "enter"], FACE = { back: "←", enter: "✔" };
/** Ein Ziffernfeld. Die Zeichen vorn liest das Fenster selbst (tools/kaw/lock_ui.py): §c nur Auskunft, dahinter §0 schlicht, §1 hier geht es weiter, §2 ein grüner Punkt, §3 ein heller. */
const cell = (sign, text = "") => ({ ready: `§c${sign}§r${text}` });
/** Zeigt das Zahlenfeld und verspricht die gedrückte Taste (nichts: geschlossen). `tone`: Farbe der Zeile unter den Ziffern, `last`: die Taste davor (mit dem Controller steht die Auswahl
 *  wieder darauf, nach vier Ziffern auf dem Haken). */
const pad = (player, { digits, seen, text, tone, last }) => grid(player, {
  page: PAGES.pin, title: t(`${L}title`), body: "", quick: true, focus: KEYS.indexOf(digits.length === 4 ? "enter" : last === "back" && !digits ? 1 : last), cells: [
    ...KEYS.map(key => {
      const works = key === "back" ? digits.length > 0 : key === "enter" ? digits.length === 4 : digits.length < 4;
      return { text: String(FACE[key] ?? key), run: works ? () => key : undefined };
    }),
    undefined, undefined,
    ...[0, 1, 2, 3].map(i => (i >= digits.length ? cell(i === digits.length ? "§1" : "§0") : seen ? cell("§0", digits[i]) : cell("§3"))),
    { text: join(tone, text) },
  ],
});
/** Vier Ziffern eintippen; `seen`: Man sieht sie dabei und bestätigt sie (beim Wählen). Gibt sie als Text zurück – oder nichts, wenn er schließt. `word`: was zuerst dasteht: [Text, Farbe] */
async function digitsOf(player, seen, word) {
  if (!drawn(player)) return typed(player, word[0]);
  const slot = player.selectedSlotIndex;
  let digits = "", [text, tone] = word, last = 1;
  try {
    for (;;) {
      const key = await pad(player, { digits, seen, text, tone, last });
      if (key === undefined) return undefined;
      if (key === "enter") return digits;
      last = key;
      digits = key === "back" ? digits.slice(0, -1) : digits + key;
      if (digits.length === 4 && !seen) return digits;
      if (seen) [text, tone] = digits.length === 4 ? [t(`${L}confirm`), "§a"] : [t(`${L}choose`), "§f"];
    }
  } finally {
    // (die Zifferntasten wechseln im Fenster auch den Platz in der Schnellleiste)
    if (player.isValid && player.selectedSlotIndex !== slot) player.selectedSlotIndex = slot;
  }
}
/** Dasselbe in Minecrafts eigenen Fenstern: ein Feld zum Eintippen. */
async function typed(player, text) {
  for (let label = text; ;) {
    const given = await form(player, { title: t(`${L}title`), fields: [{ type: "text", label, hint: "0000" }] });
    if (!given) return undefined;
    const digits = String(given[0] ?? "").trim();
    if (/^\d{4}$/.test(digits)) return digits;
    label = t(`${L}choose`);
  }
}
/** Die richtige PIN: öffnen oder das Schloss abnehmen? */
const choice = player => {
  const open = { text: t(`${L}open`), run: () => "open" }, off = { text: t(`${L}remove`), run: () => "remove" };
  if (!drawn(player)) return list(player, { title: t(`${L}title`), body: t(`${L}right`), entries: [open, off] });
  return grid(player, { page: PAGES.pin, title: t(`${L}title`), body: "", quick: true, focus: KEYS.length, cells: [...KEYS.map(() => undefined), open, off, ...[0, 1, 2, 3].map(() => cell("§2")), { text: join("§a", t(`${L}right`)) }] });
};

/** Ein Fass verschließen: vier Ziffern wählen, mit dem Haken bestätigen. */
export async function choose(player, spot) {
  const digits = await digitsOf(player, true, [t(`${L}choose`), "§f"]);
  return digits !== undefined && lock(player, spot, Number(digits));
}
const patience = player => note(player, "§c", t(`${L}wait`, waits(player)));
/** Ein verschlossenes Fass antippen: Es fragt nach der PIN. */
export async function enter(player, spot) {
  let word = [t(`${L}enter`), "§f"];
  for (;;) {
    if (waits(player)) return patience(player);
    const digits = await digitsOf(player, false, word), block = at(player, spot);
    if (digits === undefined || !lockOf(block)) return undefined;           // (er schloss das Fenster – oder jemand hat das Schloss inzwischen abgenommen)
    const found = check(player, block, Number(digits));
    if (found === "wait") return patience(player);
    if (found === "right") break;
    word = [found === 1 ? t(`${L}wrong.last`) : t(`${L}wrong`, found), "§c"];
  }
  const wish = await choice(player), block = at(player, spot);
  if (!lockOf(block) || !isAjar(player, block)) return undefined;
  if (wish !== "remove") return note(player, "§a", t("kaw.lock.ajar"));
  ajar.delete(player.id);
  unlock(block);
  hand(player, new ItemStack(LOCK));
  noise(block, "CHAIN_BREAK", 1.2);
  return note(player, "§7", t("lock.kingdomsatwar.removed"));
}

// ------------------------------------------------------------------------------------------- Ein Klick auf ein Fass
/** Er klickt mit der Benutzen-Taste auf ein Fass (Proben rufen es selbst: Ein Probenspieler meldet das nie). */
export function used(event) {
  const { player, block, itemStack } = event, fresh = block.typeId === BARREL;
  if (event.cancel || !fresh && !isLocked(block)) return;
  if (fresh) {
    if (itemStack?.typeId !== LOCK) return;
  } else {
    if (isAjar(player, block) && (!itemStack || !player.isSneaking)) return;
    if (player.isSneaking) {
      // Ein Spielleiter im Kreativmodus kommt geduckt ohne PIN hinein; alle anderen bauen geduckt mit etwas in der Hand an das Fass an, statt es zu öffnen
      if (!itemStack && master(player)) ajar.set(player.id, { spot: spotOf(block), until: system.currentTick + 4 });
      if (itemStack || master(player)) return;
    }
  }
  event.cancel = true;
  if (!event.isFirstEvent) return;
  const spot = spotOf(block);
  soon(() => {
    if (!player.isValid || player.getGameMode() === GameMode.Spectator) return undefined;
    const there = at(player, spot);
    if (fresh) return there?.typeId === BARREL && mayBuild(player, there) && !peeked(player, there) ? choose(player, spot) : undefined;
    if (!isLocked(there)) return undefined;
    if (!lockOf(there)) return unlock(there);                               // (ein Befehl stellte es hin: Es ist niemandes)
    return waits(player) ? patience(player) : enter(player, spot);
  }, "Fassschloss");
}
world.beforeEvents.playerInteractWithBlock.subscribe(guard("Fassschloss", used));

function lid(block, open) {
  if (!isLocked(block) || block.permutation.getState(OPEN) === open) return;
  block.setPermutation(block.permutation.withState(OPEN, open));
  sound(block.dimension, open ? "block.barrel.open" : "block.barrel.close", block.center(), { volume: 0.5, pitch: 0.95 });
}
const isBarrel = block => isLocked(block) || block?.typeId === BARREL;
world.afterEvents.blockContainerOpened.subscribe(guard("Fass geht auf", ({ block, openSource: { entity: player } }) => {
  if (!isBarrel(block) || player?.typeId !== "minecraft:player") return;
  const own = lockOf(block);
  if (own && !isAjar(player, block)) {
    // Auf irgendeinem Weg kam er ohne PIN hinein: Das Fass wird im selben Augenblick ein anderes und wieder dieses, und sein Fenster schließt sich
    const here = block.permutation;
    unlock(block);
    swap(block, here.withState(OPEN, false));
    memory(block).set("lock", own);
    return;
  }
  if (isLocked(block)) ajar.delete(player.id);                             // (einmal: Das nächste Öffnen fragt wieder)
  looking.set(player.id, spotOf(block));
  lid(block, true);
}));
/** Er schaut nicht mehr hinein: Sieht auch sonst keiner hinein, fällt der Deckel zu. */
function closes(id, block) {
  const spot = looking.get(id);
  looking.delete(id);
  if (block && ![...looking.values()].some(other => same(other, spot))) lid(block, false);
}
world.afterEvents.blockContainerClosed.subscribe(guard("Fass geht zu", ({ block, closeSource: { entity: player } }) => {
  if (player && isBarrel(block)) closes(player.id, block);
}));
world.afterEvents.playerLeave.subscribe(({ playerId }) => {
  const spot = looking.get(playerId);
  ajar.delete(playerId);                                                   // (`fails` bleibt: Gehen und Wiederkommen verkürzt die Pause nicht)
  if (spot) later(1, () => closes(playerId, world.getDimension(spot.world).getBlock(spot)), "Fass geht zu");
});

// ------------------------------------------------------------------------------------------- Niemand bricht es auf
/** Spieler -> wann er das zuletzt hörte (ein Schlag und der Abbau danach sagen es sonst beide) */
const told = new Map();
function refuse(player) {
  if (!player.isValid || system.currentTick - (told.get(player.id) ?? -100) < 40) return;
  told.set(player.id, system.currentTick);
  note(player, "§c", t("lock.kingdomsatwar.not_yours"));
}
/** Er baut ein verschlossenes Fass ab. */
export function mined(event) {
  const own = event.cancel ? undefined : lockOf(event.block);
  if (!own || mayBreak(event.player, own)) return;
  event.cancel = true;
  soon(() => refuse(event.player), "Fassschloss");
}
world.beforeEvents.playerBreakBlock.subscribe(guard("Fassschloss: Abbau", mined));
// (auch keine Kraft und kein Werkzeug, das mehrere Blöcke auf einmal mitnimmt, nicht einmal in der Hand des Besitzers)
answer("may_break", ({ block }) => (isLocked(block) ? false : undefined));
// Wer es nicht verschlossen hat, erfährt beim ersten Schlag, warum nichts geschieht
world.afterEvents.entityHitBlock.subscribe(guard("Fassschloss: Schlag", ({ damagingEntity: player, hitBlock }) => {
  if (player?.typeId !== "minecraft:player" || !isLocked(hitBlock)) return;
  const own = lockOf(hitBlock);
  if (own && !mayBreak(player, own)) refuse(player);
}));
// Hinstellen lässt sich nur Minecrafts Fass (im Kreativmodus kann man sich auch das verschlossene in die Hand holen)
component("kingdomsatwar:locked_barrel", {
  beforeOnPlayerPlace(event) {
    event.permutationToPlace = BlockPermutation.resolve(BARREL, { facing_direction: event.permutationToPlace.getState(FACING) ?? 1 });
  },
});
