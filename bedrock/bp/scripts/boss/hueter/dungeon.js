// Die Wächter und Herren der Dungeons: Sandgrab, Spinnennest, Pilzgrotte, Uhrwerk. Zahlen und Künste wie in Java (entity/miniboss/*Entity.java).
import { barrage, bind, call, nova, rift, step, vortex } from "./arts.js";
import { mini } from "./mini.js";
import { both, ill } from "./tools.js";

const voice = (name, kind) => `kingdomsatwar:entity.${name}.${kind}`;

// ------------------------------------------------------------------------------------------------------------ Sandgrab
const SAND = { color: 0xd8b070, sprite: "dust", charge: ["SAND_FALL", 2.2, 0.6], strike: ["SAND_BREAK", 2.2, 0.6] };
const CURSE = { color: 0xf2c14a, sprite: "star", charge: [voice("sand_pharaoh", "chant"), 2.2, 1], strike: [voice("sand_pharaoh", "cast"), 2.2, 1] };
const TOMB_SOUL = { color: 0x7af0e0, sprite: "fire", glow: true, charge: [voice("sand_pharaoh", "chant"), 2.2, 1], strike: ["particle.soul_escape", 2.4, 1] };

mini("sand_pharaoh", {
  speed: [0.26, 0.3], color: 0xf2c14a, element: "earth", music: "dark",
  melee: { damage: 10, afflict: ill("hunger", 120, 1), rage: ill("weakness", 100) },
  aura: { sprite: "dust", color: 0xd8b070 },
  wakes: { look: SAND, sound: [[voice("sand_pharaoh", "chant"), 2.4, 0.95], ["SAND_BREAK", 2.4, 0.5]] },
  rages: { look: SAND, sound: [[voice("sand_pharaoh", "cast"), 2.6, 0.9], [voice("sand_pharaoh", "hurt"), 2.4, 0.75]] },
  attacks: [
    barrage("sand_pillars", SAND, { clip: "special_1", count: 5, spread: 4.5, radius: 1.6, windup: 22, damage: 8, weight: 5, rest: [100, 40], hit: ill("slowness", 40, 1) }),
    bind("curse", CURSE, { clip: "special_2", cage: "cage", windup: 18, last: 50, damage: 5, rest: [150, 50], hit: ill("wither", 80) }),
    call("servants", TOMB_SOUL, { clip: "special_3", id: "minecraft:husk", count: 2, max: 4, windup: 26, rest: [320, 80] }),
    rift("desert_rift", SAND, { clip: "special_4", shape: "spike", segments: 6, damage: 9, rest: [120, 40] }),
    vortex("sandstorm", SAND, { clip: "special_5", radius: 10, pull: 24, strength: 0.2, damage: 10, weight: 5, rest: [160, 40], rage: true, hit: ill("blindness", 60) }),
  ],
});

const GOLD = 0xf2c14a;
const JUDGE = { color: GOLD, sprite: "star", charge: ["BELL_RESONATE", 2.2, 0.6], strike: ["BELL_BLOCK", 2.2, 0.6] };
const DUSK = { color: 0xd8b070, sprite: "dust", charge: [voice("jackal_warden", "ambient"), 2.2, 1.1], strike: ["SAND_BREAK", 2.2, 0.7] };

mini("jackal_warden", {
  speed: [0.29, 0.33], color: GOLD, element: "earth", music: "beast",
  melee: { damage: 10, rage: ill("wither", 60) },
  aura: { sprite: "star", color: GOLD, every: 20 },
  wakes: { look: SAND, sound: [[voice("jackal_warden", "howl"), 2.6, 1], ["BELL_RESONATE", 2, 0.6]] },
  rages: { look: SAND, sound: [[voice("jackal_warden", "howl"), 2.6, 0.9], [voice("jackal_warden", "ambient"), 2.4, 0.9]] },
  attacks: [
    step("shadow_leap", DUSK, { clip: "special_1", damage: 9, weight: 5, rest: [90, 40], hit: ill("slowness", 40, 1) }),
    call("scarabs", SAND, { clip: "special_2", id: "kingdomsatwar:scarab", count: 3, max: 6, windup: 24, rest: [300, 80] }),
    nova("judgement", JUDGE, { clip: "special_3", radius: 5.5, windup: 20, damage: 9, knock: 1, rest: [130, 40], hit: ill("weakness", 80) }),
    vortex("sandstorm", SAND, { clip: "special_4", radius: 9, pull: 20, strength: 0.18, damage: 8, rest: [170, 40], rage: true, hit: ill("blindness", 50) }),
  ],
});

