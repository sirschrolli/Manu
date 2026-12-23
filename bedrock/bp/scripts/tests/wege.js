// Ist alles zu bekommen? Was tools/pruefe_wege.py am Paket prüft, hier am lebenden Spiel: Jede Ware jedes Händlers ist ein echter Stapel, jede Tabelle, die
// ein Bauwerk von Minecraft leiht, gibt es – und die Wächter der Dungeons lassen Schlüssel und Trophäe fallen.
import { ItemTypes, world } from "@minecraft/server";
import { goods } from "../core/trade.js";
import { OFFERS } from "../data/town_trades.js";
import { spoils } from "../dungeon/trophies.js";
import { probe } from "./lib/probe.js";

const BORROWED = ["chests/bastion_bridge", "chests/bastion_hoglin_stable", "chests/bastion_other", "chests/bastion_treasure", "chests/dispenser_trap", "chests/trial_chambers/reward",
  "chests/trial_chambers/reward_ominous", "gameplay/fishing/junk", "gameplay/fishing/fish", "gameplay/fishing/treasure", "entities/cold_ocean_ruins_brushable_block",
  "entities/warm_ocean_ruins_brushable_block", "entities/desert_pyramid_brushable_block", "entities/trail_ruins_brushable_block_common", "entities/trail_ruins_brushable_block_rare",
  "pots/trial_chambers/corridor", "spawners/ominous/trial_chamber/consumables", "spawners/ominous/trial_chamber/key", "spawners/trial_chamber/consumables",
  "spawners/trial_chamber/items_to_drop_when_ominous", "spawners/trial_chamber/key"];

probe("Wege", async ({ equal, dimension, at, wait }) => {
  const tables = world.getLootTableManager();
  equal(BORROWED.filter(name => !tables.getLootTable(name)), [], "geliehene Tabellen von Minecraft");
  const bad = [];
  for (const [i, [give, , get]] of OFFERS.entries()) {
    for (const ware of [give, get]) {
      if (!ware) continue;
      try {
        const stack = goods(ware);
        if (!stack || !ItemTypes.get(stack.typeId)) bad.push(`${i} ${ware[0]}`);
      } catch (error) {
        bad.push(`${i} ${ware[0]}: ${error}`);
      }
    }
    if (i % 60 === 59) await wait(1);
  }
  equal(bad, [], `jede Ware ist ein echter Stapel (${OFFERS.length} Angebote)`);

  // Wächter und Endgegner
  const spot = { x: at.x + 2.5, y: at.y, z: at.z + 2.5 }, lying = () => dimension.getEntities({ type: "minecraft:item", location: spot, maxDistance: 5 });
  const fall = async (type, last) => {
    spoils({ dimension, index: 9999, data: { guards: [{ type: `kingdomsatwar:${type}`, at: spot }] } }, 0, last);
    await wait(2);
    const found = lying().map(e => e.getComponent("minecraft:item").itemStack.typeId.replace("kingdomsatwar:", "")).sort();
    for (const e of lying()) e.remove();
    return found;
  };
  for (const e of lying()) e.remove();
  equal(await fall("crypt_king", false), ["vault_key"], "ein Wächter lässt den Gewölbeschlüssel fallen");
  equal(await fall("crypt_king", true), ["crypt_king_trophy", "vault_key"], "der Endgegner dazu seine Trophäe");
  equal(await fall("kraken", true), ["vault_key"], "wer keine Trophäe hat, lässt nur den Schlüssel");
}, { seconds: 40 });
