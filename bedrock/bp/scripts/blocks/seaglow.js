// Meeresleuchten: Nachts (und tief unten immer) glimmt das Meer, wo es bewegt wird – hinter Schwimmern, Fischen, Delfinen und Booten her, und an der
// Oberfläche, wo Wellen brechen. In Java zeichnet das jeder Rechner für sich; hier fragt der Server viermal je Sekunde und nur an den Meeren.
import { everyone } from "../core/everyone.js";
import { particle } from "../core/fx.js";
import { isNight } from "../core/sky.js";
import { every } from "../core/time.js";
import { look, quietly } from "./careful.js";

const STEP = 5, SEA = { "minecraft:overworld": 62, "kingdomsatwar:urmeer": 96 }, NEAR = 20, MOST = 10;
const COAST = /ocean|beach|coral_coast|storm_coast|urmeer/;
/** Kennung -> wo er beim letzten Mal war; und wer gerade am Meer ist (alle zwei Sekunden neu gefragt) */
let before = new Map();
const coast = new Map();
let round = 0;

const some = n => (Math.random() - 0.5) * n;
const wet = b => b?.typeId === "minecraft:water" || b?.isWaterlogged === true;

function trail(entity, now, boat) {
  const at = entity.location, last = before.get(entity.id);
  now.set(entity.id, at);
  if (!last || !boat && !entity.isInWater) return;
  const move = { x: at.x - last.x, y: at.y - last.y, z: at.z - last.z }, speed = Math.hypot(move.x, move.y, move.z) / STEP;
  if (speed < 0.03 || speed > 3) return;
  for (let n = Math.min(4, Math.ceil(speed * 9)); n > 0; n--) {
    const back = Math.random(), where = { x: at.x - move.x * back + some(0.7), y: at.y + (boat ? 0 : Math.random() * 0.8), z: at.z - move.z * back + some(0.7) };
    if (wet(look(entity.dimension, where))) particle(entity.dimension, "kingdomsatwar:sea_glow", where);
  }
}

const shine = quietly((player, now) => {
  const { dimension, location: at } = player, sea = SEA[dimension.id];
  if (sea === undefined || !coast.has(player.id) || !(isNight(player) || at.y < sea - 24)) return;
  trail(player, now, false);
  for (const e of dimension.getEntities({ location: at, maxDistance: NEAR, closest: MOST, excludeTypes: ["minecraft:player", "minecraft:item", "minecraft:xp_orb"] })) {
    const boat = /boat|raft/.test(e.typeId);
    if (boat || e.isInWater) trail(e, now, boat);
  }
  if (Math.abs(at.y - sea) > 24) return;
  for (let i = 0; i < 3; i++) {
    const x = at.x + some(36), z = at.z + some(36);
    if (look(dimension, { x, y: sea, z })?.typeId === "minecraft:water" && look(dimension, { x, y: sea + 1, z })?.isAir) particle(dimension, "kingdomsatwar:sea_glow", { x, y: sea + 0.95, z });
  }
});

every(STEP, () => {
  const now = new Map(), here = everyone();
  if (round++ % 8 === 0) {
    coast.clear();
    for (const p of here) {
      try {
        if (p.isValid && SEA[p.dimension.id] !== undefined && COAST.test(p.dimension.getBiome(p.location).id)) coast.set(p.id, true);
      } catch {
        // gerade erst dorthin getragen: die Gegend ist noch nicht geladen
      }
    }
  }
  if (coast.size) for (const p of here) if (p.isValid) shine(p, now);
  before = now;
}, "Meeresleuchten");
