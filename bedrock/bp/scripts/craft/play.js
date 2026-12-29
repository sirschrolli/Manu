// Minispiele in der Welt. Der Spieler steht an seiner Station (oder mit der Angel am Wasser), das Bild steht in der Mitte wie das Fenster in Java, und gespielt wird mit dem, was jedes
// Gerät hat: Maustaste oder Sprungtaste (drücken, halten), Maus, Stick oder WASD. Wie in einem Fenster steht er solange still und schaut nicht umher. Ducken hört auf (in Java Esc).
//
//   const points = await play(player, game, { at, block, reach, keep });      // undefined: aufgehört, weggegangen, gestorben. keep: Gleich kommt das nächste
//                                                                              // Bild (Spiel oder `show`), bis dahin bleibt dieses stehen
//
//   game = { kind: "stir", icon, title, how: [Zeilen], intro: 34 (so viele Ticks steht die Titelkarte da, dann geht es los; beim ersten Mal länger), stick: true (beginnt auch mit dem Stick),
//            now: true (beginnt sofort), mouse: true (hört auf die Maus: Das Bild der Welt steht still, während er sie bewegt), quiet: true (sagt nichts, wenn er aufhört),
//            after: { ticks, line(ergebnis), sound(me, ergebnis) } (so lange steht danach noch da, wie gut es war), step(input, me), draw(me), picture(me), scene(me) }
//     input: { tap, held, presses, changes, x, y, turn, lag, since, shift }     siehe keys.js; lag: so viele Ticks hinkt das Bild des Spielers nach; since: vor höchstens so vielen
//       Millisekunden kam die Eingabe an; shift: so viele Ticks hinkt seine Hand dem hinterher, was das Bild vorausgezeigt hat (rewind.js)
//     step gibt etwas zurück, sobald das Spiel aus ist; me.t zählt die Ticks, me.now sind Millisekunden, me.say(text, farbe) zeigt kurz ein Urteil,
//     me.sound(…) klingt, me.early: so viele Ticks zeigt das Bild voraus, me.slack: so viele Millisekunden drückt es ein Auge zu (langer Weg zum Server, ungenaue Ankunft)
//     name, line: zwei Texte, die der Server schickt; der erste Buchstabe sagt, wo sie stehen (tools/kaw/spiele.py: `named`)
//     picture gibt die Marken fürs Bild zurück (rp/ui/kaw_handwerk, tools/kaw/spiele.py): Gesendet wird nur, was sich ändert – die Bewegung macht das Gerät.
//     Vor dem Start (me.t ist 0) zeigt es, wie es geht; me.keys ist die Marke, womit gespielt wird (k0_ Tastatur und Maus, k1_ Bildschirm, k2_ Knöpfe). draw gibt dasselbe als Zeilen Text zurück, jede eine Liste von Textstücken („einfache Anzeige“)
import { InputPermissionCategory, PlatformType, system, world } from "@minecraft/server";
import { G } from "../data/craft_glyphs.js";
import { alive } from "../core/combat.js";
import { astrayBy, keepLag, lagOf, learnLag } from "../core/lag.js";
import { engage } from "../core/menu.js";
import { mountBelow } from "../core/riding.js";
import { mark } from "../core/screen.js";
import { actionbar, hold, join, t } from "../core/text.js";
import { guard, report, soon } from "../core/time.js";
import { clamp, dist } from "../core/vec.js";
import { DEFAULTS, OPTIONS, set, setting } from "../hero/settings.js";
import { attend, broke, clicked, dismiss, jumped, lastClick, pretend, read } from "./keys.js";

