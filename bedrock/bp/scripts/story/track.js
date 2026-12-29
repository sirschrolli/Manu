// Der rote Faden (wie `Story` in Java): hört zu, was in der Welt geschieht, setzt Ziele und schlägt das nächste Kapitel auf. Einmal je
// Sekunde wird nachgesehen, ob ein Spieler ein neues Kapitel erreicht hat – dann erscheint die Titelkarte, und der Erzähler spricht.
import { GameMode, system, world } from "@minecraft/server";
import { ask, on } from "../core/bus.js";
import { everyone } from "../core/everyone.js";
import { t, tell } from "../core/text.js";
import { every, guard } from "../core/time.js";
import { flat } from "../core/vec.js";
import { chapterOf, ELEMENTS, kingdom, narration } from "./chapters.js";
import { hint } from "./gate.js";
import { once } from "./moments.js";
import { boss as announceBoss, queue } from "./narrator.js";
import { locate, visited } from "./places.js";
import { announce, AWAKE, defeated, DEFEATED, has, lair, own, reach, seal, setLair, stateOf, unbound, win } from "./state.js";

const CIRCLE_NEAR = 30, CIRCLE_HEIGHT = 24, NEST_NEAR = 160;
const OVERWORLD = "minecraft:overworld";

/** Boss -> Element des Drachen (die sechs aus der Geschichte) */
const elementOf = id => ELEMENTS.find(element => id === `kingdomsatwar:${element}_dragon_boss`);
/** Boss -> großer Sieg und wie lange die Karte danach wartet, bis der große Titel verblasst ist */
const VICTORIES = {
  "kingdomsatwar:shadow_dragon_boss": ["nyxar_defeated", 220],
  "kingdomsatwar:shattered_king": ["king_defeated", 220],
  "kingdomsatwar:world_eater": ["eater_defeated", 360],
  "kingdomsatwar:schrolli": ["creator_defeated", 440],
};

/** Die Farben der sechs Drachen im Chat. */
export const COLORS = { fire: "§c", ice: "§b", lightning: "§e", nature: "§a", earth: "§6", water: "§9" };
export const dragonName = element => ({ rawtext: [{ text: COLORS[element] }, t(`lair.kingdomsatwar.${element}.dragon`), { text: "§r" }] });

// Nur im Speicher: wie bei Java wartet die nächste Karte, bis der Jubel verhallt ist
const quiet = new Map();
const hush = (player, ticks) => quiet.set(player.id, Math.max(quiet.get(player.id) ?? 0, system.currentTick + ticks));

/** Zeigt die Karte eines Kapitels; `fallen`: das Element des eben befreiten Drachen. */
export function sendCard(player, found, fallen) {
  queue(player, { chapter: found.id, lines: narration(found.id, fallen, stateOf(player)) });
}

/** Schlägt ein neues Kapitel auf. */
function turnPage(player, found, fallen) {
  sendCard(player, found, fallen);
  own.of(player).card = found.index;
  own.touch(player);
  announce(player, found);
}

/** Prüft Entdeckungen und Kapitelwechsel eines Spielers (`nests`: auch, ob er einem Drachennest nahe ist). */
export function update(player, nests = true) {
  if (ask("waiting", { player })) return;
  const mine = own.of(player);
  const place = player.dimension.id;
  if (place === OVERWORLD && player.getGameMode() !== GameMode.Spectator) {
    if (nests && mine.found.length < ELEMENTS.length) discoverNests(player, mine);
    if (!has(player, "town_founded") && ask("town", { player })) reach(player, "town_founded");      // auch wer mitregiert, hat ein Zuhause
    if (!has(player, "found_circle")) lookForCircle(player);
  }
  let arrived;
  if (place === "kingdomsatwar:shadow_world") reach(player, "entered_shadow");
  else if (place === "kingdomsatwar:the_void" && reach(player, "entered_void")) arrived = "void";
  else if (place === "kingdomsatwar:the_abyss" && reach(player, "entered_abyss")) arrived = "abyss";
  const now = chapterOf(stateOf(player));
  if (now.index > mine.card) {
    if (system.currentTick >= (quiet.get(player.id) ?? 0)) turnPage(player, now);
  } else if (arrived && now.id === arrived) queue(player, { lines: [arrived] });
}

function discoverNests(player, mine) {
  for (const element of ELEMENTS) {
    if (mine.found.includes(element)) continue;
    const nest = locate(`${element}_dragon_lair`, player.location, player.dimension.id);
    if (nest && flat(player.location, nest) < NEST_NEAR) discover(player, element, nest);
  }
}

function discover(player, element, center) {
  const mine = own.of(player);
  if (mine.found.includes(element)) return;
  mine.found.push(element);
  own.touch(player);
  if (center) setLair(element, { center: { x: Math.floor(center.x), y: Math.floor(center.y), z: Math.floor(center.z) } });
  tell(player, "§7§o", t("message.kingdomsatwar.story.discovered", { rawtext: [{ text: COLORS[element] }, t(`lair.kingdomsatwar.${element}.name`)] }));
}

