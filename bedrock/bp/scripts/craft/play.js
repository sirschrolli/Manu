// Minispiele in der Welt. Der Spieler steht an seiner Station (oder mit der Angel am Wasser), die Anzeige läuft über der Schnellleiste, und gespielt
// wird mit dem, was jedes Gerät hat: der Sprungtaste (tippen, halten), dem Stick oder WASD und dem Antippen der Welt. Ducken hört auf.
//
//   const points = await play(player, game, { at, block, reach, keep });      // undefined: aufgehört, weggegangen, gestorben. keep: Gleich kommt das nächste
//                                                                              // Bild (Spiel oder `finale`), bis dahin bleibt dieses stehen
//
//   game = { icon, title, how: [Zeilen], stick: true (beginnt auch mit dem Stick), now: true (beginnt sofort), soon: 18 (beginnt nach so vielen Ticks von selbst – er kennt es schon),
//            step(input, me), draw(me), picture(me), scene(me) }
//     input: { tap, held, released, x, y, lag, since }     x, y: Stick (rechts und vorn, −1 bis 1); lag: so viele Ticks hinkt das Bild des Spielers nach;
//       presses, sure     jeder Druck seit dem letzten Tick, als Nummer in einer dichten Reihe (0: ein einzelner); wirklich gehalten? (Ein Mausklick allein ist es nicht: Wann die Maus
//                         loslässt, meldet das Spiel nie – `held` gilt darum nach jedem Klick sieben Ticks lang)
//       over, since       `released` heißt: vor so vielen Millisekunden ließ er wirklich los; vor höchstens so vielen Millisekunden kam die Eingabe an
//     step gibt etwas zurück, sobald das Spiel aus ist; me.t zählt die Ticks, me.now sind Millisekunden, me.say(text, farbe) zeigt kurz ein Urteil,
//     me.sound(…) klingt, me.early: so viele Ticks zeigt das Bild voraus, me.wide: um so viel breiter seien die Felder (langer Weg zum Server)
//     name: wie das Stück heißt, davor der Buchstabe seines Platzes ([„K“, Text] Küche, [„A“, Text] Angel)
//     picture gibt die Marken fürs Bild zurück (rp/ui/kaw_handwerk, tools/kaw/spiele.py): Gesendet wird nur, was sich ändert – die Bewegung macht das Gerät.
//     Vor dem Start (me.t ist 0) zeigt es, wie es geht; me.keys ist die Marke, womit gespielt wird (k0_ Tastatur und Maus, k1_ Bildschirm, k2_ Knöpfe). draw gibt dasselbe als Zeilen Text zurück, jede eine Liste von Textstücken („einfache Anzeige“)
import { ButtonState, InputButton, InputPermissionCategory, system, world } from "@minecraft/server";
import { G } from "../data/craft_glyphs.js";
import { alive } from "../core/combat.js";
import { keepLag, lagOf, learnLag } from "../core/lag.js";
import { engage } from "../core/menu.js";
import { mark } from "../core/screen.js";
import { actionbar, hold, join, t } from "../core/text.js";
import { guard, report, soon } from "../core/time.js";
import { clamp, dist } from "../core/vec.js";
import { DEFAULTS, OPTIONS, set, setting } from "../hero/settings.js";

/** Die Minispiele: "picture" (als Bild) oder "line" (einfache Anzeige: Textzeilen über der Schnellleiste). */
DEFAULTS.games = "picture";
OPTIONS.push({
  field: player => ({ type: "toggle", label: t("handwerk.wahl.einfach"), value: setting(player, "games") === "line" }),
  set: (player, plain) => set(player, "games", plain ? "line" : "picture"),
});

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
export { lagOf, learnLag };
const NEAR = 2;                      // bis hierhin (Ticks) bleiben die Felder so schmal, wie sie sind
/** Je weiter der Weg, desto ungenauer kommt auch an, wann er drückte: Dafür werden die Felder breiter – zu sehen wie gewertet –, bis zu zwei Fünftel. */
const room = lag => 1 + clamp((lag - NEAR) * 0.2, 0, 0.4);
/** Zu welchem Augenblick (Millisekunden) passte das, was der Spieler sah, als er drückte? Genauer als ein Tick lässt es sich nicht sagen: drei Stellen darin, die mittlere
 *  in der Mitte. Gewertet wird die beste. */
export const moments = (input, me) => [0.15, 0.5, 0.85].map(f => me.now - input.lag * 50 - input.since * f);

