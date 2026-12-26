// Heldenerfahrung und Aufstieg (HeroLevel, HeroFame der Java-Mod): wofür es Erfahrung gibt, wie viel, und die Feier, wenn eine Stufe voll ist.
//
//   award(player, 40, "quest")          gibt Heldenerfahrung (mit allen Zuschlägen) und feiert den Aufstieg
//   emit("hero_xp", { player, amount, reason })   dasselbe für andere Themen, ohne diese Datei zu kennen
import { EnchantmentTypes, GameMode, world } from "@minecraft/server";
import { answer, ask, emit, on } from "../core/bus.js";
import * as effects from "../core/effects.js";
import { everyone } from "../core/everyone.js";
import { scene } from "../core/screen.js";
import { stat } from "../core/stats.js";
import { actionbar, join, t, tell, title } from "../core/text.js";
import { every, guard, later } from "../core/time.js";
import { ORES } from "../data/foes.js";
import { BRANCHES, LEVEL, NODES } from "../data/hero.js";
import { gain } from "./hud.js";
import { isPlayer, killXp, owner } from "./foes.js";
import { burst, particle, ripple, sound, sparks, spiral } from "./light.js";
import { publish } from "./names.js";
import { complete, hero, levelFor, levelOf, save, total } from "./state.js";
import { NAMES, reached } from "./tree.js";

/** Ausgeruht aus der Herberge: ein Viertel mehr (Inn.RESTED_XP). */
const RESTED = 1.25;
export const COLOR = 0xF2C14E;

export function award(player, amount, reason) {
  if (!(amount > 0) || !player?.isValid || player.getGameMode() === GameMode.Spectator) return 0;
  // ein Vampir steigt nicht auf (seine Kraft kommt aus dem Blut); im Dungeon gibt es je nach Stufe mehr
  if (ask("no_hero_xp", { player, reason }, false)) return 0;
  if (effects.level(player, "well_rested")) amount = Math.ceil(amount * RESTED);
  amount = Math.round(amount * ask("hero_xp_factor", { player, reason }, 1));
  const more = stat(player, "xp");
  if (more > 0) amount = Math.ceil(amount * (1 + more) - 1e-6);
  const data = hero(player), cap = total(LEVEL.MAX_LEVEL);
  if (data.xp >= cap) return 0;
  const before = levelFor(data.xp);
  data.xp = Math.min(cap, data.xp + Math.max(1, Math.round(amount)));
  save(player);
  gain(player, amount);
  const level = levelFor(data.xp);
  if (level > before) rise(player, before, level);
  return amount;
}

/** Setzt die Erfahrung (Befehle, Proben): steigt er dabei auf, wird gefeiert. */
export function setXp(player, xp) {
  const data = hero(player), before = levelFor(data.xp);
  data.xp = Math.max(0, Math.min(total(LEVEL.MAX_LEVEL), Math.floor(xp)));
  save(player);
  const level = levelFor(data.xp);
  if (level > before) rise(player, before, level);
  else if (level !== before) emit("level_down", { player, level, before });
  publish(player);
}

function rise(player, before, level) {
  publish(player);
  celebrate(player, before, level);
  emit("level_up", { player, level, before });
}

/** Der Aufstieg: große goldene Schrift, ein Lichtring, eine Spirale, Klang – alle hundert Stufen mit Feuerwerk und Fanfare. */
export function celebrate(player, before, level) {
  const { dimension, location: at } = player;
  const milestone = Math.floor(level / 100) > Math.floor(before / 100);
  const points = level - before;
  title(player, join("§6", t("hero.kingdomsatwar.level_up.title", level)), join("§e", t(points === 1 ? "kaw.hero.level_up.point" : "kaw.hero.level_up.points", points)),
    { fadeIn: 5, stay: milestone ? 70 : 40, fadeOut: 15 });
  scene(player, "aufstieg", milestone ? 90 : 60);
  ripple(dimension, at, COLOR, milestone ? 6 : 3.5, 1);
  spiral(dimension, at, COLOR);
  sparks(dimension, at);
  sound(dimension, "random.levelup", at, { volume: 0.8, pitch: 0.8 });
  sound(dimension, "resonate.amethyst_block", at, { volume: 1, pitch: 1.2 });
  if (milestone) {
    ripple(dimension, at, 0xFFF6DC, 9, 1.4);
    burst(dimension, { ...at, y: at.y + 2.4 }, COLOR, 40, 1.4);
    particle(dimension, "minecraft:large_explosion", { ...at, y: at.y + 3 });
    sound(dimension, "beacon.power", at, { volume: 0.8, pitch: 1.1 });
    sound(dimension, "firework.large_blast", at, { volume: 0.8, pitch: 1 });
    try {
      player.camera.addShake({ type: "Rotational", intensity: 0.03, duration: 0.5 });
    } catch {
      // ohne Kamera (Probenspieler) geht es auch
    }
  }
  // was sich mit der Stufe im Baum öffnet – nur, was der Held schon sieht (beim ersten Mal alle acht Wege auf einmal: Da genügt der Hinweis auf den Baum selbst)
  const data = hero(player);
  const opened = NAMES.filter(name => NODES[name].l > before && NODES[name].l <= level && reached(data, name));
  if (opened.length && before > 0) {
    const names = opened.slice(0, 8).flatMap((name, i) => [i ? "§7, §r" : "", tone(BRANCHES[NODES[name].b].color), t(`hero.kingdomsatwar.skill.${name}`)]);
    tell(player, "§6", t("hero.kingdomsatwar.tree_opened", join(...names, opened.length > 8 ? "§7 …" : "")));
  }
}

