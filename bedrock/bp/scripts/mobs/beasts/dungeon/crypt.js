// Gruft: Grabwächter (Schildstoß, Grabesruf), Gruftkriecher (springt an), Knochenrufer (Splitterfächer, ruft Gebeine, entrückt sich) und Klagegeist
// (Klageschrei, saugt Leben).
import { play } from "../../../core/body.js";
import { heal } from "../../../core/combat.js";
import { read, write } from "../../../core/store.js";
import { soon } from "../../../core/time.js";
import { dist, facing, norm, rand, sub, yawTo } from "../../../core/vec.js";
import { remember } from "../../foes.js";
import { CALL, dust, ground, own, shock, snd, sparks } from "../../fx.js";
import { fan, lead } from "../../shots.js";
import { middle } from "../../strike.js";
import { circle, effect, halt, hop, leapAt, slow } from "../lib.js";
import { dungeon, num } from "./lib.js";

const BONE = 0xe6dfca;

dungeon("grave_warden", {
  shield_bash(f) {
    const { mob, target } = f;
    dust(f.dimension, f.beside(0, 0.9, 0.5), 0x8c8c86, { count: 16, wide: 0.3, high: 0.4, speed: 1.4, rise: -3, size: 1.3 });
    snd(mob, "item.shield.block", 1.4, 0.6);
    snd(mob, "dig.stone", 1.2, 0.6);
    if (target?.isValid && f.distance <= 3.4 && f.inFront(target, 80) && f.burn(target, 4)) {
      f.knock(target, 1.4, 0.18);
      slow(target, 50, 1);
      effect(target, "nausea", 60);
    }
    return false;
  },
  grave_call(f) {
    const { mob, dimension } = f, reach = num("grave_warden", "CALL_RADIUS");
    for (let k = 0; k < 8; k++) {
      const way = facing(k * 45), far = 1.2 + k % 3;
      dust(dimension, { x: mob.location.x + way.x * far, y: mob.location.y + 0.15, z: mob.location.z + way.z * far }, BONE, { count: 6, wide: 0.2, speed: 1.2, rise: 0.6, size: 1.2 });
    }
    sparks(dimension, { ...mob.location, y: mob.location.y + 0.3 }, 0x5fd8e0, { count: 20, wide: reach / 2, high: 0.2, rise: 0.8 });
    for (const victim of f.within(mob.location, reach + 0.5)) {
      if (!victim.isOnGround) continue;
      slow(victim, 34, 6);
      dust(dimension, { ...victim.location, y: victim.location.y + 0.2 }, BONE, { count: 24, wide: 0.3, high: 0.15, speed: 1, rise: 1, size: 1.2 });
    }
    own(mob, "ambient", 1.6, 0.85);
    snd(mob, "dig.bone_block", 1.4, 0.6);
    snd(mob, "random.anvil_land", 0.6, 0.5);
    return false;
  },
}, {
  // Geschosse von vorn prallen am Grabstein ab
  guard(f, hit) {
    if (!hit.projectile) return;
    const { mob } = f, at = mob.location, v = hit.projectile.getVelocity(), from = { x: hit.projectile.location.x - v.x * 3, z: hit.projectile.location.z - v.z * 3 };
    const off = Math.abs(((yawTo(at, from) - mob.getRotation().y) % 360 + 540) % 360 - 180);
    if (off > num("grave_warden", "SHIELD_ANGLE")) return;
    hit.cancel = true;
    const spot = hit.projectile.location;
    soon(() => {
      if (!mob.isValid) return;
      snd(mob, "item.shield.block", 1, rand(0.7, 0.9));
      dust(f.dimension, spot, 0x8c8c86, { count: 8, wide: 0.1, high: 0.1, speed: 1 });
    }, "Grabstein");
  },
});

const hunger = (f, victim) => effect(victim, "hunger", 200, 1);
dungeon("crypt_crawler", {
  pounce: {
    begin: f => own(f.mob, "ambient", 1.2, 1.1),
    act: leapAt({
      speed: d => Math.min(1.3, 0.4 + d * 0.13), up: 0.42, start: f => own(f.mob, "hurt", 1.4, 0.85),
      hit(f, victim) {
        if (!f.burn(victim, 6)) return;
        hunger(f, victim);
        f.knock(victim, 0.6, 0.03);
        play(f.mob, "attack");
      },
    }),
  },
}, { struck: hunger });

// ------------------------------------------------------------------------------------------- Knochenrufer
const RAISED = "kaw:raised_by";
/** Wie viele seiner Gebeine noch stehen. */
const raised = f => f.dimension.getEntities({ type: "minecraft:skeleton", location: f.mob.location, maxDistance: 32, tags: ["kaw_bone_summon"] }).filter(e => read(e, RAISED, "") === f.id).length;

