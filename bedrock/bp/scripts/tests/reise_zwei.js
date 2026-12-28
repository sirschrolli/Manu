// Zu zweit durch jedes Tor: Beide treten im selben Augenblick in den Schleier. Wann haben sie drüben Boden unter den Füßen, wie weit stehen sie auseinander,
// entsteht nur ein Gegentor, und kommen sie so auch wieder zurück? (docs/abdeckung/gegenprobe_welten.md)
import { system, world } from "@minecraft/server";
import { marked } from "../core/screen.js";
import { join } from "../core/text.js";
import { isFirm } from "../world/ground.js";
import { withLoaded } from "../world/load.js";
import { work } from "../world/pace.js";
import { allGates } from "../worlds/gates.js";
import { watchTravel } from "../worlds/arrive.js";
import { faeGate, rift, tideGate } from "../worlds/masonry.js";
import { probe } from "./lib/probe.js";

const OWN = "kingdomsatwar:", OVER = "minecraft:overworld";
const seconds = ticks => (ticks === undefined ? "nie" : `${(ticks / 20).toFixed(1)} s`);
const count = () => { const g = allGates(); return g.rifts.length + g.fae.length + g.tide.length + (g.shadow ? 1 : 0); };

/** Schickt alle zugleich in den Schleier bei `veil` und sieht zu, bis jeder drüben steht: je Reisendem { gone, stand, low, wet, hurt, at } */
async function step(list, veil, to, most = 2400) {
  const seen = list.map(({ me }) => ({ me, life: me.getComponent("minecraft:health").currentValue, low: 999, wet: 0, hurt: 0, cards: [] }));
  for (const { me } of list) me.teleport(veil);
  for (let t = 1; t <= most && !seen.every(s => s.stand !== undefined); t++) {
    await system.waitTicks(1);
    for (const s of seen) {
      const { me } = s;
      const card = marked(me, "kaw:titel");
      if (card && s.cards.at(-1) !== card) s.cards.push(card);
      if (me.dimension.id !== to) continue;
      s.gone ??= t;
      s.at ??= { ...me.location };
      const { x, y, z } = me.location, below = me.dimension.getBlock({ x, y: y - 0.3, z });
      s.low = Math.min(s.low, y);
      if (me.isInWater) s.wet++;
      if (s.stand === undefined && me.isOnGround && isFirm(below)) s.stand = t;
      s.hurt = Math.max(s.hurt, s.life - me.getComponent("minecraft:health").currentValue);
    }
  }
  return seen;
}
/** Nimmt das Spiel diesen Inhalt als Titel an? */
function shows(player, content) {
  try {
    player.onScreenDisplay.setTitle(join("kaw:probe", ...[content].flat()), { fadeInDuration: 0, stayDuration: 1, fadeOutDuration: 0 });
    return true;
  } catch {
    return false;
  }
}
const far = ([a, b]) => (a.at && b.at ? Math.hypot(a.at.x - b.at.x, a.at.y - b.at.y, a.at.z - b.at.z) : 999);

