// Zusehen: Wer im Dungeon fällt, während andere darin weiterkämpfen, darf ihnen durch ihre Augen zusehen (Ducken: der Nächste, Springen: heim) – und am
// Wiederbelebungsschrein zurückgeholt werden, mit allem, was er verlor. Wer gefallen ist, kommt nicht wieder hinein, solange noch andere darin sind.
import { InputButton, system, world } from "@minecraft/server";
import { ask, emit } from "../core/bus.js";
import { alive } from "../core/combat.js";
import { confirm } from "../core/menu.js";
import { dismount, lightly } from "../core/riding.js";
import { gone, large, mark } from "../core/screen.js";
import { standNear } from "../core/walk.js";
import { actionbar, t } from "../core/text.js";
import { guard, later, report } from "../core/time.js";
import { HEART } from "../story/icons.js";
import { onDying, onEnter, onReturn, sendHome, slotsOf } from "./passage.js";
import { byIndex } from "./record.js";
import { say, word } from "./words.js";

const NOTE = "kaw:dungeon_zuschauer";
/** Wer zusieht: { player, dungeon, target, sneaks, jumps } */
const watchers = new Map();
/** Wer eben gefallen ist: Kennung -> { dungeon, items: [[Platz, Stapel]], xp } */
const fallen = new Map();
/** Dungeon -> Kennungen derer, die darin starben */
const barred = new Map();

export const watching = player => watchers.has(player?.id);
/** Wem man in diesem Dungeon zusehen kann. */
const targets = (dungeon, watcher) => dungeon.party.filter(player => player.id !== watcher.id);

// ------------------------------------------------------------------------------------------------ Gefallen
onDying((player, dungeon) => {
  if (dungeon.collapsed) return;
  (barred.get(dungeon.index) ?? barred.set(dungeon.index, new Set()).get(dungeon.index)).add(player.id);
  fallen.delete(player.id);
  if (!targets(dungeon, player).length) return;
  // (alles, was er bei sich hat – bevor abgerechnet wird; seine Erfahrung bekommt er am Schrein zurück, also verstreut er sie nicht)
  const items = [...slotsOf(player)].map((slot, i) => [i, slot.hasItem() ? slot.getItem() : undefined]).filter(([, stack]) => stack);
  fallen.set(player.id, { dungeon, items, xp: player.getTotalXp() });
  player.resetLevel();
});
onEnter((player, gate, dungeon) => {
  if (!dungeon || !barred.get(dungeon.index)?.has(player.id)) return undefined;
  if (targets(dungeon, player).length) return word("fallen_barred");
  barred.delete(dungeon.index);
  return undefined;
});
// Er steht wieder vor dem Schlund: Will er zusehen?
onReturn(async (player, dungeon) => {
  if (!fallen.has(player.id) || !targets(dungeon, player).length) return void fallen.delete(player.id);
  say(player, "§7", "watch_offer");
  await system.waitTicks(20);
  const wants = player.isValid && (await confirm(player, { title: t("kaw.dungeon.watch.title"), body: word("watch_offer"), yes: t("kaw.dungeon.watch.yes"), no: t("kaw.dungeon.watch.no") }));
  if (!player.isValid) return undefined;
  if (wants && alive(player) && begin(player, dungeon)) return undefined;
  // (wer nicht zusieht, kommt nicht am Schrein zurück – was er verlor, bleibt verloren)
  fallen.delete(player.id);
  if (wants) say(player, "§6", "watch_none");
  return undefined;
});

