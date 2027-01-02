// Der Sarg (wie CoffinBlock in der Java-Mod): Am Tag legt sich ein Vampir hinein, der Deckel schließt sich, und wenn genug schlafen, bricht die Nacht
// herein. Er ist dann auch der Ort, an dem er wieder aufwacht, wenn er stirbt. Nachts findet er darin keine Ruhe, und wer kein Vampir ist, legt
// sich in keinen Sarg. Bedrock kennt nur Betten, darum macht das hier ein eigener Schlaf: Der Bildschirm wird dunkel, wer sich duckt, steht auf.
import { InputPermissionCategory, world } from "@minecraft/server";
import { block } from "../../core/components.js";
import { onDamage } from "../../core/damage.js";
import { sound } from "../../core/fx.js";
import { onJoin } from "../../core/stats.js";
import { actionbar, t } from "../../core/text.js";
import { every, later } from "../../core/time.js";
import { DAY, setAhead, clockAhead } from "../clock.js";
import { feat, overworldPlayers } from "../frame.js";
import { blockAt } from "../land.js";
import { blink } from "../veil.js";
import { isBat, revert } from "./bat.js";
import { isVampire, of, phase, vampires } from "./state.js";

export const COFFIN = "kingdomsatwar:coffin";
const PART = "minecraft:multi_block_part", FACING = "minecraft:cardinal_direction", OCCUPIED = "kaw:occupied";
const NIGHT = 13000, REST = 100;
const STEP = { north: { x: 0, z: -1 }, south: { x: 0, z: 1 }, east: { x: 1, z: 0 }, west: { x: -1, z: 0 } };
/** Spieler-Kennung -> { player, at (Kopfteil), ticks } */
const sleepers = new Map();
/** Särge, in denen ein Vampir schläft (mob.js, villages.js): „x,y,z“ des Kopfteils -> sein Name */
export const occupiedBy = new Map();
export const keyOf = ({ x, y, z }) => `${x},${y},${z}`;

/** Kopf- und Fußteil des Sargs, zu dem dieser Block gehört: { head, foot, facing } */
export function partsOf(target) {
  if (!target?.isValid || target.typeId !== COFFIN) return undefined;       // (die Gegend kann im selben Augenblick entladen sein)
  const facing = target.permutation.getState(FACING) ?? "north", { x, z } = STEP[facing] ?? STEP.north, at = target.location;
  const part = target.permutation.getState(PART) ?? 0, other = part === 0 ? { x: at.x + x, y: at.y, z: at.z + z } : { x: at.x - x, y: at.y, z: at.z - z };
  return part === 0 ? { foot: at, head: other, facing } : { foot: other, head: at, facing };
}
/** Schließt oder öffnet den Deckel. */
export function lid(dimension, parts, closed) {
  for (const at of [parts.head, parts.foot]) {
    const half = blockAt(dimension, at);
    if (half?.typeId === COFFIN && half.permutation.getState(OCCUPIED) !== closed) half.setPermutation(half.permutation.withState(OCCUPIED, closed));
  }
  sound(dimension, closed ? "WOODEN_TRAPDOOR_CLOSE" : "WOODEN_TRAPDOOR_OPEN", parts.head, closed ? { volume: 0.9, pitch: 0.55 } : { volume: 0.6, pitch: 0.6 });
  sound(dimension, closed ? "CHEST_CLOSE" : "CHEST_OPEN", parts.head, { volume: closed ? 0.6 : 0.7, pitch: 0.5 });
}

const say = (player, key, ...args) => actionbar(player, "§7", t(`block.kingdomsatwar.coffin.${key}`, ...args));
export const resting = player => sleepers.has(player.id);

