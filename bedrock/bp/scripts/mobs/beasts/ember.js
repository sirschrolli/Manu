// Glut und Asche: Der Glutwurm schwimmt in der Lava, richtet sich auf, beißt oder spuckt; an Land erkaltet er. Der Aschengeist umkreist sein Ziel, wirft
// Seelenfeuer und Aschewolken und verweht, wenn man ihn trifft.
import { system } from "@minecraft/server";
import { play, pose } from "../../core/body.js";
import { later } from "../../core/time.js";
import { chance, dist, facing, norm, rand, sub, yawTo } from "../../core/vec.js";
import { beast } from "../fight.js";
import { cloud, dust, own, slash, sparks } from "../fx.js";
import { lob, shoot } from "../shots.js";
import { middle } from "../strike.js";
import { zone } from "../zones.js";
import { behind, drift, due, effect, headFor, slow } from "./lib.js";

const inLava = mob => /lava/.test(mob.dimension.getBlock(mob.location)?.typeId ?? "");
const wormArts = {
  surface: {
    windup: 12, recover: 6, cooldown: [80, 70], reach: [0, 14], level: 8, longest: 60,
    ready: f => f.data.lava,
    begin(f) {
      pose(f.mob, "rear", true);
      own(f.mob, "surface", 1.4);
      sparks(f.dimension, f.mob.location, 0xff7a1a, { count: 24, wide: 0.8, speed: 2, rise: -4 });
    },
    act(f, t) {
      const { mob, target } = f;
      if (!target?.isValid) return false;
      if (t === 0) {
        f.n = f.distance < 6.5 ? 1 : 0;
        if (f.n) play(mob, "bite"), own(mob, "bite", 1.3);
      }
      if (f.n && t === 12) {
        if (f.distance < 7 && f.strike(target)) {
          target.setOnFire(6, true);
          f.knock(target, 0.6, 0.13);
        }
      } else if (!f.n && (t === 8 || t === 20 || t === 32)) {
        play(mob, "spit");
        own(mob, "spit", 1.2);
        const from = f.beside(0, 0.6, 1.4), to = middle(target), ticks = Math.max(8, Math.round(dist(from, to) / 0.7));
        shoot(mob, "MAGMA", from, lob(from, to, ticks), 6);
      }
      return t < (f.n ? 24 : 46);
    },
    end(f) {
      pose(f.mob, "rear", false);
      own(f.mob, "dive", 1);
    },
  },
};
beast("kingdomsatwar:ember_wyrm", {
  sure: true, arts: wormArts,
  think(f, foe) {
    const { mob } = f, lava = inLava(mob);
    if (lava !== f.data.lava) pose(mob, "in_lava", (f.data.lava = lava));
    if (lava) {
      // schwimmt dicht unter der Oberfläche, der Beute entgegen; allein zieht er seine Bahnen
      const at = mob.location, lava = (x, y, z) => /lava/.test(mob.dimension.getBlock({ x, y, z })?.typeId ?? "");
      if (foe) f.data.way = norm({ ...sub(foe.location, at), y: 0 });
      else if (!f.data.way || due(f, "bahn", 80)) f.data.way = facing(rand(0, 360));
      let { x, z } = f.data.way, speed = foe ? (f.distanceTo(foe) > 5 ? 0.13 : 0) : 0.05;
      if (!lava(at.x + x * 1.6, at.y, at.z + z * 1.6)) speed = 0, (f.data.way = foe ? f.data.way : undefined);
      const deep = lava(at.x, at.y + 1.9, at.z), low = lava(at.x, at.y + 1, at.z);
      drift(mob, { x: x * speed, y: deep ? 0.1 : low ? 0 : -0.06, z: z * speed });
      if (speed) mob.setRotation({ x: 0, y: yawTo(at, { x: at.x + x, z: at.z + z }) });
    } else if (due(f, "kalt", 40)) {
      mob.applyDamage(2);
      slow(mob, 60, 1);
      seekLava(mob);
    }
    if (mob.isInWater && due(f, "wasser", 20)) mob.applyDamage(2);
  },
});
/** Sucht die nächste Lava im Umkreis und windet sich hin. */
function seekLava(mob) {
  const { x, y, z } = mob.location;
  for (let r = 2; r <= 10; r += 2) {
    for (let i = 0; i < 8; i++) {
      const a = i * Math.PI / 4, p = { x: x + Math.cos(a) * r, z: z + Math.sin(a) * r };
      for (const dy of [0, -1, -2]) {
        if (!/lava/.test(mob.dimension.getBlock({ ...p, y: y + dy })?.typeId ?? "")) continue;
        mob.applyImpulse({ x: Math.cos(a) * 0.35, y: 0.25, z: Math.sin(a) * 0.35 });
        return;
      }
    }
  }
}

