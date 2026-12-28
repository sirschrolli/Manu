// Am Boden (wie `Downed` in Java): Wer tödlich getroffen wird, während ein Mitspieler in der Nähe auf den Beinen steht, stirbt nicht gleich. Er
// liegt am Boden, unverwundbar, und kriecht nur noch; ein Freund hilft ihm auf, indem er die Benutzen-Taste auf ihm gedrückt hält oder sich
// neben ihm duckt. Wer nicht warten will, gibt auf und duckt sich selbst. Allein stirbt man wie immer – ebenso in der Leere und gegen fremde Spieler.
// Totems, das Licht der Unsterblichkeit und andere Rettungen kommen vorher an die Reihe.
//
//   ask("downed", { player })                    liegt er am Boden? (mit `seconds: true`: wie viele Sekunden ihm noch bleiben; `share: true`: welcher Teil seiner Zeit)
//   answer("helping_hand", ({ player }) => true)   Segen der Kameradenhilfe (Dungeons): doppelte Zeit, dreimal so schnelles Aufhelfen
import { GameMode, InputPermissionCategory as Input, system, world } from "@minecraft/server";
import { answer, ask, emit } from "../core/bus.js";
import { alive, doom, dooms } from "../core/combat.js";
import { onDamage } from "../core/damage.js";
import { epitaph } from "../core/epitaph.js";
import { everyone } from "../core/everyone.js";
import { particle, sound } from "../core/fx.js";
import { gone, large, mark, unmark } from "../core/screen.js";
import { setStats } from "../core/stats.js";
import { t, tell } from "../core/text.js";
import { every, guard, later, soon } from "../core/time.js";
import { dist } from "../core/vec.js";
import { mountBelow } from "../core/riding.js";
import { worldOption } from "../core/world_options.js";
import { together, wayTo } from "./group.js";
import * as icons from "./icons.js";

/** So lange (Ticks) liegt man, so lange dauert das Aufhelfen, so lange duckt sich, wer aufgibt. */
export const TIME = 600, HELP = 60, GIVE_UP = 40;
export const HELPER_RANGE = 96, REACH = 3.5;
/** Ab hier sagt der Bildschirm einem Mitspieler, was er tun kann. Weiter weg steht da, wo der Gefallene liegt (in Java leuchtet er durch die Wände). */
const HINT = 7;
/** Ein Pfeil dreht sich mit jedem Schritt: Nur seinetwegen kommt höchstens jede Sekunde eine Nachricht (Ticks). */
const WAYS = 20;
const STEP = 2;
const FATAL = new Set(["void", "override", "selfDestruct", "none"]);
const FIELD = "kaw:boden", HINTS = "kaw:hilfe";
const LYING = "kaw:am_boden";
/** Wer liegend die Welt verlässt, entkommt dem Tod nicht – es sei denn, die ganze Welt hält an (dann steht er beim nächsten Mal wieder). */
const SESSION = `${Date.now()}`;

const isPlayer = entity => entity?.typeId === "minecraft:player";
const said = (key, ...args) => t(`group.kingdomsatwar.downed.${key}`, ...args);
const shown = (key, ...args) => t(`hud.kingdomsatwar.downed.${key}`, ...args);

/** Kennung -> { player, cause, killer, death: was alle lesen, wenn er stirbt (core/epitaph.js), blessed, time, left, help, helper, sneaking, ready, alone, beat } */
const falls = new Map();
const finishing = new Set();
export const isDown = player => falls.has(player?.id);
const seconds = fall => Math.max(1, Math.ceil(fall.left / 20));
answer("downed", ({ player, seconds: wanted, share }) => {
  const fall = falls.get(player?.id);
  return fall ? (share ? fall.left / fall.time : wanted ? seconds(fall) : true) : undefined;
});