dungeon("bone_caller", {
  bone_volley(f) {
    const { mob, target } = f;
    if (!target?.isValid) return false;
    const from = f.beside(0, 0.6, 0.75), to = lead(target, 0, 0.75), way = norm(sub(to, from)), far = dist(from, to);
    fan(mob, "BONE", from, { x: way.x * 1.15, y: way.y * 1.15 + far * 0.006, z: way.z * 1.15 }, [-9, 0, 9], 4, {}, 0.55);
    snd(mob, "random.bow", 1.2, 0.6);
    own(mob, "cast", 1);
    return false;
  },
  raise_bones: {
    ready: f => raised(f) < num("bone_caller", "MAX_SUMMONS"),
    act(f) {
      const { mob, dimension, target } = f, room = num("bone_caller", "MAX_SUMMONS") - raised(f);
      for (let k = 0; k < room; k++) {
        const side = facing(f.yaw + (k ? -70 : 70)), at = mob.location;
        const spot = ground(dimension, { x: at.x + side.x * 2, y: at.y + 0.5, z: at.z + side.z * 2 }, 3) ?? at;
        const bones = dimension.spawnEntity("minecraft:skeleton", spot);
        bones.addTag("kaw_bone_summon");
        write(bones, RAISED, f.id);
        // ein Schwert aus Stein statt des Bogens: Er kämpft Mann gegen Mann
        bones.runCommand("replaceitem entity @s slot.weapon.mainhand 0 stone_sword");
        if (target?.isValid) remember(bones, target);
        dust(dimension, { ...spot, y: spot.y + 0.3 }, BONE, { count: 30, wide: 0.3, high: 0.3, speed: 1.3, rise: 0.8, size: 1.3 });
        sparks(dimension, { ...spot, y: spot.y + 0.6 }, 0x5fd8e0, { count: 8, wide: 0.3, high: 0.5, rise: 0.8 });
      }
      own(mob, "chant", 1.2);
      snd(mob, "dig.bone_block", 1.2, 0.5);
      return false;
    },
  },
  blink(f) {
    const { mob, dimension, target } = f, at = mob.location, away = target?.isValid ? yawTo(target.location, at) : f.yaw + 180;
    for (let i = 0; i < 12; i++) {
      const way = facing(away + rand(-81, 81)), far = rand(6, 9), spot = ground(dimension, { x: at.x + way.x * far, y: at.y + 1, z: at.z + way.z * far }, 3);
      if (!spot || Math.abs(spot.y - at.y) > 2) continue;
      const to = { x: Math.floor(spot.x) + 0.5, y: spot.y, z: Math.floor(spot.z) + 0.5 };
      if (!hop(mob, to, target?.isValid ? target.location : undefined)) continue;
      for (const place of [at, to]) dust(dimension, { ...place, y: place.y + 1.1 }, BONE, { count: 26, wide: 0.3, high: 0.7, speed: 1, rise: 0.4, size: 1.4 });
      snd(mob, "mob.shulker.teleport", 1, 0.7);
      break;
    }
    return false;
  },
}, { stay: [6, 12] });
// Gerufene Gebeine lassen nichts fallen: siehe spoils.js

// ------------------------------------------------------------------------------------------- Klagegeist
dungeon("wailing_spirit", {
  wail(f) {
    const { mob, dimension } = f, reach = num("wailing_spirit", "WAIL_RADIUS");
    own(mob, "wail", 2.2);
    snd(mob, "particle.soul_escape", 1.6, 0.6);
    shock(dimension, middle(mob, 0.6), 0x7ae0e8, { radius: 0.6, growth: 0.7, ticks: 13, high: CALL });
    sparks(dimension, middle(mob, 0.8), 0x7ae0e8, { count: 30, wide: 1.2, high: 0.5, speed: 1.6 });
    for (const victim of f.within(mob.location, reach)) {
      effect(victim, "darkness", 120);
      slow(victim, 80, 1);
      effect(victim, "weakness", 100);
    }
    return false;
  },
  drain(f) {
    const { mob, dimension, target } = f;
    snd(mob, "particle.soul_escape", 1.2, 1.2);
    if (!target?.isValid || f.distance > 3.2 || !f.burn(target, 4, { cause: "magic" })) return false;
    heal(mob, 4);
    const from = middle(target, 0.6), to = middle(mob, 0.6);
    for (let k = 1; k < 6; k++) sparks(dimension, { x: from.x + (to.x - from.x) * k / 6, y: from.y + (to.y - from.y) * k / 6, z: from.z + (to.z - from.z) * k / 6 }, 0x7ae0e8, { count: 2, wide: 0.06, high: 0.06, life: 0.7 });
    slow(target, 40);
    return false;
  },
}, {
  flies: true,
  think(f, foe) {
    if (!foe) return halt(f.mob);
    circle(f, foe, { radius: f.distanceTo(foe) > 6 ? 0.4 : 1.4, height: 0.4, speed: f.distanceTo(foe) > 6 ? 0.2 : 0.12, turn: 55 });
  },
});
