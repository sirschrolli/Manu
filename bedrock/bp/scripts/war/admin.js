// Werkzeuge für Spielleiter: alles, was man zum Ausprobieren des Kriegs braucht – Truppen schenken, ein feindliches Heer rufen, zu einer Burg stehen, wie man
// will, Belagerungswaffen, ein fertiger Turnierplatz samt Ross und Lanze, ein Räuberlager. Dazu der Befehl `/kingdomsatwar:heer_xp <Menge>` (in Java: /kaw army xp).
import { BlockPermutation, BlockTypes, BlockVolume, CommandPermissionLevel, CustomCommandParamType, CustomCommandStatus, ItemStack } from "@minecraft/server";
import { adminEntry, openAdmin } from "../core/admin.js";
import { hand } from "../core/coins.js";
import { command } from "../core/components.js";
import { sound } from "../core/fx.js";
import { confirm, form, list } from "../core/menu.js";
import { actionbar, entityName, itemName, join, t, tell } from "../core/text.js";
import { later, soon } from "../core/time.js";
import { pick, rand } from "../core/vec.js";
import { standNear } from "../core/walk.js";
import { isNatural, isSoft } from "../world/ground.js";
import { raise, troops as troopsOf } from "./army/men.js";
import { TYPES } from "./army/types.js";
import { saddleUp } from "./army/steed.js";
import { MAX_LEVEL, total } from "./army/veterancy.js";
import { award } from "./army/wounds.js";
import { settleCamp } from "./bounty/hideout.js";
import { CLOSED, robbed, setState } from "./bounty/gangs.js";
import { direction, rough } from "./compass.js";
import { giveBeast, ownTownOf } from "./links.js";
import { castlePlace, relieve } from "./realm/castle.js";
import { agree, standing } from "./realm/diplomacy.js";
import { standingName } from "./realm/map.js";
import { callOff, next, start } from "./plans/wars.js";
import { band, march } from "./realm/raids.js";
import { colored, fullName, greatRealms, realmAt, realmsAround, seatOf } from "./realm/realms.js";
import { conquer, makeEnemy, makePeace, reset } from "./realm/state.js";
import { muster } from "./realm/warriors.js";
import { rules, setBlocks, setRaids } from "./siege/impacts.js";
import { ENGINES } from "./siege/types.js";
import { openBoard } from "./tourney/board.js";
import { forgetDay } from "./tourney/ranking.js";

const A = (key, ...args) => t(`kaw.war.admin.${key}`, ...args), K = "textures/kaw/item/", OVER = "minecraft:overworld";
const back = { text: t("kaw.war.back"), run: player => openWar(player) };
const around = (player, far) => {
  const { x, y, z } = player.location, a = rand(0, Math.PI * 2);
  return standNear(player.dimension, { x: x + Math.cos(a) * far, y, z: z + Math.sin(a) * far }, { to: 6 }) ?? { x: x + Math.cos(a) * 2, y, z: z + Math.sin(a) * 2 };
};

