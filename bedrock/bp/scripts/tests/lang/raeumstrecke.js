// Was kosten die Räumer (Minen und Festungen, Portalruinen, Endstädte), während jemand schnell durch neues Land reitet oder fliegt? Läuft neben der Messstrecke mit
// (tools/bds.sh, STRECKE=1: Simulierte Spieler laden selbst kein Land, das tut dort ein eigenes Paket) und schreibt mit, wie lange jeder Schritt der Räumer dauert. Solange die
// Strecke ihren Spieler nur stehen lässt, fliegt hier ein zweiter durch Oberwelt, Nether und Ende. Zum Vergleich ohne Räumer ein zweites Paket in den Ordner „reihe“: AWAY in
// mines.js falsch, `hold.on` in vanilla.js und cities.js wahr.
//   main.js des Pakets bekommt: import "./tests/lang/raeumstrecke.js";      BETA=1 STRECKE=1, einmal ohne und einmal mit SCHWACH=50
import { system, world } from "@minecraft/server";
import { trail } from "../../core/time.js";
import { skipStart } from "../../story/start.js";
import { hold as cities, tally as ends } from "../../world/cities.js";
import { AWAY, tally as mines } from "../../world/mines.js";
import { watch } from "../../world/pace.js";
import { hold as ruins } from "../../world/vanilla.js";

const say = text => console.warn(`[KAW] KOSTEN ${text}`), wait = n => system.waitTicks(n), send = (id, data) => system.sendScriptEvent(id, JSON.stringify(data));
/** Wer zu den Räumern gehört: die Namen ihrer Arbeiten und ihrer Zeitgeber */
const OURS = /^(?:Minen|Ruine suchen|Ruine räumen|Nachbarn|Truhen|Endstadt|Portalruinen|Endstädte|kingdomsatwar:mine_mark\.onTick)$/;
/** Was im laufenden Tick von den Räumern lief; und wie oft es in Ticks lief, die zu spät fertig waren („-“: keiner von ihnen) */
const now = new Set();
let late = new Map(), gaps = [], last = 0, costs = new Map(), beats = new Map(), open = [], first = 0, before = {};
system.runInterval(() => {
  const time = Date.now(), gap = last ? time - last : 0;
  if (last) gaps.push(gap);
  if (gap > 55) for (const name of now.size ? now : ["-"]) late.set(name, (late.get(name) ?? 0) + 1);
  now.clear();
  last = time;
  open.length = 0;
}, 1);
const add = (name, ms) => {
  if (!OURS.test(name)) return;
  const one = costs.get(name) ?? costs.set(name, [0, 0, 0]).get(name);
  one[0]++;
  one[1] += ms;
  one[2] = Math.max(one[2], ms);
  if (ms) beats.set(system.currentTick, (beats.get(system.currentTick) ?? 0) + ms);
  now.add(name);
};
trail.say = name => void open.push([name, Date.now()]);
trail.done = name => {
  while (open.length) {
    const [who, since] = open.pop();
    if (who === name) return add(name, Date.now() - since);
  }
};
watch.cost = add;
const begin = () => {
  [gaps, costs, beats, late, first, before] = [[], new Map(), new Map(), new Map(), system.currentTick, { ...mines, cities: ends.cities }];
};
function result(name) {
  const ticks = Math.max(1, system.currentTick - first), sum = gaps.reduce((a, b) => a + b, 0), all = Array.from({ length: ticks }, (_, i) => beats.get(first + i) ?? 0).sort((a, b) => a - b);
  const total = all.reduce((a, b) => a + b, 0), over = ms => gaps.filter(g => g > ms).length;
  say(`${name}: ${ticks} Ticks, im Mittel ${(sum / gaps.length).toFixed(1)} ms, über 55 ms ${over(55)}, über 75 ms ${over(75)}, über 150 ms ${over(150)}, längster ${Math.max(...gaps)}; Räumer ${(total / ticks).toFixed(2)} ms je Tick, `
    + `95 % höchstens ${all[Math.floor(ticks * 0.95)]}, 99 % ${all[Math.floor(ticks * 0.99)]}, schwerster ${all[ticks - 1]}; ${mines.chunks - before.chunks} Chunks, ${mines.mines - before.mines} mit Mine, ${mines.forts - before.forts} Festungssteine, `
    + `${ends.cities - before.cities} Endstädte | ${[...costs].filter(([, [, ms]]) => ms).sort((a, b) => b[1][1] - a[1][1]).map(([who, [k, ms, most]]) => `${who} ${(ms / ticks).toFixed(3)} (${k}, längster ${most})`).join(", ")}`
    + `${late.size ? ` | in den späten Ticks lief: ${[...late].sort((a, b) => b[1] - a[1]).map(([who, n]) => `${who} ${n}`).join(", ")}` : ""}`);
}

