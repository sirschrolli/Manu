// Eine Welt aus einer früheren Fassung: Eine Karte weist auf ein Bauwerk, das der Weltgenerator nach der damaligen Lostabelle dort gesetzt hätte. Heute setzt er an derselben Stelle etwas
// anderes oder nichts. Es entsteht trotzdem genau dort, gedreht wie damals, und das Neue ist fort. Und eine Karte, deren Ort ganz verloren ging, findet den nächsten seiner Art.
//   VORHER=… AKTE=1.0.5 TESTS=versprechen … 1200
import { world } from "@minecraft/server";
import { goal, mapTo } from "../../finds/maps.js";
import { formerEditions } from "../../world/era.js";
import { foretell } from "../../world/grid.js";
import { watchBuilding, withLoaded } from "../../world/load.js";
import { work } from "../../world/pace.js";
import { cellPlaces, enter, entryAt, forward, Place, placeById, placesNear, STANDING } from "../../world/places.js";
import { nearest, realize } from "../../world/plan.js";
import { marksOf, missing, stands } from "../../world/torn.js";
import { probe } from "../lib/probe.js";

const say = text => console.warn(`[KAW] MESS ${text}`), alike = (a, b) => a?.kind === b?.kind && a?.variant === b?.variant;
probe("Versprochen ist versprochen", async ({ ok, equal, player, dimension, wait }) => {
  const steps = [], [edition] = formerEditions(), sorts = { anderes: 0, nichts: 0 };
  watchBuilding(text => steps.push(text));
  if (!ok(edition, "die Welt stammt aus einer früheren Fassung")) return;
  for (let cx = 30; cx < 75 && (sorts.anderes < 4 || sorts.nichts < 2); cx++) for (const [layer, cz] of [["land", -20], ["deep", -24]]) {
    const was = await work(foretell(dimension, layer, cx, cz, { old: true, edition }), "Vorhersage"), now = await work(foretell(dimension, layer, cx, cz, { old: true }), "Vorhersage");
    if (!was?.natural || alike(was, now)) continue;
    const sort = now?.natural ? "anderes" : "nichts";
    if (now && !now.natural || sorts[sort] >= (sort === "anderes" ? 4 : 2)) continue;
    sorts[sort]++;
    const slot = layer === "deep" ? "t" : "", title = `${was.kind} (heute ${now?.kind ?? "nichts"})`, place = enter("overworld", cx, cz, { k: was.kind, v: was.variant, p: [was.x, 64, was.z], s: 0, g: 1, ...(was.q && { q: was.q }), d: { mapped: true } }, slot);
    steps.length = 0;
    const start = Date.now(), real = await realize(place), far = real && Math.round(Math.hypot(real.x - was.x, real.z - was.z));
    say(`${title} bei ${was.x},${was.z}: ${real?.standing ? `steht ${far} Blöcke daneben` : "steht nicht"}, ${Math.round((Date.now() - start) / 1000)} s; ${steps.filter(s => /^Wort nicht/.test(s)).join(" | ")} ${steps.filter(s => !/^(Feld|baue nach|lade|ebne|forme)/.test(s)).slice(-5).join(" | ")}`);
    if (!ok(real?.standing && real.kind === was.kind && far === 0 && real.turn === (was.q ?? 0), `${title}: steht genau dort, gedreht wie damals (${far}, ${real?.turn} statt ${was.q})`)) continue;
    ok(real.id === place.id && real.data.mapped, `${title}: derselbe Ort, und was sich die Karte gemerkt hat, ist noch da`);
    ok(![...cellPlaces("overworld", cx, cz)].some(p => p.standing && now && p.kind === now.kind && p.id !== real.id), `${title}: das andere steht in keinem Verzeichnis`);
    await withLoaded(dimension, { x0: real.box.x0 - 16, z0: real.box.z0 - 16, x1: real.box.x1 + 16, z1: real.box.z1 + 16 }, async () => {
      for (let i = 0; i < 40 && placeById(place.id)?.entry.f; i++) await wait(10);
      const marks = await work(marksOf(real), "Spuren"), gaps = [...marks].filter(([, list]) => missing(stands(dimension, list) ?? 0, list)).map(([key]) => key);
      ok(marks.size && !gaps.length, `${title}: steht ganz (es fehlt in ${gaps.join(" ")} von ${marks.size})`);
      if (!now) return;
      const { y } = real, ghost = new Place("overworld", `${cx},${cz}`, { k: now.kind, v: now.variant, p: [now.x, now.y ?? y, now.z], q: now.q, s: STANDING }), theirs = await work(marksOf(ghost), "Spuren");
      const still = [...theirs].filter(([key, list]) => !marks.has(key) && !list.plain && !missing(stands(dimension, list) ?? 0, list)).map(([key]) => key);
      ok(!still.length, `${title}: nichts vom anderen ist übrig (${still.join(" ")})`);
    }, "probe");
  }
  ok(sorts.anderes >= 2, `genug Fälle: ${JSON.stringify(sorts)}`);
  // --- Karten, deren Ort ganz verloren ging (so hinterließ es 1.0.6)
  const { me } = await player({ name: "Kartenfreund" }), bag = me.getComponent("minecraft:inventory").container;
  const next = await nearest("charcoal_camp", dimension, { x: 2000, y: 64, z: 2000 });
  bag.setItem(3, mapTo("charcoal_camp", { x: 2000, y: 64, z: 2000, dimension: "minecraft:overworld", id: "overworld/7,7/n" }));
  ok(goal(bag.getItem(3)).lost, "ihr Ort ist nicht zu finden");
  me.selectedSlotIndex = 3;
  for (let i = 0; i < 60 && goal(bag.getItem(3))?.lost !== undefined; i++) await wait(10);
  const now = goal(bag.getItem(3));
  ok(now?.place?.kind === "charcoal_camp" && !now.lost, `sie weist jetzt auf den nächsten Köhlerplatz (${now?.x} ${now?.z}, der nächste ist ${next?.x} ${next?.z})`);
  // --- Was umziehen muss, findet seine Karte auch aus einem Fach neben dem ersten
  const target = placesNear(dimension, { x: 0, z: 0 }, 9000)[0];
  forward("overworld", 88, 88, target, "n");
  equal(placeById("overworld/88,88/n")?.id, target.id, "die Weiterleitung gilt auch für ein zweites Fach");
  equal(entryAt("overworld", 88, 88), undefined, "und legt nichts an");
  watchBuilding(undefined);
}, { seconds: 1000 });
