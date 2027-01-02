// Die Fledermausgestalt (wie BatForm in der Java-Mod): Ein Vampir verwandelt sich in eine Fledermaus und zurück. Sie ist klein (passt durch jedes Loch
// von einem Block) und fliegt, wohin man schaut; ein Treffer zählt doppelt, sie kann nichts benutzen, nichts schlagen, nichts abbauen. Die
// Verwandlung kostet einen Blutpunkt, das Fliegen alle zwanzig Sekunden einen weiteren; Sonne, Wasser und jeder Treffer holen sie zurück.
//
// Einen Spieler schrumpfen oder fliegen lassen kann ein Addon nicht. Darum fliegt ein eigenes Wesen, auf dem er unsichtbar sitzt – gelenkt wird mit dem
// Blick, Springen steigt. Verwandeln: in der Luft noch einmal springen (zweimal schnell tippen) oder über die Chronik; Absteigen verwandelt zurück.
import { world } from "@minecraft/server";
import { answer } from "../../core/bus.js";
import { gameTime } from "../../core/clock.js";
import { alive, relay } from "../../core/combat.js";
import { afterDamage, onDamage } from "../../core/damage.js";
import { particle, sound } from "../../core/fx.js";
import { kind } from "../../core/kinds.js";
import { onJoin } from "../../core/stats.js";
import { actionbar, t } from "../../core/text.js";
import { every, guard, later } from "../../core/time.js";
import { mountBelow } from "../../core/riding.js";
import { feat } from "../frame.js";
import { veil } from "../veil.js";
import { spend } from "./blood.js";
import { inSun, isVampire, mortal, of, phase, rank, vampires } from "./state.js";

const BAT = "kingdomsatwar:vampire_bat";
export const DRAIN = 400, COOLDOWN = 40, SAFE_FALL = 80;
/** So lange trägt ein Blutpunkt die Fledermaus (Schattenschwinge: länger). */
export const batTicks = player => DRAIN + 200 * rank(player, "shadow_wings");
/** Spieler-Kennung -> { player, bat } */
export const forms = new Map();
export const isBat = player => forms.has(player?.id);

const refuse = (player, key) => (actionbar(player, "§7", t(`message.kingdomsatwar.bat.${key}`)), false);
const riding = player => mountBelow(player);
export const toggle = player => (isBat(player) ? revert(player, "choice") : transform(player));

/** Verwandelt ihn – wenn er darf; sonst sagt er, warum nicht. `again`: kommt zurück in die Welt und war schon eine (kostet nichts). */
export function transform(player, again = false) {
  if (isBat(player)) return true;
  const own = of(player), now = gameTime(), free = !mortal(player);
  if (!isVampire(player)) return refuse(player, "not_vampire");
  if (player.getGameMode() === "Spectator" || player.isSleeping || !alive(player) || own.resting) return false;
  if (riding(player)) return refuse(player, "riding");
  if (player.isInWater) return refuse(player, "water");
  if (!again && now < own.bat.ready) return refuse(player, "gathering");
  if (!free && inSun(player)) return refuse(player, "sun");
  if (!free && !again && !spend(player, 1)) return refuse(player, "no_blood");
  const { x, y, z } = player.location, ground = player.isOnGround;
  let bat;
  try {
    bat = player.dimension.spawnEntity(BAT, { x, y: y + 0.4, z }, { initialRotation: player.getRotation().y });
    bat.triggerEvent(phase(player) === "day" ? "kaw:tag" : "kaw:nacht");
  } catch {
    return false;
  }
  if (!bat.getComponent("minecraft:rideable").addRider(player)) {
    bat.remove();
    return false;
  }
  own.bat = { on: true, drain: again ? own.bat.drain : now + batTicks(player), ready: 0 };
  vampires.touch(player);
  forms.set(player.id, { player, bat, age: 0 });
  if (ground) bat.applyImpulse({ x: 0, y: 0.42, z: 0 });
  hide(player);
  burst(player, true);
  feat(player, "hero/bat");
  return true;
}
/** Verwandelt ihn zurück. `reason`: choice, sun, blood, hit, water – oder gone (still). */
export function revert(player, reason = "choice") {
  const form = forms.get(player.id), own = of(player);
  if (!form && !own.bat.on) return false;
  forms.delete(player.id);
  own.bat = { on: false, drain: 0, ready: gameTime() + COOLDOWN };
  vampires.touch(player);
  if (form?.bat.isValid) {
    const airborne = !form.bat.isOnGround && !form.bat.isInWater;
    form.bat.getComponent("minecraft:rideable")?.ejectRiders();
    form.bat.remove();
    if (airborne && mortal(player) && alive(player)) player.addEffect("slow_falling", SAFE_FALL, { showParticles: false });
  }
  player.removeEffect("invisibility");
  player.playAnimation("animation.kaw.vampire_bat.show", { controller: "kaw_hide", blendOutTime: 0 });
  veil(player, "bat");
  if (reason === "gone") return true;
  burst(player, false);
  if (["sun", "blood", "hit", "water"].includes(reason)) actionbar(player, "§c", t(`message.kingdomsatwar.bat.forced.${reason}`));
  return true;
}

