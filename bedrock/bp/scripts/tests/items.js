// Probe: Kleider am Leib und Geschosse, mit einem simulierten Spieler, der wirklich wirft und schießt.
import { BlockVolume, ItemStack, world } from "@minecraft/server";
import { on } from "../core/bus.js";
import { onDamage } from "../core/damage.js";
import { level } from "../core/effects.js";
import { equip } from "../hero/worn.js";
import { shade, wear, wearing, wingsShown } from "../items/outfit.js";
import { throwTrident } from "../items/shots.js";
import { pack, unpack } from "../items/stack.js";
import { probe } from "./lib/probe.js";

const MOD = "kingdomsatwar:";

probe("outfit", async ({ ok, equal, player, wait }) => {
  const { me, act } = await player();
  const shown = value => me.runCommand(`testfor @s[hasitem={item=${MOD}outfit,location=slot.armor.body${value === undefined ? "" : `,data=${value}`}}]`).successCount;
  const cloak = new ItemStack(`${MOD}cloak`), blue = new ItemStack(`${MOD}hood`);
  blue.getComponent("minecraft:dyeable").color = { red: 0.24, green: 0.27, blue: 0.66 };
  equal([shade(cloak), shade(blue)], [1, 13], "Farbe vom Gegenstand");
  wear(me, "cloak", cloak);
  wear(me, "hood", blue);
  await wait(2);
  equal(shown(13 + 18 * 18), 1, "Umhang und blaue Kapuze sind zu sehen");
  wear(me, "pack", new ItemStack(`${MOD}large_backpack`));
  me.applyDamage(3, { cause: "entityAttack" });
  await wait(4);
  equal(shown(13 + 18 * 18 * (1 + 23 * 2)), 1, "ein Treffer ändert nichts daran");
  wingsShown(me, 5);
  await wait(2);
  equal(shown(13 + 18 * 18 * (22 + 23 * 2)), 1, "Schwingen im Gleitflug");
  wingsShown(me, 0);
  for (const part of ["cloak", "hood", "pack"]) wear(me, part);
  // Was der Held trägt (hero/worn.js), fällt mit dem Tod wie eine Rüstung: Danach ist auch nichts mehr zu sehen
  const bag = me.getComponent("minecraft:inventory").container;
  bag.setItem(3, cloak);
  bag.setItem(4, blue);
  equip(me, 3);
  equip(me, 4);
  await wait(2);
  equal(shown(13 + 18 * 18), 1, "angezogen wie ein Held");
  me.kill();
  await wait(20);
  await act("respawn");
  await wait(30);
  equal([shown(), wearing(me)], [0, { hood: 0, tabard: 0, cloak: 0, pack: 0 }], "nach dem Tod ausgezogen");
});

