// Wie die Java-Mod sucht, was es in einer Welt nur einmal gibt (NestLocator, SealCircleLocator, AtollLocator, KrakenMawLocator, CitadelLocator, ThroneLocator): Ring um Ring um den
// Ursprung, von innen nach außen, auf jedem abwechselnd links und rechts einer Grundrichtung. Der erste Platz, der ganz in der richtigen Landschaft liegt, gilt. Findet sich keiner, wird
// noch einmal weiter innen und außen gesucht. Die Grundrichtungen kommen aus Javas Zufallszahlen: Bei gleichem Startwert liegt alles in derselben Richtung wie dort.
//
//   for (const [kind, angle] of bearings()) …            // die Orte der Oberwelt in der Reihenfolge, in der Java sie sucht
//   for (const [x, z] of rounds(kind, angle, 0)) …       // die Stellen der Reihe nach; 1: im zweiten Durchgang
//   samples(kind, x, z)                                  // diese Stellen müssen alle in der richtigen Landschaft liegen (die äußersten zuerst: Dort scheitert es am ehesten)
import { RULES } from "./generated/rules.js";
import { JavaRandom, worldSeed } from "./random.js";

const TURN = 2 * Math.PI, MIDDLE = 8;
/** Abstand der Ringe und der Stellen darauf, wenigstens so viele Stellen je Ring; Radius des Platzes; so weit weg von jedem Nest; und von – bis im zweiten Durchgang */
const NEST = { ring: 64, pace: 96, least: 16, area: 48, apart: 640, inland: true, again: (low, high) => [Math.max(300, low / 2), high * 2 + 1000] };
const SEA = { ring: 48, pace: 80, least: 16, area: 46, apart: 400, again: (low, high) => [low / 2, high * 3] };
export const HOW = {
  nature_dragon_lair: NEST, water_dragon_lair: { ...NEST, inland: false }, earth_dragon_lair: NEST, ice_dragon_lair: NEST, lightning_dragon_lair: { ...NEST, area: 24 }, fire_dragon_lair: NEST,
  seal_circle: { ring: 32, pace: 48, least: 12, area: 32, apart: 400, inland: true, again: (low, high) => [low, high * 2] },
  sunken_atoll: SEA, kraken_maw: SEA,
  shadow_citadel: { ring: 32, pace: 48, least: 12, area: 44, again: (low, high) => [low, high * 2] },
};
export const NESTS = Object.keys(HOW).filter(kind => kind.endsWith("_dragon_lair"));
/** Womit Java den Startwert mischt, je Art */
const MARKS = { seal_circle: 0x51E9C1C1n, sunken_atoll: 0xA7011n, kraken_maw: 0x4B7A4E11n, shadow_citadel: 0xC17ADE11n, void_throne: 0x7A120E5En, world_eater_hoard: 0x7A120E5En };
const diceOf = kind => new JavaRandom(worldSeed() ^ MARKS[kind] ^ BigInt(RULES.alone[kind][2]));

/** Die Grundrichtung eines Orts, der seine eigene hat */
export const bearing = kind => diceOf(kind).double() * TURN;
/** Alles Einmalige der Oberwelt: [Art, Grundrichtung] – zuerst die nahen Nester, jedes in seinem Sechstel */
export function bearings() {
  const dice = new JavaRandom(worldSeed() ^ 0x5EA1D5A1n), spin = dice.double() * TURN;
  return [...NESTS.map((kind, i) => [kind, spin + (i * TURN) / NESTS.length + (dice.double() - 0.5) * 0.6]), ...["seal_circle", "sunken_atoll"].map(kind => [kind, bearing(kind)])];
}
/** Thron und Hort liegen, wo der Würfel sie hinlegt: Ihre Welt ist überall gleich */
export function thrown(kind) {
  const [low, high] = RULES.alone[kind], dice = diceOf(kind), angle = dice.double() * TURN, far = low + dice.double() * (high - low);
  return [Math.round(Math.cos(angle) * far), Math.round(Math.sin(angle) * far)];
}

export function* rounds(kind, angle, pass) {
  const { ring, pace, least, again } = HOW[kind], [low, high] = pass ? again(...RULES.alone[kind]) : RULES.alone[kind];
  for (let r = low; r <= high; r += ring) {
    const steps = Math.max(least, Math.floor((TURN * r) / pace));
    for (let k = 0; k < steps; k++) {
      const a = angle + ((k % 2 ? -(k + 1) / 2 : k / 2) * TURN) / steps;
      yield [MIDDLE + Math.round(Math.cos(a) * r), MIDDLE + Math.round(Math.sin(a) * r)];
    }
  }
}
export function samples(kind, x, z) {
  const { area } = HOW[kind], out = [];
  for (const [far, many, turn] of [[area + 14, 9, 0], [area * 0.6, 6, 0.5]]) {
    for (let k = 0; k < many; k++) out.push([x + Math.round(Math.cos(((k + turn) * TURN) / many) * far), z + Math.round(Math.sin(((k + turn) * TURN) / many) * far)]);
  }
  return out;
}
