// Das Geisterdorf (wie VillageGhost, GhostStories und GhostBell der Java-Mod): fünf Bewohner von Nebelgrund, die in der Nacht des Nebels starben – der
// Schultheiß, die Bäckerin, der Schmied, das Kind und der Pfarrer. Bei Tag sind sie nicht zu sehen; nachts schwebt jeder um seinen Platz und erzählt,
// wer ihm nahe kommt oder ihn anspricht, seine Geschichte in drei Sätzen. Läutet jemand nachts die Glocke des Dorfs, und einer ringsum kennt alle fünf
// Geschichten, finden sie Ruhe: Jeder sagt Lebewohl, steigt auf und vergeht. (Wie er aussieht, bestimmt tools/kaw/events.py: village_ghosts.)
import { BlockVolume, system, world } from "@minecraft/server";
import { on } from "../core/bus.js";
import { gameTime } from "../core/clock.js";
import { alive } from "../core/combat.js";
import { particle, sound } from "../core/fx.js";
import { all, kind } from "../core/kinds.js";
import { isNight, thundering } from "../core/sky.js";
import { playerBook } from "../core/store.js";
import { tappable } from "../core/tap.js";
import { t, tell } from "../core/text.js";
import { every, guard, stop } from "../core/time.js";
import { chance, dist, rand, randInt } from "../core/vec.js";
import { feat } from "./frame.js";
import { Spirit } from "./spirit.js";
import { spoken } from "./words.js";

export const GHOST = "kingdomsatwar:village_ghost", ROLES = ["mayor", "baker", "smith", "child", "priest"];
const LINES = 3, LINE = 70, FAREWELL = 70, TELL = 5, HEAR = 16, RETELL = 1200, DRIFT = 2.2, SEEN = 40, BELL = 48, XP = 12;
/** Welche Geister er zu Ende gehört hat (ein Bit je Geist). */
const book = playerBook("kaw:ghosts", () => ({ heard: 0 }));
const EVERYONE = (1 << ROLES.length) - 1;
export const heardAll = player => book.of(player).heard === EVERYONE;

// ------------------------------------------------------------------------------------------- Wer er ist
/** Wesen -> { spirit, line: der nächste Satz (−1: er schweigt), pause, told: Map(Spieler -> wann zuletzt), goal, next: wann er sich ein neues Ziel sucht, leaving } */
const minds = new Map();
function mind(entity) {
  let own = minds.get(entity.id);
  if (!own) minds.set(entity.id, (own = { spirit: new Spirit(entity), line: -1, pause: 0, told: new Map(), goal: undefined, next: 0, leaving: 0 }));
  return own;
}
const HOME = "kaw:home";
const role = entity => ROLES[entity.getProperty("kingdomsatwar:look") ?? 0];
const homeOf = entity => entity.getDynamicProperty(HOME) ?? entity.location;
const shown = entity => entity.getProperty("kingdomsatwar:shown") === 1;
const nameKey = entity => `entity.kingdomsatwar.village_ghost.${role(entity)}`;
function settle(entity, number, home) {
  entity.setProperty("kingdomsatwar:look", number);
  entity.setDynamicProperty(HOME, home);
}
on("person_placed", ({ entity, place }) => {
  if (entity.typeId !== GHOST) return;
  // Sie sind in der Reihe ROLES aufgestellt
  const at = entity.location, all = place.people().filter(p => p.id === GHOST);
  settle(entity, Math.max(0, all.findIndex(p => Math.hypot(p.x - at.x, p.z - at.z) < 0.6)) % ROLES.length, { ...at });
});

/** Zeigt oder verbirgt ihn; bei Tag geht der Blick und jeder Griff durch ihn hindurch. */
function show(entity, visible, player) {
  if (shown(entity) === visible) return;
  entity.setProperty("kingdomsatwar:shown", visible ? 1 : 0);
  entity.triggerEvent(visible ? "kaw:nacht" : "kaw:tag");
  entity.nameTag = visible ? `§b§o${spoken(nameKey(entity), player)}` : "";
}

// ------------------------------------------------------------------------------------------- Jede Nacht
/** Draußen ist es dunkel: nachts und im Gewitter. */
const dark = entity => isNight(entity) || entity.dimension.id === "minecraft:overworld" && thundering();
const listeners = (entity, range) => entity.dimension.getPlayers({ location: entity.location, maxDistance: range }).filter(player => player.getGameMode() !== "Spectator" && alive(player));
function say(entity, line, pitch) {
  for (const player of listeners(entity, HEAR)) tell(player, "§b§o", t("ghost.kingdomsatwar.says", t(nameKey(entity)), t(line)));
  const at = entity.location;
  sound(entity.dimension, "entity.village_ghost.ambient", { ...at, y: at.y + 1 }, { volume: 0.9, pitch: 0.9 + (pitch - 0.7) * 0.4 });
}
/** Er beginnt seine Geschichte – für alle, die in der Nähe sind. */
export function begin(entity, player) {
  const own = mind(entity);
  if (own.line >= 0 || own.leaving || !shown(entity)) return false;
  Object.assign(own, { line: 0, pause: 0 });
  own.told.set(player.id, gameTime());
  return true;
}
function hear(player, number) {
  const own = book.of(player);
  if (own.heard & (1 << number)) return;
  own.heard |= 1 << number;
  book.touch(player);
  if (own.heard === EVERYONE) feat(player, "adventure/ghost_stories");
}

