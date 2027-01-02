// Was seine Hände während eines Minispiels tun, so genau das Spiel es sagt (play.js fragt einmal je Tick). In Java hört das Fenster auf die Maus; hier hört niemand auf
// sie, also setzen wir aus dem zusammen, was gemeldet wird:
//
//   Springen       Drücken und Loslassen auf den Tick genau.
//   linke Taste    Am Block vor ihm ebenso: Er fängt an abzubauen, er hört auf (der Block hält still, play.js). In die Luft meldet sich nur jeder Hieb, nie das Loslassen.
//                  Solange er abbaut, schwingt sein Arm, und jeder Schwung meldet sich: Bleiben sie aus, hat er losgelassen, auch wenn das niemand gesagt hat.
//   rechte Taste   Mit einem Gegenstand, den man halten kann (`use_modifiers` – unsere Angeln, Stäbe, Lanzen), auch auf den Tick genau. Sonst meldet sie sich, solange sie unten
//                  ist, alle vier bis fünf Ticks noch einmal: Dass er hält, wissen wir beim zweiten Mal, dass er losließ, wenn die nächste Meldung ausbleibt. Dann heißt es
//                  „seit fünf Ticks“ – und wer nachrechnen kann, rechnet nach (rewind.js).
//   Maus           Nur, wie weit er sich gedreht hat.
//
//   attend(player) … read(player) … dismiss(player)
//     read gibt { tap, presses: [vor so vielen Ticks], held, changes: [{ ago, held }], x, y, turn: { x, y } } zurück. `tap`: ein sicher neuer Druck; `presses`: jeder Druck;
//     `changes`: wann das Halten begann oder aufhörte, das älteste zuerst; `x`, `y`: Stick (rechts und vorn, −1 bis 1); `turn`: Drehung in Grad (rechts und hinunter)
import { ButtonState, InputButton, system, world } from "@minecraft/server";
import { guard } from "../core/time.js";

/** So dicht (Ticks) meldet sich eine gehaltene Taste. Was etwas später kommt (bis CLOSE), kann über einen Realm noch dieselbe sein: Dann ist es kein sicherer neuer Druck. */
const DENSE = 5, CLOSE = 7;
/** Meldungen aus so vielen Ticks nach dem Anfang gehören noch zu dem Druck, mit dem er begann. */
const STALE = 6;
/** Bricht der Block unter der gehaltenen Taste (er kommt sofort wieder), fängt das Gerät von vorn an. Kommt so lange nichts, hatte er losgelassen. */
const AGAIN = 12;
/** So viel länger als sonst (Ticks) darf ein Schwung beim Abbauen ausbleiben, ehe die Taste als losgelassen gilt: Über einen Realm kommen sie ungleichmäßig an. */
const SPARE = 3;
/** Spieler -> was seine Hände tun */
const hands = new Map();

export function attend(player) {
  hands.set(player.id, { opened: system.currentTick, down: new Set(), changes: [], presses: [], last: -99, row: undefined, stale: false, exact: false, broke: 0, arm: undefined, jumpAt: -99, odd: 0, look: undefined, fake: {} });
}
export const dismiss = player => void hands.delete(player.id);
/** Wann er zuletzt die Maustaste drückte, und ob die Sprungtaste sich je gemeldet hat. */
export const lastClick = player => hands.get(player.id)?.last ?? -99;
export const jumped = player => (hands.get(player.id)?.jumpAt ?? -99) > 0;

function set(h, source, on, at = system.currentTick) {
  if (h.down.has(source) === on) return;
  const before = h.down.size > 0;
  if (on) h.down.add(source);
  else h.down.delete(source);
  if (before !== h.down.size > 0) h.changes.push({ at, held: !before });
}
const press = (h, sure = true) => void h.presses.push({ at: system.currentTick, sure });

/** Eine Taste, die nur Meldungen schickt. `first`: Sagt das Spiel selbst, ob sie eben erst gedrückt wurde (true) oder noch unten ist (false)? */
function pulse(h, first) {
  const now = system.currentTick, gap = now - h.last;
  if (gap <= 1) return;                                                // (ein Klick kann zweierlei melden, Hieb und Benutzung – manchmal erst einen Tick später)
  h.last = now;
  if (first === undefined ? gap > DENSE : first) {
    h.stale = first === undefined && now - h.opened <= STALE;          // vom Antippen der Station her noch unten: Damit drückt er auf nichts
    if (h.row) set(h, "row", false, now - Math.min(gap, DENSE) + 1);
    h.row = { from: now, gap: 4 };
    if (!h.stale) press(h, first || gap > CLOSE);
  } else {
    h.row ??= { from: h.opened, gap: 4 };
    h.row.gap = gap;
    if (!h.stale) set(h, "row", true, h.row.from);
  }
}
/** Eine Taste, von der wir genau wissen, wann sie herunter- und wann sie hochgeht. (Den Druck hat womöglich eben schon der Hieb gemeldet.) */
function down(h, source) {
  if (h.down.has(source)) return;
  if (system.currentTick - h.last > 1) press(h);
  h.last = system.currentTick;
  h.row = undefined;
  set(h, "row", false);
  set(h, source, true);
}