probe("Reise zu zweit", async ({ ok, player, dimension, at, wait }) => {
  const pair = [await player({ at: { x: at.x + 4.5, y: at.y, z: at.z + 4.5 } }), await player({ at: { x: at.x + 5.5, y: at.y, z: at.z + 4.5 } })];
  const base = { x: at.x, y: at.y, z: at.z }, veil = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, rows = [];
  const clear = () => {
    dimension.runCommand(`fill ${at.x - 6} ${at.y} ${at.z - 6} ${at.x + 6} ${at.y + 14} ${at.z + 6} air`);
    const book = allGates();                                  // (der Riss von eben steht noch im Buch)
    book.rifts = book.rifts.filter(r => r.d !== OVER || Math.hypot(r.at[0] - at.x, r.at[2] - at.z) > 20);
  };
  let marks = [];
  watchTravel((name, what) => what === "los" && !marks.length ? (marks = [[name, Date.now()]]) : marks[0]?.[0] === name && marks.push(`${what} ${((Date.now() - marks[0][1]) / 1000).toFixed(1)}`));
  const kept = JSON.stringify(allGates());
  const WAYS = [
    ["fae", `${OWN}fae_realm`, () => work(faeGate(dimension, base, "x", "minecraft:stone_bricks"), "Feentor"), 0],
    ["tide", `${OWN}urmeer`, () => work(tideGate(dimension, { ...base, y: base.y - 1 }, "x"), "Gezeitentor"), 0],
    ["void", `${OWN}the_void`, async () => (await work(rift(dimension, "void", base, "x"), "Riss"), allGates().rifts.push({ k: "void", d: OVER, at: [base.x, base.y, base.z], a: "x" })), 1],
    ["abyss", `${OWN}the_abyss`, async () => (await work(rift(dimension, "abyss", base, "x"), "Riss"), allGates().rifts.push({ k: "abyss", d: OVER, at: [base.x, base.y, base.z], a: "x" })), 1],
    ["shadow", `${OWN}shadow_world`, () => { for (let y = 0; y < 2; y++) dimension.setBlockType({ ...base, y: base.y + y }, `${OWN}shadow_portal`); }, 0],
  ];
  for (const [name, to, make] of WAYS) {
    clear();
    await wait(10);
    await make();
    await wait(12);
    for (const { me } of pair) me.teleport({ x: at.x + 4.5, y: at.y, z: at.z + 4.5 });
    await wait(12);
    marks = [];
    const before = count(), there = await step(pair, veil, to);
    console.warn(`[KAW] ${name} Abschnitte (s): ${marks.slice(1).join(", ")}`);
    const made = count() - before, apart = far(there), spot = there[0].at ?? { x: 0, y: 90, z: 0 };
    console.warn(`[KAW] ${name} hin: drüben nach ${there.map(s => seconds(s.gone))}, Boden nach ${there.map(s => seconds(s.stand))}, ${apart.toFixed(1)} Blöcke auseinander, neue Tore ${made}, Wasser ${there.map(s => s.wet)}, Schaden ${there.map(s => s.hurt)}, bei ${Object.values(spot).map(v => Math.round(v))}`);
    ok(there.every(s => s.stand !== undefined), `${name}: nicht beide haben drüben Boden`);
    ok(apart < 6, `${name}: ${apart.toFixed(0)} Blöcke auseinander`);
    ok(there.every(s => !s.hurt && !s.wet), `${name}: Schaden oder Wasser bei der Ankunft`);
    // (nach kaum mehr als einer Sekunde ist er schon da: Dann blitzt keine Tafel auf)
    ok(there.every(s => s.gone < 75 || s.cards.some(card => /kaw\.reise\.|dimension\.kingdomsatwar\./.test(JSON.stringify(card)) && shows(s.me, card))), `${name}: keine Reisetafel (${JSON.stringify(there[0].cards).slice(0, 200)})`);
    rows.push([name, made]);
    // zurück: ein paar Schritte vom Tor weg, dann wieder hinein
    const other = world.getDimension(to), box = { x0: spot.x - 24, z0: spot.z - 24, x1: spot.x + 24, z1: spot.z + 24 };
    await withLoaded(other, box, async () => {
      await wait(20);
      let back;
      for (let r = 0; r < 14 && !back; r++) for (let x = -r; x <= r && !back; x++) for (let z = -r; z <= r && !back; z++) for (let y = -3; y <= 3 && !back; y++) {
        if (Math.max(Math.abs(x), Math.abs(z)) !== r) continue;
        const b = other.getBlock({ x: Math.floor(spot.x) + x, y: Math.floor(spot.y) + y, z: Math.floor(spot.z) + z });
        if (b && /portal|tide_gate|_rift$/.test(b.typeId) && b.typeId.startsWith(OWN)) back = { x: b.x + 0.5, y: b.y, z: b.z + 0.5 };
      }
      if (!ok(back, `${name}: kein Schleier zurück in der Nähe`)) return;
      const home = await step(pair, back, OVER, 1200), away = far(home);
      console.warn(`[KAW] ${name} zurück: ${home.map(s => seconds(s.gone))}, Boden nach ${home.map(s => seconds(s.stand))}, ${away.toFixed(1)} Blöcke auseinander, ${home[0].at ? Math.hypot(home[0].at.x - veil.x, home[0].at.z - veil.z).toFixed(1) : "?"} vom Tor`);
      ok(home.every(s => s.stand !== undefined && !s.hurt), `${name}: Rückweg`);
      ok(away < 6, `${name} zurück: ${away.toFixed(0)} Blöcke auseinander`);
      if (name !== "shadow") ok(home[0].at && Math.hypot(home[0].at.x - veil.x, home[0].at.z - veil.z) < 6, `${name} zurück: nicht am eigenen Tor`);      // (das Schattentor führt immer ans Siegel)
      // noch einmal hin: Jetzt gibt es alles schon
      await wait(20);
      for (const { me } of pair) me.teleport({ x: at.x + 4.5, y: at.y, z: at.z + 4.5 });
      await wait(12);
      const again = await step(pair, veil, to, 1200);
      console.warn(`[KAW] ${name} zweites Mal: drüben nach ${again.map(s => seconds(s.gone))}, ${far(again).toFixed(1)} auseinander, ${again[0].at ? Math.hypot(again[0].at.x - spot.x, again[0].at.z - spot.z).toFixed(1) : "?"} von der ersten Ankunft`);
      ok(again.every(s => s.stand !== undefined) && far(again) < 6, `${name}: zweites Mal`);
      ok(count() - before === made, `${name}: beim zweiten Mal entstanden ${count() - before - made} weitere Tore`);
    }, "probe");
    for (const { me } of pair) me.teleport({ x: at.x + 4.5, y: at.y, z: at.z + 4.5 }, { dimension });
    await wait(30);
  }
  const wanted = { fae: 2, tide: 2, void: 1, abyss: 1, shadow: 1 };
  // (das Tor am Siegel steht schon, wenn vorher eine andere Probe in der Schattenwelt war)
  for (const [name, made] of rows) ok(made === wanted[name] || name === "shadow" && !made, `${name}: ${made} neue Tore statt ${wanted[name]}`);
  Object.assign(allGates(), JSON.parse(kept));                // (die nächste Probe an diesem Platz soll ihre Tore selbst bauen)
  clear();
}, { seconds: 600 });