const STEP = 5;
kind(GHOST, {
  every: STEP,
  spawn(entity) {
    // aus dem Ei; wen das Dorf aufstellt, der weiß schon, wer er ist
    if (!entity.getDynamicProperty(HOME)) settle(entity, randInt(0, ROLES.length - 1), { ...entity.location });
  },
  tick(entity) {
    const own = mind(entity);
    if (own.leaving) return;
    const near = listeners(entity, SEEN), night = dark(entity);
    show(entity, night && near.length > 0, near[0]);
    if (!shown(entity)) {
      own.line = -1;
      // bei Tag wartet er an seinem Platz
      if (dist(entity.location, homeOf(entity)) > 1) entity.teleport(homeOf(entity));
      return;
    }
    glide();
    const here = entity.location, at = player => dist(player.location, here);
    own.watched = near.filter(player => at(player) < 8).sort((a, b) => at(a) - at(b))[0];
    if (chance(0.25)) particle(entity.dimension, "soul", { x: here.x, y: here.y + rand(0.3, 1.8), z: here.z }, { count: 1, spread: { x: 0.3, y: 0, z: 0.3 }, motion: { x: 0, y: 0.02, z: 0 } });
    if (own.line < 0) {
      // wer nahe herankommt, dem erzählt er (nach einer Weile auch noch einmal)
      const close = own.watched && at(own.watched) < TELL && own.watched;
      if (close && gameTime() - (own.told.get(close.id) ?? -RETELL) >= RETELL) begin(entity, close);
      else if (chance(0.015)) sound(entity.dimension, "entity.village_ghost.ambient", here, { volume: 0.6, pitch: rand(0.92, 1.04) });
      return;
    }
    if ((own.pause -= STEP) > 0) return;
    say(entity, `ghost.kingdomsatwar.${role(entity)}.${own.line + 1}`, 0.75 + 0.06 * own.line);
    own.pause = LINE;
    if (++own.line < LINES) return;
    own.line = -1;
    for (const player of listeners(entity, HEAR)) hear(player, entity.getProperty("kingdomsatwar:look"));
  },
});
tappable(GHOST, begin);
world.afterEvents.entityRemove.subscribe(({ removedEntityId, typeId }) => typeId === GHOST && minds.delete(removedEntityId));

/** Sie schweben – nur solange jemand sie sieht. */
let gliding;
const glide = () => void (gliding ??= every(1, step, "Geister"));
function step() {
  let busy = false;
  for (const [id, own] of minds) {
    const { spirit } = own;
    if (!spirit.valid) {
      minds.delete(id);
      continue;
    }
    if (own.leaving) {
      busy = true;
      depart(spirit, own);
    } else if (shown(spirit.entity)) {
      busy = true;
      drift(spirit, own);
    }
  }
  if (busy) return;
  stop(gliding);
  gliding = undefined;
}
/** Langsam um seinen Platz (durch Wände hindurch, wie Geister es tun); wer ihm zuhört, den sieht er an. */
function drift(spirit, own) {
  if (own.watched?.isValid) spirit.faceTo(own.watched.location, 10);
  if (own.line >= 0) spirit.slow(0.8);
  else {
    if (system.currentTick >= own.next) {
      const home = homeOf(spirit.entity), angle = rand(0, Math.PI * 2), r = rand(0, DRIFT);
      own.goal = { x: home.x + Math.cos(angle) * r, y: home.y, z: home.z + Math.sin(angle) * r };
      own.next = system.currentTick + 120;
    }
    spirit.steer(own.goal, 0.025, 0.1);
    if (!own.watched) spirit.faceMotion();
  }
  spirit.move();
}

