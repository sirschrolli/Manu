// Kommt alles vor, was die Fortschritte verlangen? (SAMEN=4711 --proben vorkommen … 1500) Auf dem Land dieses Startwerts wird jede Landschaft gesucht, jede Gegend der
// eigenen Welten und des Ends und jedes Bauwerk. Läuft nur, wenn man die Probe nennt.
import { BlockVolume, DimensionTypes, world } from "@minecraft/server";
import { LAIRS } from "../../ambience/land.js";
import { catalogue } from "../../progress/catalogue.js";
import { END_GROUNDS, END_LANDS, landInTheEnd } from "../../progress/watch.js";
import { withLoaded } from "../../world/load.js";
import { work } from "../../world/pace.js";
import { SITES, WORLDS } from "../../world/places.js";
import { nearest, prepareUnique } from "../../world/plan.js";
import { NONE, SIDE } from "../../worlds/piece.js";
import { REALMS } from "../../worlds/realms.js";
import { probe } from "../lib/probe.js";

const say = text => console.warn(`[KAW] VORKOMMEN ${text}`);
const wanted = kinds => [...new Set(catalogue().all.filter(entry => kinds.includes(entry.kind)).flatMap(entry => entry.list))];
const NETHER = /^minecraft:(hell|crimson_forest|warped_forest|soulsand_valley|basalt_deltas)$/, ENDS = new Set([...END_LANDS, ...Object.values(END_GROUNDS), "pearl_grove", "minecraft:the_end"]);
const far = at => Math.round(Math.hypot(at.x, at.z));

