// Delfine kennen den Meeresgrund: Wer einem rohen Kabeljau oder Lachs gibt, dem schwimmt er voran – zum Versunkenen Tempel, zu einem Muschelfeld oder zu den
// Gebeinen eines Seedrachen, je nachdem, was am nächsten liegt (in Java das Strukturmerkmal dolphin_located). Die Schätze, zu denen Minecraft seine Delfine
// schickt, gibt es in unserer Oberwelt nicht. Er wartet, wenn man zurückfällt, und springt am Ziel aus dem Wasser.
import { consume, touch } from "../companions/touch.js";
import { particle, sound } from "../core/fx.js";
import { every, now, report } from "../core/time.js";
import { flat, yawTo } from "../core/vec.js";
import { placesNear } from "./places.js";
import { nearest } from "./plan.js";

const GOALS = ["sunken_temple", "clam_field", "sea_dragon"], FISH = new Set(["minecraft:cod", "minecraft:salmon"]);
/** So weit weiß er Bescheid; so nah ist man da; so weit darf man zurückfallen, bis er wartet und bis er aufgibt; so lange hat er Geduld (Ticks) */
const FAR = 900, HERE = 14, WAITS = 14, GONE = 56, PATIENCE = 20 * 300;
/** Knapp unter den Wellen: Dort atmet er, und dort sieht man ihn vom Boot aus */
const HIGH = 61.4, LOW = 59.4;

const guides = new Map();

/** Was am nächsten liegt: erst, was schon feststeht, sonst sucht die Karte der Welt eins aus. */
async function goalFor(dimension, at) {
  const known = GOALS.flatMap(kind => placesNear(dimension, at, FAR, kind, true)).filter(place => flat(place, at) > HERE);
  if (known.length) return known.sort((a, b) => flat(a, at) - flat(b, at))[0];
  for (const kind of GOALS) {
    const place = await nearest(kind, dimension, at, { within: FAR, reach: FAR });
    if (place) return place;
  }
  return undefined;
}

/** Lässt den Delfin seinen Weg antreten; gibt das Ziel zurück (oder nichts, wenn weit und breit keins liegt). */
export async function lead(dolphin, player) {
  const { dimension, location } = dolphin, goal = dimension.id === "minecraft:overworld" ? await goalFor(dimension, location) : undefined;
  if (!dolphin.isValid || !player.isValid) return undefined;
  if (!goal) return void sound(dimension, "mob.dolphin.idle_water", dolphin.location);
  guides.set(dolphin.id, { dolphin, player, goal: { x: goal.x, z: goal.z }, until: now() + PATIENCE, said: 0 });
  sound(dimension, "mob.dolphin.play", dolphin.location);
  return goal;
}

touch("minecraft:dolphin", [{
  name: "feed",
  when: ({ item }) => FISH.has(item?.typeId),
  run: ({ entity, player }) => {
    consume(player, "Mainhand");
    const at = entity.location;
    sound(entity.dimension, "mob.dolphin.eat", at);
    particle(entity.dimension, "happy_villager", { ...at, y: at.y + 0.8 }, { count: 6, spread: 0.5 });
    lead(entity, player).catch(error => report("Delfin", error));
  },
}]);

function swim(guide) {
  const { dolphin, player, goal } = guide;
  if (!dolphin.isValid || !player.isValid || player.dimension.id !== dolphin.dimension.id || now() > guide.until) return false;
  const at = dolphin.location, gap = flat(at, player.location), rest = flat(at, goal), { dimension } = dolphin;
  if (gap > GONE) return false;
  if (rest < HERE) {
    dolphin.applyImpulse({ x: 0, y: 0.7, z: 0 });
    sound(dimension, "mob.dolphin.jump", at);
    particle(dimension, "dolphin", at, { count: 24, spread: 1 });
    return false;
  }
  if (!dolphin.isInWater) return true;
  if (now() - guide.said > 80) {
    guide.said = now();
    sound(dimension, "mob.dolphin.idle_water", at);
  }
  particle(dimension, "dolphin", at, { count: 3, spread: 0.5 });
  const speed = gap > WAITS ? 0.03 : gap > 8 ? 0.2 : 0.34, v = dolphin.getVelocity();
  const want = { x: (goal.x - at.x) / rest * speed, y: at.y > HIGH ? -0.06 : at.y < LOW ? 0.08 : 0, z: (goal.z - at.z) / rest * speed };
  dolphin.setRotation({ x: 0, y: yawTo(at, goal) });
  dolphin.applyImpulse({ x: (want.x - v.x) * 0.8, y: (want.y - v.y) * 0.5, z: (want.z - v.z) * 0.8 });
  return true;
}
every(4, () => {
  for (const [id, guide] of guides) if (!swim(guide)) guides.delete(id);
}, "Delfine");
