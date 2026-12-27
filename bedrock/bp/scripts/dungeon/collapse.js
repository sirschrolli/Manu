// Wie lange ein Dungeon noch steht. Ist sein Endgegner gefallen, stürzt er zehn Minuten später ein; der Fluch „Einsturz“ begräbt ihn nach dreißig Minuten,
// die „Sanduhr“ wirft alle nach fünfundvierzig hinaus, ohne seine Beute (beide Uhren laufen nur, solange jemand darin ist). Danach füllt Geröll den Schlund.
import { system, world } from "@minecraft/server";
import { gameTime } from "../core/clock.js";
import { alive, hurt } from "../core/combat.js";
import { particle, sound } from "../core/fx.js";
import { mark, unmark } from "../core/screen.js";
import { every, soon } from "../core/time.js";
import { DungeonBane } from "./generated/bane.js";
import { onEnter, exit, forfeit, onGone } from "./passage.js";
import { onDungeon, onVisit } from "./realm.js";
import { allDungeons, forget, plays } from "./record.js";
import { onFallen } from "./lairs.js";
import { ceilingOver, dropRock } from "./rocks.js";
import { word, hint, say } from "./words.js";

/** Fristen in Ticks: Einsturz, Sanduhr, nach dem Sieg. */
export const COLLAPSE = 36000, HOURGLASS = 54000, CONQUERED = 12000;
/** In der letzten Minute bebt es; in den letzten drei Sekunden kommt die Decke herunter. */
const QUAKE = 1200, FALL = 60;
const FOREVER = Infinity;

const limitOf = dungeon => (dungeon.has(DungeonBane.COLLAPSE) ? COLLAPSE : dungeon.has(DungeonBane.HOURGLASS) ? HOURGLASS : 0);
/** Wie viele Ticks er noch steht: { left, sand (die Sanduhr läuft zuerst ab), total, kind } – oder undefined: Er hat keine Frist. */
export function clockOf(dungeon) {
  const limit = limitOf(dungeon), { clock, doom } = dungeon.data, curse = limit ? limit - clock : FOREVER, won = doom ? doom - gameTime() : FOREVER, left = Math.min(curse, won);
  if (left === FOREVER) return undefined;
  const sand = limit === HOURGLASS && curse <= won;
  return { left: Math.max(0, left), sand, total: curse <= won ? limit : CONQUERED, kind: curse > won ? "won" : sand ? "sand" : "fall" };
}
/** Der Endgegner ist gefallen: Er steht noch zehn Minuten (wer ihn noch einmal bezwingt, verlängert nichts). */
export function conquered(dungeon) {
  if (dungeon.data.doom || dungeon.collapsed) return;
  dungeon.data.doom = gameTime() + CONQUERED;
  dungeon.save();
}
onFallen((dungeon, floor, last) => last && conquered(dungeon));

export function shake(player, strength, ticks) {
  try {
    player.camera.addShake({ type: "Rotational", intensity: Math.min(1.2, strength), duration: Math.max(0.1, ticks / 20) });
  } catch {
    // ohne Kamera (simulierte Spieler)
  }
}