/** Die Minispiele: "picture" (als Bild) oder "line" (einfache Anzeige: Textzeilen über der Schnellleiste). */
DEFAULTS.games = "picture";
OPTIONS.push({
  field: player => ({ type: "toggle", label: t("handwerk.wahl.einfach"), value: setting(player, "games") === "line" }),
  set: (player, plain) => set(player, "games", plain ? "line" : "picture"),
});
/** Sieht dieser Spieler die Spiele als Bild? */
export const asPicture = player => setting(player, "games") === "picture";
/** Am Fernseher einer Konsole ist die Oberfläche 540 Punkte hoch statt 360: Das Bild wächst von allein mit, die Schrift nur, wenn man es ihr sagt (Marke L1_). */
function tall(player) {
  try {
    return player.clientSystemInfo.platformType === PlatformType.Console;
  } catch {
    return false;                                                      // lädt noch
  }
}
/** Texte, die der Server schickt, sagen es mit ihrem ersten Buchstaben: klein geschrieben sind sie groß. */
const sized = (player, text) => (!text ? "" : tall(player) ? [text[0][0].toLowerCase() + text[0].slice(1), ...text.slice(1)] : text);

/** Spieler -> laufendes Spiel */
const sessions = new Map();
export const playing = player => sessions.has(player.id);
/** Das laufende Spiel (für Proben und Anzeigen). */
export const session = player => sessions.get(player.id);
/** Eben zu Ende gespielt: Spieler -> Tick. Wer klickt, klickt noch gut eine halbe Sekunde weiter, bis er sieht, dass es vorbei ist – das gilt nicht der Station vor ihm. */
const ended = new Map();
export const justPlayed = (player, ticks = 18) => system.currentTick - (ended.get(player?.id) ?? -99) < ticks;
const same = (a, b) => a && b && a.x === b.x && a.y === b.y && a.z === b.z;
/** Spielt gerade jemand an diesem Block? */
export const busy = (dimension, at) => [...sessions.values()].some(s => s.block && s.dimension.id === dimension.id && same(s.at, at));

// ------------------------------------------------------------------------------------------- wie weit das Bild nachhinkt
/** Jeder Spieler sieht die Anzeige ein paar Ticks später und sein Tippen kommt später an. Wie viel, lernen wir aus seinen Schlägen (core/lag.js); im Kampf hilft es
 *  ihm dann auch. */
export { astrayBy, lagOf, learnLag };
/** Je weiter der Weg, desto ungenauer kommt auch an, wann er drückte: bis zu einem halben Tick. Das gleicht die Wertung aus, zu sehen ist es nicht – die Felder sind so breit wie in Java. */
const slack = lag => clamp((lag - 2) * 5, 0, 25);
/** Zu welchem Augenblick (Millisekunden) passte das, was der Spieler sah, als er drückte? Genauer als ein Tick lässt es sich nicht sagen: drei Stellen darin, die mittlere
 *  in der Mitte. Gewertet wird die beste. `doubt`: so weit (Anteil am Tick) liegen die beiden anderen daneben. */
export const moments = (input, me, doubt = 0.35) => [0.5 - doubt, 0.5, 0.5 + doubt].map(f => me.now - input.lag * 50 - input.since * f);

// ------------------------------------------------------------------------------------------- Festhalten
const LOCKS = [InputPermissionCategory.LateralMovement, InputPermissionCategory.Jump, InputPermissionCategory.Camera];
const LOCKED = "kaw:locked";        // steht am Spieler, solange er festgehalten wird – falls die Welt mittendrin endet
// Kommt die Sprungtaste an, obwohl Springen gesperrt ist? 1: ja, gesehen. −1, −2: Sie kam erst, als es wieder erlaubt war (ab −2: gar nicht erst sperren). (Bis 1.0.11 zählte
// „kaw:jumpfree“ auch den, der bloß drei Sekunden lang die Anleitung las: Nach zweimal hüpfte er bei jedem Schlag am Amboss.)
const KEY = "kaw:jumpkey";
const keyOf = player => player.getDynamicProperty(KEY) ?? 0;
const READY = 20 * 20;              // so lange wartet ein Spiel ohne Titelkarte auf den ersten Druck
const PATIENCE = 160, SOON = 40;    // nach so vielen Ticks ohne Druck wird das Springen zur Probe freigegeben (SOON: in einem Spiel, das gleich beginnt)
const locks = (s, kind, player) => player.inputPermissions.isPermissionCategoryEnabled(kind) && !(kind === InputPermissionCategory.Jump && keyOf(player) <= -2)
  && !(kind === InputPermissionCategory.Camera && s.game.mouse);

