// Proben: Klänge, Stimmen, Teilchen, Musik, Umgebung, Nebel. Ob es klingt, kann ein Server nicht sagen; ob jede Kennung existiert, prüft
// tools/pruefe_klaenge.py. Hier geht es darum, dass jeder Aufruf durchgeht und zur rechten Zeit das Richtige geschieht.
import { ItemStack, world } from "@minecraft/server";
import { listen, roofedAt, surroundings } from "../ambience/biomes.js";
import { battlePieces, conduct, playBossMusic, playing, playPiece, stopBossMusic, stopPiece } from "../ambience/music.js";
import { openOptionGroup } from "../core/options.js";
import { set, setting } from "../ambience/settings.js";
import { paint, pictures, rightOf } from "../ambience/vault.js";
import { play, voice } from "../core/body.js";
import { summonBoss } from "../boss/core/index.js";
import { callStorm } from "../events/storms.js";
import { emit } from "../core/bus.js";
import { pretendDevice } from "../core/device.js";
import { blockColor, particle, particleId, particleRoom, particlesAlive, particleShare, particleWish, sound, soundTo } from "../core/fx.js";
import { soundId, soundReach, soundVolume } from "../core/sounds.js";
import { PARTICLES } from "../data/particles.js";
import { OWN, VANILLA } from "../data/sounds.js";
import { HITS, VOICES } from "../data/voices.js";
import { orbit } from "../hero/light.js";
import { CELL, enter, PEOPLED, strike } from "../world/places.js";
import { arrivals } from "./lib/ankunft.js";
import { stage } from "./lib/boss.js";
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
  return { id: dimension.id, seen, failed, spawnParticle: pass("spawnParticle"), playSound: pass("playSound") };
}

probe("Klänge", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player();
  equal(soundId("kingdomsatwar:entity.fire_dragon.roar"), "kaw.entity.fire_dragon.roar", "eigener Klang");
  ok([dimension.playSound, dimension.spawnParticle, me.playSound, me.playMusic].every(call => /known/.test(String(call))), "die Proben hören mit, ob es jeden Klang gibt (tests/lib/names.js)");
  equal(soundId("entity.fire_dragon.roar"), "kaw.entity.fire_dragon.roar", "ohne Namensraum");
  equal(soundId("minecraft:block.amethyst_block.chime"), "chime.amethyst_block", "Klang von Minecraft");
  equal(soundId("SoundEvents.AMETHYST_BLOCK_CHIME"), "chime.amethyst_block", "Konstante");
  equal(soundId("SHATTERED_KING_QUAKE"), "kaw.entity.shattered_king.quake", "Konstante eines eigenen Klangs");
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

probe("Teilchen", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player();
  await wait(5);
  particleWish(me, 1, 100000);                                       // hier soll jedes hinaus, wie viele es auch sind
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
  particleWish(me, 1);
  await wait(420);                                                   // auch die langlebigsten Sporen sind verblüht
  const before = seen.seen.length;
  for (let i = 0; i < 2000; i++) particle(seen, "flame", spot);
  ok(seen.seen.length - before > 400 && seen.seen.length - before <= 600, `höchstens so viele, wie sein Gerät verträgt: ${seen.seen.length - before}`);
  particle(seen, "flame", { ...spot, x: spot.x + 5000 }, { count: 9 });
  equal(seen.seen.length - before <= 600, true, "wo niemand ist, entsteht nichts");
}, { seconds: 60 });

