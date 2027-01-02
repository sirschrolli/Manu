// Allein oder gemeinsam (wie `Lobby` in Java): Wer eine frische Welt als Erster betritt, wird gefragt, wie er spielen will. „Allein“ legt gleich
// los; „gemeinsam“ öffnet den Warteraum: ein Lagerfeuer am Anfang der Welt, um das alle sitzen, die dazukommen. Dort sieht man, wer da und wer
// bereit ist, und der Gastgeber startet für alle zugleich – drei, zwei, eins, dann gehören alle zu einer Gruppe, und das Intro läuft bei allen im
// selben Augenblick los. Solange jemand wartet, geschieht ihm nichts; wartet die ganze Welt, stehen auch die Uhr und die Monster still.
//
//   ask("waiting", { player })      steht er vor der Frage, im Warteraum oder sieht er das Intro? Wer dann etwas sagen will, wartet damit.
import { BlockPermutation, CommandPermissionLevel, InputPermissionCategory as Input, system, world } from "@minecraft/server";
import { uiManager } from "@minecraft/server-ui";
import { ART, board, pictured } from "../core/board.js";
import { answer, on } from "../core/bus.js";
import { onDamage } from "../core/damage.js";
import { everyone } from "../core/everyone.js";
import { soundTo } from "../core/fx.js";
import { confirm, form, list, windowOpen } from "../core/menu.js";
import { mark, only, raise } from "../core/screen.js";
import { book } from "../core/store.js";
import { join, lines, mute, t, tell, title } from "../core/text.js";
import { every, guard, later, soon, wait } from "../core/time.js";
import { clearing, ground } from "./ambush.js";
import { setting } from "./chronicle.js";
import { gather } from "./group.js";
import * as icons from "./icons.js";
import { play, seen, watching } from "./intro/index.js";
import { has } from "./state.js";

export const COUNTDOWN = 3;
/** stage: 0 neu, 1 gefragt, 2 begonnen; held: was wir an der Welt angehalten haben (endet das Spiel mittendrin, läuft sie beim nächsten Mal weiter);
 *  camp: was dort stand, wo jetzt Feuer und Stämme des Warteraums sind: [[x, y, z, Kennung, Zustände] …] (auch das kommt beim nächsten Mal in Ordnung) */
const start = book("kaw:start", () => ({ v: 1, stage: 0, held: null }));
const NEW = 0, ASKED = 1, BEGUN = 2;
const lobby = (key, ...args) => t(`gui.kingdomsatwar.lobby.${key}`, ...args);
const first = (key, ...args) => t(`gui.kingdomsatwar.start.${key}`, ...args);

/** Wer gerade vor der Frage oder im Warteraum steht. */
const waiting = new Set();
let question;         // { id: Kennung des Gefragten, since }
let room;             // { host, players: Map(Kennung -> bereit), intro, countdown, fire, seats, version, angle }
/** In den Proben fragt niemand (tests/lib/probe.js schaltet es ab). */
let asks = true;
export const skipStart = (skip = true) => void (asks = !skip);
export const startSkipped = () => !asks;

export const waits = player => waiting.has(player?.id);
/** Wer die Welt wirklich betreten hat. Solange jemand noch lädt, steht er vielleicht schon in der Liste der Spieler, sieht aber nichts: Bekäme er da schon
 *  Chronik und Begrüßung, hielte ihn `arrive` gleich darauf für einen alten Bekannten – ohne Frage und ohne Intro. */
const present = new Set(), loading = new Map();
const MINUTE = 120;
answer("waiting", ({ player }) => waits(player) || watching(player) || (player && !present.has(player.id) && !!online(player.id)) || undefined);
const online = id => everyone().find(player => player.isValid && player.id === id);

