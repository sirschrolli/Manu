// Misst, was das Spiel mit Geschossen macht (nur zum Entwickeln).
import { system, world } from "@minecraft/server";
import { health } from "../core/combat.js";
import { launch } from "../war/siege/shots.js";
import { SIEGE } from "../war/siege/types.js";
import { probe } from "./lib/probe.js";

const say = (...x) => console.warn(`[KAW] Messen: ${x.map(v => (typeof v === "string" ? v : JSON.stringify(v, (k, n) => (typeof n === "number" ? Math.round(n * 100) / 100 : n)))).join(" ")}`);
probe("Messen", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player({ at: { x: at.x + 8.5, y: at.y, z: at.z - 12 } });
  me.addEffect("resistance", 20000, { amplifier: 255 });
  const foes = [0, 1.6, 3.2].map(z => dimension.spawnEntity("minecraft:husk", { x: at.x + 0.5, y: at.y, z: at.z + z }));
  for (const foe of foes) foe.addEffect("slowness", 2000, { amplifier: 9 });
  await wait(10);
  const a = world.afterEvents.projectileHitEntity.subscribe(e => {
    const t = e.getEntityHit().entity;
    say("Treffer", system.currentTick, foes.findIndex(f => f.id === t?.id), e.location, e.hitVector);
  }), b = world.afterEvents.projectileHitBlock.subscribe(e => say("Block", system.currentTick, e.location, e.hitVector));
  launch(dimension, { type: SIEGE.ballista, side: { key: me.id, lord: me.id }, by: me, engine: "" }, { x: at.x + 0.5, y: at.y + 1.3, z: at.z - 8 }, { x: 0, y: 0, z: 3.6 });
  for (let i = 0; i < 14; i++) {
    say(system.currentTick, dimension.getEntities({ type: "kingdomsatwar:siege_projectile" }).map(e => [e.location, e.getVelocity()]));
    await wait(1);
  }
  say("Leben", foes.map(f => (f.isValid ? [f.location.z - at.z, health(f)?.currentValue] : "tot")));
  world.afterEvents.projectileHitEntity.unsubscribe(a);
  world.afterEvents.projectileHitBlock.unsubscribe(b);
  ok(true, "");
}, { seconds: 60 });
