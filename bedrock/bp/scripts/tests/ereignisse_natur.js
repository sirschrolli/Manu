// Stürme und wandernde Dünen, Vulkan und Asche, Waldbrand.
import { BlockPermutation, ItemStack, world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { fertilize, sprinkle } from "../events/ash.js";
import { nextStart, season } from "../events/calendar.js";
import { afterStorm, odds as dunes } from "../events/dunes.js";
import { pretend } from "../events/land.js";
import { lose, stormOf } from "../events/storms.js";
import { bomb, callEruption, crash, eruptions, RUMBLE } from "../events/volcano.js";
import { fogOf, veilOf } from "../events/veil.js";
import { raining, realWeather } from "../events/weather.js";
import { blazes, flames, forgetBlazes, forgetShelter, regrow, sheltered, strikeAt } from "../events/wildfire.js";
import { listen } from "./lib/ereignisse.js";
import { probe } from "./lib/probe.js";

const count = (dimension, from, to, test) => {
  let n = 0;
  for (let x = from.x; x <= to.x; x++) for (let y = from.y; y <= to.y; y++) for (let z = from.z; z <= to.z; z++) if (test(dimension.getBlock({ x, y, z })?.typeId ?? "")) n++;
  return n;
};

/** Mitten im Sommer: Im Winter schneit unser eigener Schnee weiter, auch wenn das Spiel aufklart, und am ersten Tag einer Jahreszeit ist Vollmond, vielleicht ein
 *  Blutmond. Welcher Tag ist, hängt sonst davon ab, was vorher lief. Gibt zurück, was die Uhr wieder zurückstellt. */
async function summer(wait) {
  const before = world.getAbsoluteTime();
  world.setAbsoluteTime((nextStart("summer") + 3) * 24000 + before % 24000);
  await wait(45);
  world.getDimension("overworld").setWeather("Clear");                      // (kam er aus dem Winter, machte das Tauwetter aus dem Schnee eben Regen – der löschte jeden Brand)
  await wait(10);
  return () => world.setAbsoluteTime(before);
}

probe("Stürme", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player();
  const back = await summer(wait);
  const heard = listen("sandstorm", "snowstorm");
  pretend.biome = "desert";
  dimension.setWeather("Rain", 6000);
  for (let i = 0; i < 14 && !(stormOf(me).sand > 0.75); i++) await wait(5);
  ok(raining(), `das Wetter wird nicht bemerkt: Tag ${world.getAbsoluteTime() / 24000}, ${season()}, ${realWeather()}`);
  ok(stormOf(me).sand > 0.7, `Sandsturm nur ${JSON.stringify(stormOf(me))}`);
  ok(/^sandstorm_[345]$/.test(fogOf(me)), `Sicht: ${fogOf(me)}`);
  equal([heard.at(0), veilOf(me), ask("storm", { dimension, at: me.location })], ["sandstorm:start", "sand", "sand"], "Meldung und Tönung");
  const stood = { ...me.location };
  await wait(40);
  ok(Math.hypot(me.location.x - stood.x, me.location.z - stood.z) < 0.02, "der Wind schiebt den Spieler (das tut er in Java nicht)");
  // Verirrte: fern vom Spieler treibt es sie fort, nah nicht
  const far = dimension.spawnEntity("minecraft:husk", { x: at.x + 11.5, y: at.y, z: at.z + 0.5 }), close = dimension.spawnEntity("minecraft:husk", { x: at.x + 4.5, y: at.y, z: at.z + 0.5 });
  await wait(2);
  equal([lose(far, [me], Math.PI / 2), lose(close, [me])], [true, false], "wer sich verirrt");
  const z = far.isValid ? far.location.z : 0;
  await wait(34);
  ok(far.isValid && far.location.z - z > 0.5, `der Wind treibt ihn nur ${far.isValid && (far.location.z - z).toFixed(2)} Blöcke weit`);
  for (const mob of [far, close]) if (mob.isValid) mob.remove();
  // eine zugewehte Ruine wird frei, danach deckt eine Düne sie wieder zu
  const spot = { x: at.x - 9, y: at.y, z: at.z - 9 };
  dimension.runCommand(`fill ${spot.x - 3} ${at.y} ${spot.z - 3} ${spot.x + 3} ${at.y + 1} ${spot.z + 3} kingdomsatwar:drift_sand`);
  Object.assign(dunes, { uncover: 1, cover: 1 });
  const sand = () => count(dimension, { x: at.x - 16, y: at.y, z: at.z - 16 }, { x: at.x + 4, y: at.y + 5, z: at.z + 4 }, id => id === "kingdomsatwar:drift_sand");
  equal(sand(), 98, "Flugsand");
  me.teleport({ x: at.x + 14.5, y: at.y, z: at.z + 14.5 });
  dimension.setWeather("Clear");
  for (let i = 0; i < 40 && sand(); i++) await wait(4);
  equal(sand(), 0, "nach dem Sturm liegt die Ruine frei");
  ok(!raining(), "es regnet weiter");
  let changed;
  afterStorm(n => (changed = n));
  for (let i = 0; i < 40 && changed === undefined; i++) await wait(4);
  ok(sand() > 60, `die Düne hat nur ${sand()} Blöcke`);
  Object.assign(dunes, { uncover: 1, cover: 0 });
  changed = undefined;
  afterStorm(n => (changed = n));
  for (let i = 0; i < 40 && changed === undefined; i++) await wait(4);
  Object.assign(dunes, { uncover: 0.65, cover: 0.45 });
  for (let i = 0; i < 30 && fogOf(me); i++) await wait(5);
  equal([fogOf(me), heard.at(-1)], ["", "sandstorm:end"], "die Sicht klart auf");
  pretend.biome = undefined;
  back();
}, { seconds: 40 });