probe("Teilchen nach Wunsch", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player();
  const { me: other } = await player({ at: { x: at.x + 5.5, y: at.y, z: at.z + 0.5 } });
  const spot = { x: at.x + 2, y: at.y + 1, z: at.z };
  /** Zählt mit, was beim Boden der Welt und was bei jedem Spieler einzeln ankommt. */
  const count = async fn => {
    const seen = witness(dimension);
    await wait(12);                                                  // Vorrat auffüllen
    fn(seen);
    return seen.seen.length;
  };
  const many = (seen, options) => { for (let i = 0; i < 100; i++) particle(seen, "crit", spot, options); };
  equal(await count(seen => many(seen)), 100, "alle wollen viele: eine Wolke für die ganze Welt");
  equal(particleShare(dimension, spot), 1, "Anteil: alle");
  particleWish(me, 0.35);
  particleWish(other, 0.35);
  const few = await count(seen => many(seen));
  ok(few > 15 && few < 60, `alle wollen wenige: ${few} von 100`);
  particleWish(me, 0);
  equal(await count(seen => many(seen)), 0, "verschiedene Wünsche: nichts mehr für die ganze Welt, nur einzeln");
  equal(particleShare(dimension, spot), 0, "Anteil: der sparsamste in der Nähe");
  equal(particleShare(dimension, { ...spot, x: spot.x + 500 }), 1, "weit weg gilt er nicht");
  particleWish(other, 0);
  equal(await count(seen => many(seen)), 0, "keiner will welche");
  equal(await count(seen => many(seen, { sign: true })), 100, "Warnzeichen kommen trotzdem");
  particleWish(me, 1);
  particleWish(other, 1);
  equal(await count(seen => many(seen)), 100, "wieder alle");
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
  equal(fae.log, ["dann kaw.music.fae_realm"], "Feenwelt: zuerst ihr eigenes Stück");
  equal(over.log, ["dann kaw.music.overworld_day"], "Oberwelt: zuerst ihr Tagstück, das laufende spielt zu Ende");
  now = hours(all, now, 240);
  equal([...new Set(fae.log)], ["dann kaw.music.fae_realm"], "Feenwelt: dazwischen legt das Spiel seine Stücke auf");
  ok(fae.log.length >= 20 && fae.log.length <= 32, `Feenwelt: ${fae.log.length} eigene Stücke in vier Stunden (alle acht bis elf Minuten eins)`);
  ok(over.log.length >= 5 && over.log.length <= 11, `Oberwelt: ${over.log.length} eigene Stücke in vier Stunden (alle halbe Stunde eins)`);
  equal([off.log, quiet.log], [[], []], "ohne „Musik der Welten“ keins von uns");
  world.setTimeOfDay(18000);
  const late = listener("minecraft:overworld");
  now = hours([late], now, 1);
  equal(late.log, ["dann kaw.music.overworld_night"], "nachts das Nachtstück");
  // eine andere Welt: Das laufende Stück endet, das der neuen beginnt
  late.dimension = { ...late.dimension, id: "kingdomsatwar:urmeer" };
  now = hours([late], now, 1);
  equal(late.log.slice(1), ["still", "dann kaw.music.urmeer"], "Weltwechsel");
  world.setTimeOfDay(time);
  equal(battlePieces("fire_dragon_boss"), ["music.battle_dragon_1", "music.battle_dragon_2"], "Drachen haben das Drachenthema");
  equal(battlePieces("kingdomsatwar:gorrak"), ["music.battle_warrior_1", "music.battle_warrior_2"], "Mini-Boss");
  equal(battlePieces("music.creation_battle"), ["music.creation_battle", "music.creation_battle"], "ein einzelnes Stück");
  equal(battlePieces("schrolli"), undefined, "Schrolli bringt seine eigene mit");
  // Hauptmenü → Einstellungen → Klänge: ein Klick schaltet um, der Regler hat eine eigene Seite
  answers(me, ["kingdomsatwar.options.biomeAmbience", 4, "kingdomsatwar.options.worldMusic", "kaw.ambience.particles"]);
  await openOptionGroup(me, "sound");
  equal([setting(me, "biomes"), setting(me, "world"), setting(me, "battle"), setting(me, "particles")], [40, false, true, "few"], "Einstellungen gelten je Spieler");
  Object.entries({ biomes: 70, world: true, battle: true, particles: "many" }).forEach(([name, value]) => set(me, name, value));
  void dimension;
}, { seconds: 40 });

