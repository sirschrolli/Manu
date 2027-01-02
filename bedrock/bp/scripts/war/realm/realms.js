// Die Reiche: wer sie sind, was sie können, wie sie heißen. Wo ihre Sitze liegen und welcher Burgentwurf (samt Wappen, Farben, Größe) dazugehört, sagt
// world/realms.js; Name, Herrscher, Stärke und Schwäche der kleineren folgen aus ihrer Kennung (names.js). Hier steht kein Spielzustand – der ist in state.js.
//
//   realmOf("eisenmark"), realmOf("r_2_-1"), realmAt(x, z)     -> { id, great, seat, kind, strength, weakness, design, x, z, color (§), dye, hex, sign, … }
//   fullName(reich), shortName(reich), ruler(reich)            „Herzogtum Falkenstein“, „Falkenstein“, „Herzogin Mathilde die Weise“
import { world } from "@minecraft/server";
import { join, t } from "../../core/text.js";
import { ARMS } from "../../data/war.js";
import { placesNear } from "../../world/places.js";
import { Dice } from "../../world/random.js";
import { REALM_CELL, drowned, greatSeats, lesserSeat, ownerAt, plots, seatsAround } from "../../world/realms.js";
import { generate } from "./names.js";

const GREAT = { eisenmark: ["stalwart", "slow"], rabenstein: ["host", "poor"], dornfels: ["rich", "undermanned"], silberau: ["marksmen", "quarrelsome"] };
export const GREAT_IDS = Object.keys(GREAT);
/** Farbe des Felds -> Schriftfarbe und Balkenfarbe */
const INK = { purple: "§5", magenta: "§d", red: "§4", brown: "§6", orange: "§6", yellow: "§e", green: "§2", lime: "§a", blue: "§9", light_blue: "§b", cyan: "§3", black: "§8", gray: "§8", white: "§7", light_gray: "§7", pink: "§d" };
const known = new Map();

/** Das Reich zu einer Kennung; undefined, wenn es das nicht gibt (im Meer versunken). */
export function realmOf(id) {
  if (drowned.has(id)) return undefined;
  if (known.has(id)) return known.get(id);
  let seat = greatSeats().find(s => s.id === id);
  if (!seat && id?.startsWith("r_")) {
    const [, x, z] = id.split("_").map(Number);
    seat = lesserSeat(x, z);
  }
  if (!seat) return undefined;
  const { info } = seat, design = seat.design.split("/").pop(), own = seat.great ? undefined : generate(new Dice(0x4e41, ...id.slice(2).split("_").map(Number)));
  const [strength, weakness] = seat.great ? GREAT[id] : [own.strength, own.weakness];
  const realm = {
    id, great: !!seat.great, seat: seat.seat, kind: info.realm_kind, strength, weakness, design, x: seat.x, z: seat.z, reach: seat.reach, variant: seat.variant, dye: info.field, charge: info.charge, accent: info.accent,
    hex: info.color, color: INK[info.field] ?? "§f", sign: ARMS[design] ?? "", icon: `textures/kaw/gui/arms/${design}`, shield: `kingdomsatwar:shield_${design}`, names: own,
    female: own ? own.female : id === "rabenstein",
  };
  known.set(id, realm);
  return realm;
}
/** Wo sein Sitz wirklich steht oder stehen wird: Eine Stammburg sucht sich in der Nähe ihr passendes Biom (world/plan.js). */
const moved = new Map();
export function seatOf(realm) {
  if (!moved.has(realm.id)) {
    const all = placesNear(world.getDimension("overworld"), realm, realm.great ? 2400 : 300, "realm_castle", true).filter(place => place.entry.r === realm.id);
    const found = all.find(place => place.standing) ?? all[0];
    // (die Burg eines kleineren Reichs rückt in ihrem Feld auf den besten Platz: world/yard.js weiß ihn, sobald jemand in die Nähe kommt)
    if (!found) return plots.get(realm.id) ?? realm;
    const at = { x: found.x, z: found.z };
    if (!found.standing) return at;                                       // vorgemerkt: Sie kann noch in ein Nachbarfeld ausweichen
    moved.set(realm.id, at);
  }
  return moved.get(realm.id);
}
export const has = (realm, trait) => realm.strength === trait || realm.weakness === trait;
export const greatRealms = () => GREAT_IDS.map(realmOf).filter(Boolean);
/** Wem ein Ort der Oberwelt gehört (je 8 Blöcke gemerkt). */
const owners = new Map();
let sunk = 0;
export function realmAt(x, z) {
  const key = `${x >> 3},${z >> 3}`;
  if (sunk !== drowned.size || owners.size > 4000) {
    owners.clear();                                                       // ein Sitz lag im Meer: Sein Land fällt an die Nachbarn
    sunk = drowned.size;
  }
  if (!owners.has(key)) {
    owners.set(key, ownerAt(x, z)?.id);
  }
  const id = owners.get(key);
  return id && realmOf(id);
}
/** Alle Reiche, deren Sitz in der Nähe liegt, die nächsten zuerst. */
export const realmsAround = (x, z, radius = 1600) => seatsAround(x, z, Math.ceil(radius / REALM_CELL) + 1).filter(s => Math.hypot(s.x - x, s.z - z) <= radius)
  .sort((a, b) => Math.hypot(a.x - x, a.z - z) - Math.hypot(b.x - x, b.z - z)).map(s => realmOf(s.id));

