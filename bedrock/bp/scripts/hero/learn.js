// Lernen: Punkte in Knoten stecken, mit allem, was dabei gefeiert wird (Fähigkeit, Streicheln, Licht der Unsterblichkeit, Kleinod, Krone, voller
// Ast), und alles wieder zurücknehmen.
import { world } from "@minecraft/server";
import { emit, on } from "../core/bus.js";
import { pay } from "../core/coins.js";
import { everyone } from "../core/everyone.js";
import { join, t, tell } from "../core/text.js";
import { guard } from "../core/time.js";
import { ABILITIES, BRANCHES, NODES } from "../data/hero.js";
import { burst, cloud, dust, body, ripple, sound, sparks, spiral } from "./light.js";
import { tone } from "./level.js";
import { refresh } from "./powers.js";
import { bookKey, setting } from "./settings.js";
import { hero, levelFor, save, saveNow } from "./state.js";
import { immortalMinutes } from "./strikes.js";
import { branchFull, CROWNS, isCrown, isJewel, LEGEND, NAMES, points, resetCost, spend, spent, valid } from "./tree.js";

const GOLD = 0xF2C14E;
const branchName = id => t(`hero.kingdomsatwar.branch.${id}`);
const skillName = id => t(`hero.kingdomsatwar.skill.${id}`);
const others = (player, ...parts) => everyone().filter(p => p.id !== player.id).forEach(p => tell(p, ...parts));

/** Licht um den Helden: ein doppelter Ring in der Farbe und in Gold, eine Spirale, Totem-Funken – für eine Krone ein Feuerwerk über dem Kopf. */
function shine(player, tint, fireworks) {
  const { dimension, location: at } = player;
  ripple(dimension, at, tint, 4, 1);
  ripple(dimension, at, GOLD, 5.5, 1.3);
  spiral(dimension, at, tint);
  sparks(dimension, at);
  cloud(dimension, "end_rod", body(player, 0.7), 30, { x: 0.2, y: 0.9, z: 0.2 }, 0.03);
  if (!fireworks) return;
  burst(dimension, body(player, 1.8), tint, 40, 1.3);
  cloud(dimension, "firework", body(player, 1.8), 40, 0.15, 0.12);
}

/** Eine Krone ist errungen – und alle anderen hören davon. */
function crowned(player, name) {
  const { b: branch } = NODES[name], tint = BRANCHES[branch].color, { dimension, location: at } = player;
  tell(player, "§e", t("hero.kingdomsatwar.crown.won", join(tone(tint), branchName(branch), "§e"), join("§6§l", skillName(name), "§r")));
  tell(player, "§7", t(`hero.kingdomsatwar.skill.${name}.desc`));
  others(player, "§e", t("hero.kingdomsatwar.crown.announce", player.name, join(tone(tint), branchName(branch), "§e"), join("§6§l", skillName(name), "§r")));
  sound(dimension, "ui.toast.challenge_complete", at, { volume: 0.9 });
  sound(dimension, "block.beacon.power_select", at, { volume: 1, pitch: 1.2 });
  sound(dimension, "block.amethyst_block.resonate", at, { volume: 1, pitch: 0.7 });
  shine(player, tint, true);
}
/** Ein Kleinod: ein Ring aus Licht in der Farbe des Asts, Funken, ein heller Klang. */
function jewel(player, name) {
  const { b: branch } = NODES[name], tint = BRANCHES[branch].color, { dimension, location: at } = player;
  tell(player, "§b", t("hero.kingdomsatwar.jewel.won", join(tone(tint), branchName(branch), "§b"), join(tone(tint), "§l", skillName(name), "§r")));
  tell(player, "§7", t(`hero.kingdomsatwar.skill.${name}.desc`));
  sound(dimension, "block.amethyst_block.resonate", at, { volume: 1, pitch: 1.3 });
  sound(dimension, "entity.player.levelup", at, { volume: 0.6, pitch: 1.5 });
  sound(dimension, "block.amethyst_cluster.break", at, { volume: 0.8, pitch: 1.2 });
  ripple(dimension, at, tint, 2.5, 0.9);
  dust(dimension, body(player, 0.7), tint, 30, { x: 0.6, y: 0.9, z: 0.6 }, 1.2);
  cloud(dimension, "end_rod", body(player, 0.7), 16, { x: 0.3, y: 0.6, z: 0.3 }, 0.04);
}
/** Der erste Punkt in der Legende (ab Heldenstufe 800): gefeiert wie eine Krone. */
function legendary(player, name) {
  const { dimension, location: at } = player;
  tell(player, "§6§l", t("gui.kingdomsatwar.tree.legend_won"));
  tell(player, "§7", t(`hero.kingdomsatwar.skill.${name}.desc`));
  sound(dimension, "ui.toast.challenge_complete", at, { volume: 0.9 });
  sound(dimension, "block.beacon.power_select", at, { volume: 1, pitch: 1.2 });
  sound(dimension, "block.amethyst_block.resonate", at, { volume: 1, pitch: 0.7 });
  shine(player, GOLD, true);
}
/** Ein Ast ist ganz voll. */
function completed(player, branch) {
  tell(player, "§e", t("hero.kingdomsatwar.crown.full", join("§6§l", branchName(branch), "§r§e")));
  others(player, "§e", t("hero.kingdomsatwar.crown.full_announce", player.name, join("§6§l", branchName(branch), "§r")));
  sound(player.dimension, "entity.player.levelup", player.location, { volume: 1, pitch: 0.6 });
  shine(player, GOLD, false);
}

