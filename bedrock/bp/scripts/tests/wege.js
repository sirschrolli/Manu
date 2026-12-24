// Ist alles zu bekommen? Was tools/pruefe_wege.py am Paket prüft, hier am lebenden Spiel: Jede Ware jedes Händlers ist ein echter Stapel, jede Tabelle, die
// ein Bauwerk von Minecraft leiht, gibt es – und die Wächter der Dungeons lassen Schlüssel und Trophäe fallen.
import { BlockVolume, ItemStack, ItemTypes, world } from "@minecraft/server";
import { setStats } from "../core/stats.js";
import { goods } from "../core/trade.js";
import { bless, luckyFind, secondRoll, share, untouched } from "../craft/treasure.js";
import { OFFERS } from "../data/town_trades.js";
import { spoils } from "../dungeon/trophies.js";
import { probe } from "./lib/probe.js";

const BORROWED = ["chests/bastion_bridge", "chests/bastion_hoglin_stable", "chests/bastion_other", "chests/bastion_treasure", "chests/dispenser_trap", "chests/trial_chambers/reward",
  "chests/trial_chambers/reward_ominous", "gameplay/fishing/junk", "gameplay/fishing/fish", "gameplay/fishing/treasure", "entities/cold_ocean_ruins_brushable_block",
  "entities/warm_ocean_ruins_brushable_block", "entities/desert_pyramid_brushable_block", "entities/trail_ruins_brushable_block_common", "entities/trail_ruins_brushable_block_rare",
  "pots/trial_chambers/corridor", "spawners/ominous/trial_chamber/consumables", "spawners/ominous/trial_chamber/key", "spawners/trial_chamber/consumables",
  "spawners/trial_chamber/items_to_drop_when_ominous", "spawners/trial_chamber/key", ...["desert_pyramid", "jungle_temple", "ancient_city", "ruined_portal", "underwater_ruin_big",
    "underwater_ruin_small", "woodland_mansion", "igloo_chest", "abandoned_mineshaft", "nether_bridge", "shipwrecksupply", "shipwrecktreasure", "buriedtreasure", "pillager_outpost",
    "abandoned_camp_common_chest", "abandoned_camp_secret_chest", "simple_dungeon", "end_city_treasure", "trial_chambers/supply"].map(name => `chests/${name}`)];

probe("Wege", async ({ ok, equal, player, dimension, at, wait }) => {
  const tables = world.getLootTableManager();
  equal(BORROWED.filter(name => !tables.getLootTable(name)), [], "geliehene Tabellen von Minecraft");
  const bad = [];
  for (const [i, [give, , get]] of OFFERS.entries()) {
    for (const ware of [give, get]) {
      if (!ware) continue;
      try {
        const stack = goods(ware);
        if (!stack || !ItemTypes.get(stack.typeId) && stack.typeId !== "minecraft:written_book") bad.push(`${i} ${ware[0]}`);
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

  // Glück in Truhen: eine echte Truhe der Gruft, noch nie geöffnet
  equal([share(4), share(8), secondRoll(4), secondRoll(99), luckyFind(4), luckyFind(99), luckyFind(0)].map(n => Math.round(n * 100)), [33, 50, 20, 50, 12, 30, 0], "wie viel Glück bringt");
  const { me, act } = await player(), corner = { x: at.x + 4, y: at.y, z: at.z + 4 };
  world.structureManager.place("kaw:site/crypt/0_0", dimension, corner);
  const [spot_] = dimension.getBlocks(new BlockVolume(corner, { x: corner.x + 31, y: corner.y + 31, z: corner.z + 31 }), { includeTypes: ["minecraft:chest"] }, true).getBlockLocationIterator();
  const chest = dimension.getBlock(spot_), box = () => dimension.getBlock(spot_).getComponent("minecraft:inventory").container;
  const inside = () => Array.from({ length: box().size }, (_, i) => box().getItem(i)).filter(Boolean), count = () => inside().reduce((n, stack) => n + stack.amount, 0);
  ok(untouched(chest), "vor dem ersten Öffnen leer");
  for (const [dx, dy, dz] of [[1, 0, 0], [1, 1, 0], [0, 1, 0]]) dimension.getBlock({ x: spot_.x + dx, y: spot_.y + dy, z: spot_.z + dz }).setType("minecraft:air");
  me.teleport({ x: spot_.x + 1.5, y: spot_.y, z: spot_.z + 0.5 });
  await wait(5);
  equal(bless(me, chest), undefined, "ohne Glück geschieht nichts");
  await act("lookAt", { x: spot_.x + 0.5, y: spot_.y + 0.5, z: spot_.z + 0.5 });
  await act("interactBlock", spot_, "East");
  await wait(1);
  ok(inside().length > 0 && !untouched(chest), `das Öffnen füllt sie (${inside().length} Stapel)`);
  setStats(me, "probe", { luck: 100 });
  const before = [inside().length, count()], got = bless(me, chest, () => 0);
  ok(got.second && (got.found || inside().length === box().size) && inside().length > before[0] && count() > before[1] * 1.3, `mehr darin: ${before} -> ${inside().length},${count()} ${JSON.stringify(got)}`);
  equal(bless(me, chest, () => 1), { second: false, found: false }, "nicht jedes Mal");
  setStats(me, "probe");
  // eine eigene, leere Truhe mit Trichter zählt nicht
  const own = dimension.getBlock({ x: at.x - 4, y: at.y, z: at.z });
  own.setType("minecraft:chest");
  ok(untouched(own), "eine leere Truhe des Spielers: bleibt sie leer, geschieht nichts");
  own.above().setType("minecraft:hopper");
  ok(!untouched(own), "mit Trichter darüber zählt sie nicht");
  own.getComponent("minecraft:inventory").container.addItem(new ItemStack("minecraft:dirt"));
  dimension.fillBlocks(new BlockVolume(corner, { x: corner.x + 31, y: corner.y + 31, z: corner.z + 31 }), "minecraft:air", { ignoreChunkBoundErrors: true });
}, { seconds: 60 });
