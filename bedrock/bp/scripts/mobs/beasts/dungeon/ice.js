// Eisgewölbe: Frostgeist (Splitter, Frostatem), Eisspinne (Frostnetz), Raureifwolf (Heulen, Ansprung) und Frostpanzer (Stachelhagel, igelt sich ein).
import { play, pose } from "../../../core/body.js";
import { health } from "../../../core/combat.js";
import { all } from "../../../core/kinds.js";
import { soon } from "../../../core/time.js";
import { dist, facing, norm, rand, sub } from "../../../core/vec.js";
import { chill } from "../../frost.js";
import { CALL, dust, own, shock, snd, sparks } from "../../fx.js";
import { fan, gravity, lead, lob, shoot } from "../../shots.js";
import { deal, middle } from "../../strike.js";
import { circle, effect, halt, leapAt, slow } from "../lib.js";
import { dungeon, num } from "./lib.js";

const ICE = 0xcfeeff;
/** Gerade Splitter im Fächer. */
function shards(f, angles, speed, share, damage) {
  const { mob, target } = f;
  if (!target?.isValid) return;
  const from = f.beside(0, 0.5, share), way = norm(sub(lead(target, 0, 0.75), from));
  fan(mob, "FROST", from, { x: way.x * speed, y: way.y * speed, z: way.z * speed }, angles, damage, {}, 0.45);
}

dungeon("frost_spirit", {
  ice_shards(f) {
    shards(f, [-8, 0, 8], 1, 0.7, 3);
    snd(f.mob, "chime.amethyst_block", 1.5, 0.6);
    snd(f.mob, "random.glass", 0.6, 1.6);
    return false;
  },
  frost_breath: {
    recover: 2, longest: 32,
    act(f, t) {
      const { mob, dimension } = f, reach = num("frost_spirit", "BREATH_RANGE");
      if (t === 0) own(mob, "ambient", 2, 0.85), snd(mob, "dig.powder_snow", 1.5, 0.6);
      // Der Hauch folgt langsam: Wer zur Seite geht, entkommt ihm
      f.steer(3);
      mob.setRotation({ x: 0, y: f.yaw });
      const way = f.forward, mouth = f.beside(0, 0.3, 0.75);
      if (t % 2 === 0) {
        const far = rand(0.6, reach);
        sparks(dimension, { x: mouth.x + way.x * far, y: mouth.y - far * 0.1, z: mouth.z + way.z * far }, ICE, { count: 8, wide: 0.2 + far * 0.16, high: 0.2 + far * 0.1, speed: 0.6, life: 0.7 });
      }
      if (t % 3) return t < 28;
      for (const victim of f.within(mob.location, reach + 0.5)) {
        if (!f.inFront(victim, 32) || !f.burn(victim, 1.5, { cause: "freezing", free: true })) continue;
        slow(victim, 40, 1);
        chill(victim, 14, 80);
      }
      return t < 28;
    },
  },
}, {
  flies: true,
  think(f, foe) {
    if (!foe) return halt(f.mob);
    const far = f.distanceTo(foe);
    circle(f, foe, { radius: far < 3.5 ? 7 : 6, height: 1.6, speed: far > 10 ? 0.24 : 0.16, turn: 20 });
  },
});

const freeze = (f, victim) => {
  slow(victim, 60);
  chill(victim, 50, 40);
  sparks(f.dimension, middle(victim, 0.6), ICE, { count: 8, wide: 0.25, high: 0.25, speed: 0.4 });
};
dungeon("ice_spider", {
  frost_web(f) {
    const { mob, target } = f;
    if (!target?.isValid) return false;
    const from = f.beside(0, 0.2, 0.7);
    shoot(mob, "WEB", from, lob(from, lead(target, 0, 0.4), Math.max(8, Math.round(f.distance * 1.3)), gravity("WEB")), 2);
    sparks(f.dimension, from, ICE, { count: 8, wide: 0.2, high: 0.2 });
    own(mob, "ambient", 1.2, 0.9);
    snd(mob, "place.powder_snow", 1, 1.2);
    return false;
  },
}, { struck: freeze });