// ------------------------------------------------------------------------------------------------------------------ Fallen
/** Sind die beiden einander nicht feind? (Gruppe, Bündnis; „feud“ meldet eine Fehde der Reiche) */
const friends = (player, other) => together(player.id, other.id) || ask("friends", { player, other }, false);
const feud = (player, other) => ask("feud", { player, other }, false);
const mortal = player => [GameMode.Survival, GameMode.Adventure].includes(player.getGameMode());

/** Wer könnte ihm aufhelfen: Mitspieler auf den Beinen, in der Nähe, nicht in Fehde. */
export const helpers = player => everyone().filter(other => other.isValid && other.id !== player.id && other.dimension.id === player.dimension.id && alive(other)
  && other.getGameMode() !== GameMode.Spectator && !isDown(other) && !ask("waiting", { player: other }) && dist(other.location, player.location) <= HELPER_RANGE && !feud(player, other));

/** Einander aufhelfen (von Haus aus an): Ohne stirbt jeder gleich. */
const helpUp = worldOption("helpUp", { order: 80, value: true });
const holdsTotem = player => ["Mainhand", "Offhand"].some(slot => player.getComponent("minecraft:equippable")?.getEquipment(slot)?.typeId === "minecraft:totem_of_undying");
/** Käme dieser Tod für das Aufhelfen in Frage? */
export function catchable(player, hit) {
  if (FATAL.has(hit.cause) || !mortal(player) || finishing.has(player.id) || isDown(player) || holdsTotem(player) || ask("dies_soon", { player }, false)) return false;
  return !isPlayer(hit.attacker) || hit.attacker.id === player.id || friends(player, hit.attacker);
}

// Zuallererst: Wer liegt, schlägt nicht zu und nimmt keinen Schaden mehr – nur ein fremder Spieler kann es zu Ende bringen
onDamage("Am Boden", 1, hit => {
  if (!falls.size) return;
  const { target, attacker } = hit;
  if (isPlayer(attacker) && isDown(attacker) && hit.melee && !hit.projectile) return void (hit.cancel = true);
  if (!isPlayer(target) || !isDown(target) || finishing.has(target.id) || FATAL.has(hit.cause)) return;
  hit.cancel = true;
  if (isPlayer(attacker) && attacker.id !== target.id && !friends(target, attacker)) {
    const { cause } = hit;
    soon(() => finish(target, { cause, killer: attacker.id }), "Am Boden");
  }
});
// … und ganz zuletzt: Nichts hat ihn gerettet, aber es ist jemand da
onDamage("Aufhelfen", 298, hit => {
  const { target } = hit;
  if (!isPlayer(target) || hit.amount < hit.health || !helpUp() || !catchable(target, hit) || !helpers(target).length) return;
  hit.cancel = true;
  const blessed = !!ask("helping_hand", { player: target }, false), time = blessed ? 2 * TIME : TIME;
  falls.set(target.id, { player: target, cause: hit.cause, killer: hit.attacker?.id, death: doom(), blessed, time, left: time, help: 0, helper: undefined, sneaking: 0, ready: !target.isSneaking, alone: 0, beat: 0 });
  soon(() => fall(target), "Am Boden");
});

function fall(player) {
  if (!player.isValid || !isDown(player)) return;
  const { dimension, location: at } = player;
  player.getComponent("minecraft:health").setCurrentValue(1);
  player.extinguishFire(false);
  const mount = mountBelow(player);
  mount?.getComponent("minecraft:rideable")?.ejectRider(player);
  crawl(player, true);
  player.setDynamicProperty(LYING, SESSION);
  sound(dimension, "SoundEvents.PLAYER_HURT", at, { volume: 1, pitch: 0.6 });
  sound(dimension, "SoundEvents.ARMOR_EQUIP_CHAIN", at, { volume: 1, pitch: 0.5 });
  const message = said("fallen", player.name, Math.round(falls.get(player.id).time / 20));
  for (const other of everyone()) if (other.id !== player.id && concerned(player, other)) tell(other, "§c", message);
  draw(falls.get(player.id));
}
const concerned = (player, other) => other.isValid && other.dimension.id === player.dimension.id && (dist(other.location, player.location) <= HELPER_RANGE || together(player.id, other.id));

