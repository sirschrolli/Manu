// Die Horte der Weltenbosse: erwachen, wenn jemand nah kommt, kämpfen in ihrer Kampfwelt, die Beute kommt heim, der Hort bleibt still – bis zur Gabe.
import { ItemStack, world } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { stage, steel } from "./lib/boss.js";
import { allBosses, arenaWorld, bossIn, endArena, fightAt } from "../boss/core/index.js";
import { ask } from "../core/bus.js";
import { phaseOf, rouseLair, touch } from "../boss/welten/lairs.js";

const OWN = "kingdomsatwar:";
/** Ein Hort auf freiem Feld; `step`: so nah tritt der Spieler heran, `raise`: Abstand des Blocks über dem Boden, `story`: Die Geschichte hält sonst davon ab. */
async function check(t, name, boss, { x, step = 5, dy = 0, gift, story = false, face, posted = false, home }) {
  const { ok, wait, dimension } = t, place = await stage(dimension, { x, size: 34 }), at = { x, y: 120 + dy, z: 0 };
  const { me } = await t.player({ at: { x: x + 32.5, y: 120, z: 0.5 } }), body = steel(me);
  body.heal();
  dimension.runCommand(`setblock ${at.x} ${at.y} ${at.z} ${OWN}${name}${face ? ` ["minecraft:cardinal_direction"="${face}"]` : ""}`);
  const core = dimension.getBlock(at), id = `${dimension.id}|${at.x},${at.y},${at.z}`;
  await wait(30);
  if (posted) ok(allBosses().some(b => b.lair === id && b.state === "sleep"), `${name}: niemand wartet dort`);
  else ok(!allBosses().some(b => b.lair === id), `${name}: erwacht zu früh`);
  me.teleport({ x: x + step + 0.5, y: 120, z: 0.5 });
  if (story) rouseLair(core, me);
  let fight, foe;
  for (let i = 0; i < 80 && !foe; i++) {
    await wait(5);
    fight = fightAt(id);
    foe = fight ? bossIn(fight) : undefined;
  }
  if (!ok(foe, `${name}: kein Kampf (${!!fight}, Zustand ${phaseOf(core)}, ${me.dimension.id})`)) return void (fight && (await endArena(fight, false)), place.clean());
  await wait(20);
  ok(arenaWorld(me.dimension) && foe.dimension.id === me.dimension.id && foe.id === OWN + boss, `${name}: Boss und Spieler sind nicht in derselben Kampfwelt (${me.dimension.id})`);
  ok(phaseOf(core) === 1, `${name}: der Hort zeigt nicht, dass er wach ist`);
  for (let i = 0; i < 60 && !foe.fighting; i++) await wait(5);
  const h = foe.home, y0 = me.location.y;
  ok(foe.fighting && Math.hypot(me.location.x - h.x, me.location.z - h.z) < 40 && Math.abs(y0 - h.y) < 9, `${name}: falsch aufgestellt (${foe.state}, Heim ${JSON.stringify(h)}, Spieler ${JSON.stringify(me.location)})`);
  home?.(foe, fight);
  // Sieg: heim mit der Beute, der Hort ist besiegt
  foe.data.keep = { ...(foe.data.keep ?? {}), v2: 1, crashed: 1, finale: 1 };
  body.heal();
  foe.health.setCurrentValue(1);
  foe.entity.applyDamage(1e4, { cause: "entityAttack", damagingEntity: me });
  for (let i = 0; i < 110 && fightAt(id); i++) {
    if (i % 5 === 0) body.heal();
    await wait(5);
  }
  await wait(10);
  ok(!fightAt(id) && me.dimension.id === dimension.id, `${name}: kehrt nicht heim (${me.dimension.id})`);
  ok(phaseOf(dimension.getBlock(at)) === 2, `${name}: der Hort ist nicht besiegt (${phaseOf(dimension.getBlock(at))})`);
  const loot = dimension.getEntities({ type: "minecraft:item", location: { x, y: 121, z: 0 }, maxDistance: 45 });
  const bag = me.getComponent("minecraft:inventory").container;             // was unter ihm lag, hat er schon aufgehoben
  ok(loot.length > 0 || bag.emptySlotsCount < bag.size, `${name}: die Beute kommt nicht heim`);
  bag.clearAll();
  await wait(30);
  ok(!fightAt(id) && !allBosses().some(b => b.lair === id), `${name}: erwacht gleich wieder`);
  // die Gabe ruft ihn zurück
  if (gift) {
    me.getComponent("minecraft:equippable").setEquipment("Mainhand", new ItemStack("minecraft:stick", 1));
    touch(core, me);
    await wait(5);
    ok(phaseOf(core) === 2, `${name}: ein Stock weckt ihn`);
    me.getComponent("minecraft:equippable").setEquipment("Mainhand", new ItemStack(gift, 2));
    touch(core, me);
    for (let i = 0; i < 80 && !(fight = fightAt(id)); i++) await wait(5);
    ok(fight && me.getComponent("minecraft:equippable").getEquipment("Mainhand")?.amount === 1, `${name}: die Gabe ruft ihn nicht zurück`);
    for (let i = 0; i < 60 && fight && !bossIn(fight); i++) await wait(5);
    if (fight) await endArena(fight, false);
    await wait(20);
    ok(phaseOf(core) === 0, `${name}: nach der Niederlage ruht der Hort nicht (${phaseOf(core)})`);
  }
  for (const b of allBosses()) if (b.lair === id) b.leave();
  dimension.getBlock(at).setType("minecraft:air");
  await wait(10);
  for (const e of dimension.getEntities({ location: { x, y: 121, z: 0 }, maxDistance: 60 })) if (e.typeId !== "minecraft:player" && e.isValid) e.remove();
  place.clean();
}

