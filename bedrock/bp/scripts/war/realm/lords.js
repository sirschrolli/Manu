// Die Reiche der Spieler untereinander: Bündnis, Fehde, Waffenruhe und Lehnseid zwischen Siedlungen. Der Vasall zahlt seinem Lehnsherrn täglich Tribut und folgt
// ihm in Bündnis und Fehde. Reine Regeln über `bonds` (siehe unten); Fenster und Boten stehen in lordwindows.js.
//
//   bonds: [{ a, b, kind: "alliance"|"war", since }], truces: [{ a, b, until }], fealties: { Vasall: { liege, since, day, owed, due } }
import { answer as question } from "../../core/bus.js";
import { gameTime } from "../../core/clock.js";
import { book } from "../../core/store.js";
import { townOf } from "../links.js";
import { allyRule, foeRule } from "../sides.js";

export const TRUCE = 3 * 24000, OFFER = 6000, MAX_DEBT = 7;
const store = book("kaw:bonds", () => ({ bonds: [], truces: [], fealties: {} }));
export const bonds = () => store.data;
export const save = () => store.touch();
const pair = (e, a, b) => e.a === a && e.b === b || e.a === b && e.b === a;
export const kindOf = (a, b) => store.data.bonds.find(e => pair(e, a, b))?.kind;
export function bind(a, b, kind, now = gameTime()) {
  store.data.bonds = store.data.bonds.filter(e => !pair(e, a, b));
  if (kind && a !== b) store.data.bonds.push({ a, b, kind, since: now });
  save();
}
export const truceUntil = (a, b) => store.data.truces.find(e => pair(e, a, b))?.until ?? 0;
export function truce(a, b, until) {
  store.data.truces = store.data.truces.filter(e => !pair(e, a, b));
  if (until) store.data.truces.push({ a, b, until });
  save();
}
export const fealty = town => store.data.fealties[town];
export const vassalsOf = liege => Object.entries(store.data.fealties).filter(([, f]) => f.liege === liege).map(([vassal]) => vassal);
/** Für wen spricht diese Siedlung: für sich – oder für sie ihr Lehnsherr? */
export const top = town => fealty(town)?.liege ?? town;

/** "liege", "vassal", "fellow", "alliance", "war", "truce" oder "peace" – aus Sicht von `mine`. */
export function standing(mine, other, now = gameTime()) {
  if (fealty(mine)?.liege === other) return "liege";
  if (fealty(other)?.liege === mine) return "vassal";
  const a = top(mine), b = top(other);
  if (a === b) return "fellow";
  return kindOf(a, b) ?? (truceUntil(a, b) > now ? "truce" : "peace");
}
export const standingBetween = (mine, other) => standing(mine.id, other.id);
/** Warum etwas nicht geht (Schlüssel für lords.kingdomsatwar.refused.*) – oder nichts. */
export function refusal(mine, other, action, now = gameTime()) {
  const state = standing(mine, other, now), only = (...ok) => (ok.includes(state) ? undefined : "standing");
  if (action === "release") return only("vassal");
  if (action === "renounce") return only("liege");
  if (fealty(mine)) return "vassal";
  if (fealty(other)) return "their_liege";
  if (action === "alliance") return only("peace", "truce");
  if (action === "war") return state === "truce" ? "truce" : only("peace");
  if (action === "peace") return only("war");
  if (action === "dissolve") return only("alliance");
  if (action === "fealty") return vassalsOf(mine).length ? "has_vassals" : undefined;
  return "standing";
}

const offers = [];
export const offerFrom = (from, to, now = gameTime()) => offers.find(o => o.from === from && o.to === to && o.until > now);
export const withdraw = (a, b) => void offers.splice(0, offers.length, ...offers.filter(o => !(o.from === a && o.to === b || o.from === b && o.to === a)));
/** Macht ein Angebot; hat der andere schon dasselbe geboten, gilt es gleich ("concluded"). */
export function offer(from, to, what, now = gameTime()) {
  if (what !== "fealty" && offerFrom(to, from, now)?.what === what) return conclude(from, to, what, now);
  offers.splice(0, offers.length, ...offers.filter(o => !(o.from === from && o.to === to)), { from, to, what, until: now + OFFER });
  return "offered";
}
/** Nimmt ein Angebot an; gibt einen Ablehnungsgrund oder "concluded" zurück. */
export function answer(mine, from, yes, now = gameTime()) {
  const o = offerFrom(from, mine, now);
  if (!o) return "no_offer";
  withdraw(mine, from);
  if (!yes) return "declined";
  const no = o.what === "fealty" ? (fealty(mine) ? "vassal" : refusal(from, mine, "fealty", now)) : refusal(mine, from, o.what, now);
  return no ?? conclude(mine, from, o.what, now);
}
function conclude(acceptor, proposer, what, now) {
  if (what === "alliance") bind(acceptor, proposer, "alliance", now);
  else if (what === "peace") {
    bind(acceptor, proposer, undefined, now);
    truce(acceptor, proposer, now + TRUCE);
  } else {
    store.data.bonds = store.data.bonds.filter(e => e.a !== proposer && e.b !== proposer);        // er folgt jetzt seinem Herrn
    store.data.fealties[proposer] = { liege: acceptor, since: now, owed: 0, due: 0 };
  }
  withdraw(acceptor, proposer);
  save();
  return "concluded";
}
/** Fehde ansagen, Bündnis lösen, Vasall entlassen, sich lossagen; gibt beim Entlassen zurück, was dem Herrn noch zusteht. */
export function act(mine, other, action, now = gameTime()) {
  const no = refusal(mine, other, action, now);
  if (no) return { no };
  withdraw(mine, other);
  if (action === "war") bind(mine, other, "war", now);
  if (action === "dissolve") bind(mine, other, undefined, now);
  if (action === "release") {
    const { due } = fealty(other);
    delete store.data.fealties[other];
    save();
    return { due };
  }
  if (action === "renounce") {
    delete store.data.fealties[mine];
    bind(mine, other, "war", now);
  }
  return {};
}
export const tributeOf = tier => [3, 6, 9, 14, 18][tier] ?? 3;
/** Eine Siedlung gibt es nicht mehr. */
export function forget(town) {
  const all = store.data;
  all.bonds = all.bonds.filter(e => e.a !== town && e.b !== town);
  all.truces = all.truces.filter(e => e.a !== town && e.b !== town);
  for (const [vassal, f] of Object.entries(all.fealties)) if (vassal === town || f.liege === town) delete all.fealties[vassal];
  save();
}

// Was das für die Heere heißt: Verbündete und Vasallen stehen zusammen, in einer Fehde greifen sie einander an
const between = (a, b) => {
  const mine = townOf(a), other = townOf(b);
  return mine && other ? mine.id === other.id ? "fellow" : standing(mine.id, other.id) : undefined;
};
export const enemies = (a, b) => between(a, b) === "war";
allyRule((a, b) => (["fellow", "alliance", "vassal", "liege"].includes(between(a, b)) ? true : undefined));
// Wer in Fehde liegt, hilft dem anderen nicht auf und schlägt keine Kombos mit ihm (story/downed.js, story/combos.js)
question("feud", ({ player, other }) => !!player && !!other && player.id !== other.id && enemies(player.id, other.id) || undefined);
foeRule((side, seen) => (side.lord && seen.side.lord && side.lord !== seen.side.lord && enemies(side.lord, seen.side.lord) ? true : undefined));