// ------------------------------------------------------------------------------------------------------------ Spinnennest
const SILK = 0xf0ece0, VENOM = 0x7ac943;
const nest = name => ({
  silk: { color: SILK, sprite: "cloud", charge: [voice(name, "ambient"), 2.2, 0.85], strike: ["WOOL_BREAK", 2.2, 0.8] },
  venom: { color: VENOM, sprite: "spore", charge: [voice(name, "ambient"), 2.2, 0.85], strike: ["SLIME_SQUISH", 2.4, 0.8] },
  brood: { color: 0xd8d2c0, sprite: "cloud", charge: ["FROGSPAWN_HATCH", 2.4, 1], strike: [voice(name, "ambient"), 2.2, 1] },
});
const QUEEN = nest("spider_queen"), KNIGHT = nest("spider_knight");

mini("spider_queen", {
  speed: [0.27, 0.31], color: 0xe8b83a, element: "poison", music: "beast", immune: ["poison"], arm: 1.6,
  melee: { damage: 10, afflict: ill("poison", 80, 1), rage: ill("weakness", 100) },
  aura: { sprite: "cloud", color: SILK, every: 18 },
  wakes: { look: QUEEN.silk, sound: [[voice("spider_queen", "hurt"), 2.4, 0.8], [voice("spider_queen", "ambient"), 2.6, 0.85]] },
  rages: { look: QUEEN.venom, sound: [[voice("spider_queen", "hurt"), 2.6, 0.7], [voice("spider_queen", "ambient"), 2.6, 0.75]] },
  attacks: [
    barrage("venom_fountains", QUEEN.venom, { clip: "special_1", count: 5, spread: 4.5, radius: 1.6, windup: 22, damage: 8, weight: 5, rest: [100, 40], hit: ill("poison", 80, 1) }),
    bind("web_prison", QUEEN.silk, { clip: "special_2", cage: "web", windup: 18, last: 50, damage: 5, rest: [150, 50], hit: ill("slowness", 60, 1) }),
    call("brood", QUEEN.brood, { clip: "special_3", id: "kingdomsatwar:spiderling", count: 4, max: 8, windup: 26, rest: [300, 80] }),
    vortex("silk_pull", QUEEN.silk, { clip: "special_4", radius: 10, pull: 22, strength: 0.2, damage: 9, rest: [150, 50], hit: ill("slowness", 60) }),
    nova("poison_cloud", QUEEN.venom, { clip: "special_5", radius: 6.5, windup: 22, damage: 10, weight: 5, rest: [160, 40], rage: true, hit: ill("poison", 120, 1) }),
  ],
});

mini("spider_knight", {
  speed: [0.29, 0.33], color: VENOM, element: "poison", music: "warrior", immune: ["poison"], arm: 1.7,
  melee: { damage: 10, afflict: ill("poison", 60), rage: ill("poison", 100, 1) },
  aura: { sprite: "cloud", color: SILK, every: 20 },
  wakes: { look: KNIGHT.silk, sound: [[voice("spider_knight", "hurt"), 2.2, 0.85], [voice("spider_knight", "ambient"), 2.4, 0.9]] },
  rages: { look: KNIGHT.silk, sound: [[voice("spider_knight", "hurt"), 2.4, 0.75], [voice("spider_knight", "ambient"), 2.4, 0.8]] },
  attacks: [
    step("rappel", KNIGHT.silk, { clip: "special_1", damage: 9, weight: 5, rest: [90, 40], hit: ill("poison", 60) }),
    bind("web_throw", KNIGHT.silk, { clip: "special_2", cage: "web", windup: 16, last: 45, damage: 4, rest: [150, 50], hit: ill("slowness", 60, 1) }),
    nova("venom_thrust", KNIGHT.venom, { clip: "special_3", radius: 5, windup: 20, damage: 8, knock: 0.8, rest: [130, 40], hit: ill("poison", 100, 1) }),
    call("brood", KNIGHT.brood, { clip: "special_4", id: "kingdomsatwar:spiderling", count: 3, max: 6, windup: 24, rest: [300, 80] }),
    vortex("silk_storm", KNIGHT.silk, { clip: "special_5", radius: 9, pull: 20, strength: 0.18, damage: 8, rest: [170, 40], rage: true, hit: ill("slowness", 80, 1) }),
  ],
});