/** Am Boden kommt man nur kriechend voran und springt nicht; die Kamera zeigt ihn von außen, damit jeder sofort begreift, wie es um ihn steht. */
function crawl(player, on) {
  setStats(player, "am Boden", on ? { speed: -0.8 } : undefined);
  for (const what of [Input.Jump, Input.Mount]) player.inputPermissions.setPermissionCategory(what, !on);
  if (on) {
    pose(player);
    player.camera.setCamera("minecraft:third_person");
  } else {
    player.playAnimation("animation.kaw.downed.rise", { controller: "kaw_downed", blendOutTime: 0.2 });
    player.camera.clear();
  }
}
const pose = player => player.playAnimation("animation.kaw.downed.lie", { controller: "kaw_downed", blendOutTime: 0.15 });

// ------------------------------------------------------------------------------------------------------------------ Aufstehen oder sterben
function stand(player) {
  falls.delete(player.id);
  if (!player.isValid) return;
  player.setDynamicProperty(LYING, undefined);
  crawl(player, false);
  unmark(player, FIELD);
}

/** Ein Mitspieler hilft ihm auf: ein knappes Drittel des Lebens, kurz unverwundbar, damit er aus dem Getümmel kommt. */
export function revive(player, helper) {
  const blessed = !!falls.get(player.id)?.blessed;
  stand(player);
  const health = player.getComponent("minecraft:health"), { dimension, location: at } = player;
  health.setCurrentValue(Math.min(health.effectiveMax, Math.max(6, health.effectiveMax * (blessed ? 0.5 : 0.3))));
  player.addEffect("regeneration", 100, { amplifier: 0 });
  player.addEffect("resistance", 60, { amplifier: 4, showParticles: false });
  player.addEffect("fire_resistance", 160, { amplifier: 0, showParticles: false });
  particle(dimension, "heart", { ...at, y: at.y + 1 }, { count: 8, spread: 0.4 });
  particle(dimension, "totem_of_undying", { ...at, y: at.y + 0.4 }, { count: 24, spread: { x: 0.4, y: 0.5, z: 0.4 }, speed: 0.25 });
  sound(dimension, "SoundEvents.TOTEM_USE", at, { volume: 0.5, pitch: 1.4 });
  if (!helper) return;
  emit("feat", { player: helper, id: "group/helped" });
  emit("feat", { player, id: "settlement/rescued", amount: 0 });
  for (const other of everyone()) if (concerned(player, other)) tell(other, "§a", said("revived", helper.name, player.name));
}

/** Zu spät, aufgegeben oder niemand mehr da: Er stirbt an dem, was ihn zu Boden warf (`blow`: oder an diesem Hieb). */
export function finish(player, blow) {
  const found = blow ?? falls.get(player.id);
  if (!player.isValid || !found) return;
  stand(player);
  const killer = found.killer && world.getEntity(found.killer);
  finishing.add(player.id);
  try {
    const hit = dooms(found.death, () => (killer?.isValid ? player.applyDamage(1e5, { cause: found.cause, damagingEntity: killer })
      : player.applyDamage(1e5, { cause: ["entityAttack", "projectile", "sonicBoom", "ramAttack", "maceSmash", "thorns"].includes(found.cause) ? "override" : found.cause })));
    // Wich er dem Hieb aus oder fing etwas anderes ihn ab, ist es trotzdem vorbei (in den Dungeons wird erst abgerechnet, dann stirbt er – einen
    // Augenblick später: dungeon/passage.js)
    if ((!hit || alive(player)) && !ask("dies_soon", { player }, false)) player.kill();
    epitaph(player, found.death, killer);
  } catch {
    player.kill();
  } finally {
    finishing.delete(player.id);
  }
}