const near = (f, reach) => all("kingdomsatwar:rime_wolf").filter(wolf => wolf.dimension.id === f.dimension.id && dist(wolf.location, f.mob.location) <= reach);
const bitten = (f, victim) => {
  chill(victim, 45, 40);
  sparks(f.dimension, middle(victim, 0.6), ICE, { count: 6, wide: 0.25, high: 0.25, speed: 0.4 });
};
dungeon("rime_wolf", {
  howl: {
    ready: f => near(f, num("rime_wolf", "HOWL_RADIUS")).length > 1 || (life => life && life.currentValue < life.effectiveMax * 0.7)(health(f.mob)),
    act(f) {
      for (const wolf of near(f, num("rime_wolf", "HOWL_RADIUS"))) {
        effect(wolf, "speed", 160);
        effect(wolf, "strength", 160);
        sparks(f.dimension, middle(wolf, 0.8), ICE, { count: 10, wide: 0.4, high: 0.3 });
      }
      shock(f.dimension, middle(f.mob, 0.9), ICE, { radius: 0.6, growth: 0.3, ticks: 8, high: CALL });
      snd(f.mob, "mob.wolf.whine", 3, 0.45);
      snd(f.mob, "mob.wolf.growl", 2, 0.6);
      return false;
    },
  },
  lunge: leapAt({
    speed: d => Math.min(1.2, 0.4 + d * 0.14), up: 0.38, ticks: 18, gap: 0.3, start: f => snd(f.mob, "mob.wolf.growl", 1.4, 0.8),
    hit(f, victim) {
      if (!f.burn(victim, f.might + 1)) return;
      bitten(f, victim);
      slow(victim, 40, 1);
      play(f.mob, "attack");
    },
  }),
}, { struck: bitten });

dungeon("frost_tortoise", {
  spike_volley(f) {
    shards(f, [-22, -11, 0, 11, 22], 0.95, 0.95, 3);
    sparks(f.dimension, middle(f.mob, 1), ICE, { count: 16, wide: 0.6, high: 0.3 });
    snd(f.mob, "random.glass", 1.2, 0.7);
    snd(f.mob, "chime.amethyst_block", 1.5, 0.5);
    return false;
  },
  shell_up: {
    recover: 4, longest: 70,
    // eingeigelt wird nur, wenn es gerade Schläge bekommt
    ready: f => f.data.hurtAt > f.now - 60,
    act(f, t) {
      const { mob, dimension } = f, reach = num("frost_tortoise", "NOVA_RADIUS");
      if (t === 0) {
        pose(mob, "flag_blend", true);
        own(mob, "ambient", 1.4, 0.9);
        snd(mob, "place.powder_snow", 1.4, 0.6);
      }
      if (t % 8 === 0) sparks(dimension, middle(mob, 0.9), ICE, { count: 5, wide: 0.8, high: 0.3 });
      if (t < num("frost_tortoise", "SHELL_TICKS")) return true;
      // Frostschlag: Es sprengt sich frei
      shock(dimension, mob.location, ICE, { radius: 0.8, growth: 0.4, ticks: 8 });
      for (let k = 0; k < 8; k++) {
        const way = facing(k * 45);
        dust(dimension, { x: mob.location.x + way.x * 2.2, y: mob.location.y + 0.4, z: mob.location.z + way.z * 2.2 }, 0xa8d4f0, { count: 6, wide: 0.4, high: 0.2, speed: 1.4, rise: 0.6 });
      }
      snd(mob, "random.glass", 2, 0.5);
      snd(mob, "mob.player.hurt_freeze", 1.5, 0.6);
      for (const victim of f.within(mob.location, reach + 0.6)) {
        if (!f.burn(victim, 5, { cause: "freezing", free: true })) continue;
        slow(victim, 60, 1);
        chill(victim, 80, 60);
        f.knock(victim, 0.6, 0.03);
      }
      return false;
    },
    guard(f, hit) {
      if (f.phase !== "act") return;
      hit.amount *= 0.25;
      const { attacker } = hit, near = hit.melee && attacker?.isValid && f.distanceTo(attacker) < 4;
      soon(() => {
        if (!f.mob.isValid) return;
        snd(f.mob, "item.shield.block", 1, 0.6);
        if (near && attacker.isValid && deal(f.mob, attacker, 2, { cause: "thorns" })) slow(attacker, 40);
      }, "Eispanzer");
    },
    end: f => pose(f.mob, "flag_blend", false),
  },
}, { hurt: f => void (f.data.hurtAt = f.now) });
