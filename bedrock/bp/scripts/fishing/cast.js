// Auswerfen, Warten, Biss, Anziehen – für alle Angeln, auch die von Minecraft. Der Schwimmer ist ein eigenes Wesen (kingdomsatwar:bobber): So treibt er
// auch auf Lava, in der Leere unter den Inseln und unter Wasser. Seine Schnur: line.js. Regeln: Java fishing/Fishing, FishingHookMixin.
import { system, world } from "@minecraft/server";
import { G } from "../data/craft_glyphs.js";
import { alive } from "../core/combat.js";
import { luck as heroLuck } from "../core/effects.js";
import { particle, sound } from "../core/fx.js";
import { kind } from "../core/kinds.js";
import { onUse } from "../core/press.js";
import { mountBelow } from "../core/riding.js";
import { raining, thundering } from "../core/sky.js";
import { stat } from "../core/stats.js";
import { actionbar, t } from "../core/text.js";
import { every, guard, report, soon } from "../core/time.js";
import { clamp, dist, rand, randInt } from "../core/vec.js";
import { setting } from "../hero/settings.js";
import { creative } from "../craft/bag.js";
import { magic, vanilla } from "../craft/pieces.js";
import { asPicture, justPlayed, lagOf, play, playing, quit, show, tag, wipe } from "../craft/play.js";
import { loaded } from "../craft/station.js";
import { fling } from "../mobs/strike.js";
import { land, wearRod } from "./catch.js";
import { drill, manners } from "./fight.js";
import { begin, end, lean, tell, tipOf } from "./line.js";
import { has } from "./log.js";
import { BAITS, haste, pickFish, rodPower, zoneBonus } from "./pick.js";
import { openWater, spotOf } from "./places.js";
import { fishName } from "./stack.js";

export const BOBBER = "kingdomsatwar:bobber";
const ours = id => /^kingdomsatwar:\w+_fishing_rod$/.test(id ?? "");
export const isRod = id => id === "minecraft:fishing_rod" || ours(id);
const DROP = 5, CLEAR = 24, FAR = 33;
/** Spieler -> { player, hook, rod, at, speed, state: fly|rest|held|wait|near|bite|fight, prey (was am Haken hängt), medium, deep, ticks … } */
const casts = new Map();
export const castOf = player => casts.get(player.id);
/** Nur für Proben: Beim nächsten Biss beißt diese Art. */
export const next = { species: undefined };

const equip = player => player.getComponent("minecraft:equippable");
/** Die Angel in der Hand: { hand, stack } */
export function rodOf(player) {
  for (const hand of ["Mainhand", "Offhand"]) {
    const stack = equip(player).getEquipment(hand);
    if (isRod(stack?.typeId)) return { hand, stack };
  }
  return undefined;
}
/** Der Köder: in der anderen Hand, sonst in der Schnellleiste (am Handy hat keiner die zweite Hand frei). */
function baitSlot(player) {
  const off = equip(player).getEquipmentSlot("Offhand");
  if (off.hasItem() && BAITS[off.typeId]) return off;
  const bag = player.getComponent("minecraft:inventory").container;
  for (let i = 0; i < 9; i++) {
    const slot = bag.getSlot(i);
    if (slot.hasItem() && BAITS[slot.typeId]) return slot;
  }
  return undefined;
}

// ------------------------------------------------------------------------------------------- Auswerfen und Einholen
export function useRod(player) {
  if (playing(player) || !alive(player)) return;
  const cast = casts.get(player.id);
  if (!cast) return throwHook(player);
  if (cast.state === "bite") return void fight(cast);
  if (cast.state === "fight") return;
  if (cast.state === "held") tug(cast);
  else if (cast.state === "rest") wearRod(cast, 2);                    // (vom Boden aufgelesen, wie in Minecraft)
  reelIn(cast);
}

