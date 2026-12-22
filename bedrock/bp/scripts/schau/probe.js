// Probe des Schaukastens (nur mit --schau --proben): jede Seite einmal aufschlagen.
import { ask } from "../core/bus.js";
import { openHub } from "../core/hub.js";
import { answers, probe } from "../tests/lib/probe.js";
import { groups } from "./index.js";

probe("Schaukasten", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player({ mode: "Creative" });
  const count = () => dimension.getEntities({ tags: ["kaw_schau"] }).length;
  for (const [name, ids] of groups()) {
    for (let page = 0; page * 12 < ids.length; page++) {
      answers(me, ["Schaukasten", name, page]);
      await openHub(me);
      const wanted = Math.min(12, ids.length - page * 12);
      for (let i = 0; i < 40 && count() < wanted; i++) await wait(1);
      ok(count() >= wanted, `${name}, Seite ${page + 1}: ${count()} von ${wanted} (${ids.slice(page * 12, page * 12 + 12).join(" ")})`);
    }
  }
  answers(me, ["Schaukasten", "Alle Wesen"]);
  await openHub(me);
  ok(count() === 0, "wegräumen");
  for (let page = 0; page < 8; page++) {
    answers(me, ["Schaukasten", "Blöcke", page]);
    await openHub(me);
    await wait(60);
  }
  ok(true);
  answers(me, ["Schaukasten", "Rüstung", 0]);
  await openHub(me);
  ok(me.getComponent("minecraft:equippable").totalArmor > 0, "Rüstung angelegt");
  answers(me, ["Schaukasten", "Waffen", 1]);
  await openHub(me);
  ok(me.getComponent("minecraft:inventory").container.getItem(3), "Waffen in der Leiste");
  for (const [row, page] of [["Umhang", 0], ["Umhang", 1], ["Umhang", 3], ["Umhang", 4], ["Umhang", 5], ["Teilchen"], ["Heldenleiste"], ["Tag oder Nacht"], ["Tag oder Nacht"]]) {
    answers(me, ["Schaukasten", row, page].filter(x => x !== undefined));
    await openHub(me);
    await wait(10);
  }
  ok(ask("hero_level", { player: me }, 0) > 0, `Heldenstufe ${ask("hero_level", { player: me }, 0)}`);
}, { seconds: 120 });
