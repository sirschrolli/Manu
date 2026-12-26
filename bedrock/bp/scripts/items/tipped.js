// Pfeile, in einen der sieben eigenen Tränke getaucht: Sie fliegen von Minecrafts Bogen und Armbrust (gear/bows.js), tragen die Farbe des Tranks hinter
// sich her und geben, wen sie treffen, ein Achtel seiner Dauer (die Härte der Welt kürzt auch sie). Was danebengeht, kann man wieder aufheben.
import { world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { alive } from "../core/combat.js";
import { apply, COLORS } from "../core/effects.js";
import { particle } from "../core/fx.js";
import { kind } from "../core/kinds.js";
import { guard } from "../core/time.js";
import { TIPPED } from "../data/tipped.js";
import { arrowKind } from "../gear/bows.js";

const MOD = "kingdomsatwar:", SHOT = `${MOD}tipped_arrow_shot`;
/** Kennung des Geschosses -> [Wirkung, Ticks, Stufe] */
const inside = new Map();
for (const [name, values] of Object.entries(TIPPED)) {
  arrowKind(MOD + name, SHOT, (shot, item) => {
    inside.set(shot.id, values);
    shot.setDynamicProperty("kaw:stack", JSON.stringify({ id: item }));          // (das hebt items/shots.js auf)
  });
}
world.afterEvents.projectileHitEntity.subscribe(guard("Getränkter Pfeil", event => {
  const values = inside.get(event.projectile?.id), victim = values && event.getEntityHit()?.entity;
  if (!victim?.isValid || !alive(victim)) return;
  inside.delete(event.projectile.id);
  const [effect, ticks, level] = values;
  apply(victim, effect, Math.max(1, Math.round(ticks * ask("potion_time", { player: victim }, 1))), level);
}));
kind(SHOT, {
  every: 2,
  tick(shot) {
    const values = inside.get(shot.id);
    if (!values || shot.getProperty(`${MOD}stuck`)) return;
    const [red, green, blue] = COLORS[values[0]] ?? [1, 1, 1];
    particle(shot.dimension, "kingdomsatwar:effect", shot.location, { color: { red, green, blue } });
  },
});
world.afterEvents.entityRemove.subscribe(({ removedEntityId }) => inside.delete(removedEntityId));
