// Mit echter Hand: Wer die Benutzen-Taste einen Augenblick zu lange hält oder aus Ungeduld zweimal klickt, weil das Fenster über den Realm erst nach einer Viertelsekunde da ist. Ein
// echtes Gerät meldet sich dann alle vier, fünf Ticks noch einmal. Ein Probenspieler tut das nicht von selbst: `press(me, false)` sagt, dass er noch festhält.
import { BlockTypes, ItemStack, system, world } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { bucketAt } from "../core/components.js";
import { lasting } from "../core/effects.js";
import { handy } from "../core/handy.js";
import { clearAnswers, clicked, decides } from "../core/menu.js";
import { press, stillHeld } from "../core/press.js";
import { memory } from "../craft/station.js";
import { counts } from "../companions/touch.js";
import { BOUND, captiveOf, surrender } from "../war/bounty/captive.js";

const MOD = "kingdomsatwar:", HOLD = 5;
const bagOf = player => player.getComponent("minecraft:inventory").container;

probe("druck_block", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const put = (dx, dy, dz, id) => {
    const block = dimension.getBlock({ x: at.x + dx, y: at.y + dy, z: at.z + dz });
    block.setType(id);
    return block;
  };
  /** Ein Druck auf diesen Block, `more`-mal nachgemeldet, solange er festhält */
  const hold = async (block, more) => {
    await act("lookAt", block.center());
    for (let i = 0; i <= more; i++) {
      press(me, i === 0);
      await act("interactBlock", block.location, "West");
      await wait(HOLD - 2);
    }
    await wait(2);
  };
  // Falltür, Obstbusch gibt es nicht: Eine Falltür steht für alle Türen, Läden und Tore (derselbe Baustein)
  const door = put(2, 0, 0, `${MOD}shadow_trapdoor`), open = () => door.permutation.getState("kaw:open");
  await hold(door, 1);
  equal(open(), true, "ein etwas längerer Klick: Sie geht auf und bleibt offen");
  await hold(door, 3);
  equal(open(), false, "der nächste Druck schließt sie, wie lange er auch hält");
  await hold(door, 0);
  await hold(door, 0);
  equal(open(), false, "zwei einzelne Klicks: auf und zu");

  // Der Braukessel: ein Korn je Druck
  put(3, 0, 2, "minecraft:campfire");
  const kettle = put(3, 1, 2, `${MOD}brew_kettle`), level = () => kettle.permutation.getState("kaw:level");
  await wait(25);
  // Mit dem Eimer in der Hand sagt das Spiel dem Block nichts. So kommt das Ereignis der Welt an:
  const bag = bagOf(me), pour = (stack, block = kettle) => {
    const event = { player: me, block, blockFace: "West", faceLocation: { x: 0, y: 0.5, z: 0.5 }, itemStack: stack, isFirstEvent: true, cancel: false };
    press(me, true);
    bucketAt(event);
    return event.cancel;
  };
  bag.setItem(0, new ItemStack("minecraft:water_bucket"));
  me.selectedSlotIndex = 0;
  equal(pour(bag.getItem(0)), true, "der Eimer wird nicht daneben ausgegossen");
  await wait(4);
  equal([level(), bag.getItem(0)?.typeId], [3, "minecraft:bucket"], "sondern in den Kessel");
  equal(pour(new ItemStack("minecraft:water_bucket"), put(5, 0, 5, "minecraft:stone")), false, "an Minecrafts Blöcken gießt er wie immer");
  bag.setItem(0, new ItemStack(`${MOD}barley`, 6));
  await hold(kettle, 1);
  equal([memory(kettle).get("kettle")?.ing[`${MOD}barley`], bag.getItem(0)?.amount], [1, 5], "ein Druck, ein Korn");

  // Ein Fenster: zweimal geklickt, einmal zu sehen
  me.selectedSlotIndex = 7;
  let shown = 0, choose;
  decides(me, () => (shown++, new Promise(done => (choose = done))));
  await hold(kettle, 2);
  equal(shown, 1, "mit gehaltener Taste geht ein Fenster auf, nicht drei");
  press(me, true);
  await act("interactBlock", kettle.location, "West");
  await wait(4);
  equal(shown, 1, "noch ein Klick, während es unterwegs ist");
  choose();
  await wait(4);
  equal(shown, 1, "geschlossen ist geschlossen");
  press(me, true);
  await act("interactBlock", kettle.location, "West");
  await wait(4);
  ok(shown === 2, `danach geht es wieder auf (${shown})`);
  choose();
  clearAnswers();
  await wait(2);
}, { seconds: 40 });

