// Manuel der Dungeon Master: Er steht vor jedem Schlund, durch den noch niemand ging, und fragt, wie schwer es werden darf (vier Stufen: mehr Flüche und
// zähere Gegner, dafür mehr Beute und Erfahrung). Auf der höchsten verschwindet er mit einem dreckigen Lachen und erwartet alle am Ende: Ist der
// Endgegner gefallen, steht er in der Mitte seiner Halle, und wer ihn anspricht, muss gegen ihn kämpfen (boss/hueter/manuel.js).
import { world } from "@minecraft/server";
import { bossOf } from "../boss/core/index.js";
import { manuelAtGate, placeManuel, roomBoss, startBossRoom } from "../boss/hueter/index.js";
import { pictured } from "../core/board.js";
import { on } from "../core/bus.js";
import { everyone } from "../core/everyone.js";
import { particle, sound } from "../core/fx.js";
import { confirm, drawn, list } from "../core/menu.js";
import { decimal, join, lines, t, tell } from "../core/text.js";
import { every, guard, later, report } from "../core/time.js";
import { placeOf } from "../world/places.js";
import { DungeonPlan_Kind as Kind } from "./generated/plan.js";
import { DungeonFurnisher } from "./generated/rooms.js";
import { RandomSource } from "./java.js";
import { inside, onFallen } from "./lairs.js";
import { onEnter } from "./passage.js";
import { onRoom } from "./realm.js";
import { MASTERY, byGate, byIndex, choice, choose } from "./record.js";
import { showTable } from "./table.js";
import { DungeonTheme } from "./theme.js";

const MANUEL = "kingdomsatwar:dungeon_master", GATE = "kingdomsatwar:dungeon_gate", AT_GATE = "kaw:tor", NOTE = "kaw:schlund";
export const MAX = 3;
/** So nah muss man bei ihm stehen, um zu wählen; so nah steht er bei seinem Schlund. */
const TALK = 10, BESIDE = 16;
const window_ = (name, ...args) => t(`screen.kingdomsatwar.dungeon_master.${name}`, ...args), says = name => t(`message.kingdomsatwar.dungeon_master.${name}`);
const middle = entity => ({ ...entity.location, y: entity.location.y + 1.2 });

// ------------------------------------------------------------------------------------------------ Vor dem Schlund
const gateOf = entity => {
  const text = entity.getDynamicProperty(NOTE);
  return text && JSON.parse(text);
};
/** Die Manuels, die bei diesem Schlund stehen. */
const beside = gate => world.getDimension(gate.d).getEntities({ type: MANUEL, tags: [AT_GATE], location: gate, maxDistance: BESIDE });
/** Fort in einer Rauchwolke. */
export function vanish(entity, laughing) {
  const { dimension } = entity, at = middle(entity);
  particle(dimension, "large_smoke", at, { count: 40, spread: { x: 0.6, y: 1, z: 0.6 }, speed: 0.03 });
  particle(dimension, "reverse_portal", at, { count: 40, spread: { x: 0.5, y: 0.9, z: 0.5 }, speed: 0.08 });
  sound(dimension, "ILLUSIONER_MIRROR_MOVE", at, { pitch: 0.8 });
  if (laughing) sound(dimension, "kingdomsatwar:entity.dungeon_master.laugh", at, { volume: 2, pitch: 0.95 + Math.random() * 0.1 });
  const boss = bossOf(entity);
  if (boss) boss.leave();
  else entity.remove();
}
/** Ein Satz an alle in der Nähe. */
function speak(entity, text) {
  for (const player of entity.dimension.getPlayers({ location: entity.location, maxDistance: 40 })) {
    tell(player, "§d", t("message.kingdomsatwar.dungeon_master.says", t("entity.kingdomsatwar.dungeon_master"), text));
  }
}
const clatter = (dimension, at, volume) => [0, 1, 2].forEach(k => sound(dimension, "BONE_BLOCK_HIT", at, { volume, pitch: 1.4 + k * 0.15 }));

