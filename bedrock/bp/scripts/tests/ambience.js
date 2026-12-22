// Proben: Klänge, Musik, Teilchen, Nebel.
import { world } from "@minecraft/server";
import { play } from "../core/body.js";
import { sound, soundTo } from "../core/fx.js";
import { soundId, soundReach, soundVolume } from "../core/sounds.js";
import { probe } from "./lib/probe.js";

probe("Klänge erkunden", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player();
  equal(soundId("kingdomsatwar:entity.fire_dragon.roar"), "kaw.entity.fire_dragon.roar", "eigener Klang");
  equal(soundId("entity.fire_dragon.roar"), "kaw.entity.fire_dragon.roar", "ohne Namensraum");
  equal(soundId("minecraft:block.amethyst_block.chime"), "chime.amethyst_block", "Klang von Minecraft");
  equal(soundId("SoundEvents.AMETHYST_BLOCK_CHIME"), "chime.amethyst_block", "Konstante");
  equal(soundId("ANVIL_LAND"), "random.anvil_land", "Konstante ohne Klasse");
  equal(soundId("random.orb"), "random.orb", "Bedrock bleibt");
  equal(soundReach("entity.fire_dragon.roar"), 96, "Reichweite");
  equal(soundVolume("entity.fire_dragon.roar", 1), 6, "Lautstärke für die Reichweite");
  const defs = world.soundDefinitionRegistry.getDefinitions();
  console.warn(`[KAW] ERKUNDET Klangverzeichnis: ${defs.length}, eigene ${defs.filter(d => d.soundEventId.startsWith("kaw")).length}, etwa ${defs.slice(0, 5).map(d => d.soundEventId)}`);
  for (const id of ["kaw.entity.fire_dragon.roar", "gibt.es.nicht", "random.orb"]) {
    try {
      const s = me.playSound(id, { volume: 1 });
      console.warn(`[KAW] ERKUNDET ${id}: ${s?.id} ${s?.soundEventId} Dauer ${s?.durationInfo?.duration}`);
      s?.stop();
    } catch (e) { console.warn(`[KAW] ERKUNDET ${id}: Fehler ${e}`); }
    try {
      const s = dimension.playSound(id, at, { volume: 4 });
      console.warn(`[KAW] ERKUNDET Welt ${id}: ${s?.id} ${s?.recipient?.name}`);
    } catch (e) { console.warn(`[KAW] ERKUNDET Welt ${id}: Fehler ${e}`); }
  }
  for (const [name, fn] of [["Musik", () => me.playMusic("kaw.music.nether", { fade: 1, volume: 1, loop: true })], ["Schlange", () => me.queueMusic("kaw.music.end", { fade: 1 })], ["Stop", () => me.stopMusic()],
    ["Nebel", () => me.fogSettings.push("kingdomsatwar:fog_test", "kaw")], ["Nebel Mojang", () => me.fogSettings.push("minecraft:fog_hell", "kaw")], ["Nebelliste", () => JSON.stringify(me.fogSettings.getStack())],
    ["Nebel weg", () => me.fogSettings.remove("kaw")], ["Blende", () => me.camera.fade({ fadeColor: { red: 0.5, green: 0.1, blue: 0.1 }, fadeTime: { fadeInTime: 0.2, holdTime: 0.2, fadeOutTime: 0.2 } })],
    ["Biom", () => `${dimension.getBiome(at).id} ${dimension.getBiome(at).getTags()}`], ["Himmelslicht", () => dimension.getSkyLightLevel(at)], ["Schleife", () => {
      const s = me.playSound("kaw.ambient.bed.wind_breeze", { volume: 0.3, loopCount: -1 });
      s.fade(1, 0.6);
      s.setVolume(0.2);
      s.stop();
      return s.id;
    }]]) {
    try {
      console.warn(`[KAW] ERKUNDET ${name}: ${fn()}`);
    } catch (e) { console.warn(`[KAW] ERKUNDET ${name}: Fehler ${e}`); }
  }
  const wolf = dimension.spawnEntity("kingdomsatwar:werewolf", { ...at, x: at.x + 3 });
  ok(play(wolf, "howl") > 0, "Heulen");
  soundTo(me, "entity.player.levelup");
  sound(dimension, "entity.cod.ambient", at);
  await wait(10);
});
