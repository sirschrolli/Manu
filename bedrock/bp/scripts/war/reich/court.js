// Der Gesandte bei Hof (Java: entity/realm/RealmEnvoyEntity, seit 2.0): Wer hereinkommt, wird mit einer Verneigung begrüßt; wer mit ihm redet, sieht ihn mit den Händen reden; sonst
// liest er manchmal in seiner Urkunde. Erschrickt er, fährt er zusammen. Was er anbietet, steht in realm/envoy.js.
import { system } from "@minecraft/server";
import { wallAt } from "../../core/ray.js";
import { DESIGNS, MOVES, ROLES } from "../../data/reiche.js";

const ROW = 70, AGAIN = 2400, CHAT = 500, RANGE = 8, P = name => `kingdomsatwar:${name}`;
const TALKS = ["spricht_a", "spricht_b", "spricht_c"], pick = list => list[Math.floor(Math.random() * list.length)], span = (least, more) => least + Math.floor(Math.random() * more);
/** Kennung -> { row, until (Ende der Geste), playing, guest, greeted, chat (bis dahin redet er), reading } */
const courtiers = new Map();
const of = id => {
  let own = courtiers.get(id);
  if (!own) {
    if (courtiers.size > 60) courtiers.clear();
    courtiers.set(id, (own = { row: 0, until: 0, greeted: -AGAIN, chat: 0, reading: system.currentTick + 200 }));
  }
  return own;
};

/** Tracht, Gesicht und das Wappen seines Reichs; immer derselbe Mann (`seed`: eine Zahl, die er behält). */
export function robe(entity, realm, seed) {
  const [tracht, kopf, leute] = ROLES.envoy.looks[Math.abs(seed) % ROLES.envoy.looks.length];
  for (const [name, value] of Object.entries({ wappen: Math.max(0, DESIGNS.indexOf(realm.design)), tracht, kopf, leute })) entity.setProperty(P(name), value);
}
/** Macht eine Geste: verneigt, spricht_a …, liest, erschrickt. */
export function gesture(entity, name) {
  const own = of(entity.id), [number, long] = MOVES.court.clips[name];
  own.row ^= 1;
  own.playing = name;
  own.until = system.currentTick + Math.ceil(long);
  entity.setProperty(P("zug"), number + own.row * ROW);
}
/** Er redet mit ihm: Ab jetzt spricht er mit den Händen. */
export function chat(entity, player) {
  const own = of(entity.id), now = system.currentTick;
  Object.assign(own, { guest: player.id, greeted: now, chat: now + CHAT });
  if (now >= own.until) gesture(entity, pick(TALKS));
}
export function startle(entity) {
  const own = of(entity.id);
  if (own.playing !== "erschrickt" || system.currentTick >= own.until) gesture(entity, "erschrickt");
}
const flat = (a, b) => Math.hypot(a.x - b.x, a.y - b.y, a.z - b.z);
function sees(entity, player) {
  const a = entity.getHeadLocation(), b = player.getHeadLocation(), far = flat(a, b);
  return far < 0.5 || wallAt(entity.dimension, a, { x: (b.x - a.x) / far, y: (b.y - a.y) / far, z: (b.z - a.z) / far }, far - 0.3) === undefined;
}
/** Alle fünf Ticks, solange er an seinem Platz steht: Was tut er? `near`: der Nächste in sechs Blöcken. */
export function idle(entity, near) {
  const own = of(entity.id), now = system.currentTick;
  if (own.playing && now >= own.until) {
    own.playing = undefined;
    entity.setProperty(P("zug"), 0);
  }
  if (now < own.until) return;
  if (now < own.chat) {
    const partner = near?.id === own.guest ? near : entity.dimension.getPlayers({ location: entity.location, maxDistance: RANGE }).find(p => p.id === own.guest);
    if (!partner) own.chat = 0;
    else if (Math.random() < 0.2) gesture(entity, pick(TALKS));
    return;
  }
  if (near && near.getGameMode() !== "Spectator" && (now - own.greeted > AGAIN || near.id !== own.guest) && sees(entity, near)) {
    Object.assign(own, { guest: near.id, greeted: now, reading: now + span(400, 400) });
    return void gesture(entity, "verneigt");
  }
  if (now > own.reading) {
    own.reading = now + span(500, 900);
    gesture(entity, "liest");
  }
}
/** Wohin er schaut: den Kopf zum Gast, soweit der Hals reicht. */
export function glance(entity, guest) {
  const { y } = entity.getRotation(), p = entity.location, q = guest?.location, want = q ? Math.atan2(p.x - q.x, q.z - p.z) * 180 / Math.PI : y;
  const turn = Math.round(Math.max(-60, Math.min(60, ((want - y) % 360 + 540) % 360 - 180)) / 10) * 10;
  if (entity.getProperty(P("neck")) !== turn) entity.setProperty(P("neck"), turn);
}