probe("druck_verbot", async ({ equal, player, dimension, at, wait }) => {
  // Wo Bauen verboten ist (Kampfwelten, Spiegelreich, Dungeon) und mit dem Bauplan in der Hand: Truhen, Türen und was in der Mod auf Antippen hört, geht trotzdem auf
  const { me } = await player(), spot = dimension.getBlock({ x: at.x + 2, y: at.y, z: at.z });
  const asks = (id, held = "minecraft:cobblestone") => {
    spot.setType(id);
    return handy(me, spot, new ItemStack(held));
  };
  equal(["minecraft:chest", "minecraft:wooden_door", "minecraft:trapdoor", "minecraft:lever", "minecraft:stonecutter_block", `${MOD}market_stall`, `${MOD}recruitment_table`, `${MOD}crystal_ball`, `${MOD}brew_kettle`].filter(id => !asks(id)), [], "darauf hört die Hand");
  equal(["minecraft:stone", "minecraft:iron_door", "minecraft:iron_trapdoor", `${MOD}castle_wall`, `${MOD}stained_window`, `${MOD}knight_statue`, "minecraft:bookshelf",
    "minecraft:flower_pot", "minecraft:jukebox", "minecraft:cauldron", `${MOD}ender_bell`, `${MOD}bone_bloom`, `${MOD}oak_table`, `${MOD}temple_door`, `${MOD}secret_shelf`].filter(id => BlockTypes.get(id) && asks(id)), [], "daran setzte er nur etwas");
  equal([`${MOD}torch_sconce`, `${MOD}loose_book`, `${MOD}magic_table`, `${MOD}map_table`, `${MOD}tailor_table`, `${MOD}smithing_anvil`, `${MOD}fermenting_barrel`, `${MOD}golden_idol`, `${MOD}symbol_stone`, `${MOD}wishing_well`,
    `${MOD}revive_shrine`, `${MOD}sacrifice_altar`, `${MOD}return_mirror`, `${MOD}dungeon_locked_chest`, `${MOD}flame_altar`, `${MOD}castle_door`].filter(id => BlockTypes.get(id) && !asks(id)), [], "alles, was in der Mod auf Antippen hört, auch ohne seinen Namen in der Liste");
  equal(asks("minecraft:cauldron", "minecraft:water_bucket"), true, "am Kessel zählt der Eimer");
  spot.setType("minecraft:chest");
  me.isSneaking = true;
  await wait(3);
  equal(handy(me, spot), false, "geduckt setzt man auch an eine Truhe");
  me.isSneaking = false;
  spot.setType("minecraft:air");
});

probe("druck_fenster", async ({ ok, equal, player, dimension, at, wait }) => {
  // Doppelt geklickt: Beim ersten Klick geht das Fenster zu, der zweite trifft den Händler dahinter. Das zählt nicht; ein echter Schlag danach schon
  const { me, act } = await player(), life = entity => entity.getComponent("minecraft:health").currentValue;
  const folk = dimension.spawnEntity(`${MOD}villager`, { x: at.x + 2.5, y: at.y, z: at.z + 0.5 }), teller = dimension.spawnEntity(`${MOD}fortune_teller`, { x: at.x + 0.5, y: at.y, z: at.z + 2.5 });
  const spider = dimension.spawnEntity("minecraft:spider", { x: at.x - 1.5, y: at.y, z: at.z + 0.5 });
  spider.addEffect("slowness", 400, { amplifier: 10, showParticles: false });
  spider.addEffect("weakness", 400, { amplifier: 10, showParticles: false });
  /** Ein Schlag; `slip`: Eben hat er noch in einem Fenster geklickt. (Davor eine Pause: So kurz nach dem vorigen schlägt ein simulierter Spieler gar nicht erst zu.) */
  const hit = async (entity, slip) => {
    await wait(20);
    const before = life(entity);
    if (slip) clicked(me);
    await act("attack", entity.id);
    await wait(4);
    return entity.isValid ? before - life(entity) : before;
  };
  equal(await hit(folk, true), 0, "der zweite Klick eines Doppelklicks tut dem Händler nichts");
  ok(await hit(spider, true) > 0, "einen Feind trifft er trotzdem");
  spider.remove();
  ok(await hit(folk) > 0, "und auch der Händler spürt einen echten Schlag");              // (vor dem Fluch: Mit der Karte „Tod“ ist er geschwächt, dann richtet seine Faust nichts aus)
  const effects = () => me.getEffects().length + lasting(me).length, before = effects(), cursed = () => effects() - before;
  await hit(teller, true);
  equal(cursed(), 0, "die Wahrsagerin verflucht ihn dafür nicht");
  await hit(teller);
  ok(cursed() > 0, "wer sie wirklich schlägt, den verflucht sie");
  folk.remove();
  teller.remove();
  const { me: maker, act: makes } = await player({ mode: "Creative", at: { x: at.x - 5.5, y: at.y, z: at.z + 0.5 } }), stone = dimension.getBlock({ x: at.x - 5, y: at.y, z: at.z + 2 });
  stone.setType("minecraft:stone");
  await makes("lookAt", stone.center());
  clicked(maker);
  await makes("breakBlock", stone.location, "North");
  await wait(4);
  equal(stone.typeId, "minecraft:stone", "im Kreativmodus bleibt der Block vor ihm stehen");
  await makes("stopBreak");
  await wait(12);
  await makes("breakBlock", stone.location, "North");
  await wait(6);
  equal(stone.typeId, "minecraft:air", "ein Schlag danach baut ihn ab");
}, { seconds: 40 });

