// Der Anfang der Welt: Ein neuer Spieler erfährt in der ersten Minute, wo unser nächstes Dorf liegt, der Wegweiser zeigt darauf, und wenn er ankommt, steht es
// und es wohnt jemand dort. (Mit mehreren Startwerten laufen lassen: SAMEN=…)
import { world } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { aim, target } from "../story/guide.js";
import { own } from "../story/state.js";
import { anew, firstSteps, firstVillage, scout } from "../story/first.js";
import { landAt, SEAS } from "../world/climate.js";
import { watchBuilding, withLoaded } from "../world/load.js";
import { work } from "../world/pace.js";
import { placeById, placesNear } from "../world/places.js";
import { groundAt } from "../world/ground.js";

const say = text => console.warn(`[KAW] MESS ${text}`);
/** Was wir neuen Spielern versprechen: so weit weg (Blöcke), und höchstens so viele der zwölf Wegpunkte dorthin im Wasser */
const LEAST = 250, MOST = 350, WET = 2;
probe("Anfang der Welt", async ({ ok, player, wait }) => {
  // (dort, wo ein neuer Spieler wirklich steht, nicht bei der Platte der Proben)
  const spawn = world.getDefaultSpawnLocation(), dimension = world.getDimension("overworld"), from = { x: spawn.x, y: 64, z: spawn.z };
  say(`Samen ${world.seed}: Anfang der Welt bei ${spawn.x} ${spawn.y} ${spawn.z}`);
  // (liefen im selben Lauf vorher andere Proben, steht in der Nähe vielleicht längst ein Dorf: Dann beginnt diese Welt an einem Ort, an dem noch niemand war)
  const visited = at => placesNear(dimension, at, 700, undefined, true).some(place => place.kind.startsWith("village"));
  for (let i = 1; i < 20 && visited(from); i++) {
    const x = spawn.x + 4096 * i, land = await work(landAt(dimension, x, spawn.z), "Höhe");
    if (land && !SEAS.includes(land.biome) && !/river|swamp|beach/.test(land.biome)) Object.assign(from, { x });
  }
  const elsewhere = from.x !== spawn.x;
  if (elsewhere) say(`Dort steht schon ein Dorf; die Probe beginnt bei ${from.x} ${from.z}`);
  anew();
  const start = Date.now();
  // (so beginnt es im Spiel: Die Suche läuft, sobald er da ist – noch vor der Frage, wie er spielen will, und ehe ihm ein Stern den Weg zu irgendeinem Dorf zeigt)
  watchBuilding(text => /^(Erstes Dorf|Feld|baue|village|versprochen)/.test(text) && say(text));
  const scouting = scout({ dimension, location: from }), { me } = await player();
  me.teleport({ x: from.x + 0.5, y: 150, z: from.z + 0.5 });
  me.addEffect("slow_falling", 20000, { showParticles: false });
  const planned = await scouting;
  watchBuilding(undefined);
  say(`Samen ${world.seed}: ${planned?.kind} steht bei ${planned?.x} ${planned?.z} nach ${Date.now() - start} ms`);
  ok(planned && (await firstVillage(dimension, from))?.id === planned.id, "Wer später fragt, bekommt ein anderes erstes Dorf genannt");
  firstSteps(me);
  let goal;
  for (let i = 0; i < 80 && !goal?.own; i++) {
    await wait(20);
    goal = target(me);
  }
  const told = Math.round((Date.now() - start) / 1000);
  if (!ok(goal?.own, `Samen ${world.seed}: Kein Dorf in der Nähe des Anfangs, oder der Wegweiser zeigt nicht darauf`)) return;
  // Schaltet er den Hinweis weg, meint der Stern der ersten Schritte noch immer genau dieses Dorf (story/steps.js)
  const { guide } = own.of(me);
  aim(me, null);
  const star = target(me);
  ok(star && !star.own && Math.hypot(star.place.x - goal.place.x, star.place.z - goal.place.z) < 2, `Der Stern der ersten Schritte zeigt woandershin: ${JSON.stringify(star)} statt ${JSON.stringify(goal)}`);
  aim(me, guide);
  const far = Math.round(Math.hypot(goal.place.x - from.x, goal.place.z - from.z));
  let place = placesNear(dimension, goal.place, 60, undefined, true)[0];
  say(`Samen ${world.seed}: ${place?.kind} in ${far} Blöcken, gesagt nach ${told} s, steht ${place?.standing}`);
  // (den Anfang der Welt sucht das Spiel aus; an einem beliebigen Ort ist das Land ringsum manchmal schlechter)
  ok(far >= (elsewhere ? 200 : LEAST) && far <= (elsewhere ? 450 : MOST), `Samen ${world.seed}: Das erste Dorf liegt ${far} Blöcke weit weg statt ${LEAST} bis ${MOST}`);
  for (let i = 0; i < 60 && !place?.standing; i++) {
    await wait(20);
    place = placesNear(dimension, goal.place, 60, undefined, true)[0];
  }
  ok(place?.standing, `Das Dorf steht nach ${Math.round((Date.now() - start) / 1000)} s noch nicht`);
  // Kommt man trocken hin? (Wie viel des geraden Wegs ist Wasser?)
  let water = 0, n = 0;
  const line = [];
  for (let k = 0; k < 12; k++) {
    const x = Math.round(from.x + ((goal.place.x - from.x) * k) / 12), z = Math.round(from.z + ((goal.place.z - from.z) * k) / 12);
    await withLoaded(dimension, { x0: x, z0: z, x1: x, z1: z }, () => {
      const ground = groundAt(dimension, x, z);
      n++;
      if (ground?.water) water++;
      line.push(`${dimension.getBiome({ x, y: 64, z }).id.replace("minecraft:", "")}${ground?.water ? " (nass)" : ""}`);
    }, "probe");
  }
  say(`Samen ${world.seed}: ${water} von ${n} Wegpunkten im Wasser, Kasten ${JSON.stringify(place?.box)}`);
  say(`Weg: ${line.join(", ")}`);
  ok(water <= WET, `Samen ${world.seed}: ${water} von ${n} Wegpunkten zum ersten Dorf liegen im Wasser`);
  // … und wer hinkommt, trifft Leute
  await withLoaded(dimension, { x0: place.box.x0, z0: place.box.z0, x1: place.box.x1, z1: place.box.z1 }, async () => {
    me.teleport({ x: goal.place.x + 0.5, y: place.y + 3, z: goal.place.z + 0.5 });
    await wait(120);
    const folk = dimension.getEntities({ type: "kingdomsatwar:villager", location: { x: goal.place.x, y: place.y, z: goal.place.z }, maxDistance: 90 }).length;
    say(`Samen ${world.seed}: ${folk} Leute im Dorf`);
    ok(folk >= 5, `Nur ${folk} Leute im ersten Dorf`);
    ok(!target(me)?.own, "Er ist da, aber der Wegweiser zeigt noch immer aufs Dorf");
    // … und ein Bett für die Nacht (die Herberge entsteht, solange niemand davorsteht)
    me.teleport({ x: goal.place.x + 0.5, y: place.y + 60, z: goal.place.z + 0.5 });
    for (let i = 0; i < 40 && placeById(place.id)?.data.inn === undefined; i++) await wait(20);
    const inn = placeById(place.id)?.data.inn;
    say(`Samen ${world.seed}: ${place.info.layout}, Herberge ${JSON.stringify(inn)}`);
    ok(inn, `Im ersten Dorf (${place.info.layout}) steht keine Herberge`);
  }, "probe");
  // (steht schon irgendwo ein Dorf, weil vorher andere Proben liefen, nennt das Spiel zu Recht dieses)
}, { seconds: 300, first: true });