// Im Schneetreiben verirrt sich niemand (in Java nur im Sandsturm), und der Yeti ist dort ein Viertel schneller
probe("Schneesturm", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), back = await summer(wait);
  me.addEffect("resistance", 1200, { amplifier: 9, showParticles: false });
  const yeti = dimension.spawnEntity("kingdomsatwar:yeti", { x: at.x + 12.5, y: at.y, z: at.z + 0.5 }), husk = dimension.spawnEntity("minecraft:husk", { x: at.x - 13.5, y: at.y, z: at.z + 0.5 });
  const pace = () => +(yeti.getComponent("minecraft:movement").currentValue / 0.26).toFixed(2), slowed = [];
  try {
    for (let i = 0; i < 30 && pace() !== 1; i++) await wait(5);                // (erst brüllt er und steht dabei still)
    equal(pace(), 1, "Tempo des Yetis bei klarem Himmel");
    pretend.biome = "frozen_peaks";
    dimension.setWeather("Rain", 6000);
    for (let i = 0; i < 16 && !(stormOf(me).snow > 0.75); i++) await wait(5);
    ok(stormOf(me).snow > 0.7 && ask("storm", { dimension, at: yeti.location }) === "snow", `kein Schneesturm: ${JSON.stringify(stormOf(me))}`);
    for (let i = 0; i < 12; i++) {
      await wait(5);
      for (const mob of [yeti, husk]) if (mob.isValid && mob.getEffect("slowness")) slowed.push(mob.typeId);
    }
    for (let i = 0; i < 24 && pace() === 0; i++) await wait(5);                 // (brüllt er gerade wieder, steht er still)
    equal([slowed, pace()], [[], 1.25], "im Schneesturm: gelähmt, Tempo des Yetis");
  } finally {
    pretend.biome = undefined;
    dimension.setWeather("Clear");
  }
  for (let i = 0; i < 16 && pace() !== 1; i++) await wait(5);
  equal(pace(), 1, "danach wieder wie sonst");
  for (const mob of [yeti, husk]) if (mob.isValid) mob.remove();
  back();
}, { seconds: 40 });

probe("Vulkan", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player({ at: { x: at.x + 13.5, y: at.y, z: at.z + 0.5 } });
  const heard = listen("eruption", "feat");
  me.addEffect("resistance", 1200, { amplifier: 4, showParticles: false });
  me.addEffect("fire_resistance", 1200, { showParticles: false });
  const crater = { x: at.x, y: at.y, z: at.z };
  callEruption(crater, RUMBLE - 6);
  await wait(4);
  equal(heard, ["eruption:rumble"], "Grollen");
  await wait(40);
  equal([heard.at(-1), fogOf(me), veilOf(me), eruptions().length], ["eruption:start", "ash", "asche", 1], "Ausbruch");
  ok(dimension.getEntities({ type: "kingdomsatwar:lava_bomb" }).length > 0, "keine Lavabombe in der Luft");
  callEruption(crater, 2390);
  await wait(16);
  equal([heard.slice(-2), eruptions().length, fogOf(me)], [["adventure/eruption", "eruption:end"], 0, ""], "Ende und Lohn");
  // eine gezielte Bombe kommt an
  const target = { x: at.x - 10, y: at.y, z: at.z - 8 };
  dimension.setBlockType({ ...target, y: at.y - 1 }, "minecraft:stone");
  const ticks = bomb(dimension, crater, target);
  ok(ticks > 30, `Flugzeit ${ticks}`);
  await wait(ticks + 3);
  ok(/magma|glowing_volcanic_rock/.test(dimension.getBlock({ ...target, y: at.y - 1 }).typeId), `der Boden glüht nicht: ${dimension.getBlock({ ...target, y: at.y - 1 }).typeId}`);
  const wood = { x: at.x + 6, y: at.y - 1, z: at.z - 6 };
  dimension.setBlockType(wood, "minecraft:oak_planks");
  crash(dimension, { ...wood, y: at.y });
  equal(dimension.getBlock(wood).typeId, "minecraft:oak_planks", "Gebautes bleibt");
  // Asche: auf Boden, als Dünger auf dem Feld
  const field = { x: at.x + 8, y: at.y, z: at.z + 6 };
  dimension.setBlockType({ ...field, y: at.y - 1 }, "minecraft:farmland");
  dimension.setBlockPermutation(field, BlockPermutation.resolve("minecraft:wheat", { growth: 2 }));
  equal([sprinkle(dimension, at.x + 5, at.z + 9), sprinkle(dimension, field.x, field.z)], ["ash", "crop"], "Asche fällt");
  const ripe = () => dimension.getBlock(field).permutation.getState("growth");
  ok(ripe() > 2, "das Feld wächst nicht");
  dimension.setBlockPermutation(field, BlockPermutation.resolve("minecraft:wheat", { growth: 0 }));
  me.teleport({ x: field.x + 1.5, y: at.y, z: field.z + 0.5 });
  me.getComponent("minecraft:inventory").container.setItem(0, new ItemStack("kingdomsatwar:volcanic_ash", 3));
  await act("useOnBlock", 0, field, "Up");
  await wait(3);
  ok(ripe() > 0, "Vulkanasche düngt nicht");
  equal(me.getComponent("minecraft:inventory").container.getItem(0)?.amount, 2, "Asche verbraucht");
  ok(!fertilize(dimension, { ...field, y: at.y + 3 }), "düngt Luft");
}, { seconds: 30 });

