// Das Intro „Das Siegel“ (wie `client/intro` in Java): zwei Minuten Bilderfolge im eigenen Land, nur Musik und Untertitel. Ein ruhiger Morgen; Nyxar
// bricht aus der Erde; sechs Drachen bannen ihn unter ein Siegel und werden selbst zu Bestien; das Siegel zerfällt; der Weg, es zu erneuern; das
// eigene Heer; der Titel. Einmal je Spieler und Welt, für alle zugleich, die gemeinsam beginnen; Ducken oder Springen überspringt es.
//
// Alles richtet sich nach der wirklichen Uhr, nicht nach den Ticks: Stockt die Welt, bleiben Bild, Worte und Musik trotzdem beieinander.
import { ButtonState, EquipmentSlot, HudElement, InputButton, InputPermissionCategory as Input, system, world } from "@minecraft/server";
import { playPiece, stopPiece } from "../../ambience/music.js";
import { alive } from "../../core/combat.js";
import { soundTo } from "../../core/fx.js";
import { large, mark, only } from "../../core/screen.js";
import { mute, para, t as text } from "../../core/text.js";
import { guard, later, report } from "../../core/time.js";
import { has, reach } from "../state.js";
import { isCut, shot } from "./camera.js";
import { Actor, running, sweep } from "./cast.js";
import * as L from "./light.js";
import * as P from "./paths.js";
import { setStage, soldierSpots } from "./stage.js";
import * as T from "./times.js";

const { lerp, smooth, clamp, RING } = T;
const FIRE = 0, EARTH = 5;
const DAY = 24000;
/** Alle halbe Sekunde (bei schneller Fahrt öfter) ein neues Ziel für die Kamera; sie braucht etwas länger dorthin, darum steht sie nie still. */
const KEY = 0.5, GLIDE = 1.36, SWIFT = 7;
const HEIGHTS = { dragon: 9, nyxar: 9.5 };
const FOG = "kaw_intro", VEILS = ["invisibility", "night_vision"];

/** Wer gerade zusieht -> die Vorstellung */
const audience = new Map();
export const watching = player => audience.has(player?.id);
export const seen = player => has(player, "intro_seen");

// Wer mittendrin geht, gehört nicht mehr dazu – sonst wäre er unverwundbar und hörte niemanden mehr, wenn er zurückkommt …
world.afterEvents.playerLeave.subscribe(({ playerId }) => void (audience.delete(playerId), words.delete(playerId)));
/** … und auf seinem Spielstand lägen noch die Unsichtbarkeit, die Nachtsicht und der Dunst des Intros. So lange (Ticks) wirken sie nur von hier. (Ob sich das Spiel
 *  auch die ausgeblendeten Leisten merkt, ist nicht belegt; sie wieder zu zeigen kostet nichts, und wer sie im Verlies verlor, dem nimmt der Fluch sie gleich wieder.) */
const OURS = 15000;
export function leftovers(player) {
  player.onScreenDisplay.resetHudElementsVisibility();
  player.fogSettings.remove(FOG);
  for (const effect of VEILS) if ((player.getEffect(effect)?.duration ?? 0) > OURS) player.removeEffect(effect);
}
world.afterEvents.playerSpawn.subscribe(guard("Intro: Reste", ({ player, initialSpawn }) => {
  if (!initialSpawn) return;
  if (!watching(player)) leftovers(player);
  later(5, () => outside(player), "Intro");
}));
world.afterEvents.playerDimensionChange.subscribe(guard("Intro", ({ player }) => void (audience.size && later(5, () => outside(player), "Intro"))));
const troupe = show => [...show.actors.values(), ...show.soldiers];
/** Er gehört (nicht mehr) zum Publikum: Die Darsteller der laufenden Vorstellungen sieht er nicht. */
function outside(player) {
  if (player.isValid) for (const show of new Set(audience.values())) if (audience.get(player.id) !== show) troupe(show).forEach(actor => actor.hide(player));
}

/**
 * Beginnt das Intro für diese Spieler, alle im selben Augenblick. `staged`: Die ganze Welt sieht zu (dann erzählt auch der Himmel mit); `done` läuft
 * danach – auch wenn etwas misslingt.
 */
export async function play(players, { staged = false, done = () => undefined } = {}) {
  const show = { players: players.filter(player => player.isValid), staged, host: players[0]?.id, actors: new Map(), soldiers: [], began: 0, over: false, votes: new Set(), base: Math.floor(world.getAbsoluteTime() / DAY) * DAY };
  for (const player of show.players) {
    audience.set(player.id, show);
    reach(player, "intro_seen");
  }
  running(true);
  const drawn = system.runInterval(() => !show.began && show.players.forEach(guard("Intro: Vorhang", player => black(player))), 120);
  try {
    show.players.forEach(guard("Intro: Vorhang", player => curtain(player)));
    const [first] = show.players;
    if (first?.dimension.id === "minecraft:overworld") {
      if ([...audience.values()].every(other => other === show)) sweep();       // (nicht, wenn gerade noch andere ihr Intro sehen)
      await setStage(first.dimension, { ...first.location }, stage => perform(show, stage));
    }
  } catch (error) {
    report("Intro", error);
  } finally {
    running(false);
    system.clearRun(drawn);
    guard("Intro: Ende", () => finish(show))();
    guard("Intro: danach", done)();
  }
}