// ------------------------------------------------------------------------------------------------------------------ Die Welt hält an
function pause() {
  if (start.data.held) return;
  const { gameRules: rules } = world;
  start.data.held = { cycle: rules.doDayLightCycle, spawning: rules.doMobSpawning, time: world.getAbsoluteTime() };
  start.touch();
  rules.doDayLightCycle = false;
  rules.doMobSpawning = false;
}
/** … und läuft weiter, von dem Stand an, bei dem das Warten begann (`back`). */
function resume(back = true) {
  const { held } = start.data;
  if (!held) return;
  start.data.held = null;
  start.touch();
  world.gameRules.doDayLightCycle = held.cycle;
  world.gameRules.doMobSpawning = held.spawning;
  if (back) world.setAbsoluteTime(held.time);
}
world.afterEvents.worldLoad.subscribe(guard("Start", () => resume()));

const FROZEN = [Input.LateralMovement, Input.Jump, Input.Mount];          // (nicht „Movement“: Darin steckt auch das Ducken, das den Warteraum und das Intro steuert)
function hold(player) {
  if (waiting.has(player.id)) return;
  waiting.add(player.id);
  for (const what of FROZEN) player.inputPermissions.setPermissionCategory(what, false);
  // so lange redet niemand dazwischen, und am Bildrand steht nur unsere Karte
  mute(player);
  only(player, ["kaw:karte", "kaw:titel"]);
}
function release(player) {
  waiting.delete(player.id);
  mute(player, false);
  if (!player.isValid) return;
  only(player);
  for (const what of FROZEN) player.inputPermissions.setPermissionCategory(what, true);
}
// Vor der Frage, im Warteraum und beim Intro geschieht niemandem etwas
onDamage("Warteraum", 0, hit => {
  if (hit.target?.typeId === "minecraft:player" && hit.cause !== "selfDestruct" && (waits(hit.target) || watching(hit.target))) hit.cancel = true;
});

// ------------------------------------------------------------------------------------------------------------------ Betreten
export function arrive(player) {
  if (room) return enter(player);
  if (question && question.id !== player.id && online(question.id)) {
    // jemand kommt dazu, während der Erste noch überlegt: Damit ist die Frage beantwortet
    open(online(question.id));
    return enter(player);
  }
  if (!asks) return undefined;
  if (start.data.stage < BEGUN && has(player, "chronicle_given")) begun();       // eine Welt aus der Zeit vor dieser Frage
  // (Auf einem Realm kommen oft mehrere fast zugleich: Wer noch lädt oder im selben Augenblick ankommt, spielt noch nicht. Der Erste wird trotzdem gefragt, und
  // die anderen finden ihn am Feuer.)
  if (start.data.stage < BEGUN && !everyone().some(other => other.id !== player.id && plays(other))) return ask(player);
  // wer später dazukommt, spielt einfach mit – und sieht das Intro für sich
  if (!seen(player) && !has(player, "chronicle_given")) play([player]);
  return undefined;
}
/** Hat er in dieser Welt schon losgelegt? */
const plays = other => other.isValid && present.has(other.id) && (seen(other) || has(other, "chronicle_given"));
function begun() {
  start.data.stage = BEGUN;
  start.touch();
}

let ready = false;                     // der Held hat die Art der Welt geklärt (oder fragt gar nicht danach)
on("world_ready", () => (ready = true));
/** So lange (Ticks) wartet die Frage darauf, dass andere Fenster sich melden. */
const PATIENCE = 40;

export function ask(player) {
  question = { id: player.id, since: system.currentTick };
  start.data.stage = Math.max(start.data.stage, ASKED);
  start.touch();
  hold(player);
  pause();
  asking(player, question);
}
async function asking(player, mine) {
  for (let i = 0; i < 40 && !ready && system.currentTick - mine.since < PATIENCE; i++) await wait(5);
  for (let tries = 0; question === mine && player.isValid;) {
    if (windowOpen(player)) {                            // (eine andere Frage steht noch: das zählt nicht als weggetippt)
      await wait(10);
      continue;
    }
    if (tries++ > 5) return void alone(player);         // sechsmal weggetippt: Dann eben gleich los
    const single = () => question === mine && alone(player), together = () => question === mine && open(player);
    // mit Maus oder Controller wie in Java: zwei große Bildkarten vor der Welt (gemalt in tools/kaw/boards_start.py)
    if (pictured(player)) await board(player, "start", { title: first("title"), focus: "allein", slots: { allein: { text: " ", run: single }, gemeinsam: { text: " ", run: together } } });
    else await list(player, {
      title: first("title"),
      body: t("kaw.start.body"), cards: true,
      entries: [
        { text: join("§l", first("alone")), info: t("kaw.start.alone"), icon: "textures/kaw/gui/story_alone", card: "textures/kaw/gui/karten/allein", run: single },
        { text: join("§l", first("together")), info: t("kaw.start.together"), icon: "textures/kaw/gui/story_group", card: "textures/kaw/gui/karten/gemeinsam", run: together },
      ],
    });
    await wait(10);
  }
}