probe("Musik der Kämpfe", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player();
  // so sagen es die Bosse an (boss/core/music.js)
  const say = (theme, stage, won) => emit("fight_music", { player: me, theme, stage, won });
  say("warrior", 1);
  equal(playing(me), "music.battle_warrior_1", "der Kampf beginnt");
  say("warrior", 2);
  equal(playing(me), "music.battle_warrior_2", "unter der Hälfte die zweite Stufe");
  say(undefined, undefined, false);
  equal(playing(me), "", "wer weit weg ist, hört sie nicht mehr");
  say("dragon", 2);
  equal(playing(me), "music.battle_dragon_2", "wer zurückkommt, hört die zweite Stufe");
  say(undefined, undefined, true);
  equal(playing(me), "music.victory", "am Ende der Siegesklang");
  say("creation_battle", 1);
  equal(playing(me), "music.creation_battle", "Schrolli bringt sein eigenes Stück mit");
  say(undefined, undefined, false);
  set(me, "battle", false);
  say("beast", 1);
  equal(playing(me), "", "ohne „Musik der Kämpfe“ bleibt es still");
  set(me, "battle", true);
  await wait(45);
  equal(playing(me), "music.battle_beast_1", "wieder eingeschaltet, mitten im Kampf");
  playPiece(me, "intro.music");
  say("beast", 2);
  await wait(45);
  equal(playing(me), "", "während des Intros schweigt der Kampf");
  stopPiece(me);
  await wait(45);
  equal(playing(me), "music.battle_beast_2", "danach spielt er");
  stopBossMusic([me]);
  equal(playing(me), "", "von Hand: Ende ohne Sieg");
  ok(playBossMusic([me], "gorrak"), "von Hand");
  equal(playing(me), "music.battle_warrior_1", "von Hand: das Thema des Bosses");
  await wait(45);
  equal(playing(me), "music.battle_warrior_1", "von Hand: es bleibt");
  stopBossMusic([me], { victory: true });
  equal(playing(me), "music.victory", "von Hand: Ende mit Sieg");
  // ein wirklicher Boss
  const boss = summonBoss("kingdomsatwar:fire_dragon_boss", dimension, { ...at, x: at.x + 10 });
  for (let i = 0; i < 40 && !playing(me).startsWith("music.battle_dragon_"); i++) await wait(10);
  ok(playing(me).startsWith("music.battle_dragon_"), `Pyrrhon bringt das Drachenthema mit: ${playing(me)}`);
  boss?.entity?.remove();
  dimension.getEntities({ families: ["kaw_boss"] }).forEach(e => e.remove());
  for (let i = 0; i < 12 && playing(me); i++) await wait(10);
  equal(playing(me), "", "ist er fort, endet sie");
  // zwei wirkliche Bosse: Es bleibt beim Stück des ersten, auch wenn der zweite näher steht und während der erste seinen Tod ausspielt. Gewonnen ist erst,
  // wenn beide liegen. (Der Drache fällt aus vollem Leben: Im Sterben beginnt die zweite Stufe nicht mehr.)
  // (Wer dabei selbst fällt, hört keinen Sieg: Er hält alles aus.)
  me.addEffect("resistance", 6000, { amplifier: 255, showParticles: false });
  const heard = [];
  const follow = async (until, ticks) => {
    for (let i = 0; i < ticks; i++) {
      if (playing(me) !== heard.at(-1)) heard.push(playing(me));
      if (until()) return true;
      await wait(1);
    }
    return false;
  };
  const first = summonBoss("kingdomsatwar:fire_dragon_boss", dimension, { ...at, x: at.x + 14 });
  ok(await follow(() => first.fighting && playing(me), 400), `der Drache erwacht nicht (${first.state})`);
  heard.length = 0;
  const second = summonBoss("kingdomsatwar:gorrak", dimension, { ...at, x: at.x + 6 });
  ok(await follow(() => second.fighting, 400), `Gorrak erwacht nicht (${second.state})`);
  first.idle = second.idle = 1e6;
  await follow(() => false, 45);
  first.collapse(me);
  ok(await follow(() => !first.valid, 600), "der Drache stirbt nicht");
  await follow(() => false, 45);
  second.collapse(me);
  ok(await follow(() => !second.valid, 600), "Gorrak stirbt nicht");
  await follow(() => false, 5);
  equal(heard, ["music.battle_dragon_1", "music.battle_warrior_1", "music.victory"], "zwei Bosse nacheinander besiegt");
}, { seconds: 120 });

