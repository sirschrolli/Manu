// Die Wilde Jagd (wie WildHunt in der Java-Mod): In Gewitternächten reitet der Wilde Jäger mit Geisterreitern und Meute über den Himmel – alle zehn
// Sekunden mit zwölf Prozent über jedem, der unter freiem Himmel steht, höchstens einmal je Nacht und Spieler, nie zwei nah beieinander. Ein Horn
// kündigt sie an: Wer sich duckt oder unter ein Dach geht, den übersieht sie.
import { Difficulty, system, world } from "@minecraft/server";
import { emit } from "../../core/bus.js";
import { afterDamage, measure, onDamage } from "../../core/damage.js";
import { sound } from "../../core/fx.js";
import { kind } from "../../core/kinds.js";
import { actionbar, t } from "../../core/text.js";
import { every, guard, later, report } from "../../core/time.js";
import { chance, dist, rand } from "../../core/vec.js";
import { day } from "../clock.js";
import { fighters, memory, narrate, overworldPlayers, remember } from "../frame.js";
import { isLoaded, underSky } from "../land.js";
import { isMonster } from "../../mobs/foes.js";
import { ground, Spirit } from "../spirit.js";
import { HOUND, Hunt, LORD, RIDER, storm, stormNight, Stray } from "./hunt.js";

const REACH = 56, HEIGHT = 20, CHANCE = 0.12;
const TOUGH = 1.25;
/** Kennung des Jägers -> Jagd */
const hunts = new Map();
export const allHunts = () => [...hunts.values()];
export const huntNear = (at, radius) => allHunts().some(hunt => !(hunt instanceof Stray) && hunt.lord.valid && dist(hunt.lord.at, at) < radius);
/** Spieler -> Nacht, in der sie ihn zuletzt gejagt hat */
const hunted = () => memory("wild_hunt", { nights: {} }).nights;

let clock;
function add(hunt) {
  hunts.set(hunt.lord.entity.id, hunt);
  clock ??= system.runInterval(guard("Wilde Jagd", () => {
    for (const [id, one] of hunts) {
      let on = false;
      try {
        on = one.tick();
      } catch (error) {
        report("Wilde Jagd", error);
        one.remove();
      }
      if (!on) hunts.delete(id);
    }
    if (!hunts.size) {
      system.clearRun(clock);
      clock = undefined;
      emit("wild_hunt", { phase: "end" });
    }
  }), 1);
  return hunt;
}

/** Eine Jagd zieht über diesen Spieler hinweg. */
export function startHunt(player) {
  const { dimension, location } = player, a = rand(0, Math.PI * 2), dir = { x: Math.cos(a), z: Math.sin(a) }, aside = rand(-5, 5);
  const over = { x: location.x - dir.z * aside, z: location.z + dir.x * aside };
  const y = Math.min(Math.max(location.y, ground(dimension, over.x, over.z)) + HEIGHT, dimension.heightRange.max - 8);
  // so weit weg, wie die Welt noch läuft (dahinter braucht das Gefolge Platz) – auch dort, wo der Ritt endet: Sonst bliebe die Jagd am Rand hängen und zöge nie vorüber
  for (const reach of [REACH, 44, 32, 20]) {
    if (!isLoaded(dimension, over.x - dir.x * (reach + 18), over.z - dir.z * (reach + 18)) || !isLoaded(dimension, over.x + dir.x * (reach + 6), over.z + dir.z * (reach + 6))) continue;
    const from = { x: over.x - dir.x * reach, y, z: over.z - dir.z * reach }, to = { x: over.x + dir.x * reach, y, z: over.z + dir.z * reach };
    let lord;
    try {
      lord = dimension.spawnEntity(LORD, from);
    } catch {
      continue;
    }
    const hunt = add(new Hunt(dimension, new Spirit(lord)));
    hunt.ride(from, to);
    const players = overworldPlayers().filter(near => dist(near.location, location) <= 96);
    for (const near of players) {
      hunted()[near.id] = day();
      actionbar(near, "§b", t("message.kingdomsatwar.wild_hunt.horn"));
      sound(dimension, "entity.wild_hunt.horn", { x: near.location.x - dir.x * 30, y: near.location.y + 16, z: near.location.z - dir.z * 30 }, { volume: 4, pitch: 0.95 });
    }
    remember();
    narrate(players, "wild_hunt", false);
    emit("wild_hunt", { phase: "start", player, players: [] });
    return hunt;
  }
  return undefined;
}
every(200, () => {
  if (storm.forced !== undefined || world.getDifficulty() === Difficulty.Peaceful || !stormNight()) return;
  for (const player of fighters()) {
    if (!underSky(player) || hunted()[player.id] === day() || huntNear(player.location, 160) || !chance(CHANCE)) continue;
    startHunt(player);
    return;
  }
}, "Wilde Jagd");

/** Steht an jedem, der aus dem Ei gerufen wurde: sein Platz. Damit ist er auch nach einem Neustart noch da; eine Jagd, die mit dem Sturm kam, ist dann vorbei. */
const HOME = "kaw:heim";
/** Aus dem Ei: Der Jäger schwebt an seinem Platz, bis ihm jemand nahe kommt. Reiter und Hunde schließen sich ihm an, wenn er in der Nähe ist – sonst jagen sie auf eigene Faust. */
function call(entity) {
  const { dimension, location: at, typeId } = entity, home = entity.getDynamicProperty(HOME) ?? { x: at.x, y: at.y, z: at.z }, spirit = new Spirit(entity);
  entity.setDynamicProperty(HOME, home);
  const lord = typeId !== LORD && allHunts().find(one => !(one instanceof Stray) && one.lord.valid && one.phase !== "leave" && one.dimension.id === dimension.id && dist(one.lord.at, at) < 48);
  if (lord) lord.adopt(spirit);
  else add(Object.assign(typeId === LORD ? new Hunt(dimension, spirit) : new Stray(dimension, spirit), { home }));
}
kind(LORD, {
  spawn: entity => hunts.has(entity.id) || call(entity),
  load: entity => hunts.has(entity.id) || (entity.getDynamicProperty(HOME) ? call(entity) : entity.remove()),
  die(entity, { damageSource }) {
    hunts.get(entity.id)?.fallen({ ...entity.location }, damageSource.damagingEntity);
  },
});
const owned = id => allHunts().some(hunt => [...hunt.riders, ...hunt.hounds].some(spirit => spirit.entity.id === id));
kind([RIDER, HOUND], {
  spawn: entity => owned(entity.id) || call(entity),
  load(entity) {
    if (owned(entity.id)) return;
    if (!entity.getDynamicProperty(HOME)) entity.remove();
    else later(20, () => entity.isValid && (owned(entity.id) || call(entity)), "Geist aus dem Ei");      // (sein Jäger wird vielleicht erst nach ihm geladen)
  },
});
// Die Härte wie in Java (rules/Hardness; der Jäger zählt dort als Mini-Boss): Er hält ein Viertel mehr aus und trifft jeden, der kein Monster ist, um 15 % härter
onDamage("Härte des Wilden Jägers", 30, hit => {
  if (hit.attacker?.typeId === LORD && !isMonster(hit.target)) hit.amount *= 1.15;
});
onDamage("Zähigkeit des Wilden Jägers", 210, hit => {
  if (hit.target.typeId === LORD) hit.amount /= TOUGH;
});
measure((target, amount) => (target.typeId === LORD ? amount * TOUGH : amount));
afterDamage("Wilde Jagd", hit => hunts.get(hit.target.id)?.struck(hit.attacker));
