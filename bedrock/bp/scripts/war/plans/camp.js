// Das Heerlager vor der Siedlung (Java: war/WarCamp, seit 2.0): eine Palisade, Zelte in den Farben der Verbündeten, ein großes Feuer und vier Stapel Vorräte. Jeder verbrannte oder
// zerschlagene Stapel kostet das Heer Leute; wer die Wachen schlägt und alle Vorräte vernichtet, hat den Krieg verhindert. Das Lager merkt sich, was vorher da war: Ist der Krieg vorbei
// und niemand mehr in der Nähe, sieht das Land wieder aus wie zuvor.
import { BlockPermutation } from "@minecraft/server";
import { particle, sound } from "../../core/fx.js";
import { book } from "../../core/store.js";
import { every, job, report } from "../../core/time.js";
import { ground } from "../../story/ambush.js";
import { groundAt, isFirm, isSoft } from "../../world/ground.js";
import { townHere, townRadius } from "../links.js";
import { bannerAt, poleTo } from "../realm/banners.js";
import { lessonOf } from "../realm/lessons.js";
import { troop } from "../realm/muster.js";
import { realmOf } from "../realm/realms.js";
import { ROLES } from "../realm/roles.js";
import { loaded, middle, mod, near, overworld, save, wars } from "./common.js";

const RADIUS = 14, GUARDS = 16, TAU = Math.PI * 2;
/** Krieg -> { c: Mitte, p: [[Block, Zustände], …], d: [x, y, z, vorher, jetzt, …] (Stelle ab der Mitte, Nummern in p), ruin: Der Krieg ist vorbei } */
const store = book("kaw:war_camps", () => ({}));

// ------------------------------------------------------------------------------------------------ Der Platz
/** Gewachsener Boden (nichts Gebautes)? */
const natural = id => /^minecraft:(grass_block|podzol|mycelium|snow|moss_block|pale_moss_block|sand|red_sand|suspicious_sand|gravel|mud|muddy_mangrove_roots|stone|granite|diorite|andesite|tuff|deepslate|clay)$|:(coarse_|rooted_)?dirt$|dirt_with_roots|terracotta$|hardened_clay|^kingdomsatwar:.*(grass|soil|moss|sand|dirt)/.test(id);
/** Der Boden selbst: unter Baumstämmen, Laub und Schnee. Wo die Füße stehen. */
function top({ x, z }) {
  const dimension = overworld();
  let found = groundAt(dimension, x, z);
  for (let i = 0; found && i < 40 && /_log$|_wood$|leaves|_stem$|mushroom_block/.test(found.id); i++) found = groundAt(dimension, x, z, found.y - 1);
  return found && !found.water ? { x, y: found.y + 1, z, id: found.id } : undefined;
}
/** Wie uneben der Platz ist (Unterschied zwischen höchstem und tiefstem Punkt; 99: ungeeignet). */
function rough(center) {
  let low = Infinity, high = -Infinity;
  for (let x = -RADIUS; x <= RADIUS; x += 7) for (let z = -RADIUS; z <= RADIUS; z += 7) {
    const at = { x: center.x + x, z: center.z + z }, spot = top(at);
    if (!spot || !natural(spot.id) || townHere(overworld(), spot)) return 99;
    low = Math.min(low, spot.y);
    high = Math.max(high, spot.y);
  }
  return high - low;
}
/** Ein ebener, freier Platz vor der Siedlung, auf der Seite, von der sie kommen – oder keiner. (Weiter als das geladene Land kann niemand sehen: Auf einem Realm sind das gut sechzig Blöcke.) */
export function site(war, town) {
  const base = war.sides[0] ?? 0, [bx, , bz] = war.banner, radius = townRadius(town);
  let best, flattest = 6;
  for (const distance of [radius + 42, radius + 58, radius + 30, radius + 22]) for (const off of [0, 15, -15, 30, -30, 45, -45, 65, -65, 90, -90]) {
    const a = (base + off) * Math.PI / 180, at = { x: Math.round(bx + Math.cos(a) * distance), z: Math.round(bz + Math.sin(a) * distance) }, now = rough(at);
    if (now < flattest) [flattest, best] = [now, top(at)];
    if (flattest <= 2) return best;
  }
  return best;
}