// ------------------------------------------------------------------------------------------------------------------ Umgebung
/** Ein Spieler auf dem Papier in der wirklichen Welt: Er merkt sich, was er hört. */
function ears(dimension, at, settings = {}) {
  const heard = [], beds = new Map();
  const saved = { "kaw:sounds": JSON.stringify(settings) };
  const paper = {
    id: `papier${++papers}`, typeId: "minecraft:player", name: "Papier", isValid: true, isInWater: false, dimension, location: at, heard, beds, getDynamicProperty: key => saved[key],
    setDynamicProperty: (key, value) => void (saved[key] = value), getHeadLocation: () => ({ x: at.x, y: at.y + 1.6, z: at.z }),
    fogSettings: { remove() {}, push() {}, getTags: () => [] }, getViewDirection: () => ({ x: 1, y: 0, z: 0 }), drifting: [], spawnParticle(id) { this.drifting.push(id); },
    playSound(id, { volume, location, pitch, loopCount }) {
      if (loopCount !== -1) return void heard.push({ id, volume, location, pitch });
      const bed = { volume, fade: (_, target) => void (bed.volume = target), stop: () => void beds.delete(id) };
      beds.set(id, bed);
      return bed;
    },
  };
  particleWish(paper, 1, Infinity);                                  // vor ihr vergehen Stunden in einem Tick: So viele Teilchen auf einmal nähme kein Gerät
  return paper;
}
const minutes = (player, from, n) => {
  for (let now = from; now < from + n * 1200; now += 40) listen(player, now);
  return from + n * 1200;
};

