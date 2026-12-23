// Die Lager der verschollenen Expedition (wie ExpeditionCamp in der Java-Mod; das Basislager steht mit den Bauwerken in der Welt): das Lager im Regen,
// das Lager in Eile, das letzte Lager – jedes ärmlicher als das vorige.
//   yield* CAMPS[n](site, soft, fill)      baut Lager n (2–4) auf dem geebneten Platz; `soft`: hier wächst Gras; `fill(truhe)`: legt hinein, was darin ist
import { t } from "../../core/text.js";

/** Ein Stück Leinwand; mit `torn` fehlen manche. */
const cloth = (site, x, y, z, torn, put) => (torn <= 0 || site.noise(x, y + 90, z) >= torn) && put(x, y, z);
/** Ein Zelt mit Satteldach in Richtung z, hinten zu, vorn offen: Leinwand aus Wolle, der Saum grün, im First eine Stange, an den Ecken Heringe. */
function* tent(site, cx, z0, z1, half, torn = 0) {
  for (let z = z0; z <= z1; z++) {
    const color = z === z0 || z === z1 || (z - z0) % 3 === 0 ? "green" : "white";
    for (const s of [-1, 1]) {
      const inward = s < 0 ? "east" : "west";
      cloth(site, cx + s * half, 0, z, torn * 0.4, (x, y) => site.set(x, y, z, `${color}_wool`));
      cloth(site, cx + s * half, 1, z, torn, (x, y) => site.stairs(x, y, z, `${color}_wool_stairs`, inward));
      for (let k = 1; k < half; k++) cloth(site, cx + s * (half - k), 1 + k, z, torn, (x, y) => site.stairs(x, y, z, `${color}_wool_stairs`, inward));
    }
    cloth(site, cx, 1 + half, z, torn * 0.6, (x, y) => site.slab(x, y, z, `${color}_wool_slab`));
    if (z === z0) {
      for (let u = 1 - half; u < half; u++) for (let h = 0; h <= half - Math.abs(u); h++) cloth(site, cx + u, h, z, torn, (x, y) => site.set(x, y, z, u === 0 ? "green_wool" : "white_wool"));
    }
    yield;
  }
  for (let z = z0 - 1; z <= z1 + 1; z++) site.log(cx, half, z, "stripped_spruce_log", "z");
  for (const s of [-1, 1]) for (const z of [z0, z1]) if (site.free(cx + s * (half + 1), 0, z)) site.set(cx + s * (half + 1), 0, z, "lever", { lever_direction: site.turn % 2 ? "up_north_south" : "up_east_west", open_bit: false });
}
/** Eine Schlafstelle aus Decken. */
function bedroll(site, x, z) {
  site.set(x, 0, z, "green_carpet");
  site.set(x, 0, z - 1, "white_carpet");
}
function cobwebs(site, x0, y0, z0, x1, y1, z1, share) {
  for (let x = x0; x <= x1; x++) for (let y = y0; y <= y1; y++) for (let z = z0; z <= z1; z++) if (site.free(x, y, z) && site.noise(x, y + 300, z) < share) site.set(x, y, z, "web");
}

/** Das Lager im Regen: ein Zelt steht, eines ist eingestürzt, ein Karren mit gebrochenem Rad, umgestürzte Fässer, Schlamm, Pfützen. */
function* rain(site, soft, fill) {
  if (soft) {
    for (let x = -7; x <= 7; x++) {
      for (let z = -7; z <= 7; z++) {
        const n = (site.noise(x >> 1, 61, z >> 1) + site.noise((x + 1) >> 1, 61, (z + 1) >> 1)) / 2;
        if (x * x + z * z <= 49 && n < 0.4) site.set(x, -1, z, n < 0.24 ? "mud" : "coarse_dirt");
      }
      yield;
    }
  }
  yield* tent(site, -2, -6, -3, 2, 0.08);
  bedroll(site, -2, -4);
  // vor dem Eingang ein Pfahl mit einer Laterne
  site.log(-5, 0, -2, "spruce_log", "y");
  site.set(-5, 1, -2, "spruce_fence");
  site.set(-5, 2, -2, "lantern", { hanging: false });
  yield;
  // das eingestürzte Zelt: die Leinwand liegt am Boden, darunter Falten, daneben die gebrochene Stange
  for (let x = 2; x <= 6; x++) {
    for (let z = -6; z <= -3; z++) {
      if ((x === 3 && z === -5) || (x === 5 && z === -4)) site.stairs(x, 0, z, "white_wool_stairs", "east");
      else site.set(x, 0, z, z === -5 ? "green_carpet" : "white_carpet");
    }
  }
  site.log(4, 0, -2, "spruce_log", "x");
  site.log(5, 0, -2, "spruce_log", "x");
  site.campfire(0, 0, 2);
  site.log(0, 0, 4, "spruce_log", "x");
  yield;
  // der Karren: ein Boden aus Brettern, ein Rad am Platz, das andere liegt daneben
  for (let x = -6; x <= -5; x++) for (let z = 1; z <= 3; z++) site.slab(x, 0, z, "spruce_slab", "top");
  site.set(-7, 0, 2, "grindstone", { attachment: "standing", direction: site.turn % 2 });
  site.set(-4, 0, 4, "dark_oak_trapdoor", { direction: 0, open_bit: false, upside_down_bit: false });
  site.barrel(-6, 1, 1, "up");
  site.barrel(3, 0, 2, "east");
  site.barrel(4, 0, 3, "up");
  if (soft) {
    for (const [x, z] of [[2, 0], [3, 0], [-3, 2], [6, 1]]) {
      if (!site.free(x, 0, z) || [[1, 0], [-1, 0], [0, 1], [0, -1]].some(([a, b]) => site.free(x + a, -1, z + b))) continue;
      site.set(x, -2, z, "mud");
      site.set(x, -1, z, "water");
    }
  }
  fill(site.chest(-2, 0, -1, "south"));
}