// ------------------------------------------------------------------------------------------------------------------ Jeden zweiten Tick
const reaches = (helper, player) => helper?.isValid && alive(helper) && !isDown(helper) && helper.dimension.id === player.dimension.id && dist(helper.location, player.location) <= REACH;
/** Wie in Java hilft auf, wer die Benutzen-Taste auf dem Gefallenen gedrückt hält: Das Gerät meldet sie alle vier, fünf Ticks wieder. Oder er duckt sich neben ihm (am Handy). */
const HOLDS = 12;
/** Er drückt die Benutzen-Taste auf ihm. Wahr, wenn der wirklich am Boden liegt. */
export function hold({ id }, target) {
  const fall = falls.size && isPlayer(target) ? falls.get(target.id) : undefined, now = system.currentTick;
  if (!fall) return false;
  if (!fall.touch || fall.touch.id === id || now - fall.touch.at > HOLDS) fall.touch = { id, at: now };
  return true;
}
world.beforeEvents.playerInteractWithEntity.subscribe(guard("Aufhelfen", event => {
  if (hold(event.player, event.target)) event.cancel = true;
}));
const helps = (other, fall) => reaches(other, fall.player) && (other.isSneaking || fall.touch?.id === other.id && system.currentTick - fall.touch.at <= HOLDS);

function tick(fall) {
  const { player } = fall, now = system.currentTick;
  if (!player.isValid) return void falls.delete(player.id);
  if (!alive(player) || !mortal(player)) return stand(player);
  const helper = fall.helper && everyone().find(other => other.id === fall.helper);
  if (helper && helps(helper, fall)) {
    fall.help += STEP * (fall.blessed ? 3 : 1);
    if (fall.help % 10 < STEP * (fall.blessed ? 3 : 1)) sound(player.dimension, "SoundEvents.NOTE_BLOCK_CHIME", player.location, { volume: 0.35, pitch: 0.8 + fall.help / HELP * 0.8 });
    if (fall.help >= HELP) return revive(player, helper);
  } else {
    fall.helper = everyone().find(other => other.id !== player.id && other.isValid && helps(other, fall) && !feud(player, other))?.id;
    fall.help = Math.max(0, fall.help - 2 * STEP);
    if (!fall.helper) fall.left -= STEP;
  }
  // wer im Fallen noch geduckt war (auf dem Handy bleibt der Knopf stehen), gibt damit nicht auf
  if (!player.isSneaking) fall.ready = true;
  fall.sneaking = fall.ready && player.isSneaking ? fall.sneaking + STEP : 0;
  if (++fall.beat % 10 === 0) {
    if (fall.beat % 50 === 0) pose(player);        // wer erst jetzt dazukommt, sieht ihn sonst stehen
    particle(player.dimension, "damage_indicator", { ...player.location, y: player.location.y + 0.3 }, { count: 1, spread: { x: 0.3, y: 0.1, z: 0.3 } });
    fall.alone = helpers(player).length ? 0 : fall.alone + 1;
  }
  if (fall.left <= 0 || fall.sneaking >= GIVE_UP || fall.alone >= 3) return finish(player);
  if (now % 4 < STEP) draw(fall);
}

/** Was der Gefallene sieht – und die, die neben ihm stehen. */
function draw(fall) {
  const { player } = fall, helped = fall.help > 0 && !!fall.helper;
  // vorn auf festen Stellen, wie weit sein Helfer ist (tools/kaw/anzeigen.py), dahinter drei Zeilen: was ist, wie lange noch, was tun
  mark(player, FIELD, [`h${helped ? 1 : 0}x${gone(helped ? fall.help / HELP : 0)}`, "§r", shown("title"), `\n§r${seconds(fall)}\n§r`,
    ...(helped ? ["§a", shown("being_helped")] : [shown("wait"), "\n§r", ...(fall.sneaking ? [icons.bar(fall.sneaking / GIVE_UP, 8, "amber")] : ["§7", shown("give_up")])])]);
}

