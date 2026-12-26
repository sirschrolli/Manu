// Der Bauplatz, ausgesucht, ohne einen Chunk zu laden: Wie hoch das Land überall sein wird, sagt der Weltsamen (climate.js). So lädt der Bauhof nur noch die
// Stelle, an der wirklich gebaut wird, und keine, die sich dann als See oder Steilhang herausstellt.
//
//   yield* plot(dimension, "realm_castle", { x, z, variant, far: 128, origin, taken, biomes })      // { x, z, y, cost, spread, wet } oder undefined
import { gateOf } from "./build.js";
import { landAt } from "./climate.js";
import { SITES } from "./generated/sites.js";
import { span } from "./spot.js";

const SEA = 62;
/** Die Zufahrt einer Burg, wie spot.js sie auf dem geladenen Land noch einmal prüft: nahe und ferne Stellen vor dem Tor (Blöcke hinaus) und so weit zur Seite */
const NEARBY = [6, 13], BEYOND = [20, 27], ASIDE = [-5, 5];
/** So viel darf sie kosten, sonst sucht spot.js sich lieber ein anderes Feld */
const PASSABLE = 14;
/** 0: eine Wiese auf Höhe des Hofs; See, Schlucht und Steilhang vor dem Tor kosten viel */
function* approach(dimension, x, z, gate, floor) {
  const strip = function* (outs) {
    const heights = [];
    let water = 0;
    for (const out of outs) for (const wide of ASIDE) {
      const land = yield* landAt(dimension, x + gate.x * (gate.out + out) + gate.z * wide, z + gate.z * (gate.out + out) + gate.x * wide);
      if (!land || land.y <= SEA) water++;
      heights.push(land?.y ?? floor);
    }
    const middle = heights.sort((a, b) => a - b).slice(1, -1).reduce((sum, y) => sum + y, 0) / (heights.length - 2);
    return { water: water / heights.length, steep: Math.max(0, Math.abs(middle - floor) - 4) * 2 };
  };
  const near = yield* strip(NEARBY);
  if (near.water > 0.4 || near.steep > PASSABLE) return 40;
  const far = yield* strip(BEYOND);
  return Math.max(near.water, far.water * 0.7) * 40 + Math.max(near.steep, far.steep * 0.7);
}

/** So viel freies Land (Blöcke) soll zwischen zwei Bauwerken liegen, wo es geht (Java: fünf Chunks), so nah dürfen sie sich höchstens kommen, und so viel kostet es */
export const ROOMY = 48;
const TIGHT = 8, CROWDED = 10;
const grown = (b, by) => ({ x0: b.x0 - by, z0: b.z0 - by, x1: b.x1 + by, z1: b.z1 + by }), meets = (a, b) => a.x0 <= b.x1 && a.x1 >= b.x0 && a.z0 <= b.z1 && a.z1 >= b.z0;
/** Neun Stellen rings um den Wunsch: die Mitte, vier Seiten, vier Ecken */
const AROUND = [[0, 0], [1, 0], [-1, 0], [0, 1], [0, -1], [0.7, 0.7], [-0.7, 0.7], [0.7, -0.7], [-0.7, -0.7]];

/**
 * Sucht ringsum den ebensten trockenen Platz. `far`: so weit weg vom Wunsch; `origin`: Kasten, in dem der Ursprung liegen muss; `allowed(x, z)`: darf er hier
 * liegen?; `taken`: Kästen anderer Bauwerke: dort darf nichts hineinragen, und lieber hält es noch mehr Abstand (ROOMY); `biomes`: am liebsten in einer dieser Landschaften;
 * `enough`: ab so geringen Kosten wird nicht weitergesucht. `cost` ist ungefähr der Höhenunterschied in Blöcken, dazu Zuschläge für Wasser, falsche Landschaft, schlechte
 * Zufahrt und den Umweg; `crowded`: was davon nur ein naher Nachbar ausmacht.
 * Jede Höhe kostet 4 ms: Darum liegt ein grobes Netz über der Gegend (etwa neun Stellen je Grundriss), und die Plätze, die geprüft werden, teilen es sich. Nach `most`
 * Höhen genügt ein brauchbarer Platz, nach dreimal so vielen ist Schluss.
 */
