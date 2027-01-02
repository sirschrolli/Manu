// Probe: Ein Spieler reist durch alle eigenen Welten und hört dort, was hingehört. (Eigene Datei, weil jede Reise ihre Zeit braucht.)
import { GameMode, Player } from "@minecraft/server";
import { surroundings } from "../ambience/biomes.js";
import { playing } from "../ambience/music.js";
import { titleOf } from "../ambience/settings.js";
import { paint } from "../ambience/vault.js";
import { KEYS } from "../data/keys.js";
import { ask, on } from "../core/bus.js";
import { particleId, particlesAlive } from "../core/fx.js";
import { AIR } from "../data/air.js";
import { BIOMES, PROFILES } from "../data/ambience.js";
import { WORLDS } from "../data/music.js";
import { withLoaded } from "../world/load.js";
import { N, SIDE, STEP } from "../worlds/piece.js";
import { realmOf } from "../worlds/realms.js";
import { probe } from "./lib/probe.js";

const found = [];
on("biome_found", ({ player, id }) => found.push(`${player.id} ${id}`));
on("achievement", ({ player, id }) => found.push(`${player.id} ${id}`));

// Was in der Luft schwebt, bekommt jeder Spieler für sich. Gezählt wird, was das Spiel angenommen hat.
const floating = new Map();
const { spawnParticle } = Player.prototype;
Player.prototype.spawnParticle = function (id, ...rest) {
  const result = spawnParticle.call(this, id, ...rest);
  if (!floating.has(this.id)) floating.set(this.id, new Set());
  floating.get(this.id).add(id);
  return result;
};
/** Diese Gegenden besucht er eigens: Dort schweben Glühwürmchen und Sporen (die Feenfunken fliegen im ganzen Feenreich). */
const SIGHTS = { "kingdomsatwar:shadow_world": ["glimmer_meadows", "shadow_forest"] };
/** Der nächste Ort mitten in dieser Gegend – gerechnet, denn gebaut ist dort vielleicht noch nichts. */
async function seek(realm, from, land, wait) {
  const want = realm.lands.indexOf(land), around = [-2, 0, 2].flatMap(a => [-2, 0, 2].map(b => a * N + b));
  for (let r = 0; r < 8; r++) {
    for (let i = -r; i <= r; i++) {
      for (let j = -r; j <= r; j++) {
        if (Math.max(Math.abs(i), Math.abs(j)) !== r) continue;
        const shaping = realm.shape((Math.floor(from.x / SIDE) + i) * SIDE, (Math.floor(from.z / SIDE) + j) * SIDE);
        let step;
        do step = shaping.next(); while (!step.done);
        await wait(1);
        const { X, Z, land: lands, layers } = step.value;
        if (layers.length > 1) continue;                             // darüber treiben Inseln: Wer von oben kommt, stünde dort
        for (let a = 4; a < N - 4; a++) for (let b = 4; b < N - 4; b++) if (around.every(k => lands[a * N + b + k] === want)) return { x: X + a * STEP, y: from.y, z: Z + b * STEP };
      }
    }
  }
  return undefined;
}

