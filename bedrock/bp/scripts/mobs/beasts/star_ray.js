// Der Sternenrochen der Leere: Er zieht friedlich seine Bögen und flieht, wenn man ihn trifft. Mit Leerenblüten gefüttert fasst er Vertrauen (im Mittel nach neun)
// und trägt seinen Freund durch die Leere: Der Blick lenkt, Springen steigt, Ducken sinkt (companions/ride.js). Verletzt heilt ihn eine Blüte.
import { feelings, bond, isTame, nameOf, ownerName, owns } from "../../companions/bond.js";
import { flyingMount, passengers } from "../../companions/ride.js";
import { wins } from "../../companions/taming.js";
import { consume, touch } from "../../companions/touch.js";
import { pose } from "../../core/body.js";
import { emit } from "../../core/bus.js";
import { heal, health } from "../../core/combat.js";
import { kind } from "../../core/kinds.js";
import { actionbar, t } from "../../core/text.js";
import { clamp, norm, sub } from "../../core/vec.js";
import { own } from "../fx.js";
import { drift, halt } from "./lib.js";

const RAY = "kingdomsatwar:star_ray", FLEE = 120;
const isBloom = item => item?.typeId === "kingdomsatwar:void_bloom";
const hurtNow = ray => (life => !!life && life.currentValue < life.effectiveMax)(health(ray));

touch(RAY, [
  {
    name: "feed", when: ({ entity, item }) => isBloom(item) && (!isTame(entity) || hurtNow(entity)),
    run({ entity, player }) {
      consume(player);
      if (isTame(entity)) return heal(entity, 8, { plain: true }), feelings(entity, true);
      if (!wins(entity, player, 3)) return feelings(entity, false);
      bond(entity, player);
      entity.triggerEvent("kaw:be_tame");
      halt(entity);
      feelings(entity, true);
      own(entity, "ambient", 1.2, 1.3);
      emit("tamed", { player, entity, id: RAY });
      return undefined;
    },
  },
  {
    name: "stranger", when: ({ entity, player, item }) => isTame(entity) && !owns(player, entity) && !item,
    run: ({ entity, player }) => actionbar(player, "§7", t("kaw.begleiter.not_yours", nameOf(entity), ownerName(entity))),
  },
]);

flyingMount(RAY, {
  flap: "entity.star_ray.ambient",
  may: (ray, player) => owns(player, ray),
  refuse: (ray, player) => actionbar(player, "§7", t("kaw.begleiter.not_yours", nameOf(ray), ownerName(ray))),
  canFly: () => true, size: () => 0.8, speed: () => 0.075,
  lage: (ray, lage) => ray.triggerEvent(`kaw:be_${lage ?? "free"}`),
  on: halt,
  off: ray => ray.triggerEvent("kaw:be_free"),
  tick(ray, rider, mount) {
    // Er liegt nie auf dem Boden: Sein Reiter ist vom ersten Augenblick an in der Luft
    if (!mount.air) {
      ray.applyImpulse({ x: 0, y: 0.45, z: 0 });
      mount.drop = 2;
      return;
    }
    if (mount.flight % 5) return;
    const v = ray.getVelocity();
    pose(ray, "climb", v.y > 0.12);
    pose(ray, "bank", Math.abs(clamp(((rider.getRotation().y - ray.getRotation().y) % 360 + 540) % 360 - 180, -90, 90)) > 14);
  },
});

kind(RAY, {
  load: ray => isTame(ray) && ray.triggerEvent("kaw:be_tame"),
  hurt(ray, event) {
    const from = event.damageSource.damagingEntity?.location;
    if (!from || passengers(ray).length) return;
    const way = norm({ ...sub(ray.location, from), y: 0 });
    drift(ray, { x: way.x * 0.36, y: 0.08, z: way.z * 0.36 }, FLEE);
  },
});