// ------------------------------------------------------------------------------------------------ Bauen
const perm = (id, states) => BlockPermutation.resolve(id.includes(":") ? id : `minecraft:${id}`, states);
const CONTAINER = /chest|barrel|furnace|smoker|shulker|hopper|dispenser|dropper|sign|bed$|banner|skull|head|lectern|jukebox|beacon|brewing|cauldron|campfire|spawner|^kingdomsatwar:/;
/** Darf das Lager hier hin? Was jemand gebaut hat (oder Truhen und dergleichen), bleibt unberührt. */
const yields = block => block.isAir || !CONTAINER.test(block.typeId) && (isSoft(block.typeId) || /leaves|_log$|_wood$|flower|snow_layer/.test(block.typeId));
class Site {
  constructor(war, center) {
    this.war = war;
    this.center = center;
    this.data = store.data[war.id] = { c: [center.x, center.y, center.z], p: [], d: [] };
    this.names = new Map();
    this.open = 0;
  }
  number(permutation) {
    const entry = [permutation.type.id, permutation.getAllStates()], key = JSON.stringify(entry);
    if (!this.names.has(key)) this.names.set(key, this.data.p.push(entry) - 1);
    return this.names.get(key);
  }
  /** Setzt einen Block und merkt sich, was vorher da war. */
  put(x, y, z, permutation) {
    const block = overworld().getBlock({ x, y, z });
    if (!block || !yields(block)) return false;
    this.data.d.push(x - this.center.x, y - this.center.y, z - this.center.z, this.number(block.permutation), this.number(permutation));
    block.setPermutation(permutation);
    return true;
  }
  /** Stellt etwas auf den Teppich (der Teppich weicht). */
  furnish(x, y, z, permutation) {
    const { d, p } = this.data, [dx, dy, dz] = [x - this.center.x, y - this.center.y, z - this.center.z];
    for (let i = d.length - 5; i >= 0; i -= 5) {
      if (d[i] !== dx || d[i + 1] !== dy || d[i + 2] !== dz || !p[d[i + 4]][0].endsWith("_carpet")) continue;
      overworld().getBlock({ x, y, z })?.setPermutation(perm(...p[d[i + 3]]));
      d.splice(i, 5);
      break;
    }
    return this.put(x, y, z, permutation);
  }
  /** Der Platz in dieser Richtung und Entfernung vom Feuer. */
  spot(angle, distance) {
    return top({ x: this.center.x + Math.round(Math.cos(angle) * distance), z: this.center.z + Math.round(Math.sin(angle) * distance) });
  }
}
const log = () => perm("spruce_log"), fence = () => perm("spruce_fence"), lantern = hanging => perm("lantern", { hanging });
const between = (a, b) => Math.abs(Math.atan2(Math.sin(a - b), Math.cos(a - b)));

function* palisade(site, gate) {
  let last = "";
  for (let i = 0; i < 84; i++) {
    const a = TAU * i / 84, off = between(a, gate), at = off < 0.17 ? undefined : site.spot(a, RADIUS);         // (vorn das Tor)
    if (!at || `${at.x},${at.z}` === last) continue;
    last = `${at.x},${at.z}`;
    const tall = i % 6 === 0 || off < 0.26, set = (up, what) => site.put(at.x, at.y + up, at.z, what);
    set(0, log());
    set(1, log());
    if (!tall) set(2, fence());
    else {
      set(2, log());
      set(3, i % 12 === 0 || off < 0.26 ? lantern(false) : fence());
    }
    yield;
  }
}
function* fire(site) {
  const { x, y, z } = site.center;
  site.put(x, y, z, perm("campfire", { "minecraft:cardinal_direction": "north", extinguished: false }));
  for (const [dx, dz] of [[0, -1], [1, 0], [0, 1], [-1, 0]]) for (let i = -1; i <= 1; i++) {
    const at = top({ x: x + dx * 3 + dz * i, z: z + dz * 3 + dx * i });
    if (at) site.put(at.x, at.y, at.z, perm("stripped_spruce_log", { pillar_axis: dx ? "z" : "x" }));
    yield;
  }
}
/** Das Banner des Reichs auf einer Stange. */
const flag = (site, x, y, z, realm, angle) => site.put(x, y, z, bannerAt(realm.design, poleTo(Math.cos(angle), Math.sin(angle))));
/**
 * Das runde Zelt eines Herrn: Wände und Spitzdach in Streifen, die von der Spitze bis zum Boden laufen, das Dach steht einen Block über (Teppiche auf jeder Stufe machen es glatt), der
 * Eingang zum Feuer hin; oben weht das Banner des Reichs, drinnen Teppich, Kartentisch, Fass und Licht. `size`: Halbmesser der Wand (der Anführer hat das größere Zelt).
 */