/** Geht dorthin, wo diese Landschaft am nächsten liegt, und sieht nach, was dort um einen Spieler schwebt. */
async function breathe(id, me, { ok, equal, dimension, wait }) {
  const at = dimension.calculateClosestBiomeFromSeed({ x: 0, y: 64, z: 0 }, id, { boundingSize: { x: 4096, y: 128, z: 4096 } });
  if (!at) return void console.warn(`[KAW] LUFT ${id}: bei diesem Weltsamen nicht in der Nähe`);
  let x = Math.floor(at.x), z = Math.floor(at.z);
  // ein simulierter Spieler lädt nichts um sich
  await withLoaded(dimension, { x0: x - 32, z0: z - 32, x1: x + 32, z1: z + 32 }, async () => {
    // (die Suche rechnet grob: Genau dort kann schon ein Fluss sein)
    const ring = [0, 8, -8, 16, -16, 24, -24], there = (a, b) => dimension.getBiome({ x: x + a, y: dimension.getTopmostBlock({ x: x + a, z: z + b }).y + 1, z: z + b })?.id === id;
    const [dx, dz] = ring.flatMap(a => ring.map(b => [a, b])).sort((p, q) => Math.hypot(...p) - Math.hypot(...q)).find(([a, b]) => there(a, b)) ?? [0, 0];
    x += dx;
    z += dz;
    const top = dimension.getTopmostBlock({ x, z });
    me.teleport({ x: x + 0.5, y: top.y + 1, z: z + 0.5 });
    for (let i = 0; i < 30 && surroundings(me)?.biome !== id; i++) await wait(10);
    equal(surroundings(me)?.biome, id, `angekommen bei ${x} ${top.y} ${z} auf ${top.typeId}`);
    floating.set(me.id, new Set());
    const wanted = AIR[id].map(([name]) => particleId(name)), missing = () => wanted.filter(name => !floating.get(me.id).has(name));
    for (let i = 0; i < 15 && missing().length; i++) await wait(10);
    equal(missing(), [], `${id}: ${wanted} schwebt um einen wirklichen Spieler`);
    await wait(100);
    const alive = Math.round(particlesAlive(me));
    ok(alive > 1 && alive < 200, `${id}: nach fünf Sekunden leben ${alive} um ihn`);
    console.warn(`[KAW] LUFT ${id} (${x} ${top.y} ${z}, ${top.typeId}): ${[...floating.get(me.id)].join(", ")}; vor ihm leben ${alive}`);
  }, "probe");
  return undefined;
}

probe("Die Luft im Urhain", async test => {
  const { me } = await test.player(), home = me.location;
  me.setGameMode(GameMode.Creative);
  test.equal(AIR["kingdomsatwar:primeval_forest"].length, 2, "Sporen und Glühwürmchen");
  await breathe("kingdomsatwar:primeval_forest", me, test);
  me.teleport(home);
}, { seconds: 90 });

probe("Die Luft in Minecrafts Landschaften", async test => {
  const { me } = await test.player(), home = me.location;
  me.setGameMode(GameMode.Creative);
  const names = "roofed_forest swampland mangrove_swamp flower_forest meadow snowy_slopes grove jagged_peaks".split(" ").map(name => `minecraft:${name}`);
  test.equal(names.filter(name => !AIR[name]?.length), [], "überall schwebt etwas, wo es in Java schwebt (weiße Asche zeigt das Spiel selbst)");
  test.equal(["minecraft:plains", "minecraft:forest", "minecraft:mesa"].filter(name => AIR[name]), [], "und sonst nirgends");
  for (const name of ["roofed_forest", "swampland", "meadow", "grove"]) await breathe(`minecraft:${name}`, me, test);
  me.teleport(home);
}, { seconds: 240 });

