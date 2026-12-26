// Probe fürs Lampenlicht (mobs/lamplight.js): Wo der Schein einer Lampe hinfällt, erscheint in einem Dorf nachts kein Ungeheuer – wie in Java, wo dafür das
// Blocklicht null sein muss.
import { world } from "@minecraft/server";
import { lamplit } from "../mobs/spots.js";
import { enter, strike } from "../world/places.js";
import { rewind } from "./lib/ereignisse.js";
import { probe } from "./lib/probe.js";

probe("Lampenlicht", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player({ name: "Nachtwache", mode: "Creative" }), time = world.getAbsoluteTime();
  const set = (id, x, y, z) => dimension.setBlockType({ x: at.x + x, y: at.y + y, z: at.z + z }, id), cell = (x, y, z) => ({ x: at.x + x + 0.5, y: at.y + y, z: at.z + z + 0.5 });
  const fill = (from, to, id) => dimension.runCommand(`fill ${from.map((n, i) => n + [at.x, at.y, at.z][i]).join(" ")} ${to.map((n, i) => n + [at.x, at.y, at.z][i]).join(" ")} ${id}`);
  world.setTimeOfDay(18000);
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

  // Im Dorf geht, wer im Schein erscheint; wer im Dunkeln erscheint, bleibt – und neben einem Spieler wurde er gerufen
  me.teleport(cell(-15, 0, 15));
  const spawn = (id, x) => dimension.spawnEntity(id, cell(x, 0, -12));
  const visit = async (id, natural) => {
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
  equal(await visit("minecraft:zombie"), "true,true", "außerhalb der Dörfer gelten Bedrocks Regeln");
  enter("overworld", 0, 0, { k: "village_timber", v: 0, p: [at.x + 10, at.y, at.z], s: 3 });
  try {
    equal(await visit("minecraft:zombie"), "false,true", "Zombie im Dorf");
    equal(await visit("minecraft:slime"), "true,true", "Schleime kommen auch in Java im Licht");
    equal(await visit("kingdomsatwar:bandit"), "true,true", "Banditen, die ein Script setzt");
    equal(await visit("kingdomsatwar:bandit", true), "false,true", "Banditen, die von selbst kommen");
    me.teleport(cell(4, 0, -12));
    await wait(5);
    equal(await visit("minecraft:zombie"), "true,true", "neben einem Spieler");
  } finally {
    strike("overworld", 0, 0);
    set("minecraft:air", 15, 0, 1);
    set("minecraft:air", -14, 0, 0);
    await rewind(time, wait);
  }
}, { seconds: 90 });