probe("shots", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const bag = me.getComponent("minecraft:inventory").container;
  me.addEffect("resistance", 6000, { amplifier: 9, showParticles: false });          // die Wüstenzombies wehren sich, und ein Toter wirft nichts mehr
  const hurts = [];
  const seen = world.afterEvents.entityHurt.subscribe(e => { if (e.hurtEntity.typeId !== "minecraft:player") hurts.push(+e.damage.toFixed(2)); });
  // Bei eigenen Geschossen nennt das Spiel das Geschoss als Angreifer; in core/damage.js muss es der Werfer sein
  let last;
  onDamage("Probe", 1, hit => void (last = [hit.attacker?.id, hit.projectile?.typeId]));
  const kills = [];
  on("enemy_killed", ({ player: killer, id }) => void kills.push([killer.name, id]));
  me.selectedSlotIndex = 0;
  const target = { x: at.x + 0.5, y: at.y, z: at.z + 6.5 };
  const fix = victim => victim.addEffect("slowness", 400, { amplifier: 200, showParticles: false });
  /** Stellt ein Ziel hin, wirft oder schießt darauf und gibt es zurück. */
  const shoot = async (item, hold = 0, { ammo, mob = "minecraft:iron_golem", stack, aim = 1.4, grown } = {}) => {
    hurts.length = 0;
    const victim = mob && dimension.spawnEntity(mob, target);
    // Wer ausholt oder spannt, braucht eine gute Sekunde: So lange bleibt sein Ziel stehen (gemessen: Sonst ist einer von vierzig Golems aus der Wurfbahn gelaufen)
    if (victim && hold) fix(victim);
    if (grown) victim.triggerEvent("minecraft:ageable_grow_up");                       // (ein Küken gäbe keine Erfahrung)
    bag.clearAll();
    bag.setItem(0, stack ?? new ItemStack(item, 1));
    if (ammo) bag.setItem(1, new ItemStack(ammo, 5));
    me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
    await act("lookAt", { x: target.x, y: at.y + (mob ? aim : 0.2), z: mob ? target.z : at.z + 4 });
    await wait(6);
    await act("use", 0);
    if (hold) {
      await wait(hold);
      await act("stopUse");
    }
    await wait(14);
    return victim;
  };
  const clean = victim => {
    if (victim?.isValid) victim.remove();
    for (const e of dimension.getEntities({ location: at, maxDistance: 40, excludeTypes: ["minecraft:player"] })) if (e.typeId !== "minecraft:player") e.remove();
  };

  /** Der Server hinkt manchmal nach, dann ist der Bogen noch nicht ganz gespannt oder das Ziel gelaufen: bis zu drei Versuche. */
  const tries = async (check, ...how) => {
    for (let i = 0; i < 3; i++) {
      const victim = await shoot(...how);
      if (check(victim) || i === 2) return victim;
      clean(victim);
    }
  };

  let v = await shoot(`${MOD}throwing_knife`);
  equal(hurts, [4], "Wurfmesser: vier Punkte");
  equal(last, [me.id, `${MOD}thrown_knife`], "der Werfer gilt als Angreifer");
  clean(v);

  const named = new ItemStack(`${MOD}throwing_knife`);
  named.nameTag = "Mein Messer";
  await shoot(named.typeId, 0, { mob: null, stack: named });
  const stuck = dimension.getEntities({ type: `${MOD}thrown_knife` })[0];
  ok(stuck?.getProperty(`${MOD}stuck`), "daneben: es steckt im Boden");
  if (stuck) me.teleport(stuck.location);
  await wait(24);
  ok(!stuck?.isValid && [0, 1, 2].some(i => bag.getItem(i)?.nameTag === "Mein Messer"), "aufgehoben, mit seinem Namen");
  clean();

  v = await shoot(`${MOD}throwing_axe`);
  equal(hurts, [7], "Wurfbeil: sieben");
  clean(v);
  v = await shoot(`${MOD}javelin`, 25);
  equal(hurts, [9], "Wurfspeer ausgeholt: neun");
  clean(v);

  v = await shoot(`${MOD}bola`, 0, { mob: "minecraft:husk" });
  const bola = dimension.getEntities({ type: `${MOD}thrown_bola` })[0];
  ok(v.getEffect("slowness")?.amplifier === 4 && bola?.getProperty(`${MOD}wrapped`) > 0.7, "Bola: gefesselt, sie hängt um die Beine");
  clean(v);

  v = await shoot(`${MOD}gladiator_net`, 0, { mob: "minecraft:husk" });
  const nets = () => dimension.getBlocks(new BlockVolume({ x: at.x - 3, y: at.y, z: at.z + 1 }, { x: at.x + 3, y: at.y + 3, z: at.z + 9 }), { includeTypes: [`${MOD}gladiator_net`] }).getCapacity();
  ok(nets() > 0 && v.getEffect("slowness")?.amplifier === 5, "Wurfnetz: legt sich um die Füße und hält fest");
  await wait(85);
  equal(nets(), 0, "und löst sich wieder");
  clean(v);

  // Mit Minecrafts Bogen fliegt wie in Java der Pfeil, der weiter vorn liegt; der gewöhnliche kommt zurück
  bag.clearAll();
  const count = id => [...Array(bag.size).keys()].reduce((sum, i) => sum + (bag.getItem(i)?.typeId === id ? bag.getItem(i).amount : 0), 0);
  const plainBow = async (one, two) => {
    hurts.length = 0;
    const victim = dimension.spawnEntity("minecraft:iron_golem", target);
    fix(victim);
    bag.clearAll();
    bag.setItem(0, new ItemStack("minecraft:bow"));
    bag.setItem(1, new ItemStack(one, 5));
    bag.setItem(2, new ItemStack(two, 5));
    me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
    await act("lookAt", { x: target.x, y: at.y + 1.4, z: target.z });
    await wait(6);
    await act("use", 0);
    await wait(30);
    await act("stopUse");
    await wait(14);
    clean(victim);
    return [count(`${MOD}steel_arrow`), count("minecraft:arrow"), hurts[0] ?? 0];
  };
  let steel;
  for (let i = 0; i < 3 && !(steel?.[2] > 8); i++) steel = await plainBow(`${MOD}steel_arrow`, "minecraft:arrow");          // manchmal ist der Golem weitergelaufen
  const plain = await plainBow("minecraft:arrow", `${MOD}steel_arrow`);
  console.warn(`[KAW] MESSUNG Bogen: Stahl vorn ${steel}, gewöhnlicher vorn ${plain}`);
  equal([steel.slice(0, 2), plain.slice(0, 2)], [[4, 5], [5, 4]], "Bogen von Minecraft: verbraucht den Pfeil, der vorn liegt");
  ok(steel[2] > 8, `Bogen von Minecraft mit Stahlpfeil: ${steel[2]}`);

  // mit dem Reifbogen: Der Sternenbogen macht wie in Java aus jedem Pfeil einen aus Sternenlicht
  v = await tries(() => hurts[0] >= 9, `${MOD}rime_bow`, 30, { ammo: `${MOD}steel_arrow` });
  ok(hurts[0] >= 9, `Stahlpfeil, voll gespannt: mindestens neun (${hurts})`);
  clean(v);
  v = await tries(() => hurts[0] >= 6, `${MOD}rime_bow`, 30, { ammo: `${MOD}barbed_arrow` });
  ok(hurts[0] >= 6 && level(v, "bleeding"), `Widerhaken: sechs und Blutung (${hurts})`);
  clean(v);
  v = await tries(() => hurts[0] >= 10, `${MOD}rime_bow`, 30, { ammo: `${MOD}silver_arrow`, mob: "minecraft:husk" });
  ok(hurts[0] >= 10 && level(v, "glowing"), `Silber trifft Untote doppelt, und sie leuchten auf (${hurts})`);
  clean(v);
  v = await tries(husk => husk.getComponent("minecraft:onfire"), `${MOD}rime_bow`, 30, { ammo: `${MOD}fire_arrow`, mob: "minecraft:husk" });
  ok(v.getComponent("minecraft:onfire"), "Brandpfeil: das Ziel brennt");
  clean(v);

  kills.length = 0;
  v = await tries(() => kills.length, `${MOD}javelin`, 25, { mob: "minecraft:chicken", aim: 0.5, grown: true });
  equal(kills, [[me.name, "minecraft:chicken"]], "wer wirft, hat getötet");
  await wait(20);
  ok(me.getTotalXp() > 0 || dimension.getEntities({ type: "minecraft:xp_orb" }).length, "und bekommt die Erfahrung");
  clean(v);

  hurts.length = 0;
  v = dimension.spawnEntity("minecraft:iron_golem", target);
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  await act("lookAt", { x: target.x, y: at.y + 1.4, z: target.z });
  await wait(5);
  let back;
  on("trident_back", event => void (back = event));
  throwTrident(me);
  await wait(40);
  ok(hurts[0] === 9 && back?.owner?.id === me.id && !back.lost, `Sturmdreizack: trifft (${hurts}) und kehrt heim`);
  clean(v);
  world.afterEvents.entityHurt.unsubscribe(seen);
}, { seconds: 80 });