/** Eine Schar im Dienst dieses Spielers. */
export function giveTroops(player, types, rank = 0) {
  const men = types.map(type => raise(player, type, player.dimension, around(player, 3), { rank })).filter(Boolean);
  sound(player.dimension, "armor.equip_iron", player.location, { volume: 1 });
  actionbar(player, "§a", A("troops.done", men.length));
  return men;
}
/** Kampferfahrung für jeden eigenen Soldaten im Umkreis von 128 Blöcken. Gibt zurück, wie viele es waren. */
export function teachTroops(player, amount) {
  const men = troopsOf(player.id, player.dimension, player.location, 128);
  men.forEach(f => award(f, amount));
  tell(player, "§a", A("troops.xp.done", amount, men.length));
  return men.length;
}
command({
  name: "kingdomsatwar:heer_xp", description: "Kampferfahrung für deine Soldaten in der Nähe / Combat experience for your soldiers nearby", permissionLevel: CommandPermissionLevel.GameDirectors,
  cheatsRequired: false, mandatoryParameters: [{ name: "menge", type: CustomCommandParamType.Integer }],
}, ({ sourceEntity: player }, amount) => {
  if (player?.typeId !== "minecraft:player" || amount < 1) return { status: CustomCommandStatus.Failure };
  soon(() => player.isValid && teachTroops(player, Math.min(total(MAX_LEVEL), amount)), "Kampferfahrung");
  return { status: CustomCommandStatus.Success };
});
const lesson = async player => {
  const values = await form(player, { title: A("troops.xp"), fields: [{ type: "slider", label: A("troops.xp.amount"), min: 50, max: Math.ceil(total(MAX_LEVEL) / 50) * 50, step: 50, value: 500 }] });
  if (values) teachTroops(player, Math.round(values[0]));
  return troops(player);
};
const troops = player => list(player, {
  title: A("troops"), body: A("troops.body"),
  entries: [
    { text: A("troops.xp"), icon: "textures/kaw/gui/hero/badge", run: lesson },
    { text: A("troops.mixed"), icon: `${K}command_baton`, run: () => giveTroops(player, ["captain", "knight", "swordsman", "swordsman", "shieldbearer", "spearman", "archer", "archer", "crossbowman", "field_surgeon"]) },
    { text: A("troops.riders"), icon: `${K}knight_lance`, run: () => giveTroops(player, ["lancer", "lancer", "lancer", "lancer"]) },
    ...Object.keys(TYPES).map(type => ({ text: entityName(`kingdomsatwar:${type}`), run: () => (giveTroops(player, [type], 1), troops(player)) })), back,
  ],
});

/** Ein feindliches Heer kommt: gegen die eigene Siedlung als richtiger Heerhaufen, sonst steht es in Sichtweite. */
export function callArmy(player, realm) {
  makeEnemy(realm.id, player.id);
  const town = ownTownOf(player.id);
  if (town?.up && player.dimension.id === OVER && march(realm, player, town)) return [];
  const men = band(realm, 2, 1).slice(0, 9).map(role => muster(player.dimension, role, realm, around(player, 14)));
  tell(player, "§c", A("army.done", fullName(realm)));
  sound(player.dimension, "raid.horn", player.location, { volume: 1 });
  return men;
}
const army = player => list(player, { title: A("army"), body: A("army.body"), entries: [
  { text: A(rules().raids === false ? "raids.off" : "raids.on"), icon: `${K}steel_buckler_icon`, run: () => (setRaids(rules().raids === false), army(player)) }, ...greatRealms().map(realm => ({ text: fullName(realm), icon: realm.icon, run: () => void callArmy(player, realm) })), back] });

/** Ein geplanter Krieg dreier Reiche gegen die eigene Siedlung (plans/wars.js; in Java: /kaw krieg). */
const plan = player => {
  const does = (what, icon) => ({ text: A(`plan.${what}`), icon, run: () => (tell(player, "§6", what === "next" ? next(player) : what === "stop" ? callOff() : start(player, what)), plan(player)) });
  return list(player, { title: A("plan"), body: A("plan.body"), entries: [
    does("council", "textures/kaw/gui/arms/eisenmark"), does("camp", "textures/kaw/gui/arms/rabenstein"), does("assault", "textures/kaw/gui/arms/dornfels"), does("next", `${K}command_baton`), does("stop", `${K}steel_buckler_icon`),
    { text: A("plan.beasts"), icon: "textures/kaw/gui/arms/silberau", run: () => {
      const realm = greatRealms()[Math.floor(Math.random() * 4)];
      makeEnemy(realm.id, player.id);
      ["hound", "hound", "hound", "chariot"].forEach(role => muster(player.dimension, role, realm, around(player, role === "chariot" ? 24 : 14)));
    } }, back] });
};

