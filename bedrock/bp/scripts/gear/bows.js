// Sternenbogen, Reifbogen, Meteorarmbrust: Spannen und Zielen macht das Spiel, hier bekommt der Pfeil, was ihn besonders macht. Der Pfeil
// erscheint, bevor der Schuss gemeldet wird, und kennt schon seinen Schützen – daran erkennen wir, aus welcher Waffe er kam.
import { ItemStack, system, world } from "@minecraft/server";
import { answer } from "../core/bus.js";
import { stash } from "../core/coins.js";
import { onDamage } from "../core/damage.js";
import { guard, later } from "../core/time.js";
import { chill } from "../items/shots.js";
import { blast, meteorMark } from "./blades.js";
import { borrowed, isLent, lend, settle } from "./lent.js";
import { burn, creative, enchantment, eyes, fx, gear, inHand, isPlayer, short, snd } from "./lib.js";
import { adopt } from "./shots.js";
import { cool, cooling } from "./use.js";

const ARROWS = new Set(["minecraft:arrow", "kingdomsatwar:steel_arrow_shot", "kingdomsatwar:silver_arrow_shot", "kingdomsatwar:barbed_arrow_shot", "kingdomsatwar:fire_arrow_shot"]);
/** Kennung eines Pfeils der Mod -> { flame, crit } vom Bogen, der ihn schoss. Stärke und Schlag gelten in Java nur für Minecrafts eigene Pfeile (Marke `minecraft:arrows`). */
const stars = new Map();
/** Was ein Fächer dazugibt (Pfeilhagel, Mehrfachschuss), hebt niemand auf: Mit dieser Marke verschwindet es, wo es einschlägt (craft/enchant.js). Sonst würden aus einem Pfeil drei. */
const SPARE = "kaw_volley";

/** Der Sternenbogen tauscht den Pfeil gegen einen aus Sternenlicht: schwerelos, ein Drittel schneller; im Schleichen voll gespannt ein Netzpfeil. */
function starArrow(player, bow, arrow, v) {
  const { dimension } = player, speed = Math.hypot(v.x, v.y, v.z), full = speed > 2.8, faster = { x: v.x * 1.3, y: v.y * 1.3, z: v.z * 1.3 };
  let star;
  try {
    star = dimension.spawnEntity("kingdomsatwar:star_arrow", arrow.location);
  } catch {
    // Fehlt das Wesen, fliegt der gewöhnliche Pfeil eben schwerelos
    const flight = arrow.getComponent("minecraft:projectile");
    flight.gravity = 0;
    flight.shoot(faster);
    return;
  }
  if (arrow.hasTag(SPARE)) star.addTag(SPARE);
  arrow.remove();
  const web = full && player.isSneaking && cooling(player, bow) <= 0;
  if (web) {
    star.setProperty("kingdomsatwar:look", 1);
    cool(player, bow, 160);
    snd(dimension, "AMETHYST_BLOCK_RESONATE", player.location, 1, 1.4);
  }
  const flight = star.getComponent("minecraft:projectile");
  flight.owner = player;
  flight.shoot(faster);
  stars.set(star.id, { flame: enchantment(bow, "flame"), crit: full });
  snd(dimension, "AMETHYST_BLOCK_CHIME", player.location, 0.8, 1.6);
}

