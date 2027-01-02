// Leute mit einem festen Platz im Dorf: der Gildenherold auf dem Dorfplatz (seine Aufträge: story/board.js), der Dungeonhändler an seinem dunklen
// Stand und der Priester vor dem Pult der Kapelle (was er tut: craft/curses.js). Sie bleiben, wo sie hingehören, gehen dort ein paar Schritte auf und ab –
// der Priester nicht einmal das –, sehen an, wer vorbeikommt, und nichts kann ihnen etwas anhaben. Über ihnen steht, wer sie sind. (Der Archäologe gehört
// zu finds/digs.js.)
import { world } from "@minecraft/server";
import { look } from "../core/body.js";
import { emit, on } from "../core/bus.js";
import { onDamage } from "../core/damage.js";
import { everyoneIn } from "../core/everyone.js";
import { sound } from "../core/fx.js";
import { bodyOf, face, go, mind, rethink } from "../core/mind.js";
import { t } from "../core/text.js";
import { guard, later, soon } from "../core/time.js";
import { dist } from "../core/vec.js";
import { STROLL, standNear } from "../core/walk.js";
import { PEOPLED, placeById } from "../world/places.js";
import { hold, serve, serving, titled, voiceOf } from "./people.js";
import { A, P } from "./state.js";
import { talk } from "../craft/talk.js";
import { openShop, traderOf } from "./shop.js";
import { busy } from "./traders.js";
import { folkName } from "./types.js";

const K = "kingdomsatwar:", PRIEST = `${K}priest`;
/** Wesen -> so weit geht er, so weit weg holt es ihn zurück, was er hält, Farbe seines Namens, handelt er? (`still`: geht nur, wenn ihn jemand fortschob) */
const KEEPERS = {
  [`${K}guild_herald`]: { radius: 6, stray: 16, color: "§6" },
  [`${K}dungeon_trader`]: { radius: 1, stray: 4, tool: "minecraft:soul_lantern", color: "§d", trades: "dungeon_trader" },
  [PRIEST]: { radius: 1.2, stray: 16, color: "§6", still: true },
};

const read = entity => JSON.parse(entity.getDynamicProperty("kaw:keeper") ?? "null");
/** Stellt ihn auf: Gesicht, Name, Platz; `yaw`: wohin er schaut, wenn niemand da ist. */
export function place(entity, { variant = entity.getProperty("kingdomsatwar:look") ?? 0, home = entity.location, name, yaw } = {}) {
  const face = variant % 3, own = { v: 1, look: face, name: name ?? folkName(face, Math.floor(Math.random() * 1000)), home: A(home), yaw };
  entity.setDynamicProperty("kaw:keeper", JSON.stringify(own));
  look(entity, face);
  label(entity, own);
  return own;
}
/** Der Name über ihm trägt seinen Titel. */
const label = (entity, own) => titled(entity, entity.typeId.slice(K.length), own.look === 2, own.name, KEEPERS[entity.typeId].color);

