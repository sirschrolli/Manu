// Heerhaufen: Liegt ein Spieler mit einem Reich im Krieg, schickt es alle paar Tage Krieger gegen seine Siedlung – aber nur, wenn er selbst dort ist. Sie
// sammeln sich auf der Seite, auf der ihre Burg liegt, stoßen ins Horn und ziehen zum Stadtbanner. Sind sie geschlagen, liegt ihre Kriegskasse im Lager; bewacht
// das Banner niemand mehr, plündern sie es und ziehen ab. Jeder Heerhaufen eines Reichs ist größer als der vorige; große kommen in Wellen (Handys!). Wer mitzieht, sagt muster.js; die
// großen, von mehreren Reichen geplanten Kriege stehen in plans/.
import { ItemStack, system, world } from "@minecraft/server";
import { emit } from "../../core/bus.js";
import { alive } from "../../core/combat.js";
import { gameTime } from "../../core/clock.js";
import { everyone } from "../../core/everyone.js";
import { sound, soundTo } from "../../core/fx.js";
import { book } from "../../core/store.js";
import { join, t, tell, title } from "../../core/text.js";
import { every } from "../../core/time.js";
import { search } from "../../core/walk.js";
import { worldOption } from "../../core/world_options.js";
import { ground as dry } from "../../story/ambush.js";
import { allTowns, dragonFoes, dragonsDefend, ownTownOf, townPlunder, townStore, townTier } from "../links.js";
import { everyFighter, fighterOf, roomFor } from "../fighter.js";
import { enemies } from "./lords.js";
import { lessonOf } from "./lessons.js";
import { bandSize, favourites, troop } from "./muster.js";
import { barColor, raidFactor, realmOf, seatOf, shortName } from "./realms.js";
import { atWar, isConquered, wars } from "./state.js";
import { LEND, threatOf } from "./threat.js";
import { hostileTo } from "../plans/common.js";
import { field, leads as leadsHimself, returned, throneOf } from "../reich/dynasty.js";
import { chores, falls, keep, muster, vanish } from "./warriors.js";
import { rules } from "../siege/impacts.js";

/** So viele Tage liegen mindestens zwischen zwei Heerhaufen desselben Reichs. */
const interval = worldOption("raidIntervalDays", { order: 60, value: 3, choices: [1, 2, 3, 4, 5, 7, 10, 14, 21, 30] });
const DAY = 24000, PRESENT = 96, MUSTER = 44, PLUNDER = 10, DEFEND = 18, QUIET = 300, GIVE_UP = 14400, RETREAT = 1000, SIGHT = 160;
export const MAX_BAND = 18, WAVE = 12;
/** feuds: { "Reich|Spieler": { last, count } }, raids: [{ id, realm, player, town, banner, muster, started, number, total, dead, waiting: [Rollen, geliehene als „Rolle|Reich“], quiet, home }] */
const store = book("kaw:raids", () => ({ feuds: {}, raids: [], next: 1 }));
export const raids = () => store.data.raids;
export const raidOn = town => raids().find(raid => raid.town === town.id);