world.afterEvents.worldLoad.subscribe(() => system.run(async () => {
  say(`Räumer ${AWAY && !ruins.on && !cities.on ? "an" : "aus"}`);
  // Wenn die Strecke ihren Spieler geholt hat, steht er achtzig Sekunden lang nur da: So lange gehört das Auge uns
  while (!world.getAllPlayers().some(p => p.name === "Nord")) await wait(5);
  send("kawprobe:spawn", { name: "Flieger", at: { x: 40, y: 140, z: 40 }, mode: "Creative" });
  let me;
  while (!(me = world.getAllPlayers().find(p => p.name === "Flieger"))) await wait(5);
  skipStart(me);
  const fly = async (name, where, from, [dx, dz], speed, seconds, y) => {
    const dimension = world.getDimension(where);
    let { x, z } = from, seen = "", way = 0, blind = 0;
    const look = () => {
      const cx = Math.floor(x / 16), cz = Math.floor(z / 16);
      if (seen === `${cx} ${cz}`) return;
      seen = `${cx} ${cz}`;
      send("kawauge:sieh", { n: 1, dimension: `minecraft:${where}`, cx, cz, r: 4 });
    };
    me.teleport({ x, y, z }, { dimension });
    look();
    await wait(50);
    begin();
    let then = Date.now();
    for (const until = then + seconds * 1000; Date.now() < until;) {
      const now = Date.now(), step = (speed * (now - then)) / 1000, to = { x: x + dx * step, y: 64, z: z + dz * step };
      then = now;
      let there = false;
      try {
        there = dimension.isChunkLoaded(to);
      } catch {
        // noch kein Land
      }
      if (there) {
        [x, z, way] = [to.x, to.z, way + step];
        me.teleport({ x, y, z }, { dimension, rotation: { x: 0, y: (Math.atan2(-dx, dz) * 180) / Math.PI } });
      } else blind++;
      look();
      await wait(2);
    }
    result(`${name}, ${Math.round(way / seconds)} Blöcke je Sekunde`);
  };
  // (Weltsamen 7: Auf dem zweiten Weg liegt die Festung bei -2190 4242, auf dem im Nether stehen drei Portalruinen. Die Strecke stellt die Uhr vor, darum hält das Addon die Welt für
  // älter und sieht erst nach, ob jemand die Festung kennt: Wer so schnell vorbeifliegt, lässt ihre Merksteine zurück, und geräumt wird sie, wenn wieder jemand kommt.)
  await fly("Oberwelt, Flug", "overworld", { x: -1500, z: -1500 }, [0.2, -0.98], 30, 16, 170);
  await fly("Oberwelt, Flug über eine Festung", "overworld", { x: -2190, z: 4500 }, [0, -1], 30, 16, 170);
  await fly("Nether, Flug", "nether", { x: -900, z: 40 }, [1, 0], 25, 20, 100);
  await fly("Ende, Flug", "the_end", { x: 1500, z: 0 }, [1, 0], 30, 12, 120);
  me.teleport({ x: 40, y: 140, z: 40 }, { dimension: world.getDimension("overworld") });
  // (das Auge gehört wieder dem Spieler der Strecke)
  const north = world.getAllPlayers().find(p => p.name === "Nord")?.location ?? { x: 8, z: 8 };
  send("kawauge:sieh", { n: 1, dimension: "minecraft:overworld", cx: Math.floor(north.x / 16), cz: Math.floor(north.z / 16), r: 4 });
  // Ab hier führt wieder die Strecke: alle fünf Sekunden eine Zeile, die Lage steht darüber im Protokoll (PHASE)
  for (;;) {
    begin();
    await wait(100);
    result("Strecke");
  }
}));