function lock(s) {
  const player = s.player;
  s.locks = LOCKS.filter(kind => locks(s, kind, player));
  if (s.locks.length || s.game.mouse) player.setDynamicProperty(LOCKED, true);
  for (const kind of s.locks) player.inputPermissions.setPermissionCategory(kind, false);
  if (s.game.mouse) freeze(s);
}
function free(s) {
  const { player } = s;
  if (!player.isValid) return;
  for (const kind of s.locks) player.inputPermissions.setPermissionCategory(kind, true);
  if (s.look) melt(s);
  player.setDynamicProperty(LOCKED, undefined);
}
/**
 * Er rührt mit der Maus: Dabei dreht sich seine Figur, sein Bild aber bleibt stehen wie hinter einem Fenster. Die Kamera hängt dafür eine Handbreit vor seinem Gesicht (dahinter sähe er
 * seinen eigenen Hut von innen). Der Kopf des Spiels liegt ein Stück tiefer als seine Augen (fishing/line.js).
 */
function freeze(s) {
  const { player } = s, look = player.getRotation(), view = player.getViewDirection(), head = player.getHeadLocation();
  try {
    player.camera.setCamera("minecraft:free", { location: { x: head.x + view.x * 0.33, y: head.y + 0.1 + view.y * 0.33, z: head.z + view.z * 0.33 }, rotation: { x: look.x, y: look.y } });
    s.look = look;
    turnTo(player, { x: 0, y: look.y });                               // (schaut er schon fast senkrecht hinunter, käme die Maus sonst gleich an ihr Ende)
  } catch (error) {
    report("Minispiel: Kamera", error);
  }
}
const turnTo = (player, rotation) => void (mountBelow(player) || player.teleport(player.location, { rotation }));
function melt(s) {
  try {
    turnTo(s.player, s.look);
    s.player.camera.clear();
  } catch (error) {
    report("Minispiel: Kamera", error);
  }
}
world.afterEvents.playerSpawn.subscribe(guard("Minispiel: Fesseln lösen", ({ player, initialSpawn }) => {
  if (!initialSpawn || !player.getDynamicProperty(LOCKED)) return;
  for (const kind of LOCKS) player.inputPermissions.setPermissionCategory(kind, true);
  player.camera.clear();
  player.setDynamicProperty(LOCKED, undefined);
}));

// ------------------------------------------------------------------------------------------- Eingaben (das meiste in keys.js)
world.afterEvents.playerButtonInput.subscribe(guard("Minispiel: Tasten", ({ player, button, newButtonState }) => {
  const s = sessions.get(player.id);
  if (!s || newButtonState !== "Pressed") return;
  if (button === "Sneak") s.quit = "sneak";
  else if (!s.jumped) {
    if (s.locks.includes(InputPermissionCategory.Jump) && keyOf(player) !== 1) player.setDynamicProperty(KEY, s.unlocked ? keyOf(player) - 1 : 1);
    s.jumped = true;
  }
}));
world.afterEvents.entityStartSneaking.subscribe(guard("Minispiel: Ducken", ({ entity }) => {
  const s = sessions.get(entity?.id);
  if (s) s.quit = "sneak";
}));
world.beforeEvents.playerInteractWithBlock.subscribe(guard("Minispiel: Antippen", event => {
  if (clicked(event.player, event.isFirstEvent)) event.cancel = true;
}));
world.beforeEvents.playerInteractWithEntity.subscribe(guard("Minispiel: Antippen", event => {
  if (clicked(event.player)) event.cancel = true;
}));
world.beforeEvents.itemUse.subscribe(guard("Minispiel: Antippen", event => {
  // (Was er in diesem Spiel halten soll, darf er: Nur so meldet das Spiel, wann er loslässt)
  if (clicked(event.source) && !sessions.get(event.source.id)?.game.grips?.(event.itemStack)) event.cancel = true;
}));
world.beforeEvents.playerBreakBlock.subscribe(guard("Minispiel: Abbauen", event => {
  if (!sessions.has(event.player.id) && !busy(event.dimension, event.block.location)) return;
  event.cancel = true;
  broke(event.player);
}));