/** Die Ansagen: bei der Sanduhr bei zehn, fünf und einer Minute, sonst in jeder der letzten fünf (und es bebt). */
function warn(dungeon, inside, before, left, sand) {
  for (let minutes = 10; minutes >= 1; minutes--) {
    const mark_ = minutes * 1200;
    if (before <= mark_ || left > mark_) continue;
    if (sand ? ![10, 5, 1].includes(minutes) : minutes > 5) return;
    for (const player of inside) {
      hint(player, sand ? "§6" : "§c", (sand ? "hourglass" : "collapse") + (minutes === 1 ? "_last" : ""), minutes);
      if (sand) sound(dungeon.dimension, "SAND_FALL", player.location, { pitch: 0.6 });
      else {
        sound(dungeon.dimension, "ANVIL_LAND", player.location, { volume: 0.6, pitch: 0.5 });
        sound(dungeon.dimension, "AMBIENT_CAVE", player.location, { volume: 1.2, pitch: 0.5 });
        shake(player, 0.15 + 0.08 * (5 - minutes), 30);
      }
    }
    return;
  }
}
/** Die letzte Minute: Staub rieselt, Steine lösen sich, es bebt immer stärker – oder es rinnt Sand. */
function quake(dungeon, inside, left, sand) {
  const urgency = 1 - left / QUAKE, ends = left <= FALL, { dimension } = dungeon;
  for (const player of inside) {
    const { x, y, z } = player.location, near = far => (Math.random() - 0.5) * far;
    if (ends || left % 60 < 10) shake(player, sand ? 0.1 + 0.2 * urgency : ends ? 0.9 : 0.2 + 0.4 * urgency, ends ? 14 : 24);
    for (let k = 0; k < (ends ? 6 : 2); k++) particle(dimension, "block", { x: x + near(8), y: y + 3 + Math.random() * 2, z: z + near(8) }, { block: sand ? "minecraft:sand" : "minecraft:gravel", count: 6, spread: { x: 0.6, y: 0.1, z: 0.6 } });
    if (sand) {
      if (Math.random() < 0.3 + 0.5 * urgency) sound(dimension, "SAND_FALL", player.location, { volume: 0.8, pitch: 0.5 + 0.3 * Math.random() });
      continue;
    }
    if (Math.random() < 0.25 + 0.5 * urgency) sound(dimension, Math.random() < 0.5 ? "GRAVEL_BREAK" : "DEEPSLATE_BREAK", player.location, { pitch: 0.4 + 0.2 * Math.random() });
    for (let k = ends ? 3 : Math.random() < 0.15 + 0.45 * urgency ? 1 : 0; k > 0; k--) {
      const a = Math.random() * Math.PI * 2, far = ends ? 1 + Math.random() * 4 : 2.5 + Math.random() * 4.5, top = ceilingOver(dimension, { x: x + Math.cos(a) * far, y, z: z + Math.sin(a) * far }, 28);
      if (top) dropRock(dungeon, top);
    }
    if (ends && left % 20 < 10) sound(dimension, "GENERIC_EXPLODE", player.location, { volume: 0.7, pitch: 0.4 });
  }
}
onDungeon((dungeon, people) => {
  if (dungeon.collapsed) return;
  const { data } = dungeon;
  // (schon bezwungen, aber ohne Frist – aus einer älteren Welt)
  if (data.slain && !data.doom) {
    conquered(dungeon);
    for (const player of people) say(player, "§6", "doomed");
  }
  const inside = people.filter(player => plays(player) && alive(player));
  if (!inside.length) return;
  const limit = limitOf(dungeon), before = clockOf(dungeon)?.left ?? FOREVER;
  if (limit) {
    data.clock += 10;
    // (die Uhr übersteht einen Neustart: jede Minute gemerkt)
    if (data.clock % 1200 < 10) dungeon.save();
  }
  const clock = clockOf(dungeon);
  if (!clock) return;
  show(people, clock);
  if (clock.left <= 0) return close(dungeon, clock.sand);
  warn(dungeon, inside, limit ? clock.left + 10 : before + 10, clock.left, clock.sand);
  if (clock.left <= QUAKE) quake(dungeon, inside, clock.left, clock.sand);
});

// ------------------------------------------------------------------------------------------------ Die Sanduhr am Bildschirmrand
const FRAMES = 8;
function show(people, { left, total, kind }) {
  const seconds = Math.ceil(left / 20), last = left <= QUAKE, text = `${Math.floor(seconds / 60)}:${String(seconds % 60).padStart(2, "0")}`;
  // (bis zur letzten Minute genügt alle zehn Sekunden ein Wort)
  if (!last && seconds % 10 && system.currentTick % 200 >= 10) return;
  for (const player of people) {
    mark(player, "kaw:dunU", `${kind}${Math.max(left > 0 ? 1 : 0, Math.ceil((left / total) * FRAMES))}`);        // sand5, won3, fall1: textures/kaw/gui/dungeon/uhr_…
    mark(player, "kaw:dunZ", (last ? (seconds % 2 ? "§c" : "§v") : "§e") + text);
  }
}
/** Die Sanduhr verschwindet. */
export function hide(player) {
  if (!player.isValid) return;
  for (const name of ["kaw:dunU", "kaw:dunZ"]) unmark(player, name);
}
onGone(hide);