function throwHook(player) {
  const rod = rodOf(player);
  if (!rod) return;
  const view = player.getViewDirection(), head = player.getHeadLocation(), at = { x: head.x + view.x * 0.5, y: head.y - 0.1, z: head.z + view.z * 0.5 };
  let hook;
  try {
    hook = player.dimension.spawnEntity(BOBBER, at);
  } catch {
    return;                                                             // eben fortgetragen: Das Land ringsum ist noch nicht da
  }
  hook.setRotation({ x: 0, y: 0 });
  // so weit wie die Angel von Minecraft: ein wenig nach oben, unter Wasser bremst es
  const speed = { x: view.x * 0.95 + rand(-0.02, 0.02), y: view.y * 0.95 + 0.22, z: view.z * 0.95 + rand(-0.02, 0.02) };
  const cast = { player, hook, rod: rod.stack.typeId, hand: rod.hand, dimension: player.dimension, at, speed, state: "fly", ticks: 0, dive: submerged(player) ? 0 : -1 };
  casts.set(player.id, cast);
  begin(cast);
  // er löst sich von der Rutenspitze, fliegt aber dahin, wohin man zielt
  const tip = tipOf(cast);
  cast.aside = { x: tip.x - at.x, y: tip.y - at.y, z: tip.z - at.z };
  sound(player.dimension, "entity.fishing_bobber.throw", head, { volume: 0.5, pitch: rand(0.4, 0.6) });
  loop();
}
const submerged = player => {
  const head = player.getHeadLocation();
  return /water$/.test(player.dimension.getBlock(head)?.typeId ?? "") && player.isInWater;
};

/** Holt den Haken ein: Er kommt an der Schnur zur Rutenspitze zurück. `gone`: Er ist einfach weg (Angler fort, Rute weggesteckt, zu weit). */
export function reelIn(cast, silent, gone = silent) {
  casts.delete(cast.player.id);
  if (cast.state === "fight") quit(cast.player);                      // ohne Haken kein Drill (einmal am Mausrad gedreht): Sonst zöge er ihn noch zu Ende und bekäme nichts dafür
  if (cast.hook.isValid) {
    if (!silent) sound(cast.dimension, "random.bow", cast.at, { volume: 0.3, pitch: 1.6 });
    if (!gone) {
      Object.assign(cast, { from: cast.at, back: 0 });
      cast.hook.setProperty("kingdomsatwar:state", 4);
      return void coming.add(cast);
    }
    cast.hook.remove();
  }
  end(cast);
}
/** Schwimmer auf dem Heimweg: in HOME Ticks, erst träge, dann schnell, in einem kleinen Bogen. */
const coming = new Set(), HOME = 8;
function comeHome(cast) {
  const { player, hook, from } = cast, f = ++cast.back / HOME;
  if (f < 1 && hook.isValid && player.isValid && player.dimension.id === cast.dimension.id) {
    const tip = tipOf(cast), e = f * f * (3 - 2 * f), at = { x: from.x + (tip.x - from.x) * e, y: from.y + (tip.y - from.y) * e + Math.sin(Math.PI * f) * 0.5, z: from.z + (tip.z - from.z) * e };
    hook.teleport(at, { rotation: { x: 0, y: 0 } });
    return tell(cast);
  }
  coming.delete(cast);
  if (hook.isValid) hook.remove();
  if (!casts.has(player.id)) end(cast);                               // wer schon wieder ausgeworfen hat, dessen Schnur ist noch draußen
  return undefined;
}

// ------------------------------------------------------------------------------------------- der Schwimmer
const WATER = /^minecraft:(flowing_)?water$/, LAVA = /^minecraft:(flowing_)?lava$/;
const wetPlants = /seagrass|kelp|bubble_column|coral/;
const mediumAt = block => (!block ? undefined : WATER.test(block.typeId) || wetPlants.test(block.typeId) || block.isWaterlogged ? "W" : LAVA.test(block.typeId) ? "L" : undefined);
const VOIDS = /the_end|void|abyss/;

