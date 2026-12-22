// Minispiele in der Welt. Der Spieler steht an seiner Station (oder mit der Angel am Wasser), die Anzeige läuft über der Schnellleiste, und gespielt
// wird mit dem, was jedes Gerät hat: der Sprungtaste (tippen, halten), dem Stick oder WASD und dem Antippen der Welt. Ducken hört auf.
//
//   const points = await play(player, game, { at, block, reach });      // undefined: aufgehört, weggegangen, gestorben
//
//   game = { icon, title, how: [Zeilen], stick: true (beginnt auch mit dem Stick), now: true (beginnt sofort), step(input, me), draw(me), scene(me) }
//     input: { tap, held, released, x, y, lag }     x, y: Stick (rechts und vorn, −1 bis 1); lag: so viele Ticks hinkt das Bild des Spielers nach
//     step gibt etwas zurück, sobald das Spiel aus ist; me.t zählt die Ticks, me.say(text, farbe) zeigt kurz ein Urteil, me.sound(…) klingt
//     draw gibt Zeilen zurück, jede eine Liste von Textstücken
import { ButtonState, InputButton, InputPermissionCategory, system, world } from "@minecraft/server";
import { G } from "../data/craft_glyphs.js";
import { alive } from "../core/combat.js";
import { engage } from "../core/menu.js";
import { actionbar, hold, join, t } from "../core/text.js";
import { guard, report, soon } from "../core/time.js";
import { clamp, dist } from "../core/vec.js";

/** Spieler -> laufendes Spiel */
const sessions = new Map();
export const playing = player => sessions.has(player.id);
/** Das laufende Spiel (für Proben und Anzeigen). */
export const session = player => sessions.get(player.id);
const same = (a, b) => a && b && a.x === b.x && a.y === b.y && a.z === b.z;
/** Spielt gerade jemand an diesem Block? */
export const busy = (dimension, at) => [...sessions.values()].some(s => s.block && s.dimension.id === dimension.id && same(s.at, at));

// ------------------------------------------------------------------------------------------- wie weit das Bild nachhinkt
/** Jeder Spieler sieht die Anzeige ein paar Ticks später und sein Tippen kommt später an. Wie viel, lernen wir aus seinen Schlägen. */
const lags = new Map();
const LAG = 2;
export const lagOf = player => lags.get(player.id) ?? LAG;
/** `error`: so viele Ticks nach dem (schon ausgeglichenen) Ziel kam der Schlag. */
export function learnLag(player, error) {
  if (Math.abs(error) < 6) lags.set(player.id, clamp(lagOf(player) + error * 0.15, 0.5, 7));
}

// ------------------------------------------------------------------------------------------- Eingaben
const LOCKS = [InputPermissionCategory.LateralMovement, InputPermissionCategory.Jump];
const LOCKED = "kaw:locked";        // steht am Spieler, solange er festgehalten wird – falls die Welt mittendrin endet
const FREE = "kaw:jumpfree";        // so oft kam die Sprungtaste erst an, als Springen wieder erlaubt war (ab 2: gar nicht erst sperren)
const READY = 20 * 20;              // so lange wartet ein Spiel auf den ersten Druck
const PATIENCE = 60;                // nach so vielen Ticks ohne Druck wird das Springen zur Probe freigegeben

