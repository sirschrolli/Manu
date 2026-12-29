// Liest die Nachricht der Bossleisten zurück, wie es der Bildschirm tut (tools/kaw/bossbars.py).
import { message } from "../../boss/core/gauge.js";
import { BARS, FIELDS, HEAD, NO_CARD, NO_SIGHT, PLACES } from "../../data/bars.js";

const NAMES = new Map(Object.entries(BARS).map(([name, { id }]) => [id, name]));
const LONG = FIELDS.reduce((n, [, wide]) => n + wide, 0);

/** Was auf einem Text der Leisten steht: { sprache, plaetze: [{ bar, id, deckt, jetzt, gleich, … }] } (Anteile in Tausendsteln), undefined ohne Kennzeichen. */
export function decode(text) {
  if (!text.startsWith(HEAD)) return undefined;
  const places = [];
  for (let at = HEAD.length + 1; at < HEAD.length + 1 + PLACES * LONG; at += LONG) {
    const place = {};
    let i = at;
    for (const [name, wide] of FIELDS) {
      const piece = text.slice(i, i + wide);
      place[name] = wide === 5 ? Number(piece.slice(1)) : piece;
      i += wide;
    }
    if (place.id !== "b000") places.push({ ...place, bar: NAMES.get(Number(place.id.slice(1))) });
  }
  // ganz hinten der Name eines Herrschers, dessen Leiste keinen gemalten hat
  return { sprache: text[HEAD.length], plaetze: places, name: text.slice(HEAD.length + 1 + PLACES * LONG + NO_SIGHT.length + NO_CARD.length) };
}
/** Die Leisten, die er gerade sieht; undefined: noch nie eine. */
export const bars = player => decode(message(player))?.plaetze;