/** Er legt sich hinein – oder sagt, warum nicht. */
export function lieDown(player, target) {
  const parts = partsOf(target);
  if (!parts || resting(player)) return false;
  const inside = occupiedBy.get(keyOf(parts.head));
  if (inside) return say(player, "sleeper", inside), false;
  if (!isVampire(player)) return say(player, "not_vampire"), false;
  if (target.permutation.getState(OCCUPIED)) {
    if ([...sleepers.values()].some(other => keyOf(other.parts.head) === keyOf(parts.head))) return false;
    // (jemand hat die Welt verlassen, während er darin lag)
    lid(target.dimension, parts, false);
  }
  // sein Ort zum Wiederkommen, auch wenn er jetzt nicht schläft
  player.setSpawnPoint({ dimension: target.dimension, ...parts.head });
  if (phase(player) !== "day") return say(player, "no_sleep"), false;
  if (isBat(player)) revert(player, "gone");
  const own = of(player);
  own.resting = true;
  vampires.touch(player);
  const { x, z } = STEP[parts.facing], back = { ...player.location };
  sleepers.set(player.id, { player, parts, dimension: target.dimension, ticks: 0, back });
  lid(target.dimension, parts, true);
  player.teleport({ x: parts.head.x + 0.5 - x * 0.3, y: parts.head.y + 0.85, z: parts.head.z + 0.5 - z * 0.3 }, { rotation: { x: -70, y: Math.atan2(-x, z) * 180 / Math.PI } });
  for (const what of [InputPermissionCategory.Movement, InputPermissionCategory.Jump]) player.inputPermissions.setPermissionCategory(what, false);
  player.playAnimation("animation.player.sleeping", { controller: "kaw_sleep", blendOutTime: 0.2, stopExpression: "query.is_sneaking" });
  blink(player, { red: 0.02, green: 0, blue: 0.01 }, 2.5, 4, 0.8);
  actionbar(player, "§8", t("kaw.events.vampire.resting"));
  return true;
}
/** Er steht auf. */
export function rise(player) {
  const sleeper = sleepers.get(player.id);
  sleepers.delete(player.id);
  if (!player.isValid) return;
  const own = of(player);
  if (own.resting) {
    own.resting = undefined;
    vampires.touch(player);
  }
  for (const what of [InputPermissionCategory.Movement, InputPermissionCategory.Jump]) player.inputPermissions.setPermissionCategory(what, true);
  if (!sleeper) return;
  lid(sleeper.dimension, sleeper.parts, false);
  player.playAnimation("animation.kaw.vampire_bat.show", { controller: "kaw_sleep", blendOutTime: 0 });
  player.camera.clear?.();
  blink(player, { red: 0.02, green: 0, blue: 0.01 }, 0, 0.1, 0.8);
  // (nicht, wenn ihn ein Kampf aus dem Schlaf in eine andere Welt holte: Dort liegt an dieser Stelle nichts)
  if (player.dimension.id === sleeper.dimension.id) player.teleport(sleeper.back);
}

every(10, () => {
  if (!sleepers.size) return;
  for (const [id, sleeper] of [...sleepers]) {
    const { player, parts, dimension } = sleeper;
    if (!player.isValid) {
      sleepers.delete(id);
      lid(dimension, parts, false);
      continue;
    }
    sleeper.ticks += 10;
    if (player.isSneaking || !partsOf(blockAt(dimension, parts.head)) || phase(player) !== "day" || !isVampire(player)) rise(player);
    else if (sleeper.ticks % 60 === 0) blink(player, { red: 0.02, green: 0, blue: 0.01 }, 0, 4, 0.8);
  }
  // Schlafen genug (in Betten oder Särgen), wird es Nacht
  const awake = overworldPlayers().filter(player => player.getGameMode() !== "Spectator"), rested = [...sleepers.values()].filter(s => s.ticks >= REST).length + awake.filter(player => player.isSleeping).length;
  if (!rested || rested < Math.max(1, Math.ceil(awake.length * (world.gameRules.playersSleepingPercentage ?? 100) / 100))) return;
  const now = world.getAbsoluteTime() - clockAhead();
  if (clockAhead()) setAhead(0);
  world.setAbsoluteTime(Math.floor(now / DAY) * DAY + NIGHT);
  for (const { player } of [...sleepers.values()]) {
    feat(player, "hero/coffin");
    rise(player);
  }
}, "Sarg");
onDamage("Sarg", 190, hit => {
  if (hit.target.typeId === "minecraft:player" && resting(hit.target) && hit.cause === "suffocation") hit.cancel = true;
  else if (hit.target.typeId === "minecraft:player" && resting(hit.target)) later(1, () => rise(hit.target), "Sarg");
});
onJoin(player => {
  if (of(player).resting) rise(player);
});

block(COFFIN, {
  onPlayerInteract({ player, block: target }) {
    if (player) later(1, () => player.isValid && lieDown(player, blockAt(target.dimension, target.location)), "Sarg");
  },
});