/** Wer mitzieht: immer ein Hauptmann vorneweg; der Rest nach dem Geschmack des Reichs und nach dem, was es aus früheren Kämpfen gelernt hat. Sieben beim ersten Mal, dann immer mehr. */
export const band = (realm, number, tier, lesson, random) => troop(realm, bandSize(realm, number, tier, MAX_BAND), number, lesson, random);
/** Fürchten die Reiche den Spieler, leiht ihnen ein anderes ein paar Leute – in seinen eigenen Farben. */
function lent(realm, player, town) {
  const friends = hostileTo(player.id).filter(other => other.id !== realm.id);
  if (!friends.length || threatOf(player, town) < LEND) return [];
  const friend = friends[Math.floor(Math.random() * friends.length)], liked = favourites(friend);
  tell(player, "§c", t("war.kingdomsatwar.lent", shortName(friend), shortName(realm)));
  return [liked[0], liked[1 % liked.length], "footman", "archer"].map(role => `${role}|${friend.id}`);
}
/** Fester, trockener Boden in dieser Spalte – oder nichts. */
export function ground(dimension, x, z) {
  const found = dry(dimension, x, z);
  return found && { x: found.x + 0.5, y: found.y, z: found.z + 0.5 };
}
/** Wie weit kommt man von dort in Richtung Banner? (Auf einem Dach, einem Mast oder einer Felsnadel stünde der ganze Haufen fest – in Java geschieht genau das.) */
function leads(dimension, at, goal) {
  const job = search(dimension, at, goal, { limit: 300 });
  let step = job.next();
  while (!step.done) step = job.next();
  const { points, reached } = step.value, end = points[points.length - 1];
  return reached ? Infinity : end ? Math.hypot(end.x - at.x, end.z - at.z) : 0;
}
/** Der Sammelplatz: auf der Seite, auf der die Burg liegt. Höchstens vier Plätze werden auf einen Weg geprüft (gemessen: 13 bis 18 Tausendstelsekunden, nur beim Aufbruch). */
export function musterPoint(dimension, realm, [bx, , bz]) {
  const seat = seatOf(realm), base = Math.atan2(seat.z - bz, seat.x - bx);
  let tries = 4, best, most = 3;
  for (const off of [0, 0.35, -0.35, 0.7, -0.7, 1.2, -1.2, 1.8, -1.8, Math.PI]) {
    for (const far of [MUSTER, MUSTER * 0.75, MUSTER * 1.2]) {
      const at = ground(dimension, Math.round(bx + Math.cos(base + off) * far), Math.round(bz + Math.sin(base + off) * far));
      if (!at) continue;
      // (gesucht wird in seiner Höhe: Sonst zöge es die Suche auf den nächsten Hügel, wenn das Banner hoch oben hängt)
      const way = leads(dimension, at, { x: bx + 0.5, y: at.y, z: bz + 0.5 });
      if (way > 8) return at;
      if (way > most) [best, most] = [at, way];                           // unwegsam, aber besser als gar keiner
      if (!--tries) return best;
    }
  }
  return best;
}

