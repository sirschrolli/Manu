// Setzt Bauwerke auf dem Server und vergleicht sie mit ihren Kacheln: Steht Block für Block da, was darin steht – auch gedreht, offen, beleuchtet, unter Wasser wie dort –, und fällt
// nichts ab? Jedes kommt an dieselbe Stelle über einer Wiese und wird danach ganz abgeräumt. (Die Kacheln selbst hält tools/vergleiche_java.py gegen die Java-Mod.)
import { world } from "@minecraft/server";
import { empty, raise } from "../../world/build.js";
import { SITES } from "../../world/generated/sites.js";
import { withLoaded } from "../../world/load.js";
import { work } from "../../world/pace.js";

const X = 2400, Y = 130, Z = 2400;
/** Was sich von selbst ändert: Gras wird unter Steinen zu Erde, Wasser fließt. */
const SAME = [/grass_block|dirt|podzol|mycelium/, /water|kelp/, /lava/, /cauldron/, /(sand|gravel|andesite|sandstone)$/];
/** Was nur in seinem eigenen Gelände hält – im Meer, an Höhlendecken, auf Endstein oder Wüstensand –, darf auf der Wiese der Probe abfallen. */
const HOMESICK = {
  sea: /anemone|tube_worms|glow_algae|sea_grape|seagrass|kelp|coral|moon_lily|reeds|sugar_cane|pickle|skull|cocoa|glow_lichen/,
  rock: /hanging_roots|dripstone|glow_lichen|sculk_vein|hanging_moss|grass|seeds|fern|bush|stick|eyeblossom|cluster|shard/,
  land: /chorus|cactus|ash_|soul_reeds|glimmer_vines|dry_grass|ladder|glow_lichen|sugar_cane|reeds/,
};
const wet = site => /^(seabed|water|coast)$/.test(site.ground);
const homesick = (site, id) => HOMESICK[wet(site) ? "sea" : site.ground === "rock" ? "rock" : "land"].test(id);
const short = id => String(id).replace(/^\w+:/, "");
/** Zustände, die das Spiel nach den Nachbarn richtet (am Rand liegt hier eine Wiese daneben und nicht das eigene Gelände), die von selbst weiterwachsen oder gerade etwas spüren */
const LIVING = /^(?:minecraft:connection_|wall_|pale_moss_carpet_side_|bamboo_|(?:moisturized_amount|tip|attached_bit|powered_bit|sculk_sensor_phase|trial_spawner_state|kaw:(?:north|east|south|west|post|tall|moisture))$)|age$/;
/** Blockarten ohne jeden Zustand */
const plain = new Set();

/** Welche Zustände hat der Block in der Welt anders als in der Kachel? */
function bent(want, now) {
  const id = want.type.id;
  if (plain.has(id)) return [];
  const wanted = want.getAllStates(), names = Object.keys(wanted);
  if (!names.length) {
    plain.add(id);
    return [];
  }
  const has = now.getAllStates();
  return names.filter(k => wanted[k] !== has[k] && !LIVING.test(k)).map(k => `${short(id)} ${short(k)} ${wanted[k]}→${has[k]}`);
}

/** Sammelt in `lost`, was fehlt oder ein anderer Block ist, in `turned`, was anders steht als in der Kachel: „was“ -> [wie oft, Stelle im Bauwerk]. */
function* compare(site, spec, dimension, lost, turned) {
  let n = 0;
  const note = (list, key, at) => {
    if (!list.has(key)) list.set(key, [0, at]);
    list.get(key)[0]++;
  };
  for (const [i, [a, b, c]] of spec.tiles.entries()) {
    const tile = world.structureManager.get(`kaw:${spec.name}_${i}`), { x: sx, y: sy, z: sz } = tile.size;
    for (let x = 0; x < sx; x++) {
      for (let y = 0; y < sy; y++) {
        for (let z = 0; z < sz; z++) {
          const wanted = tile.getBlockPermutation({ x, y, z }), want = wanted?.type.id;
          if (!want || want === "minecraft:air") continue;
          const block = dimension.getBlock({ x: X + a + x, y: Y + b + y, z: Z + c + z }), now = block?.typeId, at = [a + x, b + y, c + z];
          if (now === want) {
            for (const key of bent(wanted, block.permutation)) note(turned, key, at);
            if (tile.getIsWaterlogged({ x, y, z }) && !block.isWaterlogged) note(turned, `${short(want)} trocken`, at);
          } else if (!homesick(site, short(want)) && !SAME.some(kind => kind.test(want) && (kind.test(now) || short(want).includes("kelp")))) note(lost, `${short(want)}→${short(now)}`, at);
          if (++n % 200 === 0) yield;
        }
      }
    }
  }
  return n;
}

