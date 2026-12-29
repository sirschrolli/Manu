// Der Weg zum Gerät und zurück. Was der Server zeigt, sieht der Spieler ein paar Ticks später, und was er daraufhin tut, kommt noch einmal so viel später an:
// über einen Realm zusammen vier bis zehn, im eigenen Spiel einer. Wo es auf den Augenblick ankommt, zählt deshalb, was er SAH – für jeden nach seinem eigenen
// Weg: Wer allein spielt, hat es damit genauso schwer wie in Java, und über einen Realm hat es niemand schwerer.
//
//   lagOf(player)          sein Weg in Ticks, so genau wir ihn kennen; dazu gehört der eine, bis sein Bild steht
//   late(entity)           so viele ganze Ticks soll ein Treffer auf ihn warten (im eigenen Spiel und bei allem, was kein Spieler ist: 0)
//   waiting(n, deal)       führt `deal` aus: Was dabei trifft, hat schon n Ticks gewartet
//   ahead(entity)          so viele Ticks ist er auf seinem Bild noch weiter, als der Server weiß, wenn ihn dieser Treffer ereilt (late, ohne das schon Gewartete)
//   learnLag(player, n, twice)   ein Schlag im Minispiel kam n Ticks nach dem schon ausgeglichenen Ziel
//   astrayBy(place, goal, lag)   so viele Ticks kam ein Schlag auf einen Zeiger, der hin und her läuft, nach dem schon ausgeglichenen Ziel – auch wenn der Zeiger seitdem umgekehrt ist
//   measured(player, ms)   so lange war eine Nachricht an sein Gerät und die Antwort unterwegs (core/menu.js misst das nebenbei)
//
// Nach dem Weg fragen kann man das Spiel nicht. Am genauesten verraten ihn die eigenen Schläge am Amboss und in der Küche; bis dahin gilt, was gemessen ist, und
// solange wir gar nichts wissen, FIRST. (Was für alle zugleich geschieht – die Wellen der Bosse –, rechnet mit einer festen Zahl: DELAY in boss/core/fx.js.)
import { world } from "@minecraft/server";
import { clamp } from "./vec.js";

const FIRST = 4, LEAST = 0.5, MOST = 10, SHOWN = 1;
/** Länger wartet kein Treffer: Für alle anderen stünde das Monster sonst reglos da. */
const PATIENT = 8;
/** Gelernt liegt der Weg gern ein paar Zehntel zu hoch (tests/verzug.js: 1,6 im eigenen Spiel statt 1) – im Zweifel wartet ein Treffer lieber den Tick weniger. */
const SPARE = 0.3;
/** Am Spieler gemerkt – der Weg zu dieser Welt ist morgen noch derselbe: aus Schlägen gelernt, sonst gemessen. */
const LEARNED = "kaw:lag", TOLD = "kaw:weg";
/** Kennung -> { lag, learned: aus Schlägen?, guess: noch der wievielte Schlag ins Blaue?, times: die letzten Messungen (Ticks), saved, astray: der letzte Schlag lag so weit daneben, dass er nicht zählte } */
const known = new Map(), GONE = { lag: FIRST, learned: false, guess: 0, times: [], saved: 0 };

const isPlayer = entity => entity?.typeId === "minecraft:player";
function own(player) {
  let found = known.get(player.id);
  if (!found) {
    if (!player.isValid) return GONE;                              // (eben gegangen: Über ihn lässt sich nichts mehr nachlesen)
    const learned = Number(player.getDynamicProperty(LEARNED)) || 0, saved = learned || Number(player.getDynamicProperty(TOLD)) || 0;
    known.set(player.id, (found = { lag: clamp(saved || FIRST, LEAST, MOST), learned: learned > 0, guess: saved ? GUESSES.length : 0, times: [], saved }));
  }
  return found;
}

export const lagOf = player => own(player).lag;
export const late = entity => (isPlayer(entity) ? clamp(Math.round(lagOf(entity) - SHOWN - SPARE), 0, PATIENT) : 0);

/** So lange hat der Treffer, der gerade ausgeteilt wird, schon auf sein Ziel gewartet. */
let waited = 0;
export function waiting(ticks, deal) {
  const before = waited;
  waited = ticks;
  try {
    return deal();
  } finally {
    waited = before;
  }
}
export const ahead = entity => Math.max(0, late(entity) - waited);

