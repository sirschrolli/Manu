// Die Mini-Bosse der Reiche: Gorrak (Nether), Kettenfürst und Schattenarchivar (Schattenwelt), Geisterkapitän (versunkenes Wrack), Dornenkönigin
// (Feenreich), Chorusgärtner (End), Leerenwärter (die Leere). Zahlen und Künste wie in Java (entity/miniboss/*Entity.java).
import { defineShot, fx, volley, when } from "../core/index.js";
import { barrage, bind, call, nova, rift, step, vortex } from "./arts.js";
import { mini } from "./mini.js";
import { both, burn, ill, rand } from "./tools.js";

const voice = (name, kind) => `kingdomsatwar:entity.${name}.${kind}`;

// ------------------------------------------------------------------------------------------------------------ Gorrak, der Kerkermeister der Bastion
const EMBER = 0xff7a1c;
const CHAINS = { color: 0xb0b0b8, sprite: "star", charge: ["CHAIN_PLACE", 2.4, 0.6], strike: ["MACE_SMASH_GROUND", 2.4, 0.6] };
const GLOWING = { color: EMBER, sprite: "flame", charge: [voice("gorrak", "hurt"), 2.2, 0.85], strike: ["GENERIC_EXPLODE", 2.2, 0.85] };

mini("gorrak", {
  speed: [0.3, 0.34], color: EMBER, element: "fire", music: "warrior", weapon: { id: "kingdomsatwar:morning_star", chance: 0.08 },
  melee: { clip: "hieb", damage: 10, sound: ["CHAIN_PLACE", 1.2, 0.6], rage: burn(3) },
  wakes: { clip: "ruf", look: GLOWING, sound: [[voice("gorrak", "hurt"), 2.6, 0.8], ["CHAIN_PLACE", 2, 0.5]] },
  rages: { look: GLOWING, sound: [[voice("gorrak", "hurt"), 2.4, 0.7]] },
  attacks: [
    vortex("chain", CHAINS, { clip: "chain", radius: 9, pull: 18, strength: 0.17, damage: 9, rest: [150, 50], hit: ill("slowness", 60, 1) }),
    nova("stomp", GLOWING, { clip: "stomp", radius: 5, windup: 18, damage: 9, knock: 0.9, weight: 5, rest: [110, 40], hit: burn(4) }),
    call("prisoners", GLOWING, { clip: "prisoners", id: "minecraft:zombie_pigman", count: 2, max: 4, windup: 26, rest: [360, 80], provoke: true }),
    rift("brand", GLOWING, { clip: "brand", shape: "pillar", size: 0.9, segments: 7, damage: 8, rest: [150, 40], rage: true, hit: burn(5) }),
  ],
});

// ------------------------------------------------------------------------------------------------------------ Kettenfürst
const CHAOS = 0xb04cff;
const LINKS = { color: CHAOS, sprite: "shadow", charge: ["CHAIN_PLACE", 2.4, 0.6], strike: ["ANVIL_LAND", 1.6, 0.6] };
const QUAKE = { color: CHAOS, sprite: "shadow", charge: [voice("chain_lord", "ambient"), 2.2, 0.85], strike: ["MACE_SMASH_GROUND_HEAVY", 2.4, 0.85] };

mini("chain_lord", {
  speed: [0.26, 0.3], color: CHAOS, element: "shadow", music: "dark",
  melee: { clip: "hieb", damage: 10, sound: ["CHAIN_PLACE", 1.4, 0.5], rage: ill("slowness", 40, 1) },
  aura: { sprite: "shadow", color: CHAOS, every: 18 },
  wakes: { clip: "ruf", look: LINKS, sound: [["CHAIN_PLACE", 2.6, 0.4], [voice("chain_lord", "ambient"), 2.4, 0.85]] },
  rages: { look: LINKS, sound: [[voice("chain_lord", "hurt"), 2.2, 0.7], [voice("chain_lord", "ambient"), 2.2, 0.7]] },
  attacks: [
    rift("whip", LINKS, { clip: "whip", shape: "spike", tint: 0x8a7ea8, size: 0.8, segments: 6, damage: 9, weight: 5, rest: [110, 40], hit: ill("slowness", 50, 1) }),
    bind("shackle", LINKS, { clip: "shackle", cage: "cage", windup: 18, last: 45, damage: 5, rest: [150, 50], hit: ill("mining_fatigue", 100, 1) }),
    nova("quake", QUAKE, { clip: "quake", radius: 5, windup: 18, damage: 10, knock: 1.1, rest: [120, 40] }),
    vortex("drag", LINKS, { clip: "drag", radius: 10, pull: 18, strength: 0.18, damage: 9, rest: [160, 40], rage: true, hit: ill("slowness", 60, 2) }),
  ],
});