const BLACK = { red: 0, green: 0, blue: 0 };
/** Das Bild ist schwarz und bleibt es (der Aufruf wird erneuert, bis die Vorstellung beginnt). */
const black = (player, fadeInTime = 0) => player.isValid && player.camera.fade({ fadeColor: BLACK, fadeTime: { fadeInTime, holdTime: 9, fadeOutTime: 1 } });
/** Laufen und Aufsitzen sind gesperrt, Ducken und Springen nicht: Damit überspringt man. */
const LOCKED = [Input.LateralMovement, Input.Mount], FREED = [...LOCKED, Input.Jump];
const allow = (player, what, on) => what.forEach(category => player.inputPermissions.setPermissionCategory(category, on));
const ARMOR = [EquipmentSlot.Head, EquipmentSlot.Chest, EquipmentSlot.Legs, EquipmentSlot.Feet];

/** Was der Zuschauer sieht und liest – eine Nachricht: klein oder groß (k, g), steht der große Name da (1)?, eine Zeile Hinweis oben, darunter der Satz des Erzählers. */
const words = new Map();
function say(player, change) {
  const now = { name: false, hint: "", line: "", ...words.get(player.id), ...change };
  words.set(player.id, now);
  mark(player, "kaw:intro", [`${large(player) ? "g" : "k"}${now.name ? 1 : 0}`, "§r", ...[now.hint].flat(), "\n§r", ...[now.line].flat()]);
}

/** Der Vorhang fällt: Bild schwarz, Leisten und fremde Meldungen weg, Musik aus. */
function curtain(player) {
  black(player, 0.4);
  only(player, ["kaw:intro"]);
  mute(player);
  player.onScreenDisplay.hideAllExcept([HudElement.TouchControls]);       // ohne die Knöpfe könnte am Handy niemand überspringen
  say(player, { line: ["§8", text("gui.kingdomsatwar.start.moment")] });
  allow(player, FREED, true);
  allow(player, LOCKED, false);
  // Wer schon gerüstet ist, steht sichtbar hinter seinem Heer; ein Unsichtbarer in Rüstung sähe seltsam aus
  const worn = player.getComponent("minecraft:equippable");
  if (!ARMOR.some(slot => worn?.getEquipment(slot))) player.addEffect("invisibility", 20000, { showParticles: false });
  stopPiece(player);
}

function release(player) {
  audience.delete(player.id);
  words.delete(player.id);
  if (!player.isValid) return mute(player, false);
  player.camera.clear();
  mark(player, "kaw:intro", "");
  player.onScreenDisplay.resetHudElementsVisibility();
  allow(player, FREED, true);
  only(player);
  mute(player, false);
  for (const effect of VEILS) player.removeEffect(effect);
  player.fogSettings.remove(FOG);
  stopPiece(player);
  return undefined;
}

function finish(show) {
  show.over = true;
  for (const actor of troupe(show)) actor.remove();
  for (const player of show.players) guard("Intro: frei", release)(player);
}

// ------------------------------------------------------------------------------------------------------------------ Überspringen
/** Wer überspringen will, duckt sich oder springt. Zu mehreren entscheidet der Gastgeber – oder alle zusammen. */
function vote(player) {
  const show = audience.get(player.id);
  if (!show?.began || show.over || clock(show) < 1.5) return;
  show.votes.add(player.id);
  const here = show.players.filter(other => other.isValid);
  if (player.id === show.host || here.every(other => show.votes.has(other.id))) {
    show.skip = true;
    return;
  }
  for (const other of here) say(other, { hint: ["§7", text("kaw.intro.votes", show.votes.size, here.length)] });
}
world.afterEvents.playerButtonInput.subscribe(guard("Intro", ({ player, newButtonState }) => {
  if (newButtonState === ButtonState.Pressed && watching(player)) vote(player);
}), { buttons: [InputButton.Jump, InputButton.Sneak] });

const clock = show => (Date.now() - show.began) / 1000;

