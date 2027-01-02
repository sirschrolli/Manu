// Texte: Der Server kennt die Sprache der Spieler nicht, darum geht alles als Schlüssel hinaus, und jedes Spiel übersetzt selbst.
import { system, world } from "@minecraft/server";
import { LINES } from "../data/lines.js";
import { DEVICES, ONES } from "../data/wording.js";
import { onGamepad, onKeyboard } from "./device.js";
import { ink } from "./ink.js";
import { later } from "./time.js";

// Auf dem Prüfserver sieht `known` jeden Schlüssel an, ehe er hinausgeht (tests/lib/probe.js); im fertigen Paket ist es leer.
let known;
export const watchKeys = check => void (known = check);

// … und `heard`, was der Spieler liest: Chat („chat“), die Zeile über der Schnellleiste („bar“), große Titel („title“). (tests/lib/augen.js)
let heard;
export const watchTexts = fn => void (heard = fn);

/** Steht die erste Zahl unter den Werten für genau eins? */
const NUMBER = /^[+-]?\d+(?:[.,]\d+)?$/;
const single = args => Math.abs(Number(args.find(value => typeof value === "number" || typeof value === "string" && NUMBER.test(value)))) === 1;

/** Ein übersetzter Text; Argumente dürfen Texte, Zahlen oder wieder übersetzte Texte sein. (Tränke nennt das Spiel „%potion.heal.name“: Das „%“ fällt weg.)
 *  „%s Soldaten folgen dir“ heißt bei einem „1 Soldat folgt dir“: Das ist der Text „….one“, wo es ihn gibt (rp/texts/einzahl.*.lang, tools/kaw/wording.py). */
export function t(key, ...args) {
  let translate = key?.[0] === "%" ? key.slice(1) : key;
  if (args.length && ONES.has(translate) && single(args)) translate += ".one";
  known?.(translate);
  return args.length ? { translate, with: { rawtext: args.map(raw) } } : { translate };
}

/** Zeichen, die der Grundschrift fehlen -> ein eigenes Bildzeichen oder etwas, das sie hat. Ein einziges davon genügt, und das Spiel schreibt den ganzen Text in seiner
 *  dünnen Ersatzschrift (im Film des Nutzers zu sehen: ein „•“, und das ganze Stadtfenster sah anders aus). „·“, „…“, „–“ und „×“ hat sie.
 *  Der Bau tauscht nach derselben Liste auch die Sprachdateien aus (tools/kaw/common.py liest sie hier: Es muss JSON bleiben). */
const LETTERS = {
  "↑": "\ue530", "↗": "\ue531", "→": "\ue532", "↘": "\ue533", "↓": "\ue534", "↙": "\ue535", "←": "\ue536", "↖": "\ue537", "▲": "\ue530", "◀": "\ue536",
  "★": "\ue23a", "☆": "\ue23b", "✦": "\ue23a", "✔": "\ue238", "✘": "\ue239", "◆": "\ue302", "●": "\ue307", "○": "\ue308", "■": "█", "□": "░",
  "⚔": "\ue30a", "♛": "\ue301", "⚜": "\ue301", "❤": "\ue305", "☠": "\ue300", "•": "·", "−": "-", "±": "+/-", "≈": "~", "°": ""
};
const FOREIGN = new RegExp(`[${Object.keys(LETTERS).join("")}]`, "g");
export const letters = text => text.replace(FOREIGN, letter => LETTERS[letter]);

/** Ein Stück Text, wie das Spiel es haben will; eine Liste wird zu einem Stück aus mehreren (eine Liste IN einer Nachricht nimmt das Spiel nicht an). */
export function raw(value) {
  return Array.isArray(value) ? join(...value) : value !== null && typeof value === "object" ? value : { text: letters(String(value)) };
}

/** Mehrere Stücke hintereinander. Was es nicht gibt (`bedingung && …`), entfällt. */
const there = part => part !== undefined && part !== null && part !== false;
export const join = (...parts) => ({ rawtext: parts.filter(there).map(raw) });

/** Ein mehrzeiliger Text der Sprachdatei (dort in Zeilen zerlegt, siehe data/lines.js); Argumente gelten für jede Zeile. */
export function para(key, ...args) {
  const n = LINES[key];
  if (!n) return t(key, ...args);
  return lines(...Array.from({ length: n }, (_, i) => t(`${key}.${i + 1}`, ...args)));
}

/** Eine Kommazahl in der Sprache dessen, der sie liest: „1,25“ und „1.25“; ganze Zahlen ohne Nachkommastellen. */
export function decimal(value, digits = 2) {
  const [whole, rest] = String(+value.toFixed(digits)).split(".");
  return rest ? join(whole, t("kaw.decimal"), rest) : whole;
}

export const lines = (...parts) => join(...parts.filter(there).flatMap((part, i) => (i ? ["\n", part] : [part])));

/** Dieselbe Anweisung für sein Gerät: Die Texte sagen „antippen“; mit der Maus liest er „Rechtsklick“ oder „anklicken“, mit dem Controller „LT/L2“ (tools/kaw/devices.py).
 *  Alles, was an einen einzelnen Spieler hinausgeht, kommt hier vorbei: Chat, Zeile, Titel und jedes Fenster. */
export function suited(player, part) {
  const way = onKeyboard(player) ? ".maus" : onGamepad(player) ? ".pad" : undefined;
  return way ? turned(part, way) : part;
}
function turned(part, way) {
  if (part === null || typeof part !== "object") return part;
  if (Array.isArray(part)) {
    const parts = part.map(one => turned(one, way));
    return parts.some((one, i) => one !== part[i]) ? parts : part;
  }
  const out = {};
  if (DEVICES.has(part.translate)) out.translate = part.translate + way;
  if (out.translate) known?.(out.translate);
  for (const inner of ["rawtext", "with"]) {
    const found = part[inner] && turned(part[inner], way);
    if (found !== part[inner]) out[inner] = found;
  }
  return Object.keys(out).length ? { ...part, ...out } : part;
}

