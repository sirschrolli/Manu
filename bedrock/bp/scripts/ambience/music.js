// Musik, je Spieler für sich:
//
// – Jede Welt hat ihr eigenes Stück (die Oberwelt eines für den Tag, eines für die Nacht). Kurz nach dem Betreten erklingt es, danach im Wechsel mit
//   Stücken von Minecraft: in den Welten der Mod jedes zweite, in Oberwelt, Nether und End jedes dritte. Die Pausen sind die von Minecraft (zehn bis
//   zwanzig Minuten). In den drei Welten von Minecraft spielt das Spiel seine Stücke selbst, in den eigenen legen wir auch die auf.
// – Kämpft in der Nähe ein Boss, spielt sein Kampfthema: Stufe 1, unter der Hälfte seines Lebens Stufe 2 (und dabei bleibt es), am Ende der
//   Siegesklang. Bosse müssen dafür nur „boss_started“ und „boss_defeated“ ansagen (`music`: ein anderes Thema oder Stück, false: keins).
//
// Von Hand – `name` ist ein Boss („fire_dragon_boss“), ein Thema („dragon“, „magic“, „beast“, „dark“, „warrior“) oder ein Stück („music.creation_battle“):
//   playBossMusic(players, name, { stage: 2 })     Kampfmusik für diese Spieler, bis …
//   stopBossMusic(players, { victory: true })      … sie endet (mit oder ohne Siegesklang)
//   playPiece(player, "intro.music")               ein Stück außer der Reihe (Intro); alles andere schweigt, bis es zu Ende ist oder stopPiece(player)
import { system, world } from "@minecraft/server";
import { BIOME_MUSIC, BOSSES, PAUSE, PIECES, WORLDS } from "../data/music.js";
import { short } from "../core/body.js";
import { ask, on } from "../core/bus.js";
import { soundId } from "../core/sounds.js";
import { every } from "../core/time.js";
import { setting } from "./settings.js";

/** So lang dauert ein Stück von Minecraft ungefähr (Ticks); genau weiß es nur das Spiel. */
const FOREIGN = 4200;
/** Kommt jemand so bald in eine Welt zurück, beginnt ihr Stück nicht schon wieder. */
const FRESH = 12000;
/** Ab dieser Nähe hört man die Musik eines Kampfs, jenseits davon endet sie (Blöcke). */
const NEAR = 64;
const FAR = 112;

const states = new Map();
const state = player => {
  let found = states.get(player.id);
  if (!found) states.set(player.id, (found = { world: undefined, next: 0, until: 0, piece: "", turn: 0, heard: {}, fight: undefined, extra: undefined }));
  return found;
};
const between = ([low, high]) => low + Math.floor(Math.random() * (high - low));
const length = name => Math.ceil((PIECES[name] ?? FOREIGN / 20) * 20);
const night = () => {
  const time = world.getTimeOfDay();
  return time >= 13000 && time < 23000;
};
function underwater(player) {
  try {
    return !!player.isInWater && !!player.dimension.getBlock(player.getHeadLocation())?.isLiquid;
  } catch {
    return false;
  }
}

function start(player, name, { fade = 1, loop = false, gentle = false } = {}) {
  const options = { fade, loop, volume: 1 };
  // queueMusic wartet, bis das laufende Stück zu Ende ist; playMusic löst es ab
  if (gentle) player.queueMusic(soundId(name), options);
  else player.playMusic(soundId(name), options);
}

// ------------------------------------------------------------------------------------------------------------------ Welten
/** Das Stück, das Minecraft an dieser Stelle spielen würde (nach dem Biom, sonst nach der Welt). */
function foreign(player, theme) {
  try {
    return BIOME_MUSIC[player.dimension.getBiome(player.location).id] ?? theme.others;
  } catch {
    return theme.others;
  }
}

function silence(player, s, now) {
  if (s.piece && now < s.until) player.stopMusic();
  s.piece = "";
  s.until = now;
}

function worlds(player, s, now) {
  const id = player.dimension.id, theme = WORLDS[id];
  if (s.world !== id) {
    silence(player, s, now);
    s.world = id;
    s.turn = 0;
    s.next = now + (now - (s.heard[id] ?? -FRESH) < FRESH ? between(PAUSE) : 100 + between([0, 100]));
  }
  if (!theme) return;
  const wanted = setting(player, "world");
  // ohne „Musik der Welten“ bleibt die von Minecraft; in dessen Welten spielt das Spiel sie selbst
  if (!wanted && PIECES[s.piece]) silence(player, s, now);
  if ((!wanted && !theme.others) || now < s.until || now < s.next) return;
  if (s.piece) {                                   // eines ist zu Ende: Pause. In den Welten von Minecraft vergehen darin auch dessen Stücke.
    s.piece = "";
    s.next = now + between(PAUSE);
    if (!theme.others) for (let i = 1; i < theme.every; i++) s.next += FOREIGN + between(PAUSE);
    return;
  }
  if ((theme.dry && underwater(player)) || ask("waiting", { player }, false)) {
    s.next = now + 200;
    return;
  }
  const own = wanted && (!theme.others || s.turn % theme.every === 0);
  s.turn++;
  s.piece = own ? (theme.night && night() ? theme.night : theme.day) : foreign(player, theme);
  s.until = now + length(s.piece);
  if (own) s.heard[id] = s.until;
  start(player, s.piece, { fade: 2, gentle: !theme.others });
}

