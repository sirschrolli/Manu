// Das Heerlager: Zelte und Feldküchen rings um die Soldaten. Beide Blöcke melden sich selbst (ihr Takt), so muss niemand die Gegend absuchen: Hier
// steht, welche es gibt. Ein Soldat, der zu einem Zelt unterwegs ist, hält es sich frei, bis er darin liegt.
import { system, world } from "@minecraft/server";
import { block } from "../../core/components.js";
import { ask, emit } from "../../core/bus.js";
import { setShare } from "../fighter.js";
import { particle } from "../../core/fx.js";
import { actionbar, t } from "../../core/text.js";
import { isNight } from "../../core/sky.js";
import { go, halt, pace } from "../march.js";
import { duty } from "../army/brain.js";
import { lordOf, note, salute } from "../army/men.js";
import { hands, rest } from "../blows.js";
import { FOLLOW, PATROL } from "../army/types.js";
import { kitchensNear } from "./kitchen.js";

export const RANGE = 24;
const TENT = "kingdomsatwar:tent", SIDE = { north: [0, -1], south: [0, 1], east: [1, 0], west: [-1, 0] };
/** Ort des Kopfteils -> { dimension, at, side (vom Fuß zum Kopf), seen, who, until, sleeper } */
const tents = new Map();
const keyOf = (dimension, p) => `${dimension.id}|${Math.floor(p.x)},${Math.floor(p.y)},${Math.floor(p.z)}`;

/** Der ganze Zeltblock: { head, foot, side } – oder nichts. Der erste Teil ist der Fuß (der Eingang), der zweite liegt in Blickrichtung. */
function parts(b) {
  if (b?.typeId !== TENT) return undefined;
  const p = b.permutation, side = SIDE[p.getState("minecraft:cardinal_direction")] ?? [0, -1], at = b.location, first = p.getState("minecraft:multi_block_part") === 0;
  const other = { x: at.x + side[0] * (first ? 1 : -1), y: at.y, z: at.z + side[1] * (first ? 1 : -1) };
  return first ? { foot: at, head: other, side } : { foot: other, head: at, side };
}
function enter(b) {
  const tent = parts(b);
  if (!tent) return undefined;
  const key = keyOf(b.dimension, tent.head), known = tents.get(key);
  if (known) {
    known.seen = system.currentTick;
    return known;
  }
  const entry = { key, dimension: b.dimension, seen: system.currentTick, until: 0, ...tent };
  tents.set(key, entry);
  return entry;
}
const stands = tent => {
  try {
    return tent.dimension.getBlock(tent.head)?.typeId === TENT;
  } catch {
    return false;
  }
};
export function tentsNear(dimension, at, radius = RANGE) {
  const out = [];
  for (const tent of tents.values()) {
    const d = Math.hypot(tent.head.x - at.x, tent.head.y - at.y, tent.head.z - at.z);
    if (tent.dimension.id === dimension.id && d <= radius) {
      if (stands(tent)) out.push([d, tent]);
      else tents.delete(tent.key);
    }
  }
  return out.sort((a, b) => a[0] - b[0]).map(e => e[1]);
}
function freeTent(f, now) {
  return tentsNear(f.entity.dimension, f.entity.location).find(tent => tent.key !== f.yielded && (!tent.sleeper?.entity.isValid || tent.sleeper === f) && (tent.until < now || tent.who === f.id) && !tent.player);
}
/** Für den Feldherrentisch: { tents, meals } – meals −1: keine Feldküche. */
export function campInfo(dimension, at) {
  const kitchens = kitchensNear(dimension, at);
  return { tents: tentsNear(dimension, at).length, meals: kitchens.length ? kitchens.reduce((sum, k) => sum + k.meals, 0) : -1 };
}