function lock(s) {
  const player = s.player;
  s.locks = LOCKS.filter(kind => player.inputPermissions.isPermissionCategoryEnabled(kind) && !(kind === InputPermissionCategory.Jump && (player.getDynamicProperty(FREE) ?? 0) >= 2));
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

const tapped = (player, first = true) => {
  const s = sessions.get(player?.id);
  if (!s) return false;
  const now = system.currentTick;
  if (first && now - s.opened > 6) s.taps++;
  s.uses = now - s.lastUse <= 6 ? s.uses + 1 : 1;
  s.lastUse = now;
  return true;
};
world.afterEvents.playerButtonInput.subscribe(guard("Minispiel: Tasten", ({ player, button, newButtonState }) => {
  const s = sessions.get(player.id);
  if (!s || newButtonState !== ButtonState.Pressed) return;
  if (button === InputButton.Jump) {
    s.taps++;
    if (s.unlocked) player.setDynamicProperty(FREE, (player.getDynamicProperty(FREE) ?? 0) + 1);
    s.unlocked = false;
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
world.afterEvents.playerSwingStart.subscribe(guard("Minispiel: Schlagen", ({ player, swingSource }) => {
  if (swingSource === "Attack") tapped(player);
}));
world.beforeEvents.playerBreakBlock.subscribe(guard("Minispiel: Abbauen", event => {
  if (sessions.has(event.player.id) || busy(event.dimension, event.block.location)) event.cancel = true;
}));

/** Nur für Proben: Ein simulierter Spieler hat keine Tasten. `hands(me, { held: true, x: 0, y: 1, tap: true })` */
export function hands(player, { tap, ...more }) {
  const s = sessions.get(player.id);
  if (!s) return;
  if (tap) s.taps++;
  Object.assign(s.fake, more);
}

function read(s) {
  const info = s.player.inputInfo;
  const jump = info.getButtonState(InputButton.Jump) === ButtonState.Pressed;
  const holding = s.uses > 2 && system.currentTick - s.lastUse <= 6;
  const held = jump || holding || !!s.fake.held;
  const stick = info.getMovementVector();
  const input = {
    tap: s.taps > 0 || (held && !s.held), held, released: s.held && !held, lag: lagOf(s.player),
    x: s.fake.x ?? -stick.x, y: s.fake.y ?? stick.y,
  };
  s.taps = 0;
  s.held = held;
  return input;
}

// ------------------------------------------------------------------------------------------- Ablauf
export function play(player, game, { at = player.location, block, reach = 6 } = {}) {
  sessions.get(player.id)?.finish(undefined);
  return new Promise(resolve => {
    const s = {
      player, game, at, reach, dimension: player.dimension, block: block?.typeId, opened: system.currentTick, running: !!game.now, wait: 0,
      taps: 0, uses: 0, lastUse: -99, held: true, fake: {}, locks: [], quit: undefined, unlocked: false,
      me: {
        player, t: 0, said: undefined,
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
        free(s);
        engage(player, false);
        hold(player, 0);                                               // die Zeile gehört wieder allen
        if (!sessions.size) stopLoop();
        resolve(result);
      },
    };
    sessions.set(player.id, s);
    engage(player, true);
    lock(s);
    startLoop();
  });
}

/** Bricht ab (ohne Ergebnis). */
export const quit = player => sessions.get(player.id)?.finish(undefined);

const show = (s, rows) => {
  const parts = [];
  rows.forEach((row, i) => parts.push(...(i ? ["\n"] : []), ...[row].flat()));
  hold(s.player, 12);                                                  // solange gespielt wird, schreibt hier sonst niemand
  s.player.onScreenDisplay.setActionBar(join(...parts));
};

function gone(s) {
  const { player } = s;
  if (!player.isValid || !alive(player) || player.dimension.id !== s.dimension.id) return true;
  if (dist(player.location, { x: s.at.x + 0.5, y: s.at.y + 0.5, z: s.at.z + 0.5 }) > s.reach + 0.5) return "away";
  if (s.block && s.me.t % 10 === 0 && s.dimension.getBlock(s.at)?.typeId !== s.block) return "away";
  return false;
}

function tick(s) {
  const lost = gone(s);
  if (lost || s.quit) {
    s.finish(undefined);
    if (s.player.isValid) actionbar(s.player, "§7", t(lost === "away" ? "kaw.play.away" : "kaw.play.stopped"));
    return;
  }
  const { game, me } = s;
  const input = read(s);
  if (!s.running) {
    s.wait++;
    if (s.wait > 6 && (input.tap || (game.stick && Math.hypot(input.x, input.y) > 0.5))) {
      s.running = true;
      me.sound("random.click", 1.2, 0.6);
      return;
    }
    if (s.wait === PATIENCE && s.locks.includes(InputPermissionCategory.Jump)) {
      s.player.inputPermissions.setPermissionCategory(InputPermissionCategory.Jump, true);
      s.unlocked = true;
    }
    if (s.wait > READY) return void (s.quit = "idle");
    if (s.wait % 10 === 1) {
      show(s, [[game.icon, " §l§6", game.title, "§r"], ...game.how.map(line => ["§f", line]),
        [G.jump, " §a", t("kaw.play.go"), "§r    ", G.sneak, " §7", t("kaw.play.stop")]]);
    }
    return;
  }
  me.t++;
  const result = game.step(input, me);
  if (me.said && me.t > me.said.until) me.said = undefined;
  if (me.t % 2 === 0 || input.tap || result !== undefined) show(s, game.draw(me));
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
  const s = sessions.get(player.id);
  lags.delete(player.id);
  if (s) soon(() => s.finish(undefined));
}));
