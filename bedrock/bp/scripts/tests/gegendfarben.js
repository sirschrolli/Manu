// Gras und Laub der Schattenwelt und des Feenreichs tragen die Farbe ihrer Gegend (worlds/tint.js): neuer Boden, Pflanzen, Bäume, Bauwerke und was ein Spieler setzt.
import { probe } from "./lib/probe.js";
import { BlockPermutation, world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { withLoaded } from "../world/load.js";
import { work } from "../world/pace.js";
import { realmOf } from "../worlds/realms.js";
import { settled } from "../worlds/settle.js";
import { tint } from "../worlds/tint.js";

const LAND = "kaw:land";
const KINDS = { shadow: ["shadow_grass", "shadow_sprouts", "shadow_leaves"], fae: ["fae_grass", "fae_sprouts"] };

probe("gegendfarben", async ({ ok, equal, player, wait }) => {
  const { me } = await player({ mode: "Survival" });
  me.addEffect("resistance", 20000, { amplifier: 4 });
  for (const name of ["shadow", "fae"]) {
    const realm = realmOf(name), found = {}, plain = {}, wrong = [], started = Date.now();
    await ask("travel", { player: me, to: realm.id, at: { x: 40, y: 90, z: 40 } });
    const { x: mx, z: mz } = me.location, { dimension } = me;
    for (let i = 0; i < 90 && ![[100, 0], [-100, 0], [0, 100], [0, -100]].every(([a, b]) => settled(realm, mx + a, mz + b)); i++) await wait(20);
    // (Land, das eine andere Probe schon gebaut hat, muss er erst wieder ausrechnen: Bis dahin kennt „land“ die Gegend nicht)
    for (let i = 0, missing = 1; i < 80 && missing; i++) {
      missing = 0;
      for (let a = -120; a <= 120; a += 20) for (let c = -120; c <= 120; c += 20) if (!ask("land", { dimension: realm.id, x: mx + a, y: 90, z: mz + c })) missing++;
      if (missing) await wait(5);
    }
    await withLoaded(dimension, { x0: mx - 110, z0: mz - 110, x1: mx + 110, z1: mz + 110 }, async () => {
      for (let a = -108; a <= 108; a += 3) {
        for (let c = -108; c <= 108; c += 3) {
          let b = dimension.getTopmostBlock({ x: Math.floor(mx) + a, z: Math.floor(mz) + c });
          for (let down = 0; b && down < 12; down++, b = b.below()) {
            const kind = b.typeId.replace("kingdomsatwar:", "");
            if (!KINDS[name].includes(kind)) continue;
            const land = b.permutation.getState(LAND), { x, y, z } = b.location;
            if (!land) {
              plain[kind] = (plain[kind] ?? 0) + 1;
              continue;
            }
            const own = `${kind} ${realm.lands[land - 1]}`;
            found[own] = (found[own] ?? 0) + 1;
            // (an den Grenzen sind die Gegenden verzahnt, und eine Krone ragt hinüber: darum zählt auch, was acht Blöcke weiter liegt)
            if (![[0, 0], [8, 0], [-8, 0], [0, 8], [0, -8]].some(([p, q]) => ask("land", { dimension: realm.id, x: x + p, y, z: z + q }) === realm.lands[land - 1])) wrong.push(`${own} bei ${x} ${y} ${z}`);
          }
        }
        if (a % 9 === 0) await wait(1);
      }
    }, "probe");
    console.warn(`[KAW] ${name}: ${JSON.stringify(found)}; ohne Gegend ${JSON.stringify(plain)}; ${Date.now() - started} ms`);
    const all = Object.values(found).reduce((sum, n) => sum + n, 0), bare = Object.values(plain).reduce((sum, n) => sum + n, 0);
    ok(all > 100, `${name}: nur ${all} gefärbte Blöcke`);
    ok(bare <= all / 50, `${name}: ${bare} ohne Farbe neben ${all}`);
    ok(wrong.length <= all / 50, `${name}: ${wrong.length} in fremder Farbe: ${wrong.slice(0, 3)}`);
    // was danach entsteht: ein Bauwerk bringt sein Gras ohne Farbe mit
    // (Laub bzw. Gras: Sprossen fielen in der Luft gleich wieder ab)
    const at = { x: Math.floor(mx), y: 140, z: Math.floor(mz) }, kind = `kingdomsatwar:${name === "shadow" ? "shadow_leaves" : "fae_grass"}`, base = BlockPermutation.resolve(kind), dark = name === "shadow" ? base.withState("kaw:persistent", true) : base;
    dimension.setBlockPermutation(at, base);
    dimension.setBlockPermutation({ ...at, x: at.x + 1 }, dark);
    await work(tint(realm, dimension, { x0: at.x - 3, y0: 138, z0: at.z - 3, x1: at.x + 20, y1: 143, z1: at.z + 20 }), "probe");
    const want = realm.lands.indexOf(ask("land", { dimension: realm.id, ...at })) + 1, first = dimension.getBlock(at)?.permutation, second = dimension.getBlock({ ...at, x: at.x + 1 })?.permutation;
    ok(want > 0, `${name}: keine Gegend über ${at.x} ${at.z}`);
    equal([first?.getState(LAND), second?.getState(LAND)], [want, want], `${name}: nachträglich gefärbt`);
    if (name === "shadow") equal([first?.getState("kaw:persistent"), second?.getState("kaw:persistent")], [false, true], "gesetztes Laub bleibt gesetztes Laub");
    equal(ask("tinted", { dimension, at, permutation: base })?.getState(LAND), want, `${name}: was man setzt`);
    dimension.setBlockType(at, "minecraft:air"), dimension.setBlockType({ ...at, x: at.x + 1 }, "minecraft:air");
  }
  equal(ask("tinted", { dimension: world.getDimension("overworld"), at: { x: 0, y: 80, z: 0 }, permutation: BlockPermutation.resolve("kingdomsatwar:shadow_leaves") }), undefined, "in der Oberwelt bleibt sein Violett");
  me.teleport({ x: 0.5, y: 120, z: 0.5 }, { dimension: world.getDimension("overworld") });
}, { seconds: 400 });