// ------------------------------------------------------------------------------------------------ Namen
export const fullName = realm => (realm.names ? t(`realm.kingdomsatwar.kind.${realm.kind}`, realm.names.place) : t(`realm.kingdomsatwar.${realm.id}`));
export const shortName = realm => (realm.names ? { text: realm.names.place } : t(`realm.kingdomsatwar.${realm.id}.short`));
/** So heißt ein Herrscher mit diesen Namen ({ first, epithet, female }); ohne: einer der vier großen. */
export function rulerName(realm, names) {
  if (!names) return t(`realm.kingdomsatwar.${realm.id}.ruler`);
  const sex = names.female ? "f" : "m";
  return t("realm.kingdomsatwar.ruler_name", t(`realm.kingdomsatwar.title.${realm.kind}.${sex}`), names.first, t(`realm.kingdomsatwar.epithet.${names.epithet}.${sex}`));
}
let heirOf = () => undefined;
/** Wer nach dem ersten Herrscher die Krone trägt (reich/dynasty.js trägt sich ein): `fn(reich)` -> seine Namen oder nichts. */
export const heirs = fn => void (heirOf = fn);
export const ruler = realm => rulerName(realm, heirOf(realm) ?? realm.names);
/** Der Name in der Farbe seines Wappens, danach geht es in `after` weiter. */
export const colored = (realm, name = fullName(realm), after = "§r") => join(realm.color, name, after);
export const trait = id => t(`realm.kingdomsatwar.trait.${id}`);
/** „Stärke: Reiterei · Schwäche: Arm“ */
export const traits = realm => join("§7", t("realm.kingdomsatwar.discover.traits", join("§a", trait(realm.strength), "§7"), join("§c", trait(realm.weakness), "§7")), "§r");

// ------------------------------------------------------------------------------------------------ Was Stärke und Schwäche bewirken
/** Bergfried 1, Burg 2, Festung 3, Stammburg 4. */
export const size = realm => ({ keep: 1, castle: 2, fortress: 3, stronghold: 4 })[realm.seat] ?? 1;
/** Anteil am vollen Tribut: nach der Größe des Sitzes, reich anderthalbmal, arm die Hälfte. */
export const tributeScale = realm => ({ keep: 0.4, castle: 0.6, fortress: 0.85, stronghold: 1 })[realm.seat] * (has(realm, "rich") ? 1.5 : has(realm, "poor") ? 0.5 : 1);
export const healthFactor = realm => (has(realm, "stalwart") ? 1.25 : 1);
export const aimFactor = realm => (has(realm, "marksmen") ? 0.55 : has(realm, "poor_aim") ? 1.8 : 1);
export const pauseFactor = realm => (has(realm, "marksmen") ? 0.75 : has(realm, "poor_aim") ? 1.25 : 1);
export const reinforcementFactor = realm => (has(realm, "slow") ? 2 : 1);
export const raidFactor = realm => (has(realm, "quarrelsome") ? 1.5 : 1);
export const villageDiscount = realm => (has(realm, "traders") ? 20 : 0);
/** Farbe der Leiste über dem Herrscher und dem Heerhaufen. */
export const barColor = realm => ({ purple: "purple", magenta: "purple", red: "red", brown: "red", orange: "yellow", yellow: "yellow", green: "green", lime: "green", blue: "blue", light_blue: "blue", cyan: "blue", pink: "pink" })[realm.dye] ?? "white";
