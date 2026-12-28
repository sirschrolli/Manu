// Der Bauhof: Was der Weltgenerator nicht setzt (Dörfer, Burgen, Buchten, Wachtürme), entsteht in der Nähe eines Spielers – aber nie vor seinen Augen, eins
// nach dem anderen und ohne vorher Land zum Nachsehen zu laden. Wo er selbst gebaut hat, entsteht nichts mehr. (Der Server hat dieselbe Tickweite wie ein Realm:
// vier Chunks. Ein simulierter Spieler lädt nicht einmal die – der Bauhof muss mit seinem eigenen Ladegebiet auskommen.)
import { ItemStack, system } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { every, stop } from "../core/time.js";
import { landAt, tempo } from "../world/climate.js";
import { foretell } from "../world/grid.js";
import { watchBuilding, withLoaded } from "../world/load.js";
import { work } from "../world/pace.js";
import { calm } from "../world/pulse.js";
import { cellPlaces, isSettled, placesNear } from "../world/places.js";
import { prepareUnique } from "../world/plan.js";
import { chores } from "../world/yard.js";

const say = text => console.warn(`[KAW] MESS ${text}`), away = ({ x0, z0, x1, z1 }, x, z) => Math.hypot(Math.max(x0 - x, 0, x - x1), Math.max(z0 - z, 0, z - z1));
/** Die Felder ab Ring `from`, das nächste zuerst */
function* rings(from, to) {
  for (let r = from; r <= to; r++) for (let i = -r; i <= r; i++) for (let j = -r; j <= r; j++) if (Math.max(Math.abs(i), Math.abs(j)) === r) yield [i, j];
}
/** Von jeder Sorte die nächsten Vorhaben, die für sich allein stehen */
function* survey(dimension) {
  const found = [], sorts = { Dorf: [/^village/, 2], Burg: [/^realm_castle/, 2], Bucht: [/^(smuggler|pirate)/, 2], Turm: [/^realm_tower/, 2] };
  for (const [cx, cz] of rings(6, 26)) {
    const jobs = yield* chores("overworld", cx, cz);
    yield;
    const alone = jobs.length === 1 && !jobs[0].promised && !placesNear(dimension, jobs[0], 700, undefined, true).length && !found.some(j => Math.hypot(j.x - jobs[0].x, j.z - jobs[0].z) < 700);
    for (const sort of alone ? Object.values(sorts) : []) if (sort[1] && sort[0].test(jobs[0].kinds[0])) {
      sort[1]--;
      found.push(jobs[0]);
    }
    if (found.length === 8) break;
  }
  return found;
}