probe("Vorkommen", async ({ ok, player, wait }) => {
  await player({ mode: "Creative" });
  const lands = wanted(["l", "L"]), worlds = new Set(DimensionTypes.getAll().map(type => type.typeId.replace(/^\w+:/, "")).concat("the_nether")), regions = new Set(REALMS.flatMap(realm => realm.lands));

  // --- Landschaften des Erzeugers: in welcher Entfernung vom Ursprung liegt die nächste? (Wie weit, würfelt Minecraft: In Welt 29 sind sieben warme 6.000 bis 9.000 Blöcke fort)
  const missing = [], rows = [];
  for (const id of lands) {
    const name = id.replace("minecraft:", "");
    if (ENDS.has(id) || regions.has(id) || worlds.has(id) || Object.values(LAIRS).includes(id)) continue;
    const dimension = world.getDimension(NETHER.test(id) ? "nether" : "overworld"), biome = id.includes(":") ? id : `kingdomsatwar:${id}`;
    let best;
    const seek = (x, z, size, y) => {
      try {
        return dimension.calculateClosestBiomeFromSeed({ x, y, z }, biome, { boundingSize: { x: size, y: 128, z: size } });
      } catch (error) {
        return void say(`${biome}: ${error}`);
      }
    };
    // erst nah, dann weiter – und zuletzt ringsum in Kästen von 6400 Blöcken
    for (const [x, z, size] of [[0, 0, 3000], [0, 0, 6400], ...[[1, 0], [0, 1], [-1, 0], [0, -1], [1, 1], [-1, 1], [-1, -1], [1, -1]].map(([a, b]) => [a * 6400, b * 6400, 6400])]) {
      if (best !== undefined) break;
      for (const y of [64, -30]) {
        await wait(1);
        const at = seek(x, z, size, y);
        if (at && !(best <= far(at))) best = far(at);
      }
    }
    if (best === undefined) missing.push(name);
    else rows.push([name, best]);
  }
  rows.sort((a, b) => b[1] - a[1]);
  say(`Landschaften ${rows.map(([name, d]) => `${name} ${d}`).join(", ")}`);
  ok(!missing.length, `Landschaften, die es in 9600 Blöcken Umkreis nicht gibt: ${missing}`);

  // --- Zwei Wesen gibt es nur, wo ihr Block von selbst wächst: das Knarzen am Knarzherz, den Wärter am Kreischer
  const over = world.getDimension("overworld");
  for (const [biome, block, y, low, high] of [["minecraft:pale_garden", "minecraft:creaking_heart", 64, 48, 144], ["minecraft:deep_dark", "minecraft:sculk_shrieker", -30, -64, 16]]) {
    let found = 0, looked = 0;
    for (const [x0, z0] of [[0, 0], ...[[1, 1], [-1, 1], [1, -1], [-1, -1], [2, 0], [-2, 0], [0, 2], [0, -2], [2, 2], [-2, -2], [2, -2], [-2, 2]].map(([a, b]) => [a * 1800, b * 1800])]) {
      const at = found ? undefined : over.calculateClosestBiomeFromSeed({ x: x0, y, z: z0 }, biome, { boundingSize: { x: 3000, y: 128, z: 3000 } });
      if (!at) continue;
      looked++;
      // (die gefundene Stelle liegt am Rand: ein Stück weiter hinein, von wo die Suche kam, gesehen; Kreischer stehen in Nestern, viele Flecken haben keinen)
      const way = Math.hypot(at.x - x0, at.z - z0) || 1, x1 = Math.floor((at.x + (at.x - x0) / way * 32) / 16) * 16 - 32, z1 = Math.floor((at.z + (at.z - z0) / way * 32) / 16) * 16 - 32;
      await withLoaded(over, { x0: x1, z0: z1, x1: x1 + 79, z1: z1 + 79 }, async () => {
        for (let dx = 0; dx < 80; dx += 16) for (let dz = 0; dz < 80; dz += 16) for (let from = low; from < high; from += 16) {
          found += over.getBlocks(new BlockVolume({ x: x1 + dx, y: from, z: z1 + dz }, { x: x1 + dx + 15, y: from + 15, z: z1 + dz + 15 }), { includeTypes: [block] }, true).getCapacity();
        }
        await wait(1);
      });
    }
    say(`${block}: ${found} in 25 Chunks (${looked} Gegenden angesehen)`);
    ok(found > 0, `${biome}: nirgends ${block}`);
  }

  // --- Gegenden der eigenen Welten
  for (const realm of REALMS) {
    const seen = new Map(), want = realm.lands.filter(land => lands.includes(land));
    await work((function* () {
      for (let i = 0; i < 700 && want.some(land => !seen.has(land)); i++) {
        const r = 200 + 3000 * Math.sqrt(Math.random()), a = Math.random() * Math.PI * 2, X = Math.floor(Math.cos(a) * r / SIDE) * SIDE, Z = Math.floor(Math.sin(a) * r / SIDE) * SIDE, piece = yield* realm.shape(X, Z);
        const note = land => land && !(seen.get(land) <= far({ x: X, z: Z })) && seen.set(land, far({ x: X, z: Z }));
        for (const index of new Set(piece.land)) note(realm.lands[index]);
        if (piece.above !== undefined && piece.layers[1]) note(realm.lands[piece.above]);
        if (piece.layers[0]?.top.some(h => h !== NONE && h < realm.deep - 3)) note(realm.lands[realm.depths]);          // (sein Grund liegt so tief: Wer dort steht, ist in den Tiefen)
        yield;
      }
    })(), "Vorkommen");
    say(`${realm.name}: ${[...seen].map(([land, d]) => `${land} ${d}`).join(", ")}`);
    ok(want.every(land => seen.has(land)), `${realm.name}: Gegenden fehlen: ${want.filter(land => !seen.has(land))}`);
  }

  // --- jedes Bauwerk: Das nächste seiner Art, vom Ursprung seiner Welt aus
  await prepareUnique();
  const nowhere = [], places = [];
  for (const kind of wanted(["p", "P"])) {
    if (kind === "realm_tower") continue;                                  // der steht am Rand der Reiche, zu jeder Burg gehören welche (world/plan.js)
    const id = WORLDS[SITES[kind]?.world];
    if (!id) {
      nowhere.push(kind);
      continue;
    }
    // (manche Landschaft liegt weit draußen, und der erste Fleck davon kann schon vergeben sein: dann weiter, als ein Auftrag je suchte)
    const start = Date.now(), from = { x: 0, y: 64, z: 0 }, place = (await nearest(kind, world.getDimension(id), from)) ?? (await nearest(kind, world.getDimension(id), from, { reach: 8192 }));
    if (place) places.push([kind, far(place), Date.now() - start]);
    else nowhere.push(kind);
  }
  places.sort((a, b) => b[1] - a[1]);
  say(`Bauwerke ${places.map(([kind, d]) => `${kind} ${d}`).join(", ")}`);
  say(`längste Suchen ${[...places].sort((a, b) => b[2] - a[2]).slice(0, 8).map(([kind, , ms]) => `${kind} ${ms} ms`).join(", ")}`);
  ok(!nowhere.length, `Bauwerke, die niemand findet: ${nowhere}`);

  // --- die Gegenden des Ends verrät erst der Boden: von Insel zu Insel
  const end = world.getDimension("the_end"), left = new Set(lands.filter(land => ENDS.has(land) && land !== "minecraft:the_end")), ends = new Map();
  let looked = 0;
  for (let i = 0; i < 260 && left.size; i++) {
    const r = 1200 + i * 12, a = i * 2.399963, x = Math.round(Math.cos(a) * r), z = Math.round(Math.sin(a) * r);
    await withLoaded(end, { x0: x - 32, z0: z - 32, x1: x + 32, z1: z + 32 }, () => {
      for (const [dx, dz] of [[0, 0], [-12, -12], [12, 12], [-12, 12], [12, -12]]) {
        const top = end.getTopmostBlock({ x: x + dx, z: z + dz });
        if (!top) continue;
        looked++;
        const land = landInTheEnd(end, { x: x + dx, y: top.y + 1, z: z + dz });
        ends.set(land, (ends.get(land) ?? 0) + 1);
        left.delete(land);
      }
    });
  }
  say(`End, ${looked} Stellen: ${[...ends].map(([land, n]) => `${land} ×${n}`).join(", ")}`);
  ok(!left.size, `Gegenden des Ends, auf die niemand trifft: ${[...left]}`);
}, { seconds: 1400 });
