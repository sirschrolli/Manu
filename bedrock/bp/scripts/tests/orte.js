// Findet die Chronik die echten Bauwerke? Siegelkreis und Nester suchen, dem Wegweiser folgen, den Kreis betreten und dort – wenn die Bauwerke
// mit im Paket sind (BAUWERKE=1) – den ersten Splitter in einen echten Sockel setzen.
import { ItemStack } from "@minecraft/server";
import { ask, on } from "../core/bus.js";
import { flat } from "../core/vec.js";
import { revealPlaces, setChapter } from "../story/admin.js";
import { ELEMENTS } from "../story/chapters.js";
import { pointer, target } from "../story/guide.js";
import { whereabouts } from "../story/locate.js";
import { silence } from "../story/narrator.js";
import { plates, RING, socketOf } from "../story/seal.js";
import { isFirm } from "../world/ground.js";
import { current, has, lair, own, resetPlayer, resetWorld, seal } from "../story/state.js";
import { watchBuilding } from "../world/load.js";
import { prepareUnique } from "../world/plan.js";
import { probe } from "./lib/probe.js";

probe("Orte", async ({ ok, equal, player, dimension, at, wait }) => {
  resetWorld();
  seal.data.center = null;
  const { me, act } = await player({ name: "Ortskunde" });
  await prepareUnique();
  const ids = ["seal_circle", ...ELEMENTS.map(element => `${element}_dragon_lair`)];
  const find = id => ask("locate", { id, from: me.location, dimension: "minecraft:overworld" });
  for (let i = 0; i < 40 && !ids.every(find); i++) await wait(5);
  const found = Object.fromEntries(ids.map(id => [id, find(id)]));
  equal(ids.filter(id => !found[id]), [], "Siegelkreis und alle sechs Nester gefunden");
  console.warn(`[KAW] Orte: ${ids.map(id => `${id} ${found[id] && Math.round(Math.hypot(found[id].x, found[id].z))}`).join(", ")}`);
  ok(!ask("locate", { id: "gibt_es_nicht", from: me.location, dimension: "minecraft:overworld" }), "Unbekanntes bleibt unbekannt");

  // --- der Wegweiser zeigt nacheinander zum Kreis und zum nächsten Nest
  setChapter(me, "chronicle");
  equal(current(me).id, "chronicle", "Kapitel II");
  ok(target(me) && Math.abs(target(me).place.x - found.seal_circle.x) < 1, "zum Siegelkreis");
  ok(JSON.stringify(pointer(me)).includes("kaw.story.guide.blocks"), "mit Entfernung");
  setChapter(me, "dragon_1");
  const nearest = ELEMENTS.map(element => find(`${element}_dragon_lair`)).sort((a, b) => flat(me.location, a) - flat(me.location, b))[0];
  equal([target(me)?.place.x, target(me)?.place.z], [nearest.x, nearest.z], "zum nächsten Nest");
  setChapter(me, "chronicle");
  silence(me);

  // --- hingehen: Der Kreis entsteht, die Geschichte merkt es
  const built = [], steps = [];
  on("place_built", ({ place }) => built.push(place.kind));
  watchBuilding(text => steps.push(text));
  me.setGameMode("Creative");
  me.teleport({ x: found.seal_circle.x + 0.5, y: 200, z: found.seal_circle.z + 0.5 });
  for (let i = 0; i < 160 && !whereabouts("seal_circle", me.location, "minecraft:overworld")?.standing; i++) {
    await wait(10);
    const now = whereabouts("seal_circle", me.location, "minecraft:overworld");
    if (now && flat(me.location, now) > 100) me.teleport({ x: now.x + 0.5, y: 200, z: now.z + 0.5 });      // es wurde ein Feld weiter verlegt
  }
  watchBuilding(undefined);
  const circle = whereabouts("seal_circle", me.location, "minecraft:overworld");
  if (!ok(circle?.standing, `der Siegelkreis steht (${built.join(", ")})`)) console.warn(`[KAW] Orte: ${steps.slice(-30).join(" / ")}`);
  else {
    const center = { x: circle.x, y: circle.y, z: circle.z };
    dimension.runCommand(`tickingarea add circle ${center.x} 0 ${center.z} 3 kaw_probe_kreis true`);
    me.teleport({ x: center.x + 0.5, y: center.y + 1, z: center.z - 8.5 });
    me.setGameMode("Survival");
    await wait(50);
    ok(has(me, "found_circle"), "der Siegelkreis ist gefunden");
    equal(current(me).id, "dragon_1", "Kapitel III beginnt");
    ok(own.of(me).places.some(([place]) => place === "seal_circle"), "steht in der Chronik");
    let sockets = [];
    for (let i = 0; i < 40 && (!sockets.length || sockets.some(block => !block)); i++) {
      await wait(5);
      sockets = RING.map(element => dimension.getBlock(socketOf(center, element)));
    }
    if (sockets.every(block => block?.typeId === "kingdomsatwar:seal_socket")) {
      equal(sockets.map(block => block.permutation.getState("kaw:element")), RING, "jeder Sockel für sein Element");
      equal(plates(center).filter(place => dimension.getBlock(place)?.typeId === "kingdomsatwar:seal_plate").length, 25, "die Siegelplatte ist ganz");
      // Bricht das Siegel, wird die Platte zum Schleier: Darunter muss fester Grund liegen, sonst fiele man hindurch
      equal(plates(center).filter(place => isFirm(dimension.getBlock({ ...place, y: place.y - 1 }))).length, 25, "unter der Platte ist Grund");
      me.selectedSlotIndex = 0;
      me.getComponent("minecraft:inventory").container.setItem(0, new ItemStack("kingdomsatwar:fire_seal_shard"));
      me.teleport({ x: center.x + 0.5, y: center.y + 1, z: center.z - 9.5 });
      await wait(6);
      await act("interactBlock", socketOf(center, "fire"));
      await wait(4);
      equal(seal.data.inserted, ["fire"], "Splitter im echten Sockel");
      equal(seal.data.center, center, "Mitte erkannt");
      ok(dimension.getBlock(socketOf(center, "fire")).permutation.getState("kaw:filled"), "er leuchtet");
    } else console.warn(`[KAW] Orte: ohne Bauwerke im Paket, nur gesucht und betreten (${sockets.map(block => block?.typeId)})`);
  }
  dimension.runCommand("tickingarea remove kaw_probe_kreis");
  // --- ein Nest: Wer sich ihm nähert, entdeckt es
  me.setGameMode("Creative");
  const nest = find("nature_dragon_lair");
  me.teleport({ x: nest.x + 100, y: 180, z: nest.z });
  // (nach Nestern sieht die Geschichte nur alle drei Sekunden)
  for (let i = 0; i < 14 && !own.of(me).found.includes("nature"); i++) await wait(10);
  ok(own.of(me).found.includes("nature") && lair("nature").center, "Nest entdeckt");
  // --- alle Orte aufdecken
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  await wait(20);
  const before = own.of(me).places.length, start = Date.now();
  const count = await revealPlaces(me);
  console.warn(`[KAW] Orte: ${count} aufgedeckt in ${Date.now() - start} ms`);
  ok(count > 0 && own.of(me).places.length === before + count, `alle Orte aufgedeckt (${count})`);
  resetPlayer(me);
  resetWorld();
  seal.data.center = null;
}, { seconds: 300 });
