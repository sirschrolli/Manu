// Arbeiten sie wirklich? Bauer, Holzfäller, Bergmann und Schmied in fertigen Gebäuden, eine Minute lang – und kommt abends alles ins Lager?
import { world } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { endTown, newTown, raise, storage } from "./lib/siedlung.js";
import { today } from "../town/state.js";
import { bodyOfPerson, citizensOf, spawnCitizen } from "../town/citizens.js";
import { cropsOf, withAge } from "../town/jobs/farmer.js";
import { grow } from "../town/jobs/lumberjack.js";
import { bagCount } from "../town/jobs/goods.js";
import { containerAt, countItem, houseChest } from "../town/storage.js";
import { tally } from "../core/walk.js";

const names = town => citizensOf(town).map(b => `${b.me.job}: ${b.doing} trägt ${bagCount(b.me)} ${b.idle ?? ""}`).join(" | ");

probe("town_jobs", async ({ ok, player, dimension, at, wait }) => {
  world.setTimeOfDay(1000);
  const { me } = await player({ mode: "Creative", at: { x: at.x + 0.5, y: at.y + 9, z: at.z + 0.5 } });
  const town = newTown(me, dimension, { x: at.x, y: at.y, z: at.z });
  storage(town, dimension, { x: at.x + 2, y: at.y, z: at.z }, [["raw_iron", 12], ["coal", 6], ["bread", 32]]);
  const field = await raise(town, { type: "field", d: 0, r: 0, at: [at.x - 9, at.y, at.z + 9] }, wait);
  const smithy = await raise(town, { type: "smithy", d: 1, r: 0, at: [at.x + 5, at.y, at.z - 10] }, wait);
  const hut = await raise(town, { type: "lumber_hut", d: 1, r: 0, at: [at.x + 9, at.y, at.z + 8] }, wait);
  const mine = await raise(town, { type: "mine", d: 1, r: 0, at: [at.x - 9, at.y, at.z - 9] }, wait);
  if (!ok(field && smithy && hut && mine && town.buildings.length === 4, `Gebäude stehen nicht: ${town.buildings.map(b => b.type)}`)) return;
  // reifes Feld, ein Baum
  for (const c of cropsOf(field)) {
    const block = dimension.getBlock(c);
    if (block.typeId === c.piece.id) block.setPermutation(withAge(block.permutation, 7));
  }
  const tree = { x: at.x + 1, y: at.y, z: at.z + 9 };
  dimension.getBlock({ ...tree, y: at.y - 1 }).setType("minecraft:grass_block");
  ok(grow(dimension, tree, "minecraft:oak_sapling"), "Der Setzling wächst nicht");
  const crew = Object.fromEntries(["farmer", "lumberjack", "miner", "smith"].map(id => [id, spawnCitizen(town, id)]));
  ok(Object.values(crew).every(p => p?.work), "Nicht jeder hat seine Werkstatt");
  for (const p of Object.values(crew)) p.fed = today();
  let deepest = Infinity;                                                 // (gerade beim Abliefern steht der Bergmann oben)
  for (let i = 0; i < 3; i++) {
    for (let k = 0; k < 15; k++) await wait(20), deepest = Math.min(deepest, bodyOfPerson(crew.miner)?.entity.location.y ?? Infinity);
    console.warn(`[KAW] ${names(town)}`);
  }
  const chestOf = (p, b) => bagCount(p) + (() => {
    const box = houseChest(town, b) && containerAt(dimension, houseChest(town, b));
    let n = 0;
    for (let i = 0; box && i < box.size; i++) n += box.getItem(i)?.amount ?? 0;
    return n;
  })();
  const farmed = chestOf(crew.farmer, field), cut = chestOf(crew.lumberjack, hut), dug = chestOf(crew.miner, mine);
  console.warn(`[KAW] nach 45 s: Bauer ${farmed}, Holz ${cut} (Baum ${dimension.getBlock(tree).typeId}), Bergmann ${dug} bei y ${bodyOfPerson(crew.miner)?.entity.location.y - at.y}, Eisen ${countItem(town, "minecraft:iron_ingot")}, Werkzeug ${town.life.toolsDay}`);
  ok(farmed >= 12, `Der Bauer hat in 45 s nur ${farmed} Stück geerntet`);
  // (manche Eiche wächst mit einem Dutzend Stämmen: Die braucht länger)
  ok(cut >= 4 && (cut >= 8 || dimension.getBlock(tree).typeId !== "minecraft:oak_log"), `Der Holzfäller hat nur ${cut} Stämme`);
  ok(dug >= 3 && deepest < at.y - 5, `Der Bergmann hat nur ${dug} Funde und war nicht tiefer als ${(deepest - at.y).toFixed(1)}`);
  ok(town.life.toolsDay === today(), "Der Schmied hat kein Werkzeug gemacht");
  let trampled = 0;
  for (const c of cropsOf(field)) if (dimension.getBlock({ x: c.x, y: c.y - 1, z: c.z }).typeId !== "minecraft:farmland") trampled++;
  ok(!trampled, `${trampled} Stücke Feld zertreten`);
  // Abend: alles ins Lager
  world.setTimeOfDay(8150);
  const harvest = () => ["wheat", "carrot", "potato", "beetroot"].some(id => countItem(town, `minecraft:${id}`) > 0);
  for (let i = 0; i < 40 && !(countItem(town, "minecraft:oak_log") >= 4 && harvest()); i++) await wait(20);
  console.warn(`[KAW] Abend: ${names(town)} ${JSON.stringify(tally)}`);
  ok(countItem(town, "minecraft:oak_log") >= 4, `Vom Holz liegen abends ${countItem(town, "minecraft:oak_log")} im Lager`);
  ok(harvest(), "Die Ernte ist abends nicht im Lager");
  endTown(town);
}, { seconds: 90 });
