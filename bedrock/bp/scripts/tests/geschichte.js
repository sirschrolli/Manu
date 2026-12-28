// Die ganze Geschichte an einem Stück: Alles, was sonst Tage dauert, wird nachgestellt – Kapitel, Schranken, Siegelkreis, Erzähler, Chronik.
import { BlockPermutation, DimensionTypes, ItemStack } from "@minecraft/server";
import { openAdmin } from "../core/admin.js";
import { ask, emit, on } from "../core/bus.js";
import { pretendDevice } from "../core/device.js";
import { openHub } from "../core/hub.js";
import { openGauge } from "../boss/core/gauge.js";
import { windowOpen } from "../core/menu.js";
import { marked } from "../core/screen.js";
import { free } from "../core/text.js";
import { find } from "../progress/catalogue.js";
import { pending, toast } from "../progress/toast.js";
import { openChronicle } from "../story/chronicle.js";
import { mayEnter, mayFight } from "../story/gate.js";
import { lost, recall } from "../story/keepsakes.js";
import { aim, pointer, target } from "../story/guide.js";
import { worldName } from "../story/names.js";
import { queue, showing, silence, waiting } from "../story/narrator.js";
import { BREAK_TICKS, insert, plates, RING, SHATTER, socketOf } from "../story/seal.js";
import { current, defeated, has, lair, own, reach, resetPlayer, resetWorld, seal } from "../story/state.js";
import { skipQuiet, update } from "../story/track.js";
import { answers, probe } from "./lib/probe.js";

const BOOK = "kingdomsatwar:chronicle";
/** Ein Boss, den es nicht mehr gibt (nur seine Kennung zählt). */
const fake = id => ({ id: "probe", typeId: id, isValid: false });
const holds = (player, id) => {
  const { container } = player.getComponent("minecraft:inventory");
  for (let i = 0; i < container.size; i++) if (container.getItem(i)?.typeId === id) return i;
  return -1;
};

