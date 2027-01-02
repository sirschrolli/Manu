// Die Taubenpost (PigeonPost): Die Taube nimmt die Post ans Bein, steigt auf und ist fort. Je weiter der Weg, desto länger ist sie unterwegs – gut einen
// Block je Tick, höchstens fünf Minuten. Beim Empfänger flattert sie heran, aus der Richtung, aus der sie kommt, gibt ihm die Post und fliegt heim.
// Ist niemand da, wartet sie einen Tag und bringt die Post dann zurück. Post kann auch an einen Ort gehen (das eigene Bett, die eigene Stadt): Dort
// kommt sie in die nächste Truhe.
import { BlockVolume, world } from "@minecraft/server";
import { play } from "../../core/body.js";
import { emit } from "../../core/bus.js";
import { gameTime } from "../../core/clock.js";
import { alive } from "../../core/combat.js";
import { everyone } from "../../core/everyone.js";
import { sound } from "../../core/fx.js";
import { clear, groundY } from "../../core/ray.js";
import { actionbar, t, tell } from "../../core/text.js";
import { every, guard, report } from "../../core/time.js";
import { clamp, dist, facing, flat, norm } from "../../core/vec.js";
import { withLoaded } from "../../world/load.js";
import { cry, takeOff } from "../birds.js";
import { forget, note } from "../bond.js";
import { creatureOf } from "../creatures.js";
import { FOLLOW } from "../pets.js";
import { steer } from "../wings.js";
import { DELIVERING, HOMECOMING, HOMEWARD, OUTBOUND, close, enter, fetch, flightOf, flights, handOver, isCurrent, keep, pickUp, retire, retreat, stow, travels } from "./ledger.js";

const OVER = "minecraft:overworld";
/** Blöcke je Tick; kürzester und längster Weg; so lange steigt sie auf, so lange sucht sie im Anflug; Geduld; so oft sieht sie nach (Ticks). */
const PACE = 1.1, TRAVEL = [100, 6000], DEPART = 50, ARRIVE = 400, LATE = ARRIVE + 200, PATIENCE = 24000, RETRY = 200;
/** Aus dieser Entfernung fliegt sie an; Reisetempo in der Luft; so weit um einen Ort sucht sie eine Truhe. */
const APPROACH = 16, CRUISE = 0.5, CHEST = 8;
export const travel = distance => clamp(Math.round(distance / PACE), ...TRAVEL);

const say = (id, ...parts) => {
  const player = everyone().find(p => p.id === id);
  if (player) tell(player, "§7", t(...parts));
};
const itemName = item => item?.n || { translate: item?.k ?? "item.paper.name" };
/** Er ist da: lebt und ist in der Oberwelt. */
const present = id => everyone().find(p => p.id === id && p.dimension.id === OVER && alive(p) && p.getGameMode() !== "Spectator");

// ------------------------------------------------------------------------------------------- Abschicken
/**
 * Schickt sie mit dem Brief in der Hand los. `to`: { id, name } eines Spielers oder { id, name, place: { x, y, z } } eines Orts in der Oberwelt;
 * `change`: was am Brief noch zu ändern ist; `gift`: { slot, amount } einer Beilage aus dem Inventar.
 */
export function dispatch(sender, pigeon, to, change, gift) {
  const bag = sender.getComponent("minecraft:inventory").container, slot = sender.selectedSlotIndex, main = bag.getItem(gift?.slot ?? slot);
  const at = sender.location, goal = to.place ?? everyone().find(p => p.id === to.id && p.dimension.id === OVER)?.location, due = gameTime() + DEPART + travel(goal ? flat(at, goal) : 0);
  pickUp(pigeon, bag, slot, change, gift);
  const flight = enter(pigeon, { o: sender.id, on: sender.name, r: to.id, rn: to.name, p: to.place, stage: OUTBOUND, due, until: due + PATIENCE, from: [Math.round(at.x), Math.round(at.z)], item: { n: main.nameTag, k: main.localizationKey } });
  forget(sender.id, pigeon.id);
  depart(pigeon, goal);
  cry(creatureOf(pigeon));
  tell(sender, "§7", t("message.kingdomsatwar.carrier_pigeon.sent", to.name, itemName(flight.item)));
  emit("feat", { player: sender, id: "adventure/pigeon_send" });
  return flight;
}
function ready(pigeon, errand, leap) {
  const state = creatureOf(pigeon);
  state.air = false;
  takeOff(state, leap);
  pigeon.triggerEvent("kaw:be_courier");
  state.errand = { ticks: 0, ...errand };
  return state;
}
/** Steigt auf und fliegt in Richtung `goal` davon. */
function depart(pigeon, goal) {
  const to = goal && { x: goal.x - pigeon.location.x, y: 0, z: goal.z - pigeon.location.z };
  ready(pigeon, { away: to && Math.hypot(to.x, to.z) > 0.1 ? norm(to) : facing(pigeon.getRotation().y) }, 0.42);
}

