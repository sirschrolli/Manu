// Das Gerüst der Ereignisse. Ein Ereignis gilt für alle in der Oberwelt zugleich, wird jede Sekunde aus Uhr, Wetter und Samen berechnet, sagt sich
// auf dem Bus an und übersteht das Neuladen der Welt: Wer mitten in der Blutmondnacht das Spiel beendet, findet sie beim nächsten Mal wieder vor –
// ohne dass Titel und Horn noch einmal kommen.
//
//   defineEvent("blood_moon", {
//     due()                       -> Angaben (Objekt), solange es ansteht; sonst nichts
//     start(data, { resumed })       beginnt (resumed: die Welt wurde mittendrin neu geladen); was es zurückgibt, steht auch in der Meldung
//     second(data, seconds)          jede Sekunde
//     end(data)                      vorbei (ebenso)
//     join(player, data)             ein Spieler kommt dazu (Anmelden, Wiederbeleben, aus einer anderen Welt)
//     leave(player, data)            ein Spieler verlässt die Oberwelt
//   });
//   running("blood_moon")            -> Angaben des laufenden Ereignisses oder nichts
//   memory("eclipse", { … })         kleiner Speicher eines Ereignisses (danach `remember()`)
//   once("eclipse:warn", tag)        wahr genau beim ersten Mal an diesem Tag
//
// Auf dem Bus: emit("blood_moon", { phase: "start" | "end", resumed, …Angaben }). Steht `players` dabei, geht es nur diese Spieler an: Ihnen erzählt der
// Erzähler davon, und sie bekommen den Fortschritt. Nach dem Neuladen (`resumed`) ist die Liste leer, ebenso dort, wo das Ereignis beides selbst tut,
// weil erst sein Ende entscheidet (`narrate`).
import { system, world } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { alive } from "../core/combat.js";
import { everyoneIn } from "../core/everyone.js";
import { book } from "../core/store.js";
import { join, tell, title } from "../core/text.js";
import { every, guard } from "../core/time.js";

const events = new Map();
/** running: Name -> Angaben; memory: Name -> …; told: Schlüssel -> Tag */
const state = book("kaw:events", () => ({ running: {}, memory: {}, told: {} }));
export const remember = () => state.touch();

export function defineEvent(name, definition) {
  events.set(name, { name, seconds: 0, fresh: true, ...definition });
}

export const running = name => state.data.running[name];

export function memory(name, first = {}) {
  if (!state.data.memory[name]) {
    state.data.memory[name] = first;
    state.touch();
  }
  return state.data.memory[name];
}

export function once(key, day) {
  if (state.data.told[key] === day) return false;
  state.data.told[key] = day;
  state.touch();
  return true;
}
export const forget = key => void delete state.data.told[key];

function check(event) {
  const now = event.due();
  const old = state.data.running[event.name];
  if (now && !old) {
    state.data.running[event.name] = now;
    state.touch();
    event.seconds = 0;
    event.fresh = false;
    const more = event.start?.(now, { resumed: false });
    emit(event.name, { ...now, ...more, phase: "start", resumed: false });
  } else if (!now && old) {
    delete state.data.running[event.name];
    state.touch();
    const more = event.end?.(old);
    emit(event.name, { ...old, ...more, phase: "end" });
  } else if (now && event.fresh) {
    // schon vor dem Neuladen im Gang
    event.fresh = false;
    event.start?.(old, { resumed: true });
    emit(event.name, { ...old, phase: "start", resumed: true, players: [] });
  }
  const current = state.data.running[event.name];
  if (current) event.second?.(current, event.seconds++);
}

/** Nur für Proben: tut so, als wäre die Welt eben neu geladen worden. */
export const pretendReload = () => events.forEach(event => (event.fresh = true));
/** Sieht sofort nach (nach einem Befehl oder einem Zeitsprung in den Proben). */
export const checkNow = () => events.forEach(event => guard(`Ereignis ${event.name}`, check)(event));
every(20, checkNow, "Ereignisse");

// ------------------------------------------------------------------------------------------- Wer dabei ist
const here = new Set(), farewells = [];
/** `onLeave(player => …)`: Ein Spieler verlässt die Oberwelt. Was dort allein um ihn tobte (Sturm, Schneefall, Asche), geht nicht mit in Kampfwelt, Verlies oder Nether. */
export const onLeave = fn => void farewells.push(fn);
every(10, () => {
  const now = new Set();
  for (const player of overworldPlayers()) {
    now.add(player.id);
    if (here.has(player.id)) continue;
    here.add(player.id);
    for (const event of events.values()) {
      const data = running(event.name);
      if (data && !event.fresh) guard(`Ereignis ${event.name}`, () => event.join?.(player, data))();
    }
  }
  for (const id of here) {
    if (now.has(id)) continue;
    here.delete(id);
    const player = world.getEntity(id);
    if (!player?.isValid) continue;
    for (const event of events.values()) guard(`Ereignis ${event.name}`, () => event.leave?.(player, running(event.name)))();
    for (const fn of farewells) guard("Ereignisse: Abschied", fn)(player);
  }
}, "Ereignisse: Spieler");

let asked = -1, above = [];
/** Alle Spieler der Oberwelt; gefragt wird nur einmal je Tick (die Liste gehört allen, nicht verändern). */
export function overworldPlayers() {
  const now = system.currentTick;
  if (now !== asked) {
    asked = now;
    above = everyoneIn("minecraft:overworld");
  }
  return above;
}
/** Spieler, die mitspielen (nicht im Kreativ- oder Zuschauermodus) und leben. */
export const fighters = () => overworldPlayers().filter(fighter);
export const fighter = player => {
  const mode = player.getGameMode();
  return (mode === "Survival" || mode === "Adventure") && alive(player);
};

// ------------------------------------------------------------------------------------------- Ansagen
export const tellAll = (...parts) => overworldPlayers().forEach(player => tell(player, ...parts));
const text = parts => join(...[parts].flat());
export const titleFor = (player, main, sub, times) => title(player, text(main), sub === undefined ? undefined : text(sub), times);
export const titleAll = (main, sub, times) => overworldPlayers().forEach(player => titleFor(player, main, sub, times));
/** Der Erzähler sagt diesen Spielern etwas dazu (Sätze: story/moments.js); `again`: jedes Mal, nicht nur beim ersten. */
export const narrate = (players, id, again = true) => players.forEach(player => emit("moment", { player, id, again }));
/** Ein Fortschritt (Kennung wie in Java); `step`: ein einzelner Teil davon. */
export const feat = (player, id, step) => emit("feat", { player, id, ...(step ? { step } : {}) });