/** Was am Baum als Fortschritt zählt (die Kennungen der Java-Mod); gemeldet wird jedes einmal je Sitzung. */
const FEATS = {
  "hero/first_talent": data => spent(data) > 0,
  "hero/ability": data => Object.keys(ABILITIES).some(id => points(data, id) > 0),
  "hero/pat": data => points(data, "pat") > 0,
  "hero/immortal": data => points(data, "immortal") > 0,
  "hero/legend": data => points(data, LEGEND) > 0,
  "hero/living_legend": data => points(data, LEGEND) >= NODES[LEGEND].m,
  "hero/mastery": data => NAMES.some(name => NODES[name].tier === 1 && points(data, name) >= NODES[name].m),
  "hero/grand": data => NAMES.some(name => NODES[name].tier === 2 && points(data, name) > 0),
  "hero/crown": data => CROWNS.some(name => points(data, name) > 0),
  "hero/crowns": data => CROWNS.filter(name => points(data, name) > 0).length >= 5,
  "hero/full_branch": data => Object.keys(BRANCHES).some(branch => !branch.startsWith("trunk") && branchFull(data, branch)),
};
const told = new Set();
function feats(player) {
  const data = hero(player);
  for (const [id, reached] of Object.entries(FEATS)) {
    if (told.has(`${player.id}|${id}`) || !reached(data)) continue;
    told.add(`${player.id}|${id}`);
    emit("feat", { player, id });
  }
}

/** Wie man die Fähigkeit auslöst, in Worten. */
export function triggerText(player) {
  const way = setting(player, "trigger"), key = way === "book" && bookKey(player);
  return key ? t("kaw.hero.trigger.book_at", key) : t(`kaw.hero.trigger.${way}`);
}

/** Steckt bis zu `count` Punkte in einen Knoten. Gibt zurück, wie viele es waren und was sich dadurch zeigt. */
export function learn(player, name, count = 1) {
  const data = hero(player), had = points(data, name), branch = NODES[name].b, wasFull = branchFull(data, branch);
  const result = spend(data, name, count);
  if (!result.spent) return result;
  save(player);
  refresh(player);
  const { dimension, location: at } = player;
  sound(dimension, "block.enchantment_table.use", at, { volume: 0.6, pitch: 1.3 });
  if (result.opened.length) sound(dimension, "block.amethyst_block.resonate", at, { volume: 0.9, pitch: 1.2 });
  if (!had) {
    if (name === "pat") tell(player, "§d", t("kaw.hero.reward.pat"));
    else if (name === "immortal") tell(player, "§6", t("hero.kingdomsatwar.reward.immortal", immortalMinutes(player)));
    else if (isCrown(name)) crowned(player, name);
    else if (isJewel(name)) jewel(player, name);
    else if (name === LEGEND) legendary(player, name);
    else if (ABILITIES[name]) tell(player, "§b", t("hero.kingdomsatwar.ability_up", join("§l", t(`hero.kingdomsatwar.ability.${name}`), "§r§b"), join("§e", triggerText(player), "§b")));
  }
  if (!branch.startsWith("trunk") && !wasFull && branchFull(data, branch)) completed(player, branch);
  emit("talent_learned", { player, id: name, points: points(data, name) });
  feats(player);
  return result;
}

/** Nimmt alle Punkte zurück – gegen drei Bronze je Punkt. `false`, wenn das Geld nicht reicht oder nichts verteilt ist. */
export function reset(player) {
  const data = hero(player);
  if (!spent(data) || !pay(player, resetCost(data), "tree_reset")) return false;
  clearTree(player);
  saveNow(player);
  sound(player.dimension, "item.book.page_turn", player.location, { volume: 1, pitch: 0.9 });
  return true;
}
/** Alle Punkte zurück, ohne zu bezahlen (das Aufräumen, der Spielleiter). */
export function clearTree(player) {
  hero(player).skills = {};
  save(player);
  refresh(player);
}

/** Passen Punkte und Stufe nicht mehr zusammen, bekommt er alle kostenlos zurück. */
export function settle(player) {
  const data = hero(player);
  if (valid(data)) return false;
  clearTree(player);
  tell(player, "§6", t("hero.kingdomsatwar.settled", levelFor(data.xp)));
  return true;
}
on("level_down", ({ player }) => settle(player));
world.afterEvents.playerSpawn.subscribe(guard("Fertigkeiten beim Betreten", ({ player, initialSpawn }) => initialSpawn && settle(player)));
