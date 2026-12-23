// Die Ereignisse an echten Bauwerken: Basislager der Expedition, Zelt der Wahrsagerin, Geisterdorf, Vulkan, Dörfer im Fest, Vampirdorf. Der Spieler reist zu
// jedem hin, es entsteht wie in einer richtigen Welt, und dort muss alles an seinem Platz sein (einige Minuten).
// Läuft nur, wenn man sie nennt: --proben ereignisse_bauwerke
import { BlockVolume, world } from "@minecraft/server";
import { TAROT } from "../../data/events.js";
import { NOTE, trail } from "../../events/expedition/index.js";
import { levelOf, ring } from "../../events/festival.js";
import { nameOf, TELLER } from "../../events/fortune.js";
import { begin, GHOST, ROLES, rung } from "../../events/ghosts.js";
import { bookAt } from "../../events/lectern.js";
import { idAt, isAir, isFirm, surface } from "../../events/land.js";
import { occupiedBy } from "../../events/vampire/coffin.js";
import { setVampireMode, vampireMode } from "../../events/vampire/state.js";
import { bomb, callEruption, eruptions, nearestCrater } from "../../events/volcano.js";
import { withLoaded } from "../../world/load.js";
import { nearest } from "../../world/plan.js";
import { PEOPLED, placesNear } from "../../world/places.js";
import { clock } from "../lib/ereignisse.js";
import { probe } from "../lib/probe.js";

const say = text => console.warn(`[KAW] Bauwerke: ${text}`);
/** Reist zum nächsten Bauwerk dieser Art, wartet, bis es steht und bewohnt ist, und sieht nach: `look(place)`. */
async function visit(kind, me, wait, look) {
  const start = Date.now();
  let place;
  // (passt es dort doch nicht hin, entsteht es woanders: dann noch einmal fragen)
  for (let go = 0; go < 3 && !place; go++) {
    const goal = await nearest(kind, me.dimension, { x: me.location.x + go * 900, y: 0, z: me.location.z }, { within: go ? 700 : 6000 });
    if (!goal) continue;
    me.teleport({ x: goal.x + 0.5, y: 220, z: goal.z + 0.5 });
    for (let i = 0; i < 60 && !place; i++) {
      await wait(10);
      place = placesNear(me.dimension, { x: goal.x, y: 0, z: goal.z }, 400, kind)[0];
    }
    if (!place) say(`${kind}: entsteht nicht bei ${goal.x} ${goal.z}`);
  }
  if (!place) return undefined;
  const seconds = ((Date.now() - start) / 1000).toFixed(1);
  // (die Welt hält das ganze Bauwerk im Gang, auch wo der Spieler nicht hinreicht)
  return withLoaded(me.dimension, place.box, async () => {
    me.teleport({ x: place.x + 0.5, y: place.y + 45, z: place.z + 0.5 });
    for (let i = 0; i < 60 && place.entry.s !== PEOPLED; i++) await wait(5);
    await wait(20);
    say(`${place.spec.name} bei ${place.x} ${place.y} ${place.z} stand nach ${seconds} s, bewohnt: ${place.entry.s === PEOPLED}`);
    await look(place);
    return place;
  }, "ereignisse_probe");
}
const find = (place, type) => {
  const { x0, y0, z0, x1, y1, z1 } = place.box, out = [];
  // (höchstens 32768 Blöcke auf einmal)
  for (let x = x0; x <= x1; x += 24) for (let z = z0; z <= z1; z += 24) {
    const volume = new BlockVolume({ x, y: y0, z }, { x: Math.min(x1, x + 23), y: y1, z: Math.min(z1, z + 23) });
    out.push(...place.dimension.getBlocks(volume, { includeTypes: [type] }, true).getBlockLocationIterator());
  }
  return out;
};
const book = (place, pages) => {
  const pult = find(place, "minecraft:lectern").map(at => bookAt(place.dimension, at)).filter(Boolean);
  return [pult.length, pult[0]?.pages.length].join() === [1, pages].join() || `${pult.length} Bücher, ${pult[0]?.pages.length} Seiten, Pulte: ${find(place, "minecraft:lectern").length}`;
};

