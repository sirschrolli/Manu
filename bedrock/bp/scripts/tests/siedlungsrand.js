// Der Siedlungsrand zum Bauplan in der Hand (town/edge.js, seit 1.0.14 wie Java 1.1.1): Er liegt rings um das Banner genau dort, wo die Siedlung aufhört, geht jede Stufe mit, wächst mit ihr
// und ist fort, sobald man den Plan weglegt.
import { blueprint } from "../town/blueprint.js";
import { spawnCitizen } from "../town/citizens.js";
import { spy } from "../town/edge.js";
import { spy as pen } from "../town/ink.js";
import { check } from "../town/sites.js";
import { contains, radius } from "../town/state.js";
import { stage } from "./lib/boss.js";
import { probe } from "./lib/probe.js";
import { endTown, newTown } from "./lib/siedlung.js";

probe("siedlungsrand", async ({ ok, equal, player, dimension, wait }) => {
  const at = { x: 1300, y: 120, z: 900 }, wide = 50, land = await stage(dimension, { ...at, size: wide });
  const { me } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z - 6.5 } }), { me: guest } = await player({ name: "Gast", at: { x: at.x + 3.5, y: at.y, z: at.z - 6.5 } });
  const ground = (x0, z0, x1, z1, y0, y1, id) => ok(dimension.runCommand(`fill ${at.x + x0} ${y0} ${at.z + z0} ${at.x + x1} ${y1} ${at.z + z1} ${id}`).successCount, `Gelände: ${id}`);
  // im Osten liegt das Land zwei Blöcke höher, im Süden steht ein Baum auf dem Rand, im Westen liegt Schnee
  ground(12, -wide, wide - 1, 11, at.y, at.y + 1, "stone");
  ground(-2, 31, 2, 34, at.y + 5, at.y + 6, "oak_leaves");
  ground(-wide, -8, -28, 8, at.y, at.y, "snow_layer");
  const town = newTown(me, dimension, { x: at.x, y: at.y, z: at.z });
  let seen = [];
  spy.strip = (who, from, to, tile) => seen.push({ who: who.name, from, to, tile });
  let names = [];
  pen.ink = (who, what, spot, text) => what === "label" && text.translate === "gui.kingdomsatwar.town.edge" && names.push({ who: who.name, spot, town: text.with.rawtext[0].text });
  const cx = at.x + 0.5, cz = at.z + 0.5, bag = me.getComponent("minecraft:inventory").container, far = p => Math.hypot(p.x - cx, p.z - cz);
  /** Was in den nächsten zwanzig Ticks gezeichnet wird: die Linie auf dem Boden, ihre Stufen und der Schleier. */
  const drawn = async () => {
    await wait(20 - 1);
    seen = [];
    await wait(21);
    const all = [...seen], flat = all.filter(s => s.tile === 1 && s.from.y === s.to.y), steps = all.filter(s => s.tile === 1 && s.from.y !== s.to.y);
    return { all, flat, steps, veil: all.filter(s => s.tile === 0), long: flat.reduce((sum, { from, to }) => sum + Math.hypot(to.x - from.x, to.z - from.z), 0) };
  };
  try {
    equal((await drawn()).all.length, 0, "Ohne Bauplan in der Hand ist ein Rand zu sehen");
    bag.setItem(0, blueprint("house", 8));
    guest.getComponent("minecraft:inventory").container.setItem(0, blueprint("house", 8));
    me.selectedSlotIndex = 0;
    guest.selectedSlotIndex = 0;
    await wait(120);
    const first = await drawn(), r = radius(town) + 0.5;
    console.warn(`[KAW] MESSUNG Siedlungsrand: ${first.flat.length} Stücke, ${first.steps.length} Stufen, ${first.long.toFixed(1)} Blöcke lang (Kreis ${(2 * Math.PI * r).toFixed(1)})`);
    equal([...new Set(first.all.map(s => s.who))], [me.name], "Nur der Herr der Siedlung sieht ihn, der Gast nicht");
    ok(Math.abs(first.long - 2 * Math.PI * r) < 3, `Der Kreis schließt sich nicht: ${first.long.toFixed(1)} von ${(2 * Math.PI * r).toFixed(1)} Blöcken`);
    const off = first.flat.flatMap(({ from, to }) => [from, to]).filter(p => Math.abs(far(p) - r) > 0.12);
    equal(off.length, 0, `Punkte neben dem Kreis: ${off.slice(0, 3).map(p => far(p).toFixed(2))}`);
    // wessen Rand es ist, steht dort, wo er ihm am nächsten ist: über dem Boden, genau auf dem Kreis
    ok(names.length > 0 && names.every(n => n.who === me.name && n.town === town.name && Math.abs(far(n.spot) - r) < 0.05 && Math.abs(n.spot.y - at.y - 2.2) < 0.01),
      `Schrift am Rand: ${names.length}, ${JSON.stringify(names[0])}`);
    // auf dem Boden, zwei Blöcke höher auf der Stufe, unter dem Laub hindurch, auf dem Schnee
    const height = p => {
      const x = Math.floor(p.x) - at.x, z = Math.floor(p.z) - at.z;
      return x >= 12 && z <= 11 ? 2 : x <= -28 && Math.abs(z) <= 8 ? 0.125 : 0;
    };
    const wrong = first.flat.filter(({ from, to }) => Math.abs(from.y - 0.1 - at.y - height({ x: (from.x + to.x) / 2, z: (from.z + to.z) / 2 })) > 0.01);
    equal(wrong.length, 0, `Stücke auf falscher Höhe: ${JSON.stringify(wrong.slice(0, 2))}`);
    equal(first.steps.length, 4, "Stufen: hinauf, hinab, auf den Schnee, vom Schnee");
    equal(first.veil.length, first.flat.length, "Schleier über jedem Stück");
    // genau dort, wo es nicht mehr weitergeht: Die Säule innen gehört dazu, die außen nicht
    let edges = 0;
    for (const { from, to } of first.flat) {
      const x = (from.x + to.x) / 2 - cx, z = (from.z + to.z) / 2 - cz, l = Math.hypot(x, z), spot = d => ({ x: cx + x / l * (l + d), y: at.y, z: cz + z / l * (l + d) });
      // (eine Säule schräg zum Kreis liegt mit ihrer Mitte bis zu sieben Zehntel daneben)
      if (contains(town, dimension.id, spot(-1.25)) && !contains(town, dimension.id, spot(1.25))) edges++;
    }
    equal(edges, first.flat.length, "Der Rand verläuft woanders als die Siedlung");
    const house = (x, z) => check(town, { type: "house", d: 8, r: 0, at: [at.x + x, at.y, at.z + z] }, dimension, { quick: true });
    ok(house(0, 18) !== "outside" && house(0, 34) === "outside", `Häuser: ${house(0, 18)}, ${house(0, 34)}`);
    // sie wächst, und der Rand rückt hinaus
    for (let i = 0; i < 4; i++) spawnCitizen(town, "builder");
    await wait(160);
    const grown = await drawn(), wider = radius(town) + 0.5;
    ok(wider > r && grown.flat.length > 0 && grown.flat.every(({ from }) => Math.abs(far(from) - wider) < 0.12), `Nach vier Bürgern: ${wider}, gezeichnet bei ${grown.flat[0] && far(grown.flat[0].from).toFixed(1)}`);
    bag.setItem(0, undefined);
    await wait(10);
    equal((await drawn()).all.length, 0, "Er bleibt stehen, obwohl der Plan fort ist");
  } finally {
    spy.strip = pen.ink = undefined;
    endTown(town);
    ground(12, -wide, wide - 1, 11, at.y, at.y + 1, "air");
    ground(-wide, -8, -28, 8, at.y, at.y, "air");
    ground(-2, 31, 2, 34, at.y + 5, at.y + 6, "air");
    land.clean();
  }
}, { seconds: 90 });