/** Ein Dorf steht aus Häusern zusammen (sie kommen nach den Wegen, darum zählen nur sie): [{ name, tiles }, …], bei allen anderen das Bauwerk selbst */
const pieces = spec => (spec.parts ? spec.parts.map((part, i) => ({ name: `${spec.name}/${part.n ?? i}`, tiles: part.tiles, floor: part.floor })).filter(part => part.floor !== undefined) : [spec]);
const boxOf = spec => (spec.parts ? [0, 1, 2, 3, 4, 5].map(i => Math[i < 3 ? "min" : "max"](...spec.parts.map(part => part.box[i]))) : spec.box);

/** Setzt die Bauwerke [Art, Spielart] nacheinander, vergleicht sie mit ihren Kacheln und räumt sie ganz ab. `reach`: So weit reichen sie von der Mitte aus. */
export async function verify(list, { ok, dimension, wait }, reach = 56) {
  let built = 0;
  await withLoaded(dimension, { x0: X - reach, z0: Z - reach, x1: X + reach, z1: Z + reach }, async () => {
    for (const [kind, variant] of list) {
      const spec = SITES[kind].variants[variant], [x0, y0, z0, x1, y1, z1] = boxOf(spec), high = Math.min(300, Y + y1 + 2), lawn = Math.min(90, reach - 11);
      await empty(dimension, { x: X + x0 - 3, y: Math.max(Y + y0, 60), z: Z + z0 - 3 }, { x: X + x1 + 3, y: high, z: Z + z1 + 3 });
      for (const [a, b] of [[-lawn, 0], [1, lawn]]) dimension.runCommand(`fill ${X + a} ${Y - 1} ${Z - lawn} ${X + b} ${Y - 1} ${Z + lawn} grass_block`);
      await raise(kind, { dimension, x: X, y: Y, z: Z, variant, level: false });
      await wait(15);
      const lost = new Map(), turned = new Map(), area = { location: { x: X + x0, y: Y + y0 - 3, z: Z + z0 }, volume: { x: x1 - x0 + 1, y: y1 - y0 + 6, z: z1 - z0 + 1 } };
      for (const piece of pieces(spec)) await work(compare(SITES[kind], piece, dimension, lost, turned), "Vergleich");
      const items = dimension.getEntities({ ...area, type: "minecraft:item" }).filter(e => !homesick(SITES[kind], short(e.getComponent("minecraft:item")?.itemStack.typeId ?? "")));
      built++;
      const total = list => [...list.values()].reduce((s, [n]) => s + n, 0), most = list => [...list].sort((p, q) => q[1][0] - p[1][0]).slice(0, 6).map(([k, [n, at]]) => `${n}× ${k} (${at})`).join(", ");
      const sum = total(lost), askew = total(turned);
      if (sum || askew || items.length) {
        const fell = [...new Set(items.map(e => short(e.getComponent("minecraft:item")?.itemStack.typeId)))].slice(0, 8).join(" ");
        console.warn(`[KAW] MESS ${kind}/${variant} ${spec.name}: ${sum} anders – ${most(lost)}; ${askew} anders gedreht – ${most(turned)}; ${items.length} Gegenstände: ${fell}`);
      }
      ok(sum <= 12 && askew <= 8 && items.length <= (spec.parts ? 12 : 6), `${kind}/${variant} (${spec.name}): ${sum} Blöcke anders, ${askew} anders gedreht (${most(turned)}), ${items.length} Gegenstände am Boden`);
      // Ganz abräumen: Der Nächste ist vielleicht kleiner, und was hier noch abfällt, zählt nicht für ihn. Aus einem Bauwerk vom Meer läuft das Wasser ringsum hinab und weit über
      // die Wiese; stünde es noch da, spülte es dem Nächsten die Blumen fort. (Wo ein Block unter Wasser stand, bleibt beim ersten Mal das Wasser zurück.)
      const rim = wet(SITES[kind]) ? 9 : 1, near = v => Math.max(-reach, Math.min(reach, v)), clear = () =>
        empty(dimension, { x: X + near(x0 - rim), y: Y + y0, z: Z + near(z0 - rim) }, { x: X + near(x1 + rim), y: high, z: Z + near(z1 + rim) });
      await clear();
      if (rim > 1) {
        await clear();
        for (const [a, b] of [[-lawn, 0], [1, lawn]]) dimension.runCommand(`fill ${X + a} ${Y} ${Z - lawn} ${X + b} ${Y + 1} ${Z + lawn} air`);
      }
      await wait(10);
      for (const e of dimension.getEntities({ location: { x: X, y: Y, z: Z }, maxDistance: 120 })) if (e.typeId !== "minecraft:player") e.remove();
    }
  }, "pflege");
  console.warn(`[KAW] MESS ${built} Bauwerke verglichen`);
  return built;
}

/** Alle Spielarten der Arten, die aus einem Stück bestehen */
export const everything = (kinds = Object.keys(SITES)) => kinds.filter(k => SITES[k]).flatMap(k => SITES[k].variants.map((spec, i) => [spec.tiles ? k : null, i])).filter(([k]) => k);
/** Alle Dörfer */
export const villages = () => Object.entries(SITES).flatMap(([kind, site]) => site.variants.map((spec, i) => [spec.parts ? kind : null, i])).filter(([kind]) => kind);
