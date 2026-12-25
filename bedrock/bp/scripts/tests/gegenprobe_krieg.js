// Gegenprobe der Kriegskapitel mit frischen Augen (docs/abdeckung/gegenprobe_be_krieg.md): was dort gefunden und behoben wurde, bleibt behoben.
import { probe } from "./lib/probe.js";
import { castlePlace } from "../war/realm/castle.js";
import { realmOf } from "../war/realm/realms.js";
import { warriorsOf } from "../war/realm/warriors.js";
import { CELL, enter, entryAt, isSettled, PLANNED, placesNear, settle } from "../world/places.js";
import { prepareUnique, settleCell } from "../world/plan.js";
import { greatSeats } from "../world/realms.js";

const say = (...x) => console.warn(`[KAW] Gegenprobe Krieg: ${x.map(v => (typeof v === "string" ? v : JSON.stringify(v))).join(" ")}`);
const cell = v => Math.floor(v / CELL);
const castles = (dimension, id) => placesNear(dimension, { x: 0, z: 0 }, 6000, "realm_castle", true).filter(place => place.entry.r === id);

probe("Gegenprobe Krieg: Stammburgen", async ({ ok, equal, player, dimension, wait }) => {
  const { me } = await player(), seats = greatSeats(), count = () => seats.map(seat => castles(dimension, seat.id).length);
  await prepareUnique();
  equal(count(), [1, 1, 1, 1], "jede Stammburg ist genau einmal vorgemerkt");
  await prepareUnique();
  equal(count(), [1, 1, 1, 1], "auch nach dem nächsten Start");
  // So sah es in alten Welten aus: Die Burg wartet in einem Feld, das schon erledigt ist (sie entstünde nie), und ist doppelt vorgemerkt
  const seat = seats.find(s => s.id !== "eisenmark"), [home] = castles(dimension, seat.id), cx = cell(home.x), cz = cell(home.z);
  const near = [[1, 0], [-1, 0], [0, 1], [0, -1]].map(([a, b]) => [cx + a, cz + b]).find(([a, b]) => !entryAt("overworld", a, b) && !isSettled("overworld", a, b));
  enter("overworld", ...near, { k: "realm_castle", v: seat.variant, p: [near[0] * CELL + 128, 64, near[1] * CELL + 128], s: PLANNED, r: seat.id });
  settle("overworld", cx, cz);
  equal(castles(dimension, seat.id).length, 2, "zweimal vorgemerkt");
  await prepareUnique();
  const left = castles(dimension, seat.id);
  equal(left.map(place => place.key), [near.join(",")], "geblieben ist die, die noch entstehen kann");
  settle("overworld", ...near);
  await prepareUnique();
  const [again] = castles(dimension, seat.id);
  ok(again && !isSettled("overworld", cell(again.x), cell(again.z)), `im erledigten Feld entstünde sie nie: ${again?.key}`);
  // Eisenmark liegt in der Welt der Proben vier Blöcke vom Rand seines Feldes: Dort fand die große Burg früher keinen Platz, und das Reich fiel aus
  let place, plan;
  for (let i = 0; i < 4 && !place; i++) {
    [plan] = castles(dimension, "eisenmark");
    if (!plan) break;
    me.teleport({ x: plan.x, y: 220, z: plan.z });
    await settleCell("overworld", cell(plan.x), cell(plan.z));
    place = castlePlace(realmOf("eisenmark"));
  }
  if (!ok(!!place, "die Burg Eisenmark steht nicht")) return;
  const { box } = place, x0 = cell(place.x) * CELL, z0 = cell(place.z) * CELL;
  ok(box.x0 >= x0 && box.z0 >= z0 && box.x1 < x0 + CELL && box.z1 < z0 + CELL, `ragt aus ihrem Feld: ${JSON.stringify(box)}`);
  for (let i = 0; i < 30 && warriorsOf("eisenmark").length < 28; i++) {
    me.teleport({ x: place.x, y: place.y + 60, z: place.z });
    await wait(20);
  }
  equal(warriorsOf("eisenmark").length, 28, "die Besatzung");
  say("Eisenmark steht bei", place.x, place.y, place.z, "Sitz", seats.find(s => s.id === "eisenmark").x, seats.find(s => s.id === "eisenmark").z);
}, { seconds: 200 });
