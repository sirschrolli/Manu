// Der Angelwettbewerb: alle acht Tage, drei Tage nach dem Dorffest, vom Morgen bis zum Sonnenuntergang, in jedem Dorf mit einem Fischer. Wer am Wasser
// des Dorfs den größten Fisch fängt, gewinnt den goldenen Pokal; der Fischer und zwei Nachbarn angeln mit. Regeln: Java fishing/FishingContest.
import { ItemStack, world } from "@minecraft/server";
import { answer, ask, emit, on } from "../core/bus.js";
import { give as coins, hand } from "../core/coins.js";
import { biomeOf, cold, desert, badlands, savanna } from "../craft/biomes.js";
import { everyone, everyoneIn } from "../core/everyone.js";
import { book } from "../core/store.js";
import { soundTo } from "../core/fx.js";
import { join, t, tell, title } from "../core/text.js";
import { every, guard, later } from "../core/time.js";
import { flat } from "../core/vec.js";
import { lookKeys } from "../core/body.js";
import { monthly, untilMonthly } from "../events/calendar.js";
import { find } from "./kinds.js";
import { rollSize } from "./pick.js";
import { fishName } from "./stack.js";

/** DAY: So viele Tage nach Vollmond; RADIUS: so weit vom Dorfplatz zählt ein Fang; REACH: so weit um einen Spieler laden die Dörfer dazu ein. */
export const DAY = 6, FROM = 1000, UNTIL = 12000, RADIUS = 80, REACH = 96;
const PRIZES = [["kingdomsatwar:gold_angler_trophy", 27], ["kingdomsatwar:silver_angler_trophy", 9], ["kingdomsatwar:bronze_angler_trophy", 4]];
const NAMES = ["Fischer Hein", "Nachbarin Grete", "Der alte Jost", "Müllers Lene", "Schmied Bodo", "Oma Trude"];
const POOLS = {
  cold: ["brook_trout", "brook_trout", "arctic_char", "arctic_char", "pike", "salmon", "salmon", "river_perch", "sturgeon"],
  hot: ["carp", "carp", "mudskipper", "piranha", "piranha", "river_perch", "carp", "pike", "arapaima"],
  mild: ["carp", "carp", "river_perch", "river_perch", "brook_trout", "brook_trout", "pike", "pike", "salmon", "sturgeon"],
};
/** Alles über den laufenden Tag: { day, told, contests: [{ x, y, z, name, rivals: [{ name, catches: [[Art, cm, Uhrzeit]] }], anglers: { Name: [Art, cm, Uhrzeit] } }] } */
const state = book("kaw:contest", () => ({ day: -1, told: false, contests: [] }));
let forced = false;
/** Nur für Proben und Spielleiter: Heute ist Wettbewerb. */
export function force(on_) {
  forced = on_;
  if (!on_) state.data.held = undefined;
}
// (`held`: Diesen Tag hat ein Spielleiter dazu gemacht. Es steht im Buch, damit auch nach einem Neustart noch jeder Fang zählt)
export const contestDay = day => forced || state.data.held === day || monthly(day, DAY);
export const openAt = (day, time) => contestDay(day) && time >= FROM && time < UNTIL;
/** … und hat ihn kein Spielleiter schon beendet? */
const running = () => openAt(world.getDay(), world.getTimeOfDay()) && state.data.closed !== world.getDay();
/** Wann das nächste Mal um den Pokal geangelt wird, in einem Satz (steht im Fischbuch). */
export function whenNext(day = world.getDay(), time = world.getTimeOfDay()) {
  const say = (name, ...args) => t(`command.kingdomsatwar.fishing_contest.${name}`, ...args), left = untilMonthly(DAY, day);
  if (contestDay(day)) return say(time < FROM ? "morning" : time < UNTIL ? "today" : "ended");
  return left === 1 ? say("tomorrow") : say("next", left);
}
answer("contest_when", () => whenNext());                                                             // (für den Kalender)
const where = contest => (contest.name ? t("message.kingdomsatwar.fishing_contest.in", contest.name) : t("message.kingdomsatwar.fishing_contest.village"));