// Im Warteraum und beim Intro redet niemand dazwischen: Große Titel und die Zeile über der Schnellleiste entfallen, Nachrichten im Chat warten.
const muted = new Map();
/** `mute(player)`: still; `mute(player, false)`: Was inzwischen gesagt wurde, kommt jetzt. */
export function mute(player, on = true) {
  if (on) return void (muted.has(player.id) || muted.set(player.id, []));
  const kept = muted.get(player.id) ?? [];
  muted.delete(player.id);
  if (player.isValid) for (const message of kept.slice(-20)) player.sendMessage(message);
}

world.afterEvents.playerLeave.subscribe(({ playerId }) => [muted, lately, turns].forEach(map => map.delete(playerId)));

export function tell(player, ...parts) {
  if (!player?.isValid) return;                          // eben gegangen
  const text = ink(suited(player, join(...parts)), "chat");
  heard?.(player, "chat", text);
  if (muted.has(player.id)) muted.get(player.id).push(text);
  else player.sendMessage(text);
}

// Der Erzähler, eine Titelkarte oder das Intro sollen nicht mitten im Satz von „+3 Münzen“ überschrieben werden: Solange `hold` gilt, bleiben
// die Zeilen der anderen weg (`free` fragt nach). `what`: "bar" (über der Schnellleiste) oder "title" (Bildmitte).
const held = new Map();
export function hold(player, ticks, what = "bar") {
  held.set(`${player.id}|${what}`, system.currentTick + ticks);
}
export function free(player, what = "bar") {
  const key = `${player.id}|${what}`, until = held.get(key);
  if (until === undefined) return true;
  if (until > system.currentTick) return false;
  held.delete(key);
  return true;
}

/** Dieselbe Zeile noch einmal, während sie noch steht? Viele melden sich alle paar Ticks, und das Gerät legte sie jedes Mal neu an. */
const lately = new Map(), STANDS = 20;
function stands(player, line) {
  const text = JSON.stringify(line), last = lately.get(player.id), now = system.currentTick;
  if (last?.text === text && now - last.at < STANDS) return true;
  lately.set(player.id, { text, at: now });
  return false;
}
/** Eine Zeile über der Schnellleiste. */
export function actionbar(player, ...parts) {
  if (!free(player) || muted.has(player.id)) return;
  const line = suited(player, join(...parts));
  heard?.(player, "bar", line);
  if (!stands(player, line)) player.onScreenDisplay.setActionBar(line);
}

/** Wer die großen Titel zeichnet (core/screen.js: eine Karte): (player, oben, unten, ticks) => zeigt er ihn? Sonst zeigt ihn das Spiel. */
let card;
export const titles = fn => void (card = fn);
/** Die Bildmitte gehört immer nur einem (CenterStage der Java-Mod): Läuft der Aufstieg eines Helden oder steht die Titelkarte eines Kapitels da, wartet ein Titel und kommt danach
 *  ganz; kommt inzwischen noch einer, gilt der letzte. `fn(player)`: wie viele Ticks noch (core/screen.js). Die Reisetafel wartet nicht: Sie steht, bis worlds/curtain.js sie abräumt. */
let taken;
export const centre = fn => void (taken = fn);
const BOARD = 400, turns = new Map();
/**
 * Große Schrift in der Bildmitte, darunter eine kleinere Zeile. Zeiten in Ticks; `loud`: auch, wenn sonst Stille gilt (`mute`); `draw(player, ticks)`: zeigt
 * ihn selbst, etwa als gemalte Karte (boss/core/card.js), und sagt, ob es ging; `urgent`: wartet auf niemanden.
 */
export function title(player, main, sub, { fadeIn = 10, stay = 60, fadeOut = 20, loud = false, draw, urgent = false } = {}) {
  if (muted.has(player.id) && !loud) return;
  const big = ink(suited(player, main), "chat"), small = sub === undefined ? undefined : ink(suited(player, sub), "chat"), ticks = fadeIn + stay + fadeOut, turn = {};
  heard?.(player, "title", big, small);
  turns.set(player.id, turn);
  const show = () => {
    const wait = urgent || ticks > BOARD ? 0 : taken?.(player) ?? 0;
    hold(player, wait + ticks, "title");
    if (wait > 0) return void later(wait, () => player.isValid && turns.get(player.id) === turn && show(), "Großer Titel");
    if (draw?.(player, ticks) || card?.(player, big, small, ticks)) return;
    player.onScreenDisplay.setTitle(big, { subtitle: small, fadeInDuration: fadeIn, stayDuration: stay, fadeOutDuration: fadeOut });
  };
  show();
}

/** Name eines Gegenstands oder Blocks der Mod. */
/**
 * Spricht er Deutsch? Für Namensschilder und Leisten, die das Spiel nicht übersetzt. Wer eben erst beitritt oder geht, hat noch keine Sprache (danach zu
 * fragen wirft einen Fehler) – dann gilt Deutsch.
 */
export function german(player) {
  try {
    return (player?.clientSystemInfo?.locale ?? "de").startsWith("de");
  } catch {
    return true;
  }
}

export const itemName = id => t(`item.${id}`);
/** Name einer Art, auch einer von Minecraft. */
export const entityName = id => t(`entity.${id.replace("minecraft:", "")}.name`);
