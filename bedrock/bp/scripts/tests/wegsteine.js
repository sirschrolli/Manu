// Wegsteine: Name nach der Landschaft und vom Namensschild, merken, wählen, vergessen, voll, verschwunden, Richtung in der Hand; abgebaut behält er seinen Namen.
import { EquipmentSlot, ItemStack } from "@minecraft/server";
import { FACE } from "../data/windows.js";
import { compassOf, compassWith, COMPASS, dial, known, MAX, nameAt, openCompass, STONE } from "../story/waystones.js";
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

  // --- das Fenster: Ein Klick auf einen Stein macht ihn zum Ziel, noch einer hebt es auf (der Knopf unten auch); vergessen
  const goals = [];
  for (const choice of [1, 1, 0, "gui.kingdomsatwar.waystone_compass.clear"]) {
    answers(anna, [choice]);
    await openCompass(anna);
    await wait(3);
    goals.push(known(compassOf(anna)).goal);
  }
  equal(goals, [1, -1, 0, -1], "im Fenster gewählt und aufgehoben");
  // das Zifferblatt: Oben ist vorne (sie sieht nach Süden, Osten liegt also links); erst die Nadel, dann Buchstaben, dann Edelsteine, jedes Feld gleich lang
  anna.setRotation({ x: 0, y: 0 });
  await wait(2);
  const stones = known(compassOf(anna)).list, plain = part => part.rawtext?.map(plain).join("") ?? part.text ?? "?", parts = (goal, face = plain(dial(anna, stones, goal))) => [face[0], face.slice(1, 49), face.slice(49)];
  const [needle, letters, jewels] = parts(stones[0]), field = (row, i) => row.slice(3 * i, 3 * i + 3);
  equal([needle, [0, 4, 8, 12].map(i => field(letters, i)), field(letters, 1)], [FACE.needles[12], ["§7?", "§7?", "§c?", "§7?"], "§7 "], "die Nadel zeigt nach links, Norden (rot) ist hinten");
  equal([field(jewels, 12), field(jewels, 4), field(jewels, 0), jewels.length], [`${FACE.tones[0]}${FACE.jewel}`, `${FACE.tones[1]}${FACE.jewel}`, `§r${FACE.none}`, 48], "jeder Edelstein in seiner Richtung");
  ok(FACE.needles.indexOf(parts(undefined)[0]) >= 16 || parts(undefined)[0] === "-", "ohne Ziel zum Spawn");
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
  ok(anna.locatorBar.count >= 1, "ein Punkt auf der Ortungsleiste");
  second.setType("minecraft:air");
  await wait(50);
  equal([known(compassOf(anna)).list.length, known(compassOf(anna)).goal], [1, -1], "steht nicht mehr: vergessen");
  hand(undefined);
  await wait(12);
  equal(anna.locatorBar.count, 0, "ohne Kompass kein Punkt");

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
}, { seconds: 45 });