probe("Geschichte", async ({ ok, equal, player, dimension, at, wait }) => {
  resetWorld();
  const chapters = [];
  on("story", ({ player, chapter }) => player.name === "Erzaehlprobe" && chapters.push(chapter));
  const { me, act } = await player({ name: "Erzaehlprobe", at: { x: at.x + 0.5, y: at.y, z: at.z + 9.5 } });
  const now = () => current(me).id;
  const step = async (ticks = 2) => {
    skipQuiet(me);
    update(me);
    await wait(ticks);
  };

  // --- Beginn: Die Chronik liegt im Inventar, das erste Kapitel schlägt sich auf, und die Karte steht
  await wait(30);
  ok(holds(me, BOOK) >= 0, "Chronik im Inventar");
  ok(me.getComponent("minecraft:inventory").container.getItem(holds(me, BOOK))?.keepOnDeath, "Chronik bleibt nach dem Tod");
  await step(20);
  equal(now(), "kingdom", "erstes Kapitel");
  // steht gerade ein großer Titel in der Bildmitte (ein neues Reich, ein Ereignis), wartet die Karte, bis er verblasst ist
  const until = async (test, ticks = 400) => {
    for (let i = 0; i < ticks / 5 && !test(); i++) await wait(5);
    return test();
  };
  if (!ok(await until(() => showing(me)?.chapter === "kingdom"), "Titelkarte steht")) console.warn(`[KAW] Karte fehlt: Fenster ${windowOpen(me)}, Titel frei ${free(me, "title")}, wartend ${waiting(me)}, Karte ${own.of(me).card}`);
  ok(await until(() => showing(me)?.line === "kingdom", 80), "der Erzähler spricht");
  // solange die Karte steht, wartet jedes Kärtchen oben rechts: In schmalen Fenstern lägen beide übereinander
  toast(me, find("bestiary/seen_deer"));
  await wait(12);
  equal([!!ask("chapter_card", { player: me }), !!marked(me, "kaw:toast"), pending(me) > 0], [true, false, true], "Kärtchen wartet auf die Titelkarte");

  // --- Zu früh am Siegelkreis: Die Steine schweigen, aber die Chronik merkt es sich
  const center = { x: at.x, y: at.y - 1, z: at.z };
  const put = (place, id, states) => dimension.setBlockPermutation(place, BlockPermutation.resolve(`kingdomsatwar:${id}`, states));
  for (const element of RING) put(socketOf(center, element), "seal_socket", { "kaw:element": element, "kaw:filled": false });
  for (const [i, place] of plates(center).entries()) put(place, "seal_plate", { "kaw:x": i % 5, "kaw:z": Math.floor(i / 5) });
  put({ x: center.x, y: center.y, z: center.z - 8 }, "seal_inlay", { "kaw:element": "fire", "kaw:lit": false });
  emit("place_entered", { player: me, id: "seal_circle", first: true, center });
  ok(has(me, "saw_circle") && !has(me, "found_circle"), "zu früh am Kreis");
  equal(now(), "kingdom", "noch immer Kapitel I");
  ok(!mayFight(me, "kingdomsatwar:fire_dragon_boss"), "Drache noch verschlossen");
  ok(!ask("may_enter", { player: me, id: "the_void" }, true) && mayEnter(me, "the_void", { through: true }), "Riss nur durch einen fremden");

  // --- Kapitel I: Siedlung und erster Getreuer; der Kreis fällt einem dann von selbst ein
  emit("town_founded", { player: me, town: {} });
  equal(now(), "kingdom", "nur die Siedlung genügt nicht");
  emit("recruited", { player: me, id: "soldier" });
  await step();
  equal(now(), "dragon_1", "erinnert sich an den Kreis");
  ok(mayFight(me, "fire_dragon_boss"), "Drachen lassen sich wecken");
  ok(!mayFight(me, "shadow_dragon_boss", { quiet: true }), "Nyxar noch nicht");

  // --- Kapitel III bis VIII: sechs Drachen, sechs Splitter
  for (const [i, element] of RING.entries()) {
    emit("boss_started", { boss: fake(`kingdomsatwar:${element}_dragon_boss`), id: `kingdomsatwar:${element}_dragon_boss`, players: [me] });
    equal(lair(element).phase, 1, `${element} ist wach`);
    emit("boss_defeated", { boss: fake(`kingdomsatwar:${element}_dragon_boss`), id: `kingdomsatwar:${element}_dragon_boss`, players: [me] });
    equal(defeated(), i + 1, `${element} ist frei`);
    equal(now(), `dragon_${Math.min(6, i + 2)}`, `Kapitel nach Drache ${i + 1}`);
    if (i === 0) {
      // den ersten Splitter setzt der Spieler selbst ein – erst den falschen, dann den richtigen
      const socket = socketOf(center, element);
      me.teleport({ x: at.x + 0.5, y: at.y, z: at.z - 8.5 });
      const { container } = me.getComponent("minecraft:inventory");
      me.selectedSlotIndex = 0;
      container.setItem(0, new ItemStack("kingdomsatwar:ice_seal_shard"));
      await act("interactBlock", socket);
      equal(seal.data.inserted.length, 0, "falscher Splitter");
      container.setItem(0, new ItemStack("kingdomsatwar:fire_seal_shard"));
      await wait(6);
      await act("interactBlock", socket);
      await wait(4);
      equal(seal.data.inserted, ["fire"], "Splitter eingesetzt");
      ok(!container.getItem(0), "Splitter ist verbraucht");
      ok(dimension.getBlock(socket).permutation.getState("kaw:filled"), "Sockel leuchtet");
      ok(dimension.getBlock({ x: center.x, y: center.y, z: center.z - 8 }).permutation.getState("kaw:lit"), "Bodenzeichen leuchtet");
      equal(seal.data.center, center, "Mitte des Kreises");
    } else insert(socketOf(center, element), element, me);
    // ein verlorener Splitter: Die Chronik ruft ihn zurück, aber nur, wenn ihn niemand mehr hat, und nicht zweimal gleich nacheinander
    if (i === 1) {
      equal(lost(me), [], "nichts fehlt");
      seal.data.inserted.pop();
      equal(lost(me), [`kingdomsatwar:${element}_seal_shard`], "ein Splitter fehlt");
      answers(me, ["kaw.story.lost", true]);
      await openChronicle(me);
      await wait(4);
      const slot = holds(me, `kingdomsatwar:${element}_seal_shard`);
      ok(slot >= 0 && !lost(me).length, "zurückgerufen");
      if (slot >= 0) me.getComponent("minecraft:inventory").container.setItem(slot, undefined);
      answers(me, [true]);
      await recall(me, `kingdomsatwar:${element}_seal_shard`);
      ok(holds(me, `kingdomsatwar:${element}_seal_shard`) < 0, "nicht zweimal nacheinander");
      seal.data.inserted.push(element);
      answers(me, []);
    }
  }
  await step();
  equal(now(), "dragon_6", "alle frei, Siegel noch ganz");

  // --- Der Siegelbruch
  equal(seal.data.breaking >= 0, true, "das Siegel beginnt zu brechen");
  seal.data.breaking = SHATTER - 6;
  await wait(12);
  equal(dimension.getBlock(center)?.typeId, "kingdomsatwar:shadow_portal", "das Tor steht offen");
  seal.data.breaking = BREAK_TICKS - 4;
  await wait(10);
  ok(seal.data.broken, "gebrochen");
  equal(now(), "seal", "Kapitel IX");
  ok(mayFight(me, "shadow_dragon_boss") && mayEnter(me, "shadow_world"), "Schattenwelt offen");

  // --- Hinter dem Tor
  reach(me, "entered_shadow");
  await step();
  equal(now(), "nyxar", "Kapitel X");
  emit("boss_defeated", { boss: fake("kingdomsatwar:shadow_dragon_boss"), id: "kingdomsatwar:shadow_dragon_boss", players: [me] });
  equal(now(), "crown", "Kapitel XI");
  await step();
  ok(!mayEnter(me, "kingdomsatwar:the_void"), "erst die Krone");
  emit("crowned", { player: me, town: {} });
  await step();
  equal(now(), "void", "Kapitel XII");
  ok(mayEnter(me, "the_void") && mayFight(me, "shattered_king") && !mayFight(me, "world_eater", { quiet: true }), "die Leere ist offen");
  reach(me, "entered_void");
  emit("boss_defeated", { boss: fake("kingdomsatwar:shattered_king"), id: "kingdomsatwar:shattered_king", players: [me] });
  await step();
  equal(now(), "abyss", "Kapitel XIII");
  ok(mayFight(me, "world_eater") && !mayFight(me, "schrolli", { quiet: true }), "der Weltenfresser lässt sich wecken");
  reach(me, "entered_abyss");
  emit("boss_defeated", { boss: fake("kingdomsatwar:world_eater"), id: "kingdomsatwar:world_eater", players: [me] });
  await step();
  equal(now(), "creator", "Kapitel XIV");
  ok(mayFight(me, "schrolli"), "der Altar hört");
  emit("boss_defeated", { boss: fake("kingdomsatwar:schrolli"), id: "kingdomsatwar:schrolli", players: [me] });
  await step();
  equal(now(), "end", "Epilog");
  equal(chapters, ["kingdom", "dragon_1", "dragon_2", "dragon_3", "dragon_4", "dragon_5", "dragon_6", "seal", "nyxar", "crown", "void", "abyss", "creator", "end"], "jedes Kapitel genau einmal");
  ok(waiting(me) > 5, `Karten warten der Reihe nach (${waiting(me)})`);
  silence(me);

  // --- Die Chronik: jede Seite einmal aufschlagen (mit dem Finger, da sind es Listen; das Buch prüft chronik_buch.js)
  pretendDevice(me, "Touch");
  own.of(me).places.push(["crypt", 100, -240, "overworld"], ["void_throne", 5, 5, "the_void"]);
  for (const way of [["kaw.story.read", "kaw.story.back", 0], ["kaw.story.chapters", "chapter.kingdomsatwar.dragons.short", "kaw.story.back"], ["kaw.story.places"], ["kaw.story.bosses", "kaw.story.bosses.great"],
    ["kaw.story.guide", "place.kingdomsatwar.gruft"]]) {
    answers(me, way);
    await openChronicle(me);
  }
  answers(me, ["kaw.story.menu", "kaw.story.read"]);
  await openHub(me);
  pretendDevice(me);
  equal(target(me)?.place, { x: 100, y: me.location.y, z: -240, dimension: "minecraft:overworld" }, "Wegweiser zeigt zum gewählten Ort");
  ok(JSON.stringify(pointer(me)).includes("kaw.story.guide.blocks"), "Pfeil und Entfernung");
  await wait(45);
  equal(me.locatorBar.count, 1, "Stern auf der Ortungsleiste");
  aim(me, "off");
  equal(me.locatorBar.count, 0, "Stern wieder weg");
  ok(!mayFight(me, "fire_dragon_boss") === false, "nichts schließt sich wieder");

  // --- Jede Welt hat einen Namen (fehlt einer, steht „TEXT FEHLT“ im Protokoll)
  const worlds = DimensionTypes.getAll().map(type => type.typeId);
  ok(worlds.length >= 24, `alle Welten (${worlds.length})`);
  worlds.forEach(worldName);

  // --- Verlorene Chronik: eine Werkbank benutzen – oder der Befehl
  me.getComponent("minecraft:inventory").container.clearAll();
  me.getComponent("minecraft:inventory").container.setItem(0, new ItemStack("minecraft:stick"));
  dimension.setBlockType({ x: at.x + 2, y: at.y, z: at.z - 8 }, "minecraft:crafting_table");
  await act("useOnBlock", 0, { x: at.x + 2, y: at.y, z: at.z - 8 }, "West");
  await wait(4);
  ok(holds(me, BOOK) >= 0, "Werkbank gibt die Chronik zurück");
  me.getComponent("minecraft:inventory").container.clearAll();
  ok(me.runCommand("kingdomsatwar:chronik").successCount > 0, "Befehl");
  await wait(4);
  ok(holds(me, BOOK) >= 0, "Befehl gibt die Chronik zurück");
  // --- Spielleiter: jedes Kapitel lässt sich aufschlagen, vorwärts und zurück
  for (const id of ["void", "dragon_4", "seal", "end", "kingdom", "creator", "crown", "abyss", "nyxar", "dragon_1"]) {
    answers(me, ["kaw.story.admin.chapter", `chapter.kingdomsatwar.${id}"`, true]);
    await openAdmin(me);
    equal(now(), id, `Kapitel gesetzt: ${id}`);
  }
  equal([seal.data.broken, defeated(), dimension.getBlock(center)?.typeId], [false, 0, "kingdomsatwar:seal_plate"], "das Siegel ist wieder ganz");
  silence(me);
  resetPlayer(me);
  resetWorld();
  equal(now(), "kingdom", "zurück auf Anfang");
  seal.data.center = null;      // (der Kreis der Probe steht nicht mehr)
}, { seconds: 90 });

