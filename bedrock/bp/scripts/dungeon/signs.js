// Was man einem Dungeon ansieht: Das Fallenfinder-Amulett zeigt alle Fallen ringsum, die Seelenglocke für einen Augenblick auch weiter fort – unter dem
// Fluch „Trügerische Zeichen“ aber auch welche, die es nicht gibt. Der Talisman der Wahrheit nennt die Flüche und Segen beim Namen.
import { system, world } from "@minecraft/server";
import { answer, ask, on } from "../core/bus.js";
import { particle, soundTo } from "../core/fx.js";
import { join, t, tell } from "../core/text.js";
import { every } from "../core/time.js";
import { isFirm } from "../world/ground.js";
import { truth } from "./banes.js";
import { DungeonBane } from "./generated/bane.js";
import { DungeonRealm } from "./generated/plan.js";
import { floorMod, mix } from "./java.js";
import { onGone } from "./passage.js";
import { dungeonOf, plays, visited } from "./record.js";
import { trapsNear } from "./traps.js";

const AMULET = "kingdomsatwar:trap_finder_amulet", TALISMAN = "kingdomsatwar:truth_talisman", REACH = 10, MOST = 60;
const wears = (player, id) => !!ask("worn", { player }, [])?.includes(id);
answer("sees_truth", ({ player }) => (player?.isValid && wears(player, TALISMAN)) || undefined);
/** Spieler -> { until, radius } (Seelenglocke) */
const revealed = new Map();
on("reveal_traps", ({ player, ticks = 200, radius = 24 }) => void (dungeonOf(player) && revealed.set(player.id, { until: system.currentTick + ticks, radius })));

const COLORS = [0xc03030, 0xd08020, 0x8040c0, 0x30a0c0];
/** Fallen, die es nicht gibt: je Dungeon und Ort immer dieselben, auf freiem Boden. */
export function fakes(dungeon, player, radius) {
  const { x, y, z } = player.location, y0 = DungeonRealm.floorY(Math.max(0, dungeon.floorOf(player.location))), out = [];
  for (let gx = Math.floor((x - radius) / 5); gx <= Math.floor((x + radius) / 5); gx++) for (let gz = Math.floor((z - radius) / 5); gz <= Math.floor((z + radius) / 5); gz++) {
    const hash = mix(dungeon.seed ^ Math.imul(gx, 0x9e3779b9) ^ Math.imul(gz, 0xc2b2ae3d) ^ y0);
    if (floorMod(hash, 7)) continue;
    const at = { x: gx * 5 + floorMod(hash >>> 8, 5), y: y0, z: gz * 5 + floorMod(hash >>> 16, 5) };
    if ((at.x + 0.5 - x) ** 2 + (y0 - y) ** 2 + (at.z + 0.5 - z) ** 2 > radius * radius) continue;
    if (dungeon.dimension.getBlock(at)?.isAir && isFirm(dungeon.dimension.getBlock({ ...at, y: y0 - 1 }))) out.push({ at: { x: at.x + 0.5, y: y0 + 0.05, z: at.z + 0.5 }, color: COLORS[floorMod(hash >>> 24, 4)] });
  }
  return out;
}
/** Wie weit jemand gerade Fallen sieht (0: gar nicht). */
function sight(player) {
  const seen = revealed.get(player.id), bell = seen && seen.until >= system.currentTick ? seen.radius : 0;
  if (seen && !bell) revealed.delete(player.id);
  return Math.max(bell, wears(player, AMULET) ? REACH : 0);
}

/** Spieler -> was ihm der Talisman zuletzt verriet */
const told = new Map();
onGone(player => told.delete(player.id));
world.afterEvents.playerLeave.subscribe(({ playerId }) => [told, revealed].forEach(map => map.delete(playerId)));
function reveal(player, dungeon) {
  const { banes } = dungeon, key = `${dungeon.index}:${DungeonBane.ids(banes)}`, says = (name, ...args) => t(`message.kingdomsatwar.truth_talisman.${name}`, ...args);
  if (told.get(player.id) === key) return;
  told.set(player.id, key);
  if (!banes.length) return void tell(player, "§d", says("none"));
  for (const bane of banes) {
    const kind = bane.curse() ? join("§c", t("dungeon.kingdomsatwar.curse")) : join("§a", t("dungeon.kingdomsatwar.blessing"));
    tell(player, "§d", says("reveal", join(kind, ": ", t(`dungeon.kingdomsatwar.bane.${bane.id()}`), "§r")));
    tell(player, join("§7§o", t(`dungeon.kingdomsatwar.bane.${bane.id()}.desc`)));
  }
  if (banes.some(bane => bane.curse())) tell(player, "§3", says("weakened"));
  soundTo(player, "AMETHYST_BLOCK_CHIME", { pitch: 0.7 });
}

every(20, () => {
  for (const dungeon of visited()) for (const player of dungeon.people) {
    if (!player.isValid || player.getGameMode() === "Spectator") continue;
    const radius = sight(player);
    if (radius) {
      const marks = trapsNear(dungeon, player, radius);
      if (dungeon.has(DungeonBane.DECEPTIVE_SIGNS) && plays(player)) marks.push(...fakes(dungeon, player, radius));
      for (const { at, color } of marks.slice(0, MOST)) particle(player, "dust", at, { color, size: 1.1 });
    }
    if (truth(player)) reveal(player, dungeon);
  }
}, "Zeichen im Dungeon");
