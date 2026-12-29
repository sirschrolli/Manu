// Umgeworfen (Java: Floored): Auf wen sich ein Zombie fallen lässt, der liegt einen Augenblick am Boden – er kommt kaum vom Fleck und kann nicht springen, sich aber wehren. Andere Wesen
// stolpern nur. (Wer von seinen Freunden aufgehoben werden muss, liegt anders: story/downed.js.)
import { system } from "@minecraft/server";
import { ask } from "../../core/bus.js";
import { alive, effect } from "../../core/combat.js";
import { every } from "../../core/time.js";
import { mountBelow } from "../../core/riding.js";
import { bind, free } from "./bound.js";

const CAUSE = "Umgeworfen", CONTROLLER = "kaw_umgeworfen";
/** Kennung -> { player, until, camera: Haben wir ihm die Kamera umgestellt? } */
const down = new Map();

export function knockDown(victim, ticks) {
  if (victim.typeId !== "minecraft:player") return void effect(victim, "slowness", ticks, 5);
  const player = victim;
  if (!player.isValid || !alive(player) || ask("downed", { player }) || mountBelow(player) || player.isInWater) return;
  const known = down.get(player.id);
  down.set(player.id, { player, until: system.currentTick + ticks });
  if (known) return;
  bind(player, CAUSE, { speed: -0.9 });
  // Er liegt – für alle anderen, und damit er es auch selbst sieht, einen Augenblick lang von außen
  player.playAnimation("animation.kaw.downed.lie", { controller: CONTROLLER, blendOutTime: 0.15 });
  player.camera.setCamera("minecraft:third_person");
  player.runCommand("camerashake add @s 0.7 0.3 positional");
}

every(1, () => {
  for (const [id, { player, until }] of down) {
    if (player.isValid && system.currentTick < until && alive(player)) continue;
    down.delete(id);
    if (!player.isValid) continue;
    free(player, CAUSE);
    // (ist er inzwischen wirklich zu Boden gegangen, gehören Kamera und Haltung dem)
    if (ask("downed", { player })) continue;
    player.playAnimation("animation.kaw.downed.rise", { controller: CONTROLLER, blendOutTime: 0.2 });
    player.camera.clear();
  }
}, "Umgeworfen");
export const isFloored = player => down.has(player.id);
