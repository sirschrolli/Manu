// Proben: Klänge, Stimmen, Teilchen, Musik, Umgebung, Nebel. Ob es klingt, kann ein Server nicht sagen; ob jede Kennung existiert, prüft
// tools/pruefe_klaenge.py. Hier geht es darum, dass jeder Aufruf durchgeht und zur rechten Zeit das Richtige geschieht.
import { world } from "@minecraft/server";
import { battlePieces, conduct, playBossMusic, playing, playPiece, stopBossMusic, stopPiece } from "../ambience/music.js";
import { openSounds, setting } from "../ambience/settings.js";
import { play, voice } from "../core/body.js";
import { emit } from "../core/bus.js";
import { blockColor, particle, particleId, sound, soundTo } from "../core/fx.js";
import { soundId, soundReach, soundVolume } from "../core/sounds.js";
import { PARTICLES } from "../data/particles.js";
import { OWN, VANILLA } from "../data/sounds.js";
import { HITS, VOICES } from "../data/voices.js";
import { answers, probe } from "./lib/probe.js";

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
  const seen = witness(dimension);
  const names = [...Object.entries(OWN).flatMap(([head, text]) => text.split(" ").filter((_, i) => i % 2 === 0).map(word => `kingdomsatwar:${head}.${word}`)), ...Object.keys(VANILLA)];
  for (let i = 0; i < names.length; i++) {
    sound(seen, names[i], at, { volume: 0.5 + (i % 4), pitch: 0.8 + (i % 5) / 10 });
    if (i % 40 === 39) await wait(1);
  }
  equal(seen.failed.slice(0, 5), [], "jeder Klang geht hinaus");
  ok(seen.seen.length > 1400, `${seen.seen.length} Klänge`);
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
  const seen = witness(dimension);
  const spot = { x: at.x + 4, y: at.y + 2, z: at.z };
  for (const name of Object.keys(PARTICLES)) {
    particle(seen, name, spot);
    particle(seen, `minecraft:${name}`, spot, { count: 12, spread: 0.4, speed: 0.05 });
    particle(seen, name, spot, { motion: { x: 0.1, y: 0.2, z: 0 }, color: 0xffd35a, size: 1.4, life: 0.5, spread: { x: 1, y: 0, z: 1 } });
    await wait(1);
  }
  particle(seen, "block", spot, { block: "minecraft:sand", count: 12, spread: 0.3 });
  particle(seen, "block", spot, { block: dimension.getBlock({ x: 0, y: at.y - 1, z: 0 }), count: 12 });
  particle(seen, "trail", spot, { to: at, ticks: 9, color: [0.5, 1, 0.4] });
  equal(seen.failed.slice(0, 5), [], "jedes Teilchen geht hinaus");
  equal(seen.seen.length, Object.keys(PARTICLES).length * 3 + 3, "Zahl der Teilchen");
  const stone = blockColor(dimension.getBlock({ x: 0, y: at.y - 1, z: 0 }));
  ok(stone.red > 0.4 && stone.red < 0.6, `Stein ist grau (${stone.red})`);
  await wait(2);
  const before = seen.seen.length;
  for (let i = 0; i < 400; i++) particle(seen, "flame", spot);
  ok(seen.seen.length - before <= 160, "höchstens 160 je Tick");
}, { seconds: 30 });

// ------------------------------------------------------------------------------------------------------------------ Musik
/** Ein Spieler nur auf dem Papier: Er merkt sich, welche Musik man ihm aufgelegt hat. */
let papers = 0;
function listener(dimension, settings = {}) {
  const log = [];
  const saved = { "kaw:sounds": JSON.stringify(settings) };
  return {
    id: `papier${++papers}`, name: "Papier", isValid: true, log, isInWater: false, location: { x: 0, y: 120, z: 0 },
    dimension: { id: dimension, getBiome: () => ({ id: "kingdomsatwar:fae_meadows" }), getBlock: () => undefined },
    getHeadLocation() { return this.location; }, getDynamicProperty: key => saved[key], setDynamicProperty: (key, value) => void (saved[key] = value),
    playMusic: (id, { loop }) => log.push(`${id}${loop ? " ∞" : ""}`), queueMusic: id => log.push(`dann ${id}`), stopMusic: () => log.push("still"),
  };
}

/** Lässt für diese Spieler `minutes` Minuten Musik vergehen. */
function hours(players, from, minutes) {
  for (let now = from; now < from + minutes * 1200; now += 20) conduct(players, now);
  return from + minutes * 1200;
}

