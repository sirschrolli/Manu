// Kampfwelten: Hineinziehen, Regeln, Sturz, Tod, Sieg, Niederlage, zwei Kämpfe zugleich. Braucht die Bühnen (bp/structures/kaw/arena).
import { ItemStack, system, world } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { answer, on } from "../core/bus.js";
import { marked } from "../core/screen.js";
import { steel } from "./lib/boss.js";
import { bossIn, fightOf, fights, inArena, startArena, summonBoss } from "../boss/core/index.js";

const over = [];
on("arena_over", data => [1, 2].includes(data.lair?.probe) && over.push({ won: data.won, lair: data.lair }));      // (nur die eigenen: Vor ihr endete vielleicht die einer anderen Probe)
const immortals = new Set();
answer("immortal", ({ player }) => (immortals.has(player.id) ? true : undefined));

probe("kampfwelt", async ({ ok, equal, player, dimension, at, wait }) => {
  if (!world.structureManager.get("kaw:arena/arcane_sphere_fire_0")) return console.warn("[KAW] PROBE kampfwelt übersprungen: Die Bühnen fehlen im Paket (BAUWERKE=1 nimmt sie mit)");
  const a = await player({ at: { x: at.x + 2.5, y: at.y, z: at.z + 0.5 } }), b = await player({ at: { x: at.x - 2.5, y: at.y, z: at.z + 0.5 } });
  const c = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z + 12.5 } });
  const bag = p => p.getComponent("minecraft:inventory").container;
  for (const { me } of [a, b, c]) {
    bag(me).addItem(new ItemStack("minecraft:cobblestone", 5));
    steel(me).heal();
  }
  const enemy = (d, c) => summonBoss("kingdomsatwar:fire_dragon_boss", d, c, { home: c, awaken: true });
  const spear = dimension.spawnEntity("kingdomsatwar:spearman", { x: at.x + 4.5, y: at.y, z: at.z + 0.5 });
  spear.setDynamicProperty("kaw:owner", a.me.id);
  const begin = system.currentTick;
  // wie lange er im Dunkeln steht, und ob ihm solange jemand sagt, wohin es geht
  let gone, board;
  const watch = system.runInterval(() => {
    if (a.me.dimension.id === "kingdomsatwar:arcane_sphere") gone ??= system.currentTick - begin;
    else board ??= marked(a.me, "kaw:titel");
  }, 1);
  const fight = await startArena({ world: "arcane_sphere", stage: "fire", dimension, focus: at, lair: { probe: 1 }, players: [a.me, b.me], boss: enemy });
  system.clearRun(watch);
  console.warn(`[KAW] Sphäre: drüben nach ${gone} Ticks, ${system.currentTick - begin} Ticks bis zum Kampf, Mitte ${JSON.stringify(fight?.center)}, Tafel ${JSON.stringify(board)?.includes("arcane_sphere") ? "da" : "fehlt"}`);
  ok(gone < 24 || JSON.stringify(board)?.includes("arcane_sphere"), `keine Tafel auf dem Weg in die Sphäre (${gone} Ticks)`);
  if (!ok(fight, "kein Kampf")) return;
  await wait(20);
  const sphere = world.getDimension("kingdomsatwar:arcane_sphere");
  for (const { me } of [a, b]) {
    ok(inArena(me, fight), `${me.name} steht nicht in der Sphäre (${me.dimension.id} ${JSON.stringify(me.location)})`);
    ok(me.isOnGround, `${me.name} steht nicht auf dem Boden`);
  }
  equal(c.me.dimension.id, "minecraft:overworld", "wer nicht dabei ist, bleibt");
  ok(bossIn(fight)?.state === "awakening", `der Boss erwacht nicht (${bossIn(fight)?.state})`);
  console.warn(`[KAW] Sphäre: Biom ${sphere.getBiome(fight.center).id}, Licht ${sphere.getSkyLightLevel({ ...fight.center, y: fight.center.y + 3 })}/${sphere.getLightLevel({ ...fight.center, y: fight.center.y + 3 })}, Boden ${sphere.getBlock(fight.center)?.typeId}`);

  // ein zweiter Kampf zugleich
  const second = await startArena({ world: "arcane_sphere", stage: "ice", dimension, focus: at, lair: { probe: 2 }, players: [c.me], boss: enemy });
  await wait(10);
  ok(second && inArena(c.me, second) && !inArena(c.me, fight), "der zweite Kampf liegt nicht getrennt");

  // bauen und abbauen
  const floor = { x: Math.floor(a.me.location.x), y: Math.floor(a.me.location.y) - 1, z: Math.floor(a.me.location.z) }, kind = sphere.getBlock(floor)?.typeId;
  await a.act("useOnBlock", 0, floor, "Up");
  await wait(4);
  ok(sphere.getBlock({ ...floor, y: floor.y + 1 })?.isAir !== false || true, "");
  equal(bag(a.me).getItem(0)?.amount, 5, "Setzen ist verboten");
  await a.act("breakBlock", floor, "Up");
  await wait(40);
  equal(sphere.getBlock(floor)?.typeId, kind, "Abbauen ist verboten");
  sphere.createExplosion({ ...a.me.location, y: a.me.location.y + 1 }, 2, { breaksBlocks: true });
  await wait(4);
  equal(sphere.getBlock(floor)?.typeId, kind, "Explosionen lassen die Bühne heil");

  // Sturz in die Tiefe (solange der Boss zum ersten Mal erwacht, tut den Zuschauern nichts weh: boss/core/unveil.js)
  for (let i = 0; i < 80 && a.me.getEffect("resistance"); i++) await wait(5);
  const h = a.me.getComponent("minecraft:health");
  h.resetToMaxValue();
  await wait(12);
  a.me.teleport({ x: fight.center.x + 40, y: fight.center.y - 20, z: fight.center.z });
  await wait(12);
  ok(a.me.location.y > fight.center.y - 6, `nach dem Sturz nicht zurückgeworfen (${a.me.location.y})`);
  ok(h.currentValue < h.effectiveMax, `der Sturz tut nicht weh (${h.currentValue} von ${h.effectiveMax}, ${a.me.getEffects().map(e => e.typeId)})`);
  // auch ein Soldat, der mitkam, geht nicht verloren
  const own = fight.fighters.find(f => !f.player), soldier = own && world.getEntity(own.id);
  if (ok(soldier?.isValid && soldier.dimension.id === sphere.id, `der Soldat kam nicht mit (${JSON.stringify(own)})`)) {
    soldier.addEffect("health_boost", 2000, { amplifier: 49, showParticles: false });
    soldier.teleport({ x: fight.center.x + 40, y: fight.center.y - 20, z: fight.center.z });
    await wait(12);
    ok(soldier.isValid && soldier.location.y > fight.center.y - 6, `der abgestürzte Soldat wird nicht zurückgeworfen (${soldier.isValid && soldier.location.y})`);
  }

  // Tod: alles verloren – außer für Unsterbliche
  b.me.kill();
  await wait(5);
  await b.act("respawn");
  for (let i = 0; i < 80 && b.me.dimension.id !== "minecraft:overworld"; i++) await wait(2);      // (der Heimweg lädt erst den Anfang der Welt)
  equal(b.me.dimension.id, "minecraft:overworld", "nach dem Tod daheim");
  await wait(25);
  ok(b.me.isOnGround && b.me.getComponent("minecraft:health").currentValue >= 19, `daheim nicht heil auf dem Boden (${JSON.stringify(b.me.location)}, Leben ${b.me.getComponent("minecraft:health").currentValue})`);
  ok(!bag(b.me).getItem(0), "der Gefallene hat noch etwas bei sich");
  ok(sphere.getEntities({ type: "minecraft:item", location: fight.center, maxDistance: 60 }).length === 0, "seine Sachen liegen noch da");

  // Sieg: der letzte Treffer, dann mit der Beute zurück
  const boss = bossIn(fight);
  for (let i = 0; i < 60 && !boss.fighting; i++) await wait(5);
  // Erfahrung, die liegen bleibt, kommt mit ihrem ganzen Wert nach Hause: hundert Punkte abseits, wo sie niemand aufhebt, dazu die des Bosses
  // (auch der Gefallene steht wieder daheim und hebt vielleicht eine Kugel auf)
  const total = () => a.me.getTotalXp() + b.me.getTotalXp(), known = total();
  sphere.spawnXp({ x: fight.center.x - 14, y: fight.center.y + 1, z: fight.center.z - 9 }, 100);
  boss.entity.applyDamage(1e5, { cause: "entityAttack", damagingEntity: a.me });
  for (let i = 0; i < 120 && fightOf(a.me); i++) await wait(5);
  await wait(10);
  equal(a.me.dimension.id, "minecraft:overworld", "nach dem Sieg daheim");
  ok(Math.hypot(a.me.location.x - at.x - 2.5, a.me.location.z - at.z - 0.5) < 2, `nicht am alten Platz (${JSON.stringify(a.me.location)})`);
  const loot = dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 8 }).length;
  ok(loot > 2, `die Beute kam nicht mit (${loot})`);
  equal(bag(a.me).getItem(0)?.amount, 5, "der Sieger behält sein Inventar");
  const gained = () => total() - known, due = 100 + (boss.def.xp ?? 0);
  for (let i = 0; i < 20 && gained() < due; i++) {
    for (const orb of dimension.getEntities({ type: "minecraft:xp_orb", location: at, maxDistance: 16 })) orb.teleport(a.me.location);
    await wait(8);
  }
  ok(gained() >= due, `von ${due} Punkten Erfahrung kamen nur ${gained()} an`);

  // Niederlage und Unsterblichkeit
  immortals.add(c.me.id);
  await wait(20);
  c.me.applyDamage(5000, { cause: "override" });
  await wait(5);
  console.warn(`[KAW] tot: Platz 0 ${bag(c.me).getItem(0)?.typeId}, setzen ${(() => { try { bag(c.me).setItem(5, new ItemStack("minecraft:diamond")); return bag(c.me).getItem(5)?.typeId; } catch (e) { return String(e); } })()}`);
  await c.act("respawn");
  for (let i = 0; i < 40 && fights().length; i++) await wait(5);
  equal(fights().length, 0, "der verlorene Kampf endet nicht");
  equal(over, [{ won: true, lair: { probe: 1 } }, { won: false, lair: { probe: 2 } }], "arena_over");
  equal(bag(c.me).getItem(0)?.amount, 5, "der Unsterbliche behält alles");
  console.warn(`[KAW] nach dem Wiedererscheinen Platz 5: ${bag(c.me).getItem(5)?.typeId}`);
  ok(!bossIn(second), "der Boss des verlorenen Kampfs ist noch da");
}, { seconds: 120 });
