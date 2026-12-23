// Proben des Schaukastens (nur mit --schau --proben): einmal durch den ganzen Rundgang, dann jede Seite einmal aufschlagen.
import { BlockVolume } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { openHub } from "../core/hub.js";
import { answers, probe } from "../tests/lib/probe.js";
import { byHand, groups } from "./index.js";
import { start, STATIONS, tourOf } from "./tour.js";

byHand();
/** Womit die Fenster des letzten Teils beantwortet werden. */
const REPLIES = { "Liste mit Bildern": [undefined], "Lange Liste": [undefined], Handel: ["kaw.trade.bye"], Formular: [["Müller", true, 2, 8]], "Ja oder Nein": [true], "Text mit Überschriften": ["Schließen"] };
probe("Rundgang", async ({ ok, player, dimension, at, wait }) => {
  const { me, act } = await player({ mode: "Creative" }), bag = me.getComponent("minecraft:inventory").container;
  // Die Platte der Proben schwebt; der Rundgang steht auf der Wiese der flachen Welt. Um einen Probenspieler herum lädt der Server nichts von selbst
  for (const [i, area] of ["-48 0 -48 47 0 47", "-48 0 48 47 0 143", "48 0 -48 143 0 47", "-144 0 -96 -65 0 -1", "-144 0 0 -65 0 95"].entries()) dimension.runCommand(`tickingarea add ${area} schau${i} true`);
  dimension.runCommand(`fill ${at.x - 16} ${at.y - 1} ${at.z - 16} ${at.x + 16} ${at.y - 1} ${at.z + 16} air`);
  me.teleport({ x: 0.5, y: -59, z: 0.5 });
  for (let t = 0; t < 60 && !(me.isOnGround && dimension.isChunkLoaded({ x: 96, y: 0, z: 0 }) && dimension.isChunkLoaded({ x: -96, y: 0, z: 64 })); t++) await wait(5);
  const ground = dimension.getTopmostBlock({ x: 0, z: 0 });
  ok(ground?.y === -61, `flache Welt: oben ${ground?.typeId} bei ${ground?.y}, er steht bei ${Math.round(me.location.y)}`);
  start(me);
  let most = 0, slow = 0;
  for (const [i, station] of STATIONS.entries()) {
    const tour = tourOf(me), now = tour?.visit;
    if (!ok(tour?.i === i, `${station.name}: steht bei ${tour?.i} statt ${i}`)) return;
    if (REPLIES[station.name]) answers(me, REPLIES[station.name]);
    const from = Date.now();
    // jede Ansicht einmal, höchstens sechs Sekunden – Drache, Boss und Häuser so lange, bis sie „alles gesehen“ melden
    const long = !station.views, path = [];
    for (let t = 0; t < (long ? 640 : 400) && !now.rounds; t += 5) {
      await wait(5);
      const big = now.spawned[0];
      if (long && big?.isValid) path.push([big.location.x - now.at(0, 0).x, big.location.y - now.at(0, 0).y, big.location.z - now.at(0, 0).z].map(n => Math.round(n)));
      if (now.station.views) now.remain = Math.min(now.remain, 6);          // die Ansichten schneller durchblättern
      most = Math.max(most, me.dimension.getEntities({ tags: ["kaw_schau"] }).length);
    }
    ok(now.rounds > 0, `${station.name}: wird nicht fertig (${now.note ?? ""}, Ansicht ${now.view})`);
    if (station.views) ok(!!now.thing === false || !!bag.getItem(0) || !!me.getComponent("minecraft:equippable").getEquipment("Offhand"), `${station.name}: leere Hände`);
    slow = Math.max(slow, Date.now() - from);
    console.warn(`[KAW] MESSUNG ${i + 1} ${station.name}: ${Math.round((Date.now() - from) / 100) / 10} s, ${me.dimension.getEntities({ tags: ["kaw_schau"] }).length} Wesen, bei ${Math.round(me.location.x)} ${Math.round(me.location.y)} ${Math.round(me.location.z)}`);
    if (/Drache|Asterion/.test(station.name)) {
      const span = axis => [Math.min(...path.map(p => p[axis])), Math.max(...path.map(p => p[axis]))];
      console.warn(`[KAW] MESSUNG   er war zwischen Ost ${span(0)}, Höhe ${span(1)}, Süd ${span(2)}`);
      if (/fliegend/.test(station.name)) ok(span(1)[1] > 6 && span(1)[1] < 25 && Math.abs(span(0)[1]) < 40 && span(2)[1] < 50, `${station.name}: verlässt das Bild`);
      if (/Asterion/.test(station.name)) ok(span(0)[1] - span(0)[0] > 6 && Math.max(...span(0).map(Math.abs)) < 18, `${station.name}: steht oder läuft weg`);
    }
    if (now.house) {
      const { x, y, z } = now.at(0, 0), box = new BlockVolume({ x: x - 16, y, z: z - 16 }, { x: x + 16, y: y + 20, z: z + 16 }), blocks = filter => [...dimension.getBlocks(box, filter, true).getBlockLocationIterator()];
      const built = blocks({ excludeTypes: ["minecraft:air"] }), doors = built.filter(p => /door$/.test(dimension.getBlock(p).typeId)).map(p => [p.x - Math.floor(x), p.y - y, p.z - Math.floor(z)]);
      console.warn(`[KAW] MESSUNG   ${built.length} Blöcke, Türen ${JSON.stringify(doors.slice(0, 8))}, der Spieler steht bei Süd ${Math.round(me.location.z - z)}`);
      ok(built.length > 150, `${station.name}: nur ${built.length} Blöcke`);
    }
    if (i === 3) {
      me.selectedSlotIndex = 7;                                         // „hier stimmt etwas nicht“
      await wait(8);
      ok(tour.wrong.size === 1 && me.selectedSlotIndex === 0, `Merken: ${[...tour.wrong]}, Platz ${me.selectedSlotIndex}`);
    }
    if (i === STATIONS.length - 1) answers(me, ["frei umsehen"]);
    me.selectedSlotIndex = 8;                                           // weiter
    await wait(8);
    ok(!now.spawned.some(entity => entity.isValid), `${station.name}: räumt nicht auf`);
  }
  ok(!tourOf(me) && me.getGameMode() === "Creative", "der Rundgang endet nicht");
  ok(most <= 12, `${most} Wesen zugleich`);
  ok(me.dimension.getEntities({ tags: ["kaw_schau"] }).length === 0, "es blieb etwas stehen");
  await act("sneak", false);
}, { seconds: 420 });

