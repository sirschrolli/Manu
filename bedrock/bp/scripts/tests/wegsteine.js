// Wegsteine: Name nach der Landschaft und vom Namensschild, merken, wählen, vergessen, voll, verschwunden, Richtung in der Hand; abgebaut behält er seinen Namen.
import { EquipmentSlot, ItemStack, world } from "@minecraft/server";
import { flat, yawTo } from "../core/vec.js";
import { FACE, NEEDLE } from "../data/windows.js";
import { target } from "../story/guide.js";
import { aimOf, compassOf, compassWith, COMPASS, dial, known, markOf, MAX, nameAt, needleOf, openCompass, plateOf, STONE } from "../story/waystones.js";
import { answers, probe } from "./lib/probe.js";

probe("Wegsteine", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me: anna, act } = await player({ name: "Annika" });
  const gear = anna.getComponent("minecraft:equippable"), hand = stack => gear.setEquipment(EquipmentSlot.Mainhand, stack);
  const spot = (dx, dz) => ({ x: at.x + dx, y: at.y, z: at.z + dz });
  const first = dimension.getBlock(spot(2, 0)), second = dimension.getBlock(spot(-2, 0)), third = dimension.getBlock(spot(0, 6));
  for (const block of [first, second, third]) block.setType(STONE);
  await wait(5);
  const tap = async block => {
    await act("interactBlock", block.location, "Up");
    await wait(8);
  };

  // --- ohne Kompass nennt er seinen Namen, mit Kompass merkt der ihn sich
  ok(nameAt(first).b?.includes(":"), `heißt nach seiner Landschaft (${JSON.stringify(nameAt(first))})`);
  hand(new ItemStack(COMPASS));
  await tap(first);
  equal([known(compassOf(anna)).list.length, known(compassOf(anna)).goal], [1, 0], "gemerkt und gleich das Ziel");
  await tap(second);
  equal([known(compassOf(anna)).list.length, known(compassOf(anna)).goal], [2, 1], "der zweite");
  await tap(first);
  equal([known(compassOf(anna)).list.length, known(compassOf(anna)).goal], [2, 0], "ein bekannter wird das Ziel");
  equal(gear.getEquipment(EquipmentSlot.Mainhand).getRawLore().length, 2, "Beschreibung am Kompass");

  // --- ein Namensschild tauft ihn; der Kompass lernt den Namen beim nächsten Besuch
  const compass = gear.getEquipment(EquipmentSlot.Mainhand), tag = new ItemStack("minecraft:name_tag", 2);
  tag.nameTag = "Heimat";
  hand(tag);
  await tap(first);
  equal([nameAt(first), gear.getEquipment(EquipmentSlot.Mainhand).amount], ["Heimat", 1], "getauft, ein Schild verbraucht");
  hand(compass);
  await tap(first);
  equal(known(compassOf(anna)).list[0].n, "Heimat", "der Kompass kennt den neuen Namen");

  // --- wer den Stein ansieht, liest darüber seinen Namen, auch mit dem Kompass in der Hand; sieht er weg, ist das Schild fort
  const plates = [];
  const { x: sx, y: sy, z: sz } = first.center();
  for (const up of [0, 9, 0]) {
    await act("lookAt", { x: sx, y: sy + up, z: sz });
    await wait(45);
    plates.push(plateOf(anna)?.split("|").at(-1));
  }
  equal(plates, ["Heimat", undefined, "Heimat"], "der Name steht über dem angesehenen Stein und bleibt, solange man hinsieht");

  // --- das Fenster: Ein Klick auf einen Stein macht ihn zum Ziel, noch einer hebt es auf (der Knopf unten auch); vergessen
  const goals = [];
  for (const choice of [1, 1, 0, "gui.kingdomsatwar.waystone_compass.clear"]) {
    answers(anna, [choice]);
    await openCompass(anna);
    await wait(3);
    goals.push(known(compassOf(anna)).goal);
  }
  equal(goals, [1, -1, 0, -1], "im Fenster gewählt und aufgehoben");
  // das Zifferblatt: Oben ist vorne (sie sieht nach Süden, Osten liegt also links); erst die Nadel, dann Buchstaben, dann Edelsteine
  anna.setRotation({ x: 0, y: 0 });
  await wait(2);
  const stones = known(compassOf(anna)).list, plain = part => part.rawtext?.map(plain).join("") ?? part.text ?? "?", parts = goal => dial(anna, stones, goal).map(word => (typeof word === "string" ? word : plain(word)));
  const face = parts(stones[0]), letters = face.slice(1, 17), jewels = face.slice(17, 33), home = world.getDefaultSpawnLocation(), away = { x: home.x + 0.5, z: home.z + 0.5 };
  equal([face.length, face[0], [0, 4, 8, 12].map(i => letters[i]), letters.filter(Boolean).length], [34, FACE.needles[12], ["§7?", "§7?", "§c?", "§7?"], 4], "die Nadel zeigt nach links, Norden (rot) ist hinten");
  equal([jewels[12], jewels[4], jewels.filter(Boolean).length], [`${FACE.tones[0]}${FACE.jewel}`, `${FACE.tones[1]}${FACE.jewel}`, 2], "jeder Edelstein in seiner Richtung");
  equal([parts(undefined)[0], parts({ ...stones[0], d: "minecraft:nether" })[0]], [FACE.needles[24], FACE.needles[24]], "ohne Ziel und mit einem in einer anderen Welt: rot nach Norden, also nach hinten");
  equal(face[33], flat(anna.location, away) < 3 ? "" : FACE.needles[((Math.round(yawTo(anna.location, away) / 22.5) % 16) + 16) % 16], "der Weltspawn ist ein eigener Punkt");

  // --- die Nadel in der Hand: Das Skript nennt der Hand die Nummer des Bilds als Wartezeit (tools/kaw/needle.py), 0 geradeaus, dann rechtsherum
  const shows = () => {
    const left = anna.getItemCooldown(NEEDLE.sign) - NEEDLE.base;
    return left < 0 ? undefined : Math.floor(left / NEEDLE.step);
  };
  const looks = async (yaw, ticks = 60) => {
    anna.setRotation({ x: 0, y: yaw });
    await wait(ticks);
    return [shows(), needleOf(anna)];
  };
  hand(new ItemStack(COMPASS));
  await wait(12);
  const turned = [];
  for (const yaw of [180, -90, 0, 90, 135]) turned.push(await looks(yaw));
  equal(turned, [[0, 0], [24, 24], [16, 16], [8, 8], [4, 4]], "ohne Ziel zeigt sie nach Norden, wohin man auch blickt");
  await wait(NEEDLE.step + 40);
  equal(shows(), 4, "auch wer lange stillsteht, sieht sie noch");
  hand(compassWith([first], 0));
  await wait(12);
  equal(await looks(0), [24, 24], "mit Ziel zeigt sie zum Wegstein");
  hand(undefined);
  await wait(12);
  equal([shows(), needleOf(anna)], [undefined, undefined], "weggelegt ruht sie");
  hand(compassWith([first, second], -1));
  await wait(3);
  answers(anna, ["kaw.waystone.forget", 0, true]);
  await openCompass(anna);
  await wait(3);
  equal(known(compassOf(anna)).list.map(stone => stone.x), [second.location.x], "vergessen");

  // --- acht sind genug
  hand(compassWith(Array.from({ length: MAX }, () => second)));
  await tap(third);
  equal(known(compassOf(anna)).list.length, MAX, "voll");

  // --- verschwindet das Ziel, merkt er es in seiner Nähe von selbst
  hand(compassWith([first, second], 1));
  await wait(12);
  // (auch Wegweiser, Karten und Expedition setzen dort Punkte: Es zählt nur der des Kompasses)
  const shown = point => !!point?.isValid && anna.locatorBar.hasWaypoint(point), firstMark = markOf(anna);
  ok(shown(firstMark), "ein Punkt auf der Ortungsleiste");
  ok(aimOf(anna)?.endsWith(`|${second.location.x},${second.location.y},${second.location.z}`), `über diesem Stein leuchtet der Kristall für sie heller (${aimOf(anna)})`);
  second.setType("minecraft:air");
  await wait(50);
  equal([known(compassOf(anna)).list.length, known(compassOf(anna)).goal], [1, -1], "steht nicht mehr: vergessen");
  equal([markOf(anna), shown(firstMark)], [undefined, false], "ohne Ziel kein Punkt");
  hand(compassWith([first], 0));
  await wait(12);
  const secondMark = markOf(anna);
  ok(shown(secondMark), "mit neuem Ziel wieder einer");
  hand(undefined);
  await wait(12);
  equal([markOf(anna), shown(secondMark)], [undefined, false], "ohne Kompass kein Punkt");
  console.warn(`[KAW] Ortungsleiste ohne Kompass: ${anna.locatorBar.count} Punkte von anderen, Wegweiser: ${JSON.stringify(target(anna)?.place ?? null)}`);

  // --- abgebaut behält er seinen Namen, aufgestellt trägt er ihn wieder
  hand(new ItemStack("minecraft:netherite_pickaxe"));
  await act("breakBlock", first.location, "Up");
  for (let i = 0; i < 30 && first.typeId === STONE; i++) await wait(5);
  await wait(6);
  const drop = () => dimension.getEntities({ type: "minecraft:item", location: anna.location, maxDistance: 8 }).map(item => item.getComponent("minecraft:item").itemStack).find(stack => stack.typeId === STONE)
    ?? Array.from({ length: 36 }, (_, i) => anna.getComponent("minecraft:inventory").container.getItem(i)).find(stack => stack?.typeId === STONE);
  const named = drop();
  equal(named?.nameTag, "Heimat", "der Name geht mit");
  if (named) {
    hand(named);
    await act("useOnBlock", anna.selectedSlotIndex, { x: at.x + 3, y: at.y - 1, z: at.z + 1 }, "Up");
    await wait(6);
    const placed = dimension.getBlock({ x: at.x + 3, y: at.y, z: at.z + 1 });
    equal([placed.typeId, placed.typeId === STONE && nameAt(placed)], [STONE, "Heimat"], "wieder aufgestellt");
    if (placed.typeId === STONE) placed.setType("minecraft:air");
  }
  third.setType("minecraft:air");
}, { seconds: 100 });