probe("Klänge der Biome", async ({ ok, equal, dimension, at, wait }) => {
  const time = world.getTimeOfDay(), here = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 };
  world.setTimeOfDay(6000);
  const biome = biomeId => ({ id: biomeId, getTags: () => [] });
  /** Die wirkliche Welt, nur in einem anderen Biom. */
  const place = (biomeId, id = dimension.id) => ({
    id, getBiome: () => biome(biomeId), getBlockFromRay: (...a) => dimension.getBlockFromRay(...a), getTopmostBlock: (...a) => dimension.getTopmostBlock(...a),
    getBlock: p => dimension.getBlock(p), getSkyLightLevel: p => dimension.getSkyLightLevel(p),
  });
  // unter freiem Himmel im Urhain
  const outside = ears(place("kingdomsatwar:primeval_forest"), here);
  listen(outside, 0);
  equal(outside.heard.map(h => h.id), ["kaw.ambient.spot.leaves_rustle"], "der Gruß: das Laub rauscht");
  equal([...outside.beds.keys()], ["kaw.ambient.bed.wind_breeze"], "der Wind setzt ein");
  outside.dimension = place("minecraft:desert");
  listen(outside, 40);
  equal(outside.beds.has("kaw.ambient.bed.wind_dry"), false, "an der Grenze noch nichts");
  outside.dimension = place("kingdomsatwar:primeval_forest");
  let now = 80, loud = 0, silent = 0;
  for (let i = 0; i < 900; i++, now += 40) {
    listen(outside, now);
    outside.beds.size ? loud++ : silent++;
  }
  ok(loud > 300 && silent > 150, `der Wind kommt und geht: ${loud * 2} s da, ${silent * 2} s still`);
  const rate = outside.heard.length / 30;
  ok(rate > 1.5 && rate < 5.5, `Einzelklänge: ${rate.toFixed(1)} je Minute`);
  const kinds = new Set(outside.heard.map(h => h.id.split(".").pop()));
  ok(kinds.has("bird_blackbird") && !kinds.has("bird_owl") && !kinds.has("wolf_howl"), `tags singen Amseln, keine Eulen: ${[...kinds]}`);
  ok(outside.heard.every(h => h.volume > 0 && h.volume <= 0.75 && h.pitch > 0.9 && h.pitch < 1.1), "leise");
  ok(outside.heard.every(h => Math.hypot(h.location.x - here.x, h.location.y - here.y - 1.6, h.location.z - here.z) < 14.1), "nah genug, dass das Spiel sie abspielt");
  world.setTimeOfDay(18000);
  // (Das Tageslicht gleitet: Von Mittag auf Mitternacht springt es nur hier, da sänge in den ersten Sekunden manchmal noch eine Amsel. Im Spiel verstummen sie
  // mit der Dämmerung nach und nach)
  now = minutes(outside, now, 0.5);
  outside.heard.length = 0;
  now = minutes(outside, now, 30);
  const night = new Set(outside.heard.map(h => h.id.split(".").pop()));
  ok(night.has("bird_owl") && !night.has("bird_blackbird"), `nachts Eulen, keine Amseln: ${[...night]}`);
  world.setTimeOfDay(6000);
  // in einem Haus: rundum zu
  dimension.runCommand(`fill ${at.x - 7} ${at.y} ${at.z - 7} ${at.x + 7} ${at.y + 5} ${at.z + 7} stone hollow`);
  const inside = ears(place("kingdomsatwar:primeval_forest"), here);
  ok(roofedAt(dimension, here.x, here.y + 1.6, here.z), "das Dach wird erkannt");
  now = minutes(inside, 0, 60);
  ok(surroundings(inside).outdoor < 0.1, `drinnen: ${surroundings(inside).outdoor}`);
  ok(inside.heard.length < outside.heard.length / 2, `drinnen viel seltener: ${inside.heard.length} in einer Stunde`);
  ok(inside.heard.every(h => h.location.y <= here.y + 1.6 + 1.01), "nichts kommt von oben");
  equal(inside.drifting.length, 0, "im Haus schweben keine Sporen");
  ok(new Set(outside.drifting).has("kingdomsatwar:firefly") && new Set(outside.drifting).has("kingdomsatwar:spore_blossom_air"), "im Urhain schweben Sporen und Glühwürmchen");
  // unter einem Laubdach ist man draußen
  dimension.runCommand(`fill ${at.x - 7} ${at.y} ${at.z - 7} ${at.x + 7} ${at.y + 5} ${at.z + 7} air`);
  dimension.runCommand(`fill ${at.x - 7} ${at.y + 4} ${at.z - 7} ${at.x + 7} ${at.y + 5} ${at.z + 7} oak_leaves`);
  ok(!roofedAt(dimension, here.x, here.y + 1.6, here.z), "Laub ist kein Dach");
  world.setTimeOfDay(18000);
  await wait(10);
  const wood = ears(place("kingdomsatwar:primeval_forest"), here);
  listen(wood, 0);
  ok(surroundings(wood).outdoor > 0.7, `nachts unter Bäumen ist man draußen: ${surroundings(wood).outdoor} (Himmelslicht ${dimension.getSkyLightLevel(at)})`);
  world.setTimeOfDay(6000);
  dimension.runCommand(`fill ${at.x - 7} ${at.y + 4} ${at.z - 7} ${at.x + 7} ${at.y + 5} ${at.z + 7} air`);
  // wer lange fort war und wiederkommt, hört das Biom sofort – auch wenn der Wind beim Fortgehen gerade ging
  const back = ears(place("kingdomsatwar:primeval_forest"), here);
  listen(back, 0);
  back.dimension = place("minecraft:desert");
  const later = minutes(back, 40, 5);
  back.dimension = place("kingdomsatwar:primeval_forest");
  for (const t of [0, 40]) listen(back, later + t);
  ok(back.beds.has("kaw.ambient.bed.wind_breeze"), `zurück im Urhain: ${[...back.beds.keys()]}`);
  // eine Scholle hoch über einem: In der Oberwelt ist man dann tief unter der Erde, im Abgrund nicht
  dimension.runCommand(`fill ${at.x - 7} ${at.y + 40} ${at.z - 7} ${at.x + 7} ${at.y + 40} ${at.z + 7} stone`);
  const deep = ears(place("kingdomsatwar:primeval_forest"), here), adrift = ears(place("kingdomsatwar:the_abyss", "kingdomsatwar:the_abyss"), here);
  for (const one of [deep, adrift]) minutes(one, 0, 0.1);
  dimension.runCommand(`fill ${at.x - 7} ${at.y + 40} ${at.z - 7} ${at.x + 7} ${at.y + 40} ${at.z + 7} air`);
  equal([deep.beds.size, adrift.beds.has("kaw.ambient.bed.abyss_chaos")], [0, true], "unter Fels still, unter einer treibenden Scholle des Abgrunds nicht");
  // Weltwechsel, Regler auf null, Nether
  outside.dimension = place("kingdomsatwar:the_void", "kingdomsatwar:the_void");   // in Bedrock ein einziges Biom
  outside.heard.length = 0;
  now = minutes(outside, now, 0.1);
  equal([...outside.beds.keys()].sort(), ["kaw.ambient.bed.void_hum", "kaw.ambient.bed.void_wind"], "in der Leere summt es");
  ok(/void|star_song|sparkle|rock_grind|deep_moan/.test(outside.heard[0]?.id), `Gruß der Leere: ${outside.heard[0]?.id}`);
  const off = ears(place("kingdomsatwar:fae_realm", "kingdomsatwar:fae_realm"), here, { biomes: 0 });
  minutes(off, 0, 1);
  equal(off.heard.length + off.beds.size, 0, "Regler auf null: Stille");
  equal([off.drifting.length, off.drifting[0]], [30, "kingdomsatwar:fae_spark"], "die Feenfunken schweben trotzdem, alle zwei Sekunden");
  const hell = ears({ ...place("minecraft:hell", "minecraft:nether"), getBiome: () => ({ id: "minecraft:hell", getTags: () => ["nether"] }) }, here);
  minutes(hell, 0, 10);
  equal(hell.heard.length + hell.beds.size, 0, "der Nether klingt von selbst");
  const strange = ears({ ...place("minecraft:desert_hills") }, here);
  minutes(strange, 0, 0.1);
  equal([...strange.beds.keys()], ["kaw.ambient.bed.wind_dry"], "unbekanntes Biom: nach dem Namen");
  world.setTimeOfDay(time);
}, { seconds: 40 });