// ------------------------------------------------------------------------------------------- Die Glocke
/** Eine Glocke läutet: Wer nachts in der Nähe umgeht, hört sie. Wahr, wenn die Geister damit Ruhe finden. */
export function rung(dimension, at) {
  const ghosts = all(GHOST).filter(entity => entity.dimension.id === dimension.id && dist(entity.location, at) < BELL && !mind(entity).leaving && dark(entity));
  if (!ghosts.length) return false;
  const players = dimension.getPlayers({ location: at, maxDistance: BELL }).filter(player => player.getGameMode() !== "Spectator" && alive(player));
  if (!players.some(heardAll)) {
    // zu früh: Der Pfarrer bittet, erst allen zuzuhören
    say(ghosts.find(entity => role(entity) === "priest") ?? ghosts[0], "ghost.kingdomsatwar.not_yet", 0.7);
    return false;
  }
  for (const entity of ghosts) {
    show(entity, true, players[0]);
    Object.assign(mind(entity), { leaving: 1, line: -1 });
    entity.setProperty("kingdomsatwar:farewell", 1);
    say(entity, `ghost.kingdomsatwar.${role(entity)}.farewell`, 1);
  }
  glide();
  for (const player of players) feat(player, "adventure/ghost_rest");
  return true;
}
function depart(spirit, own) {
  const { entity } = spirit, at = { ...entity.location, y: entity.location.y + 1 };
  spirit.v = { x: 0, y: 0.02, z: 0 };
  spirit.move();
  if (own.leaving % 3 === 0) particle(entity.dimension, "soul", at, { count: 1, spread: { x: 0.3, y: 0.6, z: 0.3 }, motion: { x: 0, y: 0.06, z: 0 } });
  if (++own.leaving <= FAREWELL) return;
  particle(entity.dimension, "soul", at, { count: 16, spread: { x: 0.35, y: 0.7, z: 0.35 }, speed: 0.05 });
  listeners(entity, BELL).sort((a, b) => dist(a.location, at) - dist(b.location, at))[0]?.addExperience(XP);
  entity.remove();
}
world.afterEvents.playerInteractWithBlock.subscribe(guard("Glocke", ({ block, isFirstEvent }) => {
  if (isFirstEvent && block.typeId === "minecraft:bell") rung(block.dimension, block.location);
}));
world.afterEvents.projectileHitBlock.subscribe(guard("Glocke", event => {
  const block = event.getBlockHit()?.block;
  if (block?.typeId === "minecraft:bell") rung(event.dimension, block.location);
}));
/**
 * Läutet Redstone eine Glocke, meldet das Spiel nichts. Wohl aber sagt es, wenn jemand einen Hebel umlegt, einen Knopf drückt, auf eine Platte tritt, über einen
 * Draht läuft oder ein Ziel trifft. Dann – und nur, wenn Geister in der Nähe sind – gilt eine Sekunde lang ein Auge den Glocken ringsum, so weit ein Draht ohne
 * Verstärker reicht: Bei jedem Läuten kippt ihr `toggle_bit` um (gemessen drei bis vier Ticks nach dem Hebel; ob Strom anliegt, sagt es nicht).
 */
const WIRE = 16, RISE = 12, WATCH = 20;
/** Ort -> { dimension, at, side: wohin sie zuletzt gekippt war, until } */
const eyed = new Map();
let looked = 0, eye;
function side(dimension, at) {
  const block = dimension.getBlock(at);
  return block?.typeId === "minecraft:bell" ? block.permutation.getState("toggle_bit") : undefined;
}
export function wired({ block, dimension = block.dimension }) {
  const { x, y, z } = block.location, tick = system.currentTick;
  if (tick - looked < WATCH / 2 || !all(GHOST).some(entity => entity.dimension.id === dimension.id && dist(entity.location, { x, y, z }) < BELL + WIRE)) return;
  looked = tick;
  const { min, max } = dimension.heightRange;
  const box = new BlockVolume({ x: x - WIRE, y: Math.max(min, y - RISE), z: z - WIRE }, { x: x + WIRE, y: Math.min(max - 1, y + RISE), z: z + WIRE });
  for (const at of dimension.getBlocks(box, { includeTypes: ["minecraft:bell"] }, true).getBlockLocationIterator()) {
    const key = `${dimension.id} ${at.x} ${at.y} ${at.z}`;
    eyed.set(key, { dimension, at, side: eyed.get(key)?.side ?? side(dimension, at), until: tick + WATCH });
  }
  if (eyed.size) eye ??= every(2, look, "Glocke am Draht");
}
function look() {
  for (const [key, own] of eyed) {
    const now = side(own.dimension, own.at), swung = now !== undefined && now !== own.side;
    own.side = now;
    if (swung) rung(own.dimension, own.at);
    if (now === undefined || system.currentTick >= own.until) eyed.delete(key);
  }
  if (eyed.size) return;
  stop(eye);
  eye = undefined;
}
for (const event of ["leverAction", "buttonPush", "pressurePlatePush", "tripWireTrip", "targetBlockHit"]) world.afterEvents[event].subscribe(guard("Glocke am Draht", wired));