probe("horte_a", t => check(t, "stage_hat", "miss_mystik", { x: 1500, step: 6, gift: OWN + "fae_dust" }), { seconds: 90 });
probe("horte_b", t => check(t, "glut_anvil", "glutschmied", { x: 1650, step: 4, gift: "minecraft:netherite_ingot", face: "south", posted: true }), { seconds: 90 });
probe("horte_c", t => check(t, "starstone", "asteria", { x: 1800, dy: 2, step: 5, gift: "minecraft:end_crystal" }), { seconds: 90 });
probe("horte_d", t => check(t, "error_core", "anni_troll", { x: 1950, dy: 1, step: 7, gift: "minecraft:redstone_block" }), { seconds: 90 });
probe("horte_e", t => check(t, "throne_seal", "shattered_king", { x: 2100, dy: -4, step: 6, story: true }), { seconds: 90 });
probe("horte_f", t => check(t, "hoard_seal", "world_eater", { x: 2250, dy: -4, step: 14, story: true }), { seconds: 120 });

// In der offenen Welt: der Krabbenhügel des Atolls und Noctuas Kokon
probe("horte_g", async t => {
  const { ok, wait, dimension } = t, x = 2400, place = await stage(dimension, { x, size: 34 });
  const { me } = await t.player({ at: { x: x + 30.5, y: 120, z: 0.5 } }), body = steel(me);
  body.heal();
  const set = (dx, y, dz, id) => dimension.getBlock({ x: x + dx, y, z: dz }).setType(id), at = { x, y: 117, z: 0 }, id = `${dimension.id}|${x},117,0`, king = () => allBosses().find(b => b.lair === id);
  for (const y of [116, 117, 118]) for (const [a, b] of [[0, 0], [1, 0], [0, 1]]) set(a, y, b, "minecraft:stone");
  set(0, 117, 0, OWN + "atoll_core");
  await wait(25);
  ok(!king(), "Karkinos erwacht zu früh");
  me.teleport({ x: x + 6.5, y: 120, z: 0.5 });
  for (let i = 0; i < 20 && !king(); i++) await wait(5);
  let boss = king();
  if (ok(boss, "Karkinos erwacht nicht")) {
    for (let i = 0; i < 40 && !boss.fighting; i++) await wait(5);
    // alle fort: Er vergräbt sich wieder, der Hügel wächst über ihm
    boss.setState("slumber");
    for (let i = 0; i < 40 && boss.valid; i++) await wait(5);
    await wait(10);
    ok(dimension.getBlock({ x, y: 123, z: 0 })?.typeId === "minecraft:gold_block" && phaseOf(dimension.getBlock(at)) === 0, `der Hügel wächst nicht (${dimension.getBlock({ x, y: 123, z: 0 })?.typeId}, ${phaseOf(dimension.getBlock(at))})`);
    await rouseLair(dimension.getBlock(at), me);
    await wait(5);
    boss = king();
    ok(boss && dimension.getBlock({ x, y: 121, z: 2 })?.isAir, "der Hügel bricht nicht auf");
    for (let i = 0; i < 40 && boss && !boss.fighting; i++) await wait(5);
    boss.health.setCurrentValue(1);
    boss.entity.applyDamage(1e4, { cause: "entityAttack", damagingEntity: me });
    for (let i = 0; i < 40 && king(); i++) await wait(5);
    ok(ask("defeated_here", { id: OWN + "reef_colossus", at, dimension }, false) === true, "das Gezeitenhorn hält ihn nicht für besiegt");
    ok(ask("recall_boss", { player: me, id: OWN + "reef_colossus", at, dimension }, false) === true, "er kommt nicht wieder");
    await wait(5);
    ok(king(), "zurückgerufen ist er nicht da");
    king()?.leave();
  }
  // Feenstaub weckt Noctua; nach dem Kampf hängt der Kokon wieder da
  for (const y of [116, 117, 118]) for (const [a, b] of [[0, 0], [1, 0], [0, 1]]) set(a, y, b, "minecraft:air");
  set(8, 124, 0, OWN + "moth_cocoon");
  await wait(15);
  const core = dimension.getBlock({ x: x + 8, y: 124, z: 0 }), moth = `${dimension.id}|${x + 8},124,0`;
  me.getComponent("minecraft:equippable").setEquipment("Mainhand", new ItemStack(OWN + "fae_dust", 1));
  touch(core, me);
  await wait(5);
  const noctua = allBosses().find(b => b.lair === moth);
  ok(noctua && dimension.getBlock({ x: x + 8, y: 124, z: 0 }).isAir, `Feenstaub weckt Noctua nicht (${!!noctua})`);
  if (noctua) {
    for (let i = 0; i < 40 && !noctua.fighting; i++) await wait(5);
    noctua.health.setCurrentValue(1);
    noctua.entity.applyDamage(1e4, { cause: "entityAttack", damagingEntity: me });
    for (let i = 0; i < 40 && noctua.valid; i++) await wait(5);
    await wait(5);
    ok(dimension.getBlock({ x: x + 8, y: 124, z: 0 }).typeId === OWN + "moth_cocoon", "kein neuer Kokon");
  }
  set(8, 124, 0, "minecraft:air");
  for (let y = 119; y < 126; y++) dimension.runCommand(`fill ${x - 6} ${y} -6 ${x + 6} ${y} 6 air`);
  for (const e of dimension.getEntities({ location: { x, y: 121, z: 0 }, maxDistance: 70 })) if (e.typeId !== "minecraft:player" && e.isValid) e.remove();
  place.clean();
}, { seconds: 120 });