/** Einer legt allein los – nach der Frage oder doch noch aus dem Warteraum. */
export function alone(player) {
  question = undefined;
  if (room) close();
  begun();
  launch([player], !seen(player));
}

/** „Intro ansehen“ in den Einstellungen der Chronik. Ist sonst niemand da, erzählt auch der Himmel wieder mit. */
setting({ text: t("kaw.intro.watch"), icon: "textures/kaw/gui/story_intro", run: async player => {
  const no = why => tell(player, "§c", t(`kaw.intro.watch.${why}`));
  if (player.dimension.id !== "minecraft:overworld") return no("where");
  if (player.dimension.getEntities({ families: ["monster"], location: player.location, maxDistance: 20, closest: 1 }).length) return no("danger");
  if (!await confirm(player, { title: t("kaw.intro.watch"), body: t("kaw.intro.watch.sure"), yes: t("kaw.intro.watch"), no: t("kaw.story.back") })) return undefined;
  const staged = everyone().filter(other => other.isValid).length === 1;
  if (staged) pause();
  return play([player], { staged, done: () => staged && resume() });
} });

/** Los: das Intro für alle zugleich (oder gleich ins Spiel), danach läuft die Welt weiter. */
function launch(players, intro) {
  const there = players.filter(player => player.isValid);
  const done = () => {
    resume();
    for (const player of there) release(player);
  };
  if (!intro || !there.length) return done();
  return play(there, { staged: true, done });
}

// ------------------------------------------------------------------------------------------------------------------ Der Warteraum
const FIRE = "minecraft:campfire", LOG = "minecraft:spruce_log", CIRCLE = 3.4;

function open(host) {
  question = undefined;
  room = { host: host.id, players: new Map(), intro: undefined, countdown: -1, fire: undefined, version: 0, angle: Math.random() * 360 };
  pause();
  light(host);
  enter(host);
}

/** Das Lagerfeuer am Anfang der Welt: Feuer und ein paar Stämme zum Sitzen, auf einem ebenen Platz. */
function light(host) {
  const { dimension, location: at } = host;
  const place = dimension.id === "minecraft:overworld" ? clearing(dimension, at.x, at.z, 4, 24) : undefined;
  if (!place) return;
  room.fire = { ...place, dimension };
  const camp = (start.data.camp ??= []);
  const put = (x, y, z, id, states) => {
    const block = dimension.getBlock({ x, y, z });
    if (!block || !(block.isAir || /grass|fern|flower|poppy|dandelion|snow_layer|tulip|daisy|orchid|bluet|allium/.test(block.typeId) && !/block/.test(block.typeId))) return;
    camp.push([x, y, z, block.typeId, block.permutation.getAllStates()]);
    block.setType(id);
    if (states) {
      let { permutation } = block;
      for (const [name, value] of Object.entries(states)) permutation = permutation.withState(name, value);
      block.setPermutation(permutation);
    }
  };
  put(place.x, place.y, place.z, FIRE);
  for (const [dx, dz, axis] of [[3, 0, "z"], [-3, 0, "z"], [0, 3, "x"], [0, -3, "x"]]) {
    for (const side of [-1, 0, 1]) {
      const x = place.x + dx + (axis === "x" ? side : 0), z = place.z + dz + (axis === "z" ? side : 0), floor = ground(dimension, x, z);
      if (floor && Math.abs(floor.y - place.y) <= 1) put(x, floor.y, z, LOG, { pillar_axis: axis });
    }
  }
  start.touch();
}
/** Feuer und Stämme weg, und was vorher dort stand, wieder hin. Was gerade nicht geladen ist, kommt an die Reihe, sobald wieder jemand dort ist – auch nach einem Neustart. */
function tidy() {
  const { camp } = start.data;
  if (!camp || room) return;
  const dimension = world.getDimension("overworld"), left = camp.filter(([x, y, z, id, states]) => {
    const block = dimension.isChunkLoaded({ x, y, z }) ? dimension.getBlock({ x, y, z }) : undefined;
    if (!block) return true;
    if ([FIRE, LOG].includes(block.typeId)) block.setPermutation(BlockPermutation.resolve(id, states));
    return false;
  });
  if (left.length === camp.length) return;
  if (left.length) start.data.camp = left;
  else delete start.data.camp;
  start.touch();
}
function close() {
  if (!room) return;
  for (const id of room.players.keys()) {
    const player = online(id);
    if (!player) continue;
    clearCard(player);
    player.playAnimation("animation.kaw.start.stand", { controller: "kaw_start", blendOutTime: 0.2 });
    player.camera.clear();
  }
  room = undefined;
  tidy();
}

