// Der Rat der Herrscher (Java: war/WarCouncil, seit 2.0): Vom Mittag bis zum Abend stehen die Verbündeten in der Halle des Anführers um den Thron und beraten. Wer unerkannt nahe genug
// kommt und lange genug zuhört, kennt danach ihren Plan. Wer entdeckt wird oder die Hand gegen einen Gast erhebt, sprengt den Rat: Ein Verbündeter springt ab, der Krieg kommt später
// und kleiner.
import { system } from "@minecraft/server";
import { emit } from "../../core/bus.js";
import { gameTime } from "../../core/clock.js";
import { sound } from "../../core/fx.js";
import { actionbar, tell } from "../../core/text.js";
import { everyFighter } from "../fighter.js";
import { towards } from "../compass.js";
import { groundY } from "../../core/ray.js";
import { isFirm } from "../../world/ground.js";
import { nameOf } from "../reich/dynasty.js";
import { castlePlace, postsOf } from "../realm/castle.js";
import { fullName, realmOf, seatOf, shortName } from "../realm/realms.js";
import { chores, insults, muster, warriorsOf } from "../realm/warriors.js";
import { DAY, HEARD, W, apart, details, leader, near, overworld, puff, save, say, wars } from "./common.js";

/** So lange (Ticks) beraten sie. / So nah muss man sein, um etwas zu verstehen, und so lange (Sekunden) zuhören. */
const WINDOW = 8000, EARSHOT = 15, LISTEN = 30, LINES = 8;

/** Wo sie sich treffen, so gut man es weiß. */
export function whereabouts(war, player) {
  const realm = leader(war), seat = seatOf(realm), p = player.location, dx = seat.x - p.x, dz = seat.z - p.z;
  return W("council.where", shortName(realm), Math.round(Math.hypot(dx, dz) / 10) * 10, towards(dx, dz), Math.round(seat.x), Math.round(seat.z));
}
/** Der Thronsaal des Anführers: { throne, forward (vom Thron in die Halle), table } – oder nichts, solange die Burg nicht steht. */
function hall(war) {
  const realm = leader(war), place = castlePlace(realm), seat = place && postsOf(place, realm).find(({ role }) => role === "lord");
  if (!seat) return undefined;
  const { x, z } = place.anchor("throne"), [, y] = seat.p, yaw = (seat.yaw ?? 0) * Math.PI / 180, forward = { x: -Math.sin(yaw), z: Math.cos(yaw) }, throne = { x: Math.floor(x) + 0.5, y, z: Math.floor(z) + 0.5 };
  return { throne, forward, table: { x: throne.x + forward.x * 4.5, y, z: throne.z + forward.z * 4.5 } };
}
const guestsOf = war => [...everyFighter()].filter(f => f.w?.guest === war.id && f.entity.isValid);