/** Das Lager in Eile: ein zerrissenes Zelt voller Spinnweben, die Gebeine eines Lasttiers halb im Boden mit seiner Packtruhe, ein Grab mit Schild. */
function* haste(site, soft, fill) {
  yield* tent(site, 0, -5, -2, 2, 0.35);
  site.set(-1, 0, -4, "green_carpet");
  cobwebs(site, -2, 1, -5, 2, 2, -2, 0.18);
  // eine Decke, draußen am Feuer liegen gelassen
  site.set(-2, 0, 2, "white_carpet");
  site.set(-2, 0, 3, "green_carpet");
  yield;
  // Rückgrat und Rippen, versetzt links und rechts
  for (let x = 3; x <= 6; x++) site.log(x, -1, 0, "bone_block", "y");
  for (const [x, z] of [[3, -1], [5, -1], [4, 1], [6, 1]]) site.log(x, -1, z, "bone_block", "z");
  site.set(7, 0, 0, "skeleton_skull", { facing_direction: 1 });
  fill(site.chest(4, 0, 2, "south"));
  // das Grab: ein Fleck grober Erde mit einer Mohnblume, am Kopf ein Pfahl mit dem Schild
  site.set(-4, -1, 1, "coarse_dirt");
  site.set(-4, -1, 2, "coarse_dirt");
  site.set(-4, 0, 0, "spruce_fence");
  site.sign(-4, 1, 0, "south", { rawtext: [t("sign.kingdomsatwar.expedition.grave.1"), { text: "\n" }, t("sign.kingdomsatwar.expedition.grave.2")] });
  site.set(-4, 0, 2, "poppy");
  site.campfire(0, 0, 3);
  site.barrel(2, 0, -1, "north");
}

/** Gehört diese Stelle zum Felsen? Ein Brocken, der sich mit der Höhe nach vorn neigt, mit etwas Unruhe am Rand. */
function inRock(site, x, y, z) {
  const front = -5 + 0.8 * Math.max(0, y);
  return (x / 6.5) ** 2 + (y / 5.5) ** 2 + ((z - front) / 4) ** 2 + (site.noise(x, y + 40, z) - 0.5) * 0.35 <= 1;
}
function rock(site, x, y, z) {
  const n = site.noise(x, y + 31, z);
  return n < 0.4 ? "stone" : n < 0.6 ? "andesite" : n < 0.8 ? "cobblestone" : "mossy_cobblestone";
}
/** Das letzte Lager: ein Felsbrocken, der sich über eine Höhlung neigt; darin Aldrics Gebeine, seine Decke, seine Truhe und kalte Kerzen. */
function* last(site, soft, fill) {
  for (let x = -7; x <= 7; x++) {
    for (let z = -10; z <= 2; z++) {
      let low;
      for (let y = -1; y <= 6; y++) {
        if (!inRock(site, x, y, z)) continue;
        low ??= y;
        const hollow = Math.abs(x) <= 2 && z >= -4 && z <= 1 && y >= 0 && y <= 2 && !(Math.abs(x) === 2 && y === 2 && z <= -3);
        if (hollow) continue;
        site.set(x, y, z, soft && y >= 1 && !inRock(site, x, y + 1, z) && site.noise(x, y + 13, z) < 0.6 ? "moss_block" : rock(site, x, y, z));
      }
      // bis zum Boden hinunter gefüllt
      for (let y = (low ?? -9) - 1; low !== undefined && y >= low - 6 && site.free(x, y, z); y--) site.set(x, y, z, rock(site, x, y, z));
    }
    yield;
  }
  for (let x = -2; x <= 2; x++) for (let z = -4; z <= 0; z++) site.set(x, -1, z, site.noise(x, 5, z) < 0.55 ? "coarse_dirt" : "gravel");
  site.set(-1, 0, -3, "skeleton_skull", { facing_direction: 1 });
  site.set(-1, 0, -2, "green_carpet");
  site.set(-1, 0, -1, "green_carpet");
  fill(site.chest(1, 0, -3, "south"));
  site.set(2, 0, -3, "candle", { candles: 2, lit: false });
  site.set(0, 0, -4, "candle", { candles: 0, lit: false });
  cobwebs(site, -2, 2, -4, 2, 2, -3, 0.35);
  site.campfire(0, 0, 3);
  site.set(-5, 0, 1, "mossy_cobblestone");
  site.slab(4, 0, 2, "cobblestone_slab");
  site.slab(-3, 0, 4, "normal_stone_slab");
  if (soft) site.set(3, 0, 4, "short_grass");
}

export const CAMPS = { 2: rain, 3: haste, 4: last };
/** So weit reicht ein Lager (halber Durchmesser des geebneten Platzes). */
export const RADIUS = { 2: 8, 3: 8, 4: 7 };
