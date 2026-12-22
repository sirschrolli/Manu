// Proben: Klänge, Stimmen, Teilchen, Musik, Umgebung, Nebel. Ob es klingt, kann ein Server nicht sagen; ob jede Kennung existiert, prüft
// tools/pruefe_klaenge.py. Hier geht es darum, dass jeder Aufruf durchgeht und zur rechten Zeit das Richtige geschieht.
import { play, voice } from "../core/body.js";
import { blockColor, particle, particleId, sound, soundTo } from "../core/fx.js";
import { soundId, soundReach, soundVolume } from "../core/sounds.js";
import { PARTICLES } from "../data/particles.js";
import { OWN, VANILLA } from "../data/sounds.js";
import { HITS, VOICES } from "../data/voices.js";
import { probe } from "./lib/probe.js";

/** Reicht Aufrufe an die Welt weiter und merkt sich, was ankam und was scheiterte (fx.js schluckt Fehler, damit nichts anhält). */
function witness(dimension) {
  const seen = [];
  const failed = [];
  const pass = name => (id, ...rest) => {
    try {
      const result = dimension[name](id, ...rest);
      seen.push(id);
      return result;
    } catch (error) {
      failed.push(`${id}: ${error}`);
      throw error;
    }
  };
  return { seen, failed, spawnParticle: pass("spawnParticle"), playSound: pass("playSound") };
}

probe("Klänge", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player();
  equal(soundId("kingdomsatwar:entity.fire_dragon.roar"), "kaw.entity.fire_dragon.roar", "eigener Klang");
  equal(soundId("entity.fire_dragon.roar"), "kaw.entity.fire_dragon.roar", "ohne Namensraum");
  equal(soundId("minecraft:block.amethyst_block.chime"), "chime.amethyst_block", "Klang von Minecraft");
  equal(soundId("SoundEvents.AMETHYST_BLOCK_CHIME"), "chime.amethyst_block", "Konstante");
  equal(soundId("ANVIL_LAND"), "random.anvil_land", "Konstante ohne Klasse");
  equal(soundId("random.orb"), "random.orb", "Kennung von Bedrock bleibt");
  equal(soundReach("entity.fire_dragon.roar"), 96, "Reichweite");
  equal(soundVolume("entity.fire_dragon.roar", 1), 6, "Lautstärke für die Reichweite");
  equal(soundVolume("entity.fire_dragon.roar", 0.4), 0.4, "leise bleibt leise");
  const world = witness(dimension);
  const names = [...Object.entries(OWN).flatMap(([head, text]) => text.split(" ").filter((_, i) => i % 2 === 0).map(word => `kingdomsatwar:${head}.${word}`)), ...Object.keys(VANILLA)];
  for (let i = 0; i < names.length; i++) {
    sound(world, names[i], at, { volume: 0.5 + (i % 4), pitch: 0.8 + (i % 5) / 10 });
    if (i % 40 === 39) await wait(1);
  }
  equal(world.failed.slice(0, 5), [], "jeder Klang geht hinaus");
  ok(world.seen.length > 1400, `${world.seen.length} Klänge`);
  const handle = soundTo(me, "ambient.bed.wind_breeze", { volume: 0.3, loop: -1 });
  handle.fade(0.2, 0.1);
  await wait(6);
  handle.stop();
  soundTo(me, "entity.player.levelup", { at });
}, { seconds: 30 });

probe("Stimmen", async ({ ok, equal, dimension, at, wait }) => {
  const known = name => soundId(name) !== undefined && (name.startsWith("minecraft:") ? name.slice(10) in VANILLA : soundReach(name) >= 0);
  const wrong = [...Object.values(HITS), ...Object.values(VOICES).flatMap(v => Object.values(v))].filter(([id, volume, low, high]) => !known(id) || !(volume > 0) || !(low <= high));
  equal(wrong.slice(0, 5), [], "Tabellen der Stimmen");
  const wolf = dimension.spawnEntity("kingdomsatwar:werewolf", { ...at, x: at.x + 3 });
  ok(play(wolf, "howl") > 0, "Heulen als Geste");
  equal(voice(wolf, "howl"), true, "Heulen als Klang");
  equal(voice(wolf, "sit"), false, "Sitzen bleibt still");
  await wait(2);
  wolf.remove();
});

probe("Teilchen", async ({ ok, equal, dimension, at, wait }) => {
  equal(particleId("ParticleTypes.END_ROD"), "kingdomsatwar:end_rod", "Konstante");
  equal(particleId("minecraft:flame"), "kingdomsatwar:flame", "Kennung aus Java");
  equal(particleId("kingdomsatwar:boss_flame"), "kingdomsatwar:boss_flame", "eigenes Teilchen");
  equal(particleId("kingdomsatwar:effect"), "kingdomsatwar:effect", "Teilchen des Kerns");
  const world = witness(dimension);
  const spot = { x: at.x + 4, y: at.y + 2, z: at.z };
  for (const name of Object.keys(PARTICLES)) {
    particle(world, name, spot);
    particle(world, `minecraft:${name}`, spot, { count: 12, spread: 0.4, speed: 0.05 });
    particle(world, name, spot, { motion: { x: 0.1, y: 0.2, z: 0 }, color: 0xffd35a, size: 1.4, life: 0.5, spread: { x: 1, y: 0, z: 1 } });
    await wait(1);
  }
  particle(world, "block", spot, { block: "minecraft:sand", count: 12, spread: 0.3 });
  particle(world, "block", spot, { block: dimension.getBlock({ x: 0, y: at.y - 1, z: 0 }), count: 12 });
  particle(world, "trail", spot, { to: at, ticks: 9, color: [0.5, 1, 0.4] });
  equal(world.failed.slice(0, 5), [], "jedes Teilchen geht hinaus");
  equal(world.seen.length, Object.keys(PARTICLES).length * 3 + 3, "Zahl der Teilchen");
  const stone = blockColor(dimension.getBlock({ x: 0, y: at.y - 1, z: 0 }));
  ok(stone.red > 0.4 && stone.red < 0.6, `Stein ist grau (${stone.red})`);
  await wait(2);
  const before = world.seen.length;
  for (let i = 0; i < 400; i++) particle(world, "flame", spot);
  ok(world.seen.length - before <= 160, "höchstens 160 je Tick");
}, { seconds: 30 });