/** Vorn auf festen Stellen (tools/kaw/mitte.py): die Größe, ob er gerade hilft, und was daran noch fehlt. */
const head = (helper, done) => `h${large(helper) ? 1 : 0}${done === undefined ? 0 : 1}${gone(done ?? 0)}`;
/** Wer gerade einen Hinweis sieht -> { best: auf wen, at: seit wann der Pfeil so steht } */
const watching = new Map();
function advise() {
  const seen = new Set(), now = system.currentTick;
  for (const helper of falls.size ? everyone() : []) {
    if (!helper.isValid || isDown(helper) || !alive(helper) || helper.getGameMode() === GameMode.Spectator || ask("waiting", { player: helper })) continue;
    let best, near = HELPER_RANGE;
    for (const fall of falls.values()) {
      if (!fall.player.isValid || fall.player.dimension.id !== helper.dimension.id || feud(fall.player, helper)) continue;
      const far = dist(fall.player.location, helper.location);
      if (far < near) [best, near] = [fall, far];
    }
    if (!best) continue;
    seen.add(helper.id);
    if (near > HINT) {
      const last = watching.get(helper.id);
      if (last?.best === best.player.id && now - last.at < WAYS) continue;
      watching.set(helper.id, { best: best.player.id, at: now });
      mark(helper, HINTS, [head(helper), "§c", icons.BROKEN, "§c", t("kaw.group.down.far", best.player.name, seconds(best)), " ", wayTo(helper, best.player)]);
      continue;
    }
    watching.set(helper.id, {});
    mark(helper, HINTS, best.helper === helper.id ? [head(helper, best.help / HELP), "§a", shown("helping", best.player.name)] : [head(helper), "§c", shown("help", best.player.name, seconds(best))]);
  }
  for (const id of [...watching.keys()]) {
    if (seen.has(id)) continue;
    watching.delete(id);
    const player = everyone().find(other => other.id === id);
    if (player) unmark(player, HINTS);
  }
}

every(STEP, () => {
  if (falls.size) for (const fall of [...falls.values()]) guard("Am Boden", tick)(fall);
}, "Am Boden");
every(6, () => void ((falls.size || watching.size) && advise()), "Aufhelfen");

// ------------------------------------------------------------------------------------------------------------------ Was am Boden nicht geht
const before = world.beforeEvents;
const forbid = (event, who) => before[event].subscribe(guard("Am Boden", data => void (falls.size && isDown(who(data)) && (data.cancel = true))));
forbid("itemUse", data => data.source);
forbid("playerInteractWithBlock", data => data.player);
forbid("playerInteractWithEntity", data => data.player);
forbid("playerBreakBlock", data => data.player);
forbid("entityHeal", data => data.healedEntity);

// Wer liegend geht, stirbt beim Wiederkommen – aber nur, wenn die Welt inzwischen weiterlief
before.playerLeave.subscribe(guard("Am Boden", ({ player }) => void falls.delete(player.id)));
world.afterEvents.playerSpawn.subscribe(guard("Am Boden", ({ player, initialSpawn }) => {
  if (!initialSpawn) return;
  const lay = player.getDynamicProperty(LYING);
  if (lay === undefined) return;
  player.setDynamicProperty(LYING, undefined);
  for (const what of [Input.Jump, Input.Mount]) player.inputPermissions.setPermissionCategory(what, true);
  if (lay === SESSION) later(30, () => player.isValid && alive(player) && player.kill(), "Am Boden");
}));

/** Nur für Proben: So viel Zeit (Ticks) bleibt ihm noch. */
export const hurry = (player, left) => falls.has(player.id) && (falls.get(player.id).left = left);
export const fallOf = player => falls.get(player.id);