probe("Wind im Sturm", async ({ ok, player, wait }) => {
  const { me } = await player(), gale = () => surroundings(me)?.beds.get("wind_gale")?.volume ?? 0;
  callStorm("sand", 1200);
  for (let i = 0; i < 40 && gale() < 0.3; i++) await wait(10);
  const strongest = gale();
  callStorm(undefined);
  for (let i = 0; i < 40 && gale(); i++) await wait(10);
  ok(strongest >= 0.3, `im Sandsturm heult der Wind: ${strongest}`);
  ok(!gale(), `danach legt er sich: ${gale()}`);
}, { seconds: 50 });

probe("Was ein Gerät verträgt", async ({ ok, equal, player, dimension, wait }) => {
  const { me } = await player(), { x, y, z } = me.location, spot = { x, y: y + 1, z };
  await wait(5);
  particleWish(me, 1, 400);
  equal(particleRoom(dimension, spot, 60, 1), 60, "in Ruhe kommen alle");
  let sent = 60;
  for (let i = 0; i < 40; i++) sent += particleRoom(dimension, spot, 60, 1);
  ok(sent > 340 && sent <= 401, `wilder Kampf: 2.460 verlangt, ${sent} kommen`);
  ok(particlesAlive(me) >= sent, `mitgezählt: ${particlesAlive(me)}`);
  ok(particleRoom(dimension, spot, 30, 1, true) >= 6, "Gefahrenzeichen kommen auch dann noch");
  equal([particleRoom(dimension, { x: x + 90, y, z }, 60, 1), particleRoom(dimension, { x: x + 400, y, z }, 60, 1)], [30, 0], "von fern genügt die Hälfte, wo niemand ist, entsteht nichts");
  await wait(24);
  ok(particlesAlive(me) < 60, `nach einer Sekunde sind sie verblüht: ${particlesAlive(me)}`);
  // Schneefall füllt das Maß fast ganz – ein Zauber kommt trotzdem an, und der Schnee weicht ihm
  const snow = n => {
    const before = particlesAlive(me);
    for (let i = 0; i < n; i++) particle(me, "snowflake", spot, { count: 40, life: 20, mere: true });
    return particlesAlive(me) - before;
  };
  const calm = snow(30), spell = particleRoom(dimension, spot, 60, 1), more = particleRoom(dimension, spot, 60, 1), late = snow(1);
  ok(calm > 250 && spell >= 40 && more >= 20 && late <= 6, `im Schneefall (${calm} Flocken) kommen von je 60 Funken ${spell} und ${more}, danach noch ${late} Flocken`);
  particleWish(me, 1);
}, { seconds: 20 });

