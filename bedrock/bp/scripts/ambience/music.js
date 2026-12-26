// Musik, je Spieler für sich:
//
// – Jede Welt hat ihr eigenes Stück (die Oberwelt eines für den Tag, eines für die Nacht). Kurz nach dem Betreten erklingt es, danach im Wechsel mit
//   Stücken von Minecraft, die das Spiel selbst auflegt: in den Welten der Mod ist jedes zweite ein eigenes, in Oberwelt, Nether und End etwa jedes dritte.
// – Drachenfriedhof und Blauregental haben eigene Stücke (LANDS).
// – Kämpft in der Nähe ein Boss, spielt sein Kampfthema. Wer wann welches hört (Nähe, Stufe 2 unter der Hälfte des Lebens, Sieg), sagen die Bosse mit
//   „fight_music“ an (boss/core/music.js); hier wird nur aufgelegt, übergeblendet und am Ende der Siegesklang gespielt.
//
// Von Hand – `name` ist ein Thema („dragon“, „magic“, „beast“, „dark“, „warrior“), ein Boss („fire_dragon_boss“) oder ein Stück („music.creation_battle“):
//   playBossMusic(players, name, { stage: 2 })     Kampfmusik für diese Spieler, bis …
//   stopBossMusic(players, { victory: true })      … sie endet (mit oder ohne Siegesklang)
//   playPiece(player, "intro.music")               ein Stück außer der Reihe (Intro); alles andere schweigt, bis es zu Ende ist oder stopPiece(player)
import { system, world } from "@minecraft/server";
import { BOSSES, LANDS, PIECES, WORLDS } from "../data/music.js";
import { ask, on } from "../core/bus.js";
import { everyone } from "../core/everyone.js";
import { soundId } from "../core/sounds.js";
import { every } from "../core/time.js";
import { setting } from "./settings.js";

/** So lang dauert ein Stück von Minecraft ungefähr (Ticks); genau weiß es nur das Spiel. */
const FOREIGN = 4200;
const VICTORY = "music.victory";
/** Pausen zwischen zwei Stücken: in Welten mit eigener Musik ein bis drei Minuten, sonst länger – so hält es Bedrock (music_definitions). */
const PAUSE = { near: [1200, 3600], far: [6000, 12000] };
/** Kommt jemand so bald in eine Welt zurück, beginnt ihr Stück nicht schon wieder. */
const FRESH = 12000;

