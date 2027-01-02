// Der Affe im Krieg: Er drückt jeden Knopf in allen Fenstern des Heers, der Reiche, der Belagerung, des Kopfgelds und des Turniers. Geprüft wird das Protokoll:
// keine Fehlerzeile. (Dauert ein paar Minuten; einzeln laufen lassen: --proben affe_krieg)
import { BlockPermutation, ItemStack, world } from "@minecraft/server";
import { monkey } from "../lib/affe.js";
import { probe } from "../lib/probe.js";
import { newTown, storage } from "../lib/siedlung.js";
import { raise } from "../../war/army/men.js";
import { refill } from "../../war/army/mercenaries.js";
import { menOf } from "../../war/army/roster.js";
import { openArmy, openBoard as openMercenaries, openTable } from "../../war/army/windows.js";
import { openBaton } from "../../war/army/orders.js";
import { bodyOfMan } from "../../war/army/men.js";
import { openBoard as openWanted, openPoster } from "../../war/bounty/board.js";
import { bind, surrender } from "../../war/bounty/captive.js";
import { poster, robbed } from "../../war/bounty/gangs.js";
import { deliver, openLedger } from "../../war/bounty/jail.js";
import { openLords } from "../../war/realm/lordwindows.js";
import { openMap } from "../../war/realm/map.js";
import { realmsSeen } from "../../war/realm/land.js";
import { realmsAround } from "../../war/realm/realms.js";
import { openLevy, openSpies } from "../../war/realm/reign.js";
import { engineOf, openEngine } from "../../war/siege/engine.js";
import { setUp } from "../../war/siege/kits.js";
import { SIEGE } from "../../war/siege/types.js";
import { openBoard as openTourney } from "../../war/tourney/board.js";

probe("Affe: Krieg", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player({ name: "AffeK", at: { x: at.x + 0.5, y: at.y, z: at.z + 0.5 } }), { me: rival } = await player({ name: "AffeR", at: { x: at.x + 12.5, y: at.y, z: at.z + 12.5 } });
  for (const p of [me, rival]) p.addEffect("resistance", 20000, { amplifier: 255, showParticles: false });
  const town = newTown(me, dimension, { x: at.x - 10, y: at.y, z: at.z + 10 }, "Affenheim"), bag = me.getComponent("minecraft:inventory").container;
  newTown(rival, dimension, { x: at.x + 14, y: at.y, z: at.z + 14 }, "Rivalien");
  storage(town, dimension, { x: at.x - 12, y: at.y, z: at.z + 10 }, [["bread", 64], ["cooked_beef", 64]]);
  town.rule.fiefs = 2;
  const spot = { mercenaries: { x: at.x + 6, y: at.y, z: at.z - 6 }, table: { x: at.x - 4, y: at.y, z: at.z - 4 }, wanted: { x: at.x - 6, y: at.y, z: at.z }, tourney: { x: at.x, y: at.y, z: at.z - 8 }, ledger: { x: at.x + 5, y: at.y, z: at.z + 5 } };
  dimension.setBlockPermutation(spot.mercenaries, BlockPermutation.resolve("kingdomsatwar:mercenary_board", { "minecraft:cardinal_direction": "south" }));
  for (const [where, id] of [["table", "recruitment_table"], ["wanted", "wanted_board"], ["tourney", "tourney_board"], ["ledger", "jail_ledger"]]) dimension.setBlockType(spot[where], `kingdomsatwar:${id}`);
  dimension.setBlockType({ x: at.x + 7, y: at.y, z: at.z + 7 }, "kingdomsatwar:prison_bunk");
  for (const realm of realmsAround(at.x, at.z, 3000).slice(0, 4)) realmsSeen(me).push(realm.id);
  // drei Geräte
  me.selectedSlotIndex = 0;
  const made = Object.values(SIEGE).filter(type => ["catapult", "siege_tower", "wagon"].includes(type.id)).map((type, i) => setUp(dimension, { x: at.x - 11.5 + i * 8, y: at.y, z: at.z - 12.5 }, type, { owner: me.id }));
  await wait(10);
  const engines = made.map(engineOf).filter(Boolean);
  const camp = () => {
    for (const type of ["knight", "archer", "swordsman", "lancer", "field_surgeon"]) if (!menOf(me.id).some(m => m.t === type)) raise(me, type, dimension, { x: at.x - 2, y: at.y, z: at.z + 3 }, { rank: 1 });
    refill(dimension, spot.mercenaries);
  };
  const paper = poster(robbed(dimension, { x: at.x, y: at.y, z: at.z }, { x: 900, z: 300 }, 50));
  const prisoner = async () => {
    const thief = dimension.spawnEntity("kingdomsatwar:bandit", { x: at.x + 3, y: at.y, z: at.z + 3 });
    surrender(thief, me);
    await wait(3);
    bind(thief, me);
    await wait(6);
    deliver(me, spot.ledger);
  };
  const doors = {
    Stab: () => openBaton(me), Heer: () => openArmy(me), Tisch: () => openTable(me, spot.table), Söldner: () => openMercenaries(me, spot.mercenaries), Steckbriefe: () => openWanted(me, dimension, spot.wanted), Steckbrief: () => openPoster(me, paper),
    Turnier: () => openTourney(me, dimension, spot.tourney), Kerker: () => openLedger(me, dimension, spot.ledger), Karte: () => openMap(me), Reiche: () => openLords(me), Heerbann: () => openLevy(me, town), Spione: () => openSpies(me, town),
    ...Object.fromEntries(engines.map(g => [g.type.id, () => g.entity.isValid && openEngine(me, g)])),
  };
  const seen = new Map(), paws = monkey(me, seen), names = Object.keys(doors);
  monkey(rival, seen);
  console.warn(`[KAW] AFFE Fenster: ${names.join(", ")}`);
  for (let i = 0; i < names.length * 14; i++) {
    const name = names[i % names.length];
    if (i % names.length === 0) {
      camp();
      for (const [slot, id] of ["gold_coin", "silver_coin", "steel_ingot", "gemstone"].entries()) bag.setItem(9 + slot, new ItemStack(`kingdomsatwar:${id}`, 32));
      bag.setItem(14, new ItemStack("minecraft:cooked_beef", 32));
      if (i % (names.length * 4) === 0) await prisoner();
      me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
      for (const m of menOf(me.id)) if (bodyOfMan(m)?.entity.location.y < at.y - 5) bodyOfMan(m).entity.teleport({ x: at.x, y: at.y, z: at.z + 3 });
    }
    paws.rest();
    try {
      await Promise.race([doors[name](), wait(60)]);
    } catch (error) {
      console.error(`[KAW] AFFE ${name}: ${error}\n${error?.stack ?? ""}`);
    }
    await wait(2);
  }
  console.warn(`[KAW] AFFE kennt ${seen.size} Knöpfe des Kriegs`);
  ok(seen.size > 60 && engines.length === 3, `nur ${seen.size} Knöpfe, ${engines.length} Geräte`);
  world.gameRules.pvp = true;
}, { seconds: 500 });