const BOWS = {
  star_bow: starArrow,
  rime_bow(player, bow, arrow) {
    const { dimension } = player;
    snd(dimension, "POWDER_SNOW_BREAK", player.location, 0.8, 1.4);
    fx(dimension, "SNOWFLAKE", { ...eyes(player), y: eyes(player).y - 0.2 }, 6, 0.2, 0.02);
    adopt(arrow, player, { stays: true, trail: at => fx(dimension, "SNOWFLAKE", at, 1, 0.05), strike: victim => chill(victim) });
  },
  meteor_crossbow(player, bow, arrow, v) {
    const { dimension } = player;
    arrow.getComponent("minecraft:projectile").shoot({ x: v.x * 1.2, y: v.y * 1.2, z: v.z * 1.2 });
    const land = (at, victim) => {
      blast(player, at, { damage: 2, radius: 2, push: 0.45, spare: victim });
      meteorMark(dimension, at, true);
    };
    adopt(arrow, player, {
      stays: true, trail: at => fx(dimension, "SMALL_FLAME", at, 2, 0.05, 0.01),
      strike(victim) {
        burn(victim, 5);
        land({ ...victim.location }, victim);
      },
      ground: at => land(at),
    });
  },
};
// ------------------------------------------------------------------------------------------- Die Pfeile der Mod auf Minecrafts Bogen und Armbrust
// Minecrafts Bogen spannt sich nur für Minecrafts Pfeile. Liegt ein Pfeil der Mod weiter vorn (zweite Hand, dann das Inventar der Reihe nach, wie in
// Java), fliegt trotzdem der: Der gewöhnliche kommt zurück. Hat jemand keinen gewöhnlichen dabei, borgt ihm lent.js einen.
const SHOTS = Object.fromEntries(["steel_arrow", "silver_arrow", "barbed_arrow", "fire_arrow"].map(name => [`kingdomsatwar:${name}`, `kingdomsatwar:${name}_shot`]));
const PLAIN = "minecraft:arrow";
lend(id => id in SHOTS);
/** Andere Themen geben weitere Pfeile dazu; `dress(pfeil, gegenstand)` macht zurecht, was dann fliegt. */
const dressing = new Map();
export function arrowKind(item, shot, dress) {
  SHOTS[item] = shot;
  dressing.set(item, dress);
}
/** Spieler -> { tick, shot, item }: Mehrfachschuss verbraucht nur einen Pfeil */
const volleys = new Map();
/** Welchen Pfeil sein letzter Schuss verbrauchte, wenn es einer der Mod war (fragt der Held, wenn er ihm einen zurückgibt). */
answer("shot_item", ({ player }) => {
  const last = volleys.get(player.id);
  return last && system.currentTick - last.tick < 3 ? last.item : undefined;
});
function ownArrow(player, bow, arrow, v) {
  const { dimension } = player, tick = system.currentTick, last = volleys.get(player.id), gift = arrow.hasTag(SPARE), more = last && (last.tick === tick || gift && tick - last.tick < 4);
  let { shot, item } = more ? last : {};
  if (!shot && gift) return;                                           // der erste war ein gewöhnlicher: Dann sind es die Zugaben auch
  if (!shot) {
    const place = gear(player), bag = player.getComponent("minecraft:inventory").container, off = place.getEquipment("Offhand");
    const all = [["Offhand", off], ...Array.from({ length: bag.size }, (_, i) => [i, bag.getItem(i)])].filter(([, stack]) => stack && !isLent(stack) && (stack.typeId === PLAIN || SHOTS[stack.typeId]));
    const [first] = all;
    if (!first || !SHOTS[first[1].typeId]) {
      if (borrowed(player, bow) && !first) arrow.addTag(SPARE);
      return;
    }
    item = first[1].typeId;
    shot = SHOTS[item];
    volleys.set(player.id, { tick, shot, item });
    if (!creative(player)) {
      const [slot, stack] = first, rest = stack.amount > 1 ? stack.clone() : undefined;
      if (rest) rest.amount -= 1;
      if (slot === "Offhand") place.setEquipment("Offhand", rest);
      else bag.setItem(slot, rest);
      if (!enchantment(bow, "infinity")) {
        const back = all.find(([, s]) => s.typeId === PLAIN)?.[1].clone() ?? new ItemStack(PLAIN);
        back.amount = 1;
        settle(player, bow, () => {
          const left = stash(bag, back);
          if (left) dimension.spawnItem(left, player.location);
        });
      }
    }
  }
  const ours = dimension.spawnEntity(shot, arrow.location), flight = ours.getComponent("minecraft:projectile");
  arrow.remove();
  if (more) ours.addTag(SPARE);
  dressing.get(item)?.(ours, item);
  flight.owner = player;
  flight.shoot(v);
  if (enchantment(bow, "flame") && !shot.includes("fire")) stars.set(ours.id, { flame: true });          // (der Brandpfeil brennt von selbst, und länger)
}

world.afterEvents.entitySpawn.subscribe(guard("Pfeil", ({ entity: arrow }) => {
  if (!arrow?.isValid || !ARROWS.has(arrow.typeId) || arrow.hasTag("kaw_spare")) return;      // (die des Pfeilhagels sind gewöhnliche)
  const player = arrow.getComponent("minecraft:projectile")?.owner;
  if (!isPlayer(player)) return;
  const bow = inHand(player), make = BOWS[short(bow?.typeId)] ?? (arrow.typeId === PLAIN && (bow?.typeId === "minecraft:bow" || bow?.typeId === "minecraft:crossbow") ? ownArrow : undefined);
  if (!make) return;
  const v = arrow.getVelocity();
  if (Math.hypot(v.x, v.y, v.z) > 0.05) return void make(player, bow, arrow, v);
  // Unsere eigenen Pfeile bekommen ihren Schwung erst nach dem Erscheinen
  later(1, () => arrow.isValid && player.isValid && make(player, bow, arrow, arrow.getVelocity()), "Pfeil");
}));

// Der volle Zug gilt auch für den Sternenpfeil, die Flamme des Bogens für alle Pfeile der Mod
onDamage("Sternenpfeil", 5, hit => {
  if (hit.projectile?.typeId === "kingdomsatwar:star_arrow" && stars.get(hit.projectile.id)?.crit) hit.amount += Math.random() * (hit.amount / 2 + 1);
});
world.afterEvents.projectileHitEntity.subscribe(guard("Sternenpfeil", event => {
  const from = stars.get(event.projectile?.id), victim = from?.flame && event.getEntityHit()?.entity;
  if (victim?.isValid) burn(victim, 5);
}));
world.afterEvents.playerLeave.subscribe(({ playerId }) => volleys.delete(playerId));
world.afterEvents.entityRemove.subscribe(({ removedEntityId: id }) => {
  if (stars.has(id)) later(2, () => stars.delete(id), "Sternenpfeil");          // der Treffer wird erst danach gemeldet
});