const states = new Map();
const state = player => {
  let found = states.get(player.id);
  if (!found) states.set(player.id, (found = { world: undefined, land: "", next: 0, until: 0, late: 0, piece: "", heard: {}, fight: undefined, battle: "", won: false, extra: undefined }));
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

/** Lebt im End der Enderdrache, gehört die Musik ihm (wie in Java). */
function dragon(player) {
  if (player.dimension.id !== "minecraft:the_end") return false;
  return player.dimension.getEntities({ type: "minecraft:ender_dragon", location: player.location, maxDistance: 192, closest: 1 }).length > 0;
}

function start(player, name, { fade = 1, loop = false, gentle = false } = {}) {
  const options = { fade, loop, volume: 1 };
  // queueMusic wartet, bis das laufende Stück zu Ende ist; playMusic löst es ab
  if (gentle) player.queueMusic(soundId(name), options);
  else player.playMusic(soundId(name), options);
}

// ------------------------------------------------------------------------------------------------------------------ Welten
/** Wann nach dem Ende eines eigenen Stücks das nächste kommt: Dazwischen legt das Spiel seine eigenen auf. */
function gap(theme) {
  const pause = theme?.every === 2 ? PAUSE.near : PAUSE.far;
  let ticks = between(pause);
  for (let i = 1; i < (theme?.every ?? 1); i++) ticks += FOREIGN + between(pause);
  return ticks;
}

/** Beendet ein laufendes Stück der Welt (oder eines, das noch auf seinen Einsatz wartet); der Siegesklang darf ausklingen. */
function silence(player, s, now) {
  if (s.piece === VICTORY && now < s.until) return;
  if ((s.piece && now < s.until) || now < s.late) player.stopMusic();
  s.piece = "";
  s.late = 0;
  s.until = now;
}

function worlds(player, s, now) {
  const id = player.dimension.id, theme = WORLDS[id];
  if (s.world !== id) {
    silence(player, s, now);
    s.world = id;
    s.next = Math.max(now, s.until) + (now - (s.heard[id] ?? -FRESH) < FRESH ? gap(theme) : 100 + between([0, 100]));
  }
  // Manche Landschaft hat ihr eigenes Stück: Wer sie betritt, hört es bald – auch wenn das Spiel gerade etwas anderes aufgelegt hat
  const land = LANDS[ask("biome", { player }, "")] ?? "", fresh = land && now - (s.heard[land] ?? -FRESH) >= FRESH;
  if (land !== s.land) {
    s.land = land;
    if (fresh && now >= s.until) s.next = now + between([60, 140]);
  }
  // Welten ohne eigenes Stück (Kampfwelten, Dungeons) und wer „Musik der Welten“ abschaltet, behalten die von Minecraft
  if (!theme || !setting(player, "world")) return silence(player, s, now);
  if (dragon(player)) {
    s.next = Math.max(s.next, now + 200);
    return silence(player, s, now);
  }
  if (now < s.until || now < s.next) return;
  if (s.piece) {                                                     // eines ist zu Ende
    s.piece = "";
    s.next = now + gap(theme);
    return;
  }
  if ((theme.dry && underwater(player)) || ask("waiting", { player }, false)) {
    s.next = now + 200;
    return;
  }
  s.piece = land || (theme.night && night() ? theme.night : theme.day);
  s.until = s.heard[id] = now + length(s.piece);
  if (land) s.heard[land] = s.until;
  // Ein Stück seiner Landschaft löst beim ersten Mal ab, was gerade läuft; sonst beginnt es erst, wenn das laufende Stück des Spiels zu Ende ist
  s.late = fresh ? s.until : s.until + FOREIGN;
  start(player, s.piece, { fade: 2, gentle: !fresh });
}

// ------------------------------------------------------------------------------------------------------------------ Kämpfe
/** Die beiden Stücke zu einem Thema, einem Boss oder einem einzelnen Stück; nichts, wenn es dazu keine Kampfmusik gibt. */
export function battlePieces(name) {
  const plain = String(name).replace(/^kingdomsatwar:/, "");
  for (const piece of [plain, `music.${plain}`]) if (PIECES[piece]) return [piece, piece];
  const theme = BOSSES[plain] ?? plain;
  return PIECES[`music.battle_${theme}_1`] ? [`music.battle_${theme}_1`, `music.battle_${theme}_2`] : undefined;
}

/** Bringt, was er hört, auf den Stand des Kampfs; wahr, solange Kampfmusik läuft. */
function battle(player, s, now) {
  const own = setting(player, "battle"), piece = own && s.fight ? s.fight.pieces[s.fight.stage - 1] : "";
  if (piece !== s.battle) {
    if (piece) {
      // (so lange verklingt das alte, dann erst beginnt das neue – gemessen im Film: Mit 1,5 s war es mitten im Kampf zwei Sekunden still)
      start(player, piece, { fade: s.battle ? 0.3 : 0.6, loop: true });
      s.piece = "";
      s.late = 0;
    } else if (own && s.won) {
      s.piece = VICTORY;
      s.until = now + length(s.piece);
      start(player, s.piece, { fade: 0.4 });
    } else {
      player.stopMusic();
      s.next = now + gap(WORLDS[player.dimension.id]);
    }
    s.battle = piece;
  }
  s.won = false;
  return !!piece;
}

function fight(player, name, stage, won, now) {
  const s = state(player), pieces = name ? battlePieces(name) : undefined;
  s.fight = pieces && { pieces, stage: stage === 2 ? 2 : 1 };
  s.won = !!won;
  if (!s.extra) battle(player, s, now);                              // während eines Intros wartet er
}

on("fight_music", ({ player, theme, stage, won }) => {
  if (player?.isValid) fight(player, theme, stage, won, system.currentTick);
});

export function playBossMusic(players, name, { stage = 1 } = {}) {
  if (!battlePieces(name)) return false;
  for (const player of players) if (player.isValid) fight(player, name, stage, false, system.currentTick);
  return true;
}

export function stopBossMusic(players, { victory = false } = {}) {
  for (const player of players) if (player.isValid && states.get(player.id)?.fight) fight(player, undefined, 1, victory, system.currentTick);
}

// ------------------------------------------------------------------------------------------------------------------ außer der Reihe
export function playPiece(player, name, { fade = 0.5, loop = false } = {}) {
  const s = state(player);
  s.extra = { until: loop ? Infinity : system.currentTick + length(name) };
  s.piece = s.battle = "";
  start(player, name, { fade, loop });
}

export function stopPiece(player) {
  const s = states.get(player.id);
  if (!s?.extra) return;
  s.extra = undefined;
  s.next = system.currentTick + gap(WORLDS[player.dimension.id]);
  if (player.isValid) player.stopMusic();
}

/** Was dieser Spieler gerade hört, soweit es von uns kommt (für Proben). */
export const playing = player => {
  const s = states.get(player.id);
  return s?.battle || s?.piece || "";
};

/** Ein Schritt für diese Spieler; `now` in Ticks (Proben zählen selbst). */
export function conduct(players, now) {
  for (const player of players) {
    const s = state(player);
    if (s.extra) {
      if (now < s.extra.until) continue;
      s.extra = undefined;
      s.next = now + gap(WORLDS[player.dimension.id]);
    }
    if (!battle(player, s, now)) worlds(player, s, now);
  }
}

every(40, () => conduct(everyone(), system.currentTick), "Musik");
world.afterEvents.playerLeave.subscribe(event => states.delete(event.playerId));