/** Trägt ihn hier die Leere? Weit genug unter den Füßen, und unter ihm nichts als Luft. */
function overVoid(cast) {
  if (cast.speed.y >= 0 || cast.at.y > cast.player.location.y - DROP) return false;
  const { dimension, at } = cast, range = dimension.heightRange, bottom = VOIDS.test(dimension.id) ? Math.max(range.min, at.y - CLEAR) : range.min;
  for (let y = Math.floor(at.y); y >= bottom; y--) {
    const block = dimension.getBlock({ x: at.x, y, z: at.z });
    if (block && !block.isAir) return false;
  }
  return true;
}

function fly(cast) {
  const { dimension, speed } = cast;
  const block = dimension.getBlock({ x: cast.at.x, y: Math.max(dimension.heightRange.min, cast.at.y), z: cast.at.z }), medium = mediumAt(block);
  if (medium && !(cast.dive >= 0 && medium === "W")) {
    // zur Oberfläche: Der Schwimmer treibt oben auf
    let top = block;
    while (mediumAt(top.above()) === medium && top.y - block.y < 24) top = top.above();
    return settle(cast, medium, top.y + 0.88);
  }
  if (medium && ++cast.dive > 14) return settle(cast, "W", Math.floor(cast.at.y) + 0.5, true);       // ein Taucher: Er bleibt stehen, wo er ausläuft
  if (!medium && block && !block.isAir && !/grass$|flower|fern|snow_layer|torch/.test(block.typeId)) return void (cast.state = "rest");
  if (!medium && overVoid(cast)) return settle(cast, "V", Math.floor(cast.at.y) + 0.9);
  const drag = medium ? 0.8 : 0.93;
  speed.x *= drag;
  speed.y = speed.y * drag - (medium ? 0.005 : 0.045);
  speed.z *= drag;
  // in halben Schritten, damit er nicht durch Wände fliegt – und an niemandem vorbei
  const near = around(cast);
  for (let i = 0; i < 2; i++) {
    const prey = near.length ? near.find(entity => grazes(entity, cast.at, clamp((cast.ticks - 2) / 20, 0, 0.3))) : undefined;
    if (prey) return void Object.assign(cast, { state: "held", prey });
    const to = { x: cast.at.x + speed.x / 2, y: cast.at.y + speed.y / 2, z: cast.at.z + speed.z / 2 }, wall = to.y > dimension.heightRange.min ? dimension.getBlock(to) : undefined;
    if (wall && !wall.isAir && !mediumAt(wall) && !/grass$|flower|fern|snow_layer|torch|vine|web/.test(wall.typeId)) {
      speed.x *= -0.1;
      speed.z *= -0.1;
      if (wall.y < Math.floor(cast.at.y)) {
        if (!medium) return void (cast.state = "rest");                 // am Boden bleibt er liegen (Java: `onGround`)
        speed.y = 0;                                                    // (ein Taucher am Grund: Dort wartet er gleich auf Fische)
      }
      break;
    }
    cast.at = to;
  }
  return undefined;
}

