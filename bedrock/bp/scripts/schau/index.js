// Der Schaukasten: nur in Probefassungen (build.py --schau). Wer die Welt betritt, wird zu einem Rundgang eingeladen (tour.js); danach stellt der
// Schaukasten in der Chronik auf Wunsch jedes Wesen, jeden Block und jede Rüstung einzeln auf, damit man das Aussehen auf dem eigenen Gerät prüfen kann.
// Die Texte stehen hier nur auf Deutsch, weil es das fertige Addon nicht enthält.
import { BlockPermutation, BlockTypes, EntityTypes, ItemStack, ItemTypes, world } from "@minecraft/server";
import { clipTicks, look, play, pose, short } from "../core/body.js";
import { menuEntry } from "../core/hub.js";
import { list } from "../core/menu.js";
import { entityName, itemName, tell } from "../core/text.js";
import { CLIPS, LOOKS, POSES } from "../data/looks.js";
import { KINDS } from "../data/kinds.js";
import { guard, job, later, report } from "../core/time.js";
import { emit } from "../core/bus.js";
import { particle } from "../core/fx.js";
import { block, item, known } from "../core/components.js";
import { STUBS } from "../data/stubs.js";
import { start, welcome } from "./tour.js";

for (const id of STUBS.item) if (!known("item", id)) item(id, {});
for (const id of STUBS.block) if (!known("block", id)) block(id, {});

const TAG = "kaw_schau";
const VANILLA = ["zombie", "zombie_villager_v2", "husk", "drowned", "skeleton", "stray", "bogged", "wither_skeleton", "creeper", "spider", "cave_spider", "witch", "enderman", "slime", "magma_cube", "blaze", "ghast",
  "phantom", "silverfish", "endermite", "shulker", "guardian", "elder_guardian", "vindicator", "evocation_illager", "pillager", "ravager", "vex", "piglin", "piglin_brute", "zombie_pigman", "hoglin", "zoglin", "strider",
  "cow", "pig", "sheep", "chicken", "goat", "horse", "donkey", "mule", "llama", "camel", "wolf", "cat", "ocelot", "fox", "rabbit", "bat", "bee", "parrot", "panda", "polar_bear", "turtle", "frog", "dolphin", "squid",
  "glow_squid", "cod", "salmon", "tropicalfish", "pufferfish", "axolotl", "allay", "armadillo", "sniffer", "iron_golem", "snow_golem", "mooshroom", "wandering_trader", "warden", "wither", "creaking", "breeze", "happy_ghast"];

function groups() {
  const has = (id, family) => family.test(id);
  const own = KINDS.filter(id => id.startsWith("kingdomsatwar:"));
  const pick = re => own.filter(id => has(id, re));
  const dragons = pick(/dragon/);
  const bosses = pick(/boss|mage|kraken|karkinos|colossus|queen|king|witch|warden|keeper|troll|weaver|shepherd|knight|anni|schrolli|asteria|sordin|quetzara|ventor|phasmor|ignara|glutschmied|cyclops|minotaur|clockmaker|pharaoh|necromancer|captain|gorrak|master/)
    .filter(id => !dragons.includes(id));
  const people = pick(/citizen|soldier|villager|bandit|merchant|traveler|wanderer|envoy|warrior|pirate|mermaid|triton|umbrer|priest|fortune|herald|centaur|vampire|squire|lancer/).filter(id => !bosses.includes(id));
  const rest = own.filter(id => !dragons.includes(id) && !bosses.includes(id) && !people.includes(id));
  const exists = VANILLA.map(id => `minecraft:${id}`).filter(id => EntityTypes.get(id));
  return [["Drachen", dragons], ["Bosse und Hüter", bosses], ["Menschen und Völker", people], ["Tiere und Monster der Mod", rest], ["Bekannte Arten im neuen Kleid", exists]];
}

const front = (player, away, side = 0) => {
  const d = player.getViewDirection();
  const n = Math.hypot(d.x, d.z) || 1;
  return { x: player.location.x + (d.x / n) * away - (d.z / n) * side, y: player.location.y, z: player.location.z + (d.z / n) * away + (d.x / n) * side };
};

function clear(player) {
  let n = 0;
  for (const entity of player.dimension.getEntities({ tags: [TAG] })) {
    entity.remove();
    n++;
  }
  tell(player, `§7${n} Wesen weggeräumt.`);
}

function show(player, ids) {
  clear(player);
  const big = ids.some(id => /dragon|kraken|colossus|wyrm|mammoth|eater|cyclops|turtle/.test(id));
  const step = big ? 14 : 4;
  const spots = ids.map((id, i) => [id, front(player, (big ? 16 : 7) + Math.floor(i / 4) * step, ((i % 4) - 1.5) * step)]);
  const back = { x: player.location.x, y: player.location.y + 1, z: player.location.z };
  job((function* () {
    for (const [id, at] of spots) {
      try {
        const entity = player.dimension.spawnEntity(id, at);
        entity.addTag(TAG);
        entity.nameTag = short(entity);
        entity.addEffect("slowness", 20000000, { amplifier: 250, showParticles: false });
        entity.addEffect("weakness", 20000000, { amplifier: 250, showParticles: false });
        entity.addEffect("fire_resistance", 20000000, { amplifier: 1, showParticles: false });
        entity.lookAt(back);
      } catch (error) {
        tell(player, `§c${id}: ${error}`);
      }
      yield;
    }
  })());
}

