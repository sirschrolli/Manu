// Die Plätze der Hüter: Dort schläft einer, sobald jemand in der Nähe ist, erwacht, wenn man näher kommt, fällt – und kehrt für eine Gabe zurück.
import { BlockPermutation, EquipmentSlot, ItemStack } from "@minecraft/server";
import { allBosses, clearItem } from "../boss/core/index.js";
import { probe } from "./lib/probe.js";
import { stage, steel } from "./lib/boss.js";

const OWN = "kingdomsatwar:";
/** Block, sein Platz über dem Boden, Hüter, wo er schläft (vom Block aus), Gabe. */
const LIST = {
  keeper_stone: { up: 0, boss: "stone_keeper", home: [0, 0, -4], gift: `${OWN}moonstone` },
  witch_cauldron: { up: 0, boss: "sea_witch", home: [0, 3, 0], gift: `${OWN}pearl` },
  soul_bell: { up: 5, boss: "soul_shepherd", home: [0, -5, 1], gift: `${OWN}soul_crystal` },
  weaver_nest: { up: 0, boss: "star_weaver", home: [0, 7, 0], gift: `${OWN}sky_iron_ingot` },
  clock_heart: { up: -1, boss: "hour_warden", home: [0, 1, 0], gift: `${OWN}chronit` },
  raven_banner: { up: 0, boss: "robber_knight", home: [2, 0, 2], gift: "minecraft:banner", last: "fallen", first: "guarded", turned: true },
  flame_altar: { up: 0, boss: "ignara", home: [0, 0.6, 2], gift: `${OWN}fire_opal`, first: "praying", turned: true },
  void_throne: { up: 0, boss: "phasmor", home: [0, 0, 5], gift: `${OWN}phasit`, first: "guarded", turned: true },
  organ_desk: { up: 0, boss: "sordin", home: [0, 0, 1], gift: `${OWN}echo_crystal`, first: "guarded", last: "silenced", turned: true },
  serpent_altar: { up: 0, boss: "quetzara", home: [-0.6, 0.2, 2.4], gift: "minecraft:gold_block", last: "fallen", turned: true },       // (ihr Kopf)
};

async function shrine({ ok, equal, player, dimension, wait }, name, x, z) {
  const spec = LIST[name], place = await stage(dimension, { x, y: 230, z, size: 34 }), { at } = place, spot = { x, y: 230 + spec.up, z };
  const core = () => dimension.getBlock(spot), phase = () => core()?.permutation.getState("kaw:phase"), id = `${dimension.id}|${spot.x},${spot.y},${spot.z}`;
  const mine = () => allBosses().filter(b => b.lair === id);
  const { me, act } = await player({ at: { x: at.x + 28, y: 230, z: at.z } }), body = steel(me);
  body.heal();
  dimension.setBlockPermutation(spot, BlockPermutation.resolve(OWN + name, spec.turned ? { "minecraft:cardinal_direction": "south" } : {}));
  for (let i = 0; i < 40 && !mine().length; i++) await wait(5);
  const [boss] = mine();
  if (!ok(boss, `${name}: kein Hüter`)) return place.clean();
  equal(boss.id, OWN + spec.boss, `${name}: der falsche Hüter`);
  await wait(30);
  equal(boss.state, "sleep", `${name}: schläft nicht`);
  equal(phase(), spec.first ?? "sleeping", `${name}: Zustand im Schlaf`);
  const [a, b, c] = spec.home, off = Math.hypot(boss.pos.x - spot.x - 0.5 - a, boss.pos.y - spot.y - b, boss.pos.z - spot.z - 0.5 - c);
  ok(off < 0.8, `${name}: schläft am falschen Ort (${off.toFixed(1)}: ${JSON.stringify(boss.pos)})`);
  await wait(60);
  equal(mine().length, 1, `${name}: mehr als ein Hüter`);
  // näher: Er erwacht
  me.teleport({ x: at.x + a + 6, y: 230, z: at.z + c }, { facingLocation: boss.center });
  for (let i = 0; i < 30 && boss.state === "sleep"; i++) await wait(5);
  ok(boss.state === "awakening" || boss.fighting, `${name}: erwacht nicht (${boss.state})`);
  for (let i = 0; i < 30 && !boss.fighting; i++) await wait(5);
  await wait(25);
  equal(phase(), "awake", `${name}: Zustand im Kampf`);
  boss.phase = 2;
  boss.entity.applyDamage(1e5, { cause: "entityAttack", damagingEntity: me });
  for (let i = 0; i < 40 && boss.valid; i++) await wait(5);
  await wait(5);
  equal(phase(), spec.last ?? "defeated", `${name}: Zustand nach dem Sieg`);
  await wait(90);
  equal(mine().length, 0, `${name}: steht ohne Gabe wieder da`);
  // die Gabe ruft ihn zurück, und sie ist verbraucht (die Beute liegt sonst womöglich als dieselbe Gabe vor seinen Füßen)
  for (const item of dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 60 })) clearItem(item);
  const hand = me.getComponent("minecraft:equippable");
  body.heal();
  me.teleport({ x: at.x + 1.6, y: spec.up > 2 ? 230 : 230, z: at.z }, { facingLocation: { x: at.x, y: spot.y + 0.5, z: at.z } });
  if (name === "raven_banner") {
    // ein weißes tut es nicht
    me.runCommand("replaceitem entity @s slot.weapon.mainhand 0 banner 2 15");
    await wait(5);
    await act("interactBlock", spot, "East");
    await wait(5);
    equal(mine().length, 0, `${name}: ein weißes Banner ruft ihn`);
    me.runCommand("replaceitem entity @s slot.weapon.mainhand 0 banner 2 0");
  } else hand.setEquipment(EquipmentSlot.Mainhand, new ItemStack(spec.gift, 2));
  await wait(5);
  await act("interactBlock", spot, "East");
  await wait(10);
  ok(mine().length === 1 && mine()[0].state !== "sleep", `${name}: die Gabe ruft ihn nicht`);
  equal(hand.getEquipment(EquipmentSlot.Mainhand)?.amount, 1, `${name}: Gaben übrig`);
  equal(phase(), "awake", `${name}: Zustand nach der Gabe`);
  mine()[0]?.leave();
  dimension.setBlockType(spot, "minecraft:air");
  await wait(3);
  place.clean();
}
const three = names => t => Promise.all(names.map(async (name, i) => {
  await t.wait(i * 12);
  return shrine(t, name, 400 + i * 140, -400);
}));
probe("bosse3_schreine_a", three(["keeper_stone", "witch_cauldron", "soul_bell"]), { seconds: 90 });
probe("bosse3_schreine_b", three(["weaver_nest", "clock_heart", "raven_banner"]), { seconds: 90 });
probe("bosse3_schreine_c", three(["flame_altar", "void_throne"]), { seconds: 90 });
probe("bosse3_schreine_d", three(["organ_desk", "serpent_altar"]), { seconds: 90 });
