// Wann erfährt jemand, in wessen Land er steht (war/realm/land.js)? Der Nutzer sah beim schnellen Wechsel zwischen den Grafschaften jedes Mal das Banner (26.12.2026).
import { probe } from "./lib/probe.js";
import { tidings } from "../war/realm/land.js";

const LOOK = 40;
const someone = () => ({ lines: {}, big: -1200, fresh: new Set() });
/** Geht einen Weg ab: [[Land, Blicke, Blöcke je Sekunde, neu?] …]; was dabei gesagt wird, mit dem Land. */
function walk(own, way, start = { t: 100, x: 0 }) {
  const said = [];
  for (const [land, looks, speed, isNew] of way) {
    for (let i = 0; i < looks; i++) {
      start.t += LOOK;
      start.x += speed * 2;
      const news = tidings(own, land, { x: start.x, z: 0 }, start.t, !!isNew && i === 0);
      if (news) said.push(`${news} ${land}`);
    }
  }
  return said;
}

probe("krieg_grenzgang", ({ equal }) => {
  const flyer = someone(), at = { t: 100, x: 0 };
  equal(walk(flyer, [["a", 6, 20, true], ["b", 6, 20, true], ["c", 8, 20, true], ["d", 5, 20, true]], at), [], "wer schnell über vier neue Grafschaften fliegt, sieht kein Banner");
  equal(walk(flyer, [["d", 6, 0]], at), ["big d"], "bleibt er in der letzten, stellt sie sich vor");
  equal(walk(flyer, [["c", 6, 4], ["b", 5, 4]], at), ["line c", "line b"], "zwei Banner in derselben Minute gibt es nicht, die Zeile schon");
  equal(walk(flyer, [["b", 40, 0], ["c", 6, 4]], at), ["big c"], "später stellt sich auch die übersprungene vor");
  const wanderer = someone(), now = { t: 100, x: 0 };
  equal(walk(wanderer, [["a", 10, 4]], now), [], "wer eben erst in die Welt kommt, liest über bekanntes Land nichts");
  equal(walk(wanderer, [["b", 1, 4], ["a", 1, 4], ["b", 1, 4], ["a", 2, 4], ["b", 1, 4], ["a", 3, 4]], now), [], "an der Grenze hin und her: nichts");
  equal(walk(wanderer, [["b", 5, 4], ["a", 5, 4], ["b", 5, 4], ["a", 5, 4]], now), ["line b", "line a"], "langsamer hin und her: jedes Land einmal");
  equal(walk(wanderer, [["a", 95, 1], ["b", 5, 4]], now), ["line b"], "nach drei Minuten wieder");
});