/** Hört eines der Spiele auf diesen Klick? (Dann tut er sonst nichts.) `first` wie oben */
export function clicked(player, first) {
  const h = hands.get(player?.id);
  if (!h) return false;
  if (!h.down.has("use")) pulse(h, first);
  return true;
}
const of = (name, fn) => guard(`Minispiel: ${name}`, event => {
  const player = event.player ?? event.source, h = hands.get(player?.id);
  if (h) fn(h, event, player);
});
world.afterEvents.playerButtonInput.subscribe(of("Tasten", (h, { button, newButtonState }) => {
  if (button !== InputButton.Jump) return;
  h.jumpAt = system.currentTick;
  const on = newButtonState === ButtonState.Pressed;
  if (on && !h.down.has("jump")) press(h);
  set(h, "jump", on);
}));
world.afterEvents.playerStartBreakingBlock.subscribe(of("Abbauen", h => {
  Object.assign(h, { exact: true, broke: 0, arm: undefined });
  down(h, "left");
}));
world.afterEvents.playerCancelBreakingBlock.subscribe(of("Loslassen", h => {
  h.arm = undefined;
  set(h, "left", false);
}));
/** Ein Schwung beim Abbauen: wann der letzte kam, wie viele es waren, wie weit sie höchstens auseinander lagen. `lost`: Sie blieben aus, wir hielten ihn für losgelassen. */
function swing(h) {
  const now = system.currentTick, { arm } = h;
  if (h.down.has("left")) h.arm = { at: now, n: (arm?.n ?? 0) + 1, gap: arm ? Math.max(arm.gap, now - arm.at) : 0 };
  else if (arm?.lost) {
    if (now - arm.at > AGAIN) press(h);
    h.arm = { at: now, n: 1, gap: 0 };
    set(h, "left", true);
  }
}
/** Der Block wäre jetzt ab (er bleibt stehen). Im Kreativmodus ist er es sofort, und solange er drückt, alle paar Ticks wieder. */
export const broke = player => {
  const h = hands.get(player.id);
  if (!h) return;
  if (h.down.has("left")) h.broke = system.currentTick;
  else pulse(h);
};
// Linksklick: in die Luft oder auf ein Wesen („Attack“), auf einen Block – den Amboss vor der Nase – heißt er „Mine“ und kommt immer wieder, solange die Taste unten ist
world.afterEvents.playerSwingStart.subscribe(of("Schlagen", (h, { swingSource }) => {
  if (swingSource === "Mine" && h.exact) swing(h);
  else if (swingSource === "Attack" || swingSource === "Mine") pulse(h);
}));
world.afterEvents.itemStartUse.subscribe(of("Halten", h => down(h, "use")));
for (const name of ["itemReleaseUse", "itemStopUse", "itemCompleteUse"]) world.afterEvents[name].subscribe(of("Loslassen", h => set(h, "use", false)));

/** Nur für Proben: Ein simulierter Spieler hat keine Tasten und keine Maus. `{ tap: true, held: true, x: 0, y: 1, turn: { x: 3, y: 0 } }`; `turn` gilt nur einmal */
export function pretend(player, { tap, held, ...more }) {
  const h = hands.get(player.id);
  if (!h) return;
  if (tap) press(h);
  if (held !== undefined) {
    if (held && !h.down.has("fake") && !tap) press(h);
    set(h, "fake", held);
  }
  Object.assign(h.fake, more);
}

const wrap = a => ((((a + 180) % 360) + 360) % 360) - 180;
export function read(player) {
  const h = hands.get(player.id), now = system.currentTick, info = player.inputInfo;
  // Kam einmal keine Meldung (oder ging sie verloren), gilt nach zwei Ticks, was die Taste jetzt ist
  const jump = info.getButtonState(InputButton.Jump) === ButtonState.Pressed;
  h.odd = jump === h.down.has("jump") ? 0 : h.odd + 1;
  if (h.odd >= 2) {
    if (jump) press(h);
    set(h, "jump", jump);
    h.odd = 0;
  }
  if (h.down.has("row") && now - h.last > Math.max(4, h.row.gap) + 1) set(h, "row", false, h.last + Math.round(h.row.gap / 2));
  if (h.arm?.n > 2 && h.down.has("left") && now - h.arm.at > Math.max(5, 2 * h.arm.gap) + SPARE) {
    set(h, "left", false, h.arm.at + Math.ceil(h.arm.gap / 2));
    h.arm.lost = true;
  }
  if (h.broke && now - h.broke > AGAIN) {
    set(h, "left", false, h.broke + 2);
    h.broke = 0;
  }
  const stick = info.getMovementVector(), look = player.getRotation(), before = h.look ?? look;
  const input = {
    tap: h.presses.some(one => one.sure), presses: h.presses.map(one => now - one.at), held: h.down.size > 0, changes: h.changes.map(({ at, held }) => ({ ago: now - at, held })).sort((a, b) => b.ago - a.ago),
    x: h.fake.x ?? -stick.x, y: h.fake.y ?? stick.y, turn: h.fake.turn ?? { x: wrap(look.y - before.y), y: look.x - before.x },
  };
  h.look = look;
  h.fake.turn = undefined;
  h.presses = [];
  h.changes = [];
  return input;
}
