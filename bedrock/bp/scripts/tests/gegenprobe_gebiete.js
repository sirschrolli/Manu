// Mehr als 300 Chunks bekommt ein Paket nicht. Auch wenn viele Herren zugleich daheim sind (Realm), bleibt genug für die, die gerade reisen, kämpfen oder
// in einen Dungeon wollen; und was eine Siedlung freigibt, bekommt die nächste.
import { system, world } from "@minecraft/server";
import { addTown, removeTown } from "../town/state.js";
import { cover } from "../town/areas.js";
import { withLoaded } from "../world/load.js";
import { probe } from "./lib/probe.js";

const RESERVE = 100;
probe("Gegenprobe Gebiete: viele Siedlungen", async ({ ok, equal, player, dimension, at, wait }) => {
  const manager = world.tickingAreaManager, towns = [], nether = world.getDimension("nether"), lords = [];
  const areaOf = town => `kaw_town_${town.id}`, held = () => towns.filter(town => manager.hasTickingArea(areaOf(town))).length;
  /** Ein Banner steht, sobald das Land dort geladen ist (sonst gälte die Siedlung bald als verlassen). */
  const plant = () => {
    for (const { banner: [x, y, z] } of towns) {
      const block = dimension.getBlock({ x, y, z });
      if (block && block.typeId !== "kingdomsatwar:town_banner") block.setType("kingdomsatwar:town_banner");
    }
  };
  // (der Bauhof darf erst fertig werden)
  for (let i = 0; i < 120 && manager.chunkCount > 20; i++) await wait(10);
  try {
    // drei Herren, weit voneinander, jeder zwischen vieren seiner Siedlungen: Zusammen bräuchten sie rund 270 Chunks
    for (let k = 0; k < 3; k++) {
      const { me } = await player({ name: `Herr${k + 1}` }), home = { x: at.x + 700 + k * 400, y: 250, z: at.z + 700 };
      lords.push(me);
      me.addEffect("slow_falling", 20000, { showParticles: false });
      me.addEffect("resistance", 20000, { amplifier: 4, showParticles: false });
      me.teleport(home);
      for (const [dx, dz] of [[48, 0], [-48, 0], [0, 48], [0, -48]]) towns.push(addTown({ owner: me.id, ownerName: me.name, name: `Ort ${towns.length}`, dim: dimension.id, banner: [home.x + dx, 220, home.z + dz] }));
    }
    // (baut der Bauhof gerade in der Nähe, müssen sie einen Augenblick warten; im Spiel fragen Siedlungen laufend nach)
    for (let i = 0; i < 60 && held() < 6; i++) {
      towns.forEach(cover);
      await wait(20);
      plant();
    }
    const first = held(), free = manager.maxChunkCount - manager.chunkCount;
    console.warn(`[KAW] Gebiete: ${first} von 12 Siedlungen geladen, ${free} von ${manager.maxChunkCount} Chunks frei`);
    ok(first >= 6 && first < 12, `${first} von zwölf sind geladen`);
    ok(free >= RESERVE, `frei bleiben ${free} von ${manager.maxChunkCount} Chunks`);
    // wer jetzt durch ein Tor geht, kommt sofort an
    const from = system.currentTick;
    await withLoaded(nether, { x0: 3000, z0: 3000, x1: 3040, z1: 3040 }, () => undefined, "ankunft");
    ok(system.currentTick - from < 200, `die Ankunft dauert ${system.currentTick - from} Ticks`);
    // der erste Herr geht auf Reisen: Seine Siedlungen ruhen, die der anderen bekommen den Platz
    for (const town of towns) town.up = true;
    lords[0].teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
    lords.slice(1).forEach((me, k) => me.teleport({ x: at.x + 1100 + k * 400, y: 250, z: at.z + 700 }));
    await wait(3);
    for (let i = 0; i < 2; i++) towns.forEach(cover);
    for (let i = 0; i < 60 && towns.filter(town => town.owner !== lords[0].id && manager.hasTickingArea(areaOf(town))).length < 8; i++) {
      await wait(20);
      towns.forEach(cover);
    }
    const mine = town => town.owner === lords[0].id && manager.hasTickingArea(areaOf(town)), others = town => town.owner !== lords[0].id && manager.hasTickingArea(areaOf(town));
    await wait(5);
    equal([towns.filter(mine).length, towns.filter(others).length], [0, 8], "seine ruhen, die acht der anderen sind geladen");
    // (baut der Bauhof gerade etwas, weil die Herren in neuem Land stehen, zählt das nicht: Er lässt immer 48 Chunks frei und ist in Sekunden fertig)
    const site = manager.getAllTickingAreas().filter(area => /^kaw_(?:bau|ruine|vor)/.test(area.identifier)).reduce((sum, area) => sum + area.chunkCount, 0), left = manager.maxChunkCount - manager.chunkCount;
    ok(left >= 48 && left + site >= RESERVE, `frei bleiben danach ${left}, eine Baustelle hält ${site}`);
  } finally {
    const names = towns.map(areaOf);
    for (const town of towns) {
      const [x, y, z] = town.banner, block = dimension.isChunkLoaded({ x, y, z }) && dimension.getBlock({ x, y, z });
      if (block) block.setType("minecraft:air");
      removeTown(town.id);
    }
    await wait(110);
    equal(names.filter(name => manager.hasTickingArea(name)), [], "am Ende hält keine mehr etwas");
  }
}, { seconds: 120 });