probe("Waldbrand", async ({ ok, equal, player, dimension, at, wait }) => {
  await player({ at: { x: at.x + 10.5, y: at.y, z: at.z + 0.5 } });
  const heard = listen("wildfire", "feat"), back = await summer(wait);
  forgetShelter();
  dimension.runCommand(`fill ${at.x - 5} ${at.y - 1} ${at.z - 5} ${at.x + 5} ${at.y - 1} ${at.z + 5} grass_block`);
  dimension.runCommand(`fill ${at.x - 2} ${at.y + 3} ${at.z - 2} ${at.x + 2} ${at.y + 5} ${at.z + 2} oak_leaves ["persistent_bit"=false,"update_bit"=false]`);
  dimension.runCommand(`fill ${at.x} ${at.y} ${at.z} ${at.x} ${at.y + 4} ${at.z} oak_log`);
  dimension.runCommand(`fill ${at.x - 4} ${at.y} ${at.z - 4} ${at.x + 4} ${at.y} ${at.z - 3} short_grass`);
  const leaves = () => count(dimension, { x: at.x - 2, y: at.y + 3, z: at.z - 2 }, { x: at.x + 2, y: at.y + 5, z: at.z + 2 }, id => id === "minecraft:oak_leaves");
  const all = leaves(), top = { x: at.x + 1, y: at.y + 5, z: at.z + 1 };
  // Gebautes in der Nähe schützt den Baum
  dimension.setBlockType({ x: at.x + 5, y: at.y + 1, z: at.z }, "minecraft:oak_planks");
  ok(sheltered(dimension, top), "Gebautes schützt nicht");
  strikeAt(dimension, top);
  equal(blazes().length, 0, "brennt trotz Gebautem");
  dimension.setBlockType({ x: at.x + 5, y: at.y + 1, z: at.z }, "minecraft:air");
  forgetShelter();
  strikeAt(dimension, top);
  equal([blazes().length, heard[0]], [1, "wildfire:start"], "ein Brand beginnt");
  let most = 0;
  for (let i = 0; i < 100 && !(most >= 5 && leaves() < all * 0.6 && heard.includes("adventure/wildfire")); i++) {
    await wait(5);
    most = Math.max(most, flames());
    // (manchmal verlischt die erste Flamme, ehe sie überspringt: Dann schlägt es noch einmal ein)
    if (!flames() && !blazes().length && most < 5) strikeAt(dimension, top);
  }
  ok(most >= 5, `höchstens ${most} Flammen`);
  ok(leaves() < all * 0.6, `noch ${leaves()} von ${all} Blättern`);
  ok(heard.includes("adventure/wildfire"), "Fortschritt fehlt");
  // ausschlagen
  const flame = count(dimension, { x: at.x - 5, y: at.y, z: at.z - 5 }, { x: at.x + 5, y: at.y + 7, z: at.z + 5 }, id => id === "kingdomsatwar:wildfire");
  console.warn(`[KAW] Waldbrand: ${most} Flammen, jetzt ${flame}, ${leaves()} von ${all} Blättern übrig`);
  forgetBlazes();
  const soil = { x: at.x + 7, y: at.y - 1, z: at.z + 7 };
  dimension.setBlockType(soil, "kingdomsatwar:burnt_soil");
  regrow(dimension, soil, 1);
  equal(dimension.getBlock({ ...soil, y: at.y }).typeId, "kingdomsatwar:fireweed", "Weidenröschen");
  regrow(dimension, soil, 0);
  equal(dimension.getBlock(soil).typeId, "minecraft:grass_block", "wieder Gras");
  dimension.runCommand(`fill ${at.x - 6} ${at.y} ${at.z - 6} ${at.x + 6} ${at.y + 9} ${at.z + 6} air`);
  await wait(25);
  equal(flames(), 0, "Flammen bleiben in der Liste");
  back();
}, { seconds: 40 });
