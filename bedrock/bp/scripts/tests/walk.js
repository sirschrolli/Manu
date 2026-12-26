// Gehen Wesen dorthin, wohin das Script sie schickt? Ein Hindernislauf: Tür, Tor, Sackgasse, Treppe, Leiter, Graben, Feld, wechselndes Ziel, kein Weg.
import { BlockPermutation, system } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { bodyOf, lead } from "../core/mind.js";
import { HURRY, WALK, standNear, stopWalk, tally, walkTo } from "../core/walk.js";

const CITIZEN = "kingdomsatwar:citizen";

probe("walk", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player({ mode: "Creative", at: { x: at.x + 0.5, y: at.y + 8, z: at.z + 0.5 } });
  me.addEffect("levitation", 1, { amplifier: 0 });
  const X = at.x - 15, Y = at.y, Z = at.z - 15;
  const set = (x, y, z, id, states) => dimension.getBlock({ x: X + x, y: Y + y, z: Z + z }).setPermutation(BlockPermutation.resolve(`minecraft:${id}`, states));
  const fill = (x0, y0, z0, x1, y1, z1, id) => {
    for (let x = x0; x <= x1; x++) for (let y = y0; y <= y1; y++) for (let z = z0; z <= z1; z++) set(x, y, z, id);
  };
  const door = (x, y, z, id, cardinal) => {
    for (const upper of [false, true]) set(x, y + upper, z, id, { "minecraft:cardinal_direction": cardinal, upper_block_bit: upper });
  };
  const lanes = [];
  const lane = (name, from, to, options = {}) => lanes.push({ name, from, to, options });

  // 1 Haus mit Tür (Wand quer über die Bahn, Tür in der Mitte)
  fill(0, 0, 0, 2, 2, 2, "stone"), fill(1, 0, 1, 1, 1, 1, "air");
  door(1, 0, 2, "wooden_door", "east");
  lane("Tür", [1, 0, 12], [1, 0, 1], { reach: 0.3 });
  // 2 Gehege mit Zauntor
  for (let x = 4; x <= 8; x++) for (let z = 0; z <= 4; z++) if (x === 4 || x === 8 || z === 0 || z === 4) set(x, 0, z, "oak_fence");
  set(6, 0, 4, "fence_gate", { "minecraft:cardinal_direction": "south" });
  lane("Tor", [6, 0, 2], [6, 0, 12], { reach: 0.6 });
  // 3 Sackgasse: ein U, das zum Start hin offen ist
  fill(10, 0, 2, 10, 1, 8, "stone"), fill(14, 0, 2, 14, 1, 8, "stone"), fill(10, 0, 2, 14, 1, 2, "stone");
  lane("Sackgasse", [12, 0, 12], [12, 0, 0], { reach: 0.6 });
  // 4 Treppe auf eine Mauer
  for (let i = 0; i < 4; i++) for (let y = 0; y <= i; y++) set(16, y, 8 - i, y === i ? "stone_stairs" : "stone", y === i ? { weirdo_direction: 3 } : undefined);
  fill(16, 0, 0, 16, 3, 4, "stone");
  lane("Treppe", [16, 0, 12], [16, 4, 1], { reach: 0.8 });
  // 5 Leiter auf einen Turm
  fill(19, 0, 0, 21, 3, 2, "stone");
  for (let y = 0; y <= 3; y++) set(20, y, 3, "ladder", { facing_direction: 3 });
  lane("Leiter", [20, 0, 12], [20, 4, 1], { reach: 0.8 });
  // 6 Wassergraben
  fill(23, -1, 4, 26, -1, 6, "water");
  lane("Graben", [24, 0, 12], [24, 0, 1], { reach: 0.6 });
  // 7 um ein Feld herum
  for (let x = 28; x <= 30; x++) for (let z = 3; z <= 8; z++) set(x, -1, z, "farmland", { moisturized_amount: 7 }), set(x, 0, z, "wheat", { growth: 7 });
  lane("Feld", [29, 0, 12], [29, 0, 1], { reach: 0.6 });
  // zweite Reihe
  // 8 Wand mit Stufen hinauf und einem Absprung von drei Blöcken
  fill(0, 0, 18, 2, 0, 24, "stone"), fill(0, 1, 18, 2, 1, 22, "stone"), fill(0, 2, 18, 2, 2, 20, "stone");
  lane("Stufen und Absprung", [1, 0, 28], [1, 0, 16], { reach: 0.6 });
  // 9 zwei Türen hintereinander, die zweite steht so, dass sie offen den Weg versperrt und zu ihn freigibt
  fill(4, 0, 16, 8, 2, 24, "stone"), fill(5, 0, 17, 7, 1, 23, "air"), fill(5, 0, 20, 7, 1, 20, "stone");
  door(6, 0, 20, "spruce_door", "south"), door(6, 0, 24, "birch_door", "west");
  lane("Zwei Türen", [6, 0, 28], [5, 0, 17], { reach: 0.6 });
  // 10 kein Weg: eingemauertes Ziel
  fill(11, 0, 17, 15, 2, 21, "stone"), fill(12, 0, 18, 14, 1, 20, "air");
  lane("Kein Weg", [13, 0, 28], [13, 0, 19], { reach: 0.6 });
  // 11 Feuer und Kaktus im Weg
  for (const [x, z] of [[18, 22], [19, 22], [20, 22]]) set(x, 0, z, "campfire");
  lane("Lagerfeuer", [19, 0, 28], [19, 0, 17], { reach: 0.6 });
  // 12 Ziel wechselt unterwegs
  lane("Wechsel", [23, 0, 28], [23, 0, 17], { reach: 0.6 });
  // 13 rennen, hin und zurück durch einen Durchgang, der einen Block breit ist
  fill(26, 0, 22, 30, 1, 22, "stone"), fill(28, 0, 22, 28, 1, 22, "air");
  lane("Durchgang", [26, 0, 28], [30, 0, 17], { reach: 0.6, speed: HURRY });

  await wait(5);
  const spot = ([x, y, z]) => ({ x: X + x + 0.5, y: Y + y, z: Z + z + 0.5 });
  for (const one of lanes) one.entity = dimension.spawnEntity(CITIZEN, spot(one.from)), lead(one.entity);
  await wait(20);
  const start = system.currentTick;
  let open = lanes.length, doorWasOpen = false;
  for (; open && system.currentTick - start < 700;) {
    for (const one of lanes) {
      if (one.done) continue;
      if (one.name === "Wechsel" && !one.turned && system.currentTick - start > 40) one.to = [23, 0, 25], one.turned = true;
      const state = walkTo(one.entity, spot(one.to), { speed: WALK, ...one.options });
      if (state === "there") {
        one.done = system.currentTick - start;
        open--;
      }
      if (state === "lost") one.lost ??= system.currentTick - start;
    }
    doorWasOpen ||= dimension.getBlock({ x: X + 1, y: Y, z: Z + 2 }).permutation.getState("open_bit");
    await wait(2);
  }
  for (const { name, done, lost, entity, to } of lanes) {
    const p = entity.location;
    console.warn(`[KAW] Lauf ${name}: ${done ? `da nach ${done} Ticks` : `nicht da, steht bei ${(p.x - X).toFixed(1)} ${(p.y - Y).toFixed(1)} ${(p.z - Z).toFixed(1)} (Ziel ${to})`}${lost ? `, verloren nach ${lost}` : ""}`);
    ok(done, `Lauf ${name}: nicht angekommen`);
  }
  console.warn(`[KAW] Lauf gesamt: ${JSON.stringify(tally)}`);
  ok(lanes.find(l => l.name === "Kein Weg").lost, "Eingemauertes Ziel: Er merkt nicht, dass es keinen Weg gibt");
  ok(lanes.filter(l => l.name !== "Kein Weg").every(l => !l.lost), "Ein Lauf galt als aussichtslos");
  ok(doorWasOpen, "Die Tür ging nicht auf");
  let field = 0;
  for (let x = 28; x <= 30; x++) for (let z = 3; z <= 8; z++) if (dimension.getBlock({ x: X + x, y: Y - 1, z: Z + z }).typeId === "minecraft:farmland") field++;
  ok(field === 18, `Vom Feld sind ${18 - field} Stücke zertreten`);
  await wait(50);
  ok(!dimension.getBlock({ x: X + 1, y: Y, z: Z + 2 }).permutation.getState("open_bit"), "Die Tür blieb offen");
  ok(!dimension.getBlock({ x: X + 6, y: Y, z: Z + 4 }).permutation.getState("open_bit"), "Das Tor blieb offen");
  // hinaus aus dem Haus, und alle zugleich quer über den Platz: Was kostet es?
  const goals = lanes.map((_, i) => standNear(dimension, spot([4 + i * 2, 0, 14]), { to: 2 }));
  ok(goals.every(Boolean), "standNear findet auf freiem Platz keinen Stehplatz");
  const second = system.currentTick;
  let left = lanes.map((l, i) => ({ entity: l.entity, to: goals[i], name: l.name }));
  while (left.length && system.currentTick - second < 500) {
    left = left.filter(l => {
      const state = walkTo(l.entity, l.to, { speed: HURRY, reach: 1 });
      if (state === "lost" && !l.lost) {
        const p = l.entity.location;
        l.lost = `${l.name} verloren nach ${system.currentTick - second} bei ${(p.x - X).toFixed(1)} ${(p.y - Y).toFixed(1)} ${(p.z - Z).toFixed(1)}, Ziel ${l.to.x - X} ${l.to.y - Y} ${l.to.z - Z}`;
        console.warn(`[KAW] ${l.lost}`);
      }
      return state !== "there";
    });
    await wait(2);
  }
  console.warn(`[KAW] Zurück: ${left.length ? `offen: ${left.map(l => l.name)}` : `alle da nach ${system.currentTick - second} Ticks`} ${JSON.stringify(tally)}`);
  ok(!left.length, `Auf dem Rückweg fehlen ${left.map(l => l.name)}`);
  for (const { entity } of lanes) stopWalk(entity), entity.remove();
  fill(23, -1, 4, 26, -1, 6, "stone"), fill(28, -1, 3, 30, -1, 8, "stone");
  // eine Menge auf einmal, erst beobachtet, dann in Abwesenheit
  const crowd = Array.from({ length: 24 }, (_, i) => dimension.spawnEntity(CITIZEN, spot([3 + i, 0, 14])));
  crowd.forEach(one => lead(one));
  await wait(10);
  for (const [name, to, ticks] of [["beobachtet", 28, 400], ["unbeobachtet", 1, 400]]) {
    if (name === "unbeobachtet") me.teleport({ x: at.x + 0.5, y: at.y + 70, z: at.z + 0.5 });
    await wait(30);
    const begin = system.currentTick, clock = Date.now();
    let on = crowd.map((entity, i) => ({ entity, to: standNear(dimension, spot([3 + i, 0, to + (i % 3)]), { to: 3, up: 0, down: 0 }) }));
    while (on.length && system.currentTick - begin < ticks) {
      on = on.filter(w => walkTo(w.entity, w.to, { reach: 0.8 }) !== "there");
      await wait(5);
    }
    console.warn(`[KAW] ${crowd.length} Leute ${name}: ${system.currentTick - begin} Ticks in ${Date.now() - clock} ms, offen ${on.length}, ${JSON.stringify(tally)}`);
    ok(!on.length, `${name}: ${on.length} kommen nicht an`);
  }
  // verfolgen: Das Ziel läuft davon, wendet und bleibt nie stehen – der Verfolger darf nicht auf der Stelle treten
  me.teleport({ x: at.x + 0.5, y: at.y + 8, z: at.z + 0.5 });
  const [hound, hare] = crowd, before = tally.searches;
  hound.teleport(spot([4, 0, 14])), hare.teleport(spot([9, 0, 14]));
  await wait(5);
  let caught = false;
  for (let i = 0; i < 75 && !caught; i++) {
    walkTo(hare, spot([i < 30 ? 28 : 6, 0, 14]), { speed: 0.09, jump: false });
    caught = walkTo(hound, hare.location, { speed: HURRY, reach: 1.4, jump: false }) === "there";
    await wait(4);
  }
  ok(caught, `Der Verfolger holt sein Ziel nicht ein (${tally.searches - before} Suchen)`);
  ok(tally.searches - before < 80, `Verfolgen kostet ${tally.searches - before} Suchen`);
  // zwei Herren: Ohne lead() wäre es ein Hin und Her; mit ruht sein Kopf, danach denkt er wieder selbst
  ok(bodyOf(hound) && !bodyOf(hound).task, "Der Kopf eines Geführten arbeitet weiter");
  lead(hound, false);
  await wait(30);
  ok(bodyOf(hound)?.task, "Nach dem Führen denkt er nicht wieder selbst");
  for (const one of crowd) stopWalk(one), one.remove();
}, { seconds: 90 });
