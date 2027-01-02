// Was die Wesen der Dungeons von selbst tun: Der Schreitpilz wächst auf Myzel nach (Java: ShroomWalker.aiStep), und wem Gift nichts anhaben kann, den kostet es
// kein Leben (canBeAffected).
import { world } from "@minecraft/server";
import { probe } from "./lib/probe.js";

const OWN = "kingdomsatwar:", IMMUNE = ["spiderling", "web_weaver", "spore_puffer", "shroom_walker", "clockwork_soldier", "gear_roller"];
probe("Dungeonwesen: Nachwachsen und Gift", async ({ ok, player, dimension, at, wait }) => {
  await player({ mode: "Creative" });                                     // (sie denken nur, wenn jemand in der Nähe ist – und ihn hier soll keins angreifen)
  const x0 = Math.floor(at.x) - 11, y = Math.floor(at.y), z0 = Math.floor(at.z) - 11;
  /** Ein Wesen in seinem eigenen Käfig, auf diesem Boden. */
  const caged = (n, type, ground = "stone") => {
    const x = x0 + (n % 4) * 7, z = z0 + Math.floor(n / 4) * 7;
    dimension.runCommand(`fill ${x - 2} ${y - 1} ${z - 2} ${x + 2} ${y + 3} ${z + 2} glass hollow`);           // (niedrig: Ein Spinnling klettert an der Wand hoch und fiele sonst zu tief)
    dimension.runCommand(`fill ${x - 2} ${y - 1} ${z - 2} ${x + 2} ${y - 1} ${z + 2} ${ground}`);
    return dimension.spawnEntity(OWN + type, { x: x + 0.5, y, z: z + 0.5 }, { initialPersistence: true });
  };
  const life = mob => mob.getComponent("minecraft:health"), now = mob => (mob.isValid ? life(mob).currentValue : 0);
  const walkers = [["mycelium", caged(0, "shroom_walker", "mycelium")], ["stone", caged(1, "shroom_walker")]], foes = IMMUNE.map((type, i) => [type, caged(2 + i, type)]), other = caged(2 + IMMUNE.length, "scarab");
  await wait(20);
  for (const [, mob] of walkers) life(mob).setCurrentValue(10);
  await wait(200);
  const [grown, still] = walkers.map(([, mob]) => now(mob) - 10);
  ok(grown >= 4 && grown <= 6, `Schreitpilz auf Myzel: +${grown} in zehn Sekunden statt +5`);
  ok(still === 0, `Schreitpilz auf Stein: +${still}`);
  // Gift II nähme in fünf Sekunden acht Leben. Gezählt wird, was dabei als Schaden ankommt, je Ursache (am Leben selbst ist es nicht abzulesen: Es heilt auch)
  const pains = new Map(), watcher = world.afterEvents.entityHurt.subscribe(({ hurtEntity, damage, damageSource: { cause } }) => {
    const own = pains.get(hurtEntity.id);
    if (own) own[cause] = (own[cause] ?? 0) + damage;
  });
  for (const [, mob] of [...foes, ["", other]]) pains.set(mob.id, {});
  const before = new Map([...foes, ["scarab", other]].map(([type, mob]) => [type, now(mob)]));
  for (const [, mob] of [...foes, ["", other]]) mob.addEffect("poison", 100, { amplifier: 1 });
  for (const [, mob] of foes.filter(([type]) => /spore|shroom/.test(type))) mob.addEffect("nausea", 100);
  await wait(20);
  const left = foes.filter(([, mob]) => !mob.isValid || mob.getEffect("poison") || mob.getEffect("nausea")).map(([type]) => type);
  await wait(90);
  const lost = Object.fromEntries([...foes, ["scarab", other]].map(([type, mob]) => [type, before.get(type) - now(mob)]));
  ok(!left.length, `Gift bleibt an: ${left}`);
  world.afterEvents.entityHurt.unsubscribe(watcher);
  // (unter welcher Ursache das Spiel Gift führt, verrät der Skarabäus: Ihm tut nichts anderes weh)
  const hurts = Object.fromEntries([...foes, ["scarab", other]].map(([type, { id }]) => [type, pains.get(id)])), [poison] = Object.entries(hurts.scarab).sort((a, b) => b[1] - a[1])[0] ?? [];
  ok(poison && hurts.scarab[poison] >= 4, `Dem Skarabäus schadet es nicht: ${JSON.stringify(hurts.scarab)}`);
  ok(IMMUNE.every(type => !hurts[type][poison]), `Gift kostet Leben (${poison}): ${JSON.stringify(hurts)}`);
  console.warn(`[KAW] Dungeonwesen: Schreitpilz +${grown} auf Myzel, +${still} auf Stein; Gift II (${poison}) kostet ${JSON.stringify(hurts)}, am Leben fehlt ${JSON.stringify(lost)}`);
  for (const [, mob] of [...walkers, ...foes, ["", other]]) if (mob.isValid) mob.remove();
}, { seconds: 60 });
