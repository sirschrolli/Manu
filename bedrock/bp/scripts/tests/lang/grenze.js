// Eine Welt aus einer früheren Fassung mit anderer Lostabelle: In jedem zweiten Streifen von 64 Blöcken steht noch, was jene setzte, dazwischen setzt der Weltgenerator, was heute dort
// stünde (tools/strecke/streifen.js). Kommt jemand von weitem, ist vorher entschieden: Was in altem Land steht, bleibt und wird ergänzt, das andere verschwindet spurlos. War schon
// jemand nah, bleiben beide.      VORHER=v104s AKTE=1.0.4 TESTS=grenze … 1700
import { world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { awake } from "../lib/wach.js";
import { decided, decision, levelOf } from "../../world/borders.js";
import { eagerly } from "../../world/climate.js";
import { formerEditions, hasOldLand, isFresh } from "../../world/era.js";
import { cornerOf, foretell } from "../../world/grid.js";
import { watchBuilding, withLoaded } from "../../world/load.js";
import { hurry, watch, work } from "../../world/pace.js";
import { PUZZLE } from "../../world/generated/puzzle.js";
import { CELL, cellPlaces, hasOpenRim, Place, pretend, spin } from "../../world/places.js";
import { glimpse, marksOf, missing, stands } from "../../world/torn.js";
import { mendNow } from "../../world/yard.js";

const HOW = ["nichts zu entscheiden", "beide bleiben", "eins weicht", "wird später entschieden"], say = text => console.warn(`[KAW] MESS ${text}`);
const name = told => (told ? `${told.kind}/${told.variant}` : "–"), nameOf = place => `${place.kind}/${place.entry.v ?? 0}`;

probe("Grenze zu früherem Land", async ({ ok, player, dimension, wait }) => {
  // (Land aus Fassungen bis 1.0.3 hat keine Bauwerke des Weltgenerators: Dann gibt es kein „früher“, und was heute dort steht, reicht über den Rand)
  const former = formerEditions().includes(1), [CX, CZ, SIDE] = JSON.parse(world.getDynamicProperty("kawprobe:gegend") ?? "[-6, -6, 6]");
  ok(hasOldLand(), `die Welt weiß, dass sie älter ist (${formerEditions()})`);
  const steps = [], fields = [], start = Date.now(), seconds = () => Math.round((Date.now() - start) / 1000);
  watchBuilding(text => /^(Rand|Rest|im Rest|angeschnitten|nachgebaut|bleibt|hier war|nicht vom|eingetragen)/.test(text) && steps.push(text));
  // (jeder einzelne Schritt, der länger als zwölf Millisekunden dauert: Art -> [wie oft, der längste])
  const slow = new Map();
  watch.slow = (what, ms) => slow.set(what, [(slow.get(what)?.[0] ?? 0) + 1, Math.max(slow.get(what)?.[1] ?? 0, ms)]);
  const { me } = await player({ mode: "Creative" });
  me.teleport({ x: CX * CELL - 700, y: 200, z: (CZ + SIDE / 2) * CELL });
  // --- was könnte wo stehen?
  for (let cx = CX; cx < CX + SIDE; cx++) for (let cz = CZ; cz < CZ + SIDE; cz++) pretend("overworld", cx, cz, "1");
  for (let cx = CX; cx < CX + SIDE; cx++) for (let cz = CZ; cz < CZ + SIDE; cz++) {
    for (const layer of ["land", "deep"]) {
      const [now, was] = (await eagerly(work((function* () {
        return [yield* foretell(dimension, layer, cx, cz, { old: true }), former ? yield* foretell(dimension, layer, cx, cz, { old: true, edition: 1 }) : undefined];
      })(), "Vorhersage"))).map(told => (told?.natural ? told : undefined));
      if (now || was) fields.push({ cx, cz, layer, now, was, two: Boolean(now && was && name(now) !== name(was)) });
    }
  }
  const twice = fields.filter(f => f.two);
  say(`${SIDE * SIDE} Felder: ${twice.length} mit zweierlei, ${fields.filter(f => f.now && f.was && !f.two).length} gleich, ${fields.filter(f => !f.now).length} nur früher, ${fields.filter(f => !f.was).length} nur heute; ${seconds()} s`);
  // --- jedes Feld wird entschieden, bevor jemand kommt; nur vor jedem vierten Streitfall steht schon jemand
  const go = awake(me, 2);
  for (const [i, f] of twice.entries()) {
    // (was schon die frühere Fassung im Verzeichnis hatte, kennt jemand: Es wird auch später noch wieder ganz)
    f.known = [...cellPlaces("overworld", f.cx, f.cz)].some(p => p.standing && p.entry.e !== undefined && nameOf(p) === name(f.was));
    f.near = i % 4 === 3;
    if (!f.near) continue;
    await go({ x: (f.now.box.x0 + f.now.box.x1) / 2 + 60, y: 200, z: f.now.box.z0 - 40 });
    await decided(dimension, f.cx, f.cz);
  }
  await go({ x: CX * CELL - 700, y: 200, z: (CZ + SIDE / 2) * CELL });
  let fresh = 0, old = 0;
  await withLoaded(dimension, { x0: CX * CELL, z0: CZ * CELL, x1: CX * CELL + 255, z1: CZ * CELL + 63 }, async () => {
    await wait(60);
    for (let a = 1; a < 15; a++) for (let b = 1; b < 3; b++) (isFresh(dimension, CX * 16 + a, CZ * 16 + b) ? fresh++ : old++);
  }, "probe");
  say(`Marken: ${fresh} Chunks neu, ${old} alt`);
  ok(fresh > 8 && old > 8, `die Streifen sind zu erkennen (${fresh} neu, ${old} alt)`);
  for (let cx = CX; cx < CX + SIDE; cx++) for (let cz = CZ; cz < CZ + SIDE; cz++) await decided(dimension, cx, cz);
  say(`entschieden nach ${seconds()} s: ${twice.map(f => `${f.cx},${f.cz} ${f.layer} ${name(f.was)}>${name(f.now)}: ${HOW[decision(f.cx, f.cz, f.layer)]}${f.known ? " (bekannt)" : ""}${f.near ? " (jemand war nah)" : ""}`).join("; ")}`);
  for (const f of twice) if (f.near && !f.known) ok(decision(f.cx, f.cz, f.layer) !== 2, `${f.cx},${f.cz} ${f.layer}: Wo schon jemand war, weicht nichts`);
  const guests = [me, (await player({ mode: "Creative" })).me];
  go.end();
  const placesIn = (cx, cz) => [...cellPlaces("overworld", cx, cz)].filter(place => place.standing), places = () => [...new Map(fields.flatMap(({ cx, cz }) => placesIn(cx, cz)).map(place => [place.id, place])).values()];
  const undone = place => place.entry.c?.length || place.entry.f;
  /** Wo noch etwas zu tun ist: Feld -> Kästen der Bauwerke, denen etwas fehlt oder die noch keiner gefunden hat */
  const open = () => {
    const out = new Map();
    for (const { cx, cz, now, was } of fields) {
      const boxes = placesIn(cx, cz).filter(undone).map(place => place.box);
      if (hasOpenRim("overworld", cx, cz)) boxes.push(...[now, was].filter(Boolean).filter(told => !placesIn(cx, cz).some(place => nameOf(place) === name(told))).map(told => told.box));
      if (boxes.length) out.set(`${cx},${cz}`, [...(out.get(`${cx},${cz}`) ?? []), ...boxes]);
    }
    return out;
  };
  say(`nach ${seconds()} s: ${places().length} eingetragen, in ${open().size} Feldern zu tun`);
  // --- jedes offene Feld bekommt Besuch, bis nichts mehr zu tun ist: mitten hin, damit jeder Chunk an der Reihe war; dann wird ergänzt
  const END = 1100, mended = new Set();
  for (let round = 0; round < 4 && open().size && seconds() < END; round++) {
    const list = [...open()];
    // (solange es eilt, fängt der Bauhof selbst nichts an: Sonst baute er im selben Augenblick dasselbe)
    await hurry(Promise.all(guests.map(async guest => {
      const walk = awake(guest);
      for (let next = list.shift(); next && seconds() < END; next = list.shift()) {
        const [key, boxes] = next;
        const [cx, cz] = key.split(",").map(Number), here = () => placesIn(cx, cz).filter(undone);
        for (const box of boxes) {
          // (langes wie ein Aquädukt braucht zwei Blicke, denn bei ihm sind nur vier Chunks ringsum geladen)
          const stops = (a, b) => (b - a > 140 ? [a + 60, b - 60] : [(a + b) / 2]);
          for (const x of stops(box.x0, box.x1)) for (const z of stops(box.z0, box.z1)) {
            await walk({ x, y: 200, z });
            for (let i = 0; i < 9 && (i < 4 || hasOpenRim("overworld", cx, cz) || here().some(place => place.entry.f)); i++) await wait(20);
          }
        }
        // (was hat sich trotz des Besuchs nicht gemeldet, und warum?)
        for (const f of fields.filter(one => one.cx === cx && one.cz === cz)) for (const told of [f.now, f.was]) {
          if (!told || placesIn(cx, cz).some(place => nameOf(place) === name(told))) continue;
          const anchor = Object.values(PUZZLE.anchors).find(a => a[0] === told.kind && a[1] === told.variant), [ax, az] = spin(anchor[2], anchor[4], told.q), x = told.x + ax, z = told.z + az, found = [];
          for (let y = -60; y < 200; y++) if (dimension.getBlock({ x, y, z })?.typeId === "kingdomsatwar:site_anchor") found.push(y);
          steps.push(`stumm ${key} ${name(told)}: Anker ${found.join(" ") || "fort"} in ${x >> 4},${z >> 4} (${dimension.getBlock({ x, y: 64, z }) ? (isFresh(dimension, x >> 4, z >> 4) ? "neu" : "alt") : "nicht geladen"}), Gast bei ${Math.round(guest.location.x)},${Math.round(guest.location.z)}`);
        }
        // (sonst wartet der Bauhof auf einen ruhigen Augenblick, und den gibt es hier nicht: angeschnitten.js prüft, dass er von selbst anfängt)
        walk.end();
        await wait(20);
        for (const place of here().filter(p => p.entry.c?.length && !mended.has(p.id))) {
          mended.add(place.id);
          const late = wait(2400).then(() => "zu lange"), how = await Promise.race([mendNow(place).catch(error => `${error}`), late]);
          if (typeof how === "string") say(`${place.kind} ${place.x} ${place.z} nicht ergänzt: ${how}`);
        }
      }
      walk.end();
    })), true);
    say(`Runde ${round + 1} nach ${seconds()} s: in ${open().size} Feldern noch zu tun`);
  }
  say(`nach ${seconds()} s: in ${open().size} Feldern noch zu tun (${[...open().keys()].join(" ")}); ${steps.length} Schritte`);
  for (let i = 0; i < steps.length; i += 8) say(steps.slice(i, i + 8).join(" | "));
  // --- nachsehen
  const totals = { ganz: 0, angeschnitten: 0, fehlt: 0, übrig: 0, beide: 0, bewohnt: 0 };
  /** Steht in einem Chunk, in dem es etwas zu erkennen gibt, das Land, in dem dieses Bauwerk entstand? */
  const rooted = async (cx, cz, told, mine) => [...(await work(marksOf(new Place("overworld", `${cx},${cz}`, { k: told.kind, v: told.variant, p: [told.x, 60, told.z], q: told.q, s: 2 })), "Spuren")).keys()]
    .some(key => isFresh(dimension, ...key.split(",").map(Number)) === mine);
  for (const { cx, cz, layer, now, was, two } of fields) {
    if (seconds() > 1600) break;
    const tales = [now, was].filter(Boolean), corner = cornerOf(tales[0].kind, tales[0].variant, tales[0].q, tales[0]), all = tales.map(told => told.box);
    const known = [...cellPlaces("overworld", cx, cz)].filter(p => p.standing && corner === cornerOf(p.kind, p.entry.v ?? 0, p.turn, p) && tales.some(t => name(t) === nameOf(p)));
    const box = { x0: Math.min(...all.map(b => b.x0)), z0: Math.min(...all.map(b => b.z0)), x1: Math.max(...all.map(b => b.x1)), z1: Math.max(...all.map(b => b.z1)) }, title = `${cx},${cz} ${layer} ${name(was)}>${name(now)}`;
    await withLoaded(dimension, { x0: box.x0 - 16, z0: box.z0 - 16, x1: box.x1 + 16, z1: box.z1 + 16 }, async () => {
      await wait(10);
      const how = two ? decision(cx, cz, layer) : 0;
      if (!known.length) {
        // (kein Stück davon liegt in dem Land, für das es bestimmt war: Dann steht dort zu Recht nichts)
        if (!(now && (await rooted(cx, cz, now, true))) && !(was && (await rooted(cx, cz, was, false)))) return;
        totals.fehlt++;
        for (const told of tales) {
          const [level] = await work(levelOf(dimension, told), "Spuren"), shape = new Place("overworld", `${cx},${cz}`, { k: told.kind, v: told.variant, p: [told.x, level, told.z], q: told.q, s: 2 }), all = await work(marksOf(shape), "Spuren");
          const best = list => { let top = [0, 0]; for (let lift = -60; lift <= 60; lift++) { const share = stands(dimension, list, lift) ?? -1; if (share > top[0]) top = [share, lift]; } return `${top[0].toFixed(2)} bei ${top[1]}`; };
          const anchor = Object.values(PUZZLE.anchors).find(a => a[0] === told.kind && a[1] === told.variant), [ax, az] = spin(anchor[2], anchor[4], told.q), column = [];
          for (let y = -60; y < 200; y++) if (dimension.getBlock({ x: told.x + ax, y, z: told.z + az })?.typeId === "kingdomsatwar:site_anchor") column.push(y);
          say(`${title}: Anker bei ${told.x + ax},${told.z + az}: ${column.join(" ") || "keiner"}; im Verzeichnis: ${[...cellPlaces("overworld", cx, cz)].map(p => `${p.key} ${nameOf(p)} ${p.entry.p} s${p.entry.s}`).join("; ") || "nichts"}; ${steps.filter(step => step.startsWith(`eingetragen ${told.kind}`)).join("; ")}`);
          say(`${title}: ${name(told)} in Höhe ${level}: ${[...all].map(([key, list]) => `${key} ${isFresh(dimension, ...key.split(",").map(Number)) ? "neu" : "alt"}${list.plain ? " Luft" : ""} ${best(list)}`).join(", ")}`);
        }
        return void ok(false, `${title}: nichts eingetragen`);
      }
      if (how === 1) {
        totals.beide++;
        // In altem Land steht das Frühere noch, in neuem das Heutige
        for (const place of known) {
          const own = await work(marksOf(place), "Spuren"), mine = nameOf(place) === name(now), here = [...own].filter(([key]) => isFresh(dimension, ...key.split(",").map(Number)) === mine), gaps = here.filter(([, list]) => missing(stands(dimension, list) ?? 0, list));
          ok(!gaps.length, `${title}: ${nameOf(place)} steht noch in seinem Land (es fehlt in ${gaps.map(([key, list]) => `${key} ${(stands(dimension, list) ?? -1).toFixed(2)}`).join(" ")} von ${here.length})`);
        }
        return;
      }
      if (known.length > 1) ok(false, `${title}: beide eingetragen (${known.map(nameOf)}, ${HOW[how]})`);
      const [place] = known, marks = await work(marksOf(place), "Spuren"), gaps = [...marks].filter(([, list]) => missing(stands(dimension, list) ?? 0, list)).map(([key]) => key);
      // (liegt im fehlenden Teil etwas, das nach Bewohnern aussieht, auch von Minecraft, bleibt es angeschnitten)
      if (gaps.length && steps.some(step => step.startsWith(`bleibt angeschnitten ${place.kind} ${place.x} ${place.z}`))) return void totals.bewohnt++;
      totals[gaps.length ? "angeschnitten" : "ganz"]++;
      ok(!gaps.length, `${title}: ${nameOf(place)} steht ganz (es fehlt in ${gaps.join(" ")} von ${marks.size}; ${HOW[how]})`);
      if (how === 2) ok(nameOf(place) === name(was), `${title}: Es bleibt, was in altem Land steht (${nameOf(place)})`);
      const other = tales.find(t => name(t) !== nameOf(place));
      if (!other) return;
      const shape = new Place("overworld", `${cx},${cz}`, { k: other.kind, v: other.variant, p: [other.x, place.y, other.z], q: other.q, s: 2 }), theirs = await work(marksOf(shape), "Spuren");
      const seen = new Set([...marks].filter(([, list]) => !missing(stands(dimension, list) ?? 0, list)).map(([key]) => key)), lift = await work(glimpse(shape, theirs, seen, [-45, 45]), "Spuren");
      if (lift !== undefined) totals.übrig++;
      ok(lift === undefined, `${title}: vom anderen ist nichts übrig (${HOW[how]})`);
    }, "probe");
  }
  say(`Ergebnis nach ${seconds()} s: ${JSON.stringify(totals)}`);
  say(`lange Schritte: ${[...slow].map(([what, [n, most]]) => `${what} ${n}-mal, höchstens ${most} ms`).join("; ") || "keine"}`);
  watch.slow = undefined;
  watchBuilding(undefined);
}, { seconds: 1680 });
