// Selbst im Zelt schlafen. Ein eigener Block kann in Bedrock kein Bett sein – darum legt dieses Modul den Spieler hin, wartet, bis alle schlafen (im
// Zelt oder im Bett), und lässt es Morgen werden. Wie beim Bett: Wer hier lag, wacht nach einem Tod auch hier wieder auf.
import { InputPermissionCategory, system, world } from "@minecraft/server";
import { ask } from "../../core/bus.js";
import { everyone } from "../../core/everyone.js";
import { isNight, thundering } from "../../core/sky.js";
import { actionbar, t } from "../../core/text.js";
import { every, guard } from "../../core/time.js";
import { kindOf } from "../sides.js";

const DAY = 24000, LONG = 100, LYING = "kaw_in_tent", MOVES = [InputPermissionCategory.Movement, InputPermissionCategory.Jump];
/** Spieler -> { player, tent, since } */
const sleepers = new Map();
export const asleep = player => sleepers.has(player.id);
/** Hat ihn etwas fortgetragen, während er schlief (ein Boss zog alle ringsum in seine Kampfwelt)? */
const carriedOff = (player, { head }) => player.dimension.id !== "minecraft:overworld" || Math.hypot(player.location.x - head.x - 0.5, player.location.z - head.z - 0.5) > 4;

export function bedDown(player, tent) {
  if (sleepers.has(player.id)) return;
  if ([...sleepers.values()].some(own => own.tent === tent)) return void actionbar(player, "§7", t("tile.bed.occupied"));
  const { head, foot, side } = tent;
  player.setSpawnPoint({ dimension: player.dimension, x: foot.x - side[0], y: foot.y, z: foot.z - side[1] });
  if (!isNight(player) && !thundering()) return void actionbar(player, "§7", t("tile.bed.noSleep"));
  const reason = ask("no_sleep", { player });
  if (reason) return void actionbar(player, ...[reason].flat());
  const danger = player.dimension.getEntities({ location: head, maxDistance: 9 }).some(e => kindOf(e).monster || kindOf(e).bandit);
  if (danger) return void actionbar(player, "§c", t("tile.bed.notSafe"));
  sleepers.set(player.id, { player, tent, since: system.currentTick });
  tent.player = player.id;
  const yaw = Math.atan2(side[0], -side[1]) * 180 / Math.PI;
  player.teleport({ x: head.x + 0.5 - side[0] * 0.5, y: head.y + 0.1, z: head.z + 0.5 - side[1] * 0.5 }, { rotation: { x: -20, y: yaw } });
  player.addTag(LYING);
  for (const move of MOVES) player.inputPermissions.setPermissionCategory(move, false);
  player.playAnimation("animation.kaw.war.asleep", { controller: "kaw_bed", stopExpression: "query.life_time < 0", blendOutTime: 0.3 });
  player.camera.fade({ fadeColor: { red: 0.02, green: 0.02, blue: 0.06 }, fadeTime: { fadeInTime: 4, holdTime: 1.5, fadeOutTime: 1 } });
  actionbar(player, "§7", t("kaw.war.tent.sleep"));
}
/** Er darf sich wieder rühren. */
function free(player) {
  player.removeTag(LYING);
  for (const move of MOVES) player.inputPermissions.setPermissionCategory(move, true);
}
export function wakeUp(player) {
  const own = sleepers.get(player.id);
  if (!own) return;
  sleepers.delete(player.id);
  own.tent.player = undefined;
  if (!player.isValid) return;
  free(player);
  player.playAnimation("animation.kaw.war.none", { controller: "kaw_bed" });
  const { foot, side } = own.tent;
  if (!carriedOff(player, own.tent)) player.teleport({ x: foot.x + 0.5 - side[0], y: foot.y, z: foot.z + 0.5 - side[1] });
}
every(10, () => {
  if (!sleepers.size) return;
  for (const { player, since, tent } of [...sleepers.values()]) {
    // Ducken weckt; ein Treffer auch (unten); und wenn es Tag ist, stehen alle auf – oder wenn er gar nicht mehr dort liegt
    if (!player.isValid) sleepers.delete(player.id);
    else if (player.isSneaking && system.currentTick - since > 20 || !isNight(player) && !thundering() || system.currentTick - since > 5 && carriedOff(player, tent)) wakeUp(player);
  }
  const there = everyone().filter(p => p.dimension.id === "minecraft:overworld" && p.getGameMode() !== "Spectator"), need = Math.ceil(there.length * Math.min(100, world.gameRules.playersSleepingPercentage) / 100);
  const lying = there.filter(p => p.isSleeping || sleepers.has(p.id) && system.currentTick - sleepers.get(p.id).since >= LONG);
  if (!lying.length || lying.length < Math.max(1, need) || ![...sleepers.values()].some(s => system.currentTick - s.since >= LONG)) return;
  world.setAbsoluteTime((Math.floor(world.getAbsoluteTime() / DAY) + 1) * DAY);
  if (thundering()) world.getDimension("overworld").setWeather("Clear");
  for (const { player } of [...sleepers.values()]) wakeUp(player);
}, "Zeltruhe");
world.afterEvents.entityHurt.subscribe(({ hurtEntity }) => hurtEntity?.isValid && sleepers.has(hurtEntity.id) && wakeUp(hurtEntity));
world.beforeEvents.playerLeave.subscribe(({ player }) => {
  const own = sleepers.get(player.id);
  if (own) own.tent.player = undefined;
  sleepers.delete(player.id);
});
// Wer im Zelt lag, als die Welt zuging (oder dort starb), käme sonst nie mehr vom Fleck: Das Spiel merkt sich die Sperre
world.afterEvents.playerSpawn.subscribe(guard("Zelt beim Betreten", ({ player }) => {
  if (!player.hasTag(LYING)) return;
  const own = sleepers.get(player.id);
  if (own) own.tent.player = undefined;
  sleepers.delete(player.id);
  free(player);
}));