probe("Klänge der eigenen Welten", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player();
  me.setGameMode(GameMode.Creative);
  await wait(70);                                                       // (die Heimat zählt nicht als Entdeckung: Erst muss der Held sie kennen, hero/level.js)
  for (const [to, { day }] of Object.entries(WORLDS).filter(([id]) => id.startsWith("kingdomsatwar:"))) {
    await ask("travel", { player: me, to }, undefined);
    let land;
    for (let i = 0; i < 40; i++) {
      land = me.dimension.id === to ? ask("land", { dimension: to, ...me.location }, undefined) : undefined;
      if (land && surroundings(me).biome === `kingdomsatwar:${land}` && surroundings(me).beds.size && playing(me) === day) break;
      await wait(10);
    }
    equal(ask("biome", { player: me }), `kingdomsatwar:${land}`, `${to}: Biom wie in Java`);
    const counted = what => found.some(entry => entry.startsWith(me.id) && entry.includes(what));
    for (let i = 0; i < 20 && !(counted(`:${land}`) && counted(`land_${land}`)); i++) await wait(10);
    ok(counted(`:${land}`) && counted(`land_${land}`), `${land}: weder entdeckt noch als Fortschritt gezählt (${found.filter(entry => entry.startsWith(me.id)).map(entry => entry.split(" ")[1])})`);
    if (/abyss|void|fae_realm|shadow_world/.test(to)) {
      // (im Nebel der Ankunft steht noch nichts am Himmel)
      for (let i = 0; i < 120 && ask("sight", { player: me }, 144) < 92; i++) await wait(10);
      const far = ask("sight", { player: me }, 144), all = [0, 1, 2, 3].map(i => {
        me.setRotation({ x: i > 2 ? -80 : 10, y: i * 120 });
        return paint(me);
      });
      ok(far < 92 || (all.every(n => n > (to.endsWith("abyss") ? 1 : 0)) && all.every(n => n < 24)), `${to}: Bilder am Himmel je Blickrichtung: ${all}, Sicht ${far}`);
      console.warn(`[KAW] HIMMEL ${to}: Bilder je Blickrichtung ${all}, Sicht ${far}`);
    }
    // (kam er unter einem Riesenpilz an, tritt er darunter hervor)
    if (surroundings(me).buried) {
      const { x, z } = me.location, top = me.dimension.getTopmostBlock({ x: Math.floor(x), z: Math.floor(z) });
      if (top) me.teleport({ x, y: top.y + 1, z });
      for (let i = 0; i < 20 && surroundings(me).buried; i++) await wait(10);
      for (let i = 0; i < 20 && !surroundings(me).beds.size; i++) await wait(10);
    }
    const s = surroundings(me), beds = [...s.beds.keys()], known = PROFILES[BIOMES[s.biome]]?.beds.map(([name]) => name) ?? [];
    equal([me.dimension.id, s.biome, playing(me)], [to, `kingdomsatwar:${land}`, day], `${to}: Es klingt nach der Gegend, in der er steht, und ihr Stück beginnt`);
    ok(KEYS.has(titleOf(me)), `${to}: „Jetzt läuft“ kennt den Titel nicht (${titleOf(me)})`);
    ok(beds.length && beds.every(bed => known.includes(bed)), `${to}: Teppiche „${beds}“, vorgesehen „${known}“ (draußen ${s.outdoor}, begraben ${s.buried}, unter Wasser ${s.under})`);
    // schwebt um ihn, was in dieser Gegend schweben soll?
    for (const sight of new Set([land, ...(SIGHTS[to] ?? [])])) {
      if (sight !== land) {
        const where = await seek(realmOf(to), me.location, sight, wait);
        if (!ok(where, `${to}: keine Gegend „${sight}“ gefunden`)) continue;
        await ask("travel", { player: me, to, at: where }, undefined);
        // der nächste ebene Platz kann schon jenseits der Grenze liegen
        if (ask("land", { dimension: to, ...me.location }, undefined) !== sight) me.teleport({ ...where, y: (me.dimension.getTopmostBlock(where)?.y ?? me.location.y) + 1 });
        for (let i = 0; i < 40 && surroundings(me).biome !== `kingdomsatwar:${sight}`; i++) await wait(10);
      }
      const here = surroundings(me).biome, wanted = (AIR[here] ?? []).map(([name]) => name).filter(name => name !== "underwater").map(particleId);
      equal(here, `kingdomsatwar:${sight}`, `${to}: angekommen in`);
      floating.set(me.id, new Set());
      const missing = () => wanted.filter(id => !floating.get(me.id).has(id));
      for (let i = 0; i < 15 && missing().length; i++) await wait(10);
      equal(missing(), [], `${sight}: Das soll dort schweben und tut es nicht`);
      console.warn(`[KAW] LUFT ${sight}: ${[...floating.get(me.id)].join(", ") || "nichts"} (vorgesehen: ${wanted.join(", ") || "nichts"}; vor ihm leben ${Math.round(particlesAlive(me))})`);
    }
  }
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { dimension });
  // (Ort und Musik sehen reihum nach, jedes in seinem Takt)
  for (let i = 0; i < 20 && (surroundings(me).dimension !== dimension.id || playing(me)); i++) await wait(10);
  equal([surroundings(me).dimension, playing(me)], [dimension.id, ""], "zurück in der Oberwelt ist beides vorbei");
}, { seconds: 480 });
