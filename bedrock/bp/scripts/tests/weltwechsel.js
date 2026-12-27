// Wer in eine andere Welt versetzt wird, behält seinen Verstand: ein Tier der Mod, ein zahmer Drache, ein Soldat (auch zu Pferd), ein Bewohner mit eigenem Kopf. Bis 1.0.11 vergaßen ihn
// alle Verzeichnisse im selben Tick (core/moved.js) – der Drache stand nach dem Tor reglos da.
import { system, world } from "@minecraft/server";
import { creatures } from "../companions/creatures.js";
import { bond } from "../companions/bond.js";
import { all } from "../core/kinds.js";
import { HORSE } from "../war/army/steed.js";
import { bodyOfMan, dismiss, fetch, raise } from "../war/army/men.js";
import { withLoaded } from "../world/load.js";
import { stage } from "./lib/boss.js";
import { probe } from "./lib/probe.js";

probe("Weltwechsel", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player(), nether = world.getDimension("minecraft:nether"), made = [];
  await withLoaded(nether, { x0: 384, z0: 384, x1: 416, z1: 416 }, async () => {
    const there = (await stage(nether, { x: 400, y: 60, z: 400, size: 12 })).at;
    try {
      const spawn = (id, x) => (made.push(dimension.spawnEntity(id, { x: at.x + x, y: at.y, z: at.z + 4 })), made.at(-1));
      const goose = spawn("kingdomsatwar:goose", -4), dragon = spawn("kingdomsatwar:fire_dragon", 4);
      await wait(10);
      bond(dragon, me);
      const { me: foot } = raise(me, "swordsman", dimension, { x: at.x - 7, y: at.y, z: at.z }), { me: rider } = raise(me, "lancer", dimension, { x: at.x, y: at.y, z: at.z - 6 });
      for (let i = 0; i < 40 && !bodyOfMan(rider)?.mount?.isValid; i++) await wait(5);
      if (!ok(bodyOfMan(foot) && bodyOfMan(rider)?.mount?.isValid, "ein Schwertkämpfer und ein Lanzenreiter im Sattel")) return;
      goose.teleport(there, { dimension: nether });
      dragon.teleport({ ...there, x: there.x + 6 }, { dimension: nether });
      fetch(foot, nether, { ...there, x: there.x - 5 });
      fetch(rider, nether, { ...there, z: there.z - 6 });
      await wait(10);
      for (const [name, pet] of [["Gans", goose], ["Drache", dragon]]) {
        ok(pet.isValid && pet.dimension.id === nether.id, `${name}: ist drüben`);
        ok(all(pet.typeId).some(e => e.id === pet.id), `${name}: steht noch im Verzeichnis und bekommt seinen Takt`);
      }
      ok([...creatures()].some(s => s.id === goose.id), "Gans: hat wieder einen Merkzettel");
      ok(bodyOfMan(foot)?.entity.dimension.id === nether.id, "Schwertkämpfer: drüben und bei Verstand");
      for (let i = 0; i < 30 && !bodyOfMan(rider)?.mount?.isValid; i++) await wait(5);
      ok(bodyOfMan(rider)?.entity.dimension.id === nether.id, "Lanzenreiter: drüben und bei Verstand");
      ok(bodyOfMan(rider)?.mount?.isValid, "Lanzenreiter: sitzt wieder auf seinem Ross");
      ok(nether.getEntities({ type: HORSE }).length === 1 && !dimension.getEntities({ type: HORSE }).length, `ein Ross, und es ist drüben (${nether.getEntities({ type: HORSE }).length} dort, ${dimension.getEntities({ type: HORSE }).length} daheim)`);
      for (const man of [foot, rider]) dismiss(man);
    } finally {
      for (const e of [...made, ...nether.getEntities({ type: HORSE }), ...dimension.getEntities({ type: HORSE })]) if (e.isValid) e.remove();
      await system.waitTicks(2);
    }
  }, "probe");
}, { seconds: 90 });
