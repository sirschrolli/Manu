// Drachen: Arten, Wachstumsstufen (Zahlen aus DragonStage) und was sich jeder Drache merkt.
import { read, write } from "../../core/store.js";
import { report } from "../../core/time.js";

/** Farbe der Schrift und Teilchen je Art. */
export const TYPES = {
  fire: { color: "§6", spark: "kingdomsatwar:odem_fire" },
  ice: { color: "§b", spark: "kingdomsatwar:odem_ice" },
  lightning: { color: "§e", spark: "kingdomsatwar:odem_lightning" },
  nature: { color: "§a", spark: "kingdomsatwar:odem_nature" },
  earth: { color: "§6", spark: "kingdomsatwar:odem_earth" },
  water: { color: "§3", spark: "kingdomsatwar:odem_water" },
};
export const DRAGONS = Object.keys(TYPES).map(type => `kingdomsatwar:${type}_dragon`);
const KNOWN = new Set(DRAGONS);
export const isDragon = entity => KNOWN.has(entity?.typeId);
export const elementOf = entity => entity.typeId.slice(14, -7);

/** Größe, Leben, Biss, Schuppen (Rüstung), Ticks bis zur nächsten Stufe, Reichweite des Odems, Stimme; Zeile 0 gibt es nicht. */
export const STAGES = [
  undefined,
  { scale: 0.28, health: 16, attack: 2, armor: 0, growth: 24000, fly: false, ride: false, range: 0, pitch: 1.7 },
  { scale: 0.46, health: 36, attack: 4, armor: 2, growth: 36000, fly: false, ride: false, range: 0, pitch: 1.4 },
  { scale: 0.7, health: 70, attack: 7, armor: 5, growth: 48000, fly: true, ride: false, range: 6, pitch: 1.15 },
  { scale: 1.0, health: 140, attack: 12, armor: 9, growth: 96000, fly: true, ride: true, range: 10, pitch: 0.95 },
  { scale: 1.32, health: 230, attack: 18, armor: 13, growth: -1, fly: true, ride: true, range: 14, pitch: 0.8 },
];
export const FOLLOW = 0, SIT = 1, ROAM = 2;
/** Panzer: Nummer am Wesen (kingdomsatwar:armor), Schutz, Haltbarkeit, Werkstoff zum Ausbessern. */
export const ARMOR = {
  "kingdomsatwar:steel_dragon_armor": { look: 1, armor: 10, toughness: 1, durability: 640, repair: "kingdomsatwar:steel_ingot" },
  "kingdomsatwar:draconium_dragon_armor": { look: 2, armor: 18, toughness: 3, durability: 1280, repair: "kingdomsatwar:draconium", fireproof: true },
};

const states = new Map();
const KEY = "kaw:dragon";

/** Was ein Drache weiß. `saved` bleibt über das Neuladen erhalten (danach `keep(state)` rufen), der Rest gilt, solange er geladen ist. */
export function stateOf(dragon) {
  let state = states.get(dragon.id);
  if (!state) {
    const saved = read(dragon, KEY, undefined);
    state = {
      id: dragon.id, dragon, element: elementOf(dragon), fresh: !saved,
      saved: { stage: 1, growth: 0, mode: ROAM, ...saved },
      lage: undefined, flight: 0, ground: 0, breath: 0, cooldown: 0, roar: 200, stuck: 0,
    };
    states.set(dragon.id, state);
  }
  state.dragon = dragon;
  return state;
}
export const knownState = id => states.get(id);
export const allStates = () => states.values();
export const dropState = id => states.delete(id);
export function keep(state) {
  if (state.dragon.isValid) write(state.dragon, KEY, state.saved);
}

export const stageOf = state => STAGES[state.saved.stage] ?? STAGES[1];
/** So weit bleibt er von seinem Herrn weg (Mitte zu Mitte): Hals und Schwanz reichen weit über den Rumpf hinaus. */
export const keepDistance = state => 2 + (2.2 + 3.4) * stageOf(state).scale;
/** Wie weit er in einem Tick höchstens wendet (Grad), in der Luft. */
export const maxTurn = state => Math.max(6, Math.min(24, 9 / stageOf(state).scale));

const EVENTS = { flying: "kaw:be_flying", ridden: "kaw:be_ridden", ridden_air: "kaw:be_ridden_air", ridden_sinking: "kaw:be_ridden_sinking", sit: "kaw:be_sit", roam: "kaw:be_roam", shy: "kaw:be_shy", wild: "kaw:be_wild" };
/** Schaltet das Verhalten um: am Boden folgen, sitzen, streifen, sich scheuen (mind.js, `cower`) – oder eine der Lagen in der Luft und mit Reiter. */
export function setLage(state, lage) {
  if (state.lage === lage) return;
  const event = lage === "follow" ? (state.saved.stage <= 2 ? "kaw:be_follow_small" : "kaw:be_follow_big") : EVENTS[lage];
  if (!event) return report("Drache", `unbekannte Lage ${lage}`);
  state.lage = lage;
  state.flight = state.ground = 0;
  state.dragon.triggerEvent(event);
}
export const flies = state => state.lage === "flying" || state.lage === "ridden_air" || state.lage === "ridden_sinking";
export const ridden = state => state.lage?.startsWith("ridden") ?? false;
/** Zurück zu dem, was sein Herr ihm aufgetragen hat. */
export const toOrders = state => setLage(state, state.saved.owner === undefined ? "wild" : ["follow", "sit", "roam"][state.saved.mode]);
