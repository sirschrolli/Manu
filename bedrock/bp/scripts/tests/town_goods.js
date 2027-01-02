// Alles, was Händler führen, was der Markt nimmt, was satt macht und was der Baumeister verbaut, gibt es auf Bedrock wirklich – mit Namen und Bild.
import { ItemTypes } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { iconOf, nameOf } from "../core/icons.js";
import { goods, label } from "../core/trade.js";
import * as GOODS from "../data/town_goods.js";
import { OFFERS } from "../data/town_trades.js";

probe("town_goods", async ({ ok, wait }) => {
  const wares = OFFERS.flatMap(row => [row[0], row[2]]).filter(Array.isArray), ids = {
    Händler: wares.map(([id]) => id), Markt: Object.keys(GOODS.MARKET), Essen: Object.keys(GOODS.FOOD), Baustoffe: Object.keys(GOODS.MATERIAL),
    Architekt: GOODS.PRECIOUS.filter(id => !/lit_/.test(id)),
  };
  for (const [what, all] of Object.entries(ids)) {
    const wrong = [...new Set(all)].filter(id => !ItemTypes.get(id) && id !== "minecraft:written_book");   // (das nennt das Spiel nicht)
    ok(!wrong.length, `${what}: ${wrong.length} Kennungen gibt es auf Bedrock nicht: ${wrong.join(", ")}`);
    await wait(1);
  }
  // jeder Stapel lässt sich herstellen und heißt etwas
  const failed = new Set(), nameless = new Set(), bare = new Set();
  let i = 0;
  for (const ware of wares) {
    if (++i % 60 === 0) await wait(1);
    try {
      if (!ware[2]?.special && !goods(ware)) failed.add(JSON.stringify(ware));
    } catch (error) {
      failed.add(`${JSON.stringify(ware)} (${error})`);
    }
    const name = JSON.stringify(label(ware));
    if (name.includes(`"${ware[0]}"`)) nameless.add(ware[0]);
    if (!ware[2] && !iconOf(ware[0])) bare.add(ware[0]);
  }
  ok(!failed.size, `Nicht herzustellen: ${[...failed].slice(0, 12).join(" | ")}`);
  ok(!nameless.size, `Ohne Namen: ${[...nameless].join(", ")}`);
  ok(!bare.size, `Ohne Bild: ${[...bare].join(", ")}`);
  for (const id of ids.Markt) nameOf(id);
}, { seconds: 60 });