/** Wie das Reich zu diesem Spieler steht – ohne zu verhandeln. */
export function setStanding(player, realm, state) {
  reset(realm.id);
  if (state === "war") makeEnemy(realm.id, player.id);
  else makePeace(realm.id, player.id);
  if (state === "trade" || state === "alliance") agree(realm, player.id, "trade");
  if (state === "alliance") agree(realm, player.id, "alliance");
  if (state === "conquered") conquer(realm.id, player.id);
  const place = castlePlace(realm);
  if (place && state !== "conquered") relieve(place, realm, undefined, true);
  return standing(realm, player.id);
}
const castles = player => {
  const { x, z } = player.location, near = player.dimension.id === OVER ? realmsAround(x, z, 2400).slice(0, 8) : greatRealms();
  return list(player, {
    title: A("castle"), body: A("castle.body"),
    entries: [...near.map(realm => {
      const seat = seatOf(realm), dx = seat.x - x, dz = seat.z - z;
      return { text: fullName(realm), info: join(player.dimension.id === OVER ? join(String(rough(dx, dz)), " · ", direction(dx, dz), " · ") : "", standingName(standing(realm, player.id))), icon: realm.icon, run: () => castle(player, realm) };
    }), back],
  });
};
const castle = (player, realm) => list(player, {
  title: fullName(realm), body: join(colored(realm), ": ", standingName(standing(realm, player.id))),
  entries: [...["war", "peace", "trade", "alliance", "conquered"].map(state => ({ text: standingName(state), run: () => (setStanding(player, realm, state), castle(player, realm)) })), { text: t("kaw.war.back"), run: () => castles(player) }],
});

const siege = player => list(player, {
  title: A("siege"), body: A("siege.body"),
  entries: [
    { text: A("siege.all"), icon: `${K}catapult`, run: () => {
      for (const id of ENGINES) hand(player, new ItemStack(id));
      for (const id of ["siege_stone", "ballista_bolt"]) hand(player, new ItemStack(`kingdomsatwar:${id}`, 32));
      giveTroops(player, ["engineer", "engineer"]);
    } },
    ...ENGINES.map(id => ({ text: itemName(id), run: () => (hand(player, new ItemStack(id)), siege(player)) })),
    { text: A(rules().blocks ? "siege.blocks.on" : "siege.blocks.off"), icon: "textures/blocks/cobblestone", run: () => (setBlocks(!rules().blocks), siege(player)) }, back,
  ],
});