// ------------------------------------------------------------------------------------------- an einem Wesen
// Wie bei der Angel von Minecraft (Java: FishingHook, `hookedIn`) hakt der fliegende Schwimmer an allem fest, was ein Geschoss träfe – Tiere, Monster, Mitspieler, Boote – und an dem, was am
// Boden liegt. Er bleibt daran hängen, wohin es auch läuft; wer dann einholt, reißt es zu sich heran.
/** Was keine Herzen hat und trotzdem am Haken hängen bleibt. */
const THINGS = /^minecraft:(\w*boat|\w*raft|\w*minecart|armor_stand|item)$/;
/** Wen er in diesem Tick streifen könnte: nie den Angler selbst, nie, worauf er sitzt oder was auf seiner Schulter sitzt. */
function around({ player, hook, dimension, at }) {
  const found = dimension.getEntities({ location: at, maxDistance: 4 });
  if (found.length < 2) return [];                                    // (der Schwimmer selbst ist immer dabei)
  const own = [player.id, hook.id, mountBelow(player)?.id, ...(player.getComponent("minecraft:rideable")?.getRiders() ?? []).map(rider => rider.id)];
  return found.filter(entity => !own.includes(entity.id) && (THINGS.test(entity.typeId)
    || !!entity.getComponent("minecraft:health") && alive(entity) && !entity.getComponent("minecraft:type_family")?.hasTypeFamily("inanimate")
      && !(entity.typeId === "minecraft:player" && entity.getGameMode() === "Spectator")));
}
/** Liegt die Stelle in ihm oder höchstens `margin` daneben? */
function grazes(entity, at, margin) {
  const { center: c, extent: e } = entity.getAABB();
  return Math.abs(at.x - c.x) <= e.x + margin && Math.abs(at.y - c.y) <= e.y + margin && Math.abs(at.z - c.z) <= e.z + margin;
}
/** Der Haken geht mit, wohin es läuft. Ist es fort (tot, in einer anderen Welt, aufgehoben), fällt er dort herab. */
function cling(cast) {
  const { prey } = cast;
  if (!alive(prey) || prey.dimension.id !== cast.dimension.id) return void Object.assign(cast, { state: "fly", prey: undefined, speed: { x: 0, y: 0, z: 0 }, ticks: 60 });
  const { x, y, z } = prey.location;
  cast.at = { x, y: y + prey.getAABB().extent.y * 1.6, z };
  cast.hook.teleport(cast.at, { rotation: { x: 0, y: 0 } });
}
/** Einholen reißt heran, was daran hängt: ein Zehntel der Entfernung je Tick, wie in Java (dort auch den Boss – unsere steuert ein Script, sie stehen fest). Das geht auf die Rute. */
function tug(cast) {
  const { player, prey, at } = cast, to = player.location, pull = { x: (to.x - at.x) * 0.1, y: (to.y - at.y) * 0.1, z: (to.z - at.z) * 0.1 };
  if (!prey.isValid) return;
  wearRod(cast, prey.typeId === "minecraft:item" ? 3 : 5);
  if (prey.typeId === "minecraft:player") return void fling(prey, pull.x, pull.y, pull.z);
  if (prey.getComponent("minecraft:type_family")?.hasTypeFamily("kaw_boss")) return;
  try {
    prey.applyImpulse(pull);
  } catch {
    // was sich nicht stoßen lässt, bleibt stehen
  }
}

function settle(cast, medium, y, deep = false) {
  Object.assign(cast, { medium, deep, state: "wait", at: { x: cast.at.x, y, z: cast.at.z } });
  splash(cast, 6);
  wait(cast);
}

/** Wie lange es dauert, bis der nächste Fisch kommt. */
function wait(cast) {
  const { player, dimension } = cast, rod = rodOf(player), spot = spotOf(dimension, cast.at, cast.medium, cast.deep), bait = baitSlot(player);
  const lure = vanilla(rod?.stack, "lure"), own = rodPower(cast.rod, placeOf(cast, spot)), rain = wetAt(cast);
  const short = haste(bait ? BAITS[bait.typeId].haste : 0, own.haste, 0.06 * lure, clamp(stat(player, "fishing_haste"), 0, 0.75));
  // („Köder“ kürzt die gewürfelte Zeit; bleibt nichts übrig, würfelt das Spiel neu)
  let ticks = 0;
  for (let i = 0; i < 40 && ticks <= 0; i++) ticks = randInt(100, 600) - 100 * lure;
  ticks = Math.max(20, ticks * (1 - short));
  // im Regen kommt er ein Viertel schneller, unter einem Dach nur halb so schnell (auch das letzte Stück heran)
  const pace = cast.medium !== "W" || cast.deep ? 1 : (rain ? 0.8 : 1) * (spot.sky ? 1 : 2);
  Object.assign(cast, { state: "wait", spot, pace, left: Math.max(20, Math.round(ticks * pace)), angle: rand(0, Math.PI * 2) });
  cast.hook.setProperty("kingdomsatwar:state", 1);
}
const dayTime = () => {
  const time = world.getTimeOfDay();
  return time < 12700 || time > 23200;
};
const placeOf = (cast, spot) => ({ medium: cast.medium, dark: cast.medium === "V" || (cast.medium === "W" && (!dayTime() || !spot.sky)), end: spot.realm === "end" || cast.medium === "V", sea: cast.medium === "W" && (cast.deep || spot.realm === "urmeer") });
/** Regnet es auf den Schwimmer? */
const wetAt = cast => cast.medium === "W" && !cast.deep && raining({ dimension: cast.dimension, location: cast.at });

