// Weit fort von jedem Spieler steht für Wesen die Zeit still: Bedrock lässt nur vier Chunks rings um jeden leben (in Java sind es zehn), auf einem Realm lässt sich
// das nicht ändern. Das Drachenhorn aber schickt Drachen bis zu 160 Blöcke weit – sie blieben auf halbem Weg in der Luft stehen. Darum ist der Ort geladen, an den sie
// sollen, bis ihr Befehl erledigt ist.
// Bis 1.0.12 nahm jeder sein Stück Land mit, drei mal drei Chunks, die ihm vorausgingen. Er fliegt aber schneller, als neues Land entsteht: Auf jedem dritten Flug
// geriet er darüber hinaus und hing dort fest, 40 bis 66 Blöcke vor dem Ziel. Zwischen dem Rand des lebendigen Landes und dem Ziel gibt es nichts, worüber er fliegen
// könnte, und niemanden, der ihn dabei sähe – diese Strecke überspringt er jetzt. Ist der Ort noch nicht da, kreist er so lange vor dem Rand.
import { system } from "@minecraft/server";
import { everyoneIn } from "../../core/everyone.js";
import { report } from "../../core/time.js";
import { flat, yawTo } from "../../core/vec.js";
import { NotNow, withLoaded } from "../../world/load.js";
import { steer } from "../wings.js";

/** Das Land um ein Ziel (Blöcke): So weit reicht es – ein Sturzflug trägt ihn bis zu fünfzig fort –, und so nah ist er dort */
const REACH = 56, THERE = 50;
/** So weit vor dem Ziel kommt er heraus; ist dort nur Fels, näher */
const ARRIVES = [40, 28, 16];
/** Steht jemand so nah am Ziel, lebt dort alles von selbst. So weit darf sich ein Ziel bewegen, bis das Land ihm nachrückt */
const LIVELY = 24, DRIFT = 24;
/** So weit voraus muss Land sein. Kommt er so viele Ticks nicht vom Fleck, steht dort die Zeit still (nah am Ziel ist es eher ein Fels, um den er noch herumfindet) */
const AHEAD = 20, STUCK = 12, STUCK_THERE = 40;

/** Geladene Ziele: { world, at, line, ready, over, users } – alle Drachen, die ein Horn an denselben Ort schickt, teilen sich eines */
const lands = [];
/** Drache -> { now, next }: das Land, das er hat, und das, auf das er wartet, wenn ihm das Ziel davonläuft */
const trips = new Map();

function claim(dimension, { x, z }) {
  const shared = lands.find(land => !land.over && land.world === dimension.id && flat(land.at, { x, z }) <= DRIFT / 2);
  if (shared) return shared;
  let line = 0;
  while (lands.some(land => land.line === line)) line++;
  const land = { world: dimension.id, at: { x, z }, line, ready: false, over: false, users: new Set() };
  const over = () => Object.assign(land, { over: true, ready: false });
  lands.push(land);
  withLoaded(dimension, { x0: Math.floor(x) - REACH, z0: Math.floor(z) - REACH, x1: Math.floor(x) + REACH, z1: Math.floor(z) + REACH }, async () => {
    land.ready = true;
    while (land.users.size) await system.waitTicks(10);
    over();
  }, `drache${line}`).catch(error => {
    if (!(error instanceof NotNow)) report("Land des Drachen", error);
  }).finally(() => {
    over();
    lands.splice(lands.indexOf(land), 1);
  });
  return land;
}

/** Wohin ihn sein Befehl führt */
const goalOf = ({ order, foe }) => order.at ?? (foe?.isValid ? foe.location : order.last);
const someoneAt = (dimension, goal) => everyoneIn(dimension.id).some(player => flat(player.location, goal) < LIVELY);

