// Die Herberge im Dorf: In drei von fünf Dörfern steht eine, im Marktflecken immer, im Weiler und unter Vampiren nie. Das Dorf sucht sich dafür selbst einen
// ebenen Platz am Rand – gleich, wenn seine Leute einziehen, und nur, solange niemand zusieht – und baut sie nach dem Plan der eigenen Siedlung hin, die Tür
// zur Dorfmitte. Danach kehren abends Reisende ein (travelers.js), und jeder kann dort ein Zimmer nehmen (inn.js).
import { everyone } from "../core/everyone.js";
import { every, job, report } from "../core/time.js";
import { seen } from "../core/walk.js";
import { NotNow, withLoaded } from "../world/load.js";
import { PEOPLED, placesNear } from "../world/places.js";
import { dressOf } from "./dress.js";
import { bounds, designs, plan, spot } from "./plans.js";
import { isGrowth, isWet } from "./sites.js";
import { erect } from "./work.js";

const NEAR = 220, RIM = 14, STEP = 4, UNEVEN = 2, HOLD = 6;
/** Wie viele Dörfer eine haben (Proben setzen es auf 1). */
export const odds = { inn: 0.6 };
/** In jeder Bauweise steht sie im Kleid ihres Dorfs (dress.js). */
const STYLES = ["village_timber", "village_nordic", "village_clay", "village_stilt"];
/** Bauland: der Boden der Landschaften von Minecraft und unserer eigenen (kein Stein und kein Ton, daraus sind im Lehmdorf die Dächer) */
const SOIL = /^(minecraft:(grass_block|dirt|coarse_dirt|podzol|snow|mycelium|moss_block|sand|red_sand|mud|gravel)|kingdomsatwar:((cracked_)?red_earth|bone_sand|rust_rock|ash_block|cinder_soil|frozen_soil|peat|rubble|glowing_moss))$/;
let busy = false;

/** Der gewachsene Boden einer Säule: seine erste freie Lage; undefined: Wasser, ein Weg, etwas Gebautes oder nicht geladen. */
export function soil(dimension, x, z) {
  try {
    let block = dimension.getTopmostBlock({ x, z });
    for (let i = 0; i < 30 && block && (block.isAir || isGrowth(block.typeId)); i++) block = block.below(1);
    // (die Suche von oben sieht durch Wasser und Lava hindurch: Was darunter liegt, ist kein Bauland)
    const over = block?.above(1);
    return block && SOIL.test(block.typeId) && !isWet(over) && !over?.isLiquid ? block.y + 1 : undefined;
  } catch {
    return undefined;
  }
}
const front = (dx, dz) => (Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? 1 : 3) : dz > 0 ? 2 : 0);

/** Der beste Bauplatz: eben, nichts im Weg, nah an der Mitte (Generator). `rim`: so weit über den Rand des Dorfs hinaus, `uneven`: so viel Stufe darf sein. */
function* spotFor(place, d, style, rim = RIM, uneven = UNEVEN) {
  const { dimension, box, x: cx, z: cz } = place, heights = new Map(), door = plan("inn", d).door;
  const height = (x, z) => {
    const key = `${x},${z}`;
    if (!heights.has(key)) heights.set(key, soil(dimension, x, z));
    return heights.get(key);
  };
  let best, least = Infinity, looked = 0;
  for (let x = box.x0 - rim; x <= box.x1 + rim; x += STEP) {
    for (let z = box.z0 - rim; z <= box.z1 + rim; z += STEP) {
      const far = Math.hypot(x - cx, z - cz);
      if (far < 12 || far >= least) continue;
      if (++looked % 4 === 0) yield;
      const b = { type: "inn", d, r: front(cx - x, cz - z), at: [x, 0, z], plan: style }, entry = spot(b, door), y = height(entry.x, entry.z);
      if (y === undefined) continue;
      b.at[1] = y;
      const area = bounds(b);
      let fits = true, rough = 0;
      for (let i = area.x0 - 1; i <= area.x1 + 1 && fits; i += 3) {
        for (let k = area.z0 - 1; k <= area.z1 + 1 && fits; k += 3) {
          const ground = height(i, k);
          fits = ground !== undefined && Math.abs(ground - y) <= uneven;
          rough += fits ? Math.abs(ground - y) : 0;
        }
      }
      const score = far + rough * 0.4;
      if (fits && score < least) [best, least] = [b, score];
    }
  }
  return best;
}