// ------------------------------------------------------------------------------------------------------------ Geisterkapitän
const TIDE = 0x2fd0c8;
const CANNON = { color: 0xff8a3a, sprite: "water", charge: [voice("ghost_captain", "ambient"), 2.2, 0.85], strike: ["GENERIC_EXPLODE", 2.2, 0.85] };
const SEA = { color: TIDE, sprite: "water", charge: [voice("ghost_captain", "ambient"), 2.2, 0.8], strike: ["TRIDENT_RIPTIDE_1", 2.2, 0.8] };

mini("ghost_captain", {
  speed: [0.27, 0.31], color: TIDE, element: "water", music: "dark",
  melee: { clip: "hieb", damage: 9, rage: ill("mining_fatigue", 80, 1) },
  aura: { sprite: "water", color: TIDE, lift: 0.8, every: 18 },
  wakes: { clip: "ruf", look: SEA, sound: [[voice("ghost_captain", "ambient"), 2.6, 0.92], ["BELL_BLOCK", 2, 0.5]] },
  rages: { look: SEA, sound: [[voice("ghost_captain", "hurt"), 2.4, 0.85], [voice("ghost_captain", "ambient"), 1.8, 0.75]] },
  attacks: [
    barrage("cannonade", CANNON, {
      clip: "cannonade", impact: "blast", count: 4, spread: 4.5, radius: 2, windup: 24, damage: 8, weight: 5, rest: [110, 40],
      hit: (e, boss) => boss.fling(e, { x: rand(-0.6, 0.6), y: 0.4, z: rand(-0.6, 0.6) }),
    }),
    step("board", SEA, { clip: "board", damage: 9, rest: [90, 40], hit: ill("slowness", 50, 1) }),
    call("crew", SEA, { clip: "crew", id: "minecraft:drowned", count: 2, max: 4, windup: 26, rest: [340, 80] }),
    vortex("maelstrom", SEA, { clip: "maelstrom", radius: 10, pull: 20, strength: 0.2, damage: 9, rest: [160, 40], rage: true, hit: ill("slowness", 60, 2) }),
  ],
});

// ------------------------------------------------------------------------------------------------------------ Dornenkönigin
const ROSE = 0xe0457b;
const THORNS = { color: ROSE, sprite: "leaf", charge: [voice("thorn_wight", "hurt"), 2.2, 0.8], strike: ["SWEET_BERRY_BUSH_BREAK", 2.4, 0.8] };
const PETALS = { color: 0xff7ab0, sprite: "leaf", charge: [voice("thorn_wight", "ambient"), 2.2, 0.85], strike: ["BIG_DRIPLEAF_TILT_DOWN", 2.4, 0.85] };
const prick = ill("poison", 60, 1);
defineShot("dornen", { entity: "kingdomsatwar:thorn", size: 0.5, radius: 0.9, seconds: 2.5, trail: "leaf", push: 0.3, hit: (e, s) => ill("poison", s * 20)(e), sound: ["SWEET_BERRY_BUSH_BREAK", 0.9, 1.1] });

