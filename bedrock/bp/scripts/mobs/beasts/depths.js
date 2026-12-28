// Was einem unter Tage begegnet (seit Java 1.1: CavePace): Für jeden Spieler wird gezählt, wie lange er in der Tiefe unterwegs ist, und gewürfelt, wann ihm etwas über den Weg läuft – der Kobold
// (burrows.js) oder die Mimik (lairs.js). Der natürliche Spawn allein reicht dafür nicht: Unter all den anderen Monstern der Tiefe wären es ein, zwei im ganzen Umkreis. Wer sich zehn Sekunden
// lang nicht vom Fleck rührt, bei dem steht der Takt still (am Ofen in der eigenen Halle soll nicht alle paar Minuten ein Dieb auftauchen), und wer gemeinsam unterwegs ist, teilt ihn sich.
import { Difficulty, world } from "@minecraft/server";
import { firm } from "../../blocks/ground.js";
import { everyone, everyoneIn } from "../../core/everyone.js";
import { clear } from "../../core/ray.js";
import { every, job, later } from "../../core/time.js";
import { dist } from "../../core/vec.js";
import { valid } from "../foes.js";

/** So tief (Höhe) muss man sein; so weit (Blöcke) rund ums eigene Bett ist Ruhe; so nah beieinander gilt man als gemeinsam unterwegs. */
export const DEPTH = 60;
const HOME = 24, TOGETHER = 48;
const STEP = 3, PATIENCE = 10;
/** So viele Sekunden lang wird ein Platz gesucht, wenn es so weit ist (im engen Gang findet sich nicht gleich einer) – alle so viele Ticks einmal. */
const SEEKS = 15, AGAIN = 30;

/** Alles in Sekunden: erst nach `settle` unterwegs, dann alle `check` mit einer Aussicht von eins zu `odds`, danach `pause` Ruhe. Im Mittel liegen `pause + check · odds` dazwischen. */
export class Pace {
  constructor(settle, check, odds, pause) {
    Object.assign(this, { settle, check, odds, pause, walked: 0, rest: 0, awake: 0, due: 0, anchor: undefined });
  }
  /** Jede Sekunde einmal: Soll ihm jetzt etwas begegnen? Gelingt es, gehört `met()` gerufen. */
  second(underground, at, random = Math.random) {
    if (this.rest > 0) this.rest--;
    if (!underground) {
      this.walked = this.due = 0;
      return false;
    }
    if (!this.anchor || dist(this.anchor, at) > STEP) [this.anchor, this.awake] = [{ ...at }, PATIENCE];
    else if (this.awake > 0) this.awake--;
    if (this.awake <= 0) return false;
    this.walked++;
    if (this.due > 0) {
      this.due--;
      return true;
    }
    if (this.walked < this.settle || this.rest > 0 || this.walked % this.check || Math.floor(random() * this.odds)) return false;
    this.due = SEEKS - 1;
    return true;
  }
  /** Es ist ihm begegnet: Jetzt ist eine Weile Ruhe. */
  met() {
    this.due = 0;
    this.rest = this.pause;
  }
}

/** Kein Schimmer Himmelslicht? */
export const dark = (dimension, at) => {
  try {
    return dimension.getSkyLightLevel(at) === 0;
  } catch {
    return false;                                                            // nicht geladen
  }
};
/** Ist er unter Tage, wo Kobolde hausen und Mimiken lauern? In der Oberwelt, tief genug, ohne Himmelslicht, nicht beim eigenen Bett – und nur, wenn Monster erscheinen dürfen. */
export function underground(player) {
  const { dimension, location: at } = player;
  if (at.y > DEPTH || dimension.id !== "minecraft:overworld" || !valid(player) || !world.gameRules.doMobSpawning || world.getDifficulty() === Difficulty.Peaceful) return false;
  const bed = player.getSpawnPoint(), eye = player.getHeadLocation();
  return Math.floor(eye.y) <= DEPTH && !(bed?.dimension.id === dimension.id && dist(bed, at) < HOME) && dark(dimension, eye);
}