// ------------------------------------------------------------------------------------------------------------ Pilzgrotte
const SPORES = { color: 0x9a7a4a, sprite: "spore", charge: ["PUFFER_FISH_BLOW_UP", 2.4, 0.5], strike: ["PUFFER_FISH_BLOW_OUT", 2.4, 0.5] };
const BLOOM = { color: 0xc8a050, sprite: "spore", charge: ["SPORE_BLOSSOM_PLACE", 2.4, 0.7], strike: ["PUFFER_FISH_BLOW_OUT", 2.4, 0.7] };
const ROOT = { color: 0x7a5a3a, sprite: "dust", charge: ["ROOTED_DIRT_BREAK", 2.4, 0.6], strike: ["ROOTS_BREAK", 2.4, 0.6] };
const GLOW = { color: 0x5ae8d0, sprite: "spore", glow: true, charge: ["SPORE_BLOSSOM_PLACE", 2.4, 0.6], strike: ["PUFFER_FISH_BLOW_OUT", 2.4, 0.6] };
const MYCEL = { color: 0xd8cfe0, sprite: "spore", charge: ["ROOTS_BREAK", 2.4, 0.5], strike: ["MOSS_BREAK", 2.4, 0.5] };

mini("fungal_colossus", {
  speed: [0.25, 0.29], color: 0xc8a050, element: "nature", music: "beast", immune: ["poison", "nausea"], arm: 1.6,
  melee: { damage: 12, hit: 6, afflict: ill("nausea", 80), rage: ill("slowness", 60, 1) },
  aura: { sprite: "spore", color: 0x9a7a4a },
  wakes: { look: SPORES, sound: [[voice("fungal_colossus", "ambient"), 2.2, 0.85], ["PUFFER_FISH_BLOW_OUT", 2.4, 0.4]] },
  rages: { look: SPORES, sound: [[voice("fungal_colossus", "hurt"), 2.4, 0.75]] },
  attacks: [
    nova("spore_stomp", SPORES, { clip: "special_1", radius: 5, windup: 20, damage: 8, knock: 0.9, rest: [130, 40], hit: ill("nausea", 100) }),
    barrage("spore_bloom", BLOOM, { clip: "special_2", impact: "bloom", count: 3, spread: 4, radius: 1.8, windup: 22, damage: 7, rest: [120, 40], hit: ill("poison", 60) }),
    rift("root_rift", ROOT, { clip: "special_3", shape: "vine", segments: 7, damage: 7, rest: [140, 40], hit: ill("slowness", 60, 1) }),
    call("puffers", BLOOM, { clip: "special_4", id: "kingdomsatwar:spore_puffer", count: 2, max: 4, windup: 24, rest: [300, 80] }),
    vortex("spore_storm", SPORES, { clip: "special_5", radius: 8.5, pull: 20, strength: 0.17, damage: 8, rest: [170, 40], rage: true, hit: ill("nausea", 140) }),
  ],
});

mini("mycelium_mother", {
  speed: [0.26, 0.3], color: 0x5ae8d0, element: "nature", music: "beast", immune: ["poison", "nausea"], arm: 1.6,
  melee: { damage: 10, afflict: ill("poison", 80, 1), rage: ill("weakness", 100) },
  aura: { sprite: "spore", color: 0x5ae8d0, glow: true },
  wakes: { look: GLOW, sound: [[voice("mycelium_mother", "ambient"), 2.2, 0.8], ["SPORE_BLOSSOM_PLACE", 2.4, 0.5]] },
  rages: { look: GLOW, sound: [[voice("mycelium_mother", "hurt"), 2.2, 0.75]] },
  attacks: [
    rift("mycel_rift", MYCEL, { clip: "special_1", shape: "vine", tint: 0xe8e0f0, segments: 8, damage: 8, rest: [120, 40], hit: ill("slowness", 60, 2) }),
    barrage("glow_bloom", GLOW, { clip: "special_2", impact: "bloom", count: 5, spread: 4.5, radius: 1.8, windup: 22, damage: 8, weight: 5, rest: [100, 40], hit: ill("poison", 80, 1) }),
    bind("thread_cocoon", MYCEL, { clip: "special_3", cage: "web", windup: 18, last: 50, damage: 5, rest: [150, 50], hit: ill("nausea", 100) }),
    call("brood", ROOT, { clip: "special_4", id: "kingdomsatwar:shroom_walker", count: 2, max: 4, windup: 26, rest: [300, 80] }),
    nova("spore_nova", GLOW, { clip: "special_5", radius: 6.5, windup: 22, damage: 10, weight: 5, rest: [160, 40], rage: true, hit: ill("nausea", 160) }),
  ],
});

