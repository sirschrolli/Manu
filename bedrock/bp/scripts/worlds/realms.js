// Die fünf eigenen Welten: `realm.name` („shadow“), `realm.id` („kingdomsatwar:shadow_world“), `lands` (Gegenden = Biome von Java), `shape` (rechnet eine
// Scholle), `sea` (Meeresspiegel, oberster Wasserblock), `fall` (tiefer fällt niemand), `home` (Höhe, in der man am liebsten ankommt).
import { realm as abyss } from "./abyss.js";
import { realm as fae } from "./fae.js";
import { realm as shadow } from "./shadow.js";
import { realm as urmeer } from "./urmeer.js";
import { realm as empty } from "./void.js";

export const REALMS = [fae, shadow, empty, abyss, urmeer];
const known = new Map(REALMS.flatMap(realm => [[realm.name, realm], [realm.id, realm], [realm.id.replace("kingdomsatwar:", ""), realm]]));
/** Die eigene Welt zu einem Namen, einer Kennung oder einer Dimension; undefined für alle anderen. */
export const realmOf = what => known.get(typeof what === "string" ? what : what?.id);
