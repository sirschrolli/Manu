// Das erste Erwachen wie im Film: Wer einen großen Boss zum ersten Mal weckt, dem löst sich die Kamera, zieht einen Bogen um ihn, während er aufsteigt, und kehrt
// zurück, ehe der Kampf beginnt. Beim nächsten Mal bleibt er bei sich; wer sich duckt, auch. (Das gibt es in Java nicht: Dort sieht man vom Erwachen nur, was
// gerade vor einem steht – bei einem Drachen einen Fuß.) `scene: false` in der Beschreibung des Bosses schaltet es ab.
import { world } from "@minecraft/server";
import { playerBook } from "../../core/store.js";
import { every, guard, now, report } from "../../core/time.js";
import { flat } from "../../core/vec.js";
import { clear } from "./space.js";

/** So lange muss er erwachen (Ticks), damit sich eine Fahrt lohnt; so viel davon bleibt vorn und hinten frei. */
const LONG = 80, BEFORE = 8, AFTER = 16;
const seen = playerBook("kaw:boss_scenes", () => ({}));
/** Spieler -> { player, boss, start, until, dimension } */
const watching = new Map();
export const watches = player => watching.has(player.id);

const FREE = "minecraft:free", BLACK = { red: 0, green: 0, blue: 0 };
const dip = (player, fadeInTime, fadeOutTime) => player.camera.fade({ fadeColor: BLACK, fadeTime: { fadeInTime, holdTime: 0.05, fadeOutTime } });

/** Zwei Plätze für die Kamera, von denen aus man ihn frei sieht: erst weit und hoch zur Seite, dann nah und fast von vorn. */
export function shots(boss, from) {
  // so groß ist die ganze Figur: Bei Drachen ragen Hals und Kopf weit über den Trefferkasten hinaus
  const { home, body, dimension } = boss, tall = Math.max(body.height, (body.mouth?.[1] ?? 0) * 1.3), size = Math.max(body.width, tall * 0.8, body.mouth?.[2] ?? 0);
  const base = Math.atan2(from.z - home.z, from.x - home.x), aim = up => ({ x: home.x, y: home.y + tall * up, z: home.z }), look = aim(0.55);
  const spot = (angle, far, up) => ({ x: home.x + Math.cos(angle) * far, y: home.y + up, z: home.z + Math.sin(angle) * far });
  for (const near of [1, 0.75]) {
    for (const wide of [80, 115, 50]) {
      for (const side of [1, -1]) {
        const at = k => base + side * (wide - k * 60) * Math.PI / 180;
        const [a, m, b] = [[0, size * 1.9 + 6, tall * 0.9 + 2.4], [0.5, size * 1.75 + 4.6, tall * 0.7 + 1.8], [1, size * 1.6 + 3.2, tall * 0.5 + 1.2]].map(([k, far, up]) => spot(at(k), far * near, up));
        if ([a, m, b].every(p => dimension.getBlock(p)?.isAir && clear(dimension, look, p))) return { a, b, first: aim(0.4), last: aim(0.58) };
      }
    }
  }
  return undefined;
}

/** Für alle, die ihn noch nie erwachen sahen. */
export function unveil(boss, players) {
  const ticks = boss.def.awaken?.ticks ?? 0;
  if (ticks < LONG || boss.def.scene === false) return;
  const guests = players.filter(player => player.isValid && !seen.of(player)[boss.id] && !watching.has(player.id) && !player.isGliding && flat(player.location, boss.home) < 48);
  if (!guests.length) return;
  let path;
  try {
    path = shots(boss, guests[0].location);
  } catch {
    // dort ist gerade nichts geladen
  }
  if (!path) return;
  for (const player of guests) {
    seen.of(player)[boss.id] = 1;
    seen.touch(player);
    watching.set(player.id, { player, boss, path, start: now() + BEFORE, until: now() + ticks - AFTER, dimension: boss.dimension.id });
    player.addEffect("resistance", ticks + 10, { amplifier: 4, showParticles: false });         // solange er nichts sieht, tut ihm auch niemand etwas
    dip(player, 0.3, 0.45);
  }
}

function leave(own) {
  const { player } = own;
  watching.delete(player.id);
  if (!player.isValid) return;
  dip(player, 0.05, 0.4);
  player.camera.clear();
}
every(1, () => {
  if (!watching.size) return;
  const tick = now();
  for (const own of [...watching.values()]) {
    const { player, boss, path, start, until } = own;
    try {
      if (!player.isValid || tick >= until || !boss.valid || boss.state !== "awakening" || player.dimension.id !== own.dimension || (player.isSneaking && tick > start)) leave(own);
      else if (tick === start) player.camera.setCamera(FREE, { location: path.a, facingLocation: path.first });
      else if (tick === start + 2) player.camera.setCamera(FREE, { location: path.b, facingLocation: path.last, easeOptions: { easeTime: (until - start - 2) / 20, easeType: "InOutSine" } });
    } catch (error) {
      report("Erwachen im Film", error);
      watching.delete(player.id);
      if (player.isValid) player.camera.clear();
    }
  }
}, "Erwachen im Film");
world.afterEvents.playerLeave.subscribe(({ playerId }) => watching.delete(playerId));
world.afterEvents.playerSpawn.subscribe(guard("Erwachen im Film", ({ player }) => watching.has(player.id) && leave(watching.get(player.id))));
