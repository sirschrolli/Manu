// Steine, die sich aus der Decke lösen: erst rieselt einen Augenblick lang Staub, dann fällt einer – wer darunter steht, den trifft er. So beim Fluch
// „Steinschlag“ und wenn ein Dungeon einstürzt. Woraus er ist, sagt die Art (rp/entity/dungeon_rock.entity.json).
import { system, world } from "@minecraft/server";
import { alive, hurt } from "../core/combat.js";
import { particle, sound } from "../core/fx.js";
import { guard, later } from "../core/time.js";
import { plays } from "./record.js";

const ROCK = "kingdomsatwar:dungeon_rock", WARNING = 16, MOST = 40;
const STONE = { crypt: "cobbled_deepslate", forge: "blackstone", ice: "packed_ice", sunken: "mossy_cobblestone", tomb: "sandstone", nest: "packed_mud", fungal: "mossy_cobblestone", clockwork: "polished_deepslate" };
/** Fallende Steine: { rock, dimension, block, top, last } */
const falling = new Set();
let running;

/** Hier löst sich gleich einer; `at` ist der freie Block unter der Decke. */
export function dropRock(dungeon, at) {
  const { dimension } = dungeon, block = `minecraft:${STONE[dungeon.theme.id()]}`, top = { x: at.x + 0.5, y: at.y + 0.9, z: at.z + 0.5 };
  sound(dimension, "GRAVEL_BREAK", top, { volume: 0.7, pitch: 0.5 });
  for (let k = 0; k < WARNING; k += 4) later(k + 1, () => particle(dimension, "block", top, { block, count: 3, spread: { x: 0.3, y: 0.05, z: 0.3 } }), "Staub");
  later(WARNING, () => {
    if (falling.size >= MOST || !dimension.getBlock(at)?.isAir) return;
    const rock = dimension.spawnEntity(ROCK, { x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
    rock.setProperty("kingdomsatwar:stone", dungeon.theme.ordinal());
    falling.add({ rock, dimension, block, top: at.y, last: rock.location, hit: new Set(), age: 0 });
    running ??= system.runInterval(guard("Steinschlag", fall), 1);
  }, "Stein löst sich");
}
function fall() {
  for (const entry of falling) {
    const { rock, dimension, top, hit } = entry;
    if (!rock.isValid) {
      falling.delete(entry);
      continue;
    }
    const { x, y, z } = rock.location, stands = entry.age > 2 && Math.abs(y - entry.last.y) < 0.01;
    // (wie ein fallender Block in Java: ein Punkt je Block nach dem ersten, höchstens sechs)
    const amount = Math.min(6, Math.floor(top - y - 0.4));
    if (amount > 0) {
      for (const victim of dimension.getEntities({ location: { x, y: y - 0.8, z }, maxDistance: 2.2, excludeTypes: [ROCK, "minecraft:item", "minecraft:xp_orb"] })) {
        const p = victim.location;
        if (hit.has(victim.id) || Math.abs(p.x - x) > 0.85 || Math.abs(p.z - z) > 0.85 || !victim.getComponent("minecraft:health") || !alive(victim) || (victim.typeId === "minecraft:player" && !plays(victim))) continue;
        hit.add(victim.id);
        hurt(victim, amount, undefined, "fallingBlock");
      }
    }
    entry.last = rock.location;
    if (!stands && ++entry.age < 80) continue;
    particle(dimension, "block", { x, y: y + 0.3, z }, { block: entry.block, count: 24, spread: { x: 0.35, y: 0.2, z: 0.35 } });
    sound(dimension, "STONE_BREAK", rock.location, { pitch: 0.7 });
    rock.remove();
    falling.delete(entry);
  }
  if (falling.size) return;
  system.clearRun(running);
  running = undefined;
}
// Was ein Neustart in der Luft hängen ließ, ist fort
world.afterEvents.entityLoad.subscribe(guard("Steinschlag", ({ entity }) => entity.isValid && entity.typeId === ROCK && ![...falling].some(entry => entry.rock.id === entity.id) && entity.remove()));

/** Die freie Stelle unter der Decke über diesem Ort (mindestens drei Blöcke hoch, höchstens `far`) – oder undefined. */
export function ceilingOver(dimension, at, far = 12) {
  const feet = { x: Math.floor(at.x), y: Math.floor(at.y + 0.1), z: Math.floor(at.z) };
  if (!dimension.getBlock(feet)?.isAir) return undefined;
  for (let dy = 1; dy <= far; dy++) {
    const block = dimension.getBlock({ ...feet, y: feet.y + dy });
    if (!block) return undefined;
    if (!block.isAir) return dy > 3 ? { ...feet, y: feet.y + dy - 1 } : undefined;
  }
  return undefined;
}
