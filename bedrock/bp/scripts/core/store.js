// Dauerhafte Daten: JSON in den dynamischen Eigenschaften der Welt, eines Spielers oder eines Wesens. Eine Eigenschaft fasst nur gut 32.000
// Zeichen, darum liegen große Daten in mehreren Stücken (name, name#1, name#2 …).
//
// Was ein Absturz kostet (gemessen mit kill -9 auf dem Server; auf dem Handy genügt es, das Spiel wegzuwischen): Das Spiel sichert von selbst nur
// etwa alle halbe Minute – Gepäck und Eigenschaften eines Spielers zusammen, Eigenschaften der Welt, Wesen und Blöcke jeweils für sich; allein
// Bauwerke (`structureManager`) stehen sofort auf der Platte. Nach einem Absturz ist also alles bis zu einer halben Minute alt, das ist in Minecraft
// immer so. Verlieren oder verdoppeln darf dabei niemand etwas. Darum:
//   – `touch()` genügt für alles, was nur weiterzählt (Erfahrung, Strecken, Ansehen): Es ist nach zwei Sekunden geschrieben.
//   – Tauscht jemand einen Gegenstand gegen einen Eintrag (einen Kristall gegen ein Herz, einen Ring gegen einen Platz am Finger), muss beides im selben
//     Augenblick geschehen: `buch.now(player)` statt `touch` – und in das Buch des SPIELERS, nicht in das der Welt, denn nur das wird mit seinem Gepäck
//     zusammen gesichert.
//   – Ob der letzte Lauf abstürzte, sagt `crashed()`.
import { system, world } from "@minecraft/server";
import { every, guard } from "./time.js";

const PIECE = 30000;

export function read(target, key, fallback) {
  const first = target.getDynamicProperty(key);
  if (typeof first !== "string") return fallback;
  let text = first;
  for (let i = 1; ; i++) {
    const more = target.getDynamicProperty(`${key}#${i}`);
    if (typeof more !== "string") break;
    text += more;
  }
  try {
    return JSON.parse(text);
  } catch (error) {
    // nichts stillschweigend überschreiben: Das Beschädigte bleibt daneben liegen, damit man es retten kann
    console.error(`[KAW] Gespeichertes ${key} ist beschädigt (liegt noch unter „${key}!alt“): ${error}`);
    try {
      write(target, `${key}!alt`, text);
    } catch {
      // zu früh oder zu groß
    }
    return fallback;
  }
}

export function write(target, key, value) {
  const text = value === undefined ? undefined : JSON.stringify(value);
  const pieces = text === undefined ? 0 : Math.max(1, Math.ceil(text.length / PIECE));
  target.setDynamicProperty(key, pieces ? text.slice(0, PIECE) : undefined);
  for (let i = 1; ; i++) {
    const name = `${key}#${i}`;
    if (i < pieces) target.setDynamicProperty(name, text.slice(i * PIECE, (i + 1) * PIECE));
    else if (target.getDynamicProperty(name) !== undefined) target.setDynamicProperty(name, undefined);
    else break;
  }
}

// ------------------------------------------------------------------------------------------------ Was noch geschrieben werden muss
/** Einträge mit ungeschriebenen Änderungen, der älteste zuerst: { key, value, dirty, since, target() } */
const waiting = new Set();
/** Frühestens so viele Takte (zu zwei Ticks) nach der ersten Änderung wird geschrieben: Wer jeden Augenblick zählt, schreibt trotzdem nur alle zwei Sekunden. */
const PAUSE = 20;
let beat = 0;
function soil(entry) {
  if (entry.dirty) return;
  entry.dirty = true;
  entry.since = beat;
  waiting.add(entry);
}
function flush(entry) {
  waiting.delete(entry);
  if (!entry.dirty) return;
  const target = entry.target();
  if (!target) {
    // gerade nicht greifbar: hinten wieder anstellen
    entry.since = beat;
    waiting.add(entry);
    return;
  }
  entry.dirty = false;
  write(target, entry.key, entry.value);
}
const flushAll = guard("Speichern", () => [...waiting].forEach(guard("Speichern", flush)));
const some = guard("Speichern", flush);
every(2, () => {
  beat++;
  // verteilt, damit nie viele große Bücher in denselben Tick fallen – und doch keines liegen bleibt
  let left = Math.ceil(waiting.size / PAUSE);
  for (const entry of waiting) {
    if (left-- <= 0 || beat - entry.since < PAUSE) break;
    some(entry);
  }
}, "Speichern");

/**
 * Ein Buch der ganzen Welt, das im Speicher liegt und von selbst gesichert wird: `const towns = book("kaw:towns", () => ({}))`, dann
 * `towns.data` lesen und ändern und `towns.touch()` rufen (oder `towns.now()`: sofort).
 */
const books = [];
export function book(key, create) {
  const entry = {
    key,
    loaded: false,
    dirty: false,
    value: undefined,
    target: () => world,
    get data() {
      if (!this.loaded) {
        this.value = read(world, key, undefined) ?? create();
        this.loaded = true;
      }
      return this.value;
    },
    touch() {
      soil(this);
    },
    /** Schreibt jetzt, wenn etwas offen ist. */
    save() {
      flush(this);
    },
    now() {
      soil(this);
      flush(this);
    },
  };
  books.push(entry);
  return entry;
}

/** Dasselbe je Spieler: `const hero = playerBook("kaw:hero", () => ({ xp: 0 }))`, `hero.of(player)`, `hero.touch(player)`, `hero.now(player)`. */
const playerBooks = [];
export function playerBook(key, create) {
  const cache = new Map();
  const entry = {
    of(player) {
      let found = cache.get(player.id);
      if (!found) {
        found = { key, player, value: read(player, key, undefined) ?? create(player), dirty: false, target: () => (found.player.isValid ? found.player : undefined) };
        cache.set(player.id, found);
      }
      found.player = player;
      return found.value;
    },
    touch(player) {
      const found = cache.get(player.id);
      if (found) soil(found);
    },
    now(player) {
      const found = cache.get(player.id);
      if (!found) return;
      soil(found);
      flush(found);
    },
    save(id) {
      for (const [playerId, found] of cache) if (!id || playerId === id) flush(found);
    },
    forget(id) {
      waiting.delete(cache.get(id));
      cache.delete(id);
    },
  };
  playerBooks.push(entry);
  return entry;
}

/** Alle Bücher, der Welt und der Spieler (für Proben: tests/lib/wieder.js, tests/lang/dauer_daten.js). */
export const shelves = { books, playerBooks };

world.beforeEvents.playerLeave.subscribe(guard("Speichern beim Gehen", event => playerBooks.forEach(entry => entry.save(event.player.id))));
world.afterEvents.playerLeave.subscribe(event => playerBooks.forEach(entry => entry.forget(event.playerId)));

// ------------------------------------------------------------------------------------------------ Absturz?
const RUNNING = "kaw:running";
let crash;
/** Endete der letzte Lauf dieser Welt, ohne dass sie ordentlich zuging? (Erst nach dem Laden der Welt fragen.) */
export function crashed() {
  if (crash === undefined) {
    crash = world.getDynamicProperty(RUNNING) === true;
    world.setDynamicProperty(RUNNING, true);
  }
  return crash;
}
/** Nur für Proben: tut, als wäre der letzte Lauf abgestürzt (oder nicht) */
export const pretendCrash = on => void (crash = on);
world.afterEvents.worldLoad.subscribe(() => void crashed());
system.beforeEvents.shutdown.subscribe(() => {
  flushAll();
  world.setDynamicProperty(RUNNING, false);
});
