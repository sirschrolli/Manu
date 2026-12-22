// Dauerhafte Daten: JSON in den dynamischen Eigenschaften der Welt, eines Spielers oder eines Wesens. Eine Eigenschaft fasst nur gut 32.000
// Zeichen, darum liegen große Daten in mehreren Stücken (name, name#1, name#2 …).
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
    console.error(`[KAW] Gespeichertes ${key} ist beschädigt: ${error}`);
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

/**
 * Ein Buch der ganzen Welt, das im Speicher liegt und von selbst gesichert wird: `const towns = book("kaw:towns", () => ({}))`, dann
 * `towns.data` lesen und ändern und `towns.touch()` rufen.
 */
const books = [];
export function book(key, create) {
  const entry = {
    key,
    loaded: false,
    dirty: false,
    value: undefined,
    get data() {
      if (!this.loaded) {
        this.value = read(world, key, undefined) ?? create();
        this.loaded = true;
      }
      return this.value;
    },
    touch() {
      this.dirty = true;
    },
    save() {
      if (this.dirty) {
        this.dirty = false;
        write(world, key, this.value);
      }
    },
  };
  books.push(entry);
  return entry;
}

/** Dasselbe je Spieler: `const hero = playerBook("kaw:hero", () => ({ xp: 0 }))`, `hero.of(player)`, `hero.touch(player)`. */
const playerBooks = [];
export function playerBook(key, create) {
  const cache = new Map();
  const entry = {
    of(player) {
      let found = cache.get(player.id);
      if (!found) {
        found = { player, value: read(player, key, undefined) ?? create(player), dirty: false };
        cache.set(player.id, found);
      }
      found.player = player;
      return found.value;
    },
    touch(player) {
      const found = cache.get(player.id);
      if (found) found.dirty = true;
    },
    save(id) {
      for (const [playerId, found] of cache) {
        if (id && playerId !== id) continue;
        if (found.dirty && found.player.isValid) {
          found.dirty = false;
          write(found.player, key, found.value);
        }
      }
    },
    forget(id) {
      cache.delete(id);
    },
  };
  playerBooks.push(entry);
  return entry;
}

const saveAll = guard("Speichern", () => {
  books.forEach(entry => entry.save());
  playerBooks.forEach(entry => entry.save());
});
every(200, saveAll, "Speichern");
world.beforeEvents.playerLeave.subscribe(guard("Speichern beim Gehen", event => playerBooks.forEach(entry => entry.save(event.player.id))));
world.afterEvents.playerLeave.subscribe(event => playerBooks.forEach(entry => entry.forget(event.playerId)));
system.beforeEvents.shutdown.subscribe(saveAll);
