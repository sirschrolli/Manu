// Was von Versteinerung und Kälte an einem Spieler bleiben darf (Nachprüfung vom 27.12.2026). Schließt sich die Welt, während er Stein ist, weiß sein Spielstand davon nichts: Dass er geht, meldet
// dann niemand (gemessen: tests/lang/weltende.js). Die gesperrten Tasten aber merkt sich das Spiel – er kam nie mehr vom Fleck. Und wer stirbt, kommt ohne Stein und ohne Kälte wieder.
import { level } from "../core/effects.js";
import { chill, coldness } from "../mobs/frost.js";
import { gaze, petrify, stoneOf } from "../mobs/stone.js";
import { probe } from "./lib/probe.js";
import { away, locked } from "./lib/wieder.js";

const KEY = "kaw:effects";

probe("Versteinert: die Welt ging zu", async ({ ok, equal, player, wait }) => {
  const { me } = await player();
  await wait(20);
  petrify(me);
  await wait(2);
  const saved = me.getDynamicProperty(KEY);                       // so stünde es im Spielstand, ginge die Welt jetzt zu
  ok(level(me, "petrified") && locked(me).length, `er rührt sich nicht (gesperrt: ${locked(me)})`);
  const back = await away(me, was => void (was.props = [...was.props.filter(([key]) => key !== KEY), [KEY, saved]]));
  await wait(80);
  equal([level(back, "petrified"), locked(back)], [0, []], `im Spielstand stand ${saved}; wieder da, noch gesperrt`);
  // Riss nur seine Verbindung ab, steht es im Spielstand: Er ist den Rest der Zeit noch Stein und danach frei
  petrify(back);
  await wait(2);
  const again = await away(back);
  await wait(5);
  const still = level(again, "petrified");
  await wait(60);
  equal([still, level(again, "petrified"), locked(again)], [1, 0, []], "nach einem Abriss noch Stein, dann frei");
}, { seconds: 40 });

probe("Stein und Kälte: nach dem Tod", async ({ ok, equal, player, wait }) => {
  const { me, act } = await player();
  gaze(me, 90);
  chill(me, 230, 100);
  await wait(11);
  ok(stoneOf(me) > 60 && coldness(me) > 1 && level(me, "petrifying") === 3, `halb Stein (${stoneOf(me)}) und durchgefroren (${coldness(me)})`);
  me.kill();
  await wait(5);
  await act("respawn");
  await wait(10);
  equal([stoneOf(me), level(me, "petrifying"), coldness(me), me.getEffect("slowness")?.amplifier ?? -1], [0, 0, 0, -1], "wieder auferstanden: Stein, Schwere, Kälte, langsam");
}, { seconds: 30 });