// ------------------------------------------------------------------------------------------------------------------ Kämpfe
/** Laufende Kämpfe: Kennung des Bosses -> { boss, pieces: [Stufe 1, Stufe 2], stage, gone } */
const fights = new Map();

/** Die beiden Stücke zu einem Boss, einem Thema oder einem einzelnen Stück; nichts, wenn er keine Kampfmusik hat. */
export function battlePieces(name) {
  const plain = String(name).replace(/^kingdomsatwar:/, "");
  if (PIECES[plain]) return [plain, plain];
  const theme = BOSSES[plain] ?? plain;
  return PIECES[`music.battle_${theme}_1`] ? [`music.battle_${theme}_1`, `music.battle_${theme}_2`] : undefined;
}

function enter(player, s, fight) {
  s.fight = fight;
  s.stage = fight.stage;
  s.piece = "";
  start(player, fight.pieces[fight.stage - 1], { fade: 1, loop: true });
}

function leave(player, s, now, victory) {
  s.fight = undefined;
  if (victory && setting(player, "battle")) {
    s.piece = "music.victory";
    s.until = now + length(s.piece);
    start(player, s.piece, { fade: 0.4 });
  } else {
    player.stopMusic();
    s.piece = "";
    s.next = now + between(PAUSE);
  }
}

const distance = (a, b) => Math.hypot(a.x - b.x, a.y - b.y, a.z - b.z);
const hears = (player, fight, range) => {
  try {
    return fight.boss.isValid && player.dimension.id === fight.boss.dimension.id && distance(player.location, fight.boss.location) <= range;
  } catch {
    return false;
  }
};

function battle(player, s, now) {
  const own = setting(player, "battle");
  if (s.fight && (!own || s.fight.over || (s.fight.boss && !hears(player, s.fight, FAR)))) {
    // solange der Boss kurz nicht zu finden ist (er wechselt die Welt, sein Gebiet lädt), läuft die Musik weiter
    if (own && !s.fight.over && s.fight.boss && !s.fight.boss.isValid) return true;
    leave(player, s, now, own && s.fight.victory);
  }
  if (!s.fight && own) {
    for (const fight of fights.values()) {
      if (!fight.over && hears(player, fight, NEAR)) {
        enter(player, s, fight);
        break;
      }
    }
  }
  if (!s.fight) return false;
  if (s.stage !== s.fight.stage) {
    s.stage = s.fight.stage;
    const [first, second] = s.fight.pieces;
    if (first !== second) start(player, second, { fade: 1.5, loop: true });
  }
  return true;
}

function watch() {
  for (const [id, fight] of fights) {
    if (fight.over) {
      fights.delete(id);
    } else if (!fight.boss.isValid) {
      if (++fight.gone > 5) fight.over = true;
    } else {
      fight.gone = 0;
      const health = fight.boss.getComponent("minecraft:health");
      if (health && health.currentValue < health.effectiveMax * 0.5) fight.stage = 2;
    }
  }
}

on("boss_started", ({ boss, id, music }) => {
  const pieces = music === false || !boss?.isValid ? undefined : battlePieces(typeof music === "string" ? music : BOSSES[short(boss)] ? short(boss) : id);
  if (pieces) fights.set(boss.id, { boss, pieces, stage: 1, gone: 0, over: false, victory: false });
});
const finish = victory => ({ boss }) => {
  const fight = boss && fights.get(boss.id);
  if (fight) Object.assign(fight, { over: true, victory });
};
on("boss_defeated", finish(true));
on("boss_left", finish(false));

export function playBossMusic(players, name, { stage = 1 } = {}) {
  const pieces = battlePieces(name);
  if (!pieces) return false;
  const fight = { pieces, stage, over: false, victory: false };
  for (const player of players) if (player.isValid && setting(player, "battle")) enter(player, state(player), fight);
  return true;
}

export function stopBossMusic(players, { victory = false } = {}) {
  for (const player of players) {
    const s = states.get(player.id);
    if (player.isValid && s?.fight) leave(player, s, system.currentTick, victory);
  }
}

// ------------------------------------------------------------------------------------------------------------------ außer der Reihe
export function playPiece(player, name, { fade = 0.5, loop = false } = {}) {
  const s = state(player);
  s.extra = { until: loop ? Infinity : system.currentTick + length(name) };
  s.piece = "";
  start(player, name, { fade, loop });
}

export function stopPiece(player) {
  const s = states.get(player.id);
  if (!s?.extra) return;
  s.extra = undefined;
  s.next = system.currentTick + between(PAUSE);
  if (player.isValid) player.stopMusic();
}

/** Was dieser Spieler gerade hört, soweit es von uns kommt (für Proben). */
export const playing = player => {
  const s = states.get(player.id);
  return s?.fight ? s.fight.pieces[s.stage - 1] : s?.piece ?? "";
};

/** Ein Schritt für diese Spieler; `now` in Ticks (Proben zählen selbst). */
export function conduct(players, now) {
  watch();
  for (const player of players) {
    const s = state(player);
    if (s.extra) {
      if (now < s.extra.until) continue;
      s.extra = undefined;
      s.next = now + between(PAUSE);
    }
    if (!battle(player, s, now)) worlds(player, s, now);
  }
}

every(20, () => conduct(world.getAllPlayers(), system.currentTick), "Musik");
world.afterEvents.playerLeave.subscribe(event => states.delete(event.playerId));
