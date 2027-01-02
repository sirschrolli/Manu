// Wie lange braucht der Bauhof für die erste Burg in der Umgebung, wenn ringsum noch anderes entsteht? Der Reihe nach, was er tut, mit Zeit.
//   tools/lange_proben.sh, Zeile „NAME 4711 900 burg_kommt“
import { probe } from "../lib/probe.js";
import { watchBuilding } from "../../world/load.js";
import { work } from "../../world/pace.js";
import { cellPlaces, isSettled } from "../../world/places.js";
import { prepareUnique } from "../../world/plan.js";
import { chores } from "../../world/yard.js";

const say = text => console.warn(`[KAW] BURG ${text}`);
probe("Erste Burg", async ({ ok, player, dimension, wait }) => {
  const { me } = await player({ mode: "Creative" }), start = Date.now(), steps = [];
  watchBuilding(text => steps.push(`${Math.round((Date.now() - start) / 1000)} ${text}`));
  await prepareUnique();
  const jobs = await work((function* () {
    const found = [];
    for (let r = 1; r <= 20 && found.length < 3; r++) for (let i = -r; i <= r; i++) for (let j = -r; j <= r; j++) {
      if (Math.max(Math.abs(i), Math.abs(j)) !== r) continue;
      found.push(...(yield* chores("overworld", i, j)).filter(job => job.kinds[0] === "realm_castle"));
      yield;
    }
    return found;
  })(), "Umschau");
  say(`Burgen: ${jobs.map(j => `${j.cx},${j.cz}`).join(" ")}`);
  if (!ok(jobs.length, "keine Burg in der Nähe")) return;
  for (const { cx, cz, box } of jobs.slice(0, 3)) {
    const from = Date.now(), standing = () => [...cellPlaces("overworld", cx, cz)].find(place => place.kind === "realm_castle" && place.standing);
    steps.length = 0;
    me.teleport({ x: box.x0 - 100, y: 200, z: (box.z0 + box.z1) / 2 });
    for (let i = 0; i < 700 && !standing() && !isSettled("overworld", cx, cz); i++) await wait(10);
    say(`${cx},${cz}: ${standing() ? "steht" : "steht nicht"} nach ${Math.round((Date.now() - from) / 1000)} s, Feld erledigt ${isSettled("overworld", cx, cz)}`);
    const seen = steps.filter(text => !/ (ebne|forme) /.test(text));
    for (let i = 0; i < Math.min(60, seen.length); i += 6) say(seen.slice(i, i + 6).join(" | "));
    ok(standing(), `${cx},${cz}: keine Burg`);
  }
}, { seconds: 840 });
