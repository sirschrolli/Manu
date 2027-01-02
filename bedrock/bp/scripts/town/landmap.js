// Landkarten in Fenstern: Wo liegt Meer, wo Wald, wo Gebirge? In Java zeichnet sie der Weltgenerator (trade/TerrainMap, MapItem); hier weiß es der Weltsamen (world/climate.js),
// auch dort, wo noch niemand war. Eine Antwort kostet rund vier Millisekunden: Darum wird jede Karte nur einmal vermessen, nebenher, von der Mitte nach außen – erst jedes zweite
// Feld, dann die übrigen. Gezeichnet wird mit Bildzeichen (data/land_glyphs.js, tools/kaw/landmap.py): jedes vier Punkte breit, oben eine Landschaft, unten eine; ein Dorf nimmt
// den Platz von dreien. Der Kartentisch (maptable.js) merkt sich sein Land, die Karten zu einem Ort (finds/maps.js) bekommen ihres von `chartOf`.
import { system } from "@minecraft/server";
import { book } from "../core/store.js";
import { report } from "../core/time.js";
import { LANDS, MARK, MARKS, PIECE } from "../data/land_glyphs.js";
import { asking, briskly, eagerly, landAt } from "../world/climate.js";
import { work } from "../world/pace.js";

/** Felder von West nach Ost und von Nord nach Süd (je zwei in einer Zeile) */
export const COLS = 57, ROWS = 22;
/** Blöcke je Feld, breit und tief (ein Feld ist 3,75 Punkte breit und 6,25 hoch): der Kartentisch zeigt vier Kilometer nach jeder Seite, eine Ortskarte einen */
export const WIDE = { across: 141, down: 235 }, NEAR = { across: 36, down: 60 };
const LINES = ROWS / 2, MID = (COLS - 1) / 2, OPEN = ".", SHOW = 12, SAVE = 96;
/** Was noch nicht gemessen ist, sieht aus wie leeres Papier. */
const BLANK = LANDS.indexOf("beach");
/** Biom -> Landschaft; das Erste, das passt, gilt (Reihenfolge wie TerrainMap.kind, dazu die Biome anderer Welten) */
const NAMES = [
  [/deep_(\w+_)?ocean|urmeer_(deep|trench|glow)/, "deep"], [/ocean|river|urmeer_(reef|pearl|coral|kelp)|abyssal_sea|_lakes/, "sea"], [/beach|coral_coast|urmeer_isles/, "beach"], [/mushroom/, "magic"],
  [/snow|frozen|frost|:ice_|cold_taiga|:grove|jagged/, "snow"], [/mesa/, "badlands"], [/:desert/, "desert"], [/peaks|extreme_hills|:meadow|cherry_grove|cliffs/, "mountain"],
  [/ash_fields|mist_moor|pale_|graveyard|deep_dark|soulsand|basalt|:hell|wastes|ruins|remnants|chasm|rift|void_expanse|abyss|shadow|the_end/, "gloom"],
  [/primeval|wisteria|:fae|glimmer|thornwild|crystal|stardust|floating|pearl_grove|chorus/, "magic"], [/jungle/, "jungle"], [/swamp|marsh/, "swamp"], [/savanna|gorges/, "savanna"], [/taiga/, "taiga"],
  [/roofed/, "dark"], [/forest|woods|thicket/, "forest"],
];
export const landOf = biome => LANDS.indexOf(NAMES.find(([names]) => names.test(biome ?? ""))?.[1] ?? "plains");

/**
 * So wird gemessen: erst ein grobes Netz über das ganze Blatt, dann immer feiner, jedes Mal von der Mitte nach außen: [jede wievielte Spalte, jede wievielte Zeile, Nachbarn nach
 * rechts und links, nach oben und unten]. Liegt zu beiden Seiten eines Felds dasselbe Land und sind sie sich nah genug (SAME Blöcke), fragt niemand mehr, was dazwischen liegt: Das spart
 * bei einer Ortskarte zwei Drittel der Zeit, und den Bach durch die Ebene sähe man ohnehin nur hier und da als einzelnen Fleck.
 */