/** Volltreffer in Folge klettern die Tonleiter hinauf (`run`: der wievielte), der erste danebene fängt sie von vorn an. */
const SCALE = [1, 9 / 8, 5 / 4, 4 / 3, 3 / 2];
export const chime = (me, run) => me.sound("note.bell", 1.2 * SCALE[clamp(run, 1, SCALE.length) - 1], 0.4);

// ------------------------------------------------------------------------------------------- Eingaben
const LOCKS = [InputPermissionCategory.LateralMovement, InputPermissionCategory.Jump];
const LOCKED = "kaw:locked";        // steht am Spieler, solange er festgehalten wird – falls die Welt mittendrin endet
// Kommt die Sprungtaste an, obwohl Springen gesperrt ist? 1: ja, gesehen. −1, −2: Sie kam erst, als es wieder erlaubt war (ab −2: gar nicht erst sperren). (Bis 1.0.11 zählte
// „kaw:jumpfree“ auch den, der bloß drei Sekunden lang die Anleitung las: Nach zweimal hüpfte er bei jedem Schlag am Amboss.)
const KEY = "kaw:jumpkey";
const keyOf = player => player.getDynamicProperty(KEY) ?? 0;
const READY = 20 * 20;              // so lange wartet ein Spiel auf den ersten Druck
const PATIENCE = 160, SOON = 40;    // nach so vielen Ticks ohne Druck wird das Springen zur Probe freigegeben (SOON: in einem Spiel, das gleich beginnt)

function lock(s) {
  const player = s.player;
  s.locks = LOCKS.filter(kind => player.inputPermissions.isPermissionCategoryEnabled(kind) && !(kind === InputPermissionCategory.Jump && keyOf(player) <= -2));
  if (!s.locks.length) return;
  player.setDynamicProperty(LOCKED, true);
  for (const kind of s.locks) player.inputPermissions.setPermissionCategory(kind, false);
}

function free(s) {
  if (!s.player.isValid) return;
  for (const kind of s.locks) s.player.inputPermissions.setPermissionCategory(kind, true);
  s.player.setDynamicProperty(LOCKED, undefined);
}

world.afterEvents.playerSpawn.subscribe(guard("Minispiel: Fesseln lösen", ({ player, initialSpawn }) => {
  if (!initialSpawn || !player.getDynamicProperty(LOCKED)) return;
  for (const kind of LOCKS) player.inputPermissions.setPermissionCategory(kind, true);
  player.setDynamicProperty(LOCKED, undefined);
}));

/** So dicht (Ticks) folgen Hiebe und Benutzungen aufeinander, solange jemand die Maustaste hält. Was dichter kommt, ist kein neuer Druck; und so lange gilt einer als gehalten. */
const CLOSE = 7;
/** So viele dicht aufeinander (höchstens DENSE Ticks) heißen: Er hält die Maustaste (oder klickt, so schnell er kann – beides will nach oben). Eine gehaltene meldet sich alle vier bis
 *  fünf Ticks; wer ruhig dreimal je Sekunde klickt, hält nicht: Ihm schoss die Fangzone sonst mitten in der Reihe davon. */