probe("Schaukasten", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player({ mode: "Creative" });
  const count = () => dimension.getEntities({ tags: ["kaw_schau"] }).length;
  for (const [name, ids] of groups()) {
    for (let page = 0; page * 12 < ids.length; page++) {
      answers(me, ["alles einzeln", name, page]);
      await openHub(me);
      const wanted = Math.min(12, ids.length - page * 12);
      for (let i = 0; i < 40 && count() < wanted; i++) await wait(1);
      ok(count() >= wanted, `${name}, Seite ${page + 1}: ${count()} von ${wanted} (${ids.slice(page * 12, page * 12 + 12).join(" ")})`);
    }
  }
  answers(me, ["alles einzeln", "Alle Wesen"]);
  await openHub(me);
  ok(count() === 0, "wegräumen");
  for (let page = 0; page < 8; page++) {
    answers(me, ["alles einzeln", "Blöcke", page]);
    await openHub(me);
    await wait(60);
  }
  ok(true);
  answers(me, ["alles einzeln", "Rüstung", 0]);
  await openHub(me);
  ok(me.getComponent("minecraft:equippable").totalArmor > 0, "Rüstung angelegt");
  answers(me, ["alles einzeln", "Waffen", 1]);
  await openHub(me);
  ok(me.getComponent("minecraft:inventory").container.getItem(3), "Waffen in der Leiste");
  for (const [row, page] of [["Umhang", 0], ["Umhang", 1], ["Umhang", 3], ["Umhang", 4], ["Umhang", 5], ["Teilchen"], ["Heldenleiste"], ["Tag oder Nacht"], ["Tag oder Nacht"]]) {
    answers(me, ["alles einzeln", row, page].filter(x => x !== undefined));
    await openHub(me);
    await wait(10);
  }
  ok(ask("hero_level", { player: me }, 0) > 0, `Heldenstufe ${ask("hero_level", { player: me }, 0)}`);
}, { seconds: 120 });