const flat = (wide, high = 0) => ({ x: wide, y: high, z: wide });
/** Es spritzt: Wasser, Glut oder Leerenstaub (D: tief unter Wasser nur Bläschen) – je Wolke [Teilchen, Anzahl, Streuung, Tempo, Höhe]. Regeln: Java Fishing.burst. */
const BURST = {
  D: n => [["bubble", n * 2, 0.3, 0.15], ["bubble_column_up", n / 2, flat(0.2, 0.1), 0.05]],
  W: n => [["splash", n * 2, flat(0.25, 0.05), 0.1], ["bubble", n, flat(0.2, 0.05), 0.1, -0.2], ["fishing", n / 2, flat(0.25), 0.15]],
  L: n => [["lava", Math.max(2, n / 3), flat(0.2, 0.05), 0], ["flame", n, flat(0.2, 0.1), 0.03], ["smoke", n / 2, flat(0.2, 0.1), 0.01, 0.2]],
  V: n => [["reverse_portal", n * 2, 0.2, 0.05], ["end_rod", n / 2, 0.15, 0.04]],
};
/** … während der Fisch am Haken zerrt (fightFx). */
const TUG = { D: [["bubble", 3, 0.15, 0.08]], W: [["splash", 2, flat(0.08), 0.05], ["fishing", 1, flat(0.1), 0.1]], L: [["small_flame", 1, 0.05, 0.01]], V: [["reverse_portal", 2, 0.08, 0.02]] };
/** … und die Spur, in der er herankommt (foreignFx). */
const TRAIL = { D: [["bubble", 2, 0.08, 0.02]], W: [["fishing", 1, flat(0.04), 0], ["bubble", 1, flat(0.05), 0, -0.1]], L: [["small_flame", 1, flat(0.03), 0]], V: [["portal", 2, 0.03, 0, -0.3]] };
const NOISE = { D: "bubble.pop", W: "entity.generic.splash", L: "bucket.empty_lava", V: "chime.amethyst_block" }, SWIM = { D: "FISH_SWIM", W: "FISH_SWIM", L: "LAVA_POP", V: "AMETHYST_BLOCK_CHIME" };
const mediumOf = cast => (cast.deep ? "D" : cast.medium);
const clouds = (dimension, at, all) => {
  for (const [name, count, spread, speed, high = 0] of all) particle(dimension, name, high ? { ...at, y: at.y + high } : at, { count: Math.max(1, Math.round(count)), spread, speed });
};
/** So klingt der Biss (biteSound; `p`: ein Zufall um null) … */
const BITE = {
  D: p => [["BUBBLE_COLUMN_UPWARDS_INSIDE", 0.7, 0.9 + p / 2], ["mob.fishing_bobber.splash", 0.4, 0.55 + p / 2]], W: p => [["mob.fishing_bobber.splash", 0.7, 1 + p]],
  L: p => [["BUCKET_FILL_LAVA", 0.5, 1.1 + p / 2], ["LAVA_POP", 0.8, 1 + p]], V: p => [["AMETHYST_BLOCK_RESONATE", 0.9, 1.3 + p / 2]],
};
/** … und so, wenn der Fisch gelandet oder entkommen ist (splashSound). */
const OUT = { D: "mob.fishing_bobber.splash", W: "mob.fishing_bobber.splash", L: "BUCKET_EMPTY_LAVA", V: "CHORUS_FRUIT_TELEPORT" };
function splash(cast, count, sounds = [[NOISE[mediumOf(cast)], 0.4, rand(0.9, 1.2)]]) {
  clouds(cast.dimension, { ...cast.at, y: cast.at.y + 0.1 }, BURST[mediumOf(cast)](count));
  for (const [name, volume, pitch] of sounds) sound(cast.dimension, name, cast.at, { volume, pitch });
}
/** Während er wartet, regt sich hin und wieder etwas in der Nähe. */
function stir(cast) {
  if (cast.deep || Math.random() > 1 / 24) return;
  const a = rand(0, Math.PI * 2), far = rand(2.5, 6), at = { x: cast.at.x + Math.sin(a) * far, y: cast.at.y + 0.1, z: cast.at.z + Math.cos(a) * far };
  if (cast.medium !== "V" && mediumAt(loaded(cast.dimension.id, { ...at, y: at.y - 0.4 })) !== cast.medium) return;
  clouds(cast.dimension, at, { W: [["splash", randInt(2, 3), flat(0.1), 0]], L: [["lava", 1, 0, 0]], V: [["reverse_portal", 3, 0.1, 0.01]] }[cast.medium]);
}