probe("druck_takt", async ({ equal, player, wait }) => {
  // Den Gegenstand in der Hand meldet ein Probenspieler nicht jedes Mal: Er kennt dabei eine eigene Pause. Als gehalten gilt nur, was höchstens acht Ticks auf das vorige Mal folgt
  const { me, act } = await player(), bag = bagOf(me), told = [];
  const use = async () => {
    const from = system.currentTick;
    await act("use", 0);
    while (system.currentTick - from < 5) await wait(1);
  };
  me.selectedSlotIndex = 0;
  bag.setItem(0, new ItemStack(`${MOD}power_belt`));
  await use();
  await wait(12);
  bag.setItem(0, new ItemStack(`${MOD}leaper_belt`));
  const ear = world.afterEvents.itemUse.subscribe(({ source }) => void (source.id === me.id && told.push([system.currentTick, stillHeld(me)])));
  for (let i = 0; i < 8; i++) await use();
  await wait(4);
  world.afterEvents.itemUse.unsubscribe(ear);
  const gaps = told.slice(1).map(([tick], i) => tick - told[i][0]);
  console.warn(`[KAW] Takt: acht Druck im Abstand von fünf Ticks, gemeldet ${told.length}, Abstände ${JSON.stringify(gaps)}, gehalten ${JSON.stringify(told.map(([, held]) => held))}`);
  equal(told.slice(1).filter(([, held], i) => held !== gaps[i] <= 8), [], "gehalten heißt: dicht auf das vorige Mal");
  bag.clearAll();
}, { seconds: 20 });

probe("druck_wesen", async ({ equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), bag = bagOf(me);
  // Er legt einem Räuber Fesseln an und hält die Taste noch: Der Gefangene folgt ihm und bleibt nicht gleich wieder stehen
  const bandit = dimension.spawnEntity(`${MOD}bandit`, { x: at.x + 2.5, y: at.y, z: at.z + 0.5 });
  await wait(5);
  surrender(bandit, me);
  await wait(5);
  bag.setItem(0, new ItemStack(`${MOD}shackles`, 2));
  me.selectedSlotIndex = 0;
  await act("lookAtEntity", bandit.id);
  for (let i = 0; i < 4; i++) {
    await act("interactEntity", bandit.id);
    await wait(HOLD - 2);
  }
  equal([captiveOf(bandit)?.s, captiveOf(bandit)?.lead === me.id, bag.getItem(0)?.amount], [BOUND, true, 1], "gefesselt an der Kette");
  bandit.remove();
  // Schnell geklickt (alle vier Ticks ein Knochen) kommt jeder zweite an; gehalten setzt sich ein Gefährte nicht sechsmal
  const wolf = dimension.spawnEntity("minecraft:cow", { x: at.x + 2.5, y: at.y, z: at.z + 0.5 });
  const times = async name => {
    let n = 0;
    for (let i = 0; i < 8; i++) {
      if (counts(wolf, { name })) n++;
      await wait(4);
    }
    await wait(10);
    return n;
  };
  equal([await times("bone"), await times("command")], [4, 2], "Knochen und Befehle bei acht Klicks in anderthalb Sekunden");
  wolf.remove();
}, { seconds: 30 });