const members = () => [...room.players.keys()].map(online).filter(Boolean);
const number = () => members().filter(player => room.players.get(player.id)).length;

export function enter(player) {
  hold(player);
  if (question?.id === player.id) question = undefined;
  room.players.set(player.id, player.id === room.host);
  // Wer die Welt verwaltet, führt auch den Warteraum – selbst wenn andere vor ihm da waren
  const host = online(room.host);
  if (runs(player) && room.host !== player.id && room.countdown < 0 && !(host && runs(host))) {
    room.players.set(room.host, false);
    lead(player);
  }
  if (room.players.size > 1) note(join("§e", t("multiplayer.player.joined", player.name)));
  seat();
  changed();
  screen(player, room);
  // die Karte des Erzählers räumt beim Betreten auf; danach steht hier unsere
  later(30, () => room?.players.has(player.id) && player.isValid && card(player), "Warteraum");
}

const runs = player => player.commandPermissionLevel >= CommandPermissionLevel.GameDirectors;
/** Von jetzt an führt er den Warteraum, und alle dort erfahren es. */
function lead(next) {
  room.host = next.id;
  room.players.set(next.id, true);
  for (const player of members()) tell(player, "§6", t("lobby.kingdomsatwar.new_host", next.name));
}

/** Alle sitzen im Kreis ums Feuer und sehen hinein. */
function seat() {
  if (!room?.fire) return;
  const here = members(), { fire } = room;
  here.forEach((player, i) => {
    const a = (i / Math.max(4, here.length)) * Math.PI * 2 + Math.PI / 4;
    const at = { x: fire.x + 0.5 + Math.cos(a) * CIRCLE, z: fire.z + 0.5 + Math.sin(a) * CIRCLE };
    const y = ground(fire.dimension, at.x, at.z)?.y ?? fire.y;
    player.teleport({ ...at, y: Math.abs(y - fire.y) <= 2 ? y : fire.y }, { dimension: fire.dimension, facingLocation: { x: fire.x + 0.5, y: fire.y + 1, z: fire.z + 0.5 } });
    player.playAnimation("animation.kaw.start.sit", { controller: "kaw_start", blendOutTime: 0.3 });
  });
}

/** Wer gerade das Fenster des Warteraums offen hat (fremde bleiben stehen: Der Gastgeber wählt vielleicht noch die Art der Welt). */
const looking = new Set();
/** Etwas ist anders: Alle sehen den neuen Stand (ihre Fenster gehen neu auf). */
function changed() {
  room.version++;
  for (const player of members()) {
    card(player);
    if (looking.has(player.id)) guard("Warteraum", () => uiManager.closeAllForms(player))();
  }
}
function card(player) {
  const all = members().length;
  raise(player, "kaw:karte", ["§r", lobby("title"), "\n§r", all > 1 ? lobby("count", number(), all) : lobby("alone_here"), "\n§r", lobby("safe")]);
}
const clearCard = player => mark(player, "kaw:karte", "");

const introWanted = () => room.intro ?? members().some(player => !seen(player));

