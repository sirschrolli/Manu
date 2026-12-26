// Orte unter einem Bann, die man nicht abkürzen kann: die Dungeons, das Labyrinth des Minotaurus und der Fallentempel in der Wüste. Dort lässt sich
// nichts abbauen und nichts setzen (Spinnweben zerschneidet eine Klinge überall; im Labyrinth und am Tempel darf man Fackeln setzen), Eimer und Feuer
// wirken nicht, keine Enderperle trägt hinein, über dem Labyrinth und im Dungeon keine Schwinge. Wer im Kreativmodus spielt, ist frei.
import { BlockTypes, system, world } from "@minecraft/server";
import { answer } from "../core/bus.js";
import { give } from "../core/effects.js";
import { everyone } from "../core/everyone.js";
import { sound } from "../core/fx.js";
import { actionbar, t } from "../core/text.js";
import { every, guard } from "../core/time.js";
import { standNear } from "../core/walk.js";
import { isBlade } from "../core/webs.js";
import { placeAt } from "../world/places.js";
import { plays } from "./record.js";
import { THEMES } from "./theme.js";

const REALMS = new Set(THEMES.map(theme => theme.world));
export const inRealm = dimension => REALMS.has(dimension.id);

/** Das große Heckenlabyrinth: 17 × 17 Zellen zu vier Blöcken, fünf Blöcke hoch; so weit darüber hinaus wirkt der Bann. */
const MAZE = { half: 34, top: 5, pitch: 4, cells: 17, margin: 4 };
const DUNGEON = { name: "dungeon", broke: "message.kingdomsatwar.dungeon.forbidden", placed: "message.kingdomsatwar.dungeon.forbidden", leap: "message.kingdomsatwar.dungeon.no_leap", wings: "message.kingdomsatwar.dungeon.no_wings" };
const LABYRINTH = { name: "labyrinth", torches: true, broke: "message.kingdomsatwar.labyrinth.no_break", placed: "message.kingdomsatwar.labyrinth.no_place", leap: "message.kingdomsatwar.labyrinth.no_leap",
  wings: "message.kingdomsatwar.labyrinth.no_wings" };
const TEMPLE = { name: "trap_temple", torches: true, broke: "message.kingdomsatwar.desert_ward.no_break", placed: "message.kingdomsatwar.desert_ward.no_place" };

const inMaze = (place, { x, y, z }, more = 0) => Math.abs(x - place.x) <= MAZE.half + MAZE.margin + more && Math.abs(z - place.z) <= MAZE.half + MAZE.margin + more && y >= place.y - 6 - more && y <= place.y + MAZE.top + 6 + more;
/** Welcher Bann auf dieser Stelle liegt – oder undefined. */
export function wardAt(dimension, at, more = 0) {
  if (inRealm(dimension)) return DUNGEON;
  if (dimension.id !== "minecraft:overworld") return undefined;
  const place = placeAt(dimension, at, more);
  if (place?.kind === "labyrinth") return inMaze(place, at, more) ? LABYRINTH : undefined;
  return place?.kind === "trap_temple" ? TEMPLE : undefined;
}
/** Wer im Kreativ- oder Zuschauermodus spielt, für den gilt kein Bann. */
const bound = player => plays(player);

const told = new Map();
/** Ein Hinweis über der Schnellleiste – derselbe höchstens alle drei Sekunden. */
function notice(player, key) {
  const id = `${player.id} ${key}`, now = system.currentTick;
  if (now - (told.get(id) ?? -60) < 60) return;
  if (told.size > 200) told.clear();
  told.set(id, now);
  system.run(() => player.isValid && actionbar(player, "§e", t(key)));
}

const TORCH = /^minecraft:(soul_|copper_|redstone_)?torch$/;
/** Eine Klinge zerschneidet Spinnweben, auch unter dem Bann. */
const cutsWeb = (block, stack) => /(^|[:_])web$|cobweb$/.test(block.typeId) && (isBlade(stack) || /shears$/.test(stack?.typeId ?? ""));
/** Darf er diesen Block abbauen? */
export function mayBreak(player, block, stack) {
  if (!bound(player)) return true;
  const ward = wardAt(block.dimension, block.location);
  return !ward || (ward.torches && TORCH.test(block.typeId)) || cutsWeb(block, stack) || ward;
}
world.beforeEvents.playerBreakBlock.subscribe(guard("Bann: Abbauen", event => {
  const may = mayBreak(event.player, event.block, event.itemStack);
  if (may === true) return;
  event.cancel = true;
  notice(event.player, may.broke);
}));
// (für alles, was mehr als einen Block auf einmal mitnimmt: Druckwellen, Hämmer, Magie)
answer("may_break", ({ player, block }) => (block?.isValid === false || !block ? (inRealm(player.dimension) && bound(player) ? false : undefined) : mayBreak(player, block) === true ? undefined : false));