// Ein Kranz aus Licht um den Helden (Aura der Kronen, Sternenkranz) ist ein Auftrag für alle seine Lichter, nicht einer je Licht und Takt
probe("Lichter in einem Auftrag", async ({ equal, player, wait }) => {
  const { me } = await player({ name: "Kranz" }), load = arrivals();
  const orders = async move => {
    load.take();
    for (let i = 0; i < 10; i++) {
      if (move) me.teleport({ x: me.location.x + 0.8, y: me.location.y, z: me.location.z });
      orbit(me, "probe", { sparks: true, colors: [0xff4030, 0x40a0ff], radius: 0.8, high: 0.08, pace: 0.12, size: 0.08 });
      await wait(4);
    }
    return load.take().get("Dimension.spawnParticle hero_orbit") ?? 0;
  };
  await wait(20);
  const still = await orders(false), walking = await orders(true);
  load.stop();
  equal([still, walking], [5, 10], "Aufträge in zwei Sekunden: stehend jeder zweite Takt, laufend jeder");
});

probe("Gemalter Himmel", async ({ ok, equal, wait }) => {
  const drawn = [], gaze = { x: 0, y: 1, z: 0 };
  const watcher = (id, settings = {}) => ({
    id: `himmel ${JSON.stringify(settings)}`, isValid: true, typeId: "minecraft:player", dimension: { id }, getHeadLocation: () => ({ x: 0, y: 100, z: 0 }), getViewDirection: () => gaze,
    getVelocity: () => ({ x: 0, y: 0, z: 0 }), getDynamicProperty: key => (key === "kaw:sounds" ? JSON.stringify(settings) : undefined), setDynamicProperty() {}, spawnParticle: (name, at) => drawn.push([name, at]),
  });
  const count = (player, now = 0) => {
    drawn.length = 0;
    return paint(player, now);
  };
  for (const name of ["abyss", "creation"]) {
    ok(pictures(name).length > 10, `${name}: ${pictures(name).length} Bilder`);
    for (const picture of pictures(name)) {
      const right = rightOf(picture, 0.7), { dir } = picture;
      const skew = Math.abs(Math.hypot(right.x, right.y, right.z) - 1) + Math.abs(right.x * dir.x + right.y * dir.y + right.z * dir.z) + Math.abs(Math.hypot(dir.x, dir.y, dir.z) - 1);
      if (skew > 1e-6) ok(false, `${name}: Bild schief (${JSON.stringify([dir, right])})`);
    }
  }
  const up = count(watcher("kingdomsatwar:the_abyss"));
  ok(up >= 5 && up === drawn.length && drawn.every(([name, at]) => name === "kingdomsatwar:vault_abyss" && Math.abs(Math.hypot(at.x, at.y - 100, at.z) - 60) < 1e-6), `Risse über ihm: ${up}`);
  equal([count(watcher("minecraft:overworld")), count(watcher("kingdomsatwar:the_abyss", { particles: "none" }))], [0, 0], "anderswo und ohne Teilchen: nichts");
  ok(count(watcher("kingdomsatwar:the_abyss", { particles: "few" })) < up, "wenige: nur die großen");
  // Schöpfung: erst die Wahre Gestalt öffnet das Auge, erst der Allmächtige bringt die Sonne
  const heaven = watcher("kingdomsatwar:creation"), calm = count(heaven);
  emit("sky_mood", { dimension: "kingdomsatwar:creation", reveal: 1 });
  await wait(60);
  const open = count(heaven);
  emit("sky_mood", { dimension: "kingdomsatwar:creation", reveal: 1, sunrise: 1 });
  await wait(60);
  const blazing = count(heaven);
  emit("sky_mood", { dimension: "kingdomsatwar:creation", reveal: 0, sunrise: 0, flare: 1 });
  await wait(60);
  ok(calm >= 5 && open > calm && blazing > calm, `Bilder über der Schöpfung: ruhig ${calm}, Wahre Gestalt ${open}, Allmächtiger ${blazing}`);
  equal(count(heaven), calm, "danach wie zuvor");
}, { seconds: 30 });