export function convene(war) {
  const now = gameTime();
  if (now < war.due - WINDOW || war.disturbed) return;
  const room = hall(war);
  if (!room || !overworld().isChunkLoaded(room.throne)) return;
  const { throne, table } = room, players = near(throne, 80);
  if (!players.length) return;
  const guests = guestsOf(war).length ? guestsOf(war) : assemble(war, room);
  if (!guests.length) return;
  // entdeckt?
  for (const f of warriorsOf(war.allies[0], g => g.target?.typeId === "minecraft:player")) {
    const q = f.entity.location;
    if (Math.abs(q.x - throne.x) > 44 || Math.abs(q.y - throne.y) > 20 || Math.abs(q.z - throne.z) > 44 || apart(f.target.location, table) > 40) continue;
    return void disturb(war, f.target);
  }
  if (now % 80 < 20) {
    const speaker = guests[Math.floor(Math.random() * guests.length)], line = 1 + Math.floor(now / 80) % LINES;
    speaker.brain.perform(Math.random() < 0.5 && speaker.brain.look().moves().has("befehl") ? "befehl" : "droht");
    for (const player of players) if (apart(player.location, table) < EARSHOT) actionbar(player, W("council.line", nameOf(speaker.brain), W(`council.line.${line}`, player.name)));
  }
  for (const player of players) {
    if (apart(player.location, table) >= EARSHOT || war.known & HEARD || ++war.heard < LISTEN) continue;
    war.known |= HEARD;
    tell(player, "§a", W("council.heard"));
    tell(player, "§6", details(war));
    emit("feat", { player, id: "kingdoms/war_council" });
    save();
  }
}
/** Die Gäste treffen ein: im Halbkreis vor dem Thron, ihm zugewandt. */
function assemble(war, { throne, forward, table }) {
  const out = [], side = { x: -forward.z, z: forward.x };
  for (let i = 1; i < war.allies.length; i++) {
    const a = (i - war.allies.length * 0.5) * 1.1, across = Math.sin(a) * 2.6, ahead = Math.cos(a) * 1.4;
    const at = clear({ x: table.x + side.x * across + forward.x * ahead, y: throne.y, z: table.z + side.z * across + forward.z * ahead }, forward);
    const yaw = Math.atan2(throne.z - at.z, throne.x - at.x) * 180 / Math.PI - 90, f = muster(overworld(), "lord", realmOf(war.allies[i]), at, { guest: war.id, y: yaw }, yaw);
    if (f) out.push(f);
  }
  return out;
}
/** Ein freier Platz dort oder ein paar Schritte davor und dahinter: Boden der Halle unter den Füßen und Platz für den Kopf (in einem Bergfried ist nach fünf Schritten die Wand),
 *  und wo eine Wache steht, stellt sich kein Herrscher hin. */
function clear(at, forward) {
  let crowded;
  for (const step of [0, 1.3, -1.3, 2.4, -2.4, -3.2]) {
    const spot = { x: at.x + forward.x * step, y: at.y, z: at.z + forward.z * step }, y = groundY(overworld(), { ...spot, y: at.y + 2.1 }, 0.2, 5);
    if (y === undefined || y > at.y + 1.6 || y < at.y - 2 || [0.1, 1.1, 1.9].some(up => [-0.35, 0.35].some(dx => [-0.35, 0.35].some(dz => isFirm(overworld().getBlock({ x: spot.x + dx, y: y + up, z: spot.z + dz })))))) continue;
    spot.y = y;
    if (![...everyFighter()].some(f => f.w && f.entity.isValid && Math.hypot(f.entity.location.x - spot.x, f.entity.location.z - spot.z) < 1 && Math.abs(f.entity.location.y - spot.y) < 3)) return spot;
    crowded ??= spot;
  }
  return crowded ?? at;
}
/** Der Rat ist geplatzt: Die Gäste eilen davon, einer traut dem Bündnis nicht mehr, und der Krieg verschiebt sich um einen Tag. */
function disturb(war, player) {
  if (war.disturbed || war.stage !== "council") return;
  adjourn(war);
  war.disturbed = true;
  war.due += DAY;
  const gone = war.allies.length > 1 && realmOf(war.allies.pop());
  war.total = Math.max(90, Math.round(war.total * 0.75));
  say(war, "§a", gone ? W("council.disturbed.leaves", fullName(gone)) : W("council.disturbed"));
  if (player) {
    emit("feat", { player, id: "kingdoms/war_council" });
    sound(overworld(), "kingdomsatwar:entity.soldier.warcry", player.location, { volume: 1.5, pitch: 0.7 });
  }
  save();
}
/** Die Gäste gehen nach Hause. */
export function adjourn(war) {
  for (const { entity } of guestsOf(war)) {
    puff(entity.location);
    entity.remove();
  }
}
// Wer die Hand gegen einen Gast erhebt, sprengt den Rat (die Gäste selbst sind unverletzlich – sie lassen sich nicht wehrlos töten)
insults.push((f, player) => {
  const war = wars().find(one => one.id === f.w.guest && one.stage === "council");
  if (war && player) system.run(() => player.isValid && disturb(war, player));
});
// Ein Gast, dessen Rat längst vorbei ist (seine Burg war beim Ende nicht geladen)
chores.push(f => {
  if (!f.w.guest || wars().some(war => war.id === f.w.guest && war.stage === "council" && !war.disturbed)) return false;
  f.dead = true;
  f.entity.remove();
  return true;
});
