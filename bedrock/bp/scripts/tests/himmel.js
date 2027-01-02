// Was am Himmel hängt, wandert mit dem Spieler (core/drift.js, events/sky.js, ambience/vault.js): Beim Laufen steht nichts doppelt da, die Bilder kommen regelmäßig, durch das Fernrohr
// passt ein ganzes Sternbild, und vor einem fernen Berg verblasst es.
import { ItemStack, MolangVariableMap, Player, system, world } from "@minecraft/server";
import { eye } from "../core/drift.js";
import { CONSTELLATIONS } from "../data/events.js";
import { CELLS, FAR } from "../events/sky.js";
import { time } from "../events/clock.js";
import { overworldPlayers } from "../events/frame.js";
import { forceStars, starDirection, tonight } from "../events/stars.js";
import { raining } from "../events/weather.js";
import { jump, rewind } from "./lib/ereignisse.js";
import { probe } from "./lib/probe.js";

/** Was den Spielern gerade gezeigt wird: { player, name, at, tick, width, column, row, speed, move, alpha } */
const shown = [], values = new WeakMap();
for (const [name, read] of [["setFloat", v => v], ["setVector3", v => ({ ...v })]]) {
  const before = MolangVariableMap.prototype[name];
  MolangVariableMap.prototype[name] = function (key, value) {
    if (!values.has(this)) values.set(this, {});
    values.get(this)[key.replace("variable.", "")] = read(value);
    return before.call(this, key, value);
  };
}
const { spawnParticle } = Player.prototype;
Player.prototype.spawnParticle = function (name, at, map) {
  if (/:(sky|vault)_/.test(name)) shown.push({ player: this.id, name, at: { ...at }, tick: system.currentTick, ...values.get(map) });
  return spawnParticle.call(this, name, at, map);
};
/** Wo dieses Bild so viele Ticks später steht */
const then = (p, tick) => ({ x: p.at.x + p.move.x * p.speed / 20 * (tick - p.tick), y: p.at.y + p.move.y * p.speed / 20 * (tick - p.tick), z: p.at.z + p.move.z * p.speed / 20 * (tick - p.tick) });
const apart = (a, b) => Math.hypot(a.x - b.x, a.y - b.y, a.z - b.z);

probe("Himmel wandert mit", async ({ ok, equal, player, dimension, wait }) => {
  const { me, act } = await player({ mode: "Creative" }), before = world.getAbsoluteTime();
  dimension.setWeather("Clear");
  await wait(5);
  await jump(40, 18000, wait);
  forceStars(["dragon"]);
  const index = CONSTELLATIONS.findIndex(c => c.id === "dragon"), dir = starDirection(index), stars = p => p.row * 8 + p.column === 8 + index;
  const up = me.getHeadLocation();
  await act("lookAt", { x: up.x + dir.x * 50, y: up.y + dir.y * 50, z: up.z + dir.z * 50 });
  await wait(30);
  shown.length = 0;
  await wait(40);
  const still = shown.filter(p => p.player === me.id && stars(p));
  ok(still.length >= 7 && still.length <= 9, `im Stehen in zwei Sekunden ${still.length} Bilder (acht); überhaupt ${shown.length}, heute ${tonight()}, Uhrzeit ${time()}, Regen ${raining()}, Höhe ${dir.y.toFixed(2)}, Spieler ${overworldPlayers().length}`);
  if (!still.length) return;
  ok(still.every(p => apart(p.at, still[0].at) < 0.12 && p.speed === 0), `im Stehen bleibt es, wo es ist: ${Math.max(...still.map(p => apart(p.at, still[0].at))).toFixed(3)}`);
  const head = me.getHeadLocation();
  ok(Math.abs(apart(still[0].at, head) - FAR) < 0.2, `${FAR} Blöcke weit weg: ${apart(still[0].at, head).toFixed(2)}`);

  // laufen: Wo steht das vorige Bild, wenn das nächste kommt? Genau dort, wo auch das neue steht
  await act("move", 0, 1, 1);
  await wait(20);
  shown.length = 0;
  const from = { ...me.location };
  await wait(30);
  const way = apart(me.location, from), run = shown.filter(p => p.player === me.id && stars(p)), gaps = run.slice(1).map((p, i) => apart(then(run[i], p.tick), p.at));
  await act("stop");
  ok(way > 4, `er läuft: ${way.toFixed(1)} Blöcke in anderthalb Sekunden`);
  ok(gaps.length >= 4 && Math.max(...gaps) < 0.3, `beim Laufen doppelt um höchstens ${Math.max(...gaps).toFixed(2)} Blöcke (ohne Mitwandern wären es ${(way / 30 * 5).toFixed(2)})`);
  ok(run.every(p => p.speed > 1), `die Bilder ziehen mit: ${run.map(p => p.speed.toFixed(1))}`);
  await wait(20);
  ok(Math.hypot(...Object.values(eye(me).move)) < 0.01, "steht wieder");

  // durch das Fernrohr: das ganze Sternbild
  me.getComponent("minecraft:inventory").container.setItem(0, new ItemStack("minecraft:spyglass"));
  await act("lookAt", { x: me.getHeadLocation().x + dir.x * 50, y: me.getHeadLocation().y + dir.y * 50, z: me.getHeadLocation().z + dir.z * 50 });
  await act("use", 0);
  await wait(16);
  shown.length = 0;
  await wait(10);
  const near = shown.filter(p => p.player === me.id && stars(p));
  await act("stopUse");
  await wait(10);
  shown.length = 0;
  await wait(10);
  const wide = shown.filter(p => p.player === me.id && stars(p));
  ok(near.length && wide.length && Math.abs(wide[0].width / near[0].width - 4.4) < 0.01, `im Fernrohr ${near[0]?.width.toFixed(1)} statt ${wide[0]?.width.toFixed(1)} Blöcke`);

  // eine Wand weit hinter den Sternen (weiter als FAR): Sie verblassen
  const eyes = me.getHeadLocation(), turned = starDirection(index), spot = { x: Math.floor(eyes.x + turned.x * (FAR + 6)), y: Math.floor(eyes.y + turned.y * (FAR + 6)), z: Math.floor(eyes.z + turned.z * (FAR + 6)) };
  // (ein Würfel: Eine Platte sähe er von der Seite, wenn die Sterne tief stehen)
  const wall = (block, r) => dimension.runCommand(`fill ${spot.x - r} ${spot.y - r} ${spot.z - r} ${spot.x + r} ${spot.y + r} ${spot.z + r} ${block}`).successCount;
  // (Der Himmel dreht sich weiter, in zehn Sekunden um drei Grad: darum neu gemessen und breit genug)
  if (wall("stone", 7)) {
    await wait(20);
    shown.length = 0;
    await wait(15);
    const behind = shown.filter(p => p.player === me.id && stars(p));
    ok(behind.length && behind.every(p => p.alpha < wide[0].alpha * 0.95), `vor einem Berg blasser: ${behind[0]?.alpha.toFixed(2)} statt ${wide[0].alpha.toFixed(2)}`);
    wall("air", 7);
  } else console.warn("[KAW] Himmel: keine Wand gesetzt (dort ist nichts geladen)");
  equal(Object.keys(CELLS).length > 5, true, "Bilderbogen");
  forceStars();
  await rewind(before, wait);
}, { seconds: 40 });
