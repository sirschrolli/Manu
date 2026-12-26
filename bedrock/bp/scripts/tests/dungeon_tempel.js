// Die Fallen des Fallentempels auf der Probenplatte: Fallenplatte und Pfeilwand, Bröckelplatte, Felsenfalle, Symbolsteine und Tor, das Idol, das Pendelbeil.
import { BlockPermutation, ItemStack, world } from "@minecraft/server";
import { boulders } from "../dungeon/boulder.js";
import { active, bladeAt } from "../dungeon/pendulum.js";
import { engrave, solutionAt, take, turn, welcome } from "../dungeon/temple.js";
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
    // (was unter der Probenplatte liegt, ist je nach Weltsamen Luft oder Berg, oder eine frühere Probe ließ dort etwas liegen)
    const under = [-2, -3, -4].map(dy => dimension.getBlock({ x: x0 - 5, y: y + dy, z: z0 })?.typeId);
    for (let dx = -1; dx <= 1; dx++) for (let dz = -1; dz <= 1; dz++) for (let dy = -5; dy <= -2; dy++) put(-5 + dx, dy, dz, dy === -5 ? "minecraft:stone" : "minecraft:air");
    const tile = put(-5, -1, 0, "brittle_tile", { "kaw:stage": "intact" });
    await calm(-3, 0);
    await act("goto", { x: x0 - 4.5, y, z: z0 + 0.5 }, 1);
    ok(await until(() => state(tile, "stage") === "fallen", 100), `Die Bröckelplatte hält: ${state(tile, "stage")}`);
    me.teleport({ x: x0 - 4.5, y, z: z0 + 0.5 }, { keepVelocity: false });      // (er blieb am Rand stehen)
    ok(await until(() => me.location.y < y - 2, 60), `Er fällt nicht: ${me.location.y} (darunter lag ${under}, jetzt ${dimension.getBlock({ ...tile, y: tile.y - 1 })?.typeId}, die Platte ${state(tile, "stage")})`);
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
    // (steht ihm etwas im Weg, das die Probe nicht gesetzt hat – wie ein Grenzstein zweier Reiche –, zerschellt er daran: weg damit, das Protokoll nennt es)
    const own = new Set(touched.map(([spot]) => `${spot.x} ${spot.y} ${spot.z}`)), strange = [], clearWay = () => {
      for (let dx = -10; dx <= 10; dx++) for (let dy = 0; dy < 4; dy++) for (let dz = -11; dz <= -7; dz++) {
        const spot = { x: x0 + dx, y: y + dy, z: z0 + dz }, block = dimension.getBlock(spot);
        if (!block || block.isAir || own.has(`${spot.x} ${spot.y} ${spot.z}`)) continue;
        strange.push(`${block.typeId} ${dx} ${dy} ${dz}`);
        block.setType("minecraft:air");
      }
    };
    clearWay();
    // das Idol: Tür zu, Fluchttor auf, der Felsen bricht los
    await calm(0, -9);
    me.addEffect("resistance", 400, { amplifier: 1, showParticles: false });
    take(dimension.getBlock(idol), me);
    ok(me.getComponent("minecraft:inventory").container.find(new ItemStack(`${OWN}golden_idol`)) !== undefined && dimension.getBlock(idol)?.isAir, "Das Idol ist nicht im Gepäck");
    ok(await until(() => boulders().length === 1, 80), `Kein Felsen: ${state(trap, "charge")}`);
    const [boulder] = boulders(), start = boulder?.pos.x ?? 0;
    ok(await until(() => (clearWay(), wounds.some(w => w.startsWith("contact"))), 200), `Der Felsen erfasst niemanden: ${wounds}, ${JSON.stringify(boulder?.pos)}, ${boulder?.speed}, rollt noch ${boulders().length}, im Weg ${JSON.stringify(strange)}, Spieler ${JSON.stringify(me.location)}`);
    if (strange.length) console.warn(`[KAW] Fallentempel: im Weg des Felsens lag ${JSON.stringify(strange)}`);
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