mini("thorn_queen", {
  speed: [0.3, 0.34], color: ROSE, element: "nature", music: "beast", voice: "kingdomsatwar:entity.thorn_wight",
  melee: { clip: "slash", damage: 9, hit: 5, afflict: both(ill("poison", 60), ill("slowness", 40)) },
  aura: { sprite: "leaf", color: 0xff7ab0, every: 10 },
  wakes: { clip: "ruf", look: PETALS, sound: [[voice("thorn_wight", "death"), 2.6, 0.8], ["SWEET_BERRY_BUSH_BREAK", 2, 0.5]] },
  rages: { look: THORNS, sound: [[voice("thorn_wight", "hurt"), 2.6, 0.7]] },
  attacks: [
    rift("vines", THORNS, { clip: "vines", shape: "vine", tint: 0xffffff, size: 0.9, segments: 7, damage: 8, rest: [120, 40], hit: prick }),
    barrage("roses", PETALS, { clip: "roses", impact: "bloom", count: 3, spread: 4, radius: 2, windup: 26, damage: 7, rest: [130, 40], hit: both(prick, ill("slowness", 40, 1)) }),
    bind("bramble", THORNS, { clip: "bramble", cage: "vine", windup: 18, last: 50, damage: 4, weight: 3, rest: [150, 50], hit: prick }),
    volley({
      name: "volley", clip: "volley", shot: "dornen", first: 10, every: 8, count: 2, fan: 3, angle: 5, speed: 1.5, damage: 4, lead: 6, spread: 0.05, ticks: 26, cooldown: 110,
      weight: when(4, { near: 4, far: 20 }), sound: [voice("thorn_wight", "volley"), 2, 0.95],
      start(boss) {
        boss.sound(voice("thorn_wight", "ambient"), 2, 0.85);
        fx.ring(boss.dimension, "leaf", boss.center, 1, { n: 14, grow: -1.5, spin: 200, ticks: 12, color: ROSE, size: 0.3 });
      },
      at: { 11: boss => boss.gesture("volley") },
    }),
    call("court", THORNS, { clip: "court", id: "kingdomsatwar:thorn_wight", count: 2, max: 3, windup: 26, rest: [320, 80], rage: true }),
  ],
});

// ------------------------------------------------------------------------------------------------------------ Chorusgärtner
const CHORUS = 0xc77dff;
const PHASE = { color: CHORUS, sprite: "shadow", charge: [voice("chorus_warden", "scream"), 2.2, 0.9], strike: ["ENDERMAN_TELEPORT", 2, 0.9] };
const BLOSSOM = { color: 0xe07aff, sprite: "spore", charge: ["CHORUS_FLOWER_GROW", 2.4, 0.7], strike: ["CHORUS_FRUIT_TELEPORT", 2, 0.7] };

mini("chorus_warden", {
  speed: [0.32, 0.36], color: CHORUS, element: "void", music: "beast",
  melee: { clip: "hieb", damage: 9, rage: ill("levitation", 20, 1) },
  aura: { sprite: "shadow", color: CHORUS, every: 14 },
  wakes: { clip: "ruf", look: PHASE, sound: [[voice("chorus_warden", "scream"), 2.4, 1], ["CHORUS_FLOWER_GROW", 2, 0.5]] },
  rages: { look: PHASE, sound: [[voice("chorus_warden", "scream"), 2.4, 0.8]] },
  attacks: [
    step("phase", PHASE, { clip: "phase", damage: 10, weight: 5, rest: [90, 40], hit: ill("levitation", 30, 1) }),
    rift("hedge", BLOSSOM, { clip: "hedge", shape: "crystal", tint: CHORUS, size: 0.9, segments: 7, damage: 8, rest: [130, 40], hit: ill("levitation", 25) }),
    barrage("blossoms", BLOSSOM, { clip: "blossoms", count: 4, spread: 4, radius: 1.8, windup: 22, damage: 7, rest: [120, 40], hit: ill("slowness", 50, 1) }),
    call("vermin", BLOSSOM, { clip: "vermin", id: "minecraft:endermite", count: 2, max: 4, windup: 24, rest: [300, 80], rage: true }),
  ],
});