/**
 * Der Siegelkreis: Er gilt als gefunden, sobald das Königreich steht (Kapitel I kommt vor Kapitel II). Wer vorher schon dort war, muss nicht
 * noch einmal hin – die Chronik erinnert sich.
 */
function lookForCircle(player) {
  const circle = locate("seal_circle", player.location, player.dimension.id);
  const near = !!circle && flat(player.location, circle) <= CIRCLE_NEAR && Math.abs(player.location.y - circle.y) < CIRCLE_HEIGHT;
  if (near || has(player, "saw_circle")) atCircle(player, near);
}

function atCircle(player, near) {
  if (has(player, "found_circle")) return;
  if (!unbound(player) && !kingdom(stateOf(player)) && !seal.data.broken) {
    if (!reach(player, "saw_circle")) return;
    once(player, "circle_early");
    hint(player, "circle");
    return;
  }
  reach(player, "found_circle");
  tell(player, "§d", t(`message.kingdomsatwar.story.${near ? "found_circle" : "remembered_circle"}`));
  player.dimension.playSound("resonate.amethyst_block", player.location, { volume: 1, pitch: 0.6 });
}

visited((player, place, first, where) => {
  if (place === "seal_circle" && player.dimension.id === OVERWORLD) atCircle(player, true);
  const element = ELEMENTS.find(name => place === `${name}_dragon_lair`);
  if (element) discover(player, element, where);
});

// ------------------------------------------------------------------------------------------------------------------ Was andere ansagen
on("town_founded", ({ player }) => {
  if (!player || !reach(player, "town_founded")) return;
  once(player, "town_founded");
  update(player);
});
on("recruited", ({ player }) => {
  if (player && reach(player, "recruited")) update(player);
});
on("crowned", ({ player }) => {
  if (player && reach(player, "crowned")) hush(player, 160);
});
world.afterEvents.playerPlaceBlock.subscribe(guard("Spur", ({ player, block }) => {
  if (block.typeId === "kingdomsatwar:recruitment_table") reach(player, "table_placed");
}));

on("boss_started", ({ boss, id, players = [] }) => {
  const element = elementOf(id);
  if (element && lair(element).phase !== DEFEATED) setLair(element, { phase: AWAKE, ...(boss?.isValid && boss.dimension.id === OVERWORLD && !lair(element).center ? { center: roundPlace(boss.location) } : {}) });
  for (const player of players) if (player.isValid) announceBoss(player, id);
});
// Ein Herrscher stellt sich zum Kampf (war/realm/lordbar.js)
on("lord_faced", ({ player, id }) => announceBoss(player, id));
const roundPlace = ({ x, y, z }) => ({ x: Math.floor(x), y: Math.floor(y), z: Math.floor(z) });

on("boss_defeated", ({ id }) => {
  seal.data.bosses[id] = (seal.data.bosses[id] ?? 0) + 1;
  seal.touch();
  const element = elementOf(id);
  if (element) dragonDefeated(element);
  const victory = VICTORIES[id];
  if (victory) {
    win(victory[0]);
    for (const player of everyone()) hush(player, victory[1]);
  }
});

/** Ein Drache ist frei: Alle erfahren es; wer ein neues Kapitel erreicht, sieht dessen Titelkarte (mit dem Namen des Drachen). */
export function dragonDefeated(element) {
  if (lair(element).phase === DEFEATED) return;       // ein zweites Mal beschworen: Die Geschichte ist dort schon weiter
  setLair(element, { phase: DEFEATED });
  for (const player of everyone()) {
    tell(player, "§6", t("message.kingdomsatwar.story.dragon_fallen", dragonName(element)));
    const now = chapterOf(stateOf(player));
    if (now.index > own.of(player).card) turnPage(player, now, element);
    // der sechste Drache: kein neues Kapitel, aber der Erzähler meldet sich
    else if (now.dragon && defeated() >= 6) queue(player, { lines: [`fallen_${element}`, "all_fallen"] });
  }
}

/** Zu welchem Ort die Geschichte in dieser Welt führt. */
export const TARGETS = { "kingdomsatwar:shadow_world": "shadow_citadel", "kingdomsatwar:the_void": "void_throne", "kingdomsatwar:the_abyss": "world_eater_hoard" };

let beat = 0;
every(20, () => {
  beat++;
  for (const player of everyone()) update(player, beat % 3 === 0);
}, "Geschichte");
world.afterEvents.playerLeave.subscribe(({ playerId }) => quiet.delete(playerId));

/** Nur für Proben: die Wartezeit nach einem großen Sieg überspringen. */
export const skipQuiet = player => quiet.delete(player.id);