function step(cast) {
  const { player, hook } = cast;
  if (!player.isValid || !hook.isValid || !alive(player) || player.dimension.id !== cast.dimension.id || dist(player.location, cast.at) > FAR || !isRod(equip(player).getEquipment(cast.hand)?.typeId)) {
    return reelIn(cast, true);
  }
  cast.ticks++;
  if (cast.state === "fly") {
    fly(cast);
    if (cast.ticks > 200 || cast.at.y < cast.dimension.heightRange.min + 1) return reelIn(cast, true);
    const { aside } = cast, left = cast.state === "fly" ? 0.8 ** cast.ticks : 0;
    hook.teleport({ x: cast.at.x + aside.x * left, y: cast.at.y + aside.y * left, z: cast.at.z + aside.z * left }, { rotation: { x: 0, y: 0 } });
  } else if (cast.state === "held") cling(cast);
  else if (cast.state === "rest") {
    if ((cast.lain = (cast.lain ?? 0) + 1) > 1200) return reelIn(cast, true);       // nach einer Minute im Gras ist er fort
  } else if (cast.state === "wait") {
    if (--cast.left <= 0) Object.assign(cast, { state: "near", left: Math.round(randInt(20, 80) * cast.pace) });
    else stir(cast);
  } else if (cast.state === "near") {
    // eine Spur zieht auf den Schwimmer zu
    if (cast.ticks % 2 === 0) {
      cast.angle += rand(-0.15, 0.15);
      const far = cast.left / cast.pace * 0.1, at = { x: cast.at.x + Math.sin(cast.angle) * far, y: cast.at.y + (cast.medium === "W" ? 0.05 : 0.12), z: cast.at.z + Math.cos(cast.angle) * far };
      clouds(cast.dimension, at, TRAIL[mediumOf(cast)]);
      if (cast.medium !== "W" && Math.random() < 0.3) particle(cast.dimension, cast.medium === "L" ? "lava" : "end_rod", at);
    }
    if (--cast.left <= 0) bite(cast);
  } else if (cast.state === "bite" && --cast.left <= 0) {
    actionbar(player, "§7", t("kaw.fish.missed"));
    wait(cast);
  }
  lean(cast);
  if (cast.ticks % 2 === 0) tell(cast);
  return undefined;
}

function bite(cast) {
  cast.state = "bite";
  cast.left = randInt(20, 40) + Math.round(lagOf(cast.player));       // so lange wie bei Minecraft, dazu der Weg zum Gerät und zurück
  cast.hook.setProperty("kingdomsatwar:state", 2);
  splash(cast, 14, BITE[mediumOf(cast)](rand(-0.2, 0.2)));
  cast.player.playSound("note.pling", { volume: 0.5, pitch: 1.6 });
  actionbar(cast.player, G.bite, " §6§l", t("kaw.fish.bite"), "§r ", G.bite);
}

