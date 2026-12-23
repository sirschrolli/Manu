// Die eigenen Welten: Land entsteht, bevor jemand ankommt; er steht sicher; das Nichts spuckt ihn wieder aus.
import { probe } from "./lib/probe.js";
import { system, world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { isFirm } from "../world/ground.js";
import { REALMS } from "../worlds/realms.js";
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
    for (let i = 0; i < 60 && ![[100, 0], [-100, 0], [0, 100], [0, -100]].every(([a, b]) => settled(realm, x + a, z + b)); i++) await wait(20);
    ok([[100, 0], [-100, 0], [0, 100], [0, -100]].every(([a, b]) => settled(realm, x + a, z + b)), `${realm.name}: nach einer Minute kein Land im Umkreis von 100 Blöcken`);
    console.warn(`[KAW] ${realm.name}: Umkreis fertig nach ${Date.now() - from} ms; Gegend ${ask("land", { dimension: realm.id, x, z, y })}; Dunst ${me.fogSettings.getStack()}; ${pace()}`);
    // ins Nichts
    me.teleport({ x: x + 3, y: realm.fall - 3, z });
    await wait(60);
    equal(me.dimension.id, realm.id, `${realm.name}: nach dem Sturz noch da`);
    ok(me.location.y > realm.fall + 5, `${realm.name}: nach dem Sturz auf Höhe ${me.location.y.toFixed(1)}`);
    ok(!me.dimension.getBlock({ x: me.location.x, y: me.location.y - 0.5, z: me.location.z })?.isAir, `${realm.name}: nach dem Sturz auf festem Grund`);
  }
  me.teleport({ x: 0.5, y: 120, z: 0.5 }, { dimension: world.getDimension("overworld") });
  await wait(30);
  equal(me.fogSettings.getStack().filter(f => f.includes("land_")).length, 0, "in der Oberwelt kein fremder Dunst");
}, { seconds: 420 });