// ------------------------------------------------------------------------------------------------------------------ Die Vorstellung
function perform(show, stage) {
  show.stage = stage;
  show.players = show.players.filter(player => player.isValid);
  show.plan = plan(show, stage).sort((a, b) => a[0] - b[0]);
  show.sneaking = new Map(show.players.map(player => [player.id, player.isSneaking]));
  show.began = Date.now();
  Object.assign(show, { segment: undefined, key: -1, line: -1, last: Date.now(), step: 0.05, ticks: 0 });
  for (const player of show.players) {
    playPiece(player, "intro.music", { fade: 0 });
    player.camera.fade({ fadeColor: BLACK, fadeTime: { fadeInTime: 0, holdTime: 0.35, fadeOutTime: 2.2 } });
    say(player, { line: "", hint: ["§8", text("kaw.intro.skip")] });
  }
  return new Promise(resolve => {
    const run = system.runInterval(() => {
      let on = false;
      try {
        on = tick(show, stage);
      } catch (error) {
        report("Intro", error);
        show.faults = (show.faults ?? 0) + 1;
        on = show.faults < 5;
      }
      if (on) return;
      system.clearRun(run);
      resolve();
    }, 1);
  });
}

/** Ein Augenblick; falsch, wenn es vorbei ist. */
function tick(show, stage) {
  const now = Date.now(), t = clock(show);
  show.step = clamp(show.step * 0.9 + (now - show.last) / 1000 * 0.1, 0.04, 0.12);
  show.last = now;
  show.ticks++;
  // wer gegangen ist, fehlt von jetzt an; wer stirbt (durch einen Befehl, sonst geschieht hier niemandem etwas), ist gleich wieder frei
  show.players = show.players.filter(player => {
    if (!player.isValid || audience.get(player.id) !== show) return false;
    if (alive(player)) return true;
    guard("Intro: gefallen", release)(player);
    outside(player);
    return false;
  });
  if (!show.players.length) return false;
  // Ducken zählt auch ohne Tastenmeldung (auf dem Handy bleibt der Knopf stehen: Es kommt auf den Wechsel an)
  for (const player of show.players) {
    const { isSneaking } = player;
    if (isSneaking && !show.sneaking.get(player.id)) vote(player);
    show.sneaking.set(player.id, isSneaking);
  }
  if (show.skip && !show.leaving) {
    show.leaving = t + 0.5;
    for (const player of show.players) player.camera.fade({ fadeColor: BLACK, fadeTime: { fadeInTime: 0.4, holdTime: 0.5, fadeOutTime: 1 } });
  }
  if (show.leaving ? t >= show.leaving : t >= T.LENGTH + 0.2) return false;
  while (show.plan.length && show.plan[0][0] <= t) {
    const [, run] = show.plan.shift();
    guard("Intro: Ereignis", run)(t);
  }
  direct(show, stage, t);
  act(show, stage, t + show.step);
  shine(show, stage, t);
  speak(show, t);
  if (show.staged && show.ticks % 2 === 0) sky(show, t);
  return true;
}

// ---- Kamera
const BORDERS = [...T.CUTS, ...T.SCENES.map(scene => scene.from)].sort((a, b) => a - b);
function look(stage, t) {
  const found = shot(stage, t), { eye } = found, floor = stage.height(eye.x, eye.z) + (found.low ? 0.7 : 2.6);
  return { location: { x: eye.x, y: Math.max(eye.y, floor), z: eye.z }, facingLocation: found.target, segment: found.segment };
}
function direct(show, stage, t) {
  const { segment } = shot(stage, t), cut = show.segment === undefined || isCut(show.segment, segment);
  if (!cut && t < show.key) {
    show.segment = segment;
    return;
  }
  const move = (view, seconds) => {
    for (const player of show.players) player.camera.setCamera("minecraft:free", { location: view.location, facingLocation: view.facingLocation, ...(seconds ? { easeOptions: { easeTime: seconds, easeType: "Linear" } } : {}) });
  };
  if (cut) move(look(stage, t));
  // das nächste Ziel liegt höchstens an der nächsten Schnittstelle, nie dahinter
  const border = BORDERS.find(at => at > t + 0.02) ?? T.LENGTH + 5, here = look(stage, t).location;
  let goal = Math.min(t + KEY, border - 0.01);
  if (P.length(P.minus(look(stage, goal).location, here)) > SWIFT) goal = Math.min(goal, t + KEY / 2);
  if (!cut) move(look(stage, goal), Math.max(0.1, (goal - t) * GLIDE));
  show.eye = here;
  show.segment = segment;
  // nach einem Schnitt gleich im nächsten Augenblick weiterfahren
  show.key = cut ? t + 0.04 : goal;
}

