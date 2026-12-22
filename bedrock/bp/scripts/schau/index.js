// Der Schaukasten: nur in Probefassungen (build.py --schau). Er stellt Wesen, Blöcke und Ausrüstung auf, damit man das Aussehen auf dem eigenen
// Gerät prüfen kann. Alles über die Chronik; die Texte stehen hier nur auf Deutsch, weil es das fertige Addon nicht enthält.
import { BlockPermutation, BlockTypes, EntityTypes, ItemStack, ItemTypes, world } from "@minecraft/server";
import { clipTicks, look, play, pose, short } from "../core/body.js";
import { menuEntry } from "../core/hub.js";
import { list } from "../core/menu.js";
import { entityName, itemName, tell } from "../core/text.js";
import { CLIPS, LOOKS, POSES } from "../data/looks.js";
import { KINDS } from "../data/kinds.js";
import { job } from "../core/time.js";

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

function open(player) {
  return list(player, {
    title: "Schaukasten", body: "Nur in dieser Probefassung. Am besten im Kreativmodus in einer flachen Welt.",
    entries: [
      ...groups().map(([name, ids]) => ({ text: `${name} (${ids.length})`, run: () => pages(player, name, ids, 12, part => show(player, part), () => open(player)) })),
      { text: "Bewegungen des nächsten Wesens", run: () => moves(player) },
      { text: "Blöcke auslegen", run: () => pages(player, "Blöcke", BlockTypes.getAll().map(type => type.id).filter(id => id.startsWith("kingdomsatwar:")).sort(), 100, ids => blocks(player, ids), () => open(player)) },
      { text: "Rüstung anlegen", run: () => armor(player) },
      { text: "Waffen in die Hand", run: () => hands(player) },
      { text: "Alle Wesen wegräumen", run: () => clear(player) },
    ],
  });
}

menuEntry({ order: 0, text: "Schaukasten", run: open });

world.afterEvents.playerSpawn.subscribe(({ player, initialSpawn }) => {
  if (!initialSpawn) return;
  const bag = player.getComponent("minecraft:inventory").container;
  for (let i = 0; i < bag.size; i++) if (bag.getItem(i)?.typeId === "kingdomsatwar:chronicle") return;
  try {
    bag.addItem(new ItemStack("kingdomsatwar:chronicle"));
    tell(player, "§6Probefassung zum Anschauen.§r Halte das Buch „Chronik“ und tippe: Dort ist der Schaukasten.");
  } catch (error) {
    tell(player, `§c${error}`);
  }
});

export { armor, blocks, groups, itemName, entityName, show };
