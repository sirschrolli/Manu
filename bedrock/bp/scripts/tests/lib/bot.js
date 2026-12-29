// Spielt die Minispiele für die Proben: liest den Stand des Spiels statt des Bilds und drückt, was ein Mensch drücken würde.
import { hands, playing, quit, session } from "../../craft/play.js";
import { lagOf } from "../../core/lag.js";

/**
 * Gibt zurück, wie viele Nachrichten je Sekunde das Spiel an den Schirm schickte. `lag`: So viele Ticks, nachdem der Zeiger am Ziel war, kommt sein Druck an (sein wirklicher
 * Weg zum Server); ohne Angabe genau so viele, wie das Spiel ihm zutraut. Steht am Ende das Ergebnis da, klappt er es zu (`show`: lässt es stehen). `pass`: Er lässt den Zeiger so oft übers Ziel
 * laufen, bis er zuschlägt.
 */
export async function bot(me, wait, { until = 1400, lag: real, show = false, pass = 1 } = {}) {
  const run = session(me), start = Date.now(), before = run?.sent ?? 0, trail = [];
  let spent = 0, near = false, passes = 0;
  for (let i = 0; i < until && playing(me); i++) {
    const s = session(me), game = s.game, state = game.state?.() ?? {}, lag = real ?? lagOf(me);
    if (game.shown) {
      if (!show) quit(me);
      break;
    }
    if (s === run) spent = Date.now() - start;
    if (!s.running) hands(me, { tap: s.wait > 8, held: false, x: 0, y: 0 });
    else if (game.aim) {
      // mit der Maus dem Punkt nach
      const to = game.aim(s.me);
      hands(me, { turn: { x: to.x / to.gain, y: to.y / to.gain } });
    } else if (game.middle) hands(me, { held: state.level + state.speed * 0.3 < game.middle(s.me.t / 20) });
    else if (state.fish !== undefined) hands(me, { held: state.zone + state.speed * 0.3 + state.size / 2 < state.fish + state.drift * 0.15 });      // wie ein Mensch sieht er, wohin der Fisch schwimmt
    else if (state.done !== undefined) hands(me, { tap: !state.flying && state.done >= state.zone + (lag - 0.8) * state.speed * 0.05 });
    else if (state.place !== undefined || state.knife !== undefined && !state.seasoning) {
      // Er drückt, wenn der Zeiger (das Messer) auf SEINEM Bild am Ziel ist: vor so vielen Ticks war er wirklich dort. (Inzwischen kann er am Rand gewendet haben: Wer nur auf den Abstand sähe,
      // fände bei zehn Ticks Weg nie den Augenblick für ein Ziel in der Mitte.)
      const place = state.place ?? state.knife, goal = state.place === undefined ? state.mark : state.zone;
      if (state.rest) trail.length = passes = 0;
      else trail.push(place);
      const i = trail.length - 1 - lag, a = trail[Math.floor(i)], b = trail[Math.ceil(i)], seen = a + (b - a) * (i - Math.floor(i));
      const now = goal !== undefined && Math.abs(seen - goal) <= 0.55 * state.pace;
      if (now && !near) passes++;
      near = now;
      hands(me, { held: false, tap: now && passes >= pass });
    } else if (state.seasoning) hands(me, { held: !state.over && state.salt < state.goal + (lag - 1) * state.fill });
    await wait(1);
  }
  return run && (run.sent - before) / Math.max(0.05, spent / 1000);
}
