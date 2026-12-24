// Steht alles, bevor jemand ankommt?   TESTS=rechtzeitig … 480
// Vier reiten anderthalb Minuten und rennen dann zweieinhalb durch neues Land: Betritt einer je ein Feld, das noch nicht bebaut ist? Wie weit war der Nächste
// weg, als ein Bauwerk fertig wurde, und wie lange hat es gebraucht? (Wie lange Dorf, Burg und Drachennest brauchen: bauzeit.js)
import { on } from "../../core/bus.js";
import { probe } from "../lib/probe.js";
import { watchBuilding } from "../../world/load.js";
import { CELL, isSettled } from "../../world/places.js";

const say = text => console.warn(`[KAW] MESS ${text}`), at = v => Math.floor(v / CELL);
/** Wann ein Feld („11 12“) drankam und wann mit einer Art begonnen wurde */
const begun = new Map();
let chatty = false;
const listen = () => watchBuilding(text => {
  if (chatty) console.warn(`[KAW] BAUHOF ${(Date.now() / 1000 % 10000).toFixed(1)} ${text}`);
  const [word, a, b] = text.split(" ");
  if (word === "Feld") begun.set(`${a} ${b}`, Date.now());
  if (word === "baue") begun.set(a, Date.now());
});
let heard = () => undefined;
on("place_built", ({ place }) => heard(place));

/** Wie, Blöcke je Sekunde, wie lange, und welcher Anteil der Zeit in leeren Feldern noch durchgeht (die Reiter fangen in unbebautem Land an) */
for (const [name, speed, seconds, most] of [["reiten", 11, 90, 0.08], ["rennen", 5.6, 150, 0.02]]) {
  probe(`rechtzeitig: ${name}`, async ({ ok, player, dimension, wait }) => {
    const people = [], far = name === "reiten" ? 3000 : 0;
    for (const [who, dx, dz] of [["Nord", 0.2, -1], ["Ost", 1, 0.2], ["Süd", -0.2, 1], ["West", -1, -0.2]]) {
      const { me } = await player({ name: `${who} ${name}`, mode: "Creative" });
      people.push({ who, me, dx, dz, x: far + dx * 40, z: far + dz * 40 });
    }
    // (wo sie anfangen, darf erst alles fertig werden)
    for (const p of people) p.me.teleport({ x: p.x, y: 150, z: p.z });
    for (let i = 0; i < 90 && people.some(p => !isSettled("overworld", at(p.x), at(p.z))); i++) await wait(20);
    listen();
    chatty = name === "reiten";
    const built = [];
    heard = place => {
      const b = place.box, d = Math.min(...people.map(p => Math.hypot(Math.max(b.x0 - p.x, 0, p.x - b.x1), Math.max(b.z0 - p.z, 0, p.z - b.z1))));
      built.push([Math.round(d), place.kind, ...[`${at(place.x)} ${at(place.z)}`, place.kind].map(key => ((Date.now() - (begun.get(key) ?? begun.get(place.kind))) / 1000).toFixed(0)), b.y1 < 50]);
    };
    let bare = 0, close = 0, n = 0;
    /** Wer nach wie vielen Sekunden in ein leeres Feld kam, und wie lange es leer blieb */
    const holes = new Map();
    for (let t = 0; t < seconds * 4; t++) {
      for (const p of people) {
        p.x += (p.dx * speed) / 4;
        p.z += (p.dz * speed) / 4;
        p.me.teleport({ x: p.x, y: 150, z: p.z });
        n++;
        if (!isSettled("overworld", at(p.x), at(p.z))) {
          const key = `${p.who} ${at(p.x)} ${at(p.z)}`, hole = holes.get(key) ?? { from: t / 4, long: 0 };
          hole.long += 0.25;
          holes.set(key, hole);
          bare++;
        }
        if (!isSettled("overworld", at(p.x + p.dx * 100), at(p.z + p.dz * 100))) close++;
      }
      await wait(5);
    }
    heard = () => undefined;
    chatty = false;
    const seen = built.filter(b => !b[4]).map(b => b[0]).sort((a, b) => a - b);
    say(`${name}: ${((bare / n) * 100).toFixed(1)} % der Zeit in einem unbebauten Feld, ${((close / n) * 100).toFixed(1)} % mit einem hundert Blöcke vor sich; ${built.length} Bauwerke, der Nächste war bei Fertigstellung ${seen.join(" ")} Blöcke weit weg`);
    if (holes.size) say(`${name}, leer betreten: ${[...holes].map(([key, { from, long }]) => `${key} nach ${from.toFixed(0)} s, ${long.toFixed(0)} s lang`).join(", ")}`);
    say(`${name}, Sekunden vom Feld (vom ersten Block) bis es stand: ${built.map(([d, kind, field, site]) => `${kind} ${field} (${site}) bei ${d}`).join(", ")}`);
    ok(bare / n < most, `${((bare / n) * 100).toFixed(1)} % der Zeit in leerem Feld`);
  }, { seconds: seconds + 150 });
}