/** Niemand sieht den Reiter: Sein Körper schrumpft auf nichts, dazu ist er unsichtbar (so bemerken ihn auch Monster später). */
function hide(player) {
  player.addEffect("invisibility", 60, { showParticles: false });
  player.playAnimation("animation.kaw.vampire_bat.hide", { controller: "kaw_hide", blendOutTime: 0, stopExpression: "!query.is_riding" });
  veil(player, "bat", "fleder", 12);
}
/** Dunkler Rauch, rote Funken und Flügelschlag. */
function burst(player, into) {
  const { dimension } = player, { x, y, z } = player.location, at = { x, y: y + (into ? 0.9 : 0.6), z };
  for (const other of dimension.getPlayers({ location: at, maxDistance: 64 })) {
    // die Wolke sehen nur die anderen: In der eigenen Sicht stünde sie genau vor den Augen
    if (other.id === player.id) {
      particle(player, "dust", { x, y: y + 0.1, z }, { count: 12, spread: { x: 0.8, y: 0.1, z: 0.8 }, color: 0x8a0a1a });
      continue;
    }
    particle(other, "large_smoke", at, { count: into ? 20 : 14, spread: { x: 0.35, y: 0.5, z: 0.35 }, speed: 0.02 });
    particle(other, "squid_ink", at, { count: 8, spread: { x: 0.3, y: 0.4, z: 0.3 }, speed: 0.03 });
    particle(other, "dust", at, { count: 20, spread: { x: 0.45, y: 0.55, z: 0.45 }, color: 0x8a0a1a, size: 1.2 });
  }
  sound(dimension, "BAT_TAKEOFF", at, { volume: 1, pitch: into ? 0.85 : 0.6 });
  sound(dimension, "PHANTOM_FLAP", at, { volume: 0.7, pitch: into ? 1.5 : 0.8 });
}

every(5, () => {
  for (const [id, form] of forms) {
    const { player, bat } = form;
    if (!player.isValid) {
      if (bat.isValid) bat.remove();
      forms.delete(id);
      continue;
    }
    const own = of(player), now = gameTime(), free = !mortal(player);
    form.age += 5;
    if (!bat.isValid || riding(player)?.id !== bat.id) {
      // die ersten Augenblicke dauert das Aufsitzen
      if (form.age > 15 || !bat.isValid) revert(player, "choice");
      continue;
    }
    if (!isVampire(player) || !alive(player)) revert(player, "gone");
    else if (bat.isInWater) revert(player, "water");
    else if (!free && inSun(player)) revert(player, "sun");
    else if (now >= own.bat.drain) {
      if (!free && !spend(player, 1)) {
        revert(player, "blood");
        continue;
      }
      own.bat.drain = now + batTicks(player);
      vampires.touch(player);
      particle(bat.dimension, "dust", { ...bat.location, y: bat.location.y + 0.4 }, { count: 6, spread: 0.2, color: 0x8a0a1a, size: 0.9 });
    } else {
      const v = bat.getVelocity();
      if (Math.hypot(v.x, v.z) > 0.1) particle(bat.dimension, "dust", { ...bat.location, y: bat.location.y + 0.35 }, { count: 1, spread: 0.08, color: 0x5a0a14, size: 0.7 });
      if (Math.random() < 0.022) sound(bat.dimension, "BAT_AMBIENT", bat.location, { volume: 0.3, pitch: 0.9 + Math.random() * 0.25 });
      if (form.age % 20 === 0) {
        player.addEffect("invisibility", 60, { showParticles: false });
        bat.triggerEvent(phase(player) === "day" ? "kaw:tag" : "kaw:nacht");
      }
      // wer gerade erst dazukommt, soll den Reiter auch nicht sehen
      if (form.age % 100 === 0) hide(player);
    }
  }
}, "Fledermaus");

