// Unsere eigenen Wirkungen oben rechts am Bildschirm (Feld kaw:wirk, hero/hud.js): zu sehen, solange sie halten; kurz vor dem Ende blinken sie.
import { clear, give } from "../core/effects.js";
import { marked } from "../core/screen.js";
import { SIGNS } from "../data/effect_signs.js";
import { probe } from "./lib/probe.js";

probe("Wirkungszeichen", async ({ ok, equal, player, wait }) => {
  const { me } = await player();
  clear(me);
  await wait(10);
  const signs = () => marked(me, "kaw:wirk"), at = (name, text = signs() ?? "") => text[1 + SIGNS.indexOf(name)];
  equal([SIGNS.length, signs()], [15, undefined], "ohne Wirkung nichts");
  give(me, "well_rested", 600);
  give(me, "stone_skin", 130);
  await wait(10);
  equal([at("well_rested"), at("stone_skin"), at("bleeding"), signs()?.length], ["2", "2", "0", 16], `beide da: ${signs()}`);
  // Glück und Delfin haben kein eigenes Bild
  give(me, "luck", 200);
  await wait(10);
  equal(signs()?.replace(/0/g, ""), "w22", `ohne Bild kein Zeichen: ${signs()}`);
  const seen = new Set();
  for (let i = 0; i < 16; i++) {
    await wait(5);
    seen.add(at("stone_skin"));
  }
  ok(seen.has("1") && seen.has("2") && at("well_rested") === "2", `sie läuft aus und blinkt: ${[...seen]}`);
  await wait(30);
  for (let i = 0; i < 10 && at("stone_skin") !== "0"; i++) await wait(5);      // (auf einem langsamen Server läuft eine Wirkung ein paar Ticks länger)
  equal([at("stone_skin"), at("well_rested")], ["0", "2"], "die eine ist vorbei, die andere hält");
  clear(me);
  await wait(10);
  equal(signs(), undefined, "alle fort");
});