probe("Bauhof", async ({ ok, player, dimension, at, wait }) => {
  const { me, act } = await player({ name: "Bauherr", mode: "Creative" }), areas = [];
  const steps = [], when = [];
  watchBuilding(text => {
    if (/^lade kaw_bau/.test(text)) areas.push(text.split(" ").slice(2).map(Number));
    if (!/^(ebne|forme)/.test(text)) steps.push(text), when.push(system.currentTick);
  });
  tempo.rest = 0;
  await prepareUnique();
  const jobs = await work(survey(dimension), "Umschau");
  say(`Vorhaben: ${jobs.map(j => `${j.kinds[0]} ${j.cx},${j.cz}`).join("; ")}`);
  ok(jobs.length >= 6, "Dörfer, Burgen, Buchten und Türme in erreichbarer Nähe");
  // was während der Probe jemand verspricht (Wegweiser der Geschichte): Kennungen
  const asked = new Set(), heed = every(5, () => { for (const place of placesNear(dimension, me.location, 1200, undefined, true)) if (place.entry.s === 0) asked.add(place.id); }, "Versprochenes");
  for (const { cx, cz, box, x: wx, z: wz, kinds: [kind] } of jobs) {
    const told = await work(landAt(dimension, wx, wz), "Höhe");
    const standing = () => [...cellPlaces("overworld", cx, cz)].find(place => place.kind === kind && place.standing), z = (box.z0 + box.z1) / 2;
    // zu nah: Er steht dreißig Blöcke davor, nichts geschieht
    steps.length = when.length = 0;
    const done = isSettled("overworld", cx, cz);
    me.teleport({ x: box.x0 - 30, y: 200, z });
    await wait(300);
    // (hat ihm die Geschichte genau dieses Dorf als Ziel genannt, ist es versprochen und entsteht notfalls auch vor ihm)
    ok(!standing() || asked.has(standing().id), `${kind}: nicht vor seinen Augen`);
    // hundert Blöcke weit weg: Jetzt entsteht es
    areas.length = 0;
    me.teleport({ x: box.x0 - 100, y: 200, z });
    const from = system.currentTick;
    let ticks = 0, uneasy = 0;
    // (ist das Feld erledigt und nichts steht, passte es nicht)
    // (Versprochenes geht vor: Kommen ringsum erst ein Dorf, eine Insel und ein Hort an die Reihe, wartet eine Burg auch einmal zwei, drei Minuten)
    // (kommt der Server nicht mit, ruht der Bauhof nach jedem Bau bis zu zwei Minuten und wartet dann noch drei auf einen ruhigen Augenblick: Das ist dann kein Fehler)
    for (; ticks < 5400 && !standing() && (done || !isSettled("overworld", cx, cz)); ticks += 10) {
      await wait(10);
      if (!calm()) uneasy += 10;
      // (entstand nebenan inzwischen ein Dorf, rückt die Burg vielleicht zweihundert Blöcke weiter: Dann muss er mit, sonst ist er zu weit weg, und niemand baut)
      if (ticks % 400 || done) continue;
      const now = (await work(chores("overworld", cx, cz), "Nachsehen")).find(j => j.kinds[0] === kind)?.box;
      if (now && Math.hypot(now.x0 - box.x0, now.z0 - box.z0) > 30 && now.x0 - 100 !== Math.round(me.location.x)) {
        say(`${kind} rückte nach ${now.x0},${now.z0}`);
        me.teleport({ x: now.x0 - 100, y: 200, z: (now.z0 + now.z1) / 2 });
      }
    }
    const place = standing();
    const chunks = areas.map(([x0, z0, x1, z1]) => ((x1 >> 4) - (x0 >> 4) + 1) * ((z1 >> 4) - (z0 >> 4) + 1));
    say(`${kind}: ${place ? `steht nach ${(ticks / 20).toFixed(0)} s bei ${place.x},${place.y},${place.z}, vorhergesagt ${wx},${told?.y + 1},${wz} (${told?.biome.split(":")[1]})` : `kam nicht (Feld erledigt: ${isSettled("overworld", cx, cz)})`}; geladen: ${chunks.join(" + ") || "nichts"} Chunks${place ? "" : `; vorher ${done ? "schon erledigt" : "offen"}; ${steps.slice(-8).join(" / ")}`}`);
    // (blieb etwas hängen? Dann die Schritte, vor denen es am längsten dauerte – gerechnet ab dem Augenblick, in dem er weit genug weg war)
    if (!place && !isSettled("overworld", cx, cz)) {
      const slow = steps.map((text, i) => [when[i] - Math.max(from, when[i - 1] ?? from), when[i] - from, text]).filter(([took]) => took > 60).slice(0, 14);
      console.warn(`[KAW] MESS ${kind}, wo es stockte: ${slow.map(([took, tick, text]) => `${tick}t nach ${took}t: ${text.slice(0, 70)}`).join(" | ")}; zuletzt bei ${(when.at(-1) ?? from) - from}t von ${system.currentTick - from}t, davon unruhig ${uneasy}t`);
    }
    // (Buchten und Wachtürme dürfen ausfallen, wenn das Land nicht passt)
    if (/village|castle/.test(kind) && (place || uneasy < ticks * 0.2)) ok(place, `${kind} steht (unruhig ${uneasy} von ${ticks} Ticks)`);
    // (hat die Geschichte ihm genau dieses Dorf als Ziel genannt, ist es versprochen und darf näher bei ihm entstehen)
    if (place && !asked.has(place.id)) ok(away(place.box, me.location.x, me.location.z) >= 72, `${kind}: ${away(place.box, me.location.x, me.location.z).toFixed(0)} Blöcke von ihm entfernt`);
  }
  // Wo jemand gebaut hat, baut niemand
  const village = await work((function* () {
    for (const [cx, cz] of rings(9, 30)) {
      const told = yield* foretell(dimension, "land", cx, cz);
      yield;
      if (told && !told.natural && !isSettled("overworld", cx, cz)) return { ...told, cx, cz };
    }
    return undefined;
  })(), "Dorf");
  if (ok(village, "noch ein Dorf")) {
    const { box, cx, cz, kind } = village, x = Math.round((box.x0 + box.x1) / 2), z = Math.round((box.z0 + box.z1) / 2);
    await withLoaded(dimension, { x0: x - 8, z0: z - 8, x1: x + 8, z1: z + 8 }, async () => {
      dimension.setBlockType({ x, y: 200, z }, "minecraft:stone");
      me.teleport({ x: x + 0.5, y: 201, z: z + 0.5 });
      me.setGameMode("Survival");
      me.getComponent("minecraft:inventory").container.setItem(0, new ItemStack("minecraft:cobblestone", 8));
      me.selectedSlotIndex = 0;
      await wait(100);
      await act("useOnBlock", 0, { x, y: 200, z }, "East");
      await wait(20);
      ok(dimension.getBlock({ x: x + 1, y: 200, z })?.typeId === "minecraft:cobblestone", "der Spieler hat dort einen Block gesetzt");
    }, "probe");
    me.setGameMode("Creative");
    me.teleport({ x: box.x0 - 100, y: 200, z });
    await wait(400);
    ok(![...cellPlaces("overworld", cx, cz)].some(place => place.kind === kind && !asked.has(place.id)), `${kind}: Dort baut niemand mehr`);
  }
  stop(heed);
  watchBuilding(undefined);
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
}, { seconds: 960 });