// ------------------------------------------------------------------------------------------------ Der Einsturz
/** Die Frist ist um: Wer darin ist, den begräbt er – oder (die Sanduhr) er wirft ihn hinaus, ohne seine Beute. Dann wird der Schlund verschüttet. */
export function close(dungeon, sand = dungeon.has(DungeonBane.HOURGLASS) && !dungeon.has(DungeonBane.COLLAPSE)) {
  if (dungeon.collapsed) return;
  dungeon.ruin(1 | (sand ? 4 : 0));
  for (const player of dungeon.people) {
    shake(player, 1, 40);
    sound(dungeon.dimension, "GENERIC_EXPLODE", player.location, { volume: 1.4, pitch: 0.5 });
    sound(dungeon.dimension, "WARDEN_SONIC_BOOM", player.location, { volume: 0.5, pitch: 0.4 });
    if (alive(player)) caught(dungeon, player);
  }
  bury(dungeon);
}
/** Wer in einem eingestürzten Dungeon steckt (gerade eben, oder weil er abgemeldet war). */
function caught(dungeon, player) {
  if (!plays(player)) {
    say(player, "§6", "collapsed");
    return exit(player, dungeon);
  }
  if (dungeon.sanded) {
    forfeit(player);
    say(player, "§6", "hourglass_out");
    return exit(player, dungeon);
  }
  say(player, "§4", "collapse_now");
  // („override“: Davor bewahrt kein Totem und kein Schutzengel)
  hurt(player, 1e6, undefined, "override", { death: "dungeon_collapse" });
  soon(() => {
    // (was ihn auch gerettet hat – im verschütteten Dungeon bleibt er nicht)
    if (player.isValid && alive(player) && dungeon.contains(player)) exit(player, dungeon);
  }, "Einsturz");
  return undefined;
}
onVisit((dungeon, player) => {
  if (!dungeon.collapsed || !alive(player)) return dungeon.collapsed;
  caught(dungeon, player);
  return true;
});
onEnter((player, gate, dungeon) => (dungeon?.collapsed ? word("collapsed_gate") : undefined));

const RUBBLE = {
  crypt: ["cobblestone", "mossy_cobblestone", "cracked_stone_bricks", "gravel", "cobbled_deepslate"], forge: ["blackstone", "cracked_polished_blackstone_bricks", "basalt", "gravel", "cobbled_deepslate"],
  ice: ["packed_ice", "snow", "cobblestone", "gravel", "packed_ice"], sunken: ["mossy_cobblestone", "prismarine", "gravel", "sand", "cobblestone"], tomb: ["sandstone", "sand", "cut_sandstone", "sand", "smooth_sandstone"],
  nest: ["packed_mud", "coarse_dirt", "dirt_with_roots", "web", "mud_bricks"], fungal: ["mossy_cobblestone", "coarse_dirt", "stone", "moss_block", "brown_mushroom_block"],
  clockwork: ["polished_deepslate", "cobbled_deepslate", "stone_bricks", "gravel", "waxed_weathered_cut_copper"],
};
/** Geröll in der Art des Dungeons füllt den Schlund; ist die Gegend nicht geladen, geschieht es später. */
export function bury(dungeon) {
  const { gate } = dungeon.data;
  if (!dungeon.collapsed || dungeon.buried) return true;
  if (!gate) return dungeon.ruin(2) ?? true;
  const dimension = world.getDimension(gate.d);
  // (liegt er auf der Grenze zweier Chunks, erst wenn beide da sind: Sonst bliebe die eine Hälfte für immer offen)
  if (![-3, 3].every(dx => [-3, 3].every(dz => dimension.isChunkLoaded({ x: gate.x + dx, y: gate.y, z: gate.z + dz })))) return false;
  const holes = [];
  for (let x = gate.x - 3; x <= gate.x + 3; x++) for (let y = gate.y - 5; y <= gate.y + 5; y++) for (let z = gate.z - 3; z <= gate.z + 3; z++) {
    const block = dimension.getBlock({ x, y, z });
    if (block?.typeId === "kingdomsatwar:dungeon_gate") holes.push(block);
  }
  const mix = RUBBLE[dungeon.theme.id()];
  for (const block of holes) {
    const { x, y, z } = block.location;
    block.setType(`minecraft:${mix[(Math.imul(x * 31 + y * 17 + z, 0x9e3779b1) >>> 13) % mix.length]}`);
  }
  const middle = holes[holes.length >> 1]?.center();
  if (middle) {
    sound(dimension, "GENERIC_EXPLODE", middle, { pitch: 0.5 });
    sound(dimension, "GRAVEL_BREAK", middle, { volume: 1.5, pitch: 0.6 });
    particle(dimension, "campfire_cosy_smoke", middle, { count: 18, spread: { x: 1, y: 1.4, z: 1 }, speed: 0.02 });
  }
  dungeon.ruin(2);
  return true;
}
// Bezwungene Dungeons stürzen ein, auch wenn niemand mehr darin ist; Schlünde, die nicht geladen waren, sind an der Reihe, sobald jemand hinkommt
every(40, () => {
  const now = gameTime();
  for (const dungeon of allDungeons()) {
    if (!dungeon.collapsed && dungeon.data.doom && now >= dungeon.data.doom) close(dungeon, false);
    if (dungeon.collapsed && !dungeon.buried) bury(dungeon);
    // Dorthin kommt nie wieder jemand: Muss auch keiner mehr von dort heimkehren, verlässt er nach einer halben Minute das Buch (sonst wüchse es mit jedem)
    else if (dungeon.buried && !Object.keys(dungeon.data.returns).length && (dungeon.still = (dungeon.still ?? 0) + 1) > 15) forget(dungeon);
  }
}, "Einsturz");