// ------------------------------------------------------------------------------------------------------------ Leerenwärter
const LANTERN = 0xffd27a;
const TEAR = { color: 0x5af0ff, sprite: "glow", charge: ["AMETHYST_BLOCK_RESONATE", 2.4, 0.6], strike: ["ENDERMAN_TELEPORT", 2, 0.6] };
const LIGHT = { color: LANTERN, sprite: "star", charge: ["BEACON_ACTIVATE", 2.4, 0.8], strike: ["BEACON_POWER_SELECT", 2.4, 0.8] };

mini("void_keeper", {
  speed: [0.3, 0.34], color: LANTERN, element: "void", music: "dark", voice: "kingdomsatwar:entity.distortling",
  melee: { clip: "hieb", damage: 9, sound: [voice("distortling", "attack"), 1.6, 0.8], afflict: ill("slowness", 50, 1) },
  aura: { sprite: "glow", color: 0x5af0ff, every: 12, lift: 0.5, size: 0.16 },
  wakes: { clip: "ruf", look: LIGHT, sound: [["BEACON_ACTIVATE", 2.6, 0.6], ["AMETHYST_BLOCK_RESONATE", 2, 0.5]] },
  rages: { look: TEAR, sound: [["BEACON_DEACTIVATE", 2.4, 0.5]] },
  attacks: [
    step("rift", TEAR, { clip: "rift", damage: 9, weight: 5, rest: [80, 40], hit: ill("slowness", 60, 2) }),
    rift("beacon", LIGHT, { clip: "beacon", shape: "pillar", size: 0.8, segments: 7, damage: 8, rest: [130, 40] }),
    nova("flash", LIGHT, { clip: "flash", radius: 5.5, windup: 18, damage: 7, knock: 0.8, rest: [120, 40], hit: ill("blindness", 40) }),
    call("echoes", TEAR, { clip: "echoes", id: "kingdomsatwar:distortling", count: 2, max: 3, windup: 22, rest: [320, 80], rage: true }),
  ],
});

// ------------------------------------------------------------------------------------------------------------ Schattenarchivar
const INK = 0x8a5cff;
const PAGES = { color: INK, sprite: "star", charge: [voice("shadow_archivist", "chant"), 2.2, 1], strike: ["BOOK_PAGE_TURN", 2.6, 1] };
const SPELL = { ...PAGES, strike: [voice("shadow_archivist", "cast"), 2.2, 1] };
const GLOOM = { color: 0x5a3a9a, sprite: "smoke", charge: [voice("shadow_archivist", "chant"), 2.2, 1], strike: ["SCULK_SHRIEKER_SHRIEK", 1.8, 1] };

mini("shadow_archivist", {
  speed: [0.28, 0.32], color: INK, element: "shadow", music: "dark",
  melee: { clip: "hieb", damage: 8, afflict: ill("weakness", 50), rage: ill("weakness", 100) },
  aura: { sprite: "star", color: INK, every: 12, lift: 0.6 },
  wakes: { clip: "ruf", look: PAGES, sound: [["BOOK_PAGE_TURN", 2.6, 0.5], [voice("shadow_archivist", "chant"), 2.2, 1]] },
  rages: { look: GLOOM, sound: [[voice("shadow_archivist", "hurt"), 2.2, 0.85], ["SCULK_SHRIEKER_SHRIEK", 1.6, 0.7]] },
  attacks: [
    barrage("pages", PAGES, { clip: "pages", count: 5, spread: 4.5, radius: 1.6, windup: 22, damage: 6, weight: 5, rest: [100, 40], hit: ill("blindness", 40) }),
    bind("shackle", GLOOM, { clip: "shackle", cage: "cage", windup: 18, last: 50, damage: 4, rest: [150, 50], hit: ill("darkness", 80) }),
    nova("whirl", SPELL, { clip: "whirl", radius: 5, windup: 18, damage: 8, knock: 1.1, rest: [120, 40] }),
    call("readers", GLOOM, { clip: "readers", id: "kingdomsatwar:shade_stalker", count: 2, max: 3, windup: 26, rest: [320, 80], rage: true }),
  ],
});