// ---- Darsteller
function act(show, stage, t) {
  const told = T.storyTime(t), scene = T.sceneAt(t);
  if (scene !== show.scene) {
    // beim Bildwechsel treten alle neu auf – sonst glitten sie sichtbar von ihrem alten an den neuen Platz
    show.scene = scene;
    for (const [key, actor] of show.actors) {
      actor.remove();
      show.actors.delete(key);
    }
  }
  const place = (key, name, pos, yaw, options) => {
    const actor = show.actors.get(key);
    // über Land, das (noch) nicht geladen ist, fliegt niemand
    if (!pos || !stage.dimension.isChunkLoaded(pos)) {
      actor?.remove();
      show.actors.delete(key);
    } else if (!actor?.valid) show.actors.set(key, new Actor(stage.dimension, name, pos, yaw(pos), { ...options, viewers: show.players }));
    else actor.fly(pos, yaw(pos));
  };
  RING.forEach((element, i) => place(i, `${element}_dragon_boss`, P.dragon(stage, i, told, t), pos => P.dragonYaw(stage, i, told, t, pos), { air: i !== EARTH }));
  place("nyxar", "shadow_dragon_boss", P.nyxarSeen(told) && (!scene || ["break", "light"].includes(scene.kind)) ? P.nyxar(stage, told) : undefined, () => P.nyxarYaw(stage, told), { air: true });
}
const heart = (show, i) => {
  const actor = show.actors.get(i);
  return actor?.valid ? P.chest(actor.entity.location, actor.yaw, HEIGHTS.dragon) : undefined;
};
const focus = show => {
  const actor = show.actors.get("nyxar");
  if (!actor?.valid) return undefined;
  const { x, y, z } = actor.entity.location;
  return { x, y: y + HEIGHTS.nyxar * 0.5, z };
};

// ---- Was sich ständig erneuert: Strahlen, Lichtkugel, Herzen, Spuren, Schwaden
function shine(show, stage, t) {
  const { players, ticks } = show, told = T.storyTime(t), { center } = stage, scene = T.sceneAt(t), calm = !scene || scene.kind === "light";
  if (calm && told >= T.beamStart && told < T.seal && ticks % 3 === 0) {
    const to = focus(show), power = smooth((told - T.beamStart) / 1.4);
    if (to) {
      RING.forEach((element, i) => {
        const from = heart(show, i);
        if (from) L.beam(players, from, to, L.COLORS[element], (0.9 + 1.7 * power) * (1 + 0.2 * Math.sin(ticks * 0.5 + i * 1.3)), 0.24, clamp(power * 1.6));
      });
      const ball = clamp((told - T.beamStart - 0.6) / Math.max(0.5, T.seal - T.beamStart - 0.6));
      if (ball > 0.02 && show.eye) {
        // die Lichtkugel liegt vor Nyxar (zur Kamera hin), sonst verdeckte sein Leib sie
        const way = P.minus(show.eye, to), far = P.length(way), front = P.plus(to, way, Math.min(9, far * 0.4) / far), size = 2 + ball * 14 + 0.6 * Math.sin(told * 9);
        L.glow(players, front, 0.26, size * 2.4, 0xccb8ff, { alpha: 0.5 * ball, rise: 0.06, sink: 0.1 });
        L.glow(players, front, 0.26, size, L.WHITE, { alpha: Math.min(1, ball * 1.4), rise: 0.06, sink: 0.1 });
      }
    }
  }
  if (calm && told > T.shardStart && told < T.scatter + 2 && ticks % 5 === 0) {
    const dark = T.corruption(told);
    RING.forEach((element, i) => {
      const since = told - T.shardArrival(i), from = since > 0 ? heart(show, i) : undefined;
      if (!from) return;
      const fade = 1 - smooth((told - T.scatterAt(i) - 0.5) / 1.5), glow = clamp((0.6 + 0.25 * Math.sin(told * 5 + i) + Math.exp(-since * 2.5) * 0.8) * fade, 0, 1);
      const eye = show.eye ? P.minus(show.eye, from) : { x: 0, y: 1, z: 0 }, front = P.plus(from, eye, 2.4 / Math.max(3, P.length(eye)));
      L.glow(players, front, 0.42, 3 + glow * 2.4 + dark * 1.8, L.blend(L.COLORS[element], L.VIOLET, dark), { alpha: glow * 0.85, rise: 0.12, sink: 0.15 });
      if (dark > 0.05 && ticks % 10 === 0) L.burst(players, "shadow", from, { n: 2 + Math.round(dark * 5), radius: 1.5 + 2 * dark, speed: 1.2, size: 0.9, seconds: 1.1, lift: 1.2 });
    });
  }
  if (!scene && t >= T.spreadStart && t < T.seal && ticks % 9 === 0) {
    // Schwaden kriechen über das Land
    const reach = Math.min(70, 8 + 9 * (t - T.spreadStart));
    L.ring(players, "shadow", { x: center.x, y: center.y + 0.2, z: center.z }, reach, { n: 46, grow: 4, height: 2.4, up: 0.7, size: 1.8, seconds: 1.3 });
  }
  if ((!scene && t >= T.riseStart && t < T.seal || scene?.kind === "light" && told < T.seal) && ticks % 8 === 0) L.rising(players, "shadow", center, 7, { n: 16, up: 7, height: 20, size: 1.5, seconds: 1.7 });
  if (ticks % 3 === 0) trails(show, t);
  if (!scene && t >= T.gateStart && t < T.homeStart && ticks % 5 === 0) L.rising(players, "star", center, 4, { n: 7, up: 7, height: 1, size: 0.5, seconds: 1.4, color: ticks % 10 ? L.VIOLET : 0xf4e6ff });
  if ((told >= T.swallowStart && told < T.hopeStart) && (!scene || scene.kind === "break") && ticks % 3 === 0) L.burst(players, "shadow", P.up(center, 2), { n: 18, radius: 3, speed: 13, size: 1.7, seconds: 1.1, lift: -5 });
  const digging = !scene && ((t > T.arrival(EARTH).from + 0.8 && t < T.arrival(EARTH).from + 3.6) || (t > T.earthDive - 0.1 && t < T.earthDive + 1.9));
  if (digging && ticks % 3 === 0) L.rising(players, "dust", stage.ground[EARTH], 8, { n: 12, up: 5, height: 1.5, size: 1.3, seconds: 1 });
}
/** Die Drachen ziehen Spuren ihres Elements hinter sich her: beim Anflug, in den schnellen Schnitten und in den Schlussbildern. */
function trails(show, t) {
  const scene = T.sceneAt(t), star = T.montageIndex(t);
  RING.forEach((element, i) => {
    const actor = show.actors.get(i);
    if (!actor?.valid) return;
    const flying = scene ? scene.kind !== "light" : t < T.arrival(i).to + 0.5 || t >= T.finalStart || (star >= 0 && T.MONTAGE[star] === element);
    if (!flying) return;
    const a = actor.yaw * Math.PI / 180, off = 7 + Math.random() * 6, { x, y, z } = actor.entity.location;
    const at = { x: x + Math.sin(a) * off, y: y + 1 + Math.random() * 4, z: z - Math.cos(a) * off };
    if (show.eye && Math.hypot(at.x - show.eye.x, at.y - show.eye.y, at.z - show.eye.z) < 16) return;       // dicht vor der Kamera würden Funken zu Klötzen
    L.burst(show.players, L.TRAILS[element], at, { n: 5, radius: 1.8, speed: 1, size: 0.8, seconds: 1 });
  });
}