// Fällt ein Drache, bekommen alle die nächste Titelkarte – auch wer gerade gegen einen anderen Boss kämpft. Oben steht dann dessen Leben: Die Karte wartet, Sätze und Kärtchen nicht.
probe("Geschichte: Im Bosskampf wartet die Titelkarte", async ({ ok, equal, player, dimension, wait }) => {
  const { me } = await player({ name: "Kampfprobe" });
  const until = async (test, ticks = 400) => {
    for (let i = 0; i < ticks / 5 && !test(); i++) await wait(5);
    return test();
  };
  await wait(40);
  silence(me);
  const bar = openGauge({ bar: "ice", range: 40, life: () => 0.5, at: () => ({ where: dimension, spot: me.location }) });
  if (!ok(await until(() => ask("line_busy", { player: me }, false)), "keine Bossleiste")) return bar.close();
  queue(me, { chapter: "chronicle", lines: [] });
  queue(me, { lines: ["kingdom"], patience: 900 });
  ok(await until(() => showing(me)?.line === "kingdom"), "der Erzähler spricht trotzdem");
  equal([showing(me)?.chapter, waiting(me), ask("chapter_card", { player: me })], [undefined, 1, false], "die Karte wartet und hält niemanden auf");
  toast(me, find("bestiary/seen_deer"));
  ok(await until(() => !!marked(me, "kaw:toast"), 100), "ein Kärtchen kommt auch im Kampf");
  equal(!!marked(me, "kaw:karte"), false, "nichts unter der Bossleiste");
  bar.close();
  ok(await until(() => showing(me)?.chapter === "chronicle", 900), `nach dem Kampf steht sie: ${JSON.stringify(showing(me))}, wartend ${waiting(me)}, Leiste ${ask("line_busy", { player: me }, false)}`);
  ok(!!marked(me, "kaw:karte") && !marked(me, "kaw:toast"), "… und das Kärtchen hat Platz gemacht");
  silence(me);
}, { seconds: 90 });