const pages = (player, title, all, size, run, back) => list(player, {
  title, entries: [...Array.from({ length: Math.ceil(all.length / size) }, (_, i) => ({ text: `${i * size + 1}–${Math.min(all.length, (i + 1) * size)}: ${all[i * size].replace(/^.*:/, "")} …`, run: () => run(all.slice(i * size, (i + 1) * size)) })), { text: "Zurück", run: back }],
});

const near = player => player.dimension.getEntities({ tags: [TAG], location: player.location, maxDistance: 40, closest: 1 })[0];

function moves(player) {
  const entity = near(player);
  if (!entity) return tell(player, "§7Stell zuerst Wesen auf.");
  const name = short(entity);
  const again = () => moves(player);
  return list(player, {
    title: name, body: "Bewegungen, Haltungen und Gestalten des nächsten Wesens",
    entries: [
      ...Object.keys(CLIPS[name] ?? {}).map(clip => ({ text: `Bewegung: ${clip} (${(clipTicks(name, clip) / 20).toFixed(1)} s)`, run: () => void play(entity, clip) })),
      ...Object.keys(POSES[name] ?? {}).map(key => ({ text: `Haltung: ${key}`, run: () => void pose(entity, key, ((entity.getProperty("kingdomsatwar:poses") >> POSES[name][key]) & 1) === 0) })),
      ...(LOOKS[name] ?? []).slice(0, 60).map((keys, i) => ({ text: `Gestalt ${i + 1}: ${keys[0]}`, run: () => void look(entity, i) })),
      { text: "Zurück", run: () => open(player) },
    ],
  }).then(() => undefined, again);
}

function blocks(player, ids) {
  const start = front(player, 4, -10);
  const dimension = player.dimension;
  job((function* () {
    for (let i = 0; i < ids.length; i++) {
      const at = { x: Math.floor(start.x) + (i % 10) * 2, y: Math.floor(player.location.y), z: Math.floor(start.z) + Math.floor(i / 10) * 2 };
      try {
        dimension.getBlock({ ...at, y: at.y - 1 })?.setType("minecraft:grass_block");
        dimension.setBlockPermutation(at, BlockPermutation.resolve(ids[i]));
      } catch (error) {
        tell(player, `§c${ids[i]}: ${error}`);
      }
      yield;
    }
  })());
}

function armor(player) {
  const sets = new Map();
  for (const { id } of ItemTypes.getAll()) {
    const match = /^kingdomsatwar:(.+)_(helmet|hood|crown|chestplate|tunic|robe|leggings|boots)$/.exec(id);
    if (match) sets.set(match[1], [...(sets.get(match[1]) ?? []), id]);
  }
  const slot = id => (/helmet|hood|crown/.test(id) ? "Head" : /chestplate|tunic|robe/.test(id) ? "Chest" : /leggings/.test(id) ? "Legs" : "Feet");
  return list(player, {
    title: "Rüstung anlegen", entries: [...[...sets].map(([name, ids]) => ({
      text: name, run: () => {
        const worn = player.getComponent("minecraft:equippable");
        for (const id of ids) worn.setEquipment(slot(id), new ItemStack(id));
      },
    })), { text: "Zurück", run: () => open(player) }],
  });
}

function hands(player) {
  const weapons = ItemTypes.getAll().map(type => type.id).filter(id => id.startsWith("kingdomsatwar:") && new ItemStack(id).maxAmount === 1 && !/helmet|chestplate|leggings|boots|spawn_egg|bucket/.test(id));
  return pages(player, "Waffen und Werkzeug", weapons, 9, ids => {
    const bag = player.getComponent("minecraft:inventory").container;
    ids.forEach((id, i) => bag.setItem(i, new ItemStack(id)));
    tell(player, "§7Neun Stücke in der Schnellleiste. Schau sie dir in beiden Ansichten an.");
  }, () => open(player));
}