probe("stack", async ({ equal }) => {
  const sword = new ItemStack(`${MOD}steel_sword`);
  sword.nameTag = "Erbstück";
  sword.setLore(["§7alt"]);
  sword.getComponent("minecraft:durability").damage = 33;
  sword.setDynamicProperty("kaw:probe", 7);
  const again = unpack(JSON.parse(JSON.stringify(pack(sword))));
  equal([again.typeId, again.nameTag, again.getLore(), again.getComponent("minecraft:durability").damage, again.getDynamicProperty("kaw:probe")], [sword.typeId, "Erbstück", ["§7alt"], 33, 7],
    "ein Gegenstand als Text und zurück");
});

probe("potions", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const bag = me.getComponent("minecraft:inventory").container;
  me.selectedSlotIndex = 0;
  bag.setItem(0, new ItemStack(`${MOD}potion_deep_breath`));
  await wait(3);
  await act("use", 0);
  await wait(45);
  await act("stopUse");
  equal([level(me, "deep_breath"), bag.getItem(0)?.typeId], [1, "minecraft:glass_bottle"], "getrunken: wirkt, die Flasche bleibt");

  const cow = dimension.spawnEntity("minecraft:cow", { x: at.x + 0.5, y: at.y, z: at.z + 4.5 });
  cow.addEffect("slowness", 600, { amplifier: 10 });
  const aim = async () => {
    me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
    await act("lookAt", { x: at.x + 0.5, y: at.y, z: at.z + 4.5 });
    await wait(4);
  };
  bag.setItem(0, new ItemStack(`${MOD}splash_potion_strong_stone_skin`));
  await aim();
  await act("use", 0);
  await wait(25);
  ok(level(cow, "stone_skin") === 2 && !bag.getItem(0), "geworfen: wirkt mit Stufe zwei, die Flasche ist fort");
  bag.setItem(0, new ItemStack(`${MOD}lingering_potion_star_stride`));
  await aim();
  await act("use", 0);
  await wait(50);
  ok(level(cow, "star_stride") === 1, "Verweiltrank: die Wolke wirkt");
  cow.remove();
});
