// Ein Lager ohne Häuser zieht weit fort: Der Herr bricht sein Banner ab, geht, und stellt es anderswo wieder auf („deine Leute ziehen mit um“). Am alten Platz ist da längst niemand mehr, und
// sein Land ist entladen. Trotzdem kommen alle nach, jeder einmal, und dort bleibt keiner zurück.
import { bodyOfPerson, citizensOf, spawnCitizen } from "../town/citizens.js";
import { found } from "../town/founding.js";
import { awake, today } from "../town/state.js";
import { withLoaded } from "../world/load.js";
import { probe } from "./lib/probe.js";
import { endTown, newTown, storage } from "./lib/siedlung.js";

const CITIZEN = "kingdomsatwar:citizen";

probe("siedlung_umzug", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player({ mode: "Creative", at: { x: at.x - 3.5, y: at.y, z: at.z + 0.5 } }), x = at.x + 1200, y = 150, z = at.z - 1200, land = { x0: x - 12, z0: z - 12, x1: x + 12, z1: z + 12 };
  const there = () => dimension.getEntities({ type: CITIZEN, location: { x, y, z }, maxDistance: 40 });
  let town;
  await withLoaded(dimension, land, async () => {
    dimension.runCommand(`fill ${x - 12} ${y - 1} ${z - 12} ${x + 12} ${y - 1} ${z + 12} stone`);
    town = newTown(me, dimension, { x, y, z }, "Wanderlager");
    storage(town, dimension, { x: x + 2, y, z }, [["bread", 32]]);
    for (const job of ["builder", "farmer"]) spawnCitizen(town, job).fed = today() + 1;
    await wait(230);
    equal([there().length, town.people.filter(p => p.at).length], [2, 2], "Leute im alten Lager, und die Siedlung weiß, wo sie stehen");
    dimension.setBlockType({ x, y: y + 1, z }, "minecraft:air");
    dimension.setBlockType({ x, y, z }, "minecraft:air");
  }, "probe");
  town.up = false;
  await wait(60);
  ok(!dimension.isChunkLoaded({ x, y, z }) && !town.people.some(bodyOfPerson), "Das alte Lager ist noch geladen");

  const spot = { x: at.x, y: at.y, z: at.z };
  dimension.setBlockType(spot, "kingdomsatwar:town_banner");
  equal(found(me, dimension, spot)?.id, town.id, "Es ist dieselbe Siedlung");
  ok(awake(town), "Das neue Banner ist nicht geladen");
  const here = () => dimension.getEntities({ type: CITIZEN, location: at, maxDistance: 24 });
  let k = 0;
  for (; k < 45 && here().length < 2; k++) await wait(20);
  equal([here().length, citizensOf(town).length, town.people.length], [2, 2, 2], `Leute am neuen Banner nach ${k} Sekunden (Wesen, Köpfe, im Buch)`);
  await wait(40);
  await withLoaded(dimension, land, async () => {
    await wait(60);
    equal([there().length, here().length], [0, 2], "Leute am alten und am neuen Platz");
    for (const one of there()) one.remove();
    dimension.runCommand(`fill ${x - 12} ${y - 1} ${z - 12} ${x + 12} ${y + 2} ${z + 12} air`);
  }, "probe");
  endTown(town);
}, { seconds: 110 });
