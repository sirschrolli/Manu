// Bosse in Räumen (startBossRoom): schläft, erwacht für die Gäste, sieht nur sie, verlässt den Raum nicht, wird stärker gemacht, neu aufgestellt, besiegt.
import { on } from "../core/bus.js";
import { resetBossRoom, roomBoss, startBossRoom } from "../boss/hueter/index.js";
import { probe } from "./lib/probe.js";
import { stage, steel } from "./lib/boss.js";

const said = [];
for (const name of ["boss_started", "boss_defeated", "boss_left", "boss_asleep"]) on(name, e => said.push([name, e.lair]));

probe("bosse3_raum", async ({ ok, equal, player, dimension, wait }) => {
  const place = await stage(dimension, { x: 700, y: 230, z: 0, size: 26 }), { at } = place;
  said.length = 0;
  const room = { min: { x: at.x - 8, y: at.y, z: at.z - 8 }, max: { x: at.x + 8, y: at.y + 6, z: at.z + 8 } };
  const inside = await player({ at: { x: at.x + 3, y: at.y, z: at.z } });
  const body = steel(inside.me);
  body.heal();
  const raum = { dimension, at, yaw: 90, box: room, id: "probe/ende", health: 1.5, damage: 2 };
  // ohne Gäste schläft er
  inside.me.teleport({ x: at.x + 20, y: at.y, z: at.z });
  await wait(5);
  const boss = startBossRoom("sand_pharaoh", raum);
  await wait(25);
  equal(boss.state, "sleep", "schläft ohne Gäste");
  equal(Math.round(boss.entity.getRotation().y), 90, "Blickrichtung");
  ok(startBossRoom("sand_pharaoh", raum) === boss, "derselbe Boss beim zweiten Aufruf");
  // draußen zählt niemand, auch nicht als Gast
  startBossRoom("sand_pharaoh", raum, inside.me);
  await wait(40);
  ok(boss.fighting, `erwacht nicht (${boss.state})`);
  ok(!boss.foes.all().length, "sieht jemanden außerhalb des Raums");
  equal(said.filter(([n, l]) => n === "boss_started" && l === undefined).length, 0, "boss_started ohne Kennung");
  // hinein: Er kämpft, bleibt aber im Raum
  inside.me.teleport({ x: at.x + 6, y: at.y, z: at.z });
  await wait(10);
  ok(boss.foes.all().length === 1, "sieht den Gast nicht");
  ok(Math.abs(boss.tough - 1.5 * 1.25) < 0.01, `Stärke und Härte wirken nicht (${boss.tough})`);
  body.take();
  boss.data.next = 1e6;
  boss.force("sand_pillars", inside.me);
  await wait(45);
  const taken = body.take();
  ok(taken.length > 0, "Säulen treffen nicht");
  inside.me.teleport({ x: at.x + 14, y: at.y, z: at.z });
  await wait(60);
  ok(Math.abs(boss.pos.x - at.x) < 8.5, `verlässt den Raum (${boss.pos.x - at.x})`);
  // niemand mehr da: zurückgestellt
  resetBossRoom("probe/ende");
  await wait(3);
  equal(boss.state, "sleep", "nach dem Abbruch schläft er");
  ok(Math.hypot(boss.pos.x - at.x, boss.pos.z - at.z) < 0.5 && boss.share > 0.99, "steht nicht heil an seinem Platz");
  // besiegt
  inside.me.teleport({ x: at.x + 3, y: at.y, z: at.z });
  await wait(5);
  startBossRoom("sand_pharaoh", raum, [inside.me]);
  await wait(35);
  boss.entity.applyDamage(1e5, { cause: "entityAttack", damagingEntity: inside.me });
  await wait(50);
  ok(!boss.valid && !roomBoss("probe/ende"), "steht nach dem Sieg noch da");
  equal(said.filter(([n, l]) => n === "boss_defeated" && l === "probe/ende").length, 1, "boss_defeated mit Kennung");
  place.clean();
}, { seconds: 60 });