probe("Ereignisse an Bauwerken", async ({ ok, equal, player, dimension, wait }) => {
  const { me } = await player({ mode: "Creative" }), before = world.getAbsoluteTime(), mode = vampireMode();
  await clock(6000, wait);

  const here = async (kind, look) => ok(await visit(kind, me, wait, look), `${kind} fehlt`);
  await here("expedition", async camp => {
    const papers = find(camp, "minecraft:chest").flatMap(at => {
      const chest = dimension.getBlock(at).getComponent("minecraft:inventory").container;
      return [...Array(chest.size).keys()].map(slot => chest.getItem(slot)).filter(stack => stack?.typeId === NOTE);
    });
    equal([papers.length, papers[0]?.getDynamicProperty("kaw:leg")], [1, 1], "Aldrics Blatt liegt in der Truhe");
    ok(trail(papers[0]?.getDynamicProperty("kaw:trail"))?.camps.length === 1, "die Spur beginnt hier");
    equal(book(camp, 2), true, "Aldrics Tagebuch auf dem Pult");
  });

  await here("fortune_tent", async tent => {
    const tellers = dimension.getEntities({ type: TELLER, location: tent, maxDistance: 30 });
    equal(tellers.length, 1, "eine Wahrsagerin");
    say(`sie heißt ${JSON.stringify(nameOf(tellers[0]))}, steht bei ${Object.values(tellers[0].location).map(v => v.toFixed(1))}, auf ${idAt(dimension, { ...tellers[0].location, y: tellers[0].location.y - 0.5 })}`);
    ok(isAir(idAt(dimension, { ...tellers[0].location, y: tellers[0].location.y + 1 })), "ihr Kopf steckt fest");
    equal(find(tent, "kingdomsatwar:crystal_ball").length, 1, "ihre Kristallkugel");
    equal(book(tent, 1 + TAROT.length), true, "das Buch der Karten");
  });

  await here("ghost_village", async mist => {
    const ghosts = dimension.getEntities({ type: GHOST, location: mist, maxDistance: 60 });
    equal(ghosts.map(g => g.getProperty("kingdomsatwar:look")).sort(), ROLES.map((_, i) => i), "fünf Geister, jeder ein anderer");
    const bells = find(mist, "minecraft:bell");
    ok(bells.length >= 1, "keine Glocke");
    ok(ghosts.every(g => Math.hypot(g.location.x - bells[0]?.x, g.location.y - bells[0]?.y, g.location.z - bells[0]?.z) < 48), "ein Geist hört die Glocke nicht");
    await clock(18000, wait);
    me.teleport({ x: mist.x + 0.5, y: mist.y + 14, z: mist.z + 0.5 });
    await wait(15);
    equal(ghosts.map(g => g.getProperty("kingdomsatwar:shown")), [1, 1, 1, 1, 1], "nachts gehen sie um");
    equal([ghosts.every(g => begin(g, me)), rung(dimension, bells[0] ?? mist)], [true, false], "sie erzählen; zu früh geläutet");
    say(`Geister stehen auf ${ghosts.map(g => idAt(dimension, { ...g.location, y: g.location.y - 0.5 }).replace("minecraft:", ""))}`);
    await clock(6000, wait);
  });

  await here("volcano", async volcano => {
    for (let i = 0; i < 25 && !nearestCrater(me.location); i++) await wait(10);
    const crater = nearestCrater(me.location);
    if (ok(crater, "kein Krater bekannt")) {
      const column = [6, 5, 4, 3, 2, 1, 0, -1, -2].map(dy => idAt(dimension, { ...crater, y: crater.y + dy }).replace(/^.*:/, ""));
      say(`Krater von oben: ${column}`);
      ok(column.slice(0, 5).every(id => /air|lava/.test(id)) && column.slice(4).some(id => /lava|magma|glowing/.test(id)), `der Krater liegt nicht auf dieser Höhe: ${column}`);
      callEruption(crater, 420);
      await wait(20);
      equal(eruptions().length, 1, "er bricht aus");
      ok(bomb(dimension, crater, { x: crater.x + 25, y: volcano.y, z: crater.z + 10 }) > 30, "keine Bombe");
      callEruption(crater, 2396);
      await wait(20);
      equal(eruptions().length, 0, "und beruhigt sich");
    }
  });

  // Dorfplätze: Haben Masten und Wimpel überall Platz?
  for (const kind of ["village_timber", "village_nordic", "village_clay", "village_stilt"]) {
    await here(kind, async village => {
      const y = levelOf(dimension, { x: village.x, y: village.y + 1, z: village.z }), start = Date.now(), plan = ring(dimension, { x: village.x, y, z: village.z });
      say(`${kind}: ${plan?.poles.length ?? 0} Masten, ${plan?.chains.length ?? 0} Ketten (${Date.now() - start} ms); der Platz liegt ${y - village.y - 1} Blöcke höher als das Dorf`);
      if (!ok((plan?.poles.length ?? 0) >= 3 && plan.chains.length >= 2, `${kind}: kein Platz für das Fest`)) {
        // wie hoch liegt der Boden um die Mitte (0: auf Höhe des Platzes)?
        for (let z = -9; z <= 9; z += 3) say([...Array(7).keys()].map(i => { const land = surface(dimension, village.x - 9 + i * 3, village.z + z); return land ? `${land.y - village.y - 1}:${land.ground.replace(/^.*:/, "").slice(0, 12)}` : "?"; }).join("  "));
      }
      ok(!plan || plan.poles.every(p => isFirm(dimension.getBlock({ ...p, y: p.y - 1 }))), `${kind}: ein Mast schwebt`);
    });
  }

  setVampireMode(true);
  await here("village_vampire", async dark => {
    const folk = dimension.getEntities({ type: "kingdomsatwar:villager", location: dark, maxDistance: 80 });
    ok(folk.length > 3 && folk.every(v => v.hasTag("kaw_vampire") && v.getProperty("kingdomsatwar:vampire") === 1), `Vampirdorf: ${folk.filter(v => v.hasTag("kaw_vampire")).length} von ${folk.length} sind Vampire`);
    const names = folk.map(v => v.nameTag);
    say(`${dark.data.name}: ${names.join(", ")}`);
    ok(new Set(names).size === names.length && !names.some(name => /Heinrich|Wilhelm|Elisabeth$|Matthis|Balthasar/.test(name)), "Namen der Nacht");
    // am Tag liegen sie in ihren Särgen, und die Deckel sind zu
    const coffins = find(dark, "kingdomsatwar:coffin"), shut = () => coffins.filter(at => dimension.getBlock(at)?.permutation.getState("kaw:occupied")).length / 2;
    await clock(4000, wait);
    for (let i = 0; i < 60 && shut() < 3; i++) await wait(10);
    say(`Vampirdorf: ${folk.length} Bewohner, ${coffins.length / 2} Särge, davon ${shut()} zu; es schlafen ${[...occupiedBy.values()].map(name => (typeof name === "string" ? name : JSON.stringify(name)))}`);
    ok(shut() >= 3, "am Tag schläft dort niemand im Sarg");
  });
  setVampireMode(mode);
  world.setAbsoluteTime(before);
}, { seconds: 520 });
