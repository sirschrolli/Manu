// Stärke und Schwäche wie in Java (core/window.js), Javas Schlagkraft an Bossen (boss/core/swing.js) und das Leben vor einem ungeheuren Treffer (core/damage.js), kurz gefasst.
// Alles davon – jeder Boss, jede Stufe, jede Gestalt – prüft tests/lang/staerke_alle.js.
import { stage } from "./lib/boss.js";
import { probe } from "./lib/probe.js";
import { SWORD, brew, byScript, matrix, rhythm, say, schrolliDue, schrolliForms, trialOf, wield } from "./lib/staerke.js";

probe("staerke", async t => {
  const wrong = [], lines = [], lane = async (x, name) => {
    const place = await stage(t.dimension, { x, size: 24 }), { at } = place, hero = await t.player({ name, at: { x: at.x + 3, y: at.y, z: at.z } });
    hero.me.addEffect("health_boost", 24000, { amplifier: 199, showParticles: false });
    wield(hero.me, "minecraft:diamond_sword");
    return { ...place, ...hero };
  };
  await Promise.all([
    (async () => {
      const place = await stage(t.dimension, { x: 5100, size: 24 }), { at } = place, hero = await t.player({ name: "Hieb5100", at: { x: at.x + 2, y: at.y, z: at.z } });
      await matrix(t, hero, at, ["Survival", "Creative"], [[undefined, 0, 1], ["minecraft:diamond_sword", 0, SWORD]], [0, 2, 256, -1]);
      await byScript(t, hero, at, [-1, 256]);
      brew(hero.me, 0);
      place.clean();
    })(),
    // ein Boss: je Hieb ohne Stärke und mit Stärke 10, dann mit Stärke 256, bis er fällt
    (async () => {
      const place = await lane(5400, "Hieb5400");
      await trialOf(t, "stone_keeper", place, wrong, lines);
      place.clean();
    })(),
    (async () => {
      const place = await lane(5700, "Hieb5700");
      await rhythm(t, place, place.at, [["minecraft:diamond_sword", 7, 8, 12.5]], [10, 15]);
      place.clean();
    })(),
    // Schrolli: die zweite Hälfte seiner ersten Gestalt, denn kein Treffer zählt mehr als ein Zwanzigstel
    (async () => {
      const due = schrolliDue() / 2, [hits] = await schrolliForms(t, "Survival", 256, 6300, { only: 1, from: 0.5 });
      t.ok(Math.abs(hits - due) <= 1.5, `Schrolli, Stärke 256: ${hits} Schläge für die halbe Gestalt statt ${due}`);
    })(),
  ]);
  say("ein Boss", lines);
  t.equal(wrong, [], "Steinwächter");
}, { seconds: 90 });