/** Ein Schlag, der so weit daneben liegt, sagt nichts über den Weg. */
const ASTRAY = 9;
/** So viel zählt jeder Schlag – und so viel die ersten, solange noch gar nichts bekannt ist: Nach zweien ist er da, ob einer im eigenen Spiel steht oder weit weg. */
const PART = 0.25, GUESSES = [0.6, 0.4, 0.3];
/** Zweimal hintereinander gleich weit daneben ist an einem Zeiger, der immer wieder vorbeikommt (`twice`), kein Versehen: So weit ist er wirklich weg, und unsere Schätzung liegt weit darunter
 *  (sonst träfe er nie wieder etwas). An der Pfanne dagegen passt er vielleicht nur nicht auf. */
const AGAIN = 2.5;
export function learnLag(player, error, twice = false) {
  if (error === undefined) return;
  const it = own(player), { astray } = it, far = Math.abs(error) >= ASTRAY;
  it.astray = far && twice ? error : undefined;
  if (far && !(twice && Math.abs(error - astray) < AGAIN)) return;
  Object.assign(it, { lag: clamp(it.lag + error * (GUESSES[it.guess] ?? PART), LEAST, MOST), learned: true, guess: it.guess + 1 });
}

/**
 * Vor wie vielen Ticks war ein Zeiger, der hin und her läuft, an seinem Ziel – und wie viele davon hat der Weg `lag` nicht erklärt? `place(t)` sagt, wo er vor t Ticks war (t < 0: wo er gleich
 * sein wird). Von mehreren Durchgängen zählt der, der `lag` am nächsten liegt; ohne Durchgang kommt nichts zurück. Wer nur sähe, wie weit und in welche Richtung er am Ziel vorbei ist, hielte
 * einen weiten Weg für einen kurzen, sobald der Zeiger inzwischen umgekehrt ist: So geriet mancher mit zehn Ticks Weg an eine Schätzung von einem halben und traf am Amboss nichts mehr.
 */
export function astrayBy(place, goal, lag) {
  let found, last = place(-6) - goal;
  for (let t = -5.75; t <= MOST + 2.5; t += 0.25) {
    const off = place(t) - goal;
    if (off * last <= 0 && off !== last) {
      const when = t - 0.25 * Math.abs(off) / Math.abs(off - last);
      if (found === undefined || Math.abs(when - lag) < Math.abs(found - lag)) found = when;
    }
    last = off;
  }
  return found === undefined ? undefined : found - lag;
}

/** Antworten liest der Server nur zu Beginn eines Ticks: Im Mittel ist der Weg gut einen halben kürzer als gemessen (im eigenen Spiel fast nichts, gemessen einer). */
const WAITED = 0.6;
/** Eine Antwort, die noch im selben Augenblick da ist, kam nicht vom Gerät (Millisekunden). */
const ITSELF = 20;
/** Ein Gerät, das gerade lädt, antwortet später; schneller als der Weg geht es nie. Darum zählt die kürzeste der letzten fünf Messungen. */
export function measured(player, ms) {
  if (ms < ITSELF) return;
  const it = own(player);
  it.times = [...it.times, ms / 50].slice(-5);
  if (it.learned) return;
  Object.assign(it, { lag: clamp(Math.min(...it.times) - WAITED + SHOWN, LEAST, MOST), guess: GUESSES.length });
  keepLag(player);
}

/** Merkt sich den Weg am Spieler, wenn er sich geändert hat. */
export function keepLag(player) {
  const it = own(player), lag = Math.round(it.lag * 10) / 10;
  if (Math.abs(lag - it.saved) <= 0.25) return;
  it.saved = lag;
  player.setDynamicProperty(it.learned ? LEARNED : TOLD, lag);
}

/** Nur für Proben: Dieser Spieler sei `lag` Ticks weit weg (ohne Angabe: wieder unbekannt). */
export const pretendLag = (player, lag) => void (lag === undefined ? known.delete(player.id) : known.set(player.id, { lag, learned: true, guess: GUESSES.length, times: [], saved: lag }));

world.afterEvents.playerLeave.subscribe(({ playerId }) => known.delete(playerId));