function* pavilion(site, at, realm, size) {
  if (!at) return;
  const { center } = site, dye = color => (color === "light_gray" ? "light_gray" : color), cloth = [realm.dye, realm.charge].map(color => [perm(`${dye(color)}_wool`), perm(`${dye(color)}_carpet`)]);
  const door = Math.atan2(center.z - at.z, center.x - at.x), eave = size + 1, set = (x, y, z, what) => site.put(at.x + x, at.y + y, at.z + z, what);
  for (let x = -eave; x <= eave; x++) for (let z = -eave; z <= eave; z++) {
    const r = Math.hypot(x, z);
    if (r > eave + 0.45) continue;
    const ring = Math.max(0, Math.ceil(r - 0.45)), a = Math.atan2(z, x), [wool, rug] = cloth[ring === 0 || mod(Math.floor((a - door) * 4 / Math.PI + 0.5), 2) === 0 ? 0 : 1];
    if (ring === size) {
      if (between(a, door) > 1.25 / size) for (let y = 0; y < 3; y++) set(x, y, z, wool);
      // (am Hang reicht die Wand bis zum Boden)
      for (let y = -1; y >= -3 && !isFirm(overworld().getBlock({ x: at.x + x, y: at.y + y, z: at.z + z })); y--) set(x, y, z, wool);
    } else if (ring < size) set(x, 0, z, rug);
    // das Dach: je Stufe ein Ring weniger, obenauf ein Teppich
    const up = 3 + eave - ring;
    set(x, up, z, wool);
    if (ring === eave - 1) set(x, up - 1, z, wool);                       // die Wand schließt an das Dach an
    if (ring > 0) set(x, up + 1, z, rug);
    yield;
  }
  // oben die Stange mit dem Banner, drinnen Licht und Hausrat (gegenüber dem Eingang)
  const peak = 3 + eave, back = size - 1, inside = angle => [at.x + Math.round(Math.cos(door + angle) * back), at.y, at.z + Math.round(Math.sin(door + angle) * back)];
  set(0, peak - 1, 0, lantern(true));
  set(0, peak + 1, 0, fence());
  flag(site, at.x, at.y + peak + 2, at.z, realm, door);
  site.furnish(...inside(Math.PI), perm("cartography_table"));
  if (site.furnish(...inside(Math.PI * 0.62), perm("barrel", { facing_direction: 1 }))) stock(...inside(Math.PI * 0.62));
  yield;
  // zu beiden Seiten des Eingangs brennt Licht
  for (const side of [-1, 1]) {
    const a = door + side * 2.2 / (eave + 1), post = top({ x: at.x + Math.round(Math.cos(a) * (eave + 1)), z: at.z + Math.round(Math.sin(a) * (eave + 1)) });
    if (!post) continue;
    site.put(post.x, post.y, post.z, fence());
    site.put(post.x, post.y + 1, post.z, lantern(false));
    yield;
  }
}
/** Was in einem Fass liegt (Java: REALM_STORES). */
const stock = (x, y, z) => overworld().runCommand(`loot insert ${x} ${y} ${z} loot "chests/realm/stores"`);
const open = ({ x, y, z }) => overworld().getTopmostBlock({ x, z })?.y < y;
/** Ein Leinenzelt am Rand des Lagers, der Eingang zur Mitte hin. Gibt es dort keinen ebenen, freien Platz: keins. */
function tent(site, angle) {
  const c = Math.cos(angle), s = Math.sin(angle), [dx, dz, facing] = Math.abs(c) > Math.abs(s) ? (c > 0 ? [1, 0, "east"] : [-1, 0, "west"]) : s > 0 ? [0, 1, "south"] : [0, -1, "north"], foot = site.spot(angle, 10.6);
  const head = foot && top({ x: foot.x + dx, z: foot.z + dz });
  if (!head || head.y !== foot.y || ![foot, head].every(at => natural(at.id) && open(at) && yields(overworld().getBlock(at)))) return;
  const canvas = part => perm("kingdomsatwar:tent", { "minecraft:cardinal_direction": facing, "minecraft:multi_block_part": part });
  site.put(foot.x, foot.y, foot.z, canvas(0));
  site.put(head.x, head.y, head.z, canvas(1));
}
/** Ein Stapel Vorräte: ein Fass zwischen Heuballen. Fehlt das Fass, ist er verloren. */
function supplies(site, { x, y, z }) {
  const hay = () => perm("hay_block", { pillar_axis: "y", deprecated: 0 });
  site.put(x + 1, y, z, hay());
  site.put(x, y, z + 1, hay());
  site.put(x - 1, y, z, perm("spruce_stairs", { weirdo_direction: 0, upside_down_bit: false }));
  if (!site.put(x, y, z, perm("barrel", { facing_direction: 1 }))) return;
  site.put(x, y + 1, z, hay());
  site.war.supplies.push([x, y, z]);
  stock(x, y, z);
}
/** Schlägt das Lager auf und stellt die Wachen auf. `recruit(krieg, rolle, reich, stelle, ziel)` */
export function build(war, center, recruit) {
  const at = { x: center.x, y: center.y, z: center.z }, gate = Math.atan2(war.banner[2] - at.z, war.banner[0] - at.x);
  Object.assign(war, { camp: [at.x, at.y, at.z], supplies: [], building: true });
  const place = new Site(war, at);
  busy.add(war.id);
  job((function* () {
    try {
      yield* palisade(place, gate);
      yield* fire(place);
      // hinten die runden Zelte der Herren, je Verbündeter eins (der Anführer in der Mitte, im größten); an den Seiten die Leinenzelte der Leute
      const lords = war.allies.length;
      for (let i = 0; i < lords; i++) {
        const seat = i === 0 ? 0 : i % 2 === 1 ? (i + 1) / 2 : -i / 2, a = gate + Math.PI + seat * 1.02 - (lords % 2 === 0 ? 0.35 : 0);
        yield* pavilion(place, place.spot(a, 8.4), realmOf(war.allies[i]), i === 0 ? 3 : 2);
      }
      for (const side of [-1, 1]) for (let a = 0.62; a < 2.6; a += 0.3) {
        tent(place, gate + side * a);                                       // (wo ein Herrenzelt steht, ist kein Platz)
        yield;
      }
      for (let i = 0; i < 4; i++) {
        for (let attempt = 0; attempt < 14; attempt++) {
          // (nie auf dem Dach eines Zelts: lieber ein Stück weiter zum Tor hin)
          const a = gate + (i < 2 ? -1 : 1) * (0.8 + i % 2 * 0.85 - Math.floor(attempt / 2) * 0.1), spot = place.spot(a, attempt % 2 ? 7.4 : 6);
          const free = spot && [[0, 0], [1, 0], [0, 1], [-1, 0]].every(([dx, dz]) => {
            const here = top({ x: spot.x + dx, z: spot.z + dz });
            return here && natural(here.id) && open(here);
          });
          if (!free) continue;
          supplies(place, spot);
          break;
        }
        yield;
      }
      for (let i = 0; i < lords; i++) {
        const a = gate + (i - (lords - 1) * 0.5) * 0.5, pole = place.spot(a, 11);
        if (!pole) continue;
        for (let y = 0; y < 3; y++) place.put(pole.x, pole.y + y, pole.z, fence());
        flag(place, pole.x, pole.y + 3, pole.z, realmOf(war.allies[i]), gate);
        yield;
      }
    } catch (error) {
      report("Heerlager", error);
    } finally {
      store.touch();
    }
    yield* guards(war, gate, recruit);
    delete war.building;
    busy.delete(war.id);
    save();
  })(), "Heerlager");
}
/** Die Wachen: zwei am Tor, die anderen gehen um (nie auf einem Dach, im Feuer oder in einem Zelt). */
function* guards(war, gate, recruit) {
  const [cx, , cz] = war.camp, { d } = store.data[war.id] ?? { d: [] }, built = new Set(), roles = troop(realmOf(war.allies[0]), GUARDS, 2, lessonOf(war.player));
  for (let i = 0; i < d.length; i += 5) built.add(`${cx + d[i]},${cz + d[i + 2]}`);
  for (let i = 0; i < roles.length; i++) {
    let spot;
    for (let attempt = 0; attempt < 24 && !spot; attempt++) {
      const a = i < 3 ? gate + (i - 1) * 0.16 + (Math.random() - 0.5) * 0.02 * attempt : Math.random() * TAU, r = i < 3 ? 12 : 3.5 + Math.random() * 7.5;
      const x = cx + Math.round(Math.cos(a) * r), z = cz + Math.round(Math.sin(a) * r);
      if (!built.has(`${x},${z}`)) spot = ground(overworld(), x, z);
    }
    spot ??= top({ x: cx + Math.round(Math.cos(gate) * 12), z: cz + Math.round(Math.sin(gate) * 12) });
    if (spot) recruit(war, ROLES[roles[i]].mounted ? "halberdier" : roles[i], realmOf(war.allies[i % war.allies.length]), spot, [spot.x, spot.y, spot.z]);
    yield;
  }
}
/** Lager, an denen gerade gebaut wird. (Ging die Welt mittendrin zu, bleibt es, wie es ist: Nur die Wachen kommen noch.) */
const busy = new Set();
export function finish(war, recruit) {
  if (!war.building || busy.has(war.id) || !loaded(war.camp)) return;
  busy.add(war.id);
  job((function* () {
    if (!war.men.length) yield* guards(war, Math.atan2(war.banner[2] - war.camp[2], war.banner[0] - war.camp[0]), recruit);
    delete war.building;
    busy.delete(war.id);
    save();
  })(), "Heerlager");
}

