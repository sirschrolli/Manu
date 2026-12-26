// Geschosse, die im selben Tick am selben Ort starten, dürfen einander nicht treffen – sonst verschwindet ein Fächer, ehe ihn jemand sieht.
import { EntityTypes } from "@minecraft/server";
import { probe } from "./lib/probe.js";

const SHOT = /^kingdomsatwar:(.*(_shot|_projectile|_bolt|_arrow)|opal_shard|warden_shard|thrown_.*)$/;

probe("Fächer", async ({ ok, dimension, at, wait }) => {
  const names = EntityTypes.getAll().map(type => type.id).filter(id => SHOT.test(id)).sort((a, b) => b.includes("boss_projectile") - a.includes("boss_projectile"));
  ok(names.length > 10, `nur ${names.length} Geschosse gefunden`);
  for (const id of names) {
    const start = { x: at.x + 0.5, y: at.y + 6, z: at.z + 0.5 };
    const shots = [-12, 0, 12].map(degrees => {
      const shot = dimension.spawnEntity(id, start), flight = shot.getComponent("minecraft:projectile"), a = degrees * Math.PI / 180;
      flight?.shoot({ x: Math.sin(a) * 1.2, y: 0, z: Math.cos(a) * 1.2 });
      return shot;
    });
    await wait(4);
    const left = shots.filter(s => s.isValid).length;
    ok(left === 3, `${id}: nur ${left} von 3 fliegen noch`);
    shots.forEach(s => s.isValid && s.remove());
  }
  // und sie treffen weiter
  const cow = dimension.spawnEntity("minecraft:cow", { x: at.x + 0.5, y: at.y, z: at.z + 6.5 });
  await wait(20);
  let hits = 0;
  const shot = dimension.spawnEntity(names[0], { x: cow.location.x, y: cow.location.y + 0.7, z: at.z + 0.5 });
  shot.getComponent("minecraft:projectile").shoot({ x: 0, y: 0, z: 1.2 });
  for (let i = 0; i < 20 && shot.isValid; i++) await wait(1);
  if (!shot.isValid) hits++;
  ok(hits === 1, `${names[0]} trifft die Kuh nicht mehr`);
  cow.remove();
}, { seconds: 120 });
