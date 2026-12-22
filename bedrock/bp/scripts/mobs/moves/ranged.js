// Die Fernkampf-Künste der Monster (Java: entity/combat/moves/RangedMoves).
import { world } from "@minecraft/server";
import { effect, health } from "../../core/combat.js";
import { particle } from "../../core/fx.js";
import { clamp, dist, norm, sub, yawTo } from "../../core/vec.js";
import { arts } from "../fight.js";
import { sees } from "../foes.js";
import { dust, groundDust, slash, snd, sparks, voice } from "../fx.js";
import { deal, middle, propel } from "../strike.js";
import { aimed, arrow, gravity, lead, lob, shoot, SHOTS, snare, turned } from "../shots.js";

/** Vor dem Gesicht. */
export function mouth(f) {
  const at = f.mob.getHeadLocation(), way = f.forward, far = (f.half ??= f.mob.getAABB().extent.x) + 0.2;
  return { x: at.x + way.x * far, y: at.y, z: at.z + way.z * far };
}
const hand = f => {
  const at = mouth(f);
  return { ...at, y: at.y - 0.1 };
};
const arrowHand = f => ({ ...f.mob.getHeadLocation(), y: f.mob.getHeadLocation().y - 0.1 });
/** Ein Pfeil trifft in Java mit zwei Punkten je Block, den er in einem Tick fliegt. */
const ARROW = speed => Math.ceil(speed * 2);

/** Frost-, Moor- und Dörrgebeine schießen Pfeile mit Wirkung. */
const TIPS = { "minecraft:stray": ["slowness", 600], "minecraft:bogged": ["poison", 100], "minecraft:parched": ["weakness", 600] };
function loose(f, velocity, damage) {
  const tip = TIPS[f.mob.typeId];
  return arrow(f.mob, arrowHand(f), velocity, damage, tip && (victim => effect(victim, ...tip)));
}
const twang = f => snd(f.mob, /pillager|piglin|bandit/.test(f.mob.typeId) ? "crossbow.shoot" : "random.bow", 1, 0.85 + Math.random() * 0.3);

/** Versetzt ein Wesen in die Nähe eines Orts – auf festen Boden, nie in Wände. */
export function teleport(mob, at) {
  for (let i = 0; i < 8; i++) {
    const x = at.x + (i ? (Math.random() - 0.5) * 3 : 0), z = at.z + (i ? (Math.random() - 0.5) * 3 : 0);
    try {
      const hit = mob.dimension.getBlockFromRay({ x, y: at.y + 2, z }, { x: 0, y: -1, z: 0 }, { maxDistance: 7, includePassableBlocks: false, includeLiquidBlocks: true });
      if (!hit || hit.block.isLiquid) continue;
      if (mob.tryTeleport({ x, y: hit.block.y + hit.faceLocation.y, z }, { checkForBlocks: true, keepVelocity: false })) return true;
    } catch {
      return false;
    }
  }
  return false;
}

/** Was eine Kunst aus der Familie des Wesens wirft. */
const HURLS = { "minecraft:husk": ["SAND", 3], "minecraft:drowned": ["MUD", 3] };
const FAMILY_HURLS = { BRANDGEBEIN: ["SKULL", 4], LEERWANDLER: ["VOID", 5], HOEHLENTROLL: ["ROCK", 7] };
const FANS = { KRISTALLKRABBLER: "FROST", SPLITTERWAECHTER: "VOID", ZERRLING: "VOID", LEERWANDLER: "VOID", GLUTGEIST: "SPARK", SCHLEIM: "SLIME", QUALLE: "INK", NACHTMAHR: "INK", BESCHWOERER: "SOUL" };
const fanOf = f => (f.mob.typeId === "minecraft:magma_cube" ? "SPARK" : FANS[f.familyName] ?? "BONE");
const FAN_BEGIN = { FROST: ["chime.amethyst_block", 1.2, 1.4], VOID: ["mob.endermen.stare", 0.4, 1.6], SPARK: ["mob.blaze.breathe", 1.2, 1.2], SLIME: ["mob.slime.small", 1, 0.7],
  INK: ["mob.squid.ink_squirt", 0.8, 0.6], SOUL: ["particle.soul_escape", 1.2, 0.8] };
const FAN_LOOSE = { FROST: ["random.glass", 0.8, 1.6], SPARK: ["mob.blaze.shoot", 1, 1.2], SOUL: ["mob.evocation_illager.cast_spell", 0.8, 1.4] };