/** Ein Heerhaufen zieht los. `town`: { id, banner, dim, name } */
export function march(realm, player, town, { roles } = {}) {
  const dimension = world.getDimension(town.dim), at = musterPoint(dimension, realm, town.banner);
  if (!at) return undefined;
  const id = `${realm.id}|${player.id}`, feud = (store.data.feuds[id] ??= { last: 0, count: 0 });
  feud.count++;
  feud.last = gameTime();
  const list = roles ?? [...band(realm, feud.count, townTier(town) ?? 0, lessonOf(player.id)), ...lent(realm, player, town)];
  if (leadsHimself(realm)) list.unshift("lord");                          // der Zurückgekehrte, der Erbe: Er führt sein Heer selbst an
  const raid = { id: `raid${store.data.next++}`, realm: realm.id, player: player.id, town: town.id, name: town.name, dim: town.dim, banner: town.banner, muster: [Math.floor(at.x), Math.floor(at.y), Math.floor(at.z)], started: gameTime(), number: feud.count,
    total: list.length, dead: 0, waiting: list, quiet: 0, led: list[0] === "lord" || undefined };
  raids().push(raid);
  wave(raid);
  store.touch();
  announce(raid, realm);
  dragonsDefend(dimension, player.id, { x: town.banner[0], y: town.banner[1], z: town.banner[2] }, GIVE_UP);
  return raid;
}
/** Schickt so viele los, wie die Gegend verträgt; die anderen kommen nach, sobald Platz ist. */
function wave(raid) {
  const dimension = world.getDimension(raid.dim), realm = realmOf(raid.realm), [x, y, z] = raid.muster;
  if (!dimension.isChunkLoaded({ x, y, z })) return;
  const n = Math.min(raid.waiting.length, WAVE, roomFor(dimension, { x, y, z }));
  for (let i = 0; i < n; i++) {
    // (daneben kann ein Dach, ein Mast, ein Abgrund sein: Dann lieber genau am Sammelplatz)
    const beside = ground(dimension, x + Math.floor(Math.random() * 7) - 3, z + Math.floor(Math.random() * 7) - 3), spot = beside && Math.abs(beside.y - y) <= 3 ? beside : { x: x + 0.5, y, z: z + 0.5 }, yaw = Math.atan2(spot.x - raid.banner[0], raid.banner[2] - spot.z) * 180 / Math.PI;
    const [role, other] = raid.waiting.shift().split("|");
    muster(dimension, role, other && realmOf(other) || realm, spot, { raid: raid.id, goal: raid.banner }, yaw);
  }
  if (n) store.touch();
}
function announce(raid, realm) {
  const [x, y, z] = raid.muster, [bx, , bz] = raid.banner;
  for (const player of everyone()) {
    if (player.id !== raid.player && (player.dimension.id !== raid.dim || Math.hypot(player.location.x - bx, player.location.z - bz) > SIGHT)) continue;
    title(player, join("§4§l", t("raid.kingdomsatwar.title")), join("§6", t("raid.kingdomsatwar.subtitle", shortName(realm), raid.total)), { stay: 60 });
    tell(player, "§c", t("raid.kingdomsatwar.start", shortName(realm), raid.name, raid.total));
    tell(player, "§e", t("raid.kingdomsatwar.hint"));
    soundTo(player, "event.raid.horn", { at: { x, y, z }, volume: 12, pitch: 0.9 });
  }
  emit("raid", { phase: "start", players: everyone().filter(p => p.id === raid.player) });
}

const present = raid => [...everyFighter()].filter(f => f.w?.raid === raid.id && f.entity.isValid && !f.yields);
const near = raid => everyone().filter(p => p.dimension.id === raid.dim && Math.hypot(p.location.x - raid.banner[0], p.location.z - raid.banner[2]) < SIGHT);
/** … und wem er gilt, der erfährt davon auch in der Ferne. */
const say = (raid, ...parts) => everyone().filter(p => p.dimension.id === raid.dim && (p.id === raid.player || near(raid).some(other => other.id === p.id))).forEach(p => tell(p, ...parts));
falls.push(f => {
  const raid = f.w.raid && raids().find(r => r.id === f.w.raid);
  if (!raid) return;
  raid.dead++;
  store.touch();
});
/** Verteidigt jemand das Banner: der Spieler, seine Leute? */
function defended(raid) {
  const [x, y, z] = raid.banner, close = p => Math.hypot(p.x - x, p.y - y, p.z - z) < DEFEND;
  return everyone().some(p => p.dimension.id === raid.dim && alive(p) && p.getGameMode() !== "Spectator" && close(p.location) && atWar(raid.realm, p.id))
    || [...everyFighter()].some(f => f.me && f.side.lord && f.entity.isValid && f.entity.dimension.id === raid.dim && close(f.entity.location) && atWar(raid.realm, f.side.lord));
}
/** Heerhaufen -> wer seine Leiste oben sieht. */
const shown = new Map();
/** Die Leiste oben (hero/hud): wie viele noch stehen, in der Farbe des Reichs, mit zehn Kerben. Wer sich vom Banner entfernt, bei dem verschwindet sie. */
function bar(raid, left) {
  const realm = realmOf(raid.realm), here = near(raid), before = shown.get(raid.id) ?? [];
  shown.set(raid.id, here.map(player => player.id));
  for (const player of everyone()) if (before.includes(player.id) && !here.includes(player)) emit("plain_bar", { player, source: raid.id });
  const content = [t(raid.home ? "raid.kingdomsatwar.bar.retreat" : "raid.kingdomsatwar.bar", shortName(realm), left, raid.total)];
  for (const player of here) emit("plain_bar", { player, source: raid.id, order: 5, content, color: barColor(realm), share: raid.total ? left / raid.total : 0, notches: 10 });
}
function end(raid, how) {
  store.data.raids = raids().filter(r => r !== raid);
  const realm = raid.led && realmOf(raid.realm);
  if (realm) returned(realm);
  store.touch();
  shown.delete(raid.id);
  for (const player of everyone()) emit("plain_bar", { player, source: raid.id });
  emit("raid", { phase: "end", won: how === "won", players: near(raid) });
}
function victory(raid, town) {
  const silver = 2 + raid.number * 2, goods = [["kingdomsatwar:silver_coin", Math.min(64, silver)], ["minecraft:iron_ingot", 2 + raid.number], ["minecraft:arrow", 8 + 4 * raid.number]], [x, y, z] = raid.banner;
  const left = town ? townStore(town, goods, { x, y, z }) ?? goods : goods, dimension = world.getDimension(raid.dim);
  for (const [id, n] of left) dimension.spawnItem(new ItemStack(id, n), { x: x + 0.5, y: y + 1, z: z + 0.5 });
  say(raid, "§a", t("raid.kingdomsatwar.victory", shortName(realmOf(raid.realm)), silver));
  for (const player of near(raid)) emit("feat", { player, id: "war/warband" });
  sound(dimension, "ui.toast.challenge_complete", { x, y, z });
  end(raid, "won");
}
function retreat(raid) {
  raid.home = gameTime();
  raid.waiting = [];
  store.touch();
  for (const f of present(raid)) {
    f.w.goal = raid.muster;
    f.target = undefined;
    keep(f);
  }
  say(raid, "§6", t("raid.kingdomsatwar.retreat", shortName(realmOf(raid.realm))));
}