const ROW = 3, DENSE = 5;
const tapped = (player, first) => {
  const s = sessions.get(player?.id);
  if (!s) return false;
  const now = system.currentTick, gap = now - s.lastUse, again = gap <= CLOSE;
  if (gap <= 1) return true;                                           // (ein Klick kann zweierlei melden, Hieb und Benutzung – manchmal erst einen Tick später)
  if (!again) s.fresh = now - s.opened > 6;                            // wer die Taste vom Antippen der Station her noch hält, drückt damit nicht auf „los“
  if (s.fresh && (first ?? !again)) s.taps++;
  // Beim Antippen eines Blocks sagt das Spiel selbst (`first`), ob die Taste eben erst gedrückt wurde oder noch unten ist; sonst verrät es nur die dichte Reihe (schneller als alle
  // drei Ticks klickt niemand)
  s.run = first === false || (!first && gap <= 2) ? Math.max(ROW, s.run + 1) : gap > DENSE ? 0 : first ? Math.min(ROW - 1, s.run + 1) : s.run + 1;
  s.gap = gap;
  if (s.fresh && s.run < ROW) s.presses.push(s.run);
  s.lastUse = now;
  return true;
};
world.afterEvents.playerButtonInput.subscribe(guard("Minispiel: Tasten", ({ player, button, newButtonState }) => {
  const s = sessions.get(player.id);
  if (!s || newButtonState !== ButtonState.Pressed) return;
  if (button === InputButton.Jump) {
    s.taps++;
    s.presses.push(0);
    if (!s.jumped && s.locks.includes(InputPermissionCategory.Jump) && keyOf(player) !== 1) player.setDynamicProperty(KEY, s.unlocked ? keyOf(player) - 1 : 1);
    s.jumped = true;
  } else if (button === InputButton.Sneak) s.quit = "sneak";
}));
world.afterEvents.entityStartSneaking.subscribe(guard("Minispiel: Ducken", ({ entity }) => {
  const s = sessions.get(entity?.id);
  if (s) s.quit = "sneak";
}));
world.beforeEvents.playerInteractWithBlock.subscribe(guard("Minispiel: Antippen", event => {
  if (sessions.has(event.player.id)) {
    tapped(event.player, event.isFirstEvent);
    event.cancel = true;
  }
}));
for (const name of ["playerInteractWithEntity", "itemUse"]) {
  world.beforeEvents[name].subscribe(guard("Minispiel: Antippen", event => {
    const player = event.player ?? event.source;
    if (tapped(player)) event.cancel = true;
  }));
}
// Linksklick: in die Luft oder auf ein Wesen („Attack“), auf einen Block – den Amboss vor der Nase – heißt er „Mine“ und kommt immer wieder, solange die Taste unten ist
world.afterEvents.playerSwingStart.subscribe(guard("Minispiel: Schlagen", ({ player, swingSource }) => {
  if (swingSource === "Attack" || swingSource === "Mine") tapped(player);
}));
world.beforeEvents.playerBreakBlock.subscribe(guard("Minispiel: Abbauen", event => {
  if (sessions.has(event.player.id) || busy(event.dimension, event.block.location)) event.cancel = true;
}));

/** Nur für Proben: ein Mausklick, wie ihn das Spiel meldet (ein simulierter Spieler schlägt und benutzt höchstens zweimal je Sekunde). `first`: siehe `tapped` */
export const click = (player, first) => tapped(player, first);
/** Nur für Proben: Ein simulierter Spieler hat keine Tasten. `hands(me, { held: true, x: 0, y: 1, tap: true })` */
export function hands(player, { tap, ...more }) {
  const s = sessions.get(player.id);
  if (!s) return;
  if (tap) s.taps++, s.presses.push(0);
  Object.assign(s.fake, more);
}

function read(s) {
  const info = s.player.inputInfo;
  const jump = info.getButtonState(InputButton.Jump) === ButtonState.Pressed;
  const holding = s.fresh && system.currentTick - s.lastUse <= CLOSE;
  const held = jump || holding || !!s.fake.held;
  const stick = info.getMovementVector();
  const row = s.fresh && s.run >= ROW && system.currentTick - s.lastUse <= s.gap + 1, sure = jump || row || !!s.fake.held;
  const input = {
    // (hält er die Sprungtaste, ohne dass das Spiel den Druck gemeldet hat, zählt der Anfang trotzdem)
    presses: s.presses.length || !sure || s.sure || row ? s.presses : [0], sure,
    over: s.mouse && !held ? Math.max(0, system.currentTick - s.lastUse - Math.min(2, s.gap / 2)) * 50 : 0,
    tap: s.taps > 0 || (held && !s.held), held, released: s.held && !held, lag: lagOf(s.player), since: clamp(s.me.now - s.before, 0, 400),
    x: s.fake.x ?? -stick.x, y: s.fake.y ?? stick.y,
  };
  s.taps = 0;
  s.presses = [];
  s.held = held;
  s.sure = sure;
  s.mouse = holding && !jump;
  return input;
}

