// Der Basilisk (3.4.0): Er richtet sich auf, spreizt die Kragen und starrt drei Sekunden lang. Wen er dabei vor sich sieht, in den kriecht der Stein
// (stone.js). Ein erhobener Schild wirft ihm seinen Blick zurück: Nach einer Sekunde wird er selbst zu Stein – reglos und spröde.
import { play, pose } from "../../core/body.js";
import { emit } from "../../core/bus.js";
import { soon } from "../../core/time.js";
import { dist, dot, norm, sub } from "../../core/vec.js";
import { beast } from "../fight.js";
import { players, sees, valid } from "../foes.js";
import { own, sparks } from "../fx.js";
import { wear } from "../../gear/lib.js";
import { blocking, carries } from "../shield.js";
import { gaze, petrified, rubble } from "../stone.js";
import { middle } from "../strike.js";

const BASILISK = "kingdomsatwar:basilisk", RANGE = 18, STARE = 60, STONE = 110, MIRROR = 20, GAZE = 0xd6f55a, GLINT = 0xeaf6ff;
const immune = e => e.typeId === BASILISK || e.typeId === "kingdomsatwar:stone_statue" || e.getComponent("minecraft:type_family")?.hasTypeFamily("kaw_boss");
const mirror = player => ["Offhand", "Mainhand"].some(slot => player.getComponent("minecraft:equippable")?.getEquipment(slot)?.typeId === "kingdomsatwar:mirror_shield");
/** Ein Funke irgendwo auf dem Strahl; dicht vor den Augen des Opfers bleibt er weg. */
function beam(dimension, from, to, color, start = 0.3, end = 1.6) {
  const d = sub(to, from), far = Math.hypot(d.x, d.y, d.z), lo = start / far, hi = 1 - end / far;
  if (hi <= lo) return;
  for (let i = 0; i < 2; i++) {
    const share = lo + Math.random() * (hi - lo);
    sparks(dimension, { x: from.x + d.x * share, y: from.y + d.y * share, z: from.z + d.z * share }, color, { count: 2, wide: 0.05, high: 0.05, life: 0.5, size: 0.8 });
  }
}

const stare = {
  windup: 20, cooldown: [140, 80], first: 60, reach: [0, RANGE], sight: true, longest: 260,
  begin(f) {
    pose(f.mob, "spread", true);
    own(f.mob, "rear", 1.6);
  },
  act(f, t) {
    const { mob, dimension } = f;
    if (f.b !== undefined) {
      // zu Stein geworden durch den eigenen Blick
      if (t < f.b) return true;
      stony(mob, false);
      own(mob, "crumble", 1.5, 0.9);
      rubble(mob, 40);
      return false;
    }
    if (t === 0) own(mob, "gaze", 1.6), (f.data.seen = new Map());
    f.steer(7);
    mob.setRotation({ x: 0, y: f.yaw });
    const way = f.forward, eyes = f.beside(0, 0.5, 0.9);
    const list = players().filter(p => p.fair && p.player.isValid && p.dimension === dimension.id && dist(p.at, mob.location) < RANGE).map(p => p.player);
    if (f.target && f.target.typeId !== "minecraft:player" && valid(f.target)) list.push(f.target);
    for (const victim of list) {
      const head = victim.getHeadLocation(), to = sub(head, eyes), flat = Math.hypot(to.x, to.z) || 1;
      if ((to.x * way.x + to.z * way.z) / flat < 0.45 || immune(victim)) continue;
      if (t % 4 === 0 || !f.data.seen.has(victim.id)) f.data.seen.set(victim.id, sees(mob, victim));
      if (!f.data.seen.get(victim.id)) continue;
      const looks = victim.typeId === "minecraft:player" ? -dot(victim.getViewDirection(), norm(to)) : 0;
      if (looks > 0.7 && blocking(victim)) {
        const before = f.n;
        f.n += mirror(victim) ? 2 : 1;
        const shield = { x: head.x - to.x / flat * 0.7, y: head.y - 0.35, z: head.z - to.z / flat * 0.7 };
        if (t % 2 === 0) beam(dimension, eyes, shield, GAZE), beam(dimension, shield, eyes, GLINT);
        if (!before || Math.floor(before / 10) !== Math.floor(f.n / 10)) {
          dimension.playSound("item.shield.block", victim.location, { volume: 0.7, pitch: 1.4 });
          // Sein Blick nagt am Schild; der Spiegelschild trägt keinen Kratzer davon
          if (!mirror(victim)) wear(victim, 1, carries(victim, "Offhand") ? "Offhand" : "Mainhand");
        }
        if (f.n < MIRROR) continue;
        f.b = t + STONE;
        pose(mob, "spread", false);
        stony(mob, true);
        own(mob, "petrify", 1.6, 0.8);
        rubble(mob, 40);
        emit("feat", { player: victim, id: "adventure/basilisk_mirror" });
        return true;
      }
      if (petrified(victim)) continue;
      gaze(victim, looks > 0.93 ? 2 : 1);
      if (t % 2 === 0) beam(dimension, eyes, middle(victim, 0.6), GAZE);
    }
    return t < STARE;
  },
  end(f) {
    pose(f.mob, "spread", false);
    if (f.b !== undefined) stony(f.mob, false);
  },
};
/** Graue, rissige Haut, solange er Stein ist (rp: basilisk_stone). */
const stony = (mob, on) => mob.isValid && mob.setProperty("kingdomsatwar:stone", on ? 1 : 0);

beast(BASILISK, {
  color: GAZE,
  arts: { stare }, passing: ["spread"],
  start: (f, fresh) => void (fresh || stony(f.mob, false)),                  // (endete die Welt, während er Stein war, weiß es niemand mehr)
  guard(f, hit) {
    if (f.phase !== "act" || f.b === undefined) return;
    hit.amount *= 1.33;
    soon(() => f.mob.isValid && rubble(f.mob, 12), "Basilisk");
  },
  struck: f => void (f.phase === "idle" && play(f.mob, "attack", { quiet: true })),
});