function roomBody(player) {
  const rows = members().map(other => {
    const done = room.players.get(other.id);
    return join(done ? `${icons.DONE} §f` : `${icons.OPEN} §7`, other.name, ...(other.id === room.host ? [" §6(", lobby("host"), ")"] : [" §8– ", lobby(done ? "is_ready" : "is_waiting")]), "§r");
  });
  return lines(...rows, "", join("§7", lobby("safe"), "§r"), ...(player.id === room.host && rows.length === 1 ? ["", join("§7", t("kaw.start.invite"), "§r")] : []));
}

function turnIntro() {
  room.intro = !introWanted();
  changed();
}
function turnReady(player) {
  room.players.set(player.id, !room.players.get(player.id));
  soundTo(player, "SoundEvents.NOTE_BLOCK_CHIME", { volume: 0.7, pitch: room.players.get(player.id) ? 1.2 : 0.8 });
  changed();
}

function roomWindow(player) {
  if (pictured(player)) return roomBoard(player);
  const hosts = player.id === room.host, mine = room;
  const still = fn => () => (room === mine && room.countdown < 0 ? fn() : undefined);
  const toggle = { text: lobby("intro"), info: t(introWanted() ? "kaw.start.on" : "kaw.start.off"), icon: "textures/kaw/gui/story_intro" };
  return list(player, {
    title: lobby("title"),
    body: roomBody(player),
    entries: hosts ? [
      { text: join("§l§2", lobby("start")), icon: "textures/kaw/gui/story_group", run: still(() => go(player)) },
      { ...toggle, run: still(turnIntro) },
      ...(members().length === 1 ? [{ text: lobby("alone"), icon: "textures/kaw/gui/story_alone", run: still(() => alone(player)) }] : []),
    ] : [
      { text: join("§l", room.players.get(player.id) ? lobby("unready") : join("§2", lobby("ready"))), icon: "textures/kaw/gui/story_group", run: still(() => turnReady(player)) },
      { text: join("§8", lobby("intro"), ": ", t(introWanted() ? "kaw.start.on" : "kaw.start.off")), info: t("gui.kingdomsatwar.lobby.intro.host"), run: () => undefined },
    ],
  });
}

/** So viele stehen am Feuer, so viele Zeilen passen in das Feld mit den Nachrichten (so viele Buchstaben in eine), so lang darf ein Name darunter sein, so lange gilt „Trotzdem starten?“ (Ticks) */
const SEATS = 8, LINES = 7, WIDTH = 42, NAME = 10, SURE = 120;
/** Eine Zeile für alle im Warteraum; was oben nicht mehr hineinpasst, fällt heraus. */
function note(text, long = 1) {
  const said = (room.said ??= []);
  said.push({ text, long: Math.ceil(long / WIDTH) });
  while (said.length > 1 && said.reduce((sum, one) => sum + one.long, 0) > LINES) said.shift();
}
/** Er schreibt den anderen etwas. Wer das gezeichnete Fenster nicht hat, liest es im Chat. */
async function write(player, mine) {
  looking.delete(player.id);                                                 // (solange er schreibt, nimmt ihm niemand das Feld weg)
  const values = await form(player, { title: lobby("title"), fields: [{ type: "text", label: lobby("write") }], submit: t("kaw.group.chat.send") });
  if (room !== mine || mine.countdown >= 0 || !player.isValid) return undefined;
  const text = String(values?.[0] ?? "").replace(/§./g, "").trim().slice(0, 100);
  if (text) {
    note(join("§7", player.name, ":§r ", text), player.name.length + 2 + text.length);
    for (const other of members()) if (!pictured(other)) tell(other, "§7", player.name, ": §f", text);
    changed();
  }
  looking.add(player.id);
  return roomWindow(player);
}
/** Der Warteraum, wie er in Java aussieht (client/group/LobbyScreen.java, gemalt in tools/kaw/boards_start.py): alle am Feuer, links, was gesagt wurde, rechts, was man tun kann. Wie andere
 *  aussehen, erfährt ein Fenster in Bedrock nicht: Er selbst steht in seiner Haut da, für die anderen stehen Leute aus der Mod. */