// ------------------------------------------------------------------------------------------- Ablauf
export function play(player, game, { at = player.location, block, reach = 6, keep = false } = {}) {
  sessions.get(player.id)?.finish(undefined);
  return new Promise(resolve => {
    const s = {
      player, game, at, reach, dimension: player.dimension, block: block?.typeId, opened: game.now ? -99 : system.currentTick, running: !!game.now, wait: 0,
      before: Date.now(), painted: undefined, paintedAt: 0, sent: 0, taps: 0, presses: [], run: 0, gap: 0, sure: true, lastUse: -99, fresh: false, held: true, fake: {}, locks: [], quit: undefined, unlocked: false,
      me: {
        player, t: 0, now: Date.now(), early: 0, wide: room(lagOf(player)), said: undefined,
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
    if (pictured(s)) caption(player, game.name);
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
/** Sieht dieser Spieler das Spiel als Bild? */
const pictured = s => !!s.game.picture && setting(s.player, "games") === "picture";
function paint(s, marks) {
  hold(s.player, 12);
  if (marks === s.painted && s.me.now - s.paintedAt < KEEP) return;
  Object.assign(s, { painted: marks, paintedAt: s.me.now, sent: s.sent + 1 });
  s.player.onScreenDisplay.setActionBar(PICTURE + marks);
}
/** Räumt das Bild weg. */
export function wipe(player) {
  player.onScreenDisplay.setActionBar(`${PICTURE}_`);
  caption(player);
}
/** Das Ergebnis bleibt noch einen Augenblick stehen, danach gehört die Zeile wieder allen. `name` wie oben. */
export function finale(player, marks, ticks = 40, name = undefined) {
  if (setting(player, "games") !== "picture") return false;
  if (name) caption(player, name);
  player.onScreenDisplay.setActionBar(PICTURE + marks);
  hold(player, ticks);
  system.runTimeout(guard("Minispiel: Ergebnis", () => {
    if (player.isValid && !playing(player)) wipe(player);
  }), ticks);
  return true;
}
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
/** Der Name des Stücks – einmal je Spiel, über denselben Weg wie die Heldenleiste. Der Buchstabe davor sagt, wo er steht: K Küche, A Angel. */
const caption = (player, name) => mark(player, "kaw:spielN", name ?? "");

const show = (s, rows) => {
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
  if (s.jumped || !s.locks.includes(InputPermissionCategory.Jump) || keyOf(s.player) === 1) return;
  s.player.inputPermissions.setPermissionCategory(InputPermissionCategory.Jump, true);
  s.unlocked = true;
}

function tick(s) {
  const lost = gone(s);
  if (lost || s.quit) {
    s.finish(undefined);
    if (s.player.isValid) actionbar(s.player, "§7", t(lost === "away" ? "kaw.play.away" : "kaw.play.stopped"));
    return;
  }
  const { game, me } = s, asPicture = pictured(s);
  s.before = me.now;
  me.now = Date.now();
  me.keys ??= tag("k", { Touch: 1, Gamepad: 2 }[s.player.inputInfo.lastInputModeUsed] ?? 0);
  const input = read(s);
  // der Weg zum Gerät ist etwa die Hälfte des Verzugs: So viele Ticks zeigt ihm das Bild voraus, was von seiner Hand abhängt
  me.early = asPicture ? clamp(Math.round(input.lag / 2), 0, 3) : 0;
  me.wide = room(input.lag);
  if (!s.running) {
    s.wait++;
    // (wer ungeduldig drauflosklickt, macht nie die Pause, an der man einen neuen Druck erkennt – nach einer Sekunde gilt darum jeder)
    if (s.wait > 6 && (input.tap || (game.stick && Math.hypot(input.x, input.y) > 0.5)) || s.wait > 20 && system.currentTick - s.lastUse <= 1 || s.wait >= game.soon) {
      s.running = s.fresh = s.held = true;                             // (`held`: Dieser Druck ist noch kein Schlag)
      me.sound("random.click", 1.2, 0.6);
      return;
    }
    if (s.wait === PATIENCE) tryKey(s);
    if (s.wait > READY) return void (s.quit = "idle");
    if (asPicture) paint(s, game.picture(me));
    else if (s.wait % 10 === 1) {
      show(s, [[game.icon, " §l§6", game.title, "§r"], ...game.how.map(line => ["§f", line]),
        [G.jump, " §a", t("kaw.play.go"), "§r    ", G.sneak, " §7", t("kaw.play.stop")]]);
    }
    return;
  }
  me.t++;
  // (was jetzt erst ankommt, drückte er noch, ehe er sehen konnte, dass es losging: Das ist kein Schlag)
  if (!game.now && me.t < 4 + input.lag) input.tap = false;
  if ((game.now || game.soon) && me.t === SOON && s.lastUse < 0) tryKey(s);      // (wer mit der Maus klickt, dem fehlt sie nicht)
  const result = game.step(input, me);
  if (me.said && me.t > me.said.until) me.said = undefined;
  if (asPicture) paint(s, game.picture(me));
  else if (me.t % 2 === 0 || input.tap || result !== undefined) show(s, game.draw(me));
  if (game.scene && me.t % 4 === 0) game.scene(me);
  if (result !== undefined) s.finish(result);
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
