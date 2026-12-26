// Manuel der Dungeon Master: seine Künste und Akte – und wie er in seiner Halle wartet, bis ihn jemand anspricht.
import { on } from "../core/bus.js";
import { alive } from "../core/combat.js";
import { placeManuel, roomBoss, startBossRoom } from "../boss/hueter/index.js";
import { probe } from "./lib/probe.js";
import { stage, steel } from "./lib/boss.js";
import { trials } from "./lib/bosse3.js";

const said = [], feats = [];
for (const name of ["boss_started", "boss_defeated", "boss_left", "boss_asleep"]) on(name, e => said.push([name, e.lair]));
on("feat", ({ id }) => feats.push(id));

probe("bosse3_manuel", t => trials(t, {
  dungeon_master: { size: 30, spots: { melee: 2.4, die: 9, traps: 8, encounter: 8, curse: 8, slam: 4, move: 9, screen: 8 }, maybe: ["nat20", "die"], linger: { die: 80, screen: 80 } },
}), { seconds: 120 });

probe("bosse3_halle", async ({ ok, equal, player, dimension, wait }) => {
  const place = await stage(dimension, { x: 700, y: 230, z: 0, size: 26 }), { at } = place, y = at.y;
  const raum = { dimension, at, yaw: 90, box: { min: { x: at.x - 12, y, z: at.z - 12 }, max: { x: at.x + 12, y: y + 7, z: at.z + 12 } }, id: "probe/manuel", monsters: ["kingdomsatwar:scarab"] };
  said.length = 0;
  const { me, act } = await player({ at: { x: at.x + 3, y, z: at.z } }), body = steel(me);
  body.heal();
  const boss = startBossRoom("dungeon_master", raum, [me]);
  await wait(40);
  equal(boss.state, "sleep", "wartet, obwohl jemand da ist");
  await act("attack", boss.entity.id);
  await wait(4);
  ok(boss.state === "sleep" && boss.share > 0.99, "lässt sich schlagen, während er wartet");
  // ein Schummler wird abgewiesen
  me.setGameMode("Creative");
  await act("interactEntity", boss.entity.id);
  await wait(10);
  equal(boss.state, "sleep", "spielt mit einem Schummler");
  me.setGameMode("Survival");
  await wait(6);
  await act("interactEntity", boss.entity.id);
  await wait(6);
  equal(boss.state, "awakening", "nimmt die Herausforderung nicht an");
  await wait(40);
  ok(boss.fighting, `kämpft nicht (${boss.state})`);
  equal(said.filter(([n, l]) => n === "boss_started" && l === "probe/manuel").length, 1, "boss_started mit Kennung");
  // seine Begegnung bringt die Gegner dieser Halle
  boss.fury?.hold(1e6);
  boss.force("encounter", me);
  await wait(45);
  const crowd = dimension.getEntities({ type: "kingdomsatwar:scarab", location: at, maxDistance: 20 }).length;
  ok(crowd > 0, "keine Begegnung mit den Gegnern der Halle");
  // eine Eins macht ihn verwundbar, eine Zwanzig trifft kritisch
  const roll = Math.random;
  boss.dismiss();
  boss.idle = 1e6;
  me.teleport({ x: at.x + 7, y, z: at.z }, { facingLocation: boss.center });
  await wait(5);
  Math.random = () => 0;
  boss.force("die", me);
  await wait(75);
  Math.random = roll;
  ok((boss.data.fumble ?? 0) > boss.age, "eine Eins lässt ihn nicht patzen");
  await wait(70);
  boss.idle = 1e6;
  boss.place(at, -90);
  me.teleport({ x: at.x + 7, y, z: at.z }, { facingLocation: boss.center });
  body.take();
  Math.random = () => 0.9999;
  boss.force("die", me);
  await wait(75);
  Math.random = roll;
  const crit = Math.max(0, ...body.take());
  ok(crit >= 18, `eine Zwanzig trifft nicht kritisch (${crit})`);
  // niemand mehr am Tisch: Er wartet wieder
  boss.def.patience = 40;
  me.teleport({ x: at.x + 20, y, z: at.z });
  for (let i = 0; i < 40 && boss.state !== "sleep"; i++) await wait(5);
  boss.def.patience = 600;
  equal(boss.state, "sleep", "wartet nicht wieder");
  ok(boss.share > 0.99 && Math.hypot(boss.pos.x - at.x, boss.pos.z - at.z) < 0.6, "steht nicht heil an seinem Platz");
  // zweite Runde bis zum Sieg
  me.teleport({ x: at.x + 2, y, z: at.z });
  await wait(6);
  await act("interactEntity", boss.entity.id);
  await wait(45);
  boss.entity.applyDamage(1e5, { cause: "entityAttack", damagingEntity: me });
  await wait(90);
  ok(!alive(boss.entity) && !roomBoss("probe/manuel"), "steht nach dem Sieg noch da");
  equal(said.filter(([n, l]) => n === "boss_defeated" && l === "probe/manuel").length, 1, "boss_defeated mit Kennung");
  ok(feats.includes("adventure/dungeon_master"), "der Fortschritt für den Sieg fehlt");
  // vor dem Schlund kämpft er nicht
  const guide = placeManuel(dimension, { x: at.x - 6, y, z: at.z }, 90);
  me.teleport({ x: at.x - 4, y, z: at.z });
  await wait(10);
  await act("interactEntity", guide.id);
  await wait(10);
  equal(said.filter(([n]) => n === "boss_started").length, 2, "kämpft vor dem Schlund");
  guide.remove();
  place.clean();
}, { seconds: 120 });
