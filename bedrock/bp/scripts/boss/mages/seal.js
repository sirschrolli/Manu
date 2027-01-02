// Das Bannsiegel: Wird ein Erzmagier von draußen angegriffen, kämpft er in seinem Turm. Dann versiegelt er das Treppenloch mit einer schimmernden Wand in
// der Farbe seines Elements, und seine Magie hält den Saal zusammen – nichts lässt sich abbauen, setzen oder sprengen, keine Enderperle trägt hinaus –,
// bis er fällt oder niemand mehr da ist (MageBossEntity.seal, MageArenaEvents in Java).
import { every } from "../../core/time.js";
import { allBosses, arenaWorld, clearPlaced, fx, placeFor, protect } from "../core/index.js";

const SEAL = "kingdomsatwar:arcane_barrier";
/** So weit um seinen Platz sucht er Öffnungen im Boden; so weit und so hoch reicht der Schutz des Saals. */
const HOLES = 5.5, HALL = 10.5, ROOF = 12;
/** Boss -> { dimension, x, y, z: sein Platz, holes: die versiegelten Stellen } */
const halls = new Map();

const middle = ({ x, y, z }) => ({ x: x + 0.5, y: y + 0.5, z: z + 0.5 });
/** Setzt oder erneuert das Siegel: Es hält immer nur ein paar Sekunden, damit es auch dann vergeht, wenn der Magier spurlos verschwindet. */
const hold = (boss, holes) => holes.filter(at => placeFor(boss.dimension, at, SEAL, 100, { "kaw:element": boss.def.element }, true));

/** Er erwacht in seinem Turm: Jede Öffnung im Boden um ihn her (das Treppenloch) wird zum Siegel. */
export function seal(boss) {
  // (wen jemand auf einer Wiese ruft, der hat keinen Turm: Dort füllte es Mulden, und ringsum ließe sich nichts mehr bauen)
  if (arenaWorld(boss.dimension) || halls.has(boss) || boss.called) return;
  const { dimension } = boss, [x, y, z] = [boss.home.x, boss.home.y, boss.home.z].map(Math.floor), open = [];
  const block = (a, down, b) => dimension.getBlock({ x: x + a, y: y - 1 - down, z: z + b });
  for (let a = -5; a <= 5; a++) for (let b = -5; b <= 5; b++) {
    if (a * a + b * b > HOLES * HOLES || !block(a, 0, b)?.isAir) continue;
    if (!block(a, 1, b)?.isAir || [2, 3, 4].some(down => block(a, down, b)?.typeId.includes("stairs"))) open.push({ x: x + a, y: y - 1, z: z + b });
  }
  const holes = hold(boss, open);
  if (!holes.length) return;
  halls.set(boss, { dimension, x, y, z, holes });
  for (const at of holes) fx.burst(dimension, "glow", middle(at), { n: 8, radius: 0.5, speed: 0.8, color: boss.color });
  boss.sound("BEACON_ACTIVATE", 2, 1.4);
}

function lift(boss, { dimension, x, y, z, holes }) {
  halls.delete(boss);
  clearPlaced((at, world) => world === dimension.id && holes.some(hole => hole.x === at.x && hole.y === at.y && hole.z === at.z));
  for (const at of holes) fx.burst(dimension, "star", middle(at), { n: 8, radius: 0.5, speed: 1.5, color: boss.color });
  fx.sound(dimension, "BEACON_DEACTIVATE", { x, y, z }, 2, 1.2);
}

protect({
  color: "§d", key: "message.kingdomsatwar.mage.sealed", active: () => halls.size > 0,
  test: (dimension, at) => [...halls.values()].some(({ dimension: { id }, x, y, z }) => id === dimension.id && Math.hypot(at.x - x, at.z - z) <= HALL && at.y >= y - 1 && at.y <= y + ROOF),
});

// Der Stein, auf dem ein Erzmagier steht, und der unter seinem Platz halten immer, auch solange er ruht: Sonst grübe man ihm im Schlaf den Boden weg (Java: rules/MageGround)
const mages = () => allBosses().filter(boss => boss.name.endsWith("_mage"));
const under = (p, at) => !!p && Math.floor(p.x) === at.x && Math.floor(p.y) - 1 === at.y && Math.floor(p.z) === at.z;
protect({ breaks: true, active: () => mages().length > 0, test: (dimension, at) => mages().some(boss => boss.dimension.id === dimension.id && (under(boss.home, at) || under(boss.pos, at))) });

every(40, () => {
  for (const [boss, hall] of halls) boss.valid && (boss.fighting || boss.state === "awakening") ? hold(boss, hall.holes) : lift(boss, hall);
}, "Bannsiegel");