// ---- Untertitel
function speak(show, t) {
  const line = T.LINES.findIndex(([from, to], i) => t >= from - 0.15 && t < Math.min(to + 1.2, (T.LINES[i + 1]?.[0] ?? T.FINALE + 0.7) - 0.25));
  if (line === show.line) return;
  show.line = line;
  for (const player of show.players) say(player, { line: line < 0 ? "" : para(`kaw.intro.${line + 1}`) });
}

// ---- Himmel und Dunst
function fog(show, name) {
  for (const player of show.players) {
    player.fogSettings.remove(FOG);
    if (name) player.fogSettings.push(`kingdomsatwar:intro_${name}`, FOG);
  }
}
const nightVision = (show, on) => {
  for (const player of show.players) on ? player.addEffect("night_vision", 20000, { showParticles: false }) : player.removeEffect("night_vision");
};
/** Sonnenstände: [von, bis (Sekunden), Tageszeit am Anfang, am Ende] */
const SKY = [
  [0, T.riseStart, 23200, 23320], [T.riseStart, T.riseStart + 3.4, 23320, 21400], [T.riseStart + 3.4, T.seal, 21400, 21700], [T.seal, T.corruptStart, 2200, 2600],
  // Jahrhunderte: Die Sonne eilt über den Himmel
  [T.corruptStart, T.scatter, 2600, 12500], [T.scatter, T.warnStart, 12500, 12950], [T.warnStart, T.hopeStart, 17600, 18200], [T.hopeStart, T.homeStart, 23150, 23700], [T.homeStart, T.FINALE, 300, 1500],
  ...T.SCENES.map(({ kind, from, to, hit }) => (kind === "ride" ? [from, to, 15200, 15900] : kind === "break" ? [from, to, 17900, 18100] : kind === "light" ? [from, hit, 21400, 21700] : [from, to + 12, 23250, 23950])),
  ...T.SCENES.filter(scene => scene.kind === "light").map(({ hit, to }) => [hit, to, 2200, 2300]),
].sort((a, b) => a[0] - b[0]);
function sky(show, t) {
  let now = SKY[0];
  for (const part of SKY) if (t >= part[0]) now = part;
  const [from, to, a, b] = now, time = Math.round(lerp(smooth((t - from) / Math.max(0.1, to - from)), a, b));
  if (time === show.time) return;
  show.time = time;
  world.setAbsoluteTime(show.base + time);
}