function roomBoard(player) {
  const mine = room, hosts = player.id === mine.host, here = members(), count = number(), waits = here.length - count, unsure = hosts && waits > 0 && mine.sure > system.currentTick;
  const still = fn => () => (room === mine && mine.countdown < 0 ? fn() : undefined);
  const slots = {
    bereite: here.length === 1 ? lobby("alone_here") : !waits ? join("§a", lobby("all_ready")) : unsure ? join("§6", lobby("not_all", waits)) : lobby("count", count, here.length),
    wie: t("kaw.start.invite"), gesagt: mine.said?.length ? lines(...mine.said.map(({ text }) => text)) : join("§8", lobby("quiet")), schreiben: { text: " ", run: still(() => write(player, mine)) },
    weitere: here.length > SEATS && lobby("more", here.length - SEATS), intro: { text: hosts ? "" : lobby("intro.host"), look: introWanted() ? 3 : 0, run: hosts ? still(turnIntro) : undefined },
    ...(hosts ? {
      // (wie in Java: Fehlt noch jemand, heißt der Knopf erst einmal „Trotzdem starten?“)
      [unsure ? "trotzdem" : "starten"]: { run: still(() => {
        if (unsure || number() === members().length) return go(player, true);
        mine.sure = system.currentTick + SURE;
        return roomWindow(player);
      }) },
      allein: { text: lobby(here.length > 1 ? "alone.company" : "alone.hint"), run: here.length === 1 ? still(() => alone(player)) : undefined },
    } : { [mine.players.get(player.id) ? "doch_nicht" : "bereit"]: { run: still(() => turnReady(player)) } }),
  };
  here.slice(0, SEATS).forEach((other, i) => {
    const done = mine.players.get(other.id), host = other.id === mine.host, own = other.id === player.id, name = other.name.length > NAME ? `${other.name.slice(0, NAME - 1)}…` : other.name;
    Object.assign(slots, {
      [`platz${i}`]: { text: "", icon: own ? undefined : `${ART}figur_${i}`, look: done ? 3 : 0 }, [`ich${i}`]: own && " ", [`name${i}`]: join(host ? `§f${icons.CROWN}§r` : "", own ? "§e" : "", name),
      [`stand${i}`]: host ? join("§6", lobby("host")) : done ? join("§a", lobby("is_ready")) : lobby("is_waiting.short"),
    });
  });
  return board(player, "warteraum", { title: lobby("title"), slots, focus: hosts ? "starten" : "bereit" });
}
async function screen(player, mine) {
  while (room === mine && player.isValid && room.players.has(player.id)) {
    const { version } = room;
    if (!windowOpen(player) && room.countdown < 0) {
      looking.add(player.id);
      await roomWindow(player).finally(() => looking.delete(player.id));
    }
    // selbst geschlossen? Dann darf man eine Weile nur ins Feuer sehen
    for (let i = 0; i < (room === mine && room.version === version ? 16 : 1); i++) {
      await wait(5);
      if (room !== mine || room.version !== version || player.isValid && player.isSneaking) break;
    }
  }
}

/** `sure`: Er hat schon gesagt, dass er nicht auf alle warten will. */
async function go(host, sure = false) {
  const mine = room, missing = members().filter(player => !room.players.get(player.id));
  if (missing.length && !sure) {
    const yes = await confirm(host, { title: lobby("start.sure"), body: lobby("not_all", missing.map(player => player.name).join(", ")), yes: lobby("start"), no: t("kaw.story.back") });
    if (!yes || room !== mine || room.countdown >= 0) return;
  }
  room.countdown = COUNTDOWN;
  changed();
  count(mine);
}
async function count(mine) {
  while (room === mine && room.countdown > 0) {
    for (const player of members()) {
      title(player, `§6§l${room.countdown}`, lobby("soon"), { fadeIn: 2, stay: 14, fadeOut: 4, loud: true });
      soundTo(player, "SoundEvents.NOTE_BLOCK_PLING", { volume: 0.8, pitch: 0.7 + (COUNTDOWN - room.countdown) * 0.15 });
    }
    room.countdown--;
    await wait(20);
  }
  if (room !== mine) return;
  const players = members(), intro = introWanted(), host = online(room.host) ?? players[0];
  close();
  begun();
  if (host && players.length > 1) gather(host, players);
  launch(players, intro);
}

