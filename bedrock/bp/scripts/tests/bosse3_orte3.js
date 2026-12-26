// Ignara, Phasmor, Sordin und Quetzara in ihren echten Bauwerken, Ventor in seiner Arena (braucht die Bauwerke im Paket).
import { BlockVolume } from "@minecraft/server";
import { allBosses, groundY } from "../boss/core/index.js";
import { probe } from "./lib/probe.js";
import { journey, visit } from "./lib/bosse3.js";

probe("bosse3_ort_flammen", t => visit(t, "ignara", { realm: "nether", kind: "flame_sanctuary", core: "flame_altar" }), { seconds: 300 });
probe("bosse3_ort_phasen", t => visit(t, "phasmor", { realm: "end", kind: "phase_sanctuary", core: "void_throne" }), { seconds: 300 });
probe("bosse3_ort_kathedrale", t => visit(t, "sordin", { realm: "overworld", kind: "silent_cathedral", core: "organ_desk", last: "silenced" }), { seconds: 300 });
probe("bosse3_ort_tempel", t => visit(t, "quetzara", { realm: "overworld", kind: "serpent_temple", core: "serpent_altar", last: "fallen", off: 1.7 }), { seconds: 300 });

probe("bosse3_ort_arena", async t => {
  const { ok, equal, wait } = t, trip = await journey(t, { realm: "overworld", kind: "trial_arena", core: "arena_seal", deep: true });
  if (!trip) return;
  const { me, body, dimension, mark } = trip, c = { x: mark.x + 0.5, y: mark.y + 1, z: mark.z + 0.5 }, phase = () => dimension.getBlock(mark)?.permutation.getState("kaw:phase");
  me.teleport({ ...c, y: c.y + 6 });
  // erst zählen, wenn jeder Chunk der Arena da ist (so hält es auch das Siegel): Einer, der noch fehlt, nähme seinen Käfig mit
  const steps = [-18, -6, 6, 18];
  for (let i = 0; i < 60 && !steps.every(x => steps.every(z => dimension.getBlock({ ...c, x: c.x + x, z: c.z + z }))); i++) await wait(5);
  const cages = [...dimension.getBlocks(new BlockVolume({ x: c.x - 18, y: c.y - 4, z: c.z - 18 }, { x: c.x + 18, y: c.y + 1, z: c.z + 18 }), { includeTypes: ["minecraft:trial_spawner"] }, true).getBlockLocationIterator()]
    .filter(p => p.x !== mark.x || p.z !== mark.z);
  ok(cages.length >= 6, `Arena: nur ${cages.length} Käfige`);
  equal(phase(), "dormant", "Arena: das Siegel schläft anfangs");
  me.setGameMode("Survival");
  body.heal();
  const kinds = new Map(), mobs = () => dimension.getEntities({ location: c, maxDistance: 30, families: ["monster"] }).filter(e => !e.typeId.startsWith("kingdomsatwar:"));
  dimension.runCommand("gamerule domobspawning true");                                   // (sonst warten auch die Prüfungsspawner)
  for (let i = 0; i < 240 && phase() === "dormant"; i++) {
    if (i % 16 === 0) {
      const at = cages[i / 16 % cages.length], k = 0.75, p = { x: c.x + (at.x + 0.5 - c.x) * k, y: c.y + 1.5, z: c.z + (at.z + 0.5 - c.z) * k };
      me.teleport({ ...p, y: groundY(dimension, p, 2, 6) ?? c.y });
    }
    await wait(10);
    for (const mob of mobs()) kinds.set(mob.typeId.slice(10), (kinds.get(mob.typeId.slice(10)) ?? 0) + 1), mob.kill();
    body.heal();
  }
  dimension.runCommand("gamerule domobspawning false");
  console.warn(`[KAW] Arena: ${cages.length} Käfige, erlegt ${[...kinds].map(([n, k]) => `${n}×${k}`).join(" ")}`);
  if (!ok(phase() !== "dormant", `Arena: das Siegel erwacht nicht (${phase()})`)) return;
  me.teleport({ x: c.x + 6, y: groundY(dimension, { ...c, x: c.x + 6, y: c.y + 1 }, 2, 6) ?? c.y, z: c.z });
  const find = () => allBosses().find(b => b.name === "ventor");
  for (let i = 0; i < 40 && !find()?.fighting; i++) await wait(5);
  const boss = find();
  if (!ok(boss?.fighting, `Arena: Ventor kämpft nicht (${boss?.state})`)) return;
  const used = new Set();
  let out = 0;
  for (let i = 0; i < 200 && boss.valid; i++) {
    await wait(2);
    if (boss.attack) used.add(boss.attack.name);
    out = Math.max(out, Math.hypot(boss.pos.x - c.x, boss.pos.z - c.z));
    if (i % 10 === 9) body.heal();
  }
  console.warn(`[KAW] Arena: Ventor ${[...used].join(" ")}, höchstens ${out.toFixed(1)} vom Siegel, ${boss.data.hits ?? 0} Treffer`);
  ok(used.size >= 3 && out < 26, `Arena: Ventor kämpft nicht recht (${used.size} Künste, ${out.toFixed(1)} weit)`);
  boss.entity.applyDamage(1e5, { cause: "entityAttack", damagingEntity: me });
  for (let i = 0; i < 40 && boss.valid; i++) await wait(5);
  ok(!boss.valid, "Arena: Ventor fällt nicht");
  await wait(20);
  equal(phase(), "conquered", "Arena: nach dem Sieg");
  trip.home();
}, { seconds: 320 });