/** Das Farbzeichen, das einer Farbe am nächsten kommt (Texte kennen nur feste Farben). */
const TONES = [["§c", 0xFF5555], ["§6", 0xFFAA00], ["§e", 0xFFFF55], ["§a", 0x55FF55], ["§b", 0x55FFFF], ["§9", 0x7C7CFF], ["§d", 0xFF55FF], ["§7", 0xAAAAAA], ["§p", 0xDEB12D], ["§u", 0x9A5CC6],
  ["§s", 0x2CBAA8], ["§n", 0xB4684D], ["§q", 0x11A036], ["§v", 0xEB7114], ["§w", 0x78A5FF]];
export function tone(value) {
  let best = "§f", distance = Infinity;
  for (const [code, c] of TONES) {
    const d = [16, 8, 0].reduce((sum, s) => sum + ((value >> s & 255) - (c >> s & 255)) ** 2, 0);
    if (d < distance) [best, distance] = [code, d];
  }
  return best;
}

// ------------------------------------------------------------------------------------------------ Kampf
on("enemy_killed", ({ player, entity, life, share = 1 }) => {
  const xp = Math.round(killXp(entity, life) * share);                   // (`share`: Einen Boss, den ein Soldat oder Drache fällte, zählt allen nur zum Viertel)
  if (xp) award(player, xp, share < 1 ? "follower" : "kill");
});
// ein Sieg der Soldaten und gezähmten Drachen: ein Viertel davon
world.afterEvents.entityDie.subscribe(guard("Sieg der Gefährten", ({ deadEntity, damageSource: { damagingEntity: killer } }) => {
  if (!killer?.isValid || isPlayer(killer) || !deadEntity.isValid) return;
  const master = owner(killer);
  if (!master) return;
  const xp = killXp(deadEntity);
  if (xp) award(master, Math.max(1, Math.round(xp * LEVEL.FOLLOWER_SHARE)), "follower");
}));

// ------------------------------------------------------------------------------------------------ Erze und Spawner
const TIERS = [["minecraft:netherite_tier", 4], ["minecraft:diamond_tier", 3], ["minecraft:iron_tier", 2], ["minecraft:copper_tier", 1], ["minecraft:stone_tier", 1]];
/** Welche Stufe Erz eine Spitzhacke abbaut (−1: keine Spitzhacke; Gold wie Holz). */
export const pickaxeTier = stack => (stack?.hasTag("minecraft:is_pickaxe") ? TIERS.find(([tag]) => stack.hasTag(tag))?.[1] ?? 0 : -1);
export function enchantment(stack, id) {
  const type = EnchantmentTypes.get(id);
  return type ? stack?.getComponent("minecraft:enchantable")?.getEnchantment(type)?.level ?? 0 : 0;
}

/** Heldenerfahrung für einen abgebauten Block: nichts mit Behutsamkeit oder einem zu schwachen Werkzeug. */
export function oreXp(id, tool) {
  if (id === "minecraft:mob_spawner") return LEVEL.SPAWNER_EXPERIENCE;
  const ore = ORES[id];
  if (!ore || pickaxeTier(tool) < ore[1] || enchantment(tool, "silk_touch")) return 0;
  return ore[0];
}
world.afterEvents.playerBreakBlock.subscribe(guard("Erz", ({ player, brokenBlockPermutation: { type }, itemStackBeforeBreak: tool }) => {
  if (player.getGameMode() === GameMode.Creative) return;
  const xp = oreXp(type.id, tool);
  if (xp) award(player, xp, "ore");
}));

// ------------------------------------------------------------------------------------------------ Biome, Fortschritte, Burgen, andere Themen
/** Name eines Bioms: die der Mod wie in Java, die von Minecraft aus unseren Texten. */
export const biomeName = id => t(`biome.${id.replace(":", ".")}`);

every(40, () => {
  for (const player of everyone()) {
    if (player.getGameMode() === GameMode.Spectator) continue;
    const id = ask("biome", { player }, undefined), data = hero(player);
    if (!id || data.biomes.includes(id)) continue;
    data.biomes.push(id);
    save(player);
    if (data.biomes.length === 1) continue;                 // wo er erwacht, ist keine Entdeckung
    award(player, LEVEL.NEW_BIOME, "biome");
    actionbar(player, "§b", t("hero.kingdomsatwar.discovered", biomeName(id)));
    emit("biome_found", { player, id, count: data.biomes.length });
  }
}, "Biome");

// `frame`: "task", "goal" oder "challenge"; ohne ihn (oder mit `xp: false`) gibt es nichts – das sind die, die nur feiern, was schon Erfahrung brachte
on("achievement", ({ player, frame, xp }) => xp !== false && award(player, LEVEL.ADVANCEMENT[frame] ?? 0, "achievement"));
on("castle_taken", ({ player }) => player && award(player, LEVEL.CONQUEST, "castle"));
on("hero_xp", ({ player, amount, reason }) => award(player, amount, reason));
answer("hero_level", ({ player }) => levelOf(player));
answer("kill_xp", ({ entity, life }) => killXp(entity, life));

world.afterEvents.playerSpawn.subscribe(guard("Held beim Betreten", ({ player }) => {
  complete(player);
  publish(player);
  later(8, () => publish(player), "Namensschild");     // manchmal setzt das Spiel den bloßen Namen erst nach dieser Meldung
}));