// ------------------------------------------------------------------------------------------------ Vorräte, Abbruch
/** Sieht nach den Vorräten: Wie viele Stapel sind seit dem letzten Mal verloren gegangen? */
export function burnt(war) {
  let lost = 0;
  war.supplies = war.supplies.filter(at => {
    const [x, y, z] = at, block = loaded(at) ? overworld().getBlock({ x, y, z }) : undefined;
    if (!block || block.typeId === "minecraft:barrel") return true;
    lost++;
    particle(overworld(), "large_smoke", { x: x + 0.5, y: y + 1, z: z + 0.5 }, { count: 30, spread: { x: 0.5, y: 0.6, z: 0.5 }, speed: 0.03 });
    sound(overworld(), "random.fizz", { x, y, z }, { volume: 1, pitch: 0.7 });
    return false;
  });
  return lost;
}
/** Der Krieg ist vorbei: Das Lager wird abgebrochen, sobald niemand mehr in der Nähe ist. */
export function strike(war) {
  const own = store.data[war.id];
  if (own) {
    own.ruin = 1;
    store.touch();
  }
  delete war.camp;
  delete war.building;
  war.supplies = [];
}
/** Stellt das Land wieder her, wo gerade niemand hinsieht. Was jemand inzwischen verändert hat, bleibt. `atOnce`: gleich und überall (Proben). Gibt zurück, wie viele Blöcke noch fehlen. */
export function restore(atOnce = false) {
  let missing = 0;
  for (const [id, own] of Object.entries(store.data)) {
    if (!own.ruin) {
      if (!wars().some(war => war.id === id)) own.ruin = 1;                 // (sein Krieg ist schon vergessen)
      continue;
    }
    const { c, d, p } = own;
    if (!loaded(c) || !atOnce && near(middle(c), 40 + RADIUS).length) {
      missing += d.length / 5;
      continue;
    }
    for (let budget = atOnce ? Infinity : 160; budget > 0 && d.length; budget--) {
      const [dx, dy, dz, before, now] = d.splice(-5), block = overworld().getBlock({ x: c[0] + dx, y: c[1] + dy, z: c[2] + dz });
      if (block?.typeId === p[now][0]) block.setPermutation(perm(...p[before]));
    }
    missing += d.length / 5;
    if (!d.length) delete store.data[id];
    store.touch();
  }
  return missing;
}
every(100, () => void restore(), "Heerlager abbauen");
/** Die Blöcke des Lagers (für Proben: nur wie viele). */
export const blocksOf = war => (store.data[war.id]?.d.length ?? 0) / 5;