const flanker = f => f.familyName === "SCHATTENPIRSCHER" || f.familyName === "ZERRLING";
const SMOKE = { HEXE: 0x9b4fc8, ZERRLING: 0xc040c0, SCHATTENPIRSCHER: 0x14141c };
const smoke = (f, at, count) => {
  const color = SMOKE[f.familyName] ?? 0xe6e6ea;
  dust(f.dimension, at, color, { count, wide: 0.4, high: 0.7, speed: 0.5, size: 1.8 });
};

arts({
  // Salve: drei Pfeile im Fächer; Glutgeister fünf kleine Feuerkugeln, Rauchquallen drei große
  VOLLEY: {
    begin(f) {
      if (f.familyName === "QUALLE") snd(f.mob, "mob.ghast.charge", 3, 0.8);
      else if (f.familyName === "GLUTGEIST") snd(f.mob, "mob.blaze.breathe", 1.5, 0.7);
      else snd(f.mob, "crossbow.loading.middle", 1, 0.8);
    },
    warn(f, t) {
      if (f.familyName === "GLUTGEIST") {
        const c = middle(f.mob), a = t * 0.7;
        sparks(f.dimension, { x: c.x + Math.cos(a) * 0.9, y: c.y, z: c.z + Math.sin(a) * 0.9 }, 0xff9a2a, { count: 2, wide: 0.05, size: 1.6 });
      } else if (f.familyName === "QUALLE") {
        if (t % 2 === 0) dust(f.dimension, mouth(f), 0x4a4a4a, { count: 4, wide: 0.6, high: 0.4, size: 3 });
      } else if (t % 3 === 0) sparks(f.dimension, mouth(f), 0xfff2c8, { count: 2, wide: 0.12, high: 0.12, size: 0.7 });
    },
    act(f) {
      const { mob, target } = f;
      if (f.familyName === "GLUTGEIST") {
        const from = middle(mob, 0.7), way = norm(sub(middle(target), from));
        for (const off of [-16, -8, 0, 8, 16]) shoot(mob, "FIRE", from, turned({ x: way.x * 0.9, y: way.y * 0.9, z: way.z * 0.9 }, off), 5, { inertia: 1 });
        snd(mob, "mob.blaze.shoot", 1.4, 0.8);
        return false;
      }
      if (f.familyName === "QUALLE") {
        const at = middle(mob), look = mob.getViewDirection(), from = { x: at.x + look.x * 3, y: at.y + 0.5, z: at.z + look.z * 3 }, way = norm(sub(middle(target), from));
        for (const off of [-14, 0, 14]) {
          shoot(mob, "FIRE", from, turned({ x: way.x * 0.95, y: way.y * 0.95, z: way.z * 0.95 }, off), 6, {
            look: 17, inertia: 1, ground: () => {},
            end: spot => {
              if (mob.isValid) mob.dimension.createExplosion(spot, 1, { source: mob, breaksBlocks: world.gameRules.mobGriefing, causesFire: world.gameRules.mobGriefing });
            },
          });
        }
        snd(mob, "mob.ghast.fireball", 3, 0.9);
        return false;
      }
      const way = aimed(arrowHand(f), target, 1.6);
      for (const off of [-10, 0, 10]) loose(f, turned(way, off), ARROW(1.6));
      twang(f);
      return false;
    },
  },

  // Zielschuss: zielt lange – eine Linie verrät, wohin – und schießt einen durchschlagenden Pfeil
  AIMED: {
    begin(f) {
      f.b = middle(f.target, 0.55);
      snd(f.mob, "crossbow.loading.start", 1, 0.8);
    },
    warn(f, t) {
      const locked = t >= f.windup - f.art.lock;
      if (!locked && f.target.isValid) f.b = middle(f.target, 0.55);
      if (t === f.windup - f.art.lock) snd(f.mob, "crossbow.loading.end", 1, 1.4);
      if (t % (locked ? 3 : 4)) return;
      const from = mouth(f), far = dist(from, f.b), way = norm(sub(f.b, from)), step = locked ? 1 : 1.6;
      for (let s = 0.6; s < far; s += step) {
        sparks(f.dimension, { x: from.x + way.x * s, y: from.y + way.y * s, z: from.z + way.z * s }, locked ? 0xff2a1a : f.color, { size: locked ? 1.1 : 0.7, life: locked ? 0.35 : 0.4 });
      }
    },
    act(f) {
      const from = arrowHand(f), d = sub(f.b, from), flat = Math.hypot(d.x, d.z), way = norm({ x: d.x, y: d.y + flat * 0.045, z: d.z });
      // Durchschlag: 1,9-fach und immer ein voller Treffer (Java: setCritArrow)
      const damage = Math.ceil(3 * 2 * 1.9);
      loose(f, { x: way.x * 3, y: way.y * 3, z: way.z * 3 }, damage + Math.floor(Math.random() * (damage / 2 + 2)));
      snd(f.mob, "random.bow", 1.2, 0.6);
      return false;
    },
  },

  // Rückzugssprung: springt vom Ziel weg; Gerippe schießen, sobald sie wieder stehen
  BACKSTEP: {
    act(f, t) {
      const { mob, target } = f;
      if (t === 0) {
        const at = mob.location, to = target.location;
        let away = norm({ x: at.x - to.x, y: 0, z: at.z - to.z });
        if (!away.x && !away.z) away = { x: -f.forward.x, y: 0, z: -f.forward.z };
        away = turned(away, (Math.random() - 0.5) * 46);
        propel(mob, away.x * 0.78, 0.44, away.z * 0.78);
        groundDust(f.dimension, at, 10, 0.3, 1.4);
        snd(mob, "mob.breeze.jump", 0.5, 1.5);
        return true;
      }
      if (t > 3 && mob.isOnGround) {
        if (f.familyName === "GEBEINE" && target.isValid && f.distance < 20 && sees(mob, target)) {
          f.face(true);
          loose(f, aimed(arrowHand(f), target, 1.6), ARROW(1.6));
          twang(f);
        }
        return false;
      }
      return t < 22;
    },
  },

  // Speien: Netz, Schleim oder Glut im Bogen
  SPIT: {
    begin: f => snd(f.mob, f.familyName === "SPINNE" ? "mob.spider.say" : "mob.slime.small", 1, 0.7),
    warn(f, t) {
      if (t % 2 === 0) dust(f.dimension, mouth(f), SHOTS[spitOf(f)[0]].color, { count: 3, wide: 0.12, high: 0.1, size: 0.9 });
    },
    act(f) {
      const [kind, damage] = spitOf(f), from = mouth(f), to = lead(f.target, 4, 0.4);
      shoot(f.mob, kind, from, lob(from, to, clamp(Math.floor(dist(from, to) * 1.1) + 6, 8, 24), gravity(kind)), damage);
      snd(f.mob, "mob.llama.spit", 1, kind === "WEB" ? 0.7 : 0.5);
      return false;
    },
  },

  // Wurf: Brocken, Sand, Schlamm, ein brennender Schädel oder ein Stück Leere
  THROW: {
    begin: f => voice(f.mob),
    warn(f, t) {
      if (t % 3 === 0) dust(f.dimension, f.beside(180, 0, 0.95), SHOTS[hurlOf(f)[0]].color, { count: 4, wide: 0.15, high: 0.15 });
    },
    act(f) {
      const [kind, damage] = hurlOf(f), from = f.beside(0, 0, 0.9), to = lead(f.target, 5, 0.22);
      shoot(f.mob, kind, from, lob(from, to, clamp(Math.floor(dist(from, to) * 1.3) + 8, 10, 30), gravity(kind)), damage, f.familyName === "HOEHLENTROLL" ? { look: 19 } : {});
      snd(f.mob, "mob.witch.throw", 1, 0.6);
      return false;
    },
  },

  // Trankhagel: drei Tränke rasch hintereinander
  BARRAGE: {
    begin: f => snd(f.mob, "mob.witch.celebrate", 1, 1.2),
    warn(f, t) {
      if (t % 2 === 0) sparks(f.dimension, middle(f.mob, 1.1), 0xb070e0, { count: 3, wide: 0.3, high: 0.1, rise: 1 });
    },
    act(f, t) {
      if (t % 6 === 0 && f.target?.isValid) {
        f.face(true);
        potion(f);
      }
      return t < 12;
    },
  },

  // Huschen: zur Seite und von anderswo wieder heran
  SKITTER: {
    begin: f => (f.d = Math.random() < 0.5 ? 1 : -1),
    act(f, t) {
      const { mob, target } = f;
      if (!target?.isValid) return false;
      const to = norm({ ...sub(target.location, mob.location), y: 0 }), side = { x: -to.z * f.d, z: to.x * f.d };
      if (t === 0) {
        propel(mob, side.x * 0.8 - to.x * 0.2, 0.25, side.z * 0.8 - to.z * 0.2);
        snd(mob, "mob.spider.step", 1, 1.7);
        groundDust(f.dimension, mob.location, 6, 0.2, 1);
      } else if (t === 7) {
        propel(mob, to.x * 0.7 - side.x * 0.3, 0.2, to.z * 0.7 - side.z * 0.3);
        snd(mob, "mob.spider.step", 1, 1.9);
      }
      if (t > 7 && f.distance <= 2 && !f.hit.size && f.strike(target)) f.hit.add(target.id);
      return t < 13;
    },
  },

  // Entrücken: verschwindet in Rauch und taucht ein Stück entfernt wieder auf – Pirscher und Zerrling in der Flanke des Opfers
  BLINK: {
    begin: f => snd(f.mob, "mob.evocation_illager.prepare_wololo", 0.6, flanker(f) ? 0.8 : 1.5),
    warn: (f, t) => t % 2 === 0 && smoke(f, middle(f.mob), 5),
    act(f, t) {
      const { mob, target } = f;
      if (!target?.isValid) return false;
      if (t === 0) {
        const old = middle(mob), to = norm({ ...sub(target.location, mob.location), y: 0 });
        let at;
        if (flanker(f)) {
          const s = Math.random() < 0.5 ? 2 : -2;
          at = { x: target.location.x - to.z * s + to.x * 0.8, y: target.location.y, z: target.location.z + to.x * s + to.z * 0.8 };
        } else {
          const away = turned({ x: -to.x, y: 0, z: -to.z }, (Math.random() - 0.5) * 80), far = 6 + Math.random() * 3;
          at = { x: mob.location.x + away.x * far, y: mob.location.y, z: mob.location.z + away.z * far };
        }
        smoke(f, old, 30);
        if (!teleport(mob, at)) return false;
        smoke(f, middle(mob), 26);
        snd(mob, "mob.endermen.portal", 0.7, flanker(f) ? 0.8 : 1.4);
        f.yaw = yawTo(mob.location, target.location);
        mob.setRotation({ x: 0, y: f.yaw });
        return flanker(f);
      }
      if (t === 4 && f.distance <= 3) {
        f.strike(target);
        slash(f.dimension, middle(target, 0.6), 0xd8b0ff, 0.8);
      }
      return t < 5;
    },
  },

  // Netzwurf: Wen es trifft, der steckt fest, bis er es zerreißt
  NET: {
    begin: f => voice(f.mob),
    warn(f, t) {
      const c = middle(f.mob, 1.18);
      for (let i = 0; i < 3; i++) {
        const a = t * 0.75 + i * 2.094;
        dust(f.dimension, { x: c.x + Math.cos(a) * 0.65, y: c.y, z: c.z + Math.sin(a) * 0.65 }, 0xd9c9a3, { life: 0.5 });
      }
      if (t % 5 === 0) snd(f.mob, "mace.smash_air", 0.3, 1.8);
    },
    act(f) {
      const from = hand(f), to = lead(f.target, 4, 0.4), way = norm(sub(to, from)), ticks = dist(from, to) / 1.15;
      shoot(f.mob, "NET", from, { x: way.x * 1.15, y: way.y * 1.15 + 0.035 * ticks * 0.5, z: way.z * 1.15 }, 2, { hit: victim => snare(victim, 60) });
      snd(f.mob, "mob.witch.throw", 1, 0.7);
      return false;
    },
  },

  // Speerwurf: schnell, gerade und hart
  SPEAR: {
    begin: f => voice(f.mob),
    warn(f, t) {
      if (t % 3 === 0) sparks(f.dimension, f.beside(180, 0, 1.02), 0xfff2c8, { count: 2, wide: 0.08, high: 0.08, size: 0.8 });
      if (t === f.windup - f.art.lock) snd(f.mob, "crossbow.loading.end", 0.7, 0.6);
    },
    act(f) {
      const { SPEED, POWER } = f.art.num, from = hand(f), v = f.target.getVelocity(), flight = dist(from, f.target.location) / SPEED;
      const aim = middle(f.target), dx = aim.x + v.x * flight - from.x, dz = aim.z + v.z * flight - from.z, flat = Math.hypot(dx, dz);
      const way = norm({ x: dx, y: aim.y - from.y + flat * flat * 0.0055, z: dz });
      shoot(f.mob, "SPEAR", from, { x: way.x * SPEED, y: way.y * SPEED, z: way.z * SPEED }, 9 * POWER);
      snd(f.mob, "item.trident.throw", 1, 0.8);
      return false;
    },
  },

  // Splitterfächer: fünf Splitter auf einmal
  SHARDS: {
    begin(f) {
      const call = FAN_BEGIN[fanOf(f)];
      if (call) snd(f.mob, ...call);
      else voice(f.mob);
    },
    warn(f, t) {
      const c = f.beside(0, 0.35, 0.6), r = 0.75 - 0.4 * t / f.windup, way = f.forward, color = SHOTS[fanOf(f)].color;
      for (let i = 0; i < 3; i++) {
        const a = t * 0.5 + i * 2.094;
        sparks(f.dimension, { x: c.x - way.z * Math.cos(a) * r, y: c.y + Math.sin(a) * r, z: c.z + way.x * Math.cos(a) * r }, color, { size: 1.2, life: 0.5 });
      }
    },
    act(f) {
      const { COUNT, SPREAD, SPEED, DAMAGE } = f.art.num, kind = fanOf(f), from = f.beside(0, 0.35, 0.6);
      const ticks = clamp(Math.round(dist(from, middle(f.target)) / SPEED), 3, 30), to = lead(f.target, ticks * 0.6, 0.5);
      const way = lob(from, { ...to, y: middle(f.target).y }, ticks, gravity(kind));
      for (let i = 0; i < COUNT; i++) shoot(f.mob, kind, from, turned(way, (i - (COUNT - 1) / 2) * SPREAD), DAMAGE);
      sparks(f.dimension, from, SHOTS[kind].color, { count: 10, wide: 0.2, high: 0.2, speed: 1.4 });
      snd(f.mob, ...(FAN_LOOSE[kind] ?? ["mob.witch.throw", 1, 1.2]));
      return false;
    },
  },
});

