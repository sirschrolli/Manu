// Flüche und Segen für die Sinne: was man sieht und hört. Nebel und Schwärze sind eigene Nebel (rp/fogs/dungeon_fluch_*.json), der graue Schleier und
// die Sanduhr eigene Schichten des Bildschirms (rp/ui/kaw_dungeon.json).
import { BlockVolume, HudElement, HudVisibility, system, world } from "@minecraft/server";
import { answer } from "../../core/bus.js";
import { clear, level } from "../../core/effects.js";
import { particle, sound, soundTo } from "../../core/fx.js";
import { mark, unmark } from "../../core/screen.js";
import { every, guard } from "../../core/time.js";
import { bane, together, under, visitOf } from "../banes.js";
import { DungeonBane } from "../generated/bane.js";
import { TAG } from "../tags.js";
import { visitors } from "../record.js";

const chance = n => Math.random() * n < 1;
const behind = (player, far) => {
  const { x, y, z } = player.location, look = player.getViewDirection();
  return { x: x - look.x * far, y, z: z - look.z * far };
};
/** Ein Laut, den nur er hört. */
export const whisper = (player, name, at, volume = 1, pitch = 1) => soundTo(player, name, { at, volume, pitch });

// ------------------------------------------------------------------------------------------------ Nebel
const TAG_FOG = "kaw_dungeon";
/** Legt ihm einen eigenen Nebel vor die Augen (oder nimmt ihn fort). */
export function fog(player, name) {
  const visit = visitOf(player), memo = visit?.memo ?? {};
  if (memo.fog === name || !player.isValid) return;
  memo.fog = name;
  try {
    player.fogSettings.remove(TAG_FOG);
    if (name) player.fogSettings.push(`kingdomsatwar:dungeon_${name}`, TAG_FOG);
  } catch {
    memo.fog = undefined;
  }
}
/** Was sein Nebel gerade ist (mehrere Flüche können einen wollen: der dichtere gilt). */
const wanted = visit => {
  const { dungeon, weak, memo } = visit;
  if (memo.black) return "black";
  if (dungeon.has(DungeonBane.THICK_FOG)) return weak ? "fog_far" : "fog";
  return dungeon.has(DungeonBane.GREY_VEIL) ? "grey" : undefined;
};
const settle = visit => fog(visit.player, wanted(visit));
const unfog = ({ player }) => {
  if (!player.isValid) return;
  try {
    player.fogSettings.remove(TAG_FOG);
  } catch {
    // ohne Bildschirm (simulierte Spieler)
  }
};
// (Den Nebel merkt sich das Spiel am Spieler, unser Besuch endet mit dem Abmelden: Ist der Dungeon verschüttet, wenn er wiederkommt, stünde er sonst für immer darin)
world.afterEvents.playerSpawn.subscribe(guard("Dungeonnebel", ({ player, initialSpawn }) => {
  if (!initialSpawn) return;
  unfog({ player });
  const visit = visitOf(player);
  if (visit) visit.memo.fog = undefined;
}));
bane("THICK_FOG", { tick: settle, leave: unfog });
bane("GREY_VEIL", {
  tick(visit) {
    settle(visit);
    mark(visit.player, "kaw:dunV", visit.weak ? "halb" : "ganz");
  },
  leave(visit) {
    unfog(visit);
    unveil(visit.player);
  },
});
function unveil(player) {
  if (!player.isValid) return;
  unmark(player, "kaw:dunV");
}