on("person_placed", ({ entity, place: site, details = {} }) => {
  const keeper = KEEPERS[entity.typeId];
  if (!keeper) return;
  place(entity, { variant: details.variant ?? 0, home: details.home, yaw: keeper.still ? details.yaw ?? 90 * (site?.turn ?? 0) : undefined });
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
  else if (off > keeper.radius || !keeper.still && Math.random() < (keeper.radius > 1 ? 0.35 : 0.1)) {
    const a = Math.random() * Math.PI * 2, r = keeper.still ? 0 : Math.random() * keeper.radius;
    const spot = standNear(dimension, { x: middle.x + Math.cos(a) * r, y: middle.y, z: middle.z + Math.sin(a) * r }, { to: 1, up: 1, down: 1 });
    if (spot) yield* go(body, spot, { speed: STROLL, reach: 0.6, jump: false, patience: 300 });
  }
  // wer vorbeikommt, den sieht er an; ist niemand da, schaut der Priester wieder zur Tür
  for (let i = 0; i < 6; i++) {
    const near = dimension.getPlayers({ location: entity.location, maxDistance: keeper.still ? 6 : 8, closest: 1 })[0], turn = own.yaw * Math.PI / 180;
    if (near) face(entity, near.location);
    else if (own.yaw !== undefined) face(entity, { x: middle.x - Math.sin(turn) * 4, y: middle.y, z: middle.z + Math.cos(turn) * 4 });
    yield 30 + Math.floor(Math.random() * 20);
  }
}

// ------------------------------------------------------------------------------------------------ Der Priester
/** „Priester Anselm“ */
export const titleOf = entity => entity.nameTag.replace(/§./g, "");
/** Seine Stimme, ruhig und etwas tiefer als bei anderen: „ambient“, „no“. */
export function speak(entity, sort, volume) {
  const woman = (read(entity)?.look ?? entity.getProperty("kingdomsatwar:look")) === 2;
  sound(entity.dimension, voiceOf(woman, sort), entity.location, { volume, pitch: (woman ? 0.95 : 0.9) + Math.random() * 0.06 });
}
/** Er schüttelt den Kopf: Er will oder kann nicht helfen – oder jemand schlägt ihn. */
export function refuse(entity, player) {
  face(entity, player.location);
  speak(entity, "no", 0.8);
}

// Bis Fassung 1.0.4 konnte ein Priester sterben, und dann löste in seinem Dorf niemand mehr Flüche. Wer so ein Dorf betritt, trifft dort wieder einen an.
// (Räumt ihn später ein Schöpfer fort, bleibt er es: `data.priest` ist dann falsch.)
// (Vermissen darf ihn nur, wer nah genug steht: Am Rand des Geladenen gibt es den Boden schon, seine Leute aber noch nicht – gemessen, tests/lang/siedlung_messung.js. Wer das Dorf am anderen
// Ende betrat, stellte sonst jedes Mal noch einen Priester auf. Zwei Minuten lang wird darauf gewartet, dass jemand näher kommt.)
const MISSED = 32, PATIENCE = 24;
const near = (dimension, at) => dimension.isChunkLoaded(at) && everyoneIn(dimension.id).some(player => dist(player.location, at) < MISSED);
const bereft = (dimension, at) => near(dimension, at) && !dimension.getEntities({ type: PRIEST, location: at, maxDistance: 48 }).length;
on("place_entered", ({ place: site }) => {
  if (!site?.kind.startsWith("village_") || site.entry.s !== PEOPLED || site.data.priest === false) return;
  const { dimension } = site;
  for (const { id, x, y, z, occasion, details, high } of site.people()) {
    if (id !== PRIEST) continue;
    const at = { x, y, z };
    // (zweimal nachsehen: Lebt er noch, lädt er mit seiner Gegend vielleicht einen Augenblick später)
    const look = left => later(100, () => {
      if (!near(dimension, at)) return void (left > 0 && look(left - 1));
      if (bereft(dimension, at)) later(60, () => {
        if (!bereft(dimension, at)) return;
        const entity = dimension.spawnEntity(PRIEST, { x, y: y + 0.05, z }, { initialPersistence: true, initialRotation: details.yaw ?? 0 });
        entity.setDynamicProperty("kaw:place", site.id);
        emit("person_placed", { entity, place: site, occasion, details, high });
      }, "Neuer Priester");
    }, "Neuer Priester");
    look(PATIENCE);
  }
});
world.afterEvents.entityDie.subscribe(guard("Priester fort", ({ deadEntity }) => {
  const id = deadEntity.isValid && deadEntity.getDynamicProperty("kaw:place"), site = id && placeById(id);
  if (!site) return;
  site.data.priest = false;
  site.save();
}), { entityTypes: [PRIEST] });

onDamage("Leute mit festem Platz", 260, hit => {
  const { target, attacker, cause } = hit;
  if (!KEEPERS[target?.typeId] || cause === "void" || cause === "selfDestruct" || cause === "override") return;
  const player = target.typeId === PRIEST && attacker?.typeId === "minecraft:player" ? attacker : undefined;
  if (player?.getGameMode() === "Creative") return;                       // (dem Priester kann nur ein Schöpfer etwas anhaben)
  hit.cancel = true;
  if (player) soon(() => target.isValid && player.isValid && refuse(target, player), "Priester geschlagen");
});

for (const [id, { trades }] of Object.entries(KEEPERS)) {
  if (!trades) continue;
  traderOf(id, entity => {
    const body = bodyOf(entity);
    return body && { kind: trades, name: body.own.name, sort: t(`villager.kingdomsatwar.profession.${trades}${body.woman ? ".female" : ""}`), woman: body.woman };
  });
  talk(id, (entity, player) => busy(player) || openShop(player, entity));
}