// ------------------------------------------------------------------------------------------- Jeder Tick in der Luft
/** Für birds.js: Solange sie unterwegs ist, lenkt sie nur das hier. */
export function errand(state) {
  const { pet: pigeon, errand: task } = state;
  if (!task) return false;
  const flight = flightOf(pigeon), at = pigeon.location;
  if (!flight) {
    finish(state);
    return true;
  }
  task.ticks++;
  if (task.away) {                                                           // erst steil hinauf, dann weit fort
    const climb = task.ticks < 14 ? 1.3 : 0.5, v = pigeon.getVelocity();
    steer(pigeon, state, { x: at.x + task.away.x * 6, y: at.y + climb * 6, z: at.z + task.away.z * 6 }, CRUISE * 1.8, { turn: 14, ease: 0.2 });
    // fort ist sie nach einer Weile – oder kurz bevor sie die Gegend verlässt, in der sich etwas regt
    if (task.ticks > DEPART || !loaded(pigeon.dimension, { x: at.x + v.x * 5, y: at.y, z: at.z + v.z * 5 })) stow(pigeon, flight);
    return true;
  }
  const target = present(task.goal);
  if (!target || dist(target.location, at) > 48) {
    retreat(pigeon, flight);
    return true;
  }
  // vor ihm in Brusthöhe, ein wenig zur Seite
  const look = facing(target.getRotation().y), aim = { x: target.location.x + look.x * 1.1 - look.z * 0.35, y: target.location.y + 1.12, z: target.location.z + look.z * 1.1 + look.x * 0.35 }, far = dist(at, aim);
  steer(pigeon, state, aim, CRUISE * (far > 6 ? 1.7 : 0.9), { turn: 16, ease: 0.22, slow: 2, lowest: 0.3, direct: 5, look: target.location });
  if (far >= 0.9 && task.ticks <= ARRIVE) return true;
  if (far >= 0.9) pigeon.teleport(aim);
  reached(state, flight, target);
  return true;
}
function loaded(dimension, at) {
  try {
    return dimension.isChunkLoaded(at);
  } catch {
    return false;
  }
}
/** Wieder eine gewöhnliche Taube. */
function finish(state) {
  state.errand = undefined;
  state.pet.triggerEvent("kaw:be_flying");
}
function give(pigeon, player) {
  const given = handOver(pigeon, [player.getComponent("minecraft:inventory").container], player.location);
  if (given) sound(player.dimension, "random.pop", player.location, { volume: 0.4, pitch: 1.2 });
  return !!given;
}
/** Die Post ist abgegeben. (`empty`: Das gilt auch für die Fassung im Bauwerk, in der sie noch steckt, bis die Taube außer Sicht ist.) */
function homeward(flight, from) {
  const back = Math.hypot(flight.from[0] - from.x, flight.from[1] - from.z);
  Object.assign(flight, { stage: HOMEWARD, due: gameTime() + DEPART + travel(back), back: [Math.round(from.x), Math.round(from.z)], empty: true });
  keep();
}
/** Sie ist bei ihm: Der Empfänger bekommt die Post – oder sie ist daheim. */
function reached(state, flight, player) {
  const { pet: pigeon } = state, given = give(pigeon, player);
  cry(state);
  if (flight.stage === DELIVERING) {
    if (given) {
      tell(player, "§6", t("message.kingdomsatwar.carrier_pigeon.delivered", flight.on, itemName(flight.item)));
      if (flight.note) tell(player, "§f„", flight.note, "“");
    }
    emit("feat", { player, id: "adventure/pigeon_receive" });
    say(flight.o, "message.kingdomsatwar.carrier_pigeon.arrived", flight.rn);
    homeward(flight, player.location);
    depart(pigeon, { x: flight.from[0], z: flight.from[1] });
    return;
  }
  if (given) tell(player, "§7", t("message.kingdomsatwar.carrier_pigeon.returned", itemName(flight.item)));
  else actionbar(player, "§7", t("message.kingdomsatwar.carrier_pigeon.home"));
  close(flight, pigeon);
  finish(state);
  note(pigeon, FOLLOW);
}