every(20, () => {
  if (!raids().length) return;
  const now = gameTime();
  for (const raid of [...raids()]) {
    const realm = realmOf(raid.realm), town = allTowns().find(one => one.id === raid.town), here = present(raid), left = raid.total - raid.dead, [x, y, z] = raid.banner, awake = world.getDimension(raid.dim).isChunkLoaded({ x, y, z });
    if (!realm) {
      end(raid);
      continue;
    }
    if (left <= 0) {
      // (Fiel der letzte weit draußen, ist am Banner vielleicht nichts geladen: Die Kriegskasse wartet, bis wieder jemand dort ist. Was nicht mehr ins Lager passt, ließe sich
      // sonst nicht hinlegen – und der Rest käme jede Sekunde noch einmal)
      if (awake) victory(raid, town);
      else bar(raid, 0);
      continue;
    }
    if (!awake) {
      if (now - raid.started > GIVE_UP) end(raid);                        // niemand mehr da: Der Haufen zieht weiter
      continue;
    }
    bar(raid, left);
    if (!raid.home) {
      if (raid.waiting.length && here.length < Math.max(3, WAVE / 2)) wave(raid);
      if (now - raid.started > GIVE_UP || !town?.up) retreat(raid);         // (auch wenn es die Siedlung nicht mehr gibt)
      else if (here.some(f => Math.hypot(f.entity.location.x - x, f.entity.location.z - z) < PLUNDER) && !defended(raid)) {
        raid.quiet += 20;
        if (raid.quiet >= QUIET) {
          const taken = town ? townPlunder(town, 0.3) : 0;
          say(raid, "§4", t("raid.kingdomsatwar.plunder", shortName(realm), raid.name, taken));
          sound(world.getDimension(raid.dim), "entity.pillager.celebrate", { x, y, z }, { volume: 2, pitch: 0.8 });
          retreat(raid);
        }
      } else raid.quiet = 0;
      if (town) emit("town_alarm", { town });
      continue;
    }
    // Abzug: Wer am Sammelplatz ist (oder wenn die Zeit um ist), verschwindet
    const over = now - raid.home > RETREAT;
    for (const f of here) {
      const p = f.entity.location;
      if (!over && Math.hypot(p.x - raid.muster[0], p.z - raid.muster[2]) > 6) continue;
      raid.dead++;
      vanish(f);
    }
    if (over || raid.dead >= raid.total) {
      say(raid, "§7", t("raid.kingdomsatwar.gone", shortName(realm)));
      end(raid);
    }
  }
}, "Heerhaufen");

