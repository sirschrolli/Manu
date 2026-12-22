// Schmiedeamboss: fünf Schläge im Takt. Der Zeiger läuft hin und her, mit jedem Schlag schneller und die Zone schmaler; aus den Punkten wird die
// Güte des Stücks. Das kostet ein Stück seines Materials – erst nach dem fünften Schlag. Regeln: Java smithing/ForgeRhythm, Forging, ForgeQuality.
import { GRADES } from "../data/recipes_forge.js";
import { G } from "../data/craft_glyphs.js";
import { emit } from "../core/bus.js";
import { particle, sound } from "../core/fx.js";
import { loreLines, relore, single } from "../core/lore.js";
import { stat } from "../core/stats.js";
import { actionbar, join, t } from "../core/text.js";
import { soon } from "../core/time.js";
import { rand } from "../core/vec.js";
import { bar, stars, WIDTH } from "./bar.js";
import { creative, consume, nameOf, plan } from "./bag.js";
import { refit } from "./gear.js";
import { armorSlot, forgeOf, isTool, isWeapon, materials } from "./pieces.js";
import { learnLag, play, playing } from "./play.js";
import { mainhand, station } from "./station.js";
import { tomeMenu, TOME } from "./enchant.js";

export const STRIKES = 5;
const COLORS = ["§7", "§f", "§e", "§b", "§d"];
export const gradeName = grade => t(`forge_quality.kingdomsatwar.${GRADES[grade].id}`);

/** Die Güte aus den Punkten (je Schlag 0 bis 2): 0 schlicht … 4 legendär. */
export const gradeOf = points => (points >= 10 ? 4 : points >= 8 ? 3 : points >= 6 ? 2 : points >= 4 ? 1 : 0);

loreLines("Schmiedegüte", 40, stack => {
  const grade = forgeOf(stack);
  return grade ? [join(COLORS[grade], t("tooltip.kingdomsatwar.forge_quality", gradeName(grade), G.star.repeat(grade)))] : [];
});

/** Setzt die Güte (eine neue ersetzt die alte). */
export function setGrade(stack, grade) {
  stack.setDynamicProperty("kaw:forge", grade || undefined);
  return relore(stack);
}
/** Lässt es sich schmieden? */
export const forgeable = stack => single(stack) && !!materials(stack) && (isWeapon(stack) || isTool(stack) || !!armorSlot(stack));

// ------------------------------------------------------------------------------------------- der Takt
/** `ease`: um so viel breiter sind die Zonen (Schmiedekunst); `struck(hit)`: nach jedem Schlag; `holds()`: hält er das Stück noch? */
export function rhythm({ ease = 1, struck, holds } = {}) {
  const zones = Array.from({ length: STRIKES }, () => rand(0.18, 0.82)), hits = [];
  const good = n => (0.12 - 0.012 * n) * ease, best = n => (0.034 - 0.003 * n) * ease;
  let place = 0, way = 1, rest = 0;
  // langsamer als in Java (dort 0,85 bis 1,73 Balken in der Sekunde): Das Bild hier kommt nur 20-mal in der Sekunde
  const pace = () => (0.46 + 0.075 * hits.length) / 20;
  return {
    icon: G.hammer_iron, title: t("gui.kingdomsatwar.forge.title"), how: [t("kaw.forge.how.1"), t("kaw.forge.how.2")],
    state: () => ({ place, way, pace: pace(), zone: zones[hits.length], hits, rest }),
    step(input, me) {
      if (holds && me.t % 5 === 0 && !holds()) return [];
      if (rest) return --rest === 0 && hits.length >= STRIKES ? hits : undefined;
      const step = pace(), n = hits.length;
      place += way * step;
      if (place >= 1 || place <= 0) {
        place = Math.max(0, Math.min(1, place));
        way = -way;
      }
      if (!input.tap) return undefined;
      const off = (place - way * step * input.lag - zones[n]) * way;
      learnLag(me.player, off / step);
      // meisterhaft ist ein schmaler Strich: mindestens so breit, dass ein Mensch ihn im Takt von 20 Bildern treffen kann
      const hit = Math.abs(off) <= Math.max(best(n), step * 1.25) ? 2 : Math.abs(off) <= good(n) ? 1 : 0;
      hits.push(hit);
      rest = n + 1 >= STRIKES ? 14 : 5;
      me.say(t(`gui.kingdomsatwar.forge.${["miss", "good", "perfect"][hit]}`), ["§7", "§a", "§6"][hit]);
      struck?.(hit);
      return undefined;
    },
    draw(me) {
      const n = Math.min(hits.length - (rest ? 1 : 0), STRIKES - 1);
      const marks = Array.from({ length: STRIKES }, (_, i) => (hits[i] === undefined ? G.star_empty : [G.hammer_iron, G.hammer_steel, G.hammer_gold][hits[i]])).join("");
      const cell = 0.5 / WIDTH;
      return [
        [G.hammer_steel, " §l§6", t("gui.kingdomsatwar.forge.title"), "§r  ", marks, ...(me.said ? [" ", me.said.color, me.said.text] : [])],
        bar(x => {
          const off = Math.abs(x - zones[n]);
          return off <= Math.max(best(n), cell) ? "best" : off <= Math.max(good(n), cell) ? "good" : "empty";
        }, place),
      ];
    },
  };
}