/** Kleidung am Leib: ein eigenes Teil in einem Platz, den das Spiel sonst nicht zeigt – ob es zu sehen ist, weiß nur ein echtes Gerät. */
function clothes(player) {
  const put = data => () => {
    player.runCommand(`replaceitem entity @s slot.armor.body 0 kingdomsatwar:outfit 1 ${data}`);
    tell(player, "§7Schau dich jetzt von hinten an (Ansicht wechseln).");
  };
  const over = data => () => {
    player.getComponent("minecraft:equippable").setEquipment("Chest", new ItemStack("minecraft:iron_chestplate"));
    put(data)();
  };
  const wings = data => () => {
    player.getComponent("minecraft:equippable").setEquipment("Chest", new ItemStack("minecraft:elytra"));
    put(data)();
    tell(player, "§7Flieg hoch, lass dich fallen und spring in der Luft: So gleitest du.");
  };
  return list(player, {
    title: "Umhang, Rucksack, Schwingen", entries: [
      { text: "Kapuze, Wappenrock und Umhang", run: put(343) }, { text: "Dasselbe über einem Brustpanzer", run: over(343) }, { text: "Rucksack", run: put(7452) }, { text: "Großer Rucksack", run: put(14904) },
      { text: "Feenschwingen (gleiten)", run: wings(5832) }, { text: "Schwingen des Schöpfers (gleiten)", run: wings(7128) },
      { text: "Alles ablegen", run: () => {
        const worn = player.getComponent("minecraft:equippable");
        for (const slot of ["Head", "Chest", "Legs", "Feet", "Offhand"]) worn.setEquipment(slot);
        player.runCommand("replaceitem entity @s slot.armor.body 0 air");
      } },
      { text: "Zurück", run: () => open(player) },
    ],
  });
}

function effects(player) {
  const at = front(player, 4);
  at.y += 1.2;
  const names = ["boss_flame", "boss_frost", "boss_spark", "boss_spore", "boss_shadow", "boss_water", "fae_spark", "divine_spark", "divine_feather", "necro_flame", "confetti", "glitch_pixel", "sea_glow", "totem_of_undying", "end_rod", "soul"];
  tell(player, "§7Schau nach vorn: sechzehn Arten nacheinander.");
  job((function* () {
    for (const name of names) {
      particle(player.dimension, name, at, { count: 20, spread: 0.5, speed: 0.03 });
      for (let i = 0; i < 30; i++) yield;
    }
  })());
}

function open(player) {
  return list(player, {
    title: "Schaukasten", body: "Nur in dieser Probefassung. Am besten im Kreativmodus in einer flachen Welt.",
    entries: [
      ...groups().map(([name, ids]) => ({ text: `${name} (${ids.length})`, run: () => pages(player, name, ids, 12, part => show(player, part), () => open(player)) })),
      { text: "Bewegungen des nächsten Wesens", run: () => moves(player) },
      { text: "Blöcke auslegen", run: () => pages(player, "Blöcke", BlockTypes.getAll().map(type => type.id).filter(id => id.startsWith("kingdomsatwar:")).sort(), 100, ids => blocks(player, ids), () => open(player)) },
      { text: "Rüstung anlegen", run: () => armor(player) },
      { text: "Umhang, Rucksack, Schwingen", run: () => clothes(player) },
      { text: "Waffen in die Hand", run: () => hands(player) },
      { text: "Teilchen ansehen", run: () => effects(player) },
      { text: "Heldenleiste: Erfahrung bekommen", run: () => void emit("hero_xp", { player, amount: 4000, reason: "schau" }) },
      { text: "Tag oder Nacht (zum Leuchten)", run: () => void player.dimension.runCommand(world.getTimeOfDay() < 12000 ? "time set midnight" : "time set noon") },
      { text: "Alle Wesen wegräumen", run: () => clear(player) },
    ],
  });
}

menuEntry({ order: -1, text: "Rundgang (etwa zehn Minuten)", icon: "textures/kaw/item/schau_next", run: player => start(player) });
menuEntry({ order: 0, text: "Schaukasten: alles einzeln", icon: "textures/kaw/item/schau_parts", run: open });

/** Eine ruhige Welt: immer Mittag, kein Regen, keine Monster, und niemand fragt nach der Art der Welt. */
world.afterEvents.worldLoad.subscribe(guard("Schauwelt", () => {
  Object.assign(world.gameRules, { doDayLightCycle: false, doMobSpawning: false, doWeatherCycle: false, doFireTick: false, doInsomnia: false, mobGriefing: false, keepInventory: true, showCoordinates: false });
  world.setTimeOfDay(6000);
  emit("world_mode", { mode: "standard" });
}));

world.afterEvents.playerSpawn.subscribe(({ player, initialSpawn }) => {
  if (!initialSpawn) return;
  const bag = player.getComponent("minecraft:inventory").container;
  let has = false;
  for (let i = 0; i < bag.size; i++) has ||= bag.getItem(i)?.typeId === "kingdomsatwar:chronicle";
  if (!has) bag.addItem(new ItemStack("kingdomsatwar:chronicle"));
  tell(player, "§6Probefassung zum Anschauen.§r Im Buch „Chronik“ findest du den Rundgang und den Schaukasten.");
  if (!automatic) return;
  later(50, () => player.isValid && welcome(player).catch(error => report("Rundgang", error)), "Rundgang");
});
/** Die Proben laden sich selbst durch den Rundgang. */
let automatic = true;
export const byHand = () => void (automatic = false);

export { armor, blocks, groups, itemName, entityName, show };