const NETS = [[4, 4, 0, 0], [4, 2, 0, 2], [2, 2, 2, 0], [2, 1, 0, 1], [1, 1, 1, 0]], SAME = 480;
let route;
const plan = () => (route ??= (() => {
  const seen = new Set(), away = ({ c, r }) => Math.hypot((c - MID) * NEAR.across, (r + 0.5 - ROWS / 2) * NEAR.down);
  return NETS.flatMap(([across, down, dx, dy], net) => {
    const cells = [];
    for (let r = 0; r < ROWS; r += down) {
      for (let c = 0; c < COLS; c += across) if (!seen.has(r * COLS + c)) seen.add(r * COLS + c), cells.push({ i: r * COLS + c, c, r, dx, dy, net });
    }
    return cells.sort((a, b) => away(a) - away(b));
  });
})());
/** Ist die ganze Karte gemessen? Wenigstens in groben Zügen (die ersten beiden Netze)? Und wie viel davon schon (0 bis 1)? */
export const mapped = own => own.land?.length === COLS * ROWS && !own.land.includes(OPEN);
export const sketched = own => own.land?.length === COLS * ROWS && plan().every(({ i, net }) => net > 1 || own.land[i] !== OPEN);
export const measured = own => (own.land?.length === COLS * ROWS ? 1 - (own.land.split(OPEN).length - 1) / own.land.length : 0);

/** Blätter, vor denen jemand steht und wartet (und wie viele): Nur sie gehen vor. Sonst tritt das Vermessen zurück, solange irgendwer ein Ziel sucht – im Probenlauf brauchte die
 *  Suche nach acht Orten sonst doppelt so lange. */
const wanted = new Map(), POLITE = 10;
/** So viele Ortskarten werden gerade zügig gemessen (sie selbst sind kein Grund zurückzutreten). */
let quick = 0;
async function swiftly(promise) {
  quick++;
  try {
    return await briskly(promise);
  } finally {
    quick--;
  }
}
export async function urgently(own, promise) {
  wanted.set(own, (wanted.get(own) ?? 0) + 1);
  try {
    return await eagerly(promise);
  } finally {
    if (wanted.get(own) > 1) wanted.set(own, wanted.get(own) - 1);
    else wanted.delete(own);
  }
}
/** Misst das Land um `at` und schreibt es nach und nach in `own.land` (je Feld eine Ziffer zur Basis 16). `kept()` merkt es sich; `there()`: Braucht es noch jemand? */
export function* survey(dimension, at, own, { across, down } = WIDE, kept = () => {}, there = () => true) {
  const cells = own.land?.length === COLS * ROWS ? [...own.land] : Array(COLS * ROWS).fill(OPEN);
  const beside = (c, r) => (c >= 0 && c < COLS && r >= 0 && r < ROWS ? cells[r * COLS + c] : OPEN);
  let fresh = 0;
  for (const { i, c, r, dx, dy } of plan()) {
    if (cells[i] !== OPEN) continue;
    const near = (dx || dy) && 2 * (dx * across + dy * down) <= SAME && beside(c - dx, r - dy);
    if (near && near !== OPEN && near === beside(c + dx, r + dy)) {
      cells[i] = near;
      continue;
    }
    while (asking() > quick && !wanted.has(own)) yield POLITE;
    const land = yield* landAt(dimension, at.x + (c - MID) * across, at.z + (r + 0.5 - ROWS / 2) * down);
    if (!there()) return;
    cells[i] = landOf(land?.biome).toString(16);
    if (++fresh % SHOW === 0) own.land = cells.join("");
    if (fresh % SAVE === 0) kept();
  }
  own.land = cells.join("");
  kept();
}

/** Die Landschaft eines Felds; ist es noch nicht gemessen, die des nächsten im gröberen Netz – mit unruhigem Rand, damit aus ein paar Dutzend Messungen keine Kacheln werden. */
const COARSER = [[1, 1], [2, 1], [2, 2], [4, 2], [4, 4]];
function kindAt(land, c, r) {
  // (der Rand schlängelt sich: Je Zeile rückt er ein Stück zur Seite, über die Spalten hinweg langsam auf und ab)
  const aside = 0.34 * Math.sin(r * 2.3 + c * 0.21), above = 0.4 * Math.sin(c * 0.62 + r * 0.4);
  for (const [across, down] of COARSER) {
    const x = Math.max(0, Math.min(COLS - 1, Math.round(c / across + (across > 1 ? aside : 0)) * across)), y = Math.max(0, Math.min(ROWS - 1 - (ROWS - 1) % down, Math.round(r / down + (down > 1 ? above : 0)) * down));
    const found = land?.[y * COLS + x];
    if (found !== undefined && found !== OPEN) return Number.parseInt(found, 16);
  }
  return BLANK;
}