async function forge(player, block) {
  const stack = mainhand(player), id = stack.typeId, need = materials(stack);
  const pay = () => plan(player, [{ match: s => need.includes(s.typeId) && s.typeId !== id, count: 1 }]);
  const lacking = () => void actionbar(player, "§c", t("block.kingdomsatwar.smithing_anvil.material", nameOf(need[0])));
  if (!creative(player) && !pay()) return lacking();
  const at = block.location, dimension = block.dimension, top = { x: at.x + 0.5, y: at.y + 1.05, z: at.z + 0.5 };
  sound(dimension, "smithing_table.use", top, { volume: 0.7, pitch: 0.9 });
  const hits = await play(player, rhythm({
    ease: 1 + stat(player, "smith_zone"),
    holds: () => mainhand(player)?.typeId === id,                      // wer das Stück aus der Hand gibt, bricht ab
    struck(hit) {
      sound(dimension, "random.anvil_use", top, { volume: hit ? 0.6 : 0.35, pitch: [0.7, 1.05, 1.35][hit] });
      for (let i = 0; i < hit * 3; i++) particle(dimension, "minecraft:lava_particle", top);
      for (let i = 0; i < hit * 4; i++) particle(dimension, "minecraft:basic_flame_particle", { x: top.x + rand(-0.3, 0.3), y: top.y + rand(0, 0.2), z: top.z + rand(-0.3, 0.3) });
    },
  }), { at, block });
  if (!hits?.length) return undefined;
  const slot = player.getComponent("minecraft:equippable").getEquipmentSlot("Mainhand"), piece = slot.hasItem() ? slot.getItem() : undefined;
  if (piece?.typeId !== id) return undefined;
  if (!creative(player)) {
    const takes = pay();
    if (!takes) return lacking();
    consume(player, takes);
  }
  let grade = gradeOf(hits.reduce((a, b) => a + b, 0));
  const master = grade > 0 && grade < 4 && Math.random() < stat(player, "master_smith");
  if (master) grade++;
  slot.setItem(setGrade(piece, grade));
  refit(player);
  sound(dimension, "random.anvil_use", top, { volume: 0.8, pitch: 0.6 });
  if (grade >= 3) sound(dimension, "random.levelup", top, { volume: 0.6, pitch: 1.2 });
  if (master) for (let i = 0; i < 12; i++) particle(dimension, "minecraft:wax_particle", { x: top.x + rand(-0.4, 0.4), y: top.y + rand(0, 0.4), z: top.z + rand(-0.4, 0.4) });
  actionbar(player, COLORS[grade], t(`block.kingdomsatwar.smithing_anvil.${master ? "master_hand" : "done"}`, gradeName(grade), stars(grade, 4)));
  emit("forged", { player, id, grade });
  return grade;
}

station("smithing_anvil", {
  use({ player, block, item }) {
    if (playing(player)) return undefined;
    if (item?.typeId === TOME) return void soon(() => tomeMenu(player, block), "Buch auftragen");
    if (!forgeable(item)) return actionbar(player, "§7", t("block.kingdomsatwar.smithing_anvil.hint"));
    return forge(player, block);
  },
});
