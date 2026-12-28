// Was am Boden der eigenen Welten wächst (worlds/flora.js, craft/wild.js): Unter Bäumen beginnt kein Grüppchen (Java misst von oben, auf ihr Laub), auf freiem Boden steht genug.
import { BlockVolume } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { withLoaded } from "../world/load.js";
import { SIDE } from "../worlds/piece.js";
import { realmOf } from "../worlds/realms.js";
import { pieceNow, settled } from "../worlds/settle.js";
import { probe } from "./lib/probe.js";

const PLANTS = { shadow: ["shadow_sprouts", "moon_fern", "ghostcap", "moonflower", "star_blossom", "soul_berry_bush"], fae: ["fae_sprouts", "starlace", "lantern_mushroom", "bluebell", "fairy_rose"] };
const WILD = { shadow: ["shadow_tubers", "moon_squash_vine", "shadow_plum_bush"], fae: ["fae_berry_bush", "fae_almond_bush", "sugar_cap_patch"] };
const LEAVES = { shadow: ["shadow_leaves"], fae: ["glimmer_leaves", "rose_glimmer_leaves", "azure_glimmer_leaves"] };

probe("Bewuchs der eigenen Welten", async ({ ok, player, wait }) => {
  const { me } = await player({ mode: "Creative" }), home = { ...me.location }, from = me.dimension;
  for (const name of ["shadow", "fae"]) {
    const realm = realmOf(name), sum = {};
    // (verglichen wird, wie dicht es wächst: Wie viel Boden unter Kronen liegt, ist von Gegend zu Gegend verschieden)
    let pieces = 0, open = 0, shaded = 0, sun = 0, shade = 0;
    for (const [x0, z0] of [[40, 40], [900, -700], [-1300, 500]]) {
      await ask("travel", { player: me, to: realm.id, at: { x: x0, y: 90, z: z0 } });
      const { dimension } = me, X = Math.floor(me.location.x / SIDE) * SIDE, Z = Math.floor(me.location.z / SIDE) * SIDE;
      for (let i = 0; i < 90 && !settled(realm, X, Z); i++) await wait(20);
      await wait(60);
      await withLoaded(dimension, { x0: X, z0: Z, x1: X + SIDE - 1, z1: Z + SIDE - 1 }, async () => {
        const known = id => (dimension.getBlocks(new BlockVolume({ x: X, y: 60, z: Z }, { x: X, y: 60, z: Z }), { includeTypes: [`kingdomsatwar:${id}`] }, true), true);
        const all = [...PLANTS[name], ...WILD[name], ...LEAVES[name]].filter(id => {
          try {
            return known(id);
          } catch {
            return false;
          }
        });
        const land = pieceNow(realm, X / SIDE, Z / SIDE)?.layers[0].top ?? [];
        for (let x = X; x < X + SIDE; x += 16) for (let z = Z; z < Z + SIDE; z += 16) {
          for (let a = x; a < x + 16; a++) for (let b = z; b < z + 16; b++) {
            const floor = land[(a - X) * SIDE + b - Z];
            if (floor > realm.sea) (dimension.getTopmostBlock({ x: a, z: b })?.y ?? floor) > floor + 2 ? shade++ : sun++;
          }
          for (let y = 32; y < 240; y += 16) for (const id of all) {
            for (const at of dimension.getBlocks(new BlockVolume({ x, y, z }, { x: x + 15, y: y + 15, z: z + 15 }), { includeTypes: [`kingdomsatwar:${id}`] }, true).getBlockLocationIterator()) {
              sum[id] = (sum[id] ?? 0) + 1;
              if (!LEAVES[name].includes(id)) (dimension.getTopmostBlock({ x: at.x, z: at.z })?.y ?? at.y) > at.y + 1 ? shaded++ : open++;
            }
          }
          await wait(1);
        }
        pieces++;
      }, "probe");
    }
    const free = (100 * open) / Math.max(1, sun), under = (100 * shaded) / Math.max(1, shade);
    console.warn(`[KAW] BEWUCHS ${name}: ${pieces} Schollen, im Freien ${open} auf ${sun} Säulen (${free.toFixed(1)} %), unter einem Dach ${shaded} auf ${shade} (${under.toFixed(1)} %), ${JSON.stringify(sum)}`);
    ok(pieces === 3 && open > 100, `${name}: nur ${open} Pflanzen im Freien auf ${pieces} Schollen`);
    ok(under < free, `${name}: unter Bäumen wächst es dichter als im Freien (${under.toFixed(1)} zu ${free.toFixed(1)} je hundert Säulen)`);
  }
  me.teleport(home, { dimension: from });
}, { seconds: 400 });