/** Hier steht man: Luft für zwei, darunter etwas Festes. */
const open = (dimension, { x, y, z }) => {
  const [below, feet, head] = [-1, 0, 1].map(up => dimension.getBlock({ x, y: y + up, z }));
  return feet?.isAir && head?.isAir && below && !below.isAir;
};
/** Wo er vor diesem Schlund steht: drei Schritte davor, auf der offenen Seite, ein Stück zur Seite. */
function spotBefore(dimension, { x, y, z, axis }) {
  let [dx, dz] = axis === "z" ? [1, 0] : [0, 1];
  const before = k => ({ x: x + dx * k, y, z: z + dz * k });
  if (!open(dimension, before(3)) && open(dimension, before(-3))) [dx, dz] = [-dx, -dz];
  // (rechts davon, vom Schlund aus gesehen)
  const spot = { x: x + dx * 3 - dz * 2, y, z: z + dz * 3 + dx * 2 };
  for (let up = 1; up >= -3; up--) if (open(dimension, { ...spot, y: y + up })) return { ...spot, y: y + up };
  return spot;
}
/** Der unterste Block in der Mitte eines Schlunds: { d, x, y, z, axis, theme } – oder undefined, wenn dort keiner ist. */
export function rootOf(dimension, at) {
  const is = (x, y, z) => dimension.getBlock({ x, y, z })?.typeId === GATE;
  let { x, y, z } = at;
  if (!is(x, y, z)) return undefined;
  for (let k = 0; k < 8 && is(x, y - 1, z); k++) y--;
  const { permutation } = dimension.getBlock({ x, y, z }), axis = permutation.getState("kaw:axis"), [ax, az] = axis === "z" ? [0, 1] : [1, 0];
  let low = 0, high = 0;
  while (low > -6 && is(x + ax * (low - 1), y, z + az * (low - 1))) low--;
  while (high < 6 && is(x + ax * (high + 1), y, z + az * (high + 1))) high++;
  const k = Math.floor((low + high) / 2);
  return { d: dimension.id, x: x + ax * k, y, z: z + az * k, axis, theme: permutation.getState("kaw:theme") };
}
/** Stellt ihn vor diesen Schlund – oder schickt ihn fort, wenn schon jemand hindurchging oder er am Ende wartet. */
export function attend(gate) {
  const dimension = world.getDimension(gate.d), here = beside(gate);
  if (byGate(gate) || choice(gate) >= MAX) return void here.forEach(entity => vanish(entity, false));
  // (nur einer je Schlund)
  here.slice(1).forEach(entity => entity.remove());
  if (here.length) return;
  const { x, y, z } = spotBefore(dimension, gate), at = { x: x + 0.5, y, z: z + 0.5 };
  const entity = placeManuel(dimension, at, (Math.atan2(gate.x + 0.5 - at.x, at.z - gate.z - 0.5) * 180) / Math.PI);
  entity.setDynamicProperty(NOTE, JSON.stringify(gate));
}
/** Der Schlund eines Bauwerks. */
function gateAtPlace(place) {
  const [mark] = place.marks("dungeon_gate");
  return mark && rootOf(place.dimension, mark);
}
// Die Bauwerke setzen einen gewöhnlichen Manuel dorthin: An seine Stelle tritt der, der fragt
on("person_placed", ({ entity, place }) => {
  if (entity.typeId !== MANUEL || entity.hasTag(AT_GATE) || !place) return;
  later(1, () => {
    if (entity.isValid) entity.remove();
    const gate = gateAtPlace(place);
    if (gate) attend(gate);
  }, "Manuel");
});
// Wer an einem Schlund vorbeikommt, dem steht er wieder da (oder nicht mehr)
every(100, () => {
  const seen = new Set();
  for (const player of everyone()) {
    const place = placeOf(player);
    if (place?.kind !== "dungeon" || !place.standing || seen.has(place.id)) continue;
    seen.add(place.id);
    try {
      const gate = gateAtPlace(place);
      if (gate) attend(gate);
    } catch {
      // die Gegend ist noch nicht ganz geladen
    }
  }
}, "Manuel vor dem Schlund");
// Auch vor einen Schlund, den jemand selbst gesetzt hat, stellt er sich
world.afterEvents.playerPlaceBlock.subscribe(guard("Manuel vor dem Schlund", ({ block, dimension }) => {
  if (block.typeId !== GATE) return;
  const at = { ...block.location };
  later(60, () => {
    if (!dimension.isChunkLoaded(at)) return;
    const gate = rootOf(dimension, at);
    if (gate) attend(gate);
  }, "Manuel vor dem Schlund");
}));
// Sobald jemand hindurchging, sind die Würfel gefallen
onEnter((player, gate, dungeon) => {
  if (!dungeon) later(4, () => byGate(gate) && beside(gate).forEach(entity => vanish(entity, false)), "Manuel geht");
  return undefined;
});