// Jeder Tempel hat seine eigene Lösung (die Vorlagen kennen nur eine): Zeichen über dem Bogen und Steine vor der Tür zusammen, in jeder Drehung
probe("Rätsel des Fallentempels", async ({ ok, equal, wait, dimension, at }) => {
  const own = `${OWN}symbol_stone`, CARVED = ["sun", "scarab", "star"], touched = [], origin = { x: Math.floor(at.x), y: Math.floor(at.y) + 12, z: Math.floor(at.z) };
  const turned = (x, z, q) => [[x, z], [-z, x], [-x, -z], [z, -x]][q], FACES = ["south", "west", "north", "east"];
  const build = (q, o) => [[-1, 0, 1].map(x => [x, -4, -7]), [9, 10, 11].map(x => [x, -7, 19])].map((row, fixed) => row.map(([a, b, c], i) => {
    const [x, z] = turned(a, c, q), spot = { x: o.x + x, y: o.y + b, z: o.z + z };
    dimension.setBlockPermutation(spot, BlockPermutation.resolve(own, { "minecraft:cardinal_direction": FACES[q], "kaw:fixed": !fixed, "kaw:target": CARVED[i], "kaw:glyph": fixed ? CARVED[(i + 2) % 3] : CARVED[i] }));
    touched.push(spot);
    return spot;
  }));
  const read = (spots, name) => spots.map(spot => dimension.getBlock(spot).permutation.getState(`kaw:${name}`));
  const clear = () => touched.splice(0).forEach(spot => dimension.setBlockType(spot, "minecraft:air"));
  try {
    equal(solutionAt({ x: 48008, y: 140, z: 52008 }), CARVED, "Javas Tempel am Ort des Exports");
    const all = new Set();
    for (let i = 0; i < 1500; i++) all.add(solutionAt({ x: i * 256 - 90000, y: 60 + (i % 9), z: 300 - i * 512 }).join());
    ok(all.size > 100 && [...all].every(s => new Set(s.split(",")).size === 3), `${all.size} Lösungen auf 1500 Tempel`);
    equal(engrave({ ...origin, dimension }), false, "Wo keine Steine stehen");
    for (let q = 0; q < 4; q++) {
      const o = { ...origin, x: origin.x + q }, [signs, stones] = build(q, o), goal = solutionAt(o);
      equal(engrave({ ...o, dimension }), true, `Drehung ${q}`);
      equal([read(signs, "glyph"), read(stones, "target"), read(stones, "glyph")], [goal, goal, [goal[2], goal[0], goal[1]]], `Zeichen und Steine in Drehung ${q}`);
      // wer daran gedreht hat, dem ändert niemand mehr etwas; ein neu gesetztes Stück folgt den Zeichen über dem Bogen
      turn(dimension.getBlock(stones[0]));
      const now = read(stones, "glyph");
      engrave({ ...o, dimension });
      equal([read(signs, "glyph"), read(stones, "glyph")], [goal, now], `Zweiter Blick in Drehung ${q}`);
      stones.forEach((spot, i) => dimension.setBlockPermutation(spot, dimension.getBlock(spot).permutation.withState("kaw:target", CARVED[i])));
      engrave({ ...o, dimension });
      equal(read(stones, "target"), goal, `Neu gesetzte Steine in Drehung ${q}`);
      clear();
    }
    // der Ort meldet sich: erst einer ohne Steine (noch nicht geladen), dann stehen sie, dann hat er seine Lösung
    let saved = 0;
    const o = { ...origin, x: origin.x - 2 }, place = { ...o, dimension, id: "probe/tempel", kind: "trap_temple", data: {}, entry: { w: ["Probe"] }, save: () => saved++ };
    welcome({ place }, true);
    await wait(5);
    equal(place.data.riddle, "offen", "Noch steht nichts");
    const [signs, stones] = build(1, o), goal = solutionAt(o);
    await wait(30);
    equal([place.data.riddle, read(signs, "glyph"), read(stones, "target")], ["eigen", goal, goal], "Er holt es nach");
    ok(saved >= 2, "Der Ort merkt es sich nicht");
    clear();
    // wo vor dieser Fassung schon jemand war, bleibt alles, wie er es kennt
    const known = { ...place, id: "probe/bekannt", data: {}, entry: { w: ["Alter Gast", "Neuer Gast"] } }, before = build(0, o)[0];
    welcome({ place: known, first: true }, false);
    await wait(30);
    equal([known.data.riddle, read(before, "glyph")], [undefined, CARVED], "Ein besuchter Tempel");
  } finally {
    clear();
  }
}, { seconds: 40 });