const wraithArts = {
  slash: {
    clip: "slash", windup: 5, recover: 4, cooldown: [30, 0], reach: [0, 2.8],
    act(f) {
      if (f.distance < 3.4 && f.strike(f.target)) effect(f.target, "wither", 40);
      slash(f.dimension, middle(f.target), 0x4ad8e0, 0.8);
      return false;
    },
  },
  cloud: {
    clip: "cloud", windup: 14, recover: 16, cooldown: [160, 80], reach: [0, 7],
    begin: f => own(f.mob, "cloud", 1.3),
    act(f) {
      zone(f.mob, f.target.location, {
        radius: 3.2, ticks: 120, every: 10,
        show: (z, t) => t % 10 === 0 && cloud(z.dimension, z.at, z.radius, 14, 0x5a5a62, 0.7),
        touch: v => (effect(v, "blindness", 50), slow(v, 60)),
      });
      return false;
    },
  },
  bolt: {
    clip: "bolt", windup: 10, recover: 8, cooldown: [50, 35], reach: [4, 20], sight: true,
    begin: f => own(f.mob, "bolt", 1.2),
    act(f) {
      const from = f.beside(0, 0.4, 0.7), to = middle(f.target), far = dist(from, to) || 1;
      shoot(f.mob, "SOUL", from, { x: (to.x - from.x) / far * 0.85, y: (to.y - from.y) / far * 0.85, z: (to.z - from.z) / far * 0.85 }, 5);
      return false;
    },
  },
  // Umkreist sein Ziel in gut sechs Blöcken Abstand, etwas darüber
  orbit: {
    windup: 1, cooldown: [0, 0], reach: [0, 40], longest: 30,
    begin(f) {
      f.a = Math.atan2(f.mob.location.z - f.target.location.z, f.mob.location.x - f.target.location.x);
      f.b = f.data.way ??= chance(0.5) ? 1 : -1;
      f.d = rand(5, 8);
    },
    act(f, t) {
      if (!f.target?.isValid) return false;
      f.a += f.b * 0.045;
      const at = f.target.location, to = { x: at.x + Math.cos(f.a) * f.d, y: at.y + 2.2, z: at.z + Math.sin(f.a) * f.d }, far = dist(f.mob.location, to);
      if (f.mob.dimension.getBlock(to)?.isAir === false) f.data.way = f.b = -f.b;
      headFor(f.mob, to, Math.min(0.34, far * 0.2), at);
      return t < 24;
    },
  },
};
beast("kingdomsatwar:ash_wraith", {
  sure: true, arts: wraithArts,
  think(f) {
    if (f.mob.isInWater && due(f, "wasser", 20)) f.mob.applyDamage(2);
    return f.data.gone ? false : undefined;
  },
  guard: (f, hit) => void (f.data.gone && (hit.cancel = true)),
  hurt(f, hit) {
    const { mob } = f, life = mob.getComponent("minecraft:health"), now = system.currentTick;
    if (f.data.gone || !hit.attacker || !life || life.currentValue > life.effectiveMax * 0.75 || now < (f.data.fades ?? 0) || !chance(0.5)) return;
    // verweht zu Asche und setzt sich hinter seinem Gegner wieder zusammen
    f.data.fades = now + 140;
    f.data.gone = true;
    f.stop(true);
    own(mob, "fade", 1.4);
    dust(mob.dimension, middle(mob), 0x7a7a82, { count: 40, wide: 0.5, high: 0.8, speed: 1.2 });
    effect(mob, "invisibility", 32, 0, false);
    later(30, () => reform(f, hit.attacker), "Aschengeist");
  },
  busy: f => !!f.data.gone,
});
function reform(f, foe) {
  const { mob } = f;
  f.data.gone = false;
  if (!mob.isValid) return;
  mob.removeEffect("invisibility");
  const to = foe?.isValid && foe.dimension.id === mob.dimension.id && behind(foe, 3.2);
  if (to) mob.teleport({ ...to, y: to.y + 1 }, { facingLocation: foe.location });
  dust(mob.dimension, middle(mob), 0x4ad8e0, { count: 30, wide: 0.5, high: 0.8, speed: 1 });
}