export function* plot(dimension, kind, { x, z, variant = 0, far = 96, origin, allowed = () => true, taken = [], biomes, enough, most = 60 }) {
  const size = span(SITES[kind].variants[variant]), wide = Math.max(size[2] - size[0], size[3] - size[1]), grid = Math.max(5, Math.round(wide / 3)), pace = Math.max(8, grid);
  enough ??= 2 + wide / 14;
  const homes = biomes && new Set(biomes), spots = [], never = taken.map(b => grown(b, TIGHT)), rather = taken.map(b => grown(b, ROOMY));
  for (let i = -Math.floor(far / pace); i <= far / pace; i++) for (let j = -Math.floor(far / pace); j <= far / pace; j++) spots.push([Math.round(x) + i * pace, Math.round(z) + j * pace, Math.hypot(i, j) * pace]);
  spots.sort((a, b) => a[2] - b[2]);
  // Liegt weit und breit fast alles unter Wasser, lohnt die Suche nicht
  if (far >= 96) {
    let dry = 0;
    for (const [i, j] of AROUND) {
      const land = yield* landAt(dimension, x + i * far * 0.7, z + j * far * 0.7);
      if (land && land.y > SEA) dry++;
    }
    if (dry < 2) return undefined;
  }
  const net = new Set(), up = v => Math.ceil(v / grid) * grid;
  let best;
  for (const [px, pz, away] of spots) {
    if (best && (best.cost <= away / 40 || (net.size >= (best.crowded ? 2 : 1) * most && best.wet <= 0.2 && best.cost <= 26))) break;
    if (net.size >= most * 3) break;
    if (origin && (px < origin.x0 || px > origin.x1 || pz < origin.z0 || pz > origin.z1) || !allowed(px, pz)) continue;
    const box = { x0: px + size[0], z0: pz + size[1], x1: px + size[2], z1: pz + size[3] };
    if (never.some(b => meets(b, box))) continue;
    const crowded = rather.some(b => meets(b, box)) ? CROWDED : 0;
    const heights = [], all = (Math.floor((box.x1 - up(box.x0)) / grid) + 1) * (Math.floor((box.z1 - up(box.z0)) / grid) + 1);
    let wet = 0, strange = 0, low = Infinity, high = -Infinity, hopeless = false;
    for (let gx = up(box.x0); gx <= box.x1 && !hopeless; gx += grid) {
      for (let gz = up(box.z0); gz <= box.z1 && !hopeless; gz += grid) {
        const land = yield* landAt(dimension, gx, gz);
        net.add(gx * 65536 + gz);
        if (!land || land.y <= SEA) wet++;
        if (homes && !homes.has(land?.biome)) strange++;
        const y = land?.y ?? SEA - 10;
        heights.push(y);
        [low, high] = [Math.min(low, y), Math.max(high, y)];
        // (schlechter als der beste bisher kann er nur noch werden: Die übrigen Höhen spart man sich)
        hopeless = best !== undefined && (wet / all) * 60 + (all < 16 ? high - low : 0) + away / 40 + crowded >= best.cost;
      }
    }
    if (hopeless) continue;
    if (!heights.length) continue;
    const n = heights.length;
    heights.sort((a, b) => a - b);
    // (einzelne Zacken gleicht das Ebnen aus)
    const cut = Math.floor(n / 16), spread = heights[n - 1 - cut] - heights[cut], y = heights[n >> 1];
    let cost = spread + (wet / n) * 60 + (strange / n) * 8 + away / 40 + crowded;
    if (kind === "realm_castle" && (!best || cost < best.cost)) {
      const spec = SITES[kind].variants[variant], way = yield* approach(dimension, px, pz, gateOf(spec), y);
      // (eine Stammburg zieht lieber um; ein kleineres Reich ginge unter: Dort ist es nur ein Nachteil)
      cost += !spec.info?.great ? Math.min(way, 16) / 2 : way > PASSABLE ? way + 24 : way;
    }
    if (!best || cost < best.cost) best = { x: px, z: pz, y: y + 1, cost, spread, wet: wet / n, crowded };
    if (cost <= enough + away / 40) break;
  }
  return best;
}