probe("Musik der Welten", async ({ ok, equal, player, dimension }) => {
  const { me } = await player();
  const time = world.getTimeOfDay();
  world.setTimeOfDay(6000);
  const fae = listener("kingdomsatwar:fae_realm"), over = listener("minecraft:overworld"), off = listener("kingdomsatwar:fae_realm", { world: false }), quiet = listener("minecraft:overworld", { world: false });
  const all = [fae, over, off, quiet];
  let now = hours(all, 0, 1);
  equal(fae.log, ["kaw.music.fae_realm"], "Feenwelt: zuerst ihr eigenes Stück");
  equal(over.log, ["dann kaw.music.overworld_day"], "Oberwelt: zuerst ihr Tagstück, das laufende spielt zu Ende");
  now = hours(all, now, 240);
  equal([...new Set(fae.log)].sort(), ["kaw.music.fae_realm", "music.overworld.cherry_grove"], "Feenwelt: im Wechsel mit Minecraft");
  ok(fae.log.every((piece, i) => (i % 2 === 0) === (piece === "kaw.music.fae_realm")), "Feenwelt: jedes zweite ist ein eigenes");
  // je Stück rund zwei bis dreieinhalb Minuten, dazwischen zehn bis zwanzig
  ok(fae.log.length >= 10 && fae.log.length <= 21, `Feenwelt: ${fae.log.length} Stücke in vier Stunden`);
  ok(over.log.length >= 3 && over.log.length <= 7, `Oberwelt: ${over.log.length} eigene Stücke in vier Stunden`);
  equal([...new Set(off.log)], ["music.overworld.cherry_grove"], "ohne „Musik der Welten“ nur Minecraft");
  equal(quiet.log, [], "in der Oberwelt dann gar keins von uns");
  world.setTimeOfDay(18000);
  const late = listener("minecraft:overworld");
  now = hours([late], now, 1);
  equal(late.log, ["dann kaw.music.overworld_night"], "nachts das Nachtstück");
  // eine andere Welt: Das laufende Stück endet, das der neuen beginnt
  late.dimension = { ...late.dimension, id: "kingdomsatwar:urmeer" };
  now = hours([late], now, 1);
  equal(late.log.slice(1), ["still", "kaw.music.urmeer"], "Weltwechsel");
  world.setTimeOfDay(time);
  equal(battlePieces("fire_dragon_boss"), ["music.battle_dragon_1", "music.battle_dragon_2"], "Drachen haben das Drachenthema");
  equal(battlePieces("kingdomsatwar:gorrak"), ["music.battle_warrior_1", "music.battle_warrior_2"], "Mini-Boss");
  equal(battlePieces("music.creation_battle"), ["music.creation_battle", "music.creation_battle"], "ein einzelnes Stück");
  equal(battlePieces("schrolli"), undefined, "Schrolli bringt seine eigene mit");
  answers(me, [[40, false, true]]);
  await openSounds(me);
  equal([setting(me, "biomes"), setting(me, "world"), setting(me, "battle")], [40, false, true], "Einstellungen gelten je Spieler");
  answers(me, [[70, true, true]]);
  await openSounds(me);
  void dimension;
}, { seconds: 40 });

probe("Musik der Kämpfe", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player();
  const boss = dimension.spawnEntity("kingdomsatwar:gorrak", { ...at, x: at.x + 8 });
  await wait(5);
  emit("boss_started", { boss, id: "gorrak", players: [me] });
  await wait(25);
  equal(playing(me), "music.battle_warrior_1", "der Kampf beginnt");
  const health = boss.getComponent("minecraft:health");
  health.setCurrentValue(health.effectiveMax * 0.4);
  await wait(25);
  equal(playing(me), "music.battle_warrior_2", "unter der Hälfte die zweite Stufe");
  health.setCurrentValue(health.effectiveMax * 0.9);
  await wait(25);
  equal(playing(me), "music.battle_warrior_2", "sie bleibt, auch wenn er sich erholt");
  me.teleport({ x: at.x, y: at.y + 150, z: at.z });
  await wait(25);
  equal(playing(me), "", "wer weit weg ist, hört sie nicht mehr");
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  await wait(25);
  equal(playing(me), "music.battle_warrior_2", "wer zurückkommt, hört die zweite Stufe");
  emit("boss_defeated", { boss, id: "gorrak", players: [me] });
  boss.remove();
  await wait(25);
  equal(playing(me), "music.victory", "am Ende der Siegesklang");
  ok(playBossMusic([me], "dragon"), "von Hand");
  equal(playing(me), "music.battle_dragon_1", "von Hand: das Thema");
  await wait(25);
  equal(playing(me), "music.battle_dragon_1", "von Hand: es bleibt");
  stopBossMusic([me]);
  equal(playing(me), "", "von Hand: Ende ohne Sieg");
  playPiece(me, "intro.music");
  emit("boss_started", { boss: dimension.spawnEntity("kingdomsatwar:gorrak", { ...at, x: at.x + 8 }), id: "gorrak", players: [me] });
  await wait(25);
  equal(playing(me), "", "während des Intros schweigt der Kampf");
  stopPiece(me);
  await wait(25);
  equal(playing(me), "music.battle_warrior_1", "danach spielt er");
  dimension.getEntities({ type: "kingdomsatwar:gorrak" }).forEach(e => e.remove());
  await wait(150);
  equal(playing(me), "", "ein Boss, der verschwindet, nimmt seine Musik mit");
}, { seconds: 40 });