// Alle halbe Minute (mit dem Talisman jede Minute) erlöschen die Lichter: erst ein Flackern, dann Finsternis, dann kommen sie wieder – für alle zugleich
const CYCLE = 600, LENGTH = 100;
/** Ist es gerade finster? `time` ist die Spielzeit. */
export function blackout(time, weak) {
  const cycle = weak ? CYCLE * 2 : CYCLE, n = Math.floor(time / cycle), t = time - (n * cycle + (Math.imul(n, 0x9e3779b1) >>> 7) % (cycle - LENGTH - 20));
  if (t < 0 || t >= LENGTH) return false;
  return t < 24 ? (0b101101001101 >> (t >> 1)) % 2 === 1 : t < 84;
}
let flickering = 0, flicker;
function dim() {
  for (const { player } of visitors()) {
    const visit = visitOf(player);
    if (!visit || !under(player, DungeonBane.FLICKERING_LIGHTS)) continue;
    const black = blackout(system.currentTick, visit.weak);
    if (black === !!visit.memo.black) continue;
    visit.memo.black = black;
    settle(visit);
    if (black) {
      whisper(player, "CANDLE_EXTINGUISH", player.location, 0.6, 0.7);
      player.addEffect("darkness", 60, { showParticles: false });
    } else player.removeEffect("darkness");
  }
}
bane("FLICKERING_LIGHTS", {
  enter: () => void (flickering++ || (flicker = system.runInterval(dim, 2))),
  leave(visit) {
    unfog(visit);
    if (--flickering > 0) return;
    flickering = 0;
    system.clearRun(flicker);
  },
});

// ------------------------------------------------------------------------------------------------ Dunkel, Übelkeit, Stimmen
bane("ETERNAL_NIGHT", { tick: ({ player }) => void (!player.getEffect("darkness") && chance(24) && player.addEffect("darkness", 160, { showParticles: false })) });
bane("FEVER_DREAM", { tick: ({ player }) => void (!player.getEffect("nausea") && chance(240) && player.addEffect("nausea", 140, { showParticles: false })) });
const WHISPERS = ["ZOMBIE_STEP", "SKELETON_AMBIENT", "STONE_PRESSURE_PLATE_CLICK_ON", "SOUL_ESCAPE", "AMBIENT_CAVE"];
bane("WHISPERING_WALLS", { tick: ({ player }) => void (chance(30) && whisper(player, WHISPERS[Math.floor(Math.random() * WHISPERS.length)], behind(player, 3), 0.8, 0.7 + Math.random() * 0.3)) });
// (Bedrock lässt einen Klang nicht umlenken: Dafür hört man zu allem, was sich ringsum regt, dieselben Schritte von der anderen Seite)
bane("WRONG_DIRECTION", { tick({ player, dungeon }) {
  if (!chance(4)) return;
  const near = dungeon.dimension.getEntities({ location: player.location, maxDistance: 16, tags: [TAG.mob], closest: 3 }), foe = near[Math.floor(Math.random() * near.length)];
  const { x, z } = player.location, from = foe?.location ?? { x: x + Math.random() * 12 - 6, y: player.location.y, z: z + Math.random() * 12 - 6 };
  whisper(player, foe ? "ZOMBIE_STEP" : "GRAVEL_STEP", { x: 2 * x - from.x, y: from.y, z: 2 * z - from.z }, 0.9, 0.8 + Math.random() * 0.4);
} });
const BARS = [HudElement.Health, HudElement.Hunger, HudElement.Armor];
answer("no_hearts", ({ player }) => under(player, DungeonBane.BLIND_TRUST) || undefined);
bane("BLIND_TRUST", {
  // (immer wieder: Der Held blendet seine Leiste selbst ein und aus)
  tick: ({ player }) => player.onScreenDisplay.setHudVisibility(HudVisibility.Hide, BARS),
  leave: ({ player }) => void (player.isValid && player.onScreenDisplay.setHudVisibility(HudVisibility.Reset, BARS)),
});