// ------------------------------------------------------------------------------------------- der Drill
async function fight(cast) {
  const { player, dimension, spot, medium } = cast, rod = rodOf(player), power = rodPower(cast.rod, placeOf(cast, spot)), bait = baitSlot(player), rain = wetAt(cast);
  const luck = Math.max(0, vanilla(rod?.stack, "luck_of_the_sea") + Math.round(heroLuck(player) + stat(player, "fishing_luck")) + power.luck);
  cast.state = "fight";
  cast.hook.setProperty("kingdomsatwar:state", 3);
  // Kram: nur im Wasser, rund jeder zehnte Fang – mit Glück und Köder seltener
  if (!next.species && medium === "W" && Math.random() < Math.max(0.02, 0.1 - 0.02 * luck) * (bait ? 0.5 : 1)) {
    land({ cast, junk: true, luck });
    return reelIn(cast, true, false);
  }
  const sky = { day: dayTime(), fixed: spot.realm !== "overworld", rain, thunder: rain && thundering() };
  const fish = next.species ?? pickFish(spot, sky, luck, bait?.typeId);
  next.species = undefined;
  if (!fish) {
    actionbar(player, "§7", t("kaw.fish.nothing"));
    return reelIn(cast);
  }
  if (bait && !creative(player)) {
    if (bait.amount > 1) bait.amount -= 1;
    else bait.setItem(undefined);
  }
  const chest = (medium !== "W" || cast.deep || openWater(dimension, cast.at)) && Math.random() < Math.min(0.45, 0.1 + 0.05 * luck);
  const known = has(player, fish.id);
  const result = await play(player, drill(fish, {
    bonus: zoneBonus(luck, magic(rod?.stack, "angler"), power.zone, stat(player, "fishing_zone")), chest, grips: stack => ours(stack?.typeId),
    name: known ? fishName(fish.id) : t(`kaw.fish.unknown.${fish.rarity}`), known, medium, manner: manners(setting(player, "games"), lagOf(player)),
    scene(me) {
      if (!cast.hook.isValid) return;
      const a = rand(0, Math.PI * 2), at = { x: cast.at.x + Math.cos(a) * 0.35, y: cast.at.y + 0.15, z: cast.at.z + Math.sin(a) * 0.35 };
      clouds(dimension, at, TUG[mediumOf(cast)]);
      if (medium === "L" && Math.random() < 0.25) particle(dimension, "lava", at);
      if (me.t % 16 === 0) sound(dimension, SWIM[mediumOf(cast)], cast.at, { volume: medium === "W" ? 0.5 : 0.35, pitch: rand(0.8, 1.3) });
    },
  }), { at: player.location, reach: 5, keep: true });
  if (!casts.has(player.id) || !cast.hook.isValid) return void wipe(player);
  if (!result?.success) {
    splash(cast, 10, [[OUT[mediumOf(cast)], 0.35, 0.7]]);
    if (result) escaped(player, result.marks);
    return wait(cast);                                                // der Haken bleibt draußen und wartet auf den nächsten
  }
  const caught = land({ cast, fish, perfect: result.perfect, chest: result.chest, luck });
  splash(cast, 16, [[OUT[mediumOf(cast)], 0.6, 1]]);
  reelIn(cast, true, false);
  return praise(player, result.marks, caught);
}
function escaped(player, marks) {
  player.playSound("bubble.pop", { pitch: 0.6, volume: 0.8 });
  player.playSound("note.bass", { pitch: 0.5, volume: 0.5 });
  if (asPicture(player)) show(player, `${marks}${tag("z", 3)}`, { stay: 22, line: ["D", t("gui.kingdomsatwar.fishing.escaped")] });
  else actionbar(player, "§7", t("kaw.fish.escaped"));
}
/** Über der Säule das Band: was es ist, wie lang, und ob es etwas Neues war – wie in Java zwei Sekunden, bei einer neuen Art, einem Rekord oder einem Schatz drei. */
function praise(player, marks, { id, first, record, rarity, length, chest, bagged, perfect }) {
  player.playSound("entity.generic.splash", { pitch: 1.1, volume: 0.35 });
  player.playSound("random.orb", { pitch: 1.2, volume: 0.35 });
  if (first || rarity === 4) player.playSound("random.levelup", { pitch: rarity === 4 ? 1 : 1.3, volume: 0.45 });
  if (!asPicture(player)) return undefined;
  const word = first ? "new_species" : record ? "new_record" : perfect ? "perfect" : "caught", more = [...(chest ? [t("gui.kingdomsatwar.fishing.with_chest")] : []), ...(bagged ? [t("gui.kingdomsatwar.fishing.into_bag")] : [])];
  // (mit Schatz und Beutel wird die Zeile lang: C und F sind dasselbe Feld in kleinerer Schrift)
  return void show(player, `${marks}${tag("z", 1)}`, {
    stay: first || record || chest ? 60 : 38, name: ["A", "§l", fishName(id)],
    line: ["BCF"[more.length], "§l§e", t(`gui.kingdomsatwar.fishing.${word}`), "§r\n§f", t("gui.kingdomsatwar.fishing.size", fishName(id), length), ...more],
  });
}

