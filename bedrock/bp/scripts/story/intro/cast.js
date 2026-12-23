// Die Darsteller des Intros: stille Abbilder der Drachen, Nyxars und des Heeres (Wesen „vision_…“, tools/kaw/introcast.py). Sie denken nicht, sie
// fallen nicht, niemand verletzt sie; hier werden sie auf ihre Bahn gesetzt. Bewegt werden sie mit Geschwindigkeit statt mit Sprüngen – nur so
// gleiten sie auf dem Bildschirm.
import { world } from "@minecraft/server";
import { everyone } from "../../core/everyone.js";
import { guard, later, soon } from "../../core/time.js";

const TYPE = name => `kingdomsatwar:vision_${name}`;
const JUMP = 7;

export class Actor {
  /** `viewers`: die Spieler, die zusehen; alle anderen sehen ihn nicht. */
  constructor(dimension, name, pos, yaw, { air = false, viewers } = {}) {
    this.name = name;
    this.entity = dimension.spawnEntity(TYPE(name), pos, { initialRotation: yaw });
    this.yaw = yaw;
    this.pos = { ...pos };
    this.hidden = new Set();
    if (air) this.set("kingdomsatwar:poses", 1);
    if (viewers) for (const player of everyone()) if (!viewers.some(viewer => viewer.id === player.id)) this.hide(player);
  }
  /**
   * Für diesen Spieler gibt es ihn nicht. (Zweimal gesagt: Im Augenblick des Auftritts kennt der Bildschirm des anderen ihn vielleicht noch nicht. Wer in
   * einer anderen Welt ist, sieht ihn ohnehin nicht; kommt er herüber, sagt index.js es noch einmal.) Misslingt es, geht die Vorstellung trotzdem weiter.
   */
  hide(player) {
    const tell = guard("Darsteller", () => {
      if (player.isValid && this.valid && player.dimension.id === this.entity.dimension.id) player.setPropertyOverrideForEntity(this.entity, "kingdomsatwar:unseen", true);
    });
    this.hidden.add(player.id);
    tell();
    later(10, tell, "Darsteller");
  }
  get valid() {
    return this.entity.isValid;
  }
  set(property, value) {
    if (this.valid) this.entity.setProperty(property, value);
  }
  /** Fliegt so, dass er im nächsten Augenblick bei `next` ist. */
  fly(next, yaw) {
    const { entity } = this;
    if (!entity.isValid) return;
    const now = entity.location, way = { x: next.x - now.x, y: next.y - now.y, z: next.z - now.z };
    this.pos = now;
    entity.clearVelocity();
    if (Math.hypot(way.x, way.y, way.z) > JUMP) entity.teleport(next, { rotation: { x: 0, y: yaw } });
    else entity.applyImpulse(way);
    if (Math.abs(((yaw - this.yaw + 540) % 360) - 180) > 0.4) entity.setRotation({ x: 0, y: yaw });
    this.yaw = yaw;
  }
  play(animation, controller = "kaw_act") {
    if (this.valid) this.entity.playAnimation(animation, { controller, blendOutTime: 0.25 });
  }
  roar() {
    this.play(`animation.kaw.${this.name}.roar_air`);
  }
  remove() {
    if (this.valid) this.entity.remove();
  }
}

const isActor = entity => entity.isValid && entity.typeId.startsWith("kingdomsatwar:vision_");
/** Räumt übrig gebliebene Darsteller weg (nach einem Absturz mitten im Intro). */
export function sweep() {
  for (const entity of world.getDimension("minecraft:overworld").getEntities({ families: ["kaw_vision"] })) if (isActor(entity)) entity.remove();
}
let live = 0;
/** Solange ein Intro läuft, bleiben sie; sonst hat keiner etwas in der Welt zu suchen. */
export const running = on => void (live += on ? 1 : -1);
world.afterEvents.entityLoad.subscribe(({ entity }) => {
  if (live <= 0 && isActor(entity)) soon(() => isActor(entity) && live <= 0 && entity.remove(), "Darsteller");
});
