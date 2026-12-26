// Vier reiten anderthalb Minuten und rennen dann zweieinhalb durch neues Land: Baut der Bauhof je vor ihren Augen? Wie viel Land lädt er dafür, und stehen die
// Bauwerke des Weltgenerators von selbst da?   TESTS=rechtzeitig … 480      (simulierte Spieler laden kein Land: Was der Generator setzt, sieht hier nur, wer
// nachlädt – darum hält jeder ein kleines Stück um sich herum wach, wie ein echter Spieler)
import { world } from "@minecraft/server";
import { on } from "../../core/bus.js";
import { probe } from "../lib/probe.js";
import { byGenerator } from "../../world/grid.js";
import { watchBuilding } from "../../world/load.js";

const say = text => console.warn(`[KAW] MESS ${text}`);
let heard = () => undefined;
on("place_built", ({ place }) => heard(place));
const away = (b, p) => Math.hypot(Math.max(b.x0 - p.x, 0, p.x - b.x1), Math.max(b.z0 - p.z, 0, p.z - b.z1));

for (const [name, speed, seconds] of [["reiten", 11, 90], ["rennen", 5.6, 150]]) {
  probe(`rechtzeitig: ${name}`, async ({ ok, player, dimension, wait }) => {
    const people = [], far = name === "reiten" ? 3000 : 0, manager = world.tickingAreaManager;
    for (const [who, dx, dz] of [["Nord", 0.2, -1], ["Ost", 1, 0.2], ["Süd", -0.2, 1], ["West", -1, -0.2]]) {
      const { me } = await player({ name: `${who} ${name}`, mode: "Creative" });
      people.push({ who, me, dx, dz, x: far + dx * 40, z: far + dz * 40, eye: undefined });
    }
    let loads = 0, chunks = 0;
    const starts = new Map(), early = [], grown = [];
    watchBuilding(text => {
      const [word, a, b, c, d, e] = text.split(" ");
      if (word === "lade" && a.startsWith("kaw_bau")) {
        loads++;
        chunks += ((Number(d) >> 4) - (Number(b) >> 4) + 9) * ((Number(e) >> 4) - (Number(c) >> 4) + 9);
      }
      // wie weit war der Nächste weg, als der erste Block kam?
      if (word === "baue") starts.set(a, Math.min(...people.map(p => Math.hypot(Number(c) - p.x, Number(e) - p.z))));
    });
    heard = place => {
      const d = Math.round(Math.min(...people.map(p => away(place.box, p))));
      (byGenerator(place.kind) && !place.entry.d ? grown : early).push([place.kind, d]);
    };
    for (let t = 0; t < seconds * 4; t++) {
      for (const p of people) {
        p.x += (p.dx * speed) / 4;
        p.z += (p.dz * speed) / 4;
        p.me.teleport({ x: p.x, y: 150, z: p.z });
        const cx = Math.floor(p.x / 16), cz = Math.floor(p.z / 16), id = `auge ${p.who} ${cx},${cz}`;
        if (p.eye === id) continue;
        const old = p.eye;
        p.eye = id;
        manager.createTickingArea(id, { dimension, from: { x: cx * 16 - 32, y: 0, z: cz * 16 - 32 }, to: { x: cx * 16 + 47, y: 0, z: cz * 16 + 47 } }).catch(() => undefined);
        if (old && manager.hasTickingArea(old)) manager.removeTickingArea(old);
      }
      await wait(5);
    }
    for (const p of people) if (manager.hasTickingArea(p.eye)) manager.removeTickingArea(p.eye);
    heard = () => undefined;
    watchBuilding(undefined);
    say(`${name}: vom Weltgenerator ${grown.map(([kind, d]) => `${kind} (gemeldet bei ${d})`).join(", ") || "–"}`);
    say(`${name}: vom Bauhof ${early.map(([kind, d]) => `${kind} (fertig bei ${d}, begonnen bei ${Math.round(starts.get(kind) ?? -1)})`).join(", ") || "–"}; ${loads} Ladegebiete, samt Rand ${chunks} Chunks`);
    ok(early.every(([kind, d]) => d >= 40), `nichts entsteht vor den Augen: ${early.filter(([, d]) => d < 40).join("; ")}`);
    ok(grown.length > 0, "Bauwerke des Weltgenerators stehen am Weg");
  }, { seconds: seconds + 150 });
}