// ------------------------------------------------------------------------------------------------------------------ Was dabei geschieht
const TURN = 24, SWING = 100;
/** Die Kamera zieht langsam ums Feuer. */
function orbit() {
  const { fire } = room;
  if (!fire) return;
  room.angle += TURN;
  const a = room.angle * Math.PI / 180, eye = { x: fire.x + 0.5 + Math.cos(a) * 8.5, y: fire.y + 4.2, z: fire.z + 0.5 + Math.sin(a) * 8.5 };
  for (const player of members()) {
    if (watching(player)) continue;
    player.camera.setCamera("minecraft:free", { location: eye, facingLocation: { x: fire.x + 0.5, y: fire.y + 0.9, z: fire.z + 0.5 }, easeOptions: { easeTime: (SWING + 6) / 20, easeType: "Linear" } });
  }
}
let lastSwing = -SWING;
every(10, () => {
  if (room) {
    if (system.currentTick - lastSwing >= SWING) {
      lastSwing = system.currentTick;
      orbit();
    }
    for (const player of members()) {
      player.extinguishFire(false);
      if (system.currentTick % 100 < 10) player.addEffect("saturation", 5, { amplifier: 1, showParticles: false });
    }
  }
  // (käme die Meldung, dass jemand da ist, einmal nicht, gilt er nach einer Minute trotzdem als angekommen)
  if (present.size < everyone().length) for (const { id } of everyone()) {
    if (present.has(id)) continue;
    loading.set(id, (loading.get(id) ?? 0) + 1);
    if (loading.get(id) > MINUTE) present.add(id);
  }
  // nichts darf hängen bleiben: Wer wartet, ohne dass es noch eine Frage oder einen Raum gibt, spielt los
  for (const id of waiting) {
    const player = online(id);
    if (player && question?.id !== id && !room?.players.has(id) && !watching(player)) release(player);
  }
  if (start.data.held && !waiting.size && !everyone().some(watching)) resume();
  tidy();
}, "Warteraum");

/** Jemand geht. Ging der Gastgeber, übernimmt, wer als Nächster gekommen war. */
function depart(id) {
  waiting.delete(id);
  if (question?.id === id) question = undefined;
  if (!room?.players.delete(id)) return;
  if (!members().length) return close();
  if (room.host === id) lead(members().find(runs) ?? members()[0]);
  seat();
  changed();
}
world.afterEvents.playerLeave.subscribe(guard("Warteraum", ({ playerId }) => {
  present.delete(playerId);
  loading.delete(playerId);
  depart(playerId);
}));
// (nach „/reload“ ist schon da, wer spielt; wer beim Laden der Welt noch selbst lädt, meldet sich gleich)
world.afterEvents.worldLoad.subscribe(guard("Start", () => world.getAllPlayers().forEach(player => (seen(player) || has(player, "chronicle_given")) && present.add(player.id))));
world.afterEvents.playerSpawn.subscribe(guard("Start", ({ player, initialSpawn }) => {
  present.add(player.id);
  if (!initialSpawn) return;
  // wer beim letzten Mal mitten im Warten ging, ist wieder frei
  for (const what of FROZEN) player.inputPermissions.setPermissionCategory(what, true);
  soon(() => player.isValid && arrive(player), "Start");
}));

/** Nur für Proben. */
export const startState = () => ({ stage: start.data.stage, held: start.data.held, question: question?.id, room: room && { host: room.host, players: [...room.players], countdown: room.countdown, fire: room.fire }, waiting: [...waiting], camp: start.data.camp });
/** Wie nach einem Neustart: Vom Warteraum weiß niemand mehr etwas – außer dem Spielstand. */
export function forgetRoom() {
  start.save();
  start.loaded = false;
  room = question = undefined;
}
export function resetStart() {
  Object.assign(start.data, { stage: NEW });
  start.touch();
  question = undefined;
  close();
  for (const id of [...waiting]) {
    const player = online(id);
    if (player) release(player);
  }
  waiting.clear();
  resume();
}
