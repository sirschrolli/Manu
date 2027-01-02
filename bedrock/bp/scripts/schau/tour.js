// Der Rundgang der Probefassung: führt in etwa zehn Minuten durch alles, was nur ein echtes Gerät zeigen kann – eine Station nach der anderen, jede mit
// ihrer Überschrift. Bedient wird er mit drei Knöpfen in der Schnellleiste (ein Tipp genügt, am Handy wie am Rechner):
//
//   Platz 9, grüner Pfeil     weiter
//   Platz 8, rotes Zeichen    hier stimmt etwas nicht – am Ende steht alles Gemerkte in einem Fenster, zum Abfotografieren
//   Platz 7, gelbes Zeichen   Übersicht: zu einem Teil springen oder aufhören
//
// Was es zu sehen gibt, steht in stations.js. Eine Station: { name, hint, enter(v), tick(v, alter), views: [{ label, ticks, show(v) }], after } –
// `v` ist der Besuch (unten); was er aufstellt, räumt er beim Weitergehen selbst weg. Gefahr gibt es keine: Solange er läuft, schadet nichts.
import { GameMode, ItemLockMode, ItemStack, system, world } from "@minecraft/server";
import { onDamage } from "../core/damage.js";
import { list } from "../core/menu.js";
import { actionbar, join, lines, tell, title } from "../core/text.js";
import { every, guard, report } from "../core/time.js";
import { store } from "./figures.js";
import { PARTS } from "./stations.js";

const NEXT = 8, WRONG = 7, OVERVIEW = 6;
const BUTTONS = [[NEXT, "kingdomsatwar:schau_next"], [WRONG, "kingdomsatwar:schau_wrong"], [OVERVIEW, "kingdomsatwar:schau_parts"]];
/** Alle Stationen hintereinander, jede kennt ihren Teil. */
export const STATIONS = PARTS.flatMap(part => part.stations.map((station, i) => ({ ...station, part, first: i === 0 })));
/** Spieler -> { player, base, i, visit, wrong: Set, pressed } */
const tours = new Map();
export const tourOf = player => tours.get(player.id);
/** Wirft, wer nach einer Pause merkt, dass der Spieler schon weitergegangen ist. */
const GONE = new Error("weitergegangen");

const bagOf = player => player.getComponent("minecraft:inventory").container;
const stackOf = what => (what instanceof ItemStack || what === undefined ? what : new ItemStack(what.includes(":") ? what : `kingdomsatwar:${what}`));

