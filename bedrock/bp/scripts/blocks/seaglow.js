// Meeresleuchten: Nachts (und tief unten immer) glimmt das Meer, wo es bewegt wird – hinter Schwimmern, Fischen, Delfinen und Booten her, und an der
// Oberfläche, wo Wellen brechen. In Java zeichnet das jeder Rechner für sich; hier fragt der Server zweimal je Sekunde und nur an den Meeren – und schickt
// für eine ganze Spur, für einen ganzen Wellenkamm nur eine Wolke (gemessen: einzeln waren es fünfzehn Nachrichten je Sekunde an jedes Gerät, allein im Stehen).
import { everyone } from "../core/everyone.js";
import { particle } from "../core/fx.js";
import { isNight } from "../core/sky.js";
import { every } from "../core/time.js";
import { look, quietly } from "./careful.js";

const STEP = 10, SEA = { "minecraft:overworld": 62, "kingdomsatwar:urmeer": 96 }, NEAR = 20, MOST = 10;
const COAST = /ocean|beach|coral_coast|storm_coast|urmeer/;
/** Kennung -> wo und wann er beim letzten Mal war; und wer gerade am Meer ist (alle zwei Sekunden neu gefragt) */
let before = new Map();
const coast = new Map();
let round = 0;

const some = n => (Math.random() - 0.5) * n;
const wet = b => b?.typeId === "minecraft:water" || b?.isWaterlogged === true;

/** Die Spur seit dem letzten Mal: eine Wolke, so lang gezogen wie der Weg. Spieler und Boote kommen jedes Mal dran, alles andere jedes zweite. */
function trail(entity, now, often) {
  if (now.has(entity.id)) return;                                    // zwei Spieler am selben Strand: ein Fisch hat trotzdem nur eine Spur
  const at = entity.location, last = before.get(entity.id);
  if (last && !often && last.round === round - 1) return void now.set(entity.id, last);
  now.set(entity.id, { at, round });
  const boat = often && entity.typeId !== "minecraft:player";
  if (!last || !boat && !entity.isInWater) return;
  const ticks = (round - last.round) * STEP, move = { x: at.x - last.at.x, y: at.y - last.at.y, z: at.z - last.at.z };
  const speed = Math.hypot(move.x, move.y, move.z) / ticks;
  if (speed < 0.03 || speed > 3) return;
  const middle = { x: at.x - move.x / 2, y: at.y - move.y / 2 + (boat ? 0 : 0.4), z: at.z - move.z / 2 };
  if (!wet(look(entity.dimension, middle))) return;
  // (die Wolke streut wie eine Glocke: Ein Sechstel des Wegs nach jeder Seite deckt ihn ganz)
  const spread = { x: Math.abs(move.x) / 6 + 0.15, y: boat ? 0 : Math.abs(move.y) / 6 + 0.15, z: Math.abs(move.z) / 6 + 0.15 };
  particle(entity.dimension, "kingdomsatwar:sea_glow", middle, { count: Math.min(4, Math.ceil(speed * 9)) * Math.min(2, ticks / 5), spread });
}

const shine = quietly((player, now) => {
  const { dimension, location: at } = player, sea = SEA[dimension.id];
  if (sea === undefined || !coast.has(player.id) || !(isNight(player) || at.y < sea - 24)) return;
  trail(player, now, true);
  for (const e of dimension.getEntities({ location: at, maxDistance: NEAR, closest: MOST, excludeTypes: ["minecraft:player", "minecraft:item", "minecraft:xp_orb"] })) {
    const boat = /boat|raft/.test(e.typeId);
    if (boat || e.isInWater) trail(e, now, boat);
  }
  if (Math.abs(at.y - sea) > 24) return;
  // ein Wellenkamm: Lichter in einem schmalen Streifen, der überall auf offenem Wasser liegt
  const x = at.x + some(36), z = at.z + some(36), long = 0.6 + Math.random() * 0.8, turned = Math.random() < 0.5;
  const reach = turned ? { x: long * 2, z: 0.6 } : { x: 0.6, z: long * 2 };
  const open = (dx, dz) => look(dimension, { x: x + dx, y: sea, z: z + dz })?.typeId === "minecraft:water" && look(dimension, { x: x + dx, y: sea + 1, z: z + dz })?.isAir;
  if (open(0, 0) && open(reach.x, reach.z) && open(-reach.x, -reach.z)) {
    particle(dimension, "kingdomsatwar:sea_glow", { x, y: sea + 0.95, z }, { count: 6, spread: { x: reach.x / 2, y: 0, z: reach.z / 2 } });
  }
});

every(STEP, () => {
  const now = new Map(), here = everyone();
  if (round++ % 4 === 0) {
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
