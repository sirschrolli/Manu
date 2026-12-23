// Priesterin, König, Schlange, Kantor und Gladiator: Ignara, Phasmor, Quetzara, Sordin und Ventor auf dem Prüfstand – und die Arena, deren Käfige man erst bezwingen muss.
import { BlockVolume } from "@minecraft/server";
import { allBosses } from "../boss/core/index.js";
import { probe } from "./lib/probe.js";
import { stage, steel } from "./lib/boss.js";
import { trials } from "./lib/bosse3.js";

const size = 30;
probe("bosse3_tempel_a", t => trials(t, {
  ignara: { size, spots: { lash: 4, snare: 10, wave: 5, pillars: 8, wreath: 8, opal_rain: 9, call: 8, dive: 9 }, linger: { wave: 40, pillars: 40, wreath: 30 } },
  phasmor: { size, spots: { slash: 3.4, blink: 8, hurl: 10, rifts: 8, gaze: 9, storm: 6 }, linger: { hurl: 40 }, maybe: ["stagger"] },
  quetzara: { size, spots: { bite: 4.4, spit: 9, rain: 10, feathers: 9, whip: 4, constrict: 4, stun: 5 }, linger: { spit: 40, rain: 40 }, maybe: ["stun"],
    // den Schwanz bekommt nur zu spüren, wer hinter ihr steht
    prepare(boss, me, art) {
      if (art !== "whip") return;
      const { limbs, at } = boss.data.leib;
      me.teleport({ x: limbs[9].at.x, y: at.y, z: limbs[9].at.z + 2 });
    } },
}), { seconds: 170 });
probe("bosse3_tempel_b", t => trials(t, {
  ventor: { size, spots: { gust: 5, thrust: 3.6, net: 8, throw: 9, charges: 9, vortex: 7, dive: 8, cyclone: 3 }, linger: { vortex: 70 } },
  sordin: { size, spots: { swing: 3.4, sonic: 10, chord: 6, notes: 9, silence: 8, echo: 9 }, linger: { chord: 40, notes: 70, echo: 30 }, maybe: ["stagger"] },
}), { seconds: 150 });

probe("bosse3_arena", async ({ ok, equal, player, dimension, wait }) => {
  const place = await stage(dimension, { x: 0, y: 230, z: 1200, size: 26 }), { at } = place, seal = { x: 0, y: 229, z: 1200 }, cages = [[10, 0], [0, 10], [-10, 0]];
  dimension.fillBlocks(new BlockVolume({ x: seal.x - 1, y: 228, z: seal.z - 1 }, { x: seal.x + 1, y: 228, z: seal.z + 1 }), "minecraft:stone");
  dimension.getBlock(seal).setType("kingdomsatwar:arena_seal");
  for (const [x, z] of cages) dimension.getBlock({ x: seal.x + x, y: 230, z: seal.z + z }).setType("minecraft:trial_spawner");
  const phase = () => dimension.getBlock(seal)?.permutation.getState("kaw:phase"), mobs = () => dimension.getEntities({ location: at, maxDistance: 26, families: ["monster"] });
  const { me } = await player({ at: { x: at.x + 6, y: at.y, z: at.z } }), body = steel(me);
  body.heal();
  equal(phase(), "dormant", "das Siegel schläft anfangs");
  let most = 0, beaten = 0;
  for (let i = 0; i < 160 && phase() === "dormant"; i++) {
    await wait(10);
    const now = mobs();
    most = Math.max(most, now.length);
    // einen nach dem anderen erlegen; der Spieler geht von Käfig zu Käfig
    for (const mob of now.slice(0, 2)) mob.kill(), beaten++;
    if (i % 12 === 0) me.teleport({ x: at.x + cages[Math.floor(i / 12) % 3][0] * 0.6, y: at.y, z: at.z + cages[Math.floor(i / 12) % 3][1] * 0.6 });
    body.heal();
  }
  console.warn(`[KAW] Arena: höchstens ${most} zugleich, ${beaten} erlegt`);
  ok(most > 0, "aus den Käfigen kommt nichts");
  equal(phase(), "ready", "alle Käfige bezwungen, aber das Siegel ist nicht bereit");
  me.teleport({ x: at.x + 5, y: at.y, z: at.z });
  const find = () => allBosses().find(b => b.name === "ventor");
  for (let i = 0; i < 20 && !find(); i++) await wait(5);
  const boss = find();
  if (ok(boss, "Ventor steigt nicht aus dem Sand")) {
    await wait(12);
    equal(phase(), "awake", "das Siegel merkt nicht, dass er kämpft");
    for (let i = 0; i < 40 && !boss.fighting; i++) await wait(5);
    ok(boss.fighting, "Ventor kämpft nicht");
    boss.entity.applyDamage(1e5, { cause: "entityAttack", damagingEntity: me });
    for (let i = 0; i < 40 && boss.valid; i++) await wait(5);
    await wait(20);
    equal(phase(), "conquered", "nach dem Sieg");
    await wait(60);
    equal(mobs().length, 0, "die Käfige ruhen nicht");
  }
  place.clean();
}, { seconds: 200 });
