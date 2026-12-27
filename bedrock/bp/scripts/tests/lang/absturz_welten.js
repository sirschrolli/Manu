// Stürzt das Spiel ab (auf Handy und Konsole genügt es, es zu beenden, statt die Welt zu verlassen), während drüben gerade Land entsteht, ist danach nicht alles gleich alt: Was eine eigene Welt
// für fertig hält, steht in den Eigenschaften der Welt, das Land selbst in den Chunks, und beides sichert das Spiel zu verschiedenen Zeiten. Gilt eine Scholle als fertig, die es nicht auf die Platte
// schaffte, bleibt dort für immer ein Loch von 64 mal 64 Blöcken über dem Nichts – und wo ein Bauwerk stehen sollte, steht keins (Nachprüfung vom 27.12.2026). Stürzt dreimal ab („ABSTURZ“, kill -9 in
// tools/bds.sh); allein laufen lassen. Seit 1.0.12 sieht das Land nach einem Absturz selbst nach (settle.js: `examine`, world/recent.js): Erst reist jemand hin wie im Spiel, dann wird gezählt.
import { StructureSaveMode, system, world } from "@minecraft/server";
import { ask } from "../../core/bus.js";
import { withLoaded } from "../../world/load.js";
import { work } from "../../world/pace.js";
import { placesNear } from "../../world/places.js";
import { marksOf, missing, stands } from "../../world/torn.js";
import { NONE, SIDE } from "../../worlds/piece.js";
import { realmOf } from "../../worlds/realms.js";
import { clearing, pieceOf, progress, settled } from "../../worlds/settle.js";
import { probe } from "../lib/probe.js";

const ROUND = "kaw:absturz_welt_", BAD = "kaw:absturz_loch_";
/** So viele Ticks lang entsteht in jeder Runde Land, ehe der Server stirbt */
const ROUNDS = [640, 900], REACH = 3;
const markers = start => world.structureManager.getWorldStructureIds().filter(name => name.startsWith(start));
const note = name => world.structureManager.get(name) ?? world.structureManager.createEmpty(name, { x: 1, y: 1, z: 1 }, StructureSaveMode.World);
const spotOf = round => ({ x: 4000 + 3000 * round, z: -4000 });

/** Welche Schollen gelten rings um diese Stelle als fertig, und welche davon gibt es nicht? */
async function inspect(realm, { x, z }) {
  const dimension = world.getDimension(realm.id), px = Math.floor(x / SIDE), pz = Math.floor(z / SIDE), gone = [];
  let done = 0;
  for (let sx = px - REACH; sx <= px + REACH; sx++) for (let sz = pz - REACH; sz <= pz + REACH; sz++) {
    if (!settled(realm, sx * SIDE + 32, sz * SIDE + 32)) continue;
    done++;
    const { top } = (await pieceOf(realm, sx, sz)).layers[0];
    await withLoaded(dimension, { x0: sx * SIDE, z0: sz * SIDE, x1: sx * SIDE + 63, z1: sz * SIDE + 63 }, () => {
      let n = 0, empty = 0;
      for (let a = 5; a < SIDE; a += 9) for (let b = 5; b < SIDE; b += 9) {
        const y = top[a * SIDE + b];
        if (y === NONE) continue;
        n++;
        // (nur, wo es von oben bis unten gar nichts gibt: In einer Grube oder unter einem See liegt immer noch Boden)
        if (!dimension.getTopmostBlock({ x: sx * SIDE + a, z: sz * SIDE + b })) empty++;
      }
      if (empty > n / 16) gone.push(`${sx},${sz} (${empty} von ${n})`);
    }, "probe");
  }
  const lost = [];
  for (const place of placesNear(realm.id, { x, z }, 320)) {
    const { box } = place, marks = await work(marksOf(place), "Spuren");
    await withLoaded(dimension, box, () => {
      const chunks = [...marks.values()], bare = chunks.filter(list => missing(stands(dimension, list) ?? 0, list)).length;
      if (bare > chunks.length / 3) lost.push(`${place.kind} (${bare} von ${chunks.length} Chunks)`);
    }, "probe");
  }
  return { done, gone, lost };
}

probe("Eigene Welten: Absturz", async ({ ok, equal, player, wait }) => {
  const round = markers(ROUND).length, realm = realmOf("fae");
  if (round) {
    const back = spotOf(round - 1), { me: scout } = await player({ name: "Späher", mode: "Creative" }), since = Date.now();
    await ask("travel", { player: scout, to: realm.id, at: { ...back, y: 90 } });
    // (für ihn, den das Spiel für ein schwaches Gerät hält, entsteht das Land hundert Blöcke weit)
    for (let i = 0; i < 90 && clearing(realm, back.x, back.z, 96) < 96; i++) await wait(20);
    console.warn(`[KAW] NACHGESEHEN nach ${Math.round((Date.now() - since) / 1000)} s, ringsum fertig bis ${Math.round(clearing(realm, back.x, back.z, 150))} Blöcke`);
    const { done, gone, lost } = await inspect(realm, back);
    console.warn(`[KAW] BEFUND nach Absturz ${round}: ${done} Schollen gelten als fertig, es fehlen ${gone.length}: ${gone.join(" ")}; Bauwerke, die nicht dastehen: ${lost.join(" ") || "keins"}`);
    if (!done) note(`${BAD}leer_${round}`);
    for (const what of [...gone, ...lost]) note(`${BAD}${round}_${what.replace(/[^a-z0-9]+/gi, "_")}`);
  }
  if (round >= ROUNDS.length) {
    equal(markers(BAD), [], "Löcher und fehlende Bauwerke (siehe BEFUND)");
    for (const name of [...markers(ROUND), ...markers(BAD)]) world.structureManager.delete(name);
    return;
  }
  const { me } = await player({ mode: "Creative" }), at = spotOf(round), since = Date.now();
  // (wo es hakt, sagt das Protokoll: alle zehn Sekunden, wie weit das Land drüben ist und wie viele Ticks seither vergingen)
  const tell = system.runInterval(() => console.warn(`[KAW] RUNDE ${round}: Tick ${system.currentTick} nach ${Math.round((Date.now() - since) / 1000)} s, Land ${progress(realm, at.x, at.z, 40).toFixed(2)}, er ist in ${me.isValid ? me.dimension.id : "?"}`), 200);
  console.warn(`[KAW] RUNDE ${round}: los bei Tick ${system.currentTick}`);
  await ask("travel", { player: me, to: realm.id, at: { ...at, y: 90 } });
  console.warn(`[KAW] RUNDE ${round}: angekommen bei Tick ${system.currentTick}`);
  if (!ok(me.dimension.id === realm.id, `Runde ${round}: im Feenreich`)) return void system.clearRun(tell);
  // (so früh, dass es den Absturz gewiss übersteht: Zwei Ticks vorher gemerkt, war es danach fort)
  note(`${ROUND}${round}`);
  await wait(ROUNDS[round]);
  console.warn("[KAW] ABSTURZ");
  await wait(400);
}, { seconds: 600, first: true });
