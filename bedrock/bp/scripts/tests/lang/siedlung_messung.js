// Messung: Was sagt das Spiel über Land, das ein Spieler zwar geladen hat, das aber nicht mitläuft (Sichtweite größer als die Weite, in der die Welt lebt), und über Land, das gerade kommt oder
// geht? Je Abstand vom Spieler ein Stein mit einem Priester darauf; geschrieben wird, was sich ändert: L geladen (isChunkLoaded), B Block da, S seine Art stimmt, P Priester zu finden.
import { BlockVolume, ItemStack, system } from "@minecraft/server";
import { scout, villages } from "../../town/maptable.js";
import { tidings } from "../../town/news.js";
import { eagerly } from "../../world/climate.js";
import { withLoaded } from "../../world/load.js";
import { probe } from "../lib/probe.js";

const X = 12000, Y = 200, Z = 0, PRIEST = "kingdomsatwar:priest", SPOTS = [0, 24, 40, 56, 72, 88, 104, 120, 136, 152, 168];
const why = error => String(error?.constructor?.name ?? error).slice(0, 28);

probe("siedlung_messung", async ({ player, dimension, wait }) => {
  const { me } = await player({ mode: "Creative" }), say = text => console.warn(`[KAW] RAND ${text}`), spot = d => ({ x: X + d + 8, y: Y, z: Z + 8 }), above = d => ({ x: X + d + 8.5, y: Y + 1, z: Z + 8.5 });
  const look = d => {
    const at = spot(d);
    let out = "";
    try {
      out += dimension.isChunkLoaded(at) ? "L" : "-";
    } catch (error) {
      out += `(${why(error)})`;
    }
    try {
      const block = dimension.getBlock(at);
      out += block ? "B" : "-";
      if (block) {
        try {
          out += block.typeId === "minecraft:stone" ? "S" : `(${block.typeId})`;
        } catch (error) {
          out += `(${why(error)})`;
        }
        try {
          out += block.isAir ? "luft" : "";
        } catch (error) {
          out += `(luft: ${why(error)})`;
        }
      } else out += "-";
    } catch (error) {
      out += `(${why(error)})-`;
    }
    try {
      out += dimension.getEntities({ type: PRIEST, location: above(d), maxDistance: 6 }).length || "-";
    } catch (error) {
      out += `(${why(error)})`;
    }
    return out;
  };
  let before;
  const row = () => SPOTS.map(look).join(" ");
  const watch = async (name, ticks) => {
    before = undefined;
    for (let t = 0; t < ticks; t++) {
      const now = row();
      if (now !== before) say(`${name} ${t}: ${now}`);
      before = now;
      await wait(1);
    }
  };
  const deeds = name => {
    for (const d of SPOTS) {
      const out = [];
      const attempt = (what, fn) => {
        try {
          out.push(`${what}: ${fn()}`);
        } catch (error) {
          out.push(`${what}: ${why(error)}`);
        }
      };
      attempt("setzen", () => {
        const block = dimension.getBlock({ ...spot(d), y: Y - 3 });
        if (!block) return "kein Block";
        block.setType("minecraft:dirt");
        return dimension.getBlock({ ...spot(d), y: Y - 3 }).typeId;
      });
      attempt("füllen", () => dimension.fillBlocks(new BlockVolume({ ...spot(d), y: Y - 5 }, { ...spot(d), y: Y - 5 }), "minecraft:dirt", { ignoreChunkBoundErrors: true }).getCapacity());
      attempt("suchen", () => [...dimension.getBlocks(new BlockVolume(spot(d), spot(d)), { includeTypes: ["minecraft:stone"] }, true).getBlockLocationIterator()].length);
      attempt("hinlegen", () => !!dimension.spawnItem(new ItemStack("minecraft:stick"), above(d)).isValid);
      attempt("rufen", () => {
        const one = dimension.spawnEntity("minecraft:armor_stand", above(d));
        const { isValid } = one, found = dimension.getEntities({ type: "minecraft:armor_stand", location: above(d), maxDistance: 4 }).length;
        one.remove();
        return `${isValid}, gleich zu finden ${found}`;
      });
      attempt("oben", () => dimension.getTopmostBlock({ x: spot(d).x, z: spot(d).z })?.typeId);
      say(`${name} ${d}: ${look(d)} | ${out.join(" | ")}`);
    }
  };
  await withLoaded(dimension, { x0: X - 16, z0: Z - 16, x1: X + 200, z1: Z + 32 }, async () => {
    for (const d of SPOTS) {
      dimension.getBlock(spot(d)).setType("minecraft:stone");
      dimension.spawnEntity(PRIEST, above(d), { initialPersistence: true });
    }
    dimension.runCommand(`fill ${X + 7} ${Y} ${Z + 9} ${X + 9} ${Y} ${Z + 11} glass`);
    me.teleport({ x: X + 8.5, y: Y + 1, z: Z + 10.5 });
    await wait(60);
    say(`alles geladen: ${row()}`);
  }, "messung");
  await watch("er bleibt", 260);
  deeds("er bleibt");
  me.teleport({ x: 0.5, y: 120, z: 0.5 });
  await watch("er geht", 260);
  // er kommt zurück: Nur um ihn herum ist einen Augenblick lang geladen (simulierte Spieler brauchen das)
  await withLoaded(dimension, { x0: X, z0: Z, x1: X + 15, z1: Z + 15 }, async () => {
    me.teleport({ x: X + 8.5, y: Y + 1, z: Z + 10.5 });
    await watch("er kommt", 60);
  }, "messung");
  await watch("er ist da", 300);
  deeds("er ist da");
  // Nur ein Ladebereich (vier Chunks nach Osten), niemand sonst: Was ist gleich daneben?
  me.teleport({ x: 0.5, y: 120, z: 0.5 });
  await wait(100);
  await withLoaded(dimension, { x0: X, z0: Z, x1: X + 63, z1: Z + 31 }, async () => {
    await watch("Bereich", 120);
    deeds("Bereich");
    // vom letzten geladenen Block aus der Nachbar im entladenen Land
    for (const [what, fn] of [["east()", block => block.east()], ["offset", block => block.offset({ x: 1, y: 0, z: 0 })], ["getBlock", () => dimension.getBlock({ x: X + 64, y: Y, z: Z + 8 })], ["typeId", block => block.east()?.typeId]]) {
      try {
        const found = fn(dimension.getBlock({ x: X + 63, y: Y, z: Z + 8 }));
        say(`Nachbar ${what}: ${typeof found === "object" ? "Block" : found}`);
      } catch (error) {
        say(`Nachbar ${what}: wirft ${why(error)}`);
      }
    }
  }, "messung");
  // aufräumen
  await withLoaded(dimension, { x0: X - 16, z0: Z - 16, x1: X + 200, z1: Z + 32 }, async () => {
    await wait(40);
    for (const one of dimension.getEntities({ location: { x: X + 90, y: Y, z: Z }, maxDistance: 160 })) if (one.typeId !== "minecraft:player") one.remove();
    for (const d of SPOTS) for (const y of [Y, Y - 3, Y - 5]) dimension.getBlock({ ...spot(d), y })?.setType("minecraft:air");
    dimension.runCommand(`fill ${X + 7} ${Y} ${Z + 9} ${X + 9} ${Y} ${Z + 11} air`);
  }, "messung");
}, { seconds: 160 });

// Wie lange hört sich ein neuer Kartentisch um, und wie lange überlegt ein Reisender, ehe das Fenster kommt? Gemessen am 27.12. (1.26.71, Samen 7): ohne Eile 2457 Ticks für alle acht Richtungen,
// 404 für den Pilger, 295 für den Söldner.
probe("siedlung_suche", async ({ player, dimension, wait }) => {
  const { me } = await player(), say = text => console.warn(`[KAW] SUCHE ${text}`), at = { x: -9000, y: 70, z: 7000 };
  let start = system.currentTick, done = false;
  const all = eagerly(scout(dimension, at)).then(() => (done = true));
  while (!done && !villages(dimension, at).length) await wait(1);
  say(`Kartentisch: das erste Dorf nach ${system.currentTick - start} Ticks`);
  await all;
  say(`Kartentisch: alle nach ${system.currentTick - start} Ticks, ${villages(dimension, at).length} Dörfer`);
  for (const kind of ["pilgrim", "mercenary"]) {
    start = system.currentTick;
    const found = await eagerly(tidings(kind, me, { location: at, dimension }));
    say(`${kind}: ${system.currentTick - start} Ticks, Ziel ${JSON.stringify(found.goal)}`);
  }
}, { seconds: 150 });
