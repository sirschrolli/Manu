// Mit echter Hand: Wer die Benutzen-Taste einen Augenblick zu lange hält oder aus Ungeduld zweimal klickt, weil das Fenster über den Realm erst nach einer Viertelsekunde da ist. Ein
// echtes Gerät meldet sich dann alle vier, fünf Ticks noch einmal. Ein Probenspieler tut das nicht von selbst: `press(me, false)` sagt, dass er noch festhält.
import { BlockTypes, ItemStack } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { bucketAt } from "../core/components.js";
import { handy } from "../core/handy.js";
import { clearAnswers, decides } from "../core/menu.js";
import { press } from "../core/press.js";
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
  const asks = id => {
    spot.setType(id);
    return handy(me, spot);
  };
  equal(["minecraft:chest", "minecraft:oak_door", "minecraft:lever", `${MOD}market_stall`, `${MOD}recruitment_table`, `${MOD}crystal_ball`, `${MOD}brew_kettle`].filter(id => !asks(id)), [], "darauf hört die Hand");
  equal(["minecraft:stone", "minecraft:iron_door", "minecraft:iron_trapdoor", `${MOD}castle_wall`, `${MOD}stained_window`, `${MOD}knight_statue`].filter(id => BlockTypes.get(id) && asks(id)), [], "daran setzte er nur etwas");
  spot.setType("minecraft:chest");
  me.isSneaking = true;
  await wait(3);
  equal(handy(me, spot), false, "geduckt setzt man auch an eine Truhe");
  me.isSneaking = false;
  spot.setType("minecraft:air");
});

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