/** Was etwas in die Welt setzt, obwohl es kein Block ist. */
const TOOLS = /(water|lava|snow|fish|axolotl|tadpole|cod|salmon|puffer)[a-z_]*bucket$|flint_and_steel$|fire_charge$|_spawn_egg$|boat$|minecart$|end_crystal$|armor_stand$|item_frame$|painting$|_seeds$|bone_meal$/;
const isBlock = id => !!BlockTypes.get(id);
/** Setzt er damit etwas? (An Truhen, Hebeln, Türen tut die Hand etwas anderes, solange er sich nicht duckt.) */
const HANDY = /chest$|barrel$|lever$|_button$|_door$|trapdoor$|fence_gate$|_table$|furnace$|smoker$|anvil$|grindstone$|bell$|lectern$|altar$|shrine$|well$|book$|sconce$|idol$|symbol_stone$|mirror$|shelf$|jukebox$|noteblock$|cauldron$|brewing_stand$|pot$/;
world.beforeEvents.playerInteractWithBlock.subscribe(guard("Bann: Setzen", event => {
  const { player, itemStack, block } = event;
  if (!itemStack || !bound(player)) return;
  const { typeId } = itemStack, block_ = isBlock(typeId);
  if (!block_ && !TOOLS.test(typeId)) return;
  if (HANDY.test(block.typeId) && !player.isSneaking) return;
  const ward = wardAt(block.dimension, block.location);
  if (!ward || (ward.torches && TORCH.test(typeId))) return;
  event.cancel = true;
  notice(player, ward.placed);
}));
const LEAP = /ender_pearl$|chorus_fruit$/;
world.beforeEvents.itemUse.subscribe(guard("Bann: Benutzen", event => {
  const { source: player, itemStack } = event;
  if (!itemStack || !bound(player)) return;
  const leaps = LEAP.test(itemStack.typeId), pours = !leaps && /(water|lava|snow)_bucket$/.test(itemStack.typeId);
  if (!leaps && !pours) return;
  const ward = wardAt(player.dimension, player.location, pours ? 7 : 0);
  if (!ward || (leaps && !ward.leap)) return;
  event.cancel = true;
  notice(player, leaps ? ward.leap : ward.placed);
}));
// Von draußen ins Labyrinth geworfen: Die Perle landet, aber sie trägt nicht
world.afterEvents.projectileHitBlock.subscribe(guard("Bann: Enderperle", ({ projectile, source, location, dimension }) => {
  if (projectile?.isValid && projectile.typeId === "minecraft:ender_pearl" && source?.typeId === "minecraft:player" && bound(source) && wardAt(dimension, location)?.leap) leapt.set(source.id, { at: source.location, tick: system.currentTick, key: wardAt(dimension, location).leap });
}));
const leapt = new Map();
world.beforeEvents.explosion.subscribe(guard("Bann: Explosion", event => {
  const { dimension } = event;
  if (inRealm(dimension)) return event.setImpactedBlocks([]);
  if (dimension.id !== "minecraft:overworld") return undefined;
  const blocks = event.getImpactedBlocks(), kept = blocks.filter(block => !wardAt(dimension, block.location));
  if (kept.length !== blocks.length) event.setImpactedBlocks(kept);
  return undefined;
}));

/** Wer auf den Mauern des Labyrinths steht, den setzt die Hecke in den Gang darunter. */
function setDown(player, place) {
  const { x, z } = player.location, cell = (v, middle) => middle - MAZE.half + Math.max(0, Math.min(MAZE.cells - 1, Math.round((Math.floor(v) - middle + MAZE.half - 2) / MAZE.pitch))) * MAZE.pitch + 2;
  const middle = { x: cell(x, place.x), y: place.y, z: cell(z, place.z) }, to = standNear(player.dimension, middle, { to: 2, up: 1, down: 1 }) ?? { x: middle.x + 0.5, y: middle.y, z: middle.z + 0.5 };
  player.teleport(to, { keepVelocity: false });
  sound(player.dimension, "AZALEA_LEAVES_BREAK", to, { pitch: 0.7 });
  notice(player, "message.kingdomsatwar.labyrinth.no_walls");
}
let turn = 0;
every(2, () => {
  turn++;
  for (const player of everyone()) {
    const gliding = player.isGliding;
    if ((!gliding && turn % 5) || !bound(player)) continue;
    const back = leapt.get(player.id);
    if (back) {
      leapt.delete(player.id);
      if (system.currentTick - back.tick < 20 && wardAt(player.dimension, player.location)) {
        player.teleport(back.at, { keepVelocity: false });
        notice(player, back.key);
        continue;
      }
    }
    const { dimension, location: at } = player;
    if (inRealm(dimension)) {
      if (!gliding) continue;
      give(player, "flight_ban", 40, 0, { quiet: true });
      player.addEffect("slow_falling", 60, { showParticles: false });
      notice(player, DUNGEON.wings);
      continue;
    }
    if (dimension.id !== "minecraft:overworld") continue;
    const place = placeAt(dimension, at, 0);
    if (place?.kind !== "labyrinth") continue;
    if (gliding && at.y >= place.y - 6) {
      give(player, "flight_ban", 40, 0, { quiet: true });
      player.addEffect("slow_falling", 200);
      notice(player, LABYRINTH.wings);
    } else if (player.isOnGround && Math.abs(at.x - place.x - 0.5) <= MAZE.half + 0.8 && Math.abs(at.z - place.z - 0.5) <= MAZE.half + 0.8 && at.y >= place.y + MAZE.top - 0.01 && at.y <= place.y + MAZE.top + 4) setDown(player, place);
  }
}, "Banne");