// ------------------------------------------------------------------------------------------- Treffer: doppelt, und die Gestalt zerbricht
// Den Schlag auf das Wesen spürt der Vampir – so, wie er kam: Was der Angreifer dazutut (Härte, Kampfstil, Waffe), zählt erst an ihm, sonst zählte es zweimal
onDamage("Fledermaus: an ihrer Stelle", 0, hit => {
  if (hit.target.typeId !== BAT) return;
  const form = [...forms.values()].find(one => one.bat.id === hit.target.id);
  hit.cancel = true;
  if (form && hit.cause !== "fall") later(1, () => relay(form.player, hit, hit.amount, 0), "Fledermaus getroffen");
});
onDamage("Fledermaus", 205, hit => {
  if (hit.attacker && isBat(hit.attacker)) hit.cancel = true;
  if (!isBat(hit.target)) return;
  if (hit.cause === "suffocation" || hit.cause === "fall" || hit.cause === "flyIntoWall") hit.cancel = true;
  else hit.amount *= 2;
});
afterDamage("Fledermaus", hit => {
  if (hit.amount > 0 && isBat(hit.target)) later(1, () => hit.target.isValid && revert(hit.target, "hit"), "Fledermaus getroffen");
});

// ------------------------------------------------------------------------------------------- Wehrlos: nichts benutzen, nichts abbauen, keine Heldenfähigkeiten
answer("no_ability", ({ player }) => {
  if (!isBat(player)) return undefined;
  actionbar(player, "§7", t("message.kingdomsatwar.bat.no_ability"));
  return true;
});
const forbid = guard("Fledermaus", event => {
  const player = event.player ?? event.source;
  if (isBat(player) && event.target?.typeId !== BAT) event.cancel = true;
});
world.beforeEvents.itemUse.subscribe(event => event.itemStack?.typeId !== "kingdomsatwar:chronicle" && forbid(event));
world.beforeEvents.playerInteractWithBlock.subscribe(guard("Fledermaus: Hände weg", forbid));
world.beforeEvents.playerInteractWithEntity.subscribe(guard("Fledermaus: Hände weg", forbid));
world.beforeEvents.playerBreakBlock.subscribe(guard("Fledermaus: Hände weg", forbid));

// ------------------------------------------------------------------------------------------- In der Luft noch einmal springen
/** So schnell (Ticks) muss das zweite Mal kommen – so schnell wie bei Minecraft das zum Fliegen. Ein Sprung dauert zwölf: Damit galt auch, wer im Laufen hüpft und die Taste einen Hauch vor
 *  dem Aufkommen wieder drückt, und wurde mitten im Rennen zur Fledermaus. */
const TWICE = 7, presses = new Map();
world.afterEvents.playerButtonInput.subscribe(guard("Fledermaus: Sprung", ({ player, button, newButtonState }) => {
  if (button !== "Jump" || newButtonState !== "Pressed" || !isVampire(player) || isBat(player)) return;
  const now = gameTime(), last = presses.get(player.id) ?? -99;
  presses.set(player.id, now);
  if (now - last > TWICE || player.isOnGround || player.isInWater || player.isGliding || player.isFlying || player.isClimbing || riding(player)) return;
  const chest = player.getComponent("minecraft:equippable")?.getEquipment("Chest");
  if (chest && /elytra|wings|glider/.test(chest.typeId)) return;
  transform(player);
}));

// Was beim letzten Mal flog, ist mit dem Laden fort; wer als Fledermaus ging, ist es beim Wiederkommen noch
kind(BAT, { load: bat => [...forms.values()].some(form => form.bat.id === bat.id) || bat.remove() });
world.beforeEvents.playerLeave.subscribe(({ player }) => {
  const form = forms.get(player.id);
  if (!form) return;
  forms.delete(player.id);
  later(1, () => form.bat.isValid && form.bat.remove(), "Fledermaus");
});
onJoin(player => {
  if (of(player).bat.on && !isBat(player)) later(30, () => player.isValid && (transform(player, true) || revert(player, "gone")), "Fledermaus");
});