/** Ein Besuch an einer Station. */
class Visit {
  constructor(tour, station) {
    Object.assign(this, { tour, station, player: tour.player, dimension: tour.player.dimension, age: 0, view: -1, remain: 0, rounds: 0, spawned: [], note: undefined, goodbye: [] });
  }
  get on() {
    return this.player.isValid && this.tour.visit === this;
  }
  async wait(ticks) {
    await system.waitTicks(ticks);
    if (!this.on) throw GONE;
  }
  /** Ein Punkt der Wiese: `east`, `south` vom Platz dieser Station aus, `up` über dem Boden. */
  at(east, south, up = 0) {
    const { base } = this.tour, [x, z] = this.place ?? [0, 0];
    return { x: base.x + x + east, y: base.y + up, z: base.z + z + south };
  }
  /** Stellt den Spieler an einen Platz der Wiese; er schaut nach Süden. Wartet, bis dort alles geladen ist. */
  async go(place, { east = 0, south = 0, yaw = 0, pitch = 4 } = {}) {
    const there = this.place !== undefined;
    this.place = place;
    const { player, tour } = this, at = this.at(east, south), away = Math.hypot(player.location.x - at.x, player.location.z - at.z);
    if (away > 1.5 || there || tour.turned) player.teleport(at, { rotation: { x: pitch, y: yaw }, keepVelocity: false, dimension: this.dimension });
    tour.turned = false;
    for (let i = 0; i < 100 && !this.dimension.isChunkLoaded(this.at(0, 24)); i++) await this.wait(4);
    if (away > 48) await this.wait(10);
  }
  spawn(type, at, options) {
    const entity = this.dimension.spawnEntity(type, at, options);
    entity.addTag("kaw_schau");
    this.spawned.push(entity);
    return entity;
  }
  camera(name) {
    if (name) this.player.camera.setCamera(name);
    else this.player.camera.clear();
  }
  /** Rechts: Platz 1 der Schnellleiste; links: die Zweithand. Gibt zurück, ob das Spiel es dort nimmt. */
  right(what) {
    bagOf(this.player).setItem(0, stackOf(what));
    this.player.selectedSlotIndex = 0;
    return true;
  }
  left(what) {
    return this.player.getComponent("minecraft:equippable").setEquipment("Offhand", stackOf(what));
  }
  /** Was beim Weitergehen noch geschehen soll. */
  finally(fn) {
    this.goodbye.push(guard("Rundgang", fn));
  }
  leave() {
    for (const fn of this.goodbye) fn();
    for (const entity of this.spawned) if (entity.isValid) entity.remove();
    // auch geworfene Speere, Pfeile und Hingefallenes: Auf der Wiese steht immer nur, was gerade dran ist
    for (const entity of this.dimension.getEntities({ excludeTypes: ["minecraft:player"] })) entity.remove();
    const { player } = this;
    if (!player.isValid) return;
    this.camera();
    this.left();
    this.right();
  }
  tick() {
    this.age++;
    const { station } = this, { views } = station;
    if (views && this.ready && --this.remain <= 0) {
      this.view++;
      if (this.view >= views.length) {
        this.view = 0;
        this.rounds++;
      }
      const view = views[this.view], shown = !(view.once && this.rounds) && view.show(this) !== false;
      this.remain = shown ? view.ticks : 1;
    }
    station.tick?.(this, this.age);
    if (this.age % 10 === 0) this.line();
  }
  /** Die Zeile über der Schnellleiste: wo man gerade ist und was man sieht. */
  line() {
    if (this.quiet) return;
    const { station, tour } = this, what = this.note ?? station.views?.[this.view]?.label, more = this.rounds && station.after ? `\n§a${station.after}` : "";
    actionbar(this.player, `§e${tour.i + 1}/${STATIONS.length} §f${station.name}${what ? `§7 · ${what}` : ""}${more}`);
  }
}

// ------------------------------------------------------------------------------------------- Von Station zu Station
export function visit(player, i) {
  const tour = tours.get(player.id);
  if (!tour) return;
  tour.visit?.leave();
  tour.i = i;
  const station = STATIONS[i];
  if (!station) return void finish(tour);
  const now = (tour.visit = new Visit(tour, station));
  buttons(player);
  if (station.first) {
    title(player, `§6${station.part.name}`, `§f${station.part.text}`, { fadeIn: 5, stay: 45, fadeOut: 8 });
    tell(player, `§6§l${station.part.name}§r §7– ${station.part.text}`);
  } else title(player, `§e${station.name}`, station.hint ? `§7${station.hint}` : undefined, { fadeIn: 3, stay: 26, fadeOut: 6 });
  Promise.resolve(station.enter?.(now)).then(() => (now.ready = true)).catch(error => error === GONE || report(`Rundgang: ${station.name}`, error));
}

function buttons(player) {
  const bag = bagOf(player);
  for (const [slot, id] of BUTTONS) {
    if (bag.getItem(slot)?.typeId === id) continue;
    const stack = new ItemStack(id);
    stack.lockMode = ItemLockMode.slot;
    bag.setItem(slot, stack);
  }
}

/** Merkt sich, wo etwas nicht stimmt. */
function wrong(tour) {
  const { player, visit: now } = tour, { station } = now, what = now.note ?? station.views?.[now.view]?.label;
  const line = `${tour.i + 1} ${station.name}${what ? ` (${what})` : ""}`;
  tour.wrong.add(line);
  player.playSound("random.click", { volume: 0.8, pitch: 0.7 });
  tell(player, `§cGemerkt: §f${line}`);
}

function press(player, slot) {
  const tour = tours.get(player.id);
  // Platz wählen und Knopf antippen kommt am Handy manchmal beides an: Das zählt einmal
  if (!tour?.visit || system.currentTick - tour.pressed < 6) return;
  tour.pressed = system.currentTick;
  if (slot === NEXT) {
    player.playSound("random.click", { volume: 0.6, pitch: 1.2 });
    visit(player, tour.i + 1);
  } else if (slot === WRONG) wrong(tour);
  else overview(player).catch(error => report("Übersicht", error));
}
world.afterEvents.playerHotbarSelectedSlotChange.subscribe(guard("Rundgang", ({ player, newSlotSelected: slot }) => {
  if (slot < OVERVIEW || !tours.get(player.id)?.visit) return;
  player.selectedSlotIndex = 0;
  press(player, slot);
}));
world.afterEvents.itemUse.subscribe(guard("Rundgang", ({ source: player, itemStack }) => {
  const button = BUTTONS.find(([, id]) => id === itemStack.typeId);
  if (button) press(player, button[0]);
}));