// ------------------------------------------------------------------------------------------- Ankommen
/** Wo sie auftaucht: aus der Richtung, aus der sie kommt, gut sechzehn Blöcke entfernt und hoch – wo die Sicht frei ist. */
function approachSpot(target, from) {
  const eye = target.getHeadLocation(), { dimension } = target, way = { x: from[0] - eye.x, z: from[1] - eye.z };
  const base = Math.hypot(way.x, way.z) > 1 ? Math.atan2(way.z, way.x) : (target.getRotation().y - 110) * Math.PI / 180;
  for (const far of [APPROACH, 10, 6]) {
    for (let k = 0; k < 8; k++) {
      const a = base + (k % 2 ? -1 : 1) * Math.floor((k + 1) / 2) * Math.PI / 4, x = eye.x + Math.cos(a) * far, z = eye.z + Math.sin(a) * far;
      if (!loaded(dimension, { x, y: eye.y, z })) continue;
      const spot = { x, y: Math.max(eye.y + far * 0.5, (groundY(dimension, { x, y: eye.y, z }, 24, 40) ?? eye.y) + 3), z };
      if (clear(dimension, spot, eye)) return spot;
    }
  }
  const look = facing(target.getRotation().y);                               // drinnen oder unter Tage: dicht neben ihm
  return { x: eye.x + look.x * 2, y: eye.y + 0.3, z: eye.z + look.z * 2 };
}
/** Sie fliegt bei `target` ein. */
function arrive(flight, target, stage) {
  const pigeon = fetch(flight, target.dimension, approachSpot(target, stage === DELIVERING ? flight.from : flight.back ?? flight.from));
  if (!pigeon) return false;
  flight.stage = stage;
  flight.due = gameTime();                                                   // (seit wann sie im Anflug ist: checkPost holt sie zurück, wenn es zu lange dauert)
  flight.e = pigeon.id;
  keep();
  ready(pigeon, { goal: target.id }, 0);
  return true;
}
/** Post an einen Ort: Sie lädt seine Gegend, legt alles in die nächste Truhe (sonst auf den Boden) und kehrt um. */
async function leaveAt(flight) {
  const { p: place } = flight, dimension = world.getDimension(OVER), at = { x: place.x + 0.5, y: place.y + 1.2, z: place.z + 0.5 };
  await withLoaded(dimension, { x0: place.x - CHEST, z0: place.z - CHEST, x1: place.x + CHEST, z1: place.z + CHEST }, () => {
    const pigeon = fetch(flight, dimension, at);
    if (!pigeon) return;
    const box = new BlockVolume({ x: place.x - CHEST, y: place.y - 4, z: place.z - CHEST }, { x: place.x + CHEST, y: place.y + 4, z: place.z + CHEST });
    const chests = [...dimension.getBlocks(box, { includeTypes: ["minecraft:chest", "minecraft:barrel", "minecraft:trapped_chest"] }, true).getBlockLocationIterator()].sort((a, b) => dist(a, at) - dist(b, at));
    const given = handOver(pigeon, chests.map(spot => dimension.getBlock(spot)?.getComponent("minecraft:inventory")?.container).filter(Boolean), at);
    say(flight.o, given?.stored ? "kaw.begleiter.post.stored" : "kaw.begleiter.post.dropped", itemName(flight.item), flight.rn);
    homeward(flight, place);
    stow(pigeon, flight);
  }, "post");
}

const placing = new Set();
/** Sieht alle Reisen durch: wer ankommt, wer wartet, wer umkehrt. */
export function checkPost() {
  const time = gameTime();
  for (const flight of flights()) {
    if (time < flight.due || placing.has(flight.id)) continue;
    if (flight.stage === OUTBOUND && flight.p) {
      placing.add(flight.id);
      leaveAt(flight).catch(error => {
        report("Taubenpost: Ort", error);
        flight.due = gameTime() + RETRY;
      }).finally(() => placing.delete(flight.id));
    } else if (flight.stage === OUTBOUND) {
      const to = present(flight.r);
      if (to && arrive(flight, to, DELIVERING)) continue;
      if (time >= flight.until) {                                            // niemand da: mit der Post zurück
        say(flight.o, "message.kingdomsatwar.carrier_pigeon.not_found", flight.rn);
        Object.assign(flight, { stage: HOMEWARD, due: time + TRAVEL[0] * 3 });
      } else flight.due = time + RETRY;
      keep();
    } else if (flight.stage === HOMEWARD) {
      const lord = present(flight.o);
      if (lord && arrive(flight, lord, HOMECOMING)) continue;
      flight.due = time + RETRY;
      keep();
    } else {
      const pigeon = world.getEntity(flight.e);
      if (!pigeon?.isValid) {
        // Die Taube im Anflug ist mit ihrer Gegend entladen: Im Buch liegt ihre letzte Fassung, und die taucht jetzt anderswo auf
        Object.assign(flight, { stage: flight.stage === DELIVERING ? OUTBOUND : HOMEWARD, due: time + TRAVEL[0] });
        keep();
        // Längst müsste sie da sein: Sie hängt irgendwo im Anflug fest. Zurück ins Buch, gleich kommt sie noch einmal
      } else if (time > flight.due + LATE) retreat(pigeon, flight);
    }
  }
}
every(20, guard("Taubenpost", checkPost), "Taubenpost");

/** Für `load`: Eine Taube mit Reise, die noch in der Welt steht – ein Rest vom letzten Mal. Gilt sie noch, geht sie zurück ins Buch, sonst ist sie ein Doppel (auch wenn die Reise inzwischen
 *  zu Ende ist: Der Empfänger ging, kaum dass sie abgegeben hatte, und nahm sein Land mit). */
export function stray(state) {
  const { pet: pigeon } = state;
  if (!travels(pigeon) || state.errand) return false;
  const flight = flightOf(pigeon);
  if (!flight) return retire(pigeon);
  if (!isCurrent(pigeon)) pigeon.remove();
  else retreat(pigeon, flight);
  return true;
}