// ------------------------------------------------------------------------------------------------ Sein Spieltisch
const percent = share => String(Math.round(share * 100)), factor = decimal;
/** Was eine Stufe bedeutet, Zeile für Zeile. */
function effects(stage) {
  if (!stage) return [["§7", window_("effect.none")], ["§7", window_("reward.none")]];
  const { banes, health, damage, xp } = MASTERY, out = [["§4", window_(banes[stage] === 1 ? "effect.bane_one" : "effect.bane_many", banes[stage])]];
  out.push(["§4", damage[stage] ? window_("effect.health_damage", factor(1 + health[stage]), percent(damage[stage])) : window_("effect.health", factor(1 + health[stage]))]);
  if (stage >= MAX) out.push(["§5", window_("effect.manuel")]);
  out.push(["§2", window_("reward.xp", percent(xp[stage] - 1)), "  ", window_("reward.loot", percent(0.4 * stage))]);
  if (stage >= MAX) out.push(["§2", window_("reward.die")]);
  return out;
}
/** Das Fenster: Was er wählt, gilt für den Dungeon hinter diesem Schlund – bis ihn jemand betritt. */
export async function table(entity, player) {
  const gate = gateOf(entity) ?? rootOf(entity.dimension, entity.location);
  if (!gate) return;
  sound(entity.dimension, "BOOK_PAGE_TURN", entity.location, { pitch: 0.9 });
  clatter(entity.dimension, entity.location, 0.5);
  const chosen = choice(gate), theme = DungeonTheme.byId(gate.theme) ?? DungeonTheme.CRYPT;
  const told = stage => lines(...effects(stage).map(parts => join(...parts))), name = stage => join(window_("stage", stage), ": ", window_(`stage.${stage}`));
  // mit Maus oder Controller der Spieltisch wie in Java (die höchste Stufe fragt dort selbst noch einmal nach), gezeichnet liegen vier Karten auf dem Tisch, sonst ist es eine Liste
  const board = pictured(player), entries = drawn(player) ? [0, 1, 2, 3].map(stage => ({ text: join(stage === chosen ? "§a" : "§6", name(stage), "§r"), info: told(stage), card: `textures/kaw/gui/karten/stufe_${stage}`, focus: stage === chosen, run: () => stage }))
    : [0, 1, 2, 3].flatMap(stage => [{ header: name(stage) }, { text: told(stage) }, { text: stage === chosen ? join("§l", window_("chosen")) : t("kaw.dungeon.master.choose"), run: () => stage }]);
  const stage = board ? await showTable(player, { chosen, theme, effects, max: MAX }) : await list(player, { title: join(window_("title"), " – ", t(`dungeon.kingdomsatwar.theme.${theme}`)), body: lines(window_("greeting"), join("§7", window_("hint"))), entries, cards: true });
  if (stage === undefined) return;
  if (stage >= MAX && !board && !(await confirm(player, { title: window_(`stage.${stage}`), body: window_("hint_max"), yes: t("kaw.dungeon.master.sure"), no: t("kaw.dungeon.admin.back") }))) return;
  if (!entity.isValid || !player.isValid || Math.hypot(entity.location.x - player.location.x, entity.location.y - player.location.y, entity.location.z - player.location.z) > TALK) return;
  if (byGate(gate)) {
    tell(player, "§d", says("too_late"));
    return void vanish(entity, false);
  }
  choose({ d: gate.d, x: gate.x, y: gate.y, z: gate.z }, stage);
  speak(entity, says(`chosen.${stage}`));
  clatter(entity.dimension, entity.location, 1);
  if (stage >= MAX) vanish(entity, true);
}
manuelAtGate((entity, player) => table(entity, player).catch(error => report("Manuels Spieltisch", error)));

// ------------------------------------------------------------------------------------------------ Am Ende
const WAITING = 1, FIGHTING = 2, BEATEN = 3;
const lair = dungeon => `dungeon/${dungeon.index}/manuel`;
/** Er tritt in der Mitte der Halle aus dem Schatten (steht er schon da, geschieht nichts). */
function await_(dungeon, players) {
  const hall = dungeon.plan.first(Kind.BOSS);
  if (!hall || roomBoss(lair(dungeon))) return;
  const { min, max } = inside(dungeon, hall), random = RandomSource.create(dungeon.seed), monsters = Array.from({ length: 12 }, () => DungeonFurnisher.monster(dungeon.theme, random));
  startBossRoom("dungeon_master", { dimension: dungeon.dimension, at: { x: Math.floor((min.x + max.x) / 2) + 0.5, y: min.y, z: Math.floor((min.z + max.z) / 2) + 0.5 }, yaw: 180, box: { min, max }, id: lair(dungeon), monsters }, players);
}
onFallen((dungeon, floor, last) => {
  if (!last || dungeon.mastery < MAX || dungeon.data.manuel) return;
  dungeon.data.manuel = WAITING;
  later(30, () => await_(dungeon, dungeon.party), "Manuel am Ende");
});
// (nach einem Neustart steht er wieder da)
onRoom((dungeon, player, room) => {
  if (room.kind === Kind.BOSS && [WAITING, FIGHTING].includes(dungeon.data.manuel) && dungeon.built(room) && dungeon.data.guards[room.floor]?.dead) await_(dungeon, []);
});
const note = state => ({ lair: id }) => {
  const [, index] = /^dungeon\/(\d+)\/manuel$/.exec(id ?? "") ?? [], dungeon = index && byIndex(+index);
  if (!dungeon || dungeon.data.manuel === BEATEN) return;
  dungeon.data.manuel = state;
  dungeon.save();
};
on("boss_started", note(FIGHTING));
on("boss_asleep", note(WAITING));
on("boss_defeated", note(BEATEN));