const { quarry, enlist } = field;
Object.assign(field, {
  /** Einer mehr: Lenker und Schütze eines Streitwagens. */
  enlist(id, f) {
    const raid = raids().find(one => one.id === id);
    if (!raid) return enlist(id, f);
    raid.total++;
    return store.touch();
  },
  start: march, against: raidOn, led: realm => raids().some(raid => raid.realm === realm.id && raid.led), quarry: id => raids().find(raid => raid.id === id)?.player ?? quarry(id),
  /** Er sinnt auf Rache: Sein Heer kommt, sobald der Spieler das nächste Mal daheim ist. */
  hurry(realm, player) {
    const feud = (store.data.feuds[`${realm.id}|${player}`] ??= { last: 0, count: 0 });
    feud.last = gameTime() - interval() * DAY * raidFactor(realm);
    store.touch();
  },
});

/** Siedlung -> wann wieder nach einem Sammelplatz gesucht wird (rings nur Wasser oder Dächer: Das ändert sich nicht alle fünf Sekunden) */
const seekAgain = new Map();
/**
 * Sein Heerhaufen ist längst vorbei: Die Siedlung lag verlassen da, oder er stand beim Abzug im Ungeladenen. Dann zieht auch er ab, sobald er wieder geladen ist –
 * sonst stünden die Leute jedes solchen Zugs für immer kämpfend in der Siedlung. (`raid` heißt bei einer Turmwache „patrol“, nur ein Heerhaufen trägt eine Nummer.)
 */
chores.push(f => {
  if (!/^raid\d/.test(f.w.raid ?? "") || raids().some(raid => raid.id === f.w.raid)) return false;
  vanish(f);
  return true;
});

// Ist es Zeit? Für jeden, der in seiner Siedlung ist und mit einem Reich im Krieg liegt
every(100, () => {
  if (rules().raids === false) return;
  for (const player of everyone()) {
    const town = ownTownOf(player.id);
    if (!town?.up || town.dim !== "minecraft:overworld" || player.dimension.id !== town.dim || raidOn(town) || field.planned(town.id) || Math.hypot(player.location.x - town.banner[0], player.location.z - town.banner[2]) > PRESENT) continue;
    const now = gameTime();
    let due;
    for (const id of wars(player.id)) {
      const realm = realmOf(id);
      if (!realm || isConquered(id) || throneOf(id).fate === "captive") continue;                                // (solange er ihren Herrscher gefangen hält, wagen sie nichts)
      const feud = (store.data.feuds[`${id}|${player.id}`] ??= { last: now, count: 0 });      // der erste kommt frühestens nach einer vollen Frist
      if (now - feud.last >= interval() * DAY * raidFactor(realm) && (!due || feud.last < due.last)) due = { realm, last: feud.last };
    }
    if (!due || system.currentTick < (seekAgain.get(town.id) ?? 0)) continue;
    if (march(due.realm, player, town)) return;
    seekAgain.set(town.id, system.currentTick + 1200);
  }
}, "Fehden");

// Die eigenen Drachen kämpfen gegen Krieger eines Reichs im Krieg und gegen das Heer eines Feindes
dragonFoes((owner, entity) => {
  const f = fighterOf(entity);
  if (!f) return false;
  return f.w ? !f.w.lord && atWar(f.w.r, owner) : !!f.side.lord && enemies(owner, f.side.lord);
});