function spitOf(f) {
  if (f.familyName === "SPINNE") return ["WEB", 2];
  return f.mob.typeId === "minecraft:magma_cube" ? ["MAGMA", 4] : ["SLIME", 3];
}
const hurlOf = f => HURLS[f.mob.typeId] ?? FAMILY_HURLS[f.familyName] ?? ["ROCK", 4];

/** Ein Wurftrank der Hexe: welcher, entscheidet sie wie in Java nach Abstand und Zustand des Opfers. */
const BREWS = { slowness: [0x5a6c81, v => effect(v, "slowness", 900)], poison: [0x4e9331, v => effect(v, "poison", 450)], weakness: [0x484d48, v => effect(v, "weakness", 900)],
  harming: [0xa9656a, (v, share, mob) => deal(mob, v, 6 * share, { cause: "magic" })] };
export function potion(f) {
  const { mob, target } = f, far = f.distance, life = health(target)?.currentValue ?? 20;
  let kind = "harming";
  if (far >= 8 && !target.getEffect("slowness")) kind = "slowness";
  else if (life >= 8 && !target.getEffect("poison")) kind = "poison";
  else if (far <= 3 && !target.getEffect("weakness") && Math.random() < 0.25) kind = "weakness";
  const [color, work] = BREWS[kind], from = mob.getHeadLocation(), to = lead(target, 1, 0.6);
  const flat = Math.hypot(to.x - from.x, to.z - from.z), way = norm({ x: to.x - from.x, y: to.y - 1.1 - from.y + flat * 0.2, z: to.z - from.z });
  shoot(mob, "NET", from, { x: way.x * 0.75, y: way.y * 0.75, z: way.z * 0.75 }, 0, {
    gravity: 0.05, look: 16,
    end(at) {
      particle(mob.dimension, "minecraft:splash_spell_emitter", at, { "variable.splash_range": 3, "variable.splash_power": 1, "variable.color": { red: ((color >> 16) & 255) / 255, green: ((color >> 8) & 255) / 255, blue: (color & 255) / 255 } });
      snd({ dimension: mob.dimension, location: at }, "entity.splash_potion.break", 1, 0.95);
      for (const victim of f.victims(at, 3)) {
        const share = 1 - dist(victim.location, at) / 4;
        if (share > 0 && Math.abs(victim.location.y - at.y) < 3) work(victim, share, mob);
      }
    },
  });
  snd(mob, "mob.witch.throw", 1, 0.8 + Math.random() * 0.4);
}
