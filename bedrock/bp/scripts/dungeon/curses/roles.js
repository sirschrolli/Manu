// Wer in der Gruppe an der Reihe ist: der Auserwählte (je Ebene ein anderer), der Schlüsselträger, der Lastesel, der Starke und der Schwache. Alles folgt
// aus dem Samen des Dungeons und der Reihe der Spieler – so ist es für alle dasselbe, ohne dass sich jemand etwas merken muss.
import { floorMod, mix } from "../java.js";

const SALT = { THE_CHOSEN: 0xc405e0, KEY_BEARER: 0x6e7b3a, PACK_MULE: 0x3e1e5a };
const sorted = dungeon => [...dungeon.party].sort((a, b) => (a.id < b.id ? -1 : 1));
const pick = (dungeon, salt, size) => floorMod(mix(dungeon.seed ^ salt), size);

export function roleOf(dungeon, role, floor = 0) {
  const list = sorted(dungeon);
  return list.length ? list[pick(dungeon, SALT[role] + (role === "THE_CHOSEN" ? floor * 0x9e37 : 0), list.length)] : undefined;
}
/** Ungleiche Kräfte auf dieser Ebene: [stark, schwach] – oder undefined, wenn keine zwei da sind. */
export function unequal(dungeon, floor) {
  const list = sorted(dungeon);
  if (list.length < 2) return undefined;
  const strong = pick(dungeon, 0x5747e + floor * 0x51, list.length), weak = (strong + 1 + pick(dungeon, 0x3ea4 + floor * 0x77, list.length - 1)) % list.length;
  return [list[strong], list[weak]];
}