probe("Am Drachennest", async ({ ok, equal, player, dimension, wait }) => {
  // weit weg von den anderen Proben und als einer, den kein Boss beachtet: Das Nest im Verzeichnis weckt sonst seinen Drachen
  const { at } = await stage(dimension, { x: 600, size: 8 }), cell = [Math.floor(at.x / CELL), Math.floor(at.z / CELL)];
  const { me } = await player({ at, mode: "Creative" });
  await wait(45);
  const before = surroundings(me).biome;
  equal([before, me.fogSettings.getTags().includes("kaw_nest")], [dimension.getBiome(me.location).id, false], "zuerst das Biom der Welt, kein eigener Dunst");
  // ein Nest im Verzeichnis der Orte, ohne es zu bauen: Bewohner gelten als schon da
  enter("overworld", ...cell, { k: "fire_dragon_lair", v: 0, p: [Math.floor(at.x), at.y - 2, Math.floor(at.z)], s: PEOPLED }, "t");
  try {
    for (let i = 0; i < 12 && surroundings(me).haze !== "kingdomsatwar:ashlands"; i++) await wait(20);
    equal(surroundings(me).biome, "kingdomsatwar:ashlands", "im Nest klingt es nach Aschlanden");
    equal([me.fogSettings.getTags().includes("kaw_nest"), JSON.stringify(me.fogSettings.getStack()).includes("fog_ashlands")], [true, true], "und ihr Dunst liegt darüber");
    ok([...surroundings(me).beds.keys()].some(bed => ["lava", "embers", "wind_dry"].includes(bed)), `Glut und Lava: ${[...surroundings(me).beds.keys()]}`);
  } finally {
    strike("overworld", ...cell, "t");
  }
  for (let i = 0; i < 12 && surroundings(me).haze; i++) await wait(20);
  equal([surroundings(me).biome, me.fogSettings.getTags().includes("kaw_nest")], [before, false], "draußen ist beides wieder fort");
}, { seconds: 40 });

probe("Klänge aus Sicht des Spielers", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  // Chronik in die Hand nehmen, benutzen, den Eintrag antippen, einstellen
  me.getComponent("minecraft:inventory").container.setItem(0, new ItemStack("kingdomsatwar:chronicle", 1));
  me.selectedSlotIndex = 0;
  pretendDevice(me, "Touch");                                                          // dort liegen die Einstellungen sicher hinter „Mehr …“
  answers(me, ["kaw.hub.more", "kaw.options.title", "kaw.options.sound", "kingdomsatwar.options.biomeAmbience", 3, "kaw.ambience.particles"]);
  await act("use", 0);
  for (let i = 0; i < 20 && setting(me, "biomes") !== 30; i++) await wait(5);
  equal([setting(me, "biomes"), setting(me, "particles")], [30, "few"], "über die Chronik eingestellt");
  equal(particleShare(dimension, me.location), 0.35, "wirkt sofort auf die Teilchen um ihn");
  await wait(210);
  ok(String(me.getDynamicProperty("kaw:sounds")).includes('"biomes":30'), `gespeichert: ${me.getDynamicProperty("kaw:sounds")}`);
  // draußen, dann unter einem Dach
  equal(surroundings(me).roofed, false, "unter freiem Himmel");
  ok(surroundings(me).beds.size > 0, `draußen weht etwas: ${[...surroundings(me).beds.keys()]}`);
  dimension.runCommand(`fill ${at.x - 6} ${at.y} ${at.z - 6} ${at.x + 6} ${at.y + 4} ${at.z + 6} oak_planks hollow`);
  await wait(130);
  equal(surroundings(me).roofed, true, "im Haus");
  ok(surroundings(me).outdoor < 0.1, `drinnen ist man drinnen: ${surroundings(me).outdoor}`);
  equal([...surroundings(me).beds.values()].filter(bed => bed.volume > 0.02).length, 0, "drinnen ist der Wind höchstens zu ahnen");
  dimension.runCommand(`fill ${at.x - 6} ${at.y} ${at.z - 6} ${at.x + 6} ${at.y + 4} ${at.z + 6} air`);
  // Regler auf null, dann ist sofort Ruhe
  answers(me, ["kaw.hub.more", "kaw.options.title", "kaw.options.sound", "kingdomsatwar.options.biomeAmbience", 0, "kingdomsatwar.options.worldMusic", "kingdomsatwar.options.battleMusic",
    "kaw.ambience.particles", "kaw.ambience.particles"]);
  await act("use", 0);
  await wait(60);
  equal([surroundings(me).beds.size, particleShare(dimension, me.location)], [0, 1], "alles aus: still, Teilchen wieder alle");
}, { seconds: 60 });
