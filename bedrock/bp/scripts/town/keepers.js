// Leute mit einem festen Platz: der Gildenherold auf dem Dorfplatz (seine Aufträge: story/board.js), der Dungeonhändler an seinem dunklen Stand, der
// Archäologe an seiner Grabung. Sie bleiben, wo sie hingehören, gehen dort ein paar Schritte auf und ab, sehen an, wer sie anspricht, und nichts
// kann ihnen etwas anhaben. Über ihnen steht, wer sie sind.
import { look } from "../core/body.js";
import { on } from "../core/bus.js";
import { onDamage } from "../core/damage.js";
import { everyone } from "../core/everyone.js";
import { kind } from "../core/kinds.js";
import { bodyOf, face, go, mind, rethink } from "../core/mind.js";
import { t } from "../core/text.js";
import { STROLL, standNear } from "../core/walk.js";
import { TITLES } from "../data/town_goods.js";
import { hold, serve, serving } from "./people.js";
import { A, P } from "./state.js";
import { openTrade, traderOf } from "./trade.js";
import { folkName } from "./types.js";

const K = "kingdomsatwar:";
/** Wesen -> so weit geht er, so weit weg holt es ihn zurück, was er hält, Farbe seines Namens, handelt er? */
const KEEPERS = {
  [`${K}guild_herald`]: { radius: 6, stray: 16, color: "§6" },
  [`${K}dungeon_trader`]: { radius: 1, stray: 4, tool: "minecraft:soul_lantern", color: "§d", trades: "dungeon_trader" },
  [`${K}archaeologist`]: { radius: 4, stray: 10, tool: "minecraft:brush", color: "§6", trades: "archaeologist" },
};

const read = entity => JSON.parse(entity.getDynamicProperty("kaw:keeper") ?? "null");
/** Stellt ihn auf: Gesicht, Name, Platz. */
export function place(entity, { variant = Math.floor(Math.random() * 3), home = entity.location, name } = {}) {
  const face = variant % 3, own = { v: 1, look: face, name: name ?? folkName(face, Math.floor(Math.random() * 1000)), home: A(home) };
  entity.setDynamicProperty("kaw:keeper", JSON.stringify(own));
  look(entity, face);
  label(entity, own);
  return own;
}
/** Der Name über ihm trägt seinen Titel – in der Sprache dessen, der in der Nähe ist (Namen kann das Spiel nicht übersetzen). */
function label(entity, own) {
  const near = everyone().find(p => p.isValid && p.dimension.id === entity.dimension.id), german = (near?.clientSystemInfo?.locale ?? "de").startsWith("de");
  const title = TITLES[entity.typeId.slice(K.length)]?.[own.look === 2 ? 1 : 0]?.[german ? 0 : 1] ?? "%s";
  entity.nameTag = `${KEEPERS[entity.typeId].color}${title.replace(/%(1\$)?s/, own.name)}`;
}

on("person_placed", ({ entity, details = {} }) => {
  if (!KEEPERS[entity.typeId]) return;
  place(entity, { variant: details.variant ?? 0, home: details.home });
  rethink(entity);
});

function adopt(entity) {
  const own = read(entity) ?? place(entity);
  label(entity, own);
  return { own, woman: own.look === 2, keeper: KEEPERS[entity.typeId], held: null, resting: 0 };
}
function decide(body) {
  if (serving(body)) return ["bedienen", serve];
  return ["platz", stay];
}
for (const id of Object.keys(KEEPERS)) mind(id, { adopt, decide });

function* stay(body) {
  const { entity, own, keeper } = body, home = P(own.home), middle = { x: home.x + 0.5, y: home.y, z: home.z + 0.5 }, { dimension } = entity;
  hold(body, keeper.tool);
  const p = entity.location, off = Math.hypot(p.x - middle.x, p.z - middle.z);
  if (off > keeper.stray || Math.abs(p.y - middle.y) > 8) entity.teleport(standNear(dimension, middle, { to: 2 }) ?? middle);
  else if (off > keeper.radius || Math.random() < (keeper.radius > 1 ? 0.35 : 0.1)) {
    const a = Math.random() * Math.PI * 2, r = Math.random() * keeper.radius;
    const spot = standNear(dimension, { x: middle.x + Math.cos(a) * r, y: middle.y, z: middle.z + Math.sin(a) * r }, { to: 1, up: 1, down: 1 });
    if (spot) yield* go(body, spot, { speed: STROLL, reach: 0.6, jump: false, patience: 300 });
  }
  // wer vorbeikommt, den sieht er an
  for (let i = 0; i < 6; i++) {
    const near = dimension.getPlayers({ location: entity.location, maxDistance: 8, closest: 1 })[0];
    if (near) face(entity, near.location);
    yield 30 + Math.floor(Math.random() * 20);
  }
}

onDamage("Leute mit festem Platz", 260, hit => {
  if (KEEPERS[hit.target?.typeId] && hit.cause !== "void" && hit.cause !== "selfDestruct" && hit.cause !== "override") hit.cancel = true;
});

for (const [id, { trades }] of Object.entries(KEEPERS)) {
  if (!trades) continue;
  traderOf(id, entity => {
    const body = bodyOf(entity);
    return body && { key: trades, name: body.own.name, sort: t(`villager.kingdomsatwar.profession.${trades}${body.woman ? ".female" : ""}`), woman: body.woman };
  });
  kind(id, { interact: (entity, player, event) => event?.beforeItemStack?.typeId !== "minecraft:name_tag" && openTrade(player, entity) });
}
