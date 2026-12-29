// Die Wachtürme an den Grenzen: Wer mit einem Reich im Krieg liegt und in Sicht kommt, den meldet die Turmwache – die Glocke ruft eine Streife, die ihm zwei
// Minuten lang nachsetzt und dann heimkehrt. Höchstens alle fünf Minuten.
import { world } from "@minecraft/server";
import { emit } from "../../core/bus.js";
import { alive } from "../../core/combat.js";
import { everyone } from "../../core/everyone.js";
import { sound } from "../../core/fx.js";
import { t, tell } from "../../core/text.js";
import { dist } from "../../core/vec.js";
import { standNear } from "../../core/walk.js";
import { gameTime } from "../../core/clock.js";
import { roomFor } from "../fighter.js";
import { sideOf } from "../sides.js";
import { favourites } from "./muster.js";
import { has, shortName } from "./realms.js";
import { alarms, chores, engage, keep, muster, vanish } from "./warriors.js";

const COOLDOWN = 6000, HUNT = 2400;
/** Wer auf Streife geht: ein Bergfried schickt zwei, eine Burg drei, größere vier; ein großes Heer einen mehr. Eine Lieblingstruppe des Reichs ist dabei und ein Späher mit seinem Horn. */
export function patrol(realm) {
  const n = ({ keep: 2, castle: 3 }[realm.seat] ?? 4) + (has(realm, "host") ? 1 : 0), rest = [has(realm, "marksmen") ? "longbowman" : "archer", favourites(realm)[0], "scout", "crossbowman"];
  return [has(realm, "cavalry") ? "lancer" : "footman", ...Array.from({ length: n - 1 }, (_, i) => rest[i % 4])];
}
export function sendPatrol(f, target) {
  const [x, y, z] = f.w.tower, { dimension } = f.entity, out = [];
  for (const role of patrol(f.realm).slice(0, roomFor(dimension, target.location))) {
    const a = Math.random() * Math.PI * 2, d = 4 + Math.random() * 3, spot = standNear(dimension, { x: x + Math.cos(a) * d, y, z: z + Math.sin(a) * d }, { to: 3, up: 5, down: 6 });
    if (!spot) continue;
    const goal = target.location, man = muster(dimension, role, f.realm, spot, { raid: "patrol", goal: [Math.floor(goal.x), Math.floor(goal.y), Math.floor(goal.z)], hunt: { home: [Math.floor(spot.x), Math.floor(spot.y), Math.floor(spot.z)], prey: target.id, until: gameTime() + HUNT } });
    if (man) engage(man, target, true), out.push(man);
  }
  return out;
}
alarms.push((f, target) => {
  if (!f.w.tower) return false;
  const now = gameTime();
  if (now - (f.w.alarm ?? -COOLDOWN) < COOLDOWN) return true;
  f.w.alarm = now;
  keep(f);
  const at = f.entity.location, lord = sideOf(target).lord;
  sound(f.entity.dimension, "block.bell.use", at, { volume: 3, pitch: 0.75 });
  for (const player of everyone()) {
    if (player.id !== target.id && player.id !== lord || player.dimension.id !== f.entity.dimension.id || dist(player.location, at) > 80) continue;
    tell(player, "§c", t("realm.kingdomsatwar.tower.alarm", shortName(f.realm)));
    emit("feat", { player, id: "kingdoms/watchtower" });
  }
  sendPatrol(f, target);
  return true;
});
// Die Streife zieht dorthin, wo der Gejagte zuletzt war; ist die Zeit um, kehrt sie heim
chores.push(f => {
  const { hunt } = f.w;
  if (!hunt) return false;
  const now = gameTime(), p = f.entity.location;
  if (now < hunt.until) {
    const prey = !f.target && world.getEntity(hunt.prey);
    if (prey?.isValid && alive(prey) && prey.dimension.id === f.entity.dimension.id && dist(prey.location, p) < 64) f.w.goal = [Math.floor(prey.location.x), Math.floor(prey.location.y), Math.floor(prey.location.z)];
    return false;
  }
  if (f.w.goal !== hunt.home) {
    f.w.goal = hunt.home;
    if (f.target && dist(f.target.location, p) > 12) f.target = undefined;
  }
  if (Math.hypot(p.x - hunt.home[0], p.z - hunt.home[2]) > 4.5 && now < hunt.until + HUNT) return false;
  vanish(f);
  return true;
});
