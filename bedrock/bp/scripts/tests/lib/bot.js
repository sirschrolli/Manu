// Spielt die Minispiele für die Proben: liest den Stand des Spiels statt des Bilds und drückt, was ein Mensch drücken würde.
import { hands, playing, session } from "../../craft/play.js";
import { lagOf } from "../../core/lag.js";

/**
 * Gibt zurück, wie viele Nachrichten je Sekunde das Spiel an den Schirm schickte. `lag`: So viele Ticks, nachdem der Zeiger am Ziel war, kommt sein Druck an (sein wirklicher
 * Weg zum Server); ohne Angabe genau so viele, wie das Spiel ihm zutraut.
 */
export async function bot(me, wait, { until = 1400, lag: real } = {}) {
  const run = session(me), start = Date.now(), before = run?.sent ?? 0, trail = [];
  for (let i = 0; i < until && playing(me); i++) {
    const s = session(me), game = s.game, state = game.state?.() ?? {}, lag = real ?? lagOf(me);
    if (!s.running) hands(me, { tap: s.wait > 8, held: false, x: 0, y: 0 });
    else if (game.target !== undefined) hands(me, { x: Math.sin(game.target), y: Math.cos(game.target) });
    else if (game.middle) hands(me, { held: state.level + state.speed * 0.3 < game.middle(s.me.t / 20) });
    else if (state.fish !== undefined) hands(me, { held: state.zone + state.speed * 0.2 + state.size / 2 < state.fish + state.drift * 0.15 });      // wie ein Mensch sieht er, wohin der Fisch schwimmt
    else if (state.done !== undefined) hands(me, { tap: !state.flying && state.done >= state.zone + (lag - 0.8) * state.speed * 0.05 });
    else if (state.place !== undefined) {
      // Er drückt, wenn der Zeiger auf SEINEM Bild am Ziel ist: vor so vielen Ticks war er wirklich dort. (Inzwischen kann er am Rand gewendet haben: Wer nur auf den Abstand sähe,
      // fände bei zehn Ticks Weg nie den Augenblick für ein Ziel in der Mitte.)
      if (state.rest) trail.length = 0;
      else trail.push(state.place);
      const i = trail.length - 1 - lag, a = trail[Math.floor(i)], b = trail[Math.ceil(i)], seen = a + (b - a) * (i - Math.floor(i));
      hands(me, { tap: state.zone !== undefined && Math.abs(seen - state.zone) <= 0.55 * state.pace });
    }
    else if (state.knife !== undefined) {
      if (state.seasoning) hands(me, { held: !state.over && state.salt < state.goal + (lag - 1) * state.fill });
      else hands(me, { held: false, tap: state.mark !== undefined && Math.abs((state.knife - state.mark) * state.way / state.pace - lag) <= 0.6 });
    }
    await wait(1);
  }
  return run && (run.sent - before) / Math.max(0.05, (Date.now() - start) / 1000);
}