const NAMES = { 0: ["south", 0, 1], 1: ["west", -1, 0], 2: ["north", 0, -1], 3: ["east", 1, 0] }, OPPOSITE = { south: "north", north: "south", east: "west", west: "east" };
/** Der Turnierplatz vor dem Spieler, quer zu seinem Blick (`a`, `b`: seine Ecken) – oder nichts, wenn er zu hoch oder zu tief steht. */
export function yardOf(player, long = 20) {
  const { dimension } = player, p = player.location, [look, dx, dz] = NAMES[Math.round((((player.getRotation().y % 360) + 360) % 360) / 90) % 4], y = Math.floor(p.y), c = { x: Math.floor(p.x) + dx * 6, z: Math.floor(p.z) + dz * 6 }, axis = dx ? "z" : "x";
  if (y < dimension.heightRange.min + 2 || y > dimension.heightRange.max - 8) return undefined;
  const spot = (a, s) => (axis === "x" ? { x: c.x + a, z: c.z + s } : { x: c.x + s, z: c.z + a }), half = Math.floor(long / 2);
  return { look, dx, dz, y, c, axis, long, spot, half, a: spot(-half - 8, -3), b: spot(half + 8, 3) };
}
let made;
/** Steht dort etwas, das nicht gewachsen ist? Der Platz macht alles eben, auch ein Haus samt Truhen: Dann wird vorher gefragt. */
export function builtOn(dimension, { a, b, y }) {
  made ??= BlockTypes.getAll().map(type => type.id).filter(id => !isNatural(id) && !isSoft(id));
  try {
    return dimension.containsBlock(new BlockVolume({ ...a, y: y - 1 }, { ...b, y: y + 4 }), { includeTypes: made }, true);
  } catch {
    return true;                                                             // dort ist nicht alles geladen: lieber fragen
  }
}
/** Baut ihn: zwanzig Schranken, die Tafel davor; dazu ein gesatteltes Ross und eine Lanze. */
export function buildYard(player, yard = yardOf(player)) {
  if (!yard) return void actionbar(player, "§c", A("tourney.no"));
  const { dimension } = player, p = player.location, { look, dx, dz, y, c, axis, long, spot, half, a, b } = yard;
  for (const [from, to, id] of [[y - 1, y - 1, "grass_block"], [y, y + 4, "air"]]) dimension.runCommand(`fill ${a.x} ${from} ${a.z} ${b.x} ${to} ${b.z} ${id}`);
  const tilt = BlockPermutation.resolve("kingdomsatwar:tilt", { "kaw:axis": axis });
  for (let i = -half; i < long - half; i++) dimension.setBlockPermutation({ ...spot(i, 0), y }, tilt);
  const board = { x: c.x - dx * 4, y, z: c.z - dz * 4 };
  dimension.setBlockPermutation(board, BlockPermutation.resolve("kingdomsatwar:tourney_board", { "minecraft:cardinal_direction": OPPOSITE[look] }));
  const horse = saddleUp(dimension, { x: p.x - dx * 1.5 + dz * 1.5, y: p.y, z: p.z - dz * 1.5 + dx * 1.5 }, { armor: 2, breed: pick(["friese", "schimmel"]), lord: player.id });
  horse.triggerEvent("kaw:free");
  giveBeast(horse, player);
  hand(player, new ItemStack("kingdomsatwar:knight_lance"));
  hand(player, new ItemStack("kingdomsatwar:steel_buckler"));
  forgetDay(player);
  return { board, horse };
}
/** Ein Räuberlager in der Nähe. */
export function callGang(player) {
  if (player.dimension.id !== OVER) return void actionbar(player, "§c", A("gang.no"));
  const { x, y, z } = player.location, a = rand(0, Math.PI * 2), gang = robbed(player.dimension, { x: Math.round(x), y, z: Math.round(z) }, { x: x + Math.cos(a) * 200, z: z + Math.sin(a) * 200 }, 0);
  Object.assign(gang, { x: Math.round(x + Math.cos(a) * 34), z: Math.round(z + Math.sin(a) * 34) });
  if (!settleCamp(player.dimension, gang)) {
    setState(gang, CLOSED);
    return void actionbar(player, "§c", A("gang.no"));
  }
  tell(player, "§6", A("gang.done", rough(gang.x - x, gang.z - z), direction(gang.x - x, gang.z - z)));
  hand(player, new ItemStack("kingdomsatwar:shackles", 4));
  return gang;
}

function openWar(player) {
  const here = player.dimension.id === OVER && realmAt(player.location.x, player.location.z);
  return list(player, {
    title: A("title"), body: here ? join(t("kaw.war.map.here"), " ", colored(here)) : A("body"),
    entries: [
      { text: A("troops"), icon: `${K}command_baton`, run: () => troops(player) },
      { text: A("army"), icon: "textures/kaw/gui/arms/rabenstein", run: () => army(player) },
      { text: A("plan"), icon: "textures/kaw/gui/arms/eisenmark", run: () => plan(player) },
      { text: A("castle"), icon: "textures/kaw/gui/arms/eisenmark", run: () => castles(player) },
      { text: A("siege"), icon: `${K}catapult`, run: () => siege(player) },
      { text: A("tourney"), icon: `${K}knight_lance`, run: async () => {
        const place = yardOf(player);
        if (place && builtOn(player.dimension, place) && !(await confirm(player, { title: A("tourney"), body: A("tourney.sure"), yes: A("tourney.yes"), no: t("kaw.war.back") }))) return void openWar(player);
        const yard = player.isValid && buildYard(player, place);
        if (!yard) return;
        actionbar(player, "§a", A("tourney.done"));
        later(15, () => player.isValid && openBoard(player, player.dimension, yard.board), "Turnierplatz");
      } },
      { text: A("gang"), icon: `${K}wanted_poster`, run: () => void callGang(player) },
      { text: t("kaw.war.back"), run: openAdmin },
    ],
  });
}
adminEntry({ order: 70, text: A("title"), icon: `${K}command_baton`, run: openWar });