/** Wo sie hinkommt: { type, d, r, at, plan } – undefined: Dieses Dorf hat keine (oder keinen Platz). Generator. */
function* choose(place) {
  const { info, data } = place, { designs: all, plan: style } = dressOf(place.kind, designs("inn")), d = all[Math.floor(Math.random() * all.length)];
  // (hier blieb sie stehen, als der Server anhielt oder ihr Land nicht kam: Da geht es weiter, statt daneben eine zweite anzufangen)
  if (data.site) return { type: "inn", d: data.site[4], r: data.site[3], at: data.site.slice(0, 3), plan: style };
  // (das erste Dorf der Welt verspricht ein Bett für die Nacht: story/first.js)
  const wanted = !info.vampire && (data.first || info.layout !== "weiler" && (info.layout === "marktflecken" || Math.random() < odds.inn));
  const b = wanted ? yield* spotFor(place, d, style) : undefined;
  return b ?? (data.first ? yield* spotFor(place, d, style, 30, 3) : undefined);      // im ersten Dorf muss eine stehen: weiter draußen, notfalls am sanften Hang
}
/** Rechnet nebenher und verspricht, was herauskam. */
const run = generator => new Promise((done, fail) => job((function* () {
  try {
    done(yield* generator);
  } catch (error) {
    fail(error);
  }
})(), "Herberge im Dorf"));

async function settle(place) {
  const { data, dimension } = place, b = await run(choose(place));
  if (b) {
    const middle = { x: b.at[0], y: b.at[1] + 2, z: b.at[2] }, { x0, z0, x1, z1 } = bounds(b), done = [...b.at, b.r, b.d];
    if (seen(dimension, middle, 40)) return;                              // es steht jemand davor: ein andermal
    data.site = done;
    place.save();
    // (wer vorbeireitet, ist gleich wieder fort: Bis sie steht, bleibt ihr Land geladen)
    const stands = await withLoaded(dimension, { x0: x0 - HOLD, z0: z0 - HOLD, x1: x1 + HOLD, z1: z1 + HOLD }, async () => {
      if (!(await run(erect(dimension, b)))) return false;
      // ein Stück Weg vor der Tür
      const door = spot(b, plan("inn", b.d).door), [dx, dz] = [[0, -1], [1, 0], [0, 1], [-1, 0]][b.r];
      for (let k = 0; k < 5; k++) {
        const ground = dimension.getBlock({ x: door.x + dx * k, y: door.y - 1, z: door.z + dz * k });
        if (ground?.typeId === "minecraft:grass_block" && (ground.above(1).isAir || isGrowth(ground.above(1).typeId))) ground.above(1).setType("minecraft:air"), ground.setType("minecraft:grass_path");
      }
      return true;
    }, "herberge");
    if (!stands) return;
    delete data.site;
    data.inn = done;
  } else data.inn = 0;
  place.save();
}

every(80, () => {
  if (busy) return;
  for (const player of everyone()) {
    if (!player.isValid || player.dimension.id !== "minecraft:overworld") continue;
    const place = placesNear(player.dimension, player.location, NEAR).find(one => STYLES.includes(one.kind) && one.entry.s === PEOPLED && one.data.inn === undefined);
    if (!place || ![[place.box.x0, place.box.z0], [place.box.x1, place.box.z1], [place.box.x0, place.box.z1], [place.box.x1, place.box.z0]].every(([x, z]) => place.dimension.isChunkLoaded({ x, y: place.y, z }))) continue;
    busy = true;
    settle(place).catch(error => error instanceof NotNow || report("Herberge im Dorf", error)).finally(() => (busy = false));
    return;
  }
}, "Herberge im Dorf");
