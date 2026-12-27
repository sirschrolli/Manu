// Die Buch-Taste (nur mit Tastatur): Die Chronik liegt fest in der Schnellleiste, gewöhnlich auf der 9, und ihre Zahl tut sonst nichts. Wer sie drückt,
// öffnet das Hauptmenü; mit gehaltener Umschalttaste setzt er die gewählte Fähigkeit ein. Die Hand springt dabei auf ihren alten Platz zurück.
//
// Gemeldet wird nur „von Platz a nach Platz b“, nicht, ob es eine Zahl oder das Mausrad war. Ein Sprung über mehrere Plätze ist eine Zahl und gilt sofort.
// Ein Schritt zum Nachbarn (auch 1 und 9 sind Nachbarn) gilt erst, wenn er dort kurz stehen bleibt – und gar nicht, wenn er gerade am Rad dreht.
import { system, world } from "@minecraft/server";
import { answer, ask, on } from "../core/bus.js";
import { alive } from "../core/combat.js";
import { onKeyboard } from "../core/device.js";
import { everyone } from "../core/everyone.js";
import { openHub } from "../core/hub.js";
import { dismiss, formOpen, windowOpen } from "../core/menu.js";
import { t, tell } from "../core/text.js";
import { every, guard, later, soon } from "../core/time.js";
import { use } from "./abilities.js";
import { BOOK, bookKey, set, setting } from "./settings.js";

/** So weit weg ist es sicher eine Zahl (ein schnelles Rad überspringt auch einmal einen Platz); so lange (Ticks) muss vorher Ruhe gewesen sein; so lange
 *  bleibt er stehen, bis ein Schritt zum Nachbarn zählt – im Kampf (geduckt) kürzer, dort ist ein Versehen weniger lästig als ein Warten. */
const FAR = 3, CALM = 6, STAY = 5, STAY_SNEAKING = 3;
/** Spieler -> { at }: sein letzter Wechsel des Platzes; Spieler -> der Platz, auf den wir ihn gerade selbst zurückstellen */
const turned = new Map(), sent = new Map();

/** Nicht im Warteraum oder Intro, nicht am Boden, nicht als Fledermaus, nicht in einem Fenster oder Minispiel. */
const free = player => alive(player) && !windowOpen(player) && !ask("waiting", { player }) && !ask("downed", { player }, false) && !ask("bat", { player }, false);

/** Was die Taste jetzt täte: "menu", "ability" – oder nichts, dann hält er einfach das Buch in der Hand. */
const meant = player => (player.isSneaking && setting(player, "trigger") === "book" ? "ability" : setting(player, "book_key") ? "menu" : undefined);

function act(player, back, what) {
  sent.set(player.id, back);
  player.selectedSlotIndex = back;
  if (what === "ability") use(player);
  else soon(() => player.isValid && openHub(player), "Buch-Taste");
}

world.afterEvents.playerHotbarSelectedSlotChange.subscribe(guard("Buch-Taste", ({ player, previousSlotSelected: from, newSlotSelected: to, itemStack }) => {
  const own = sent.get(player.id) === to, now = { at: system.currentTick }, before = turned.get(player.id)?.at ?? -100;
  sent.delete(player.id);
  if (own) return;
  turned.set(player.id, now);
  const apart = Math.abs(to - from), far = Math.min(apart, 9 - apart) >= FAR, calm = now.at - before > CALM;
  if (itemStack?.typeId !== BOOK || !onKeyboard(player)) return;
  // Auch hinter einem offenen Fenster wechseln die Zahlen den Platz. Dieselbe Taste schließt es wieder (wie in Java) – und die Hand geht zurück: Bliebe sie auf dem Buch, meldete das Spiel den
  // nächsten Druck gar nicht mehr, denn dann steht er schon dort. (Beim Nachbarplatz kann es das Mausrad sein, mit dem er in einer Liste rollt: Da schließt nichts.)
  if (setting(player, "book_key") && formOpen(player)) {
    const back = () => (sent.set(player.id, from), (player.selectedSlotIndex = from));
    if (far && calm) return void (dismiss(player), back());
    return void later(STAY, () => player.isValid && turned.get(player.id) === now && player.selectedSlotIndex === to && formOpen(player) && back(), "Buch-Taste");
  }
  if (!free(player)) return;
  const what = meant(player);
  if (!what || !far && !calm) return;
  if (far && calm) return void act(player, from, what);
  later(what === "ability" ? STAY_SNEAKING : STAY, () => {
    if (player.isValid && turned.get(player.id) === now && player.selectedSlotIndex === to && free(player)) act(player, from, what);
  }, "Buch-Taste");
}));
world.afterEvents.playerLeave.subscribe(({ playerId }) => {
  for (const map of [turned, sent, since]) map.delete(playerId);
});

world.afterEvents.playerEmote.subscribe(guard("Emote", ({ player }) => {
  if (setting(player, "emote") && free(player)) openHub(player);
}));

// ------------------------------------------------------------------------------------------------ Was welche Taste tut
/** „9: Menü · Umschalt + 9: Fähigkeit“ – mit der Zahl, auf der die Chronik bei ihm wirklich liegt. `undefined`, wenn beides abgeschaltet ist. */
export function keysText(player) {
  const menu = setting(player, "book_key"), ability = setting(player, "trigger") === "book", key = bookKey(player);
  if (!menu && !ability) return undefined;
  if (key === undefined) return t("kaw.hero.keys.nowhere");
  return menu && ability ? t("kaw.hero.keys.both", key, key) : t(menu ? "kaw.hero.keys.menu" : "kaw.hero.keys.ability", key);
}

// Einmal erfährt es jeder, der mit der Tastatur spielt: sobald er seine Chronik hat und gerade nichts anderes ansteht. Wer neu ist, hat die Zahl fürs Menü schon
// bei der Begrüßung gelesen (story/chronicle.js), und die der Fähigkeit nennt ihm das Spiel, wenn er seine erste lernt (learn.js).
answer("menu_key", ({ player }) => (onKeyboard(player) && setting(player, "book_key") ? bookKey(player) : undefined));
on("welcomed", ({ player, key }) => key && set(player, "keys_told", true));
const since = new Map(), SETTLED = 300;
every(60, () => {
  for (const player of everyone()) {
    if (!player.isValid || setting(player, "keys_told")) continue;
    if (!since.has(player.id)) since.set(player.id, system.currentTick);
    if (system.currentTick - since.get(player.id) < SETTLED || !onKeyboard(player) || !free(player) || bookKey(player) === undefined) continue;
    const keys = keysText(player);
    if (keys) tell(player, "§e", t("kaw.hero.keys.new"), " §f", keys, "§r §7", t("kaw.hero.keys.where"));
    set(player, "keys_told", true);
  }
}, "Hinweis auf die Tasten");