// ------------------------------------------------------------------------------------------------------------------ Der Ablauf
/** Alles, was genau einmal geschieht: [Sekunde, Ereignis]. */
function plan(show, stage) {
  const { center } = stage, list = [], turn = stage.angle * 180 / Math.PI;
  const everybody = () => show.players;
  const add = (at, run) => list.push([at, run]);
  const hear = (id, volume, pitch) => {
    for (const player of show.players) soundTo(player, id, { volume, pitch });
  };
  const sound = (at, id, volume, pitch) => add(at, () => hear(id, volume, pitch));
  const voice = (element, volume, pitch) => hear(`kingdomsatwar:entity.${element}_dragon.roar`, volume, pitch);
  const roar = key => show.actors.get(key)?.roar();
  const fade = (at, color, fadeInTime, holdTime, fadeOutTime) => add(at, () => {
    for (const player of show.players) player.camera.fade({ fadeColor: L.tone(color), fadeTime: { fadeInTime, holdTime, fadeOutTime } });
  });
  const shake = (at, intensity, duration) => add(at, () => {
    for (const player of show.players) player.camera.addShake({ intensity, duration, type: "Rotational" });
  });
  const cheer = (at, captain = "cheer", others = "cheer") => add(at, () => {
    for (const actor of show.soldiers) actor.play(`animation.kaw.war.${actor.name === "captain" ? captain : others}`, "kaw_war");
  });

  // Harte Schnitte: ein Lidschlag Schwarz
  for (const cut of T.CUTS) fade(cut - 0.13, 0, 0.12, 0.03, 0.16);
  add(0, () => fog(show, "dawn"));

  // --- Licht und Schatten: Die Säule bricht hervor, in ihr Nyxar
  sound(T.riseStart, "SoundEvents.WARDEN_EMERGE", 0.9, 0.6);
  shake(T.riseStart, 0.25, 2.5);
  add(T.riseStart, () => {
    fog(show, "gloom");
    nightVision(show, true);
    L.column(everybody(), center, T.seal + 0.4 - T.riseStart, { height: 70, width: 13, grow: T.riseEnd - T.riseStart, press: T.sinkStart - T.riseStart, down: T.seal - T.sinkStart });
  });
  add(T.riseEnd - 1.6, () => {
    // violettes Glühen hinter ihm: Der schwarze Drache hebt sich als Schattenriss davor ab
    const at = P.up(P.plus(center, stage.forward, 20), stage.hover - center.y + 11), life = T.sinkStart + 1.2 - (T.riseEnd - 1.6);
    L.glow(everybody(), at, life, 92, 0x8c33f2, { alpha: 0.5, rise: 1.8, sink: 1.2 });
    L.glow(everybody(), at, life, 46, 0xc773ff, { alpha: 0.45, rise: 1.8, sink: 1.2 });
  });
  add(T.riseEnd - 0.6, () => {
    roar("nyxar");
    voice("shadow", 0.9, 0.9);
  });
  sound(T.spreadStart, "SoundEvents.AMBIENT_SOUL_SAND_VALLEY_MOOD", 0.8, 0.7);
  // Blitze zerreißen die Finsternis: wo er hervorbricht, und dann ringsum
  [[T.riseEnd - 0.7, 0.35], [T.spreadStart + 1.3, -0.75], [T.spreadStart + 3.1, 0.95], [T.arriveStart - 0.7, -0.3], [T.swallowStart + 0.05, 0.55]].forEach(([at, angle], n) => add(at, () => {
    const a = stage.angle + angle, far = 44 + 9 * (n % 3), x = center.x + Math.cos(a) * far, z = center.z + Math.sin(a) * far;
    L.bolt(everybody(), { x, y: stage.height(x, z), z });
    hear("SoundEvents.LIGHTNING_BOLT_THUNDER", 0.55, 0.7 + 0.08 * n);
  }));

  // --- Die sechs Drachen kommen und bannen ihn
  RING.forEach((element, i) => add(T.arrival(i).to - 0.6, () => {
    roar(i);
    if (i % 2 === 0) voice(element, 0.6, 1 + i * 0.03);
  }));
  sound(T.beamStart, "SoundEvents.BEACON_ACTIVATE", 1, 0.7);
  add(T.sinkStart, () => {
    roar("nyxar");
    voice("shadow", 0.8, 0.85);
  });
  const forge = (at, quiet = 1) => {
    // Blitz, Druckwelle – und am Boden leuchtet das Siegel
    fade(at - 0.06, 0xfff8ff, 0.06, 0.04, 1.1);
    sound(at, "SoundEvents.LIGHTNING_BOLT_THUNDER", 0.8 * quiet, 0.75);
    sound(at, "SoundEvents.BEACON_POWER_SELECT", quiet, 0.6);
    sound(at, "SoundEvents.GENERIC_EXPLODE", 0.45 * quiet, 0.6);
    add(at, () => {
      fog(show, "");
      nightVision(show, false);
      L.glow(everybody(), P.up(center, 3), 1.3, 12, 0xfff5ff, { to: 42, rise: 0.02, sink: 1.1 });
      L.wave(everybody(), center, 4, 120, 3.3, 0xf2d9ff);
      L.burst(everybody(), "star", P.up(center, 2), { n: 80, radius: 1, speed: 17, size: 0.7, seconds: 1.6, lift: -2, drag: 0.7 });
    });
  };
  forge(T.seal);
  add(T.seal, () => L.seal(everybody(), center, T.shardEnd + 2.4 - T.seal, { turn, rise: 0.6, sink: 1.6 }));
  RING.forEach((element, i) => {
    add(T.shardLaunch(i), () => {
      const to = heart(show, i);
      if (!to) return;
      const from = P.up(center, 0.8), way = P.minus(to, from);
      L.glow(everybody(), from, 1.9, 4, L.COLORS[element], { way, arc: 9, alpha: 0.9 });
      L.glow(everybody(), from, 1.9, 1.5, L.WHITE, { way, arc: 9 });
    });
    sound(T.shardArrival(i), "SoundEvents.AMETHYST_BLOCK_CHIME", 1, 0.7 + i * 0.08);
  });

  // --- Hüter werden Bestien, jeder in seinem Element
  add(T.corruptStart + (T.scatter - T.corruptStart) * 0.6, () => fog(show, "dusk"));
  add(T.scatter + 0.2, () => {
    roar(FIRE);
    voice("fire", 0.9, 0.95);
  });
  const MONTAGE = { fire: ["SoundEvents.FIRECHARGE_USE", 0.7, 0.6], ice: ["SoundEvents.GLASS_BREAK", 0.6, 0.55], lightning: ["SoundEvents.LIGHTNING_BOLT_IMPACT", 0.5, 0.8], nature: ["SoundEvents.AZALEA_LEAVES_BREAK", 1, 0.6], earth: ["SoundEvents.ROOTED_DIRT_BREAK", 1, 0.5], water: ["SoundEvents.GENERIC_SPLASH", 0.8, 0.6] };
  T.MONTAGE.forEach((element, j) => {
    const [id, volume, pitch] = MONTAGE[element];
    sound(T.CUTS[1 + j], id, volume, pitch);
    add(T.CUTS[1 + j] + 0.1, () => roar(P.indexOf(element)));
  });

  // --- Das Siegel zerfällt; so sähe es aus, wenn es bräche
  const crumble = (from, to) => add(from, () => {
    fog(show, "night");
    nightVision(show, true);
    L.seal(everybody(), center, to - from + 0.5, { turn, color: 0xd9a0ff, alpha: 0.85, rise: 0.3, sink: 0.6 });
    L.cracks(everybody(), center, to - from + 0.5, { turn, sink: 0.6 });
  });
  const erupt = (at, seconds, loud = 1) => {
    sound(at, "SoundEvents.GENERIC_EXPLODE", 0.6 * loud, 0.5);
    shake(at, 1.1, 1.8);
    add(at, () => {
      L.column(everybody(), center, seconds, { height: 68, width: 20, grow: 1.2 });
      L.glow(everybody(), P.up(P.plus(center, stage.forward, 16), 12), seconds, 90, 0x8c33f2, { alpha: 0.7, rise: 0.3, sink: 0.4 });
      L.wave(everybody(), center, 2, 80, 2, L.VIOLET);
    });
    add(at + 0.25, () => {
      roar("nyxar");
      voice("shadow", loud, 0.95);
    });
  };
  crumble(T.warnStart, T.swallowStart);
  for (let k = 0; k < T.HEARTBEATS; k++) {
    const at = T.heartbeat(k);
    sound(at, "SoundEvents.WARDEN_HEARTBEAT", 1, 0.75);
    if (k === 0) sound(at, "SoundEvents.WARDEN_EMERGE", 0.35, 0.5);
    sound(at, "SoundEvents.DEEPSLATE_BREAK", 0.8, 0.5 + k * 0.05);
    shake(at, 0.3, 0.4);
    add(at, () => {
      L.wave(everybody(), center, 1, 66, 2.2, 0x8c1fd9, 0.9);
      L.glow(everybody(), P.up(center, 1), 0.6, 6, 0x9933f2, { to: 17, alpha: 0.8, rise: 0.03, sink: 0.5 });
    });
  }
  sound(T.swallowStart, "SoundEvents.WARDEN_EMERGE", 1, 0.55);
  erupt(T.swallowStart, T.swallowEnd + 0.3 - T.swallowStart);
  fade(T.swallowEnd - 0.4, 0, 0.35, T.hopeStart + 0.05 - T.swallowEnd, 0.7);

  // --- Der Weg: sechs Lichtsäulen über den Nestern, die Lichter kehren heim, das Tor öffnet sich
  const pillars = (from, to) => add(from, () => T.MONTAGE.forEach((element, j) => L.pillar(everybody(), P.pillar(stage, j), to - from, 170, 5.5, L.COLORS[element], { rise: 1.6 + j * 0.25, sink: 1.2, alpha: 0.9 })));
  add(T.hopeStart, () => {
    fog(show, "sunrise");
    nightVision(show, false);
  });
  pillars(T.hopeStart, T.FINALE - 0.05);
  sound(T.hopeStart + 0.4, "SoundEvents.BEACON_AMBIENT", 1, 0.8);
  add(T.returnStart, () => L.seal(everybody(), center, T.homeStart - T.returnStart, { turn, rise: 3.4, sink: 0.3 }));
  RING.forEach((element, i) => {
    add(T.returnLaunch(i), () => {
      const { from, to } = P.homecoming(stage, i), way = P.minus(to, from);
      L.glow(everybody(), from, 2, 5, L.COLORS[element], { way, arc: 14, alpha: 0.9 });
      L.glow(everybody(), from, 2, 2, L.WHITE, { way, arc: 14 });
    });
    sound(T.returnArrival(i), "SoundEvents.AMETHYST_BLOCK_CHIME", 1, 0.75 + i * 0.09);
  });
  sound(T.gateStart, "SoundEvents.END_PORTAL_SPAWN", 0.55, 0.8);
  sound(T.gateStart, "SoundEvents.BEACON_POWER_SELECT", 0.9, 0.7);
  add(T.gateStart, () => {
    const life = T.homeStart - T.gateStart;
    L.pillar(everybody(), center, life, 90, 8.5, L.VIOLET, { rise: 1.2, sink: 0.3 });
    L.swirl(everybody(), center, 6.5, life, 0xb070ff);
    L.glow(everybody(), P.up(center, 2), life, 17, 0x9e52ff, { alpha: 0.55, rise: 1.2, sink: 0.3 });
    L.glow(everybody(), P.up(center, 2), life, 7, 0xffedff, { alpha: 0.8, rise: 1.2, sink: 0.3 });
  });

  // --- Das Königreich und sein Heer
  add(T.homeStart - 1.2, () => {
    const yaw = P.yawOf({ x: -stage.forward.x, y: 0, z: -stage.forward.z });
    for (const { type, look: variant, ...spot } of soldierSpots(stage)) {
      const actor = new Actor(stage.dimension, type, spot, yaw, { viewers: show.players });
      actor.set("kingdomsatwar:look", variant % 6);
      show.soldiers.push(actor);
    }
  });
  add(T.homeStart, () => fog(show, ""));
  cheer(T.salute, "cheer", "salute");
  cheer(T.LINES[9]?.[0] + 0.3);
  add(T.flyover - 0.5, () => {
    roar(FIRE);
    voice("fire", 0.8, 1);
  });

  // --- Die Schlussbilder, auf den Schlag der Musik
  for (const { kind, from, to, hit } of T.SCENES) {
    if (kind === "ride") {
      add(from, () => {
        fog(show, "moon");
        nightVision(show, true);
      });
      add(from + 0.3, () => voice("fire", 0.45, 1));
    } else if (kind === "break") {
      crumble(from, hit);
      erupt(hit, to - hit + 0.2, 0.6);
      fade(to - 0.4, 0, 0.3, 0.12, 0.15);
    } else if (kind === "light") {
      add(from, () => {
        fog(show, "gloom");
        nightVision(show, true);
        L.column(everybody(), center, hit + 0.3 - from, { height: 70, width: 13, grow: 0.1, press: Math.max(0.1, (hit - from) * 0.35), down: (hit - from) * 0.65 });
      });
      forge(hit, 0.55);
      add(hit, () => L.seal(everybody(), center, to - hit, { turn, rise: 0.3, sink: 0.05 }));
    } else {
      add(from, () => {
        fog(show, "sunrise");
        nightVision(show, false);
      });
      pillars(from, T.LENGTH);
      cheer(from + 1.6);
    }
  }
  cheer(T.TITLE + 0.3);
  add(T.TITLE + 0.2, () => voice("fire", 0.4, 1.05));
  add(T.TITLE, () => {
    for (const player of show.players) say(player, { name: true, hint: "" });
  });
  fade(T.LENGTH - 1.8, 0, 1.6, 0.6, 1.4);
  return list;
}

/** Nur für Proben: springt zu dieser Sekunde. */
export const introAt = (player, seconds) => void (audience.get(player.id).began = Date.now() - seconds * 1000);
/** Nur für Proben: was gerade läuft. */
export const introOf = player => {
  const show = audience.get(player.id);
  return show && { t: show.began ? clock(show) : 0, actors: [...show.actors.keys()], soldiers: show.soldiers.length, hidden: troupe(show).map(actor => [...actor.hidden]), line: show.line, segment: show.segment, faults: show.faults ?? 0, stage: show.stage, players: show.players.length };
};