/**
 * Die Karte als Zeilen aus Zeichen. `marks`: [{ x, z, sign, must }] – Blöcke von der Mitte weg, das Zeichen (MARKS) und ob es zu sehen sein muss, auch wenn es weiter weg liegt, als
 * die Karte reicht (dann steht es am Rand). Das Erste, das kommt, bekommt den Platz; die Nächsten rücken ein Stück beiseite.
 */
export function mapRows(land, marks, { across, down } = WIDE) {
  const rows = Array.from({ length: LINES }, (_, j) => Array.from({ length: COLS }, (_, c) => String.fromCharCode(PIECE + kindAt(land, c, 2 * j) * 16 + kindAt(land, c, 2 * j + 1))));
  const taken = rows.map(row => row.map(() => false)), room = (c, j) => c > 0 && c < COLS - 1 && [c - 1, c, c + 1].every(x => !taken[j][x]);
  const put = (sign, c, j) => {
    const kind = kindAt(land, c, 2 * j + 1);
    rows[j].splice(c - 1, 3, String.fromCharCode(MARK + MARKS[sign] + kind), "", "");
    for (const x of [c - 1, c, c + 1]) taken[j][x] = true;
  };
  const spots = marks.map(({ x, z, sign, must }) => {
    const c = Math.round(x / across) + MID, j = Math.floor((z / down + ROWS / 2) / 2);
    return must ? { sign, must, c: Math.max(1, Math.min(COLS - 2, c)), j: Math.max(0, Math.min(LINES - 1, j)) } : { sign, c, j };
  });
  // die Windrose oben rechts (steht dort etwas, das man sehen muss, dann links): vier Zeichen, zwei mal zwei
  const corner = spots.some(({ must, c, j }) => must && j < 3 && c > COLS - 12) ? 1 : COLS - 5;
  for (let k = 0; k < 4; k++) put(`rose${k}`, corner + (k % 2) * 3, k >> 1);
  for (const { sign, c, j } of spots) {
    if (c < 1 || c > COLS - 2 || j < 0 || j >= LINES) continue;
    const near = [0, 1, -1, 2, -2, 3, -3].find(step => room(c + step, j));
    if (near !== undefined) put(sign, c + near, j);
  }
  return rows.map(row => `§f${row.join("")}§r`);
}

// ------------------------------------------------------------------------------------------------ Karten zu einem Ort
/** „Welt|x,z“ -> { land, used }: die letzten zwei Dutzend, die jemand in der Hand hatte */
const charts = new Map(), MOST = 24;
/** Fertige Blätter bleiben in der Welt: „Welt|x,z“ -> [wann zuletzt gebraucht, Land]. Nach einem Neustart zeichnet niemand noch einmal dasselbe. */
const shelf = book("kaw:charts", () => ({})), SHELF = 40;
function shelve(key, own) {
  if (!mapped(own)) return;
  shelf.data[key] = [Date.now(), own.land];
  const all = Object.entries(shelf.data);
  if (all.length > SHELF) delete shelf.data[all.sort((a, b) => a[1][0] - b[1][0])[0][0]];
  shelf.touch();
}
/** Das Land um diesen Ort (`{ land }`), wie weit es auch schon gemessen ist: Beim ersten Mal beginnt die Arbeit daran. */
export function chartOf(dimension, { x, z }) {
  const key = `${dimension.id}|${Math.round(x)},${Math.round(z)}`;
  let own = charts.get(key);
  if (!own) {
    charts.set(key, (own = { used: system.currentTick, land: shelf.data[key]?.[1] }));
    if (charts.size > MOST) charts.delete([...charts].sort((a, b) => a[1].used - b[1].used)[0][0]);
    if (!mapped(own)) swiftly(work(survey(dimension, { x, z }, own, NEAR, undefined, () => charts.get(key) === own), "Landkarte")).then(() => shelve(key, own)).catch(error => report("Landkarte", error));
  }
  own.used = system.currentTick;
  return own;
}