/** Alle zehn Ticks, solange er einen Befehl hat: Das Land um sein Ziel bleibt geladen. */
export function takeLand(state) {
  const { id, dragon: { dimension } } = state, goal = goalOf(state);
  if (!goal || someoneAt(dimension, goal)) return leaveLand(id);
  const trip = trips.get(id) ?? {}, fits = land => land && !land.over && land.world === dimension.id && flat(land.at, goal) <= DRIFT;
  trips.set(id, trip);
  if (fits(trip.now)) {
    trip.next?.users.delete(id);
    trip.next = undefined;
    return undefined;
  }
  if (!fits(trip.next)) {
    trip.next?.users.delete(id);
    trip.next = claim(dimension, goal);
    trip.next.users.add(id);
  }
  if (trip.next.ready || !trip.now || trip.now.over) {                       // (das alte behält er, bis das neue da ist)
    trip.now?.users.delete(id);
    trip.now = trip.next;
    trip.next = undefined;
  }
  return undefined;
}
/** Er ist zurück, oder der Befehl ist aufgehoben. */
export function leaveLand(id) {
  const trip = trips.get(id);
  if (!trip) return;
  trips.delete(id);
  trip.now?.users.delete(id);
  trip.next?.users.delete(id);
}

/** Er überspringt die Strecke bis kurz vor das Ziel. Nein, wenn dort nirgends Platz für ihn ist. */
function hop(state, goal, way, nearer) {
  const { dragon, order } = state, { dimension, location: at } = dragon, tall = dragon.getAABB().extent.y * 2;
  if ((order.tries ?? 0) > system.currentTick) return false;
  for (const before of nearer ? ARRIVES.slice(1) : ARRIVES) {
    const x = goal.x - way.x * before, z = goal.z - way.z * before;
    for (const y of [Math.max(at.y, goal.y + 14), goal.y + 26, goal.y + 40, goal.y + 8]) {
      if (y + tall >= dimension.heightRange.max || !dragon.tryTeleport({ x, y, z }, { checkForBlocks: true, keepVelocity: false })) continue;
      // Er kommt aus der Richtung, in die er flog, und ist schon in Fahrt
      Object.assign(state, { v: { x: way.x * 0.6, y: 0, z: way.z * 0.6 }, yaw: yawTo({ x, z }, goal), last: undefined, seldom: undefined, blocked: 0 });
      order.hold = undefined;
      return true;
    }
  }
  order.tries = system.currentTick + 20;
  return false;
}

/** Jeden Tick im Kriegsflug, bevor er sein Ziel anfliegt. Ja: Er kreist noch vor dem Rand des Landes, kehrt an ihm um oder ist eben hinübergesprungen. */
export function crossing(state) {
  const { id, dragon, order, v } = state, goal = goalOf(state);
  if (!goal) return false;
  const { dimension, location: at } = dragon, far = flat(at, goal), land = trips.get(id)?.now, ready = land ? land.ready : someoneAt(dimension, goal);
  const way = far > 1 ? { x: (goal.x - at.x) / far, z: (goal.z - at.z) / far } : { x: 0, z: 0 }, pace = Math.hypot(v?.x ?? 0, v?.z ?? 0);
  const ahead = pace > 0.1 ? { x: v.x / pace, z: v.z / pace } : way, spot = (to, much) => ({ x: at.x + to.x * much, y: at.y, z: at.z + to.z * much });
  const shut = [spot(way, Math.min(AHEAD, far)), spot(ahead, AHEAD)].find(place => !dimension.isChunkLoaded(place));
  if (ready) {
    order.hold = undefined;
    const stuck = (state.blocked ?? 0) >= (far > THERE ? STUCK : STUCK_THERE);
    if (far > THERE ? shut || stuck : stuck && far > ARRIVES[1]) return hop(state, goal, way, far <= THERE);
    if (!shut || far <= THERE && ahead.x * way.x + ahead.z * way.z > 0) return false;
    steer(dragon, state, { x: goal.x, y: at.y, z: goal.z }, 0.85, { turn: 7 });      // hinaus ins Nichts geht es nicht
    return true;
  }
  if (order.hold && dimension.isChunkLoaded(order.hold.shut)) order.hold = undefined;
  else if (!order.hold && shut) order.hold = { shut, at: { x: at.x - ahead.x * 14, y: at.y, z: at.z - ahead.z * 14 } };
  if (!order.hold) return false;
  order.orbit += 0.06;
  steer(dragon, state, { x: order.hold.at.x + Math.cos(order.orbit) * 9, y: order.hold.at.y, z: order.hold.at.z + Math.sin(order.orbit) * 9 }, 0.5, { turn: 7 });
  return true;
}
