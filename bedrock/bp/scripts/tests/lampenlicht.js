// Probe für die Ungeheuer, die von selbst erscheinen (mobs/lamplight.js): Wo der Schein einer Lampe hinfällt, kommt keines – wie in Java, wo dafür das Blocklicht null
// sein muss –, und im Freien, unter Bäumen, unter Dächern und in der Tiefe kommen nur so viele wie dort.
import { world } from "@minecraft/server";
import { accounts, nature, POCKETS } from "../mobs/lamplight.js";
import { lamplit } from "../mobs/spots.js";
import { enter, strike } from "../world/places.js";
import { rewind } from "./lib/ereignisse.js";
import { probe } from "./lib/probe.js";

probe("Lampenlicht", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player({ name: "Nachtwache", mode: "Creative" }), time = world.getAbsoluteTime();
  const set = (id, x, y, z) => dimension.setBlockType({ x: at.x + x, y: at.y + y, z: at.z + z }, id), cell = (x, y, z) => ({ x: at.x + x + 0.5, y: at.y + y, z: at.z + z + 0.5 });
  const fill = (from, to, id) => dimension.runCommand(`fill ${from.map((n, i) => n + [at.x, at.y, at.z][i]).join(" ")} ${to.map((n, i) => n + [at.x, at.y, at.z][i]).join(" ")} ${id}`);
  world.setTimeOfDay(18000);
  // (was eine andere Probe stehen ließ, leuchtet vielleicht noch, auch unter der Platte)
  for (const x of [-36, -12, 12]) for (const z of [-36, -12, 12]) for (const [low, high] of [[0, 14], [-16, -2]]) fill([x, low, z], [x + 24, high, z + 24], "air");
  await wait(20);

  // Eine Fackel strahlt 14: dreizehn Schritte weit, und nur bis zum neunten ist es heller als der Nachthimmel
  equal([-15, 0, 15].map(x => lamplit(dimension, cell(x, 0, 0))).join(), "false,false,false", "ohne Lampe nirgends");
  set("minecraft:torch", -14, 0, 0);
  await wait(20);
  const reach = [];
  for (let far = 1; far <= 20; far++) if (lamplit(dimension, cell(far - 14, 0, 0))) reach.push(far);
  console.warn(`[KAW] LAMPENLICHT Fackel: ${reach.join(" ")}; gemeldet ${[1, 5, 9, 10, 13, 14].map(far => `${far}: ${dimension.getLightLevel(cell(far - 14, 0, 0))}/${dimension.getSkyLightLevel(cell(far - 14, 0, 0))}`).join(", ")}`);
  equal(reach.join(), "1,2,3,4,5,6,7,8,9,10,11,12,13", "so weit reicht eine Fackel");
  ok(lamplit(dimension, cell(-8, 3, 4)) && !lamplit(dimension, cell(-8, 5, 4)), "über Eck und in die Höhe zählt jeder Schritt");

  // In einer Kammer ohne Fenster bleibt es finster, auch wenn die Fackel draußen an der Wand steht
  fill([-13, 0, -2], [-9, 4, 2], "stone");
  fill([-12, 0, -1], [-10, 3, 1], "air");
  await wait(20);
  ok(!lamplit(dimension, cell(-11, 0, 0)), "hinter der Wand ist es finster");
  fill([-13, 0, -2], [-9, 4, 2], "air");
  await wait(20);

  // Wer im Schein erscheint, geht; wer im Dunkeln erscheint, bleibt – und neben einem Spieler wurde er gerufen
  const before = nature.on;
  nature.on = () => true;
  me.teleport(cell(-15, 0, 15));
  const spawn = (id, x) => dimension.spawnEntity(id, cell(x, 0, -12));
  const visit = async (id, natural) => {
    accounts.clear();
    const all = [15, 1].map(x => spawn(id, x));
    if (natural) for (const one of all) one.triggerEvent("kingdomsatwar:natural");
    await wait(6);
    const left = all.map(one => one.isValid);
    for (const one of all) one.isValid && one.remove();
    return left.join();
  };
  set("minecraft:lantern", 15, 0, 1);                     // Laterne: 15 hell, dreizehn Schritte weiter steht der eine (2, schwächer als der Mond), siebenundzwanzig Schritte weiter der andere (0)
  await wait(20);
  equal([15, 1].map(x => lamplit(dimension, cell(x, 0, -12))).join(), "true,false", "der eine steht im Schein, der andere nicht");
  /** So viele von `count`, die auf einmal erscheinen, dürfen bleiben. */
  const band = async (count, set, stay) => {
    const all = Array.from({ length: count }, (_, i) => dimension.spawnEntity("minecraft:zombie", cell(i % 8 - 2, 0, -13 + (i >> 3))));
    if (set) for (const one of all) set(one);
    await wait(6);
    const left = all.filter(one => one.isValid);
    if (!stay) for (const one of left) one.remove();
    return left.length;
  };
  try {
    equal(await visit("minecraft:zombie"), "false,true", "überall: Zombie auf freiem Feld");
    enter("overworld", 0, 0, { k: "village_timber", v: 0, p: [at.x + 10, at.y, at.z], s: 3 });
    equal(await visit("minecraft:zombie"), "false,true", "Zombie im Dorf");
    equal(await visit("minecraft:slime"), "true,true", "Schleime kommen auch in Java im Licht");
    equal(await visit("kingdomsatwar:bandit"), "true,true", "Banditen, die ein Script setzt");
    equal(await visit("kingdomsatwar:bandit", true), "false,true", "Banditen, die von selbst kommen");
    strike("overworld", 0, 0);
    // Wie viele kommen: im Freien und unter Bäumen fünf, unter einem Dach einer, in der Tiefe sieben – dann ist lange Ruhe
    set("minecraft:air", 15, 0, 1);
    await wait(10);
    const { free, roof, deep, trap } = POCKETS;
    accounts.clear();
    equal(await band(12), free.most, "auf freiem Feld");
    equal(await band(6), 0, "gleich darauf keiner mehr");
    accounts.get(me.id).tick -= free.pause;
    equal(await band(6), 1, "nach einer Pause der nächste");
    for (const [id, height, most, name] of [["oak_leaves", 4, free.most, "unter Bäumen"], ["stone", 4, roof.most, "unter einem Dach"], ["stone", 12, deep.most, "in der Tiefe"]]) {
      fill([-4, height, -17], [8, height, -8], id);
      await wait(10);
      accounts.clear();
      equal(await band(16), most, name);
      fill([-4, height, -17], [8, height, -8], "air");
      await wait(10);
    }
    accounts.clear();
    await band(12, undefined, true);
    accounts.clear();
    equal(await band(6), 0, "wo schon genug umgehen, kommt keiner dazu");
    for (const one of dimension.getEntities({ type: "minecraft:zombie", location: cell(2, 0, -13), maxDistance: 24 })) one.remove();
    // Wer weiterzieht, trifft wieder welche; wer im Kampf hin und her läuft, nicht
    accounts.clear();
    await band(12);
    accounts.get(me.id).cell = "anderswo";
    equal(await band(6), 0, "wo er eben erst war, ist kein neues Land");
    accounts.get(me.id).cell = "anderswo";
    accounts.get(me.id).seen.clear();
    equal(await band(6), 1, "neues Land");
    // Eine Falle: Er steht lange still, und alle wollen in derselben finsteren Kammer erscheinen. Dann rücken sie rasch nach – nur nicht nachts am Boden, da kämen sie draußen
    fill([-4, 4, -17], [8, 4, -8], "stone");
    world.setTimeOfDay(6000);
    await wait(10);
    accounts.clear();
    equal(await band(24), roof.most, "noch steht er nicht lange genug hier");
    const own = accounts.get(me.id);
    own.since -= 2400;
    equal(await band(12), trap.most, "an der Falle");
    own.tick -= 2 * trap.pause;
    equal(await band(12), 2, "sie füllt sich rasch wieder");
    own.tick -= 2 * trap.pause;
    world.setTimeOfDay(18000);
    await wait(5);
    equal(await band(6), 0, "nachts am Boden ist es keine");
    world.setTimeOfDay(6000);
    const neighbour = dimension.spawnEntity("kingdomsatwar:villager", cell(4, 0, 2));
    await wait(5);
    equal(await band(6), 0, "neben einem Dorfbewohner auch nicht");
    neighbour.remove();
    own.tries.push([at.x + 60, at.z]);
    equal(await band(6), 0, "und nicht, wo sie von weit her kommen");
    world.setTimeOfDay(18000);
    fill([-4, 4, -17], [8, 4, -8], "air");
    await wait(10);
    // Wen ein Script ruft, der trägt einen Vermerk; und wo von selbst niemand erscheint, geht auch niemand
    equal(await band(6, one => one.addTag("kaw_called")), 6, "gerufen");
    nature.on = before;
    equal(await band(6), 6, "abgeschaltet");
    nature.on = () => true;
    me.teleport(cell(4, 0, -12));
    await wait(5);
    equal(await visit("minecraft:zombie"), "true,true", "neben einem Spieler");
  } finally {
    nature.on = before;
    accounts.clear();
    strike("overworld", 0, 0);
    set("minecraft:air", 15, 0, 1);
    set("minecraft:air", -14, 0, 0);
    await rewind(time, wait);
  }
}, { seconds: 90 });
