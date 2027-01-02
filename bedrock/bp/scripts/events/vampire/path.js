// Der Blutpfad: Jeder getrunkene Tropfen bringt den Vampir weiter, bis Blutstufe 15; jede Stufe gibt einen Punkt für eine der fünf Fähigkeiten.
import { pictured } from "../../core/board.js";
import { openHub } from "../../core/hub.js";
import { particle, sound } from "../../core/fx.js";
import { list } from "../../core/menu.js";
import { join, lines, t, tell } from "../../core/text.js";
import { feat, titleFor } from "../frame.js";
import { levelFor, levelOf, MAX_LEVEL, MAX_RANK, of, rank, SKILLS, spent, total, unspent, vampires } from "./state.js";
import { update } from "./blood.js";
import { showPath } from "./view.js";

const key = name => `vampire.kingdomsatwar.skill.${name}`;
/** Der Satz zu einem Rang („Blut hält 2:30“). */
const EFFECT = {
  bloodthirst: r => t(`${key("bloodthirst")}.rank`, `${Math.floor((2400 + 600 * r) / 1200)}:${String(((2400 + 600 * r) / 20) % 60).padStart(2, "0")}`),
  sunskin: r => t(`${key("sunskin")}.rank`, 25 * r),
  night_hunter: r => t(`${key("night_hunter")}.rank`, 25 + 5 * r, 25 - 5 * r),
  life_drain: r => t(`${key("life_drain")}.rank`, 3 * r),
  shadow_wings: r => t(`${key("shadow_wings")}.rank`, 20 + 10 * r),
};

/** Tropfen aufgenommen: Steigt er auf, sieht und hört er es. */
export function gain(player, drops) {
  const own = of(player), before = levelFor(own.essence);
  if (own.essence >= total(MAX_LEVEL)) return;
  own.essence = Math.min(total(MAX_LEVEL), own.essence + drops);
  vampires.touch(player);
  const level = levelFor(own.essence);
  if (level <= before) return;
  const { dimension, location: at } = player;
  sound(dimension, "BAT_AMBIENT", at, { volume: 1, pitch: 0.6 });
  sound(dimension, "AMETHYST_BLOCK_CHIME", at, { volume: 1.2, pitch: 0.5 });
  for (let i = 0; i < 14; i++) {
    const a = (i / 14) * Math.PI * 2;
    particle(dimension, "dust", { x: at.x + Math.cos(a) * 1.5, y: at.y + 0.3, z: at.z + Math.sin(a) * 1.5 }, { count: 2, spread: { x: 0.1, y: 0.25, z: 0.1 }, color: i % 3 ? 0xb0142a : 0x5a0610, size: 0.9 });
  }
  particle(dimension, "crimson_spore", { ...at, y: at.y + 0.3 }, { count: 20, spread: { x: 1.2, y: 0.3, z: 1.2 } });
  titleFor(player, ["§4", t("vampire.kingdomsatwar.path.title", level)], ["§7", t("kaw.events.vampire.path_hint")], { fadeIn: 5, stay: 45, fadeOut: 20 });
  tell(player, "§4§l", t("vampire.kingdomsatwar.path.level_up", level));
  tell(player, "§7", t("kaw.events.vampire.path_hint"));
  if (level >= MAX_LEVEL) feat(player, "hero/blood_path");
}
export const canLearn = (player, skill) => unspent(player) > 0 && levelOf(player) >= SKILLS[skill] && rank(player, skill) < MAX_RANK;
export function learn(player, skill) {
  if (!canLearn(player, skill)) return false;
  of(player).ranks[skill] = rank(player, skill) + 1;
  vampires.touch(player);
  sound(player.dimension, "ENCHANTMENT_TABLE_USE", player.location, { volume: 0.6, pitch: 0.7 });
  feat(player, "hero/blood_skill");
  update(player);
  return true;
}
/** Passen die Ränge noch zur Blutstufe? Sonst gibt es alle Punkte zurück. */
export function reweigh(player) {
  if (spent(player) <= levelOf(player) && Object.entries(of(player).ranks).every(([skill, r]) => !r || SKILLS[skill] <= levelOf(player))) return;
  of(player).ranks = {};
  vampires.touch(player);
}

/** „Blutstufe 3 · noch 40 Tropfen“ */
export function pathLine(player) {
  const level = levelOf(player), own = of(player);
  return level >= MAX_LEVEL ? t("hud.kingdomsatwar.vampire.path.max", level) : t("hud.kingdomsatwar.vampire.path", level, total(level + 1) - own.essence);
}
const gui = (name, ...args) => t(`gui.kingdomsatwar.blood_path.${name}`, ...args);
export function openPath(player) {
  if (pictured(player)) return showPath(player, { effect: (skill, r) => EFFECT[skill](r), canLearn, learn });
  const level = levelOf(player), own = of(player), free = unspent(player);
  const from = total(level), to = level >= MAX_LEVEL ? from : total(level + 1);
  return list(player, {
    title: gui("title"),
    body: lines(join("§4", gui("level", level, MAX_LEVEL)), level >= MAX_LEVEL ? gui("max") : gui("drops", own.essence - from, to - from), free ? join("§6", free === 1 ? gui("point") : gui("points", free)) : gui("none")),
    entries: [
      ...Object.entries(SKILLS).map(([skill, need]) => {
        const r = rank(player, skill), open = level >= need;
        return {
          text: join(open ? "§0" : "§8", t(key(skill)), `  §4${"●".repeat(r)}§8${"○".repeat(MAX_RANK - r)}`),
          info: open ? (r ? EFFECT[skill](r) : t(`${key(skill)}.desc`)) : gui("locked", need),
          icon: `textures/kaw/gui/vampire/${skill}`,
          run: () => openSkill(player, skill),
        };
      }),
      { text: t("gui.back"), icon: "textures/kaw/gui/vampire/emblem", run: () => openHub(player) },
    ],
  });
}
function openSkill(player, skill) {
  const r = rank(player, skill), can = canLearn(player, skill);
  return list(player, {
    title: t(key(skill)), picture: `textures/kaw/gui/vampire/${skill}`,
    body: lines(t(`${key(skill)}.desc`), "", ...[1, 2, 3].map(n => join(n <= r ? "§4" : "§7", gui("rank", n, EFFECT[skill](n)))), "", levelOf(player) < SKILLS[skill] ? gui("locked", SKILLS[skill]) : r >= MAX_RANK ? gui("max") : gui("points", unspent(player))),
    entries: [
      can && {
        text: t("kaw.events.vampire.learn", r + 1), icon: `textures/kaw/gui/vampire/${skill}`,
        run() {
          learn(player, skill);
          return openPath(player);
        },
      },
      { text: t("gui.back"), icon: "textures/kaw/gui/vampire/emblem", run: () => openPath(player) },
    ],
  });
}