// ------------------------------------------------------------------------------------------------ Licht
/** Spieler -> { dimension, at }: wo sein Licht gerade brennt. */
const lights = new Map();
const LIGHT = "minecraft:light_block_14";
function douse(id) {
  const light = lights.get(id);
  if (!light) return;
  lights.delete(id);
  const block = light.dimension.getBlock(light.at);
  if (block?.typeId === LIGHT) block.setType("minecraft:air");
}
let bearers = 0, bearing;
/** Das Licht geht mit ihm. */
function shine() {
  for (const { player } of visitors()) {
    if (!under(player, DungeonBane.LIGHT_BEARER)) continue;
    const { x, y, z } = player.getHeadLocation(), at = { x: Math.floor(x), y: Math.floor(y), z: Math.floor(z) }, old = lights.get(player.id)?.at;
    if (old && old.x === at.x && old.y === at.y && old.z === at.z) continue;
    const block = player.dimension.getBlock(at);
    if (block?.isAir) {
      block.setType(LIGHT);
      douse(player.id);
      lights.set(player.id, { dimension: player.dimension, at });
    } else if (old && Math.hypot(old.x - at.x, old.y - at.y, old.z - at.z) > 3) douse(player.id);
  }
}
bane("LIGHT_BEARER", {
  enter: () => void (bearers++ || (bearing = system.runInterval(shine, 4))),
  leave({ player }) {
    douse(player.id);
    if (--bearers > 0) return;
    bearers = 0;
    system.clearRun(bearing);
  },
});
/** So lange brennt eine Fackel, nachdem man sie zum ersten Mal sah. */
const TORCH_LIFE = 1200;
const TORCHES = ["minecraft:torch", "minecraft:soul_torch", "minecraft:copper_torch"];
bane("DYING_TORCHES", { tick({ player, dungeon }) {
  // (alle drei Sekunden ein Blick ringsum)
  if (Math.floor(system.currentTick / 10) % 6) return;
  const seen = (torches.get(dungeon.index) ?? torches.set(dungeon.index, new Map()).get(dungeon.index)), now = system.currentTick, { dimension } = dungeon;
  const [x, y, z] = [player.location.x, player.location.y, player.location.z].map(Math.floor);
  for (const at of dimension.getBlocks(new BlockVolume({ x: x - 6, y: y - 3, z: z - 6 }, { x: x + 6, y: y + 4, z: z + 6 }), { includeTypes: TORCHES }, true).getBlockLocationIterator()) {
    const key = `${at.x} ${at.y} ${at.z}`, first = seen.get(key);
    if (first === undefined) seen.set(key, now);
    else if (now - first >= TORCH_LIFE) {
      seen.delete(key);
      dimension.getBlock(at)?.setType("minecraft:air");
      particle(dimension, "large_smoke", { x: at.x + 0.5, y: at.y + 0.6, z: at.z + 0.5 }, { count: 6, spread: 0.1, speed: 0.01 });
      sound(dimension, "FIRE_EXTINGUISH", at, { volume: 0.5, pitch: 1.3 });
    }
  }
} });
/** Dungeon -> { „x y z“ -> wann man die Fackel zum ersten Mal sah } */
export const torches = new Map();

// ------------------------------------------------------------------------------------------------ Leuchten
bane("GHOST_LIGHT", { tick({ player, dungeon }) {
  for (const foe of dungeon.dimension.getEntities({ location: player.location, maxDistance: 48, tags: [TAG.mob] })) if (level(foe, "glowing")) clear(foe, "glowing");
} });
// Leuchtende Gefährten: Man sieht einander durch die Wände – Bedrock kennt kein Leuchten, darum steht über jedem ein Licht, das auch hinter Mauern zu sehen ist
together("SHINING_COMPANIONS", (dungeon, party) => {
  for (const player of party) for (const mate of party) {
    if (mate === player) continue;
    const from = player.getHeadLocation(), { x, y, z } = mate.location, d = { x: x - from.x, y: y + 1 - from.y, z: z - from.z }, far = Math.hypot(d.x, d.y, d.z), near = Math.min(far, 5) / Math.max(0.1, far);
    if (far > 6) player.spawnParticle("kingdomsatwar:dungeon_companion", { x: from.x + d.x * near, y: from.y + d.y * near, z: from.z + d.z * near });
  }
});
every(6000, () => torches.size > 20 && torches.clear(), "Fackeln vergessen");