/** Die Rangliste zur Uhrzeit: der größte Fisch zuerst, bei gleicher Größe der frühere: [Name, Art, cm, Uhrzeit, Spieler?] */
export function ranking(contest, time) {
  const all = Object.entries(contest.anglers).map(([name, entry]) => [name, ...entry, true]);
  for (const rival of contest.rivals) {
    const best = rival.catches.filter(c => c[2] <= time).reduce((a, b) => (!a || b[1] > a[1] ? b : a), undefined);
    if (best) all.push([rival.name, ...best, false]);
  }
  return all.sort((a, b) => b[2] - a[2] || a[3] - b[3]);
}

// ------------------------------------------------------------------------------------------- Dörfer
const isFisher = villager => (villager.typeId === "kingdomsatwar:villager" ? lookKeys(villager).some(key => key.startsWith("fisher")) : villager.getComponent("minecraft:variant")?.value === 2);
/** Jedes Dorf in der Nähe eines Spielers, in dem ein Fischer wohnt, eröffnet den Wettbewerb auf seinem Dorfplatz. */
function invite(player) {
  const { dimension, location } = player;
  if (state.data.contests.some(c => flat(c, location) < REACH / 2)) return;
  const near = ["kaw_villager", "villager"].flatMap(family => dimension.getEntities({ location, maxDistance: REACH, families: [family] }));
  for (const fisher of near.filter(isFisher)) {
    const square = ask("village_square", { dimension, at: fisher.location }) ?? fisher.location;
    if (!state.data.contests.some(c => flat(c, square) < RADIUS)) openContest(dimension, square, fisher, near.filter(v => flat(v.location, square) < RADIUS));
  }
}
export function openContest(dimension, at, fisher, near = []) {
  const biome = biomeOf(dimension, at), pool = POOLS[cold(biome) ? "cold" : desert(biome) || badlands(biome) || savanna(biome) ? "hot" : "mild"];          // (heiß ist es ab Temperatur 1: Dschungel und Sumpf sind milder)
  const people = [fisher, ...near.filter(v => v.id !== fisher?.id && v.nameTag)].slice(0, 3), names = [...NAMES].sort(() => Math.random() - 0.5);
  const rivals = Array.from({ length: 3 }, (_, i) => {
    const expert = i === 0;
    return {
      name: people[i]?.nameTag || (expert ? NAMES[0] : names.filter(n => n !== NAMES[0])[i]),
      catches: Array.from({ length: expert ? 4 : 2 + Math.floor(Math.random() * 2) }, () => {
        const fish = find(pool[Math.floor(Math.random() * pool.length)]);
        return [fish.id, rollSize(fish, expert && Math.random() < 0.66), FROM + 300 + Math.floor(Math.random() * (UNTIL - FROM - 600))];
      }),
    };
  });
  const name = String(ask("village_name", { dimension, at }, ""));                                  // die Siedlung kennt ihn
  const contest = { x: Math.round(at.x), y: Math.round(at.y), z: Math.round(at.z), name, rivals, anglers: {}, leader: "" };
  state.data.contests.push(contest);
  state.touch();
  return contest;
}

/** Eröffnet hier und jetzt einen Wettbewerb, auch ohne Fischer; `false`, wenn der Tag dafür zu spät ist. */
export function holdNow(player) {
  const day = world.getDay(), today = state.data;
  if (world.getTimeOfDay() < FROM || world.getTimeOfDay() >= UNTIL) return false;
  if (today.day !== day) Object.assign(today, { day, contests: [] });
  Object.assign(today, { told: true, closed: undefined, held: day });
  state.touch();
  if (!today.contests.some(c => flat(c, player.location) < RADIUS)) openContest(player.dimension, player.location);
  return true;
}