// ------------------------------------------------------------------------------------------------ Zusehen
let running;
/** Beginnt das Zusehen; false, wenn niemand mehr darin ist. */
export function begin(player, dungeon) {
  const [first] = dungeon.collapsed || watching(player) ? [] : targets(dungeon, player);
  if (!first) return false;
  player.setDynamicProperty(NOTE, JSON.stringify({ n: dungeon.index, mode: player.getGameMode() }));
  // (er steht vor dem Schlund: Dorthin kehrt er zurück, ob er nun aufhört zuzusehen oder am Schrein wieder mitspielt)
  if (!dungeon.returnOf(player)) dungeon.remember(player, { d: player.dimension.id, ...player.location, yaw: player.getRotation().y });
  lightly(player, () => {
    dismount(player);
    player.setGameMode("Spectator");
    player.teleport(first.isValid ? first.getHeadLocation() : player.location, { dimension: first.isValid ? dungeon.dimension : player.dimension });
    watchers.set(player.id, { player, dungeon, target: first, mode: "Survival", sneaks: true, jumps: true, turn: 0 });
    say(player, "§7", "watch_begin");
    running ??= system.runInterval(guard("Zusehen", follow), 2);
  });
  return true;
}
const pressed = (player, button) => player.inputInfo.getButtonState(button) === "Pressed";
// (nachgesehen wird nur jeden zweiten Tick: Ein kurzer Druck, 50 bis 100 ms, fiele sonst jedes vierte Mal durch)
world.afterEvents.playerButtonInput.subscribe(({ player, button, newButtonState }) => {
  const own = newButtonState === "Pressed" && watchers.get(player.id);
  if (own) own.tapped = { ...own.tapped, [button]: true };
});
function follow() {
  for (const own of watchers.values()) {
    const { player, dungeon } = own;
    if (!player.isValid) {
      watchers.delete(player.id);
      continue;
    }
    if (player.getGameMode() !== "Spectator") {
      // (jemand hat seine Spielart geändert: Dann ist das Zusehen einfach vorbei)
      release(player);
      continue;
    }
    const list = dungeon.collapsed ? [] : targets(dungeon, player);
    if (!list.length) {
      stop(player, "watch_end");
      continue;
    }
    // erst ein neuer Druck zählt
    const jumps = pressed(player, InputButton.Jump), sneaks = pressed(player, InputButton.Sneak), { tapped = {} } = own;
    if (tapped.Jump || jumps && !own.jumps) {
      stop(player, "watch_left");
      continue;
    }
    if (tapped.Sneak || sneaks && !own.sneaks || !list.includes(own.target)) own.target = next(list, own.target);
    Object.assign(own, { jumps, sneaks, tapped: {} });
    look(own);
  }
  if (watchers.size) return;
  system.clearRun(running);
  running = undefined;
}
/** Wem man als Nächstes zusieht. */
export const next = (list, last) => list[(list.findIndex(player => player.id === last?.id) + 1) % list.length];
/** Durch die Augen des anderen: Die Kamera folgt seinem Kopf, der Zuschauer schwebt unsichtbar bei ihm (damit die Gegend geladen bleibt). */
function look(own) {
  const { player, target } = own, head = target.getHeadLocation(), at = player.location;
  if (Math.hypot(head.x - at.x, head.y - at.y, head.z - at.z) > 3 || player.dimension.id !== target.dimension.id) player.teleport(head, { dimension: target.dimension });
  try {
    player.camera.setCamera("minecraft:free", { location: head, rotation: target.getRotation(), easeOptions: { easeTime: 0.12, easeType: "Linear" } });
  } catch (error) {
    if (!own.told) report("Zusehen", error);
    own.told = true;
  }
  if (own.turn++ % 4 === 0) tellWhom(player, target);
}
/** Wem er zusieht, wie viele von dessen zehn Herzen noch voll sind, und welche Taste was tut (tools/kaw/anzeigen.py, `gaze`). */
function tellWhom(player, target) {
  const { currentValue, effectiveMax } = target.getComponent("minecraft:health"), halves = Math.ceil((20 * currentValue) / Math.max(1, effectiveMax));
  const whom = t("hud.kingdomsatwar.dungeon_watch.watching", target.name), keys = t("kaw.dungeon.watch.hint");
  // (jedes halbe Herz ist vier Bildpunkte breit)
  if (!ask("plain_screen", { player }, false)) mark(player, "kaw:blick", [`${large(player) ? "g" : "k"}01x${halves >= 20 ? "0000" : gone((4 * halves + 0.5) / 81)}`, "§r", whom, "\n§r\n§7", keys]);
  else if (watchers.get(player.id)?.turn % 20 < 4) actionbar(player, "§7", whom, " §c", HEART, ` ${Math.ceil(currentValue / 2)}`, " §8· ", keys);
}
/** Er sieht nicht mehr zu (und ist noch, wo er ist). */
function release(player) {
  watchers.delete(player.id);
  if (!player.isValid) return "Survival";
  mark(player, "kaw:blick");
  let mode = "Survival";
  try {
    ({ mode } = JSON.parse(player.getDynamicProperty(NOTE) ?? "{}"));
  } catch {
    // dann eben gewöhnlich
  }
  player.setDynamicProperty(NOTE, undefined);
  player.camera.clear();
  return mode ?? "Survival";
}
/** Das Zusehen ist vorbei: in seiner Spielart von vorher vor den Schlund. */
export function stop(player, why) {
  const { dungeon } = watchers.get(player.id) ?? {}, mode = release(player);
  fallen.delete(player.id);
  player.setGameMode(mode);
  sendHome(player, dungeon);
  if (why) say(player, "§6", why);
}
// Wer beim Zusehen die Welt verließ, steht beim nächsten Mal wieder draußen
world.afterEvents.playerSpawn.subscribe(guard("Zuschauer kehrt zurück", ({ player, initialSpawn }) => {
  const text = initialSpawn && player.getDynamicProperty(NOTE);
  if (!text) return;
  const dungeon = byIndex(JSON.parse(text).n);
  later(10, () => {
    if (!player.isValid) return;
    player.setGameMode(release(player));
    sendHome(player, dungeon);
    say(player, "§6", "watch_left");
  }, "Zuschauer kehrt zurück");
}));
world.afterEvents.playerLeave.subscribe(({ playerId }) => {
  watchers.delete(playerId);
  fallen.delete(playerId);
});