// ------------------------------------------------------------------------------------------------ Nachtruhe
const occupy = (tent, on) => {
  for (const p of [tent.head, tent.foot]) {
    const b = tent.dimension.getBlock(p);
    if (b?.typeId === TENT) b.setPermutation(b.permutation.withState("kaw:occupied", on));
  }
};
function wantsRest(f, now) {
  const { me, entity } = f;
  if (!me.n || !isNight(entity) || ask("sleepless", {}, false)) {
    f.yielded = undefined;
    return false;
  }
  if (f.target || now - f.lastHurt < 200 || f.mount || me.lv) return false;
  const lord = lordOf(me);
  return me.m === FOLLOW && lord?.isSleeping && Math.hypot(lord.location.x - entity.location.x, lord.location.z - entity.location.z) < 48 || !me.ca && me.m === PATROL;
}
/** Steht auf; wer bis zum Morgen lag und nicht hungert, ist heil. */
export function rise(f) {
  const tent = f.tent;
  f.tent = undefined;
  if (!tent) return;
  if (tent.who === f.id) tent.until = 0;
  if (tent.sleeper !== f) return;
  tent.sleeper = undefined;
  if (stands(tent)) occupy(tent, false);
  if (!f.entity.isValid) return;
  rest(f, 0);
  f.entity.teleport({ x: tent.foot.x + 0.5 - tent.side[0], y: tent.foot.y, z: tent.foot.z + 0.5 - tent.side[1] });
  if (!isNight(f.entity) && system.currentTick - f.asleep > 40 && !f.me.hu) {
    setShare(f, 1);
    const p = f.entity.location;
    particle(f.entity.dimension, "happy_villager", { ...p, y: p.y + 1.6 }, { count: 6, spread: 0.3 });
    salute(f);
    note(f);
    const lord = lordOf(f.me);
    if (lord) emit("feat", { player: lord, id: "kingdoms/camp_rest" });
  }
}
duty((f, now) => {
  if (!f.tent) {
    if (now < (f.drowsy ?? 0)) return false;
    f.drowsy = now + 40;
    if (!wantsRest(f, now)) return false;
    const tent = freeTent(f, now);
    if (!tent) return false;
    Object.assign(tent, { who: f.id, until: now + 200 });
    Object.assign(f, { tent, setOut: now });
    hands(f, 0);
  }
  const { tent, entity } = f;
  if (!wantsRest(f, now) || !stands(tent)) {
    rise(f);
    return false;
  }
  if (tent.sleeper === f) {
    if (now % 40 < 4) entity.teleport(lying(tent), { rotation: { x: 0, y: bedYaw(tent) } });
    return true;
  }
  tent.until = now + 200;
  const door = { x: tent.foot.x + 0.5 - tent.side[0], y: tent.foot.y, z: tent.foot.z + 0.5 - tent.side[1] };
  if (go(f, door, { speed: pace(f.type.speed, 0.9), reach: 1.1 }) === "there") {
    halt(f);
    tent.sleeper = f;
    f.asleep = now;
    entity.teleport(lying(tent), { rotation: { x: 0, y: bedYaw(tent) } });
    rest(f, 1);
    occupy(tent, true);
  } else if (now - f.setOut > 600) {
    f.yielded = tent.key;
    rise(f);
  }
  return true;
});
const lying = tent => ({ x: tent.head.x + 0.5 - tent.side[0] * 0.5, y: tent.head.y + 0.1, z: tent.head.z + 0.5 - tent.side[1] * 0.5 });
const bedYaw = tent => Math.atan2(tent.side[0], -tent.side[1]) * 180 / Math.PI;

// ------------------------------------------------------------------------------------------------ Selbst im Zelt schlafen
block("kingdomsatwar:tent", {
  onTick({ block: b }) {
    const tent = enter(b);
    // (Wer darin lag, als das Land entladen wurde oder der Server anhielt, deckte es für immer zu)
    if (tent && !tent.sleeper && b.permutation.getState("kaw:occupied")) occupy(tent, false);
  },
  onPlace: ({ block: b }) => void enter(b),
  onPlayerInteract({ player, block: b, dimension }) {
    const tent = enter(b);
    if (!player || !tent) return;
    if (dimension.id !== "minecraft:overworld") return void actionbar(player, "§c", t("camp.kingdomsatwar.tent.no_rest"));
    // liegt ein eigener Soldat darin, macht er Platz
    if (tent.sleeper?.entity.isValid) {
      if (tent.sleeper.me.o !== player.id) return void actionbar(player, "§7", t("tile.bed.occupied"));
      tent.sleeper.yielded = tent.key;
      rise(tent.sleeper);
    }
    ask("lie_down", { player, at: tent.head, side: tent.side }, undefined) ?? bedDown(player, tent);
  },
});
import { bedDown } from "./bed.js";

world.afterEvents.entityRemove.subscribe(({ removedEntityId }) => {
  for (const tent of tents.values()) if (tent.sleeper?.id === removedEntityId) tent.sleeper = undefined, stands(tent) && occupy(tent, false);
});