const NATURAL = new RegExp(`^minecraft:(${["stone|granite|diorite|andesite|tuff|calcite|deepslate|dripstone_block", "dirt|coarse_dirt|dirt_with_roots|grass_block|podzol|mycelium|mud|muddy_mangrove_roots|moss_block|pale_moss_block",
  "gravel|suspicious_gravel|sand|red_sand|suspicious_sand", "cobblestone|mossy_cobblestone|cobbled_deepslate|infested_.*"].join("|")})$|_ore$|^kingdomsatwar:(shale|rime_stone|volcanic_rock|stormstone)$`);
/** Ist dieser Platz ({ x, y, z } eines Blocks) frei, zwei Blöcke hoch, und liegt er auf gewachsenem Boden, ohne Himmelslicht? (Selbst nachgesehen: Die Wegsuche weiß erst nach ein paar Sekunden, was
 *  jemand eben gebaut hat – sonst steckte einer im Fels.) */
export function floor(dimension, at) {
  const here = dimension.getBlock(at), below = here?.below();
  return !!below && here.isAir && !!here.above()?.isAir && NATURAL.test(below.typeId) && firm(below, "Up") && dark(dimension, at);
}
/** Hat er den Platz vor Augen, und nichts ist dazwischen? */
export function sees(player, { x, y, z }) {
  const eye = player.getHeadLocation(), view = player.getViewDirection(), at = { x: x + 0.5, y: y + 0.5, z: z + 0.5 };
  const to = { x: at.x - eye.x, y: at.y - eye.y, z: at.z - eye.z }, far = Math.hypot(to.x, to.y, to.z);
  return far < 1e-3 || (to.x * view.x + to.y * view.y + to.z * view.z) / far >= 0.35 && clear(player.dimension, eye, at);
}

/**
 * Lässt jedem unter Tage im Takt von `pace()` etwas begegnen: `meet(player)` sucht einen Platz (ein Generator, der immer wieder Luft holt) und sagt, ob es geklappt hat. Dann ist auch für
 * alle Ruhe, die mit ihm unterwegs sind: Zu zweit kommt nicht doppelt so viel.
 */
export function encounters(name, pace, meet) {
  const paces = new Map(), busy = new Set();
  function* seek(player) {
    const { id } = player;
    let found;
    try {
      found = yield* meet(player);
      if (!found || !player.isValid) return;
      for (const friend of everyoneIn(player.dimension.id)) if (dist(friend.location, player.location) < TOGETHER) paces.get(friend.id)?.met();
    } finally {
      // (fand sich kein Fleck, lohnt der nächste Blick erst, wenn er ein paar Schritte weiter ist: Der Blick auf alle Plätze ringsum kostet bis zu vierzig Millisekunden, verteilt auf viele Ticks)
      if (found) busy.delete(id);
      else later(AGAIN, () => busy.delete(id), name);
    }
  }
  every(20, () => {
    for (const player of everyone()) {
      if (!player.isValid) continue;
      if (!paces.has(player.id)) paces.set(player.id, pace());
      if (!paces.get(player.id).second(underground(player), player.location) || busy.has(player.id)) continue;
      // (gesucht wird nur für einen von denen, die zusammen unterwegs sind: Sonst fänden zwei im selben Augenblick einen Platz, und es kämen zwei. Er ist eine Sekunde später wieder dran)
      if (everyoneIn(player.dimension.id).some(friend => busy.has(friend.id) && dist(friend.location, player.location) < TOGETHER)) continue;
      busy.add(player.id);
      job(seek(player), name);
    }
  }, name);
  world.afterEvents.playerLeave.subscribe(({ playerId }) => void (paces.delete(playerId), busy.delete(playerId)));
  return paces;
}