// ------------------------------------------------------------------------------------------------ Am Schrein zurückgeholt
/** Wer in diesem Dungeon zusieht, kommt zurück: vor den Schrein, mit allem, was er hatte, halbem Leben und drei Sekunden Schutz. */
export function revive(dungeon, shrine, [dx, dz], user) {
  if (!dungeon || dungeon.collapsed || !alive(user)) return 0;
  let back = 0;
  for (const { player, dungeon: theirs } of [...watchers.values()]) {
    if (theirs !== dungeon || !player.isValid || player.id === user.id) continue;
    const mode = release(player), lost = fallen.get(player.id);
    fallen.delete(player.id);
    barred.get(dungeon.index)?.delete(player.id);
    player.setGameMode(mode);
    if (lost) restore(player, lost);
    const side = [0, 1, -1, 2, -2][back % 5], front = { x: shrine.x + 0.5 + dx * 2 + dz * side, y: shrine.y, z: shrine.z + 0.5 + dz * 2 + dx * side };
    const at = standNear(dungeon.dimension, front, { to: 2, up: 1, down: 1 }) ?? user.location;
    player.teleport(at, { dimension: dungeon.dimension, facingLocation: { x: shrine.x + 0.5, y: shrine.y + 1, z: shrine.z + 0.5 }, keepVelocity: false });
    const life = player.getComponent("minecraft:health");
    life.setCurrentValue(Math.max(1, life.effectiveMax * 0.5));
    player.addEffect("resistance", 60, { amplifier: 4, showParticles: false });
    say(player, "§6", "shrine_revived", user.name);
    back++;
  }
  return back;
}
function restore(player, { items, xp }) {
  const slots = [...slotsOf(player)];
  for (const slot of slots) if (slot.hasItem()) slot.setItem(undefined);
  for (const [i, stack] of items) {
    try {
      slots[i].setItem(stack);
    } catch {
      player.dimension.spawnItem(stack, player.location);
    }
  }
  player.resetLevel();
  player.addExperience(xp);
  emit("xp_given", { player, amount: xp });
}
