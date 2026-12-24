// Das Intro „Das Siegel“: Schauplatz, Kamera, Darsteller, Untertitel, Titel, Überspringen – und dass danach nichts zurückbleibt.
import { world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { hurt } from "../core/combat.js";
import { marked } from "../core/screen.js";
import { introAt, introOf, play, seen, watching } from "../story/intro/index.js";
import * as T from "../story/intro/times.js";
import { own, resetPlayer } from "../story/state.js";
import { probe } from "./lib/probe.js";

const life = entity => entity.getComponent("minecraft:health").currentValue;
const actors = dimension => dimension.getEntities({ families: ["kaw_vision"] }).length;

probe("Intro", async ({ ok, equal, player, dimension, at, wait }) => {
  const time = world.getAbsoluteTime(), { me: anna, act } = await player({ name: "Annika" });
  const { me: bert, act: bertAct } = await player({ name: "Bertram", at: { x: at.x + 4.5, y: at.y, z: at.z + 0.5 } });
  try {
    for (const person of [anna, bert]) {
      resetPlayer(person);
      own.of(person).flags = [];
    }
    let over = 0;
    play([anna, bert], { staged: true, done: () => over++ });
    ok(watching(anna) && watching(bert) && ask("waiting", { player: bert }), "der Vorhang ist zu");
    for (let i = 0; i < 100 && !introOf(anna)?.t; i++) await wait(5);
    const { stage } = introOf(anna) ?? {};
    ok(stage, "es beginnt");
    if (!stage) return;
    ok(stage.known > 0.8, `das Land ist erkundet: ${Math.round(stage.known * 100)} %`);
    ok(stage.hover >= stage.center.y + 27 && stage.hover < stage.center.y + 110 && Math.abs(stage.soldiers.y - at.y) < 12, `Schauplatz: Mitte ${stage.center.y}, Heer ${stage.soldiers.y}, Drachen ${stage.hover}`);
    const before = life(anna);
    hurt(anna, 5);
    await wait(3);
    equal(life(anna), before, "dabei geschieht niemandem etwas");
    const screen = () => JSON.stringify(marked(anna, "kaw:intro") ?? "");
    ok(screen().startsWith('["t0'), "Balken oben und unten, noch kein Titel");

    // --- durch die Bilder: zu jedem Augenblick das Richtige
    const to = async (seconds, ticks = 12) => {
      introAt(anna, seconds);
      await wait(ticks);
      return introOf(anna) ?? {};
    };
    let now = await to(T.LINES[0][0] + 0.2);
    equal([now.line, now.segment, now.actors.length], [0, 0, 0], "Morgen: erste Zeile, niemand da");
    now = await to(T.riseEnd - 1);
    equal(now.actors, ["nyxar"], "Nyxar steigt auf");
    now = await to(T.arriveEnd + 0.6);
    equal([now.actors.length, now.line, now.segment], [7, 2, 1], "sechs Drachen und Nyxar");
    now = await to(T.beamStart + 1);
    equal(actors(dimension), 7, "sieben Darsteller in der Welt");
    ok(world.getTimeOfDay() > 12000, `der Himmel ist finster: ${world.getTimeOfDay()}`);
    now = await to(T.seal + 0.2);
    equal([now.actors.includes("nyxar"), now.actors.length, now.line], [false, 6, 3], "das Siegel ist geschmiedet");
    ok(world.getTimeOfDay() < 6000, `und es wird Tag: ${world.getTimeOfDay()}`);
    now = await to(T.closeUp + 1);
    equal([now.segment, now.actors.length], [3, 6], "ganz nah: Pyrrhon");
    now = await to(T.montageStart + 0.1, 3);
    equal(now.segment, 5, "die schnellen Schnitte");
    now = await to(T.swallowStart + 0.8);
    equal([now.actors, now.segment, now.line], [["nyxar"], 11, 5], "das Siegel bricht");
    now = await to(T.hopeStart + 1);
    equal([now.actors.length, now.segment, now.line], [0, 12, 6], "der Horizont");
    now = await to(T.homeStart + 0.5);
    equal([now.segment, now.line], [13, 7], "das eigene Heer");
    ok(now.soldiers >= 7, `es steht bereit: ${now.soldiers}`);
    now = await to(T.flyover + 0.5);
    equal([now.actors, now.line], [[0], 9], "Pyrrhon zieht darüber hinweg");
    for (const scene of T.SCENES) {
      now = await to(scene.from + 0.6);
      equal([now.segment, now.actors.length, now.line], [20 + T.SCENES.indexOf(scene), { ride: 3, break: 0, light: 6 + 1, morning: 0 }[scene.kind], -1], `Schlussbild ${scene.kind}`);
    }
    now = await to(T.TITLE + 0.5);
    ok(screen().startsWith('["t1') && !screen().includes("intro.skip") && now.actors.length === 3, "der Titel, drei Drachen ziehen zum Horizont");
    equal(now.faults, 0, "kein Fehler");
    ok(over === 0, "noch nicht vorbei");
    introAt(anna, T.LENGTH);
    for (let i = 0; i < 20 && watching(anna); i++) await wait(2);
    equal([over, watching(anna), watching(bert), seen(anna), actors(dimension)], [1, false, false, true, 0], "vorbei: alles wieder wie vorher");
    ok(!marked(anna, "kaw:intro") && !anna.getEffect("invisibility") && !anna.getEffect("night_vision"), "Schirm und Wirkungen sind weg");

    // --- Überspringen: Einer allein aus der Gruppe genügt nicht, der Gastgeber schon
    play([anna, bert], { done: () => over++ });
    for (let i = 0; i < 100 && !introOf(anna)?.t; i++) await wait(5);
    introAt(anna, 5);
    await bertAct("sneak", true);
    await wait(20);
    ok(watching(bert), "der Gast allein überspringt nicht");
    await bertAct("sneak", false);
    await act("sneak", true);
    for (let i = 0; i < 20 && watching(anna); i++) await wait(2);
    equal([over, watching(anna), watching(bert), actors(dimension)], [2, false, false, 0], "der Gastgeber überspringt für alle");
    await act("sneak", false);
  } finally {
    world.setAbsoluteTime(time);
  }
}, { seconds: 90 });
