// Zeit: wiederholen, verzögern, große Arbeit verteilen. Fehler halten nichts an, sondern landen mit Namen im Protokoll (jeder höchstens dreimal).
import { Block, system } from "@minecraft/server";

const seen = new Map();

/** Schreibt einen Fehler ins Protokoll. */
/** Kam der Fehler nur daher, dass die Gegend gerade entladen wurde (oder das Wesen mit ihr)? Dann gibt es dort nichts mehr zu tun. */
export const faded = error => /^(LocationInUnloadedChunk|LocationOutOfWorldBoundaries|UnloadedChunks|InvalidEntity)Error/.test(String(error));
export function report(name, error) {
  const key = `${name}|${error}`;
  const count = (seen.get(key) ?? 0) + 1;
  seen.set(key, count);
  if (count <= 3) console.error(`[KAW] Fehler in ${name}: ${error}\n${error?.stack ?? ""}`);
}

/**
 * Ein Ereignis an einem Block, dessen Gegend im selben Augenblick entladen wurde (jemand tippt ihn an und wird fortgetragen), oder von einem Spieler, der im selben
 * Augenblick die Welt verließ: Da gibt es nichts mehr zu tun.
 */
const gone = args => args.some(arg => {
  try {
    if (arg?.player?.isValid === false) return true;
    const block = arg instanceof Block ? arg : arg?.block ?? arg?.hitBlock ?? arg?.getBlockHit?.()?.block;      // (auch der Block, in den ein Geschoss schlug)
    return block instanceof Block && !block.typeId;        // (`isValid` bleibt wahr, wenn die Gegend noch geladen ist, aber nicht mehr tickt)
  } catch {
    return true;
  }
});

/** Nur für Proben: Wer hier etwas einträgt, erfährt, was gerade beginnt (tests/lib/spur.js), was fertig ist (tests/lib/messung.js) und was sonst ins Protokoll gehört
 *  (`note`, tests/lib/probe.js). Im fertigen Paket hört niemand zu: Dort schriebe eine Zeile manchem Spieler mitten ins Bild. */
export const trail = { say: undefined, done: undefined, note: undefined };

/** Dieselbe Funktion, nur dass ein Fehler darin gemeldet statt geworfen wird. */
export function guard(name, fn) {
  return (...args) => {
    try {
      trail.say?.(name);
      const result = fn(...args);
      trail.done?.(name);
      if (result instanceof Promise) result.catch(error => gone(args) || report(name, error));
      return result;
    } catch (error) {
      if (!gone(args)) report(name, error);
      return undefined;
    }
  };
}

// Fast alles meldet sich beim Laden an, also im selben Tick. Ohne Versatz wären in jedem zwanzigsten Tick über hundert Aufgaben zugleich dran (in jedem hundertsten
// noch mehr) und dazwischen fast keine: ein Berg je Sekunde. Darum beginnt jede ein paar Ticks später als die vorige ihres Takts.
const turns = new Map(), begun = new Map(), SPREAD = 40;
/** Alle `ticks` Ticks; gibt die Nummer zurück, mit der `stop` es beendet. */
export function every(ticks, fn, name = fn.name || "every") {
  const run = guard(name, fn), turn = turns.get(ticks) ?? 0;
  turns.set(ticks, turn + 1);
  // (der Goldene Schnitt verteilt gleichmäßig, wie viele es auch werden)
  const late = ticks > 1 ? Math.floor((turn * 0.618034 + ticks * 0.137) % 1 * Math.min(ticks, SPREAD)) : 0;
  if (!late) return system.runInterval(run, ticks);
  const id = system.runTimeout(() => void begun.set(id, system.runInterval(run, ticks)), late);
  return id;
}
export const later = (ticks, fn, name = fn.name || "later") => system.runTimeout(guard(name, fn), ticks);
export const soon = (fn, name = fn.name || "soon") => system.run(guard(name, fn));
export function stop(id) {
  system.clearRun(begun.get(id) ?? id);
  begun.delete(id);
}
export const now = () => system.currentTick;
export const wait = ticks => system.waitTicks(ticks);

// Ein Auftrag des Spiels (`system.runJob`) nimmt sich bis zu 25 Millisekunden je Tick (gemessen: tests/lang/zeitscheibe.js). Auf einem Realm, der sich seine
// Maschine teilt, ist das schon alles, was er hat. Darum teilen sich unsere Aufträge ein eigenes, kleines Maß: Es wächst, solange die Ticks pünktlich kommen, und
// schrumpft sofort, wenn einer zu spät ist. (Mit höchstens fünf warteten von dreißig Leuten, die zugleich losgehen, viele über drei Sekunden auf ihren Weg, mit zehn
// kaum einer – auf dem langsamsten Rechner sechs von 179 –, und kein Tick kam später: tests/lang/wege_morgens.js, auf einem halben Kern.) Wartet jemand im Dunkeln darauf (`hurry`), geht das vor und darf so viel wie das Bauen in Eile (world/pace.js).
const LEAST = 1.5, MOST = 10, HURRY = 22, jobs = [];
let budget = 5, clock, last = 0;
function toil() {
  const start = Date.now(), gap = start - last;
  last = start;
  // (nach einer Pause sagt der Abstand nichts)
  if (gap < 1000) budget = gap > 58 ? Math.max(LEAST, budget * 0.7) : Math.min(MOST, budget + 0.1);
  while (jobs.length) {
    const [own] = jobs.splice(Math.max(0, jobs.findIndex(one => one.hurry)), 1);
    let done = true;
    trail.say?.(own.name);
    try {
      ({ done } = own.generator.next());
    } catch (error) {
      report(own.name, error);
    }
    trail.done?.(own.name);
    if (!done) jobs.push(own);
    if (Date.now() - start >= (own.hurry ? HURRY : budget)) return;
  }
  system.clearRun(clock);
  clock = undefined;
}
/** Lässt einen Generator laufen, so viel je Tick, wie das Spiel verträgt; bis zum nächsten `yield` sollte er höchstens eine Millisekunde brauchen.
 *  `hurry`: Ein Spieler sieht so lange nichts. */
export function job(generator, name = "job", { hurry = false } = {}) {
  jobs.push({ generator, name, hurry });
  clock ??= system.runInterval(toil, 1);
}