/** Nur für Proben: ein Mausklick, wie ihn das Spiel meldet (ein simulierter Spieler schlägt und benutzt höchstens zweimal je Sekunde). `first`: siehe keys.js */
export const click = clicked;
/** Nur für Proben: Ein simulierter Spieler hat keine Tasten. `hands(me, { held: true, x: 0, y: 1, tap: true })` */
export const hands = pretend;

// ------------------------------------------------------------------------------------------- Ablauf
/** Welche Spiele er schon kennt – beim ersten Mal steht die Titelkarte so lange da, dass man sie in Ruhe lesen kann. */
const MET = "kaw:spiele", FIRST = 90;
const met = (player, kind) => String(player.getDynamicProperty(MET) ?? "").split(",").includes(kind);
const meet = (player, kind) => void (kind && !met(player, kind) && player.setDynamicProperty(MET, [...String(player.getDynamicProperty(MET) ?? "").split(",").filter(Boolean), kind].join(",")));

export function play(player, game, { at = player.location, block, reach = 6, keep = false } = {}) {
  sessions.get(player.id)?.finish(undefined);
  return new Promise(resolve => {
    const s = {
      player, game, at, reach, dimension: player.dimension, block: block?.typeId, running: !!game.now, wait: 0, intro: game.intro === undefined || met(player, game.kind) ? game.intro : Math.max(FIRST, game.intro),
      before: Date.now(), painted: undefined, paintedAt: 0, sent: 0, locks: [], quit: undefined, unlocked: false, done: undefined,
      me: {
        player, t: 0, now: Date.now(), early: 0, slack: 0, said: undefined, first: game.intro !== undefined && !met(player, game.kind),
        say(text, color = "§f") {
          this.said = { text, color, until: this.t + 16 };
        },
        sound(id, pitch = 1, volume = 1) {
          player.playSound(id, { pitch, volume });
        },
      },
      finish(result) {
        if (sessions.get(player.id) !== s) return;
        sessions.delete(player.id);
        dismiss(player);
        if (result !== undefined) ended.set(player.id, system.currentTick);
        free(s);
        engage(player, false);
        const next = keep && result !== undefined;                     // gleich das nächste Bild: Bis dahin schreibt niemand dazwischen
        hold(player, next ? 3 : 0);                                    // sonst gehört die Zeile wieder allen
        if (player.isValid) {
          keepLag(player);
          if (s.painted && !next) wipe(player);
        }
        if (!sessions.size) stopLoop();
        resolve(result);
      },
    };
    sessions.set(player.id, s);
    attend(player);
    if (pictured(s)) {
      mark(player, "kaw:spielN", sized(player, game.name));
      mark(player, "kaw:spielZ", sized(player, game.line));
    }
    engage(player, true);
    lock(s);
    startLoop();
  });
}

/** Bricht ab (ohne Ergebnis). */
export const quit = player => sessions.get(player.id)?.finish(undefined);

/** Spätestens nach so vielen Millisekunden kommt dasselbe Bild noch einmal, sonst verschwände es (nach 9,5 Sekunden). */
const PICTURE = "kaw:spiel", KEEP = 8000;
/** So oft läuft ein Zeiger auf dem Gerät hin oder her, bevor ihn der Server am Rand neu ansetzt. Selten: Kommt die Nachricht einen Hauch zu spät, zuckt er dort. (Drei
 *  der längsten Läufe sind kürzer als KEEP: Mitten im Lauf kommt nie dasselbe Bild noch einmal.) */
export const RUNS = 3;
const pictured = s => !!s.game.picture && asPicture(s.player);
function paint(s, marks) {
  hold(s.player, 12);
  if (marks === s.painted && s.me.now - s.paintedAt < KEEP) return;
  Object.assign(s, { painted: marks, paintedAt: s.me.now, sent: s.sent + 1 });
  s.player.onScreenDisplay.setActionBar(PICTURE + marks);
}
/** Räumt das Bild weg. */
export function wipe(player) {
  player.onScreenDisplay.setActionBar(`${PICTURE}_`);
  mark(player, "kaw:spielN", "");
  mark(player, "kaw:spielZ", "");
}
/**
 * Zeigt ein Ergebnis, wie in Java bis zum nächsten Klick, höchstens `stay` Ticks lang (`wait`: So lange gilt ein Klick noch dem Spiel davor). Gibt "click" oder "over" zurück; undefined:
 * Er ging, oder er sieht die Spiele als Zeile Text.
 */