/** Beendet die Wettbewerbe von heute gleich, mit Siegerehrung; heute gibt es dann keinen mehr. */
export function endNow() {
  close();
  state.data.closed = world.getDay();
  hideStand([]);
}
/** Ehrt die Sieger aller offenen Wettbewerbe – jeden nur einmal: Erst sind sie aus dem Buch, dann gibt es die Pokale (ein Fehler dabei verteilte sie sonst alle fünf Sekunden neu). */
function close() {
  const over = state.data.contests;
  state.data.contests = [];
  state.touch();
  force(false);
  over.forEach(guard("Angelwettbewerb: Siegerehrung", contest => finish(contest)));
}

// ------------------------------------------------------------------------------------------- der Fang
export function enter(contest, player, id, cm, time) {
  const before = contest.anglers[player.name];
  if (before && before[1] >= cm) {
    const place = ranking(contest, time).findIndex(e => e[4] && e[0] === player.name) + 1;
    return tell(player, "§7", t("message.kingdomsatwar.fishing_contest.smaller", where(contest), fishName(before[0]), before[1], place));
  }
  contest.anglers[player.name] = [id, cm, time];
  state.touch();
  const list = ranking(contest, time), place = list.findIndex(e => e[4] && e[0] === player.name) + 1;
  tell(player, "§b", t(`message.kingdomsatwar.fishing_contest.${before ? "better" : "joined"}`, where(contest), fishName(id), cm, place, list.length));
  if (place === 1 && contest.leader !== `@${player.name}`) {
    tell(player, "§6§l", t("message.kingdomsatwar.fishing_contest.you_lead", where(contest)));
    player.playSound("random.levelup", { volume: 0.6, pitch: 1.4 });
    for (const other of audience(contest)) if (other.id !== player.id) tellLead(other, contest, list[0]);
  }
  if (place === 1) contest.leader = `@${player.name}`;
  showStand(contest, time);
  return undefined;
}
const audience = contest => everyoneIn("minecraft:overworld").filter(p => flat(p.location, contest) <= RADIUS);
const tellLead = (player, contest, [name, id, cm]) => tell(player, "§e", t("message.kingdomsatwar.fishing_contest.leads", name, fishName(id), cm, where(contest)));

/** Übernimmt einer aus dem Dorf die Führung, erfahren es alle am Wasser. `leader`: „@Spieler“ oder der Fang des Dorfbewohners. */
function neighbours(contest, time) {
  const lead = ranking(contest, time)[0], key = lead?.slice(0, 3).join("|");
  if (!lead || lead[4] || contest.leader === key) return;
  contest.leader = key;
  state.touch();
  for (const player of audience(contest)) tellLead(player, contest, lead);
}

const LINE = "angelwettbewerb", HOUR = 1200;
/** Wer die Zeile mit dem Stand gerade sieht. */
const watching = new Set();
/** Über der Schnellleiste steht für alle am Wasser: das Dorf, wer vorn liegt und wie lange es noch geht. */
function showStand(contest, time) {
  const lead = ranking(contest, time)[0], left = Math.max(1, Math.ceil((UNTIL - time) / HOUR));
  const content = ["§b", t("bossbar.kingdomsatwar.fishing_contest", where(contest)), "§f", lead ? t("bossbar.kingdomsatwar.fishing_contest.lead", lead[0], fishName(lead[1]), lead[2]) : t("bossbar.kingdomsatwar.fishing_contest.none"), "§7", t("kaw.contest.left", left)];
  for (const player of audience(contest)) {
    watching.add(player.id);
    emit("hud_line", { player, source: LINE, order: 45, content });
  }
}
/** Nimmt die Zeile allen weg, die nicht (mehr) an einem dieser Wasser sind. */
function hideStand(open) {
  if (!watching.size) return;
  for (const player of everyone()) {
    if (!watching.has(player.id) || (player.dimension.id === "minecraft:overworld" && open.some(c => flat(player.location, c) <= RADIUS))) continue;
    watching.delete(player.id);
    emit("hud_line", { player, source: LINE });
  }
}
world.afterEvents.playerLeave.subscribe(({ playerId }) => watching.delete(playerId));

