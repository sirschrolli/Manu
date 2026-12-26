// Große Brocken: Höhlentroll (versteinert im Sonnenlicht), Lindwurm (Schwanzhieb) und Yeti (brüllt, reißt Eis aus dem Boden und wirft es).
import { world } from "@minecraft/server";
import { play, pose } from "../../core/body.js";
import { emit, on } from "../../core/bus.js";
import { openSky } from "../../core/sky.js";
import { guard } from "../../core/time.js";
import { clamp, dist, flat, rand, yawTo } from "../../core/vec.js";
import { beast } from "../fight.js";
import { chill } from "../frost.js";
import { dust, ground, groundDust, own, snd, spinSlash } from "../fx.js";
import { pace } from "../pace.js";
import { gravity, lob, shoot } from "../shots.js";
import { middle } from "../strike.js";
import { due, often, slow, sunlit } from "./lib.js";

/** Ein Platz im Schatten, höchstens zehn Blöcke weit – ein paar zufällige Versuche wie in Java. */
function shade(mob) {
  const at = mob.location;
  for (let i = 0; i < 12; i++) {
    const spot = ground(mob.dimension, { x: at.x + rand(-10, 10), y: at.y + 2, z: at.z + rand(-10, 10) }, 6);
    if (spot && Math.abs(spot.y - at.y) < 3 && !openSky(mob.dimension, { ...spot, y: spot.y + 1.6 })) return spot;
  }
  return undefined;
}
beast("kingdomsatwar:cave_troll", {
  arts: {
    // Die Sonne brennt: Er stampft in den nächsten Schatten, was immer er gerade jagte
    shade: {
      windup: 1, root: false, cooldown: [30, 20], ready: () => false, longest: 110,
      act(f, t) {
        if (!f.a) return false;
        const { mob } = f, far = flat(mob.location, f.a);
        if (far < 0.7 || (t > 6 && t % 10 === 0 && !sunlit(mob))) return false;
        f.yaw = yawTo(mob.location, f.a);
        mob.setRotation({ x: 0, y: f.yaw });
        return !(f.run(0.13) && t > 4);
      },
    },
  },
  think(f, foe) {
    const { mob } = f, stone = sunlit(mob);
    if (stone !== !!f.data.stone) {
      f.data.stone = stone;
      pose(mob, "petrifying", stone);
    }
    if (!stone) return undefined;
    if (due(f, "sonne", 20)) {
      slow(mob, 40, 2);
      own(mob, "petrify", 0.8, rand(0.7, 0.9));
      mob.applyDamage(3);
      dust(mob.dimension, middle(mob), 0x8a8a84, { count: 12, wide: 0.7, high: 1 });
    }
    const spot = due(f, "schatten", 30) && shade(mob);
    if (!spot) return undefined;
    f.start(f.beast.arts.shade, foe);
    f.a = spot;
    return false;
  },
  struck(f, victim) {
    if (f.phase !== "idle") return;
    play(f.mob, "attack");
    f.knock(victim, 0, 0.23);
    if (victim.isValid) groundDust(f.dimension, victim.location, 40, 0.6, 1.6);
  },
});

beast("kingdomsatwar:lindworm", {
  arts: {
    tail: {
      clip: "special", windup: 8, recover: 8, cooldown: [92, 40], reach: [0, 3.6], ground: true, ready: () => often(1 / 15),
      begin: f => own(f.mob, "ambient", 1.2, 0.7),
      act(f) {
        snd(f.mob, "minecraft:entity.player.attack.sweep", 1.4, 0.6);
        spinSlash(f.dimension, { ...f.mob.location, y: f.mob.location.y + 0.4 }, 0x9aa870, 3.4);
        for (const victim of f.within(f.mob.location, 3.8)) if (f.burn(victim, 6)) f.knock(victim, 1.2, 0.08);
        return false;
      },
    },
  },
  struck: f => void (f.phase === "idle" && play(f.mob, "attack")),
});

const roar = {
  clip: "roar", windup: 44, cooldown: [400, 0], reach: [4.5, 32], sight: true, ready: f => f.data.warned !== f.target?.id,
  begin(f) {
    f.data.warned = f.target?.id;
    own(f.mob, "roar", 3);
  },
  act: () => false,
};
beast("kingdomsatwar:yeti", {
  arts: {
    roar,
    ice: {
      clip: "grab", windup: 8, recover: 10, cooldown: [50, 50], reach: [6, 24], sight: true, ground: true, longest: 20,
      act(f, t) {
        const { mob, target } = f;
        if (t === 0) {
          pose(mob, "holding", true);
          groundDust(f.dimension, mob.location, 24, 0.7, 2);
          snd(mob, "minecraft:block.glass.break", 1, 0.5);
        }
        if (t < 18) return true;
        pose(mob, "holding", false);
        play(mob, "hurl");
        // er zielt dorthin, wo man steht: Wer weiterläuft, entgeht dem Brocken
        const from = f.beside(0, 0.6, 1.1), to = { ...target.location, y: target.location.y + 0.2 }, speed = clamp(0.78 + flat(from, to) * 0.03, 0.85, 1.45);
        shoot(mob, "ICE", from, lob(from, to, clamp(Math.round(dist(from, to) / speed * 1.15), 6, 34), gravity("ICE")), 7, {
          end(at, victim) {
            // zerspringt: Wer danebensteht, friert auch
            for (const other of f.within(at, 1.4)) if (other.id !== victim?.id && f.burn(other, 7)) slow(other, 60, 1), chill(other, 180);
            if (victim?.isValid) slow(victim, 60, 1), chill(victim, 180);
          },
        });
        return false;
      },
      end: f => pose(f.mob, "holding", false),
    },
  },
  think(f) {
    const storm = blizzards.has(f.foe?.id);
    if (storm !== !!f.data.storm) pace(f.mob, "Sturm", (f.data.storm = storm) ? 1.25 : 1);
  },
  guard(f, hit) {
    if (/fire|lava|magma|campfire/i.test(hit.cause)) hit.amount *= 1.5;
  },
  struck: f => void (f.phase === "idle" && play(f.mob, "slam")),
});
/** Spieler, um die gerade ein Schneesturm tobt */
const blizzards = new Set();
on("snowstorm", ({ phase, player }) => player && (phase === "start" ? blizzards.add(player.id) : blizzards.delete(player.id)));
// Zurück an den Absender: Jemand trifft ihn mit einem seiner Eisbrocken
world.afterEvents.projectileHitEntity.subscribe(guard("Yeti", event => {
  if (event.projectile?.typeId !== "kingdomsatwar:ice_chunk" || event.source?.typeId !== "minecraft:player" || event.getEntityHit()?.entity?.typeId !== "kingdomsatwar:yeti") return;
  emit("feat", { player: event.source, id: "adventure/yeti_return" });
}));