export const show = async (player, marks, { stay = 80, wait = 9, name, line, at, block } = {}) => (!asPicture(player) ? undefined : play(player, {
  icon: "", title: "", how: [], now: true, quiet: true, shown: true, name, line,
  step: (input, me) => (input.tap && me.t > wait + input.lag ? "click" : me.t >= stay ? "over" : undefined),
  picture: me => marks + (me.keys ?? ""), draw: () => [],
}, { at, block }));
/** Eine Marke fürs Bild: ein Buchstabe, eine Zahl, ein Strich („w08_“). */
export const tag = (letter, n, width = 1) => `${letter}${String(Math.round(n)).padStart(width, "0")}_`;
/** Ein Ort als Zehner und Einer („a14_A3_“ für 143): So muss das Gerät nur in zwei kurzen Listen nachsehen. */
export const digits = (letter, n) => {
  const whole = Math.max(0, Math.round(n));
  return `${letter}${Math.floor(whole / 10)}_${letter.toUpperCase()}${whole % 10}_`;
};
/** So lange (Millisekunden) gleitet, was der Server steuert, auf das nächste Ziel zu (dieselbe Dauer in tools/kaw/spiele.py, `slide`). */
const GLIDE = 350;
/**
 * Ein Wert, der auf dem Gerät gleitet: `glide()(me, ziel, jetzt)` gibt [von, nach] zurück. Er fährt dort los, wo das Bild gerade steht (das weiß der Server: Er hat
 * es ja selbst losgeschickt), nicht dort, wo er sein müsste – so ruckt nichts, und was die Vorhersage falsch hatte, gleicht die nächste Fahrt aus. Ganze Zahlen.
 */
export function glide() {
  let from, to = 0, at = 0;
  return (me, goal, here) => {
    from = Math.round(from === undefined ? here : from + (to - from) * Math.min(1, (me.now - at) / GLIDE));
    to = Math.round(goal);
    at = me.now;
    return [from, to];
  };
}
/** Ein Bild auf den Blättern zu sechzehn („y3_Y12_“), oder eines von Minecraft (`other`: ab y100_). */
export const sheet = (n, other = false) => (n < 0 ? "" : other ? `y${100 + n}_Y0_` : `y${Math.floor(n / 16)}_Y${n % 16}_`);

const print = (s, rows) => {
  const parts = [];
  rows.forEach((row, i) => parts.push(...(i ? ["\n"] : []), ...[row].flat()));
  hold(s.player, 12);                                                  // solange gespielt wird, schreibt hier sonst niemand
  s.sent++;
  s.player.onScreenDisplay.setActionBar(join(...parts));
};

function gone(s) {
  const { player } = s;
  if (!player.isValid || !alive(player) || player.dimension.id !== s.dimension.id) return true;
  if (dist(player.location, { x: s.at.x + 0.5, y: s.at.y + 0.5, z: s.at.z + 0.5 }) > s.reach + 0.5) return "away";
  if (s.block && s.me.t % 10 === 0 && s.dimension.getBlock(s.at)?.typeId !== s.block) return "away";
  return false;
}

/** Er hat die Sprungtaste noch nicht gedrückt – oder sie kommt nicht an, weil Springen gesperrt ist: Solange das niemand weiß, darf er es zur Probe. */
function tryKey(s) {
  if (jumped(s.player) || !s.locks.includes(InputPermissionCategory.Jump) || keyOf(s.player) === 1) return;
  s.player.inputPermissions.setPermissionCategory(InputPermissionCategory.Jump, true);
  s.unlocked = true;
}