on("fish_caught", ({ player, id, length, at, dimension }) => {
  if (dimension.id !== "minecraft:overworld" || !running()) return;
  invite(player);
  const contest = state.data.contests.filter(c => flat(c, at) <= RADIUS).sort((a, b) => flat(a, at) - flat(b, at))[0];
  if (contest) enter(contest, player, id, length, world.getTimeOfDay());
});

// ------------------------------------------------------------------------------------------- der Tag
/** Der Pokal, beschriftet mit dem Wettbewerb und dem Fang. */
export function trophy(place, contest, [name, id, cm]) {
  const stack = new ItemStack(PRIZES[place][0]);
  stack.setLore([join("§7", t("lore.kingdomsatwar.angler_trophy.contest", where(contest))), join("§7", t("lore.kingdomsatwar.angler_trophy.catch", name, fishName(id), cm))]);
  return stack;
}
export function finish(contest) {
  const list = ranking(contest, UNTIL);
  if (!Object.keys(contest.anglers).length) return;                                                  // ohne Teilnehmer keine Siegerehrung
  // Es hört sie, wer am Wasser ist und wer mitgeangelt hat, gleich wo er jetzt steht
  for (const player of new Set([...audience(contest), ...everyone().filter(p => contest.anglers[p.name])])) {
    tell(player, "§3§l", t("message.kingdomsatwar.fishing_contest.over", where(contest)));
    list.slice(0, 3).forEach((e, i) => tell(player, ["§6", "§f", "§e"][i], t("message.kingdomsatwar.fishing_contest.rank", i + 1, e[0], fishName(e[1]), e[2])));
  }
  for (const player of everyone()) {
    const place = list.findIndex(e => e[4] && e[0] === player.name);
    if (place < 0) continue;
    const entry = list[place];
    if (place > 2) {
      tell(player, "§7", t("message.kingdomsatwar.fishing_contest.placed", place + 1, list.length));
      continue;
    }
    title(player, join(["§6", "§f", "§e"][place], t(`title.kingdomsatwar.fishing_contest.place.${place + 1}`)), t("title.kingdomsatwar.fishing_contest.catch", where(contest), fishName(entry[1]), entry[2]));
    hand(player, trophy(place, contest, entry));
    coins(player, PRIZES[place][1], "fishing_contest");
    if (place === 0) {
      soundTo(player, "UI_TOAST_CHALLENGE_COMPLETE", { volume: 0.9 });
      // (Den Festklang der Java-Fassung kennt Bedrock nicht: Für den Sieger läuten dazu vier Glocken hinauf)
      [1, 1.26, 1.5, 2].forEach((pitch, i) => later(2 + i * 4, () => soundTo(player, "NOTE_BLOCK_BELL", { volume: 0.9, pitch }), "Angelwettbewerb"));
    } else player.playSound("random.levelup", { volume: 0.9 });
    emit("contest_placed", { player, place: place + 1, id: entry[1], length: entry[2] });
  }
}

const announce = player => tell(player, "§b", t("message.kingdomsatwar.fishing_contest.today", t("message.kingdomsatwar.fishing_contest.name")));
// Wer erst im Lauf des Tages dazukommt, erfährt es beim Betreten der Welt
world.afterEvents.playerSpawn.subscribe(guard("Angelwettbewerb: Ansage", ({ player, initialSpawn }) => {
  if (initialSpawn && state.data.told && state.data.day === world.getDay() && running()) later(100, () => player.isValid && running() && announce(player), "Angelwettbewerb: Ansage");
}));

every(100, () => {
  const day = world.getDay(), time = world.getTimeOfDay(), today = state.data;
  if (today.contests.length && (today.day !== day || time >= UNTIL)) close();
  hideStand(today.contests);
  if (!running()) return;
  if (today.day !== day) {
    Object.assign(today, { day, told: false, contests: [] });
    state.touch();
  }
  const players = everyoneIn("minecraft:overworld");
  if (!today.told && players.length) {
    today.told = true;
    state.touch();
    players.forEach(announce);
  }
  players.forEach(invite);
  for (const contest of today.contests) {
    neighbours(contest, time);
    showStand(contest, time);
  }
}, "Angelwettbewerb");
export const contests = () => state.data.contests;
