// Die eigenen Welten: Land entsteht, bevor jemand ankommt; er steht sicher; das Nichts spuckt ihn wieder aus.
import { probe } from "./lib/probe.js";
import { system, world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { isFirm } from "../world/ground.js";
import { withLoaded } from "../world/load.js";
import { REALMS } from "../worlds/realms.js";
import { travelling } from "../worlds/arrive.js";
import { settled } from "../worlds/settle.js";

const steps = [];
let last = 0;
system.runInterval(() => {
  const now = Date.now();
  if (last) steps.push(now - last);
  last = now;
}, 1);
const pace = () => {
  const late = steps.filter(s => s > 60).length, most = Math.max(0, ...steps), n = steps.length;
  steps.length = 0;
  return `${n} Ticks, längster ${most} ms, ${late} über 60 ms`;
};

probe("Eigene Welten", async ({ ok, equal, player, wait }) => {
  const { me } = await player({ mode: "Survival" });
  me.addEffect("resistance", 20000, { amplifier: 4 });
  for (const realm of REALMS) {
    pace();
    const from = Date.now();
    await ask("travel", { player: me, to: realm.id, at: { x: 40, y: 90, z: 40 } });
    const took = Date.now() - from, { x, y, z } = me.location;
    console.warn(`[KAW] ${realm.name}: angekommen nach ${took} ms bei ${x.toFixed(1)} ${y.toFixed(1)} ${z.toFixed(1)}; ${pace()}`);
    equal(me.dimension.id, realm.id, `${realm.name}: Ankunft`);
    const below = me.dimension.getBlock({ x, y: y - 0.5, z }), here = me.dimension.getBlock({ x, y: y + 0.1, z });
    ok(below && !below.isAir && !below.isLiquid, `${realm.name}: steht auf ${below?.typeId}`);
    ok(here && !isFirm(here), `${realm.name}: steckt in ${here?.typeId}`);
    ok(settled(realm, x, z), `${realm.name}: Land unter den Füßen ist fertig`);
    ok(ask("land", { dimension: realm.id, x, z, y }), `${realm.name}: Gegend unbekannt`);
    if (realm.deep) ok(ask("land", { dimension: realm.id, x, z, y: realm.deep - 5 }) === realm.lands[realm.depths] && ask("land", { dimension: realm.id, x, z, y: realm.deep + 5 }) !== realm.lands[realm.depths], `${realm.name}: tief unten liegt keine eigene Gegend`);
    for (let i = 0; i < 90 && ![[100, 0], [-100, 0], [0, 100], [0, -100]].every(([a, b]) => settled(realm, x + a, z + b)); i++) await wait(20);
    ok([[100, 0], [-100, 0], [0, 100], [0, -100]].every(([a, b]) => settled(realm, x + a, z + b)), `${realm.name}: nach anderthalb Minuten kein Land im Umkreis von 100 Blöcken`);
    console.warn(`[KAW] ${realm.name}: Umkreis fertig nach ${Date.now() - from} ms; Gegend ${ask("land", { dimension: realm.id, x, z, y })}; Dunst ${me.fogSettings.getStack()}; ${pace()}`);
    // ins Nichts (jeder Sturz kostet acht Herzhälften)
    const health = me.getComponent("minecraft:health"), before = health.currentValue;
    health.resetToMaxValue();
    me.teleport({ x: x + 3, y: realm.fall - 3, z });
    await wait(60);
    equal(me.dimension.id, realm.id, `${realm.name}: nach dem Sturz noch da`);
    ok(me.location.y > realm.fall + 5, `${realm.name}: nach dem Sturz auf Höhe ${me.location.y.toFixed(1)} (Leben ${before} -> ${health.currentValue}, unterwegs ${travelling(me)})`);
    const { x: ex, y: ey, z: ez } = me.location;
    await withLoaded(me.dimension, { x0: ex - 16, z0: ez - 16, x1: ex + 16, z1: ez + 16 }, () => {
      const under = me.dimension.getBlock({ x: ex, y: ey - 0.5, z: ez });
      ok(isFirm(under), `${realm.name}: steht nach dem Sturz auf ${under?.typeId}`);
    }, "probe");
  }
  me.teleport({ x: 0.5, y: 120, z: 0.5 }, { dimension: world.getDimension("overworld") });
  await wait(30);
  equal(me.fogSettings.getStack().filter(f => f.includes("land_")).length, 0, "in der Oberwelt kein fremder Dunst");
}, { seconds: 420 });

// Wer im Boot übers Urmeer fährt (acht Blöcke je Sekunde) oder durch den Wald rennt, hat immer Land vor sich
probe("Unterwegs in den eigenen Welten", async ({ ok, player, wait }) => {
  for (const [name, speed] of [["urmeer", 8], ["fae", 6], ["shadow", 6]]) {
    const { me } = await player({ mode: "Creative" }), realm = REALMS.find(r => r.name === name);
    await ask("travel", { player: me, to: realm.id, at: { x: -900, y: 90, z: 900 } });
    // (niemand hat gleich bei der Ankunft ein Boot unter sich: eine halbe Minute sieht er sich um)
    await wait(600);
    let { x, z } = me.location, least = 999, lost = 0;
    pace();
    for (let t = 0; t < 100; t++) {
      x += speed / 2;
      me.teleport({ x, y: 140, z });
      if (!settled(realm, x, z)) lost++;
      let free = 0;
      while (free < 150 && settled(realm, x + free, z)) free += 8;
      if (t > 4) least = Math.min(least, free);
      await wait(10);
    }
    console.warn(`[KAW] ${name}: ${speed} Blöcke je Sekunde, 50 Sekunden lang: mindestens ${least} Blöcke Land voraus, ${lost}-mal keins; ${pace()}`);
    ok(!lost, `${name}: ${lost}-mal ohne Land unterwegs`);
  }
}, { seconds: 400 });