function overview(player) {
  const tour = tours.get(player.id);
  return list(player, {
    title: "Übersicht", body: "Wohin möchtest du?",
    entries: [
      ...PARTS.map(part => ({ text: part.name, info: `§8${part.stations.length} Stationen`, run: () => visit(player, STATIONS.findIndex(station => station.part === part)) })),
      { text: "Aufhören und Zusammenfassung zeigen", run: () => void (tour?.visit && visit(player, STATIONS.length)) },
    ],
  });
}

// ------------------------------------------------------------------------------------------- Anfang und Ende
export function start(player, i = 0) {
  const { dimension, location } = player;
  tours.get(player.id)?.visit?.leave();
  if (!store.data.base) {
    const x = Math.floor(location.x), z = Math.floor(location.z), top = dimension.getTopmostBlock({ x, z });
    store.data.base = { x: x + 0.5, y: (top?.y ?? Math.floor(location.y) - 1) + 1, z: z + 0.5 };
    store.touch();
  }
  tours.set(player.id, { player, base: store.data.base, wrong: new Set(), pressed: 0, turned: true });
  bagOf(player).clearAll();
  // Herzen, Hunger und Mana zeigt das Spiel nur im Überlebensmodus
  player.setGameMode(GameMode.Survival);
  visit(player, i);
}

async function finish(tour) {
  const { player, wrong: found } = tour;
  tours.delete(player.id);
  const bag = bagOf(player);
  for (const [slot] of BUTTONS) bag.setItem(slot);
  bag.setItem(0, new ItemStack("kingdomsatwar:chronicle"));
  player.setGameMode(GameMode.Creative);
  player.teleport({ ...tour.base }, { rotation: { x: 0, y: 0 } });
  const notes = [...found];
  tell(player, notes.length ? `§6Gemerkt:§f\n${notes.join("\n")}` : "§aGeschafft! Du hast nichts angemerkt.");
  const again = await list(player, {
    title: "Geschafft!",
    body: lines(notes.length ? join("§6Hier stimmte etwas nicht:") : "§aDu hast nichts angemerkt – alles sah richtig aus.", ...notes.map(note => `§f• ${note}`), "",
      notes.length ? "§7Mach bitte ein Bildschirmfoto davon." : "§7Danke!", "§7Im Buch findest du den Schaukasten: Dort lässt sich alles einzeln ansehen."),
    entries: [{ text: "Fertig – frei umsehen", run: () => false }, { text: "Noch einmal von vorn", run: () => true }],
  });
  if (again && player.isValid) start(player);
}

/** Die Begrüßung: erklärt die drei Knöpfe. */
export async function welcome(player) {
  const go = await list(player, {
    title: "Rundgang (etwa zehn Minuten)",
    body: lines("Hier siehst du nacheinander, was nur dein Gerät zeigen kann: Waffen in der Hand, Rüstungen, Anzeigen, einen Drachen, einen Boss, Häuser und Fenster. Es ist ganz ungefährlich.", "",
      "Unten in der Leiste sind drei Knöpfe – einmal antippen genügt:", "§a▶ grüner Pfeil:§r weiter", "§c! rotes Zeichen:§r hier stimmt etwas nicht (wird gemerkt)", "§6= gelbes Zeichen:§r Übersicht"),
    entries: [{ text: "§lLos geht’s", run: () => true }, { text: "Später (im Buch „Chronik“)", run: () => false }],
  });
  if (go && player.isValid) start(player);
}

every(1, () => {
  for (const [id, tour] of tours) {
    if (!tour.player.isValid) tours.delete(id);
    else tour.visit?.tick();
  }
}, "Rundgang");
onDamage("Rundgang", 1, hit => {
  if (tours.has(hit.target.id)) hit.cancel = true;
});
world.afterEvents.playerLeave.subscribe(({ playerId }) => {
  const tour = tours.get(playerId);
  tours.delete(playerId);
  for (const entity of tour?.visit?.spawned ?? []) if (entity.isValid) entity.remove();
});