// ------------------------------------------------------------------------------------------------------------ Uhrwerk
const BRASS = 0xc8a050, TIME = 0xf0c860;
const clock = kind => voice("hour_warden", kind);
const STEAM = { color: 0xe8e4dc, sprite: "cloud", charge: ["LAVA_EXTINGUISH", 2, 0.6], strike: ["PISTON_EXTEND", 2.4, 0.6] };
const GEARS = { color: BRASS, sprite: "star", charge: [clock("gears"), 2.2, 0.8], strike: [clock("gear_hit"), 2.2, 0.8] };
const SPARK = { color: 0x8ad8ff, sprite: "spark", glow: true, charge: ["BEACON_POWER_SELECT", 2.4, 1.2], strike: ["LIGHTNING_BOLT_IMPACT", 2, 1.2] };

mini("brass_sentinel", {
  speed: [0.24, 0.28], color: BRASS, element: "steel", music: "warrior", immune: ["poison", "nausea"], arm: 1.6,
  melee: { damage: 12, hit: 6, sound: ["ANVIL_LAND", 0.6, 0.8], rage: ill("slowness", 60, 1) },
  aura: { sprite: "cloud", color: 0xe8e4dc, lift: 1.4, every: 22, size: 0.3 },
  wakes: { look: STEAM, sound: [["ANVIL_LAND", 1.6, 0.5], ["LAVA_EXTINGUISH", 2, 0.5], [voice("brass_sentinel", "ambient"), 2.2, 0.9]] },
  rages: { look: SPARK, sound: [["BEACON_ACTIVATE", 2, 0.6], ["LAVA_EXTINGUISH", 2.4, 0.4], [voice("brass_sentinel", "hurt"), 2.2, 0.8]] },
  attacks: [
    nova("steam_burst", STEAM, { clip: "special_1", radius: 5, windup: 20, damage: 8, knock: 1, rest: [130, 40], hit: ill("slowness", 40) }),
    rift("saw_rift", GEARS, { clip: "special_2", shape: "saw", tint: 0xffffff, segments: 7, damage: 7, rest: [140, 40], hit: ill("slowness", 40, 1) }),
    barrage("steam_vents", STEAM, { clip: "special_3", count: 4, spread: 4, radius: 1.6, windup: 22, damage: 7, rest: [120, 40], hit: ill("weakness", 60) }),
    call("rollers", GEARS, { clip: "special_4", id: "kingdomsatwar:gear_roller", count: 2, max: 4, windup: 24, rest: [300, 80] }),
    vortex("magnet_pull", SPARK, { clip: "special_5", radius: 8.5, pull: 20, strength: 0.17, damage: 8, rest: [170, 40], rage: true, hit: ill("slowness", 60, 2) }),
  ],
});

const HOURS = { color: TIME, sprite: "star", charge: [clock("blink"), 2.2, 1], strike: [clock("strike"), 2.2, 1] };
const STILL = { color: TIME, sprite: "star", charge: [clock("time_stop"), 2.2, 1], strike: [clock("frozen"), 2.2, 1] };
const WIND = { color: BRASS, sprite: "cloud", charge: [clock("rewind"), 2.2, 1], strike: ["COPPER_GOLEM_SPAWN", 2.4, 1] };
const TOLL = { color: TIME, sprite: "star", charge: [clock("toll"), 2.4, 0.6], strike: ["BELL_BLOCK", 2.6, 0.6] };

mini("clockmaker", {
  speed: [0.27, 0.31], color: TIME, element: "light", music: "warrior", voice: "kingdomsatwar:entity.hour_warden", immune: ["poison", "nausea"], arm: 1.5,
  melee: { damage: 10, afflict: ill("slowness", 40), rage: ill("weakness", 100) },
  aura: { sprite: "star", color: TIME, every: 20 },
  wakes: { look: HOURS, sound: [[clock("awaken"), 2, 1.1], ["BELL_BLOCK", 1.6, 0.8]] },
  rages: { look: HOURS, sound: [[clock("fury"), 2.2, 1.1], [clock("toll"), 2, 0.8]] },
  attacks: [
    step("time_skip", HOURS, { clip: "special_1", damage: 9, rest: [120, 40], hit: ill("slowness", 40, 1) }),
    bind("time_stop", STILL, { clip: "special_2", cage: "bubble", windup: 20, last: 50, damage: 4, rest: [150, 50] }),
    barrage("cog_rain", GEARS, { clip: "special_3", impact: "cog", tint: 0xffffff, count: 5, spread: 4.5, radius: 1.6, windup: 22, damage: 8, rest: [110, 40], hit: ill("slowness", 40) }),
    call("automatons", WIND, { clip: "special_4", id: "kingdomsatwar:clockwork_soldier", count: 2, max: 4, windup: 26, rest: [300, 80] }),
    nova("midnight_toll", TOLL, { clip: "special_5", radius: 7, windup: 24, damage: 11, knock: 1, weight: 5, rest: [160, 40], rage: true, hit: ill("slowness", 100, 2) }),
  ],
});
export { both };