/** Die Titelkarte: Es geht von selbst los (wie in Java), wer sie kennt, drückt sie weg. Ohne Titelkarte – die Textzeilen – beginnt es mit dem ersten Druck. */
function waits(s, input, picture) {
  const { game, me } = s, own = picture ? s.intro : undefined, pushes = input.tap || game.stick && Math.hypot(input.x, input.y) > 0.5;
  s.wait++;
  if (s.wait > 6 && pushes || s.wait >= own) {
    s.running = true;
    meet(s.player, game.kind);
    me.sound("note.pling", 1.4, 0.6);
    return;
  }
  if (own === undefined && s.wait === PATIENCE) tryKey(s);
  if (own === undefined && s.wait > READY) return void (s.quit = "idle");
  if (picture) paint(s, game.picture(me));
  else if (s.wait % 10 === 1) {
    print(s, [[game.icon, " §l§6", game.title, "§r"], ...game.how.map(line => ["§f", line]),
      [G.jump, " §a", t("kaw.play.go"), "§r    ", G.sneak, " §7", t("kaw.play.stop")]]);
  }
}

function tick(s) {
  const lost = gone(s);
  if (lost || s.quit) {
    s.finish(undefined);
    if (s.player.isValid && !s.game.quiet) actionbar(s.player, "§7", t(lost === "away" ? "kaw.play.away" : "kaw.play.stopped"));
    return;
  }
  const { game, me } = s, picture = pictured(s);
  s.before = me.now;
  me.now = Date.now();
  me.keys ??= tag("k", { Touch: 1, Gamepad: 2 }[s.player.inputInfo.lastInputModeUsed] ?? 0) + (tall(s.player) ? tag("L", 1) : "");
  // der Weg zum Gerät ist etwa die Hälfte des Verzugs: So viele Ticks zeigt ihm das Bild voraus, was von seiner Hand abhängt
  const lag = lagOf(s.player);
  me.early = picture ? clamp(Math.round(lag / 2), 0, 3) : 0;
  me.slack = slack(lag);
  const input = Object.assign(read(s.player), { lag, since: clamp(me.now - s.before, 0, 400), shift: clamp(Math.round(lag) - me.early, 0, 8) });
  if (s.done) {
    // wie gut es war, steht noch einen Augenblick über dem fertigen Spiel
    if (--s.done.left > 0) return void (picture && paint(s, s.done.marks));
    return s.finish(s.done.result);
  }
  if (!s.running) return waits(s, input, picture);
  me.t++;
  // (was jetzt erst ankommt, drückte er noch, ehe er sehen konnte, dass es losging: Das ist kein Schlag)
  if (!game.now && me.t < 4 + input.lag) input.tap = false;
  if ((game.now || s.intro !== undefined) && me.t === SOON && lastClick(s.player) < 0) tryKey(s);      // (wer mit der Maus klickt, dem fehlt sie nicht)
  const result = game.step(input, me);
  if (me.said && me.t > me.said.until) me.said = undefined;
  if (picture) paint(s, game.picture(me));
  else if (me.t % 2 === 0 || input.tap || result !== undefined) print(s, game.draw(me));
  if (game.scene && me.t % 4 === 0) game.scene(me);
  if (result === undefined) return undefined;
  const { after } = game;
  after?.sound?.(me, result);
  if (!after || !picture) return s.finish(result);
  s.done = { result, left: after.ticks, marks: `${s.painted}J1_` };
  mark(s.player, "kaw:spielZ", sized(s.player, after.line(result)), { first: true });
  return undefined;
}

let loop;
function startLoop() {
  loop ??= system.runInterval(() => {
    for (const s of [...sessions.values()]) {
      try {
        tick(s);
      } catch (error) {
        report(`Minispiel ${JSON.stringify(s.game.title)}`, error);
        s.finish(undefined);
      }
    }
  }, 1);
}
function stopLoop() {
  if (loop !== undefined) system.clearRun(loop);
  loop = undefined;
}
world.beforeEvents.playerLeave.subscribe(guard("Minispiel: gegangen", ({ player }) => {
  ended.delete(player.id);
  const s = sessions.get(player.id);
  if (s) soon(() => s.finish(undefined));
}));
