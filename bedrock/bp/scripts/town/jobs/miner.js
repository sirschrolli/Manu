// Der Bergmann: steigt am Morgen in den Schacht, schlägt unten Gestein und Erz aus der Wand und bringt es herauf. Braucht die Baustelle Stein oder
// Metall, sucht er danach.
import { sound } from "../../core/fx.js";
import { face, go } from "../../core/mind.js";
import { gesture, hold, jobTasks } from "../citizens.js";
import { reach } from "../doorsteps.js";
import { planOf, spot } from "../plans.js";
import { dimensionOf, workplaceOf } from "../state.js";
import { material } from "../storage.js";
import { JOBS } from "../types.js";
import { lack } from "../work.js";
import { bagCount, carry, closing, deliver, haul, jobless, ticks } from "./goods.js";
import { dust } from "../work.js";

const LOAD = 16, FIND = 110;
const roll = n => Math.floor(Math.random() * n);

/** Ein Fund; `need`: [Holz, Stein, Metall], was der Baustelle fehlt. */
export function find(need = [0, 0, 0]) {
  const stone = need[1] > 0, metal = need[2] > 0;
  if ((stone || metal) && roll(5) < 2) return metal && (!stone || roll(2)) ? ["minecraft:raw_iron", 1] : ["minecraft:cobblestone", 3 + roll(3)];
  const r = roll(1000);
  if (r < 430) return ["minecraft:cobblestone", 2 + roll(3)];
  if (r < 680) return ["minecraft:coal", 1 + roll(2)];
  if (r < 800) return ["minecraft:raw_iron", 1];
  if (r < 880) return ["minecraft:raw_copper", 2];
  if (r < 930) return ["kingdomsatwar:carbon", 1];
  if (r < 960) return ["minecraft:raw_gold", 1];
  if (r < 975) return ["minecraft:lapis_lazuli", 2 + roll(3)];
  if (r < 990) return ["minecraft:redstone", 2 + roll(3)];
  return r < 996 ? ["kingdomsatwar:gemstone", 1] : ["minecraft:diamond", 1];
}
const lacking = town => (town.sites.length ? lack(town, town.sites[0]) : [0, 0, 0]);

jobTasks.miner = function* (body) {
  const { me, town, entity } = body, mine = workplaceOf(town, me), dimension = dimensionOf(town);
  if (!mine) return yield* jobless(body);
  body.idle = undefined;
  const p = planOf(mine), at = (name, fallback) => spot(mine, p.at[name] ?? fallback), top = at("shaft_top", [0, 1, 1]), bottom = at("shaft_bottom", [0, -11, 1]), entry = at("shaft_entry", [0, 1, 2]);
  const mates = town.people.filter(x => x.work === me.work), place = spot(mine, mates.indexOf(me) > 0 && p.marks.length ? p.marks[(mates.indexOf(me) - 1) % p.marks.length] : p.work ?? [0, -11, 1]);
  const below = () => entity.location.y < mine.at[1] - 3, middle = q => ({ x: q.x + 0.5, y: q.y, z: q.z + 0.5 });
  const need = () => Math.min(8, lacking(town)[1] + lacking(town)[2]), helps = id => (material(id)?.[0] > 0 && lacking(town)[material(id)[0]] > 0 ? material(id)[1] : 0);
  for (;;) {
    if (!below()) {
      if (yield* haul(body, need, helps)) continue;
      if (bagCount(me)) {
        yield* deliver(body);
        yield 10;
        continue;
      }
      if (closing(me, 1000)) {
        yield 60;                                                          // so kurz vor dem Feierabend steigt er nicht noch einmal hinab
        continue;
      }
      hold(body, undefined);
      yield* reach(body, middle(entry), { reach: 1.1, patience: 900 });
      yield* climb(body, top, bottom);
    }
    yield* go(body, middle(place), { reach: 0.9, wait: 40, patience: 400 });
    hold(body, JOBS.miner.tool);
    // die Wand vor ihm: im Plan nach vorn (−z)
    const front = spot(mine, [0, 0, -1]), wall = { x: place.x + front.x - mine.at[0], y: place.y, z: place.z + front.z - mine.at[2] };
    while (bagCount(me) < LOAD && !closing(me, 1000)) {
      face(entity, middle(wall));
      for (let i = 0; i < 8; i++) {
        gesture(entity, "work");
        sound(dimension, "hit.stone", wall, { volume: 0.6 });
        if (i % 2) dust(dimension, { ...wall, y: wall.y + 0.8 }, 1);
        yield ticks(body, FIND / 8);
      }
      const [id, n] = find(lacking(town));
      carry(me, id, n);
      sound(dimension, "dig.stone", wall, { volume: 0.7 });
    }
    hold(body, undefined);
    yield* go(body, middle(bottom), { reach: 0.9, wait: 40, patience: 300 });
    yield* climb(body, bottom, top);
    entity.teleport({ x: entry.x + 0.5, y: top.y, z: entry.z + 0.5 });
    yield 4;
  }
};

/** Die Leiter hinauf oder hinunter. */
function* climb(body, from, to) {
  const { entity } = body, step = to.y > from.y ? 0.18 : -0.18, x = to.x + 0.5, z = to.z + 0.5;
  let y = Math.max(Math.min(from.y, to.y), Math.min(Math.max(from.y, to.y), entity.location.y)), n = 0;
  while (Math.abs(to.y - y) > 0.18) {
    y += step;
    entity.clearVelocity();
    entity.teleport({ x, y, z });
    if (n++ % 6 === 0) sound(entity.dimension, "step.ladder", entity.location, { volume: 0.4 });
    yield 1;
  }
  entity.teleport({ x, y: to.y, z });
  yield 2;
}