// ------------------------------------------------------------------------------------------- Lauf
let running;
function loop() {
  running ??= every(1, () => {
    for (const cast of [...coming]) {
      try {
        comeHome(cast);
      } catch (error) {
        report("Angeln (einholen)", error);
        coming.delete(cast);
        if (cast.hook.isValid) cast.hook.remove();
      }
    }
    for (const cast of [...casts.values()]) {
      try {
        step(cast);
      } catch (error) {
        report("Angeln", error);
        reelIn(cast, true);
      }
    }
  }, "Angeln");
}
/** So dicht (Ticks) meldet sich die Benutzen-Taste noch einmal, solange sie unten bleibt. Spieler -> seine letzte Benutzung */
const HELD = 6, presses = new Map();
/**
 * Hat er die Angel eben neu gedrückt? Wer die Taste länger als eine Viertelsekunde hält, meldet sich gleich noch einmal: Das holte den Haken nach dem Wurf sofort wieder ein. Und
 * wer im Drill klickt, klickt weiter, bis er sieht, dass es vorbei ist (`justPlayed`): Der Haken flöge nach dem Fang wieder hinaus, oder käme herein, wenn der Fisch entkam.
 * Beim Biss zählt jeder Druck.
 */
function pressed(player) {
  const now = system.currentTick, held = now - (presses.get(player.id) ?? -99) <= HELD;
  presses.set(player.id, now);
  return casts.get(player.id)?.state === "bite" || !held && !justPlayed(player, 12);       // (der Drill bleibt selbst schon eine halbe Sekunde stehen)
}
/** Die Benutzen-Taste meldet sich mit der Angel in der Hand. (Proben rufen es selbst: So dicht wie eine gehaltene Taste meldet sich `useItemInSlot` bei keinem Probenspieler.) */
export function rodUsed(player) {
  if (pressed(player)) soon(() => player.isValid && useRod(player), "Angel");
}
/** Die Angel von Minecraft wirft bei uns denselben Schwimmer aus: Ihr eigener kann weder Lava noch Drill. */
world.beforeEvents.itemUse.subscribe(guard("Angel", event => {
  if (!isRod(event.itemStack?.typeId) || playing(event.source)) return;
  // (unsere halten fest, solange er die Taste hält – so erfährt der Drill auf den Tick genau, wann er sie loslässt, craft/keys.js)
  if (!ours(event.itemStack.typeId)) event.cancel = true;
  rodUsed(event.source);
}));
// (steht ein Tier oder ein Boot vor ihm, meldet das Spiel unsere Angeln nicht, siehe core/press.js)
onUse(guard("Angel", ({ source, itemStack, target }) => void (target && isRod(itemStack.typeId) && !playing(source) && rodUsed(source))));
world.afterEvents.playerLeave.subscribe(({ playerId }) => {
  presses.delete(playerId);
  const cast = casts.get(playerId);
  if (cast) reelIn(cast, true);
});
kind(BOBBER, { load: hook => hook.remove() });                        // übrig vom letzten Mal

