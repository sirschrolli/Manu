// Was der Bauplan und der Vermessungsstab in die Welt zeichnen (town/ink.js, wie client/architect/ArchitectClient in Java): goldener Rahmen mit Boden, Pfeil und Namen,
// rot und mit einem Wort darüber, wenn er über den Rand der Siedlung ragt; am Stab die beiden Ecken, die Maße, die Bodenlinie und die Vorderseite.
import { ItemStack, world } from "@minecraft/server";
import { lookedAt } from "../core/ray.js";
import { blueprint, viewOf } from "../town/blueprint.js";
import { BAD, BLUE, GOLD, GREEN, LABEL, PALE, spy } from "../town/ink.js";
import { signed } from "../town/signs.js";
import { probe } from "./lib/probe.js";
import { endTown, newTown } from "./lib/siedlung.js";

probe("siedlung_rahmen", async ({ ok, equal, player, dimension, at, wait }) => {
  world.setTimeOfDay(1500);
  const { me, act } = await player({ mode: "Creative", at: { x: at.x + 0.5, y: at.y, z: at.z + 0.5 } }), bag = me.getComponent("minecraft:inventory").container;
  const town = newTown(me, dimension, { x: at.x, y: at.y, z: at.z - 3 });
  let seen = [];
  spy.ink = (who, what, ...rest) => seen.push({ who, what, rest });
  /** Was in den nächsten sechs Ticks gezeichnet wird. */
  const drawn = async () => {
    await wait(1);
    seen = [];
    await wait(5);
    return { strokes: seen.filter(s => s.what === "stroke"), sheets: seen.filter(s => s.what === "sheet"), labels: seen.filter(s => s.what === "label") };
  };
  const count = (list, color) => list.filter(({ rest }) => rest[2] === color).length, words = labels => labels.map(({ rest }) => JSON.stringify(rest[1])).join(" | ");
  const texts = () => world.primitiveShapesManager.getShapes().length;
  try {
    const before = texts();
    bag.setItem(0, blueprint("house", 8));
    me.selectedSlotIndex = 0;
    me.setRotation({ x: 35, y: 0 });
    await wait(30);
    // vor ihm, auf freiem Feld: Gold
    let now = await drawn(), view = viewOf(me);
    ok(view, "Kein Rahmen zum Bauplan in der Hand");
    equal([count(now.strokes, view.result === "placed" ? GOLD : BAD), count(now.strokes, GREEN), now.sheets.length], [12, 5, 1], `Kanten, Pfeil und Boden (${view.result})`);
    ok(now.labels.some(({ rest }) => rest[2] === LABEL && /building\.kingdomsatwar\.house/.test(JSON.stringify(rest[1]))), `Über dem Rahmen steht kein Name: ${words(now.labels)}`);
    ok(signed(`plan ${me.id}`) && texts() > before, "Die Schrift steht nicht in der Welt");
    // weit draußen: rot, und es steht dabei
    me.teleport({ x: at.x + 0.5, y: at.y + 1, z: at.z + 0.5 });
    view = viewOf(me);
    view.pinned = true;
    view.until = Infinity;
    view.b = { ...view.b, at: [at.x, at.y, at.z + 40] };
    view.key = undefined;
    await wait(12);
    now = await drawn();
    equal([view.result, count(now.strokes, BAD)], ["outside", 12], "Rahmen über dem Rand");
    ok(/edge_over/.test(words(now.labels)), `Dass er über den Rand ragt, steht nicht da: ${words(now.labels)}`);
    // weggelegt: nichts bleibt
    bag.setItem(0);
    await wait(12);
    now = await drawn();
    equal([now.strokes.length, now.labels.length, signed(`plan ${me.id}`), signed(`over ${me.id}`), texts()], [0, 0, false, false, before], "Weggelegt, und doch noch etwas zu sehen");

    // der Vermessungsstab: erst die Ecke, auf die er zeigt
    const rod = new ItemStack("kingdomsatwar:surveyors_rod");
    bag.setItem(0, rod);
    await act("lookAt", { x: at.x + 0.5, y: at.y - 0.1, z: at.z + 2.5 });                  // (setRotation und teleport neigen einem Testspieler nicht den Kopf)
    await wait(10);
    now = await drawn();
    ok(count(now.strokes, GREEN) === 12 && /corner1/.test(words(now.labels)), `Der Stab zeigt die erste Ecke nicht: ${count(now.strokes, GREEN)} Striche, ${words(now.labels)}, Blick ${JSON.stringify(me.getViewDirection())}, trifft ${lookedAt(me, 6)?.block.typeId}`);
    const slot = me.getComponent("minecraft:equippable").getEquipmentSlot("Mainhand"), corner = (x, y, z) => `${dimension.id}|${at.x + x}|${at.y + y}|${at.z + z}`;
    slot.setDynamicProperty("kaw:first", corner(4, 0, 2));
    await wait(5);
    now = await drawn();
    ok(count(now.strokes, GOLD) === 12 && count(now.strokes, BLUE) === 12 && /corner2/.test(words(now.labels)), `Die zweite Ecke folgt seinem Blick nicht: ${words(now.labels)}`);
    // beide: Maße, Bodenlinie, Pfeil zur Tür
    dimension.getBlock({ x: at.x + 6, y: at.y, z: at.z + 2 }).setType("minecraft:wooden_door");
    slot.setDynamicProperty("kaw:second", corner(9, 5, 8));
    await wait(5);
    now = await drawn();
    const told = words(now.labels);
    ok(/6 × 6 × 7/.test(told) && /save_hint/.test(told) && /front_door/.test(told), `Maße, Hinweis und Vorderseite: ${told}`);
    equal([count(now.strokes, GOLD), count(now.strokes, BLUE), count(now.strokes, GREEN), now.sheets.length, now.labels.filter(({ rest }) => rest[2] === PALE).length], [12, 12, 12 + 4 + 5, 1, 1], "Striche am Stab");
    slot.setDynamicProperty("kaw:second", corner(400, 5, 8));
    await wait(5);
    now = await drawn();
    ok(count(now.strokes, BAD) === 12 && /too_large/.test(words(now.labels)), `Zu groß sieht man nicht: ${words(now.labels)}`);
    bag.setItem(0);
    await wait(12);
    equal([(await drawn()).strokes.length, texts()], [0, before], "Der Stab ist fort, die Schrift nicht");
  } finally {
    spy.ink = undefined;
    dimension.getBlock({ x: at.x + 6, y: at.y, z: at.z + 2 }).setType("minecraft:air");
    endTown(town);
  }
}, { seconds: 60 });
