// Spiegelbilder der Erzmagier: Sie sehen aus wie ihr Meister, durchscheinend und flackernd, und werfen schwache Geschosse. Ein einziger Treffer lässt eines
// zerplatzen; nach fünfzehn Sekunden – oder wenn ihr Meister fällt – verblassen sie von selbst.
import { onDamage } from "../../core/damage.js";
import { kind } from "../../core/kinds.js";
import { every, soon } from "../../core/time.js";
import { randInt } from "../../core/vec.js";
import { fx, middle, turn, unit, yawOf } from "../core/index.js";
import { missile } from "./missiles.js";
import { ORDER, plain } from "./tools.js";

const ID = "kingdomsatwar:mage_image", LIFE = 300;
const images = new Map();

/** Ein Spiegelbild seines Meisters an dieser Stelle. */
export function mirror(boss, at) {
  at = boss.apart(at);
  const entity = boss.summon(ID, at, e => e.setProperty("kingdomsatwar:look", ORDER.indexOf(boss.def.element)));
  if (!entity) return undefined;
  images.set(entity.id, { entity, boss, yaw: boss.yaw, age: 0, shot: randInt(25, 54) });
  fx.burst(boss.dimension, "glow", { ...at, y: at.y + 1.2 }, { n: 26, radius: 0.5, speed: 2, color: boss.color });
  return entity;
}
export const imagesOf = boss => [...images.values()].filter(image => image.boss === boss && image.entity.isValid).length;

function vanish(id) {
  const image = images.get(id);
  images.delete(id);
  if (!image?.entity.isValid) return;
  const { entity, boss } = image, at = { ...entity.location, y: entity.location.y + 1.2 };
  fx.burst(entity.dimension, "glow", at, { n: 26, radius: 0.5, speed: 2.4, color: boss.color });
  fx.burst(entity.dimension, "cloud", at, { n: 8, radius: 0.5, speed: 0.8, size: 0.4 });
  fx.sound(entity.dimension, "ILLUSIONER_MIRROR_MOVE", at, 1, 1.6);
  boss.minions.delete(id);
  entity.remove();
}

every(2, () => {
  for (const [id, image] of images) {
    const { entity, boss } = image;
    if (!entity.isValid || !boss.valid || boss.state !== "fight" || (image.age += 2) > LIFE) {
      vanish(id);
      continue;
    }
    const { target } = boss;
    if (!target?.isValid) continue;
    const l = entity.location, m = middle(target);
    image.yaw = turn(image.yaw, yawOf({ x: m.x - l.x, z: m.z - l.z }), 20);
    entity.setRotation({ x: 0, y: image.yaw });
    if ((image.shot -= 2) > 0) continue;
    image.shot = randInt(45, 79);
    entity.playAnimation("animation.kaw.mage_image.gesture_2", { blendOutTime: 0.2 });
    const from = { ...l, y: l.y + 2.4 };
    missile(boss, target, from, unit({ x: m.x - from.x, y: m.y - from.y, z: m.z - from.z }), 0.45, plain(boss, 2));
    fx.sound(entity.dimension, `${boss.def.voice}.cast`, from, 0.6, 1.15);
  }
}, "Spiegelbilder");

onDamage("Spiegelbild", 5, hit => {
  if (!images.has(hit.target.id)) return;
  hit.cancel = true;
  soon(() => vanish(hit.target.id), "Spiegelbild");
});
// Was nach einem Neustart noch dasteht, gehört niemandem mehr
kind(ID, { load: entity => void (images.has(entity.id) || entity.remove()) });
