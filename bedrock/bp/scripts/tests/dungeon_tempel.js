// Die Fallen des Fallentempels auf der Probenplatte: Fallenplatte und Pfeilwand, Bröckelplatte, Felsenfalle, Symbolsteine und Tor, das Idol, das Pendelbeil.
import { BlockPermutation, ItemStack, world } from "@minecraft/server";
import { boulders } from "../dungeon/boulder.js";
import { active, bladeAt } from "../dungeon/pendulum.js";
import { take, turn } from "../dungeon/temple.js";
import { until } from "./lib/dungeon.js";
import { probe } from "./lib/probe.js";

const OWN = "kingdomsatwar:";
probe("Fallentempel", async ({ ok, equal, player, wait, dimension, at }) => {
  const { me, act } = await player(), life = me.getComponent("minecraft:health"), x0 = Math.floor(at.x), y = Math.floor(at.y), z0 = Math.floor(at.z), touched = [];
  const put = (dx, dy, dz, id, states) => {
    const spot = { x: x0 + dx, y: y + dy, z: z0 + dz };
    dimension.setBlockPermutation(spot, BlockPermutation.resolve(id.includes(":") ? id : OWN + id, states));
    touched.push([spot, dy === -1 ? "minecraft:stone" : "minecraft:air"]);
    return spot;
  }, state = (spot, name) => dimension.getBlock(spot)?.permutation.getState(`kaw:${name}`);
  let wounds = [];
  const watcher = world.afterEvents.entityHurt.subscribe(({ hurtEntity, damage, damageSource }) => hurtEntity.isValid && hurtEntity.id === me.id && wounds.push(`${damageSource.cause} ${damage.toFixed(1)}`));
  const calm = async (dx = 0, dz = 0) => {
    for (const { typeId } of me.getEffects()) me.removeEffect(typeId);
    life.resetToMaxValue();
    me.teleport({ x: x0 + dx + 0.5, y, z: z0 + dz + 0.5 }, { keepVelocity: false });
    wounds = [];
    await wait(12);
  };
  try {
    // ---- Platte und Pfeilwand
    const plate = put(4, -1, 0, "trap_plate", { "kaw:pressed": false });
    put(4, 0, -5, "dart_wall", { "minecraft:cardinal_direction": "south" });
    await calm(2, 0);
    await act("goto", { x: x0 + 4.5, y, z: z0 + 0.5 }, 1);
    ok(await until(() => state(plate, "pressed"), 80), `Die Platte klickt nicht (Spieler ${JSON.stringify(me.location)})`);
    ok(await until(() => me.getEffect("poison") && wounds.length, 60), `Kein Giftpfeil trifft: ${wounds}`);
    await calm(0, 4);
    ok(await until(() => state(plate, "pressed") === false, 80), "Die Platte bleibt unten");

    // ---- Bröckelplatte über einer Grube
    for (let dx = -1; dx <= 1; dx++) for (let dz = -1; dz <= 1; dz++) put(-5 + dx, -5, dz, "minecraft:stone");
    const tile = put(-5, -1, 0, "brittle_tile", { "kaw:stage": "intact" });
    await calm(-3, 0);
    await act("goto", { x: x0 - 4.5, y, z: z0 + 0.5 }, 1);
    ok(await until(() => state(tile, "stage") === "fallen", 100), `Die Bröckelplatte hält: ${state(tile, "stage")}`);
    me.teleport({ x: x0 - 4.5, y, z: z0 + 0.5 }, { keepVelocity: false });      // (er blieb am Rand stehen)
    ok(await until(() => me.location.y < y - 2, 60), `Er fällt nicht: ${me.location.y}`);
    await calm(0, 4);
    ok(await until(() => state(tile, "stage") === "intact", 320), `Die Bröckelplatte kommt nicht wieder: ${state(tile, "stage")}`);

    // ---- Der Felsen: rollt los, erfasst den Spieler und zerschellt an der Wand
    const trap = put(-11, 5, -9, "boulder_trap", { "minecraft:cardinal_direction": "east", "kaw:charge": "armed" });
    for (let dy = 0; dy < 4; dy++) for (let dz = -1; dz <= 1; dz++) put(11, dy, -9 + dz, "minecraft:stone");
    const torch = put(-4, 0, -9, "minecraft:torch");
    const idol = put(-6, 0, 6, "golden_idol", { "kaw:armed": true });
    // ---- Rätseltür mit drei Symbolsteinen; das Fluchttor geht mit dem Idol auf
    const door = [], exit = [];
    for (let c = 0; c < 3; c++) for (let r = 0; r < 4; r++) {
      door.push(put(5 + c, r, 12, "temple_door", { "minecraft:cardinal_direction": "north", "kaw:column": c, "kaw:row": r, "kaw:stage": 0, "kaw:lock": "puzzle" }));
      exit.push(put(-9 + c, r, 14, "temple_door", { "minecraft:cardinal_direction": "north", "kaw:column": c, "kaw:row": r, "kaw:stage": 0, "kaw:lock": "exit" }));
    }
    const stones = [["sun", "star"], ["eye", "eye"], ["scarab", "sun"]].map(([glyph, target], i) => put(9 + i, 1, 10, "symbol_stone", { "minecraft:cardinal_direction": "north", "kaw:glyph": glyph, "kaw:target": target, "kaw:fixed": false }));
    put(9, 3, 10, "symbol_stone", { "minecraft:cardinal_direction": "north", "kaw:glyph": "moon", "kaw:target": "sun", "kaw:fixed": true });
    await calm(0, 8);
    equal([turn(dimension.getBlock(stones[0])), turn(dimension.getBlock(stones[2])), state(stones[2], "glyph")], [false, false, "sun"], "Symbolsteine");
    equal(turn(dimension.getBlock(stones[0])), true, "Das Rätsel ist gelöst");
    ok(await until(() => door.every(spot => state(spot, "stage") === 4), 80), `Die Rätseltür: ${door.map(spot => state(spot, "stage"))}`);
    // das Idol: Tür zu, Fluchttor auf, der Felsen bricht los
    await calm(0, -9);
    me.addEffect("resistance", 400, { amplifier: 1, showParticles: false });
    take(dimension.getBlock(idol), me);
    ok(me.getComponent("minecraft:inventory").container.find(new ItemStack(`${OWN}golden_idol`)) !== undefined && dimension.getBlock(idol)?.isAir, "Das Idol ist nicht im Gepäck");
    ok(await until(() => boulders().length === 1, 80), `Kein Felsen: ${state(trap, "charge")}`);
    const [boulder] = boulders(), start = boulder?.pos.x ?? 0;
    ok(await until(() => wounds.some(w => w.startsWith("contact")), 200), `Der Felsen erfasst niemanden: ${wounds}, ${JSON.stringify(boulder?.pos)}, ${boulder?.speed}, Spieler ${JSON.stringify(me.location)}`);
    ok(boulder?.pos.x > start + 5, `Der Felsen rollt nicht: ${boulder?.pos.x} statt ${start}`);
    await calm(0, 8);
    ok(await until(() => boulders().length === 0, 200), `Er zerschellt nicht: ${JSON.stringify(boulder?.pos)}`);
    ok(dimension.getBlock(torch)?.isAir, "Die Fackel steht noch");
    equal([door.every(spot => state(spot, "stage") === 0), exit.every(spot => state(spot, "stage") === 4), state(trap, "charge")], [true, true, "empty"], "Tore und Falle nach dem Griff nach dem Idol");

    // ---- Das Pendelbeil
    put(8, 6, -14, "pendulum", { "kaw:axis": "x", "kaw:length": 5, "kaw:powered": false });
    ok(await until(() => active().length >= 1, 160), "Das Pendel schwingt nicht");
    const [swing] = active();
    equal(dimension.getEntities({ type: `${OWN}pendulum_blade` }).length, 1, "Klingen");
    if (swing) {
      const low = bladeAt(swing, swing.start), high = bladeAt(swing, swing.start + 14);
      ok(Math.abs(low.y - (y + 6 - 0.2 - 4.55)) < 0.01 && Math.abs(high.x - low.x) > 2.5, `Der Schwung: ${JSON.stringify(low)} ${JSON.stringify(high)}`);
      await calm(8, -14);
      ok(await until(() => wounds.some(w => w.startsWith("contact")), 100), `Das Pendelbeil trifft nicht: ${wounds}`);
    }
  } finally {
    world.afterEvents.entityHurt.unsubscribe(watcher);
    for (const [spot, id] of touched) dimension.setBlockType(spot, id);
    for (const type of ["pendulum_blade", "rolling_boulder"]) dimension.getEntities({ type: OWN + type }).forEach(e => e.remove());
    dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 40 }).forEach(e => e.remove());
  }
}, { seconds: 100 });
