// Schmiedeamboss: fünf Schläge im Takt. Der Zeiger läuft hin und her, mit jedem Schlag schneller und die Zone schmaler; aus den Punkten wird die
// Güte des Stücks. Das kostet ein Stück seines Materials – erst nach dem fünften Schlag. Regeln: Java smithing/ForgeRhythm, Forging, ForgeQuality.
import { GRADES, MATERIALS } from "../data/recipes_forge.js";
import { VANILLA } from "../data/spiele.js";
import { G } from "../data/craft_glyphs.js";
import { emit } from "../core/bus.js";
import { particle, sound } from "../core/fx.js";
import { loreLines, relore, single } from "../core/lore.js";
import { stat } from "../core/stats.js";
import { actionbar, join, t } from "../core/text.js";
import { soon } from "../core/time.js";
import { clamp, rand } from "../core/vec.js";
import { bar, stars, WIDTH } from "./bar.js";
import { creative, consume, nameOf, plan } from "./bag.js";
import { refit } from "./gear.js";
import { armorSlot, forgeOf, isMaterial, isTool, isWeapon, materialId, materials } from "./pieces.js";
import { chime, digits, finale, learnLag, moments, play, playing, RUNS, sheet, tag } from "./play.js";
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
/** So lange (Millisekunden) braucht der Zeiger bei jedem Schlag über die Leiste (in Java seit 1.1 fast ebenso lange: 1667 bis 1000). */
const TIMES = [1600, 1350, 1150, 1000, 900];                          // dieselben in tools/kaw/spiele.py (FORGE_TIMES)
const CHANNEL = 176;                                                  // so viele Bildpunkte hat die Bahn: Was zählt, ist genau das, was man sieht
const PAUSE = 10, LAST = 14;
/** Wo das Bild dieses Stücks liegt. */
const pieceOf = id => (id.startsWith("minecraft:") ? sheet(VANILLA.indexOf(id.slice(10)), true) : sheet(Object.keys(MATERIALS).indexOf(id)));
/** `ease`: um so viel breiter sind die Zonen (Schmiedekunst); `struck(hit)`: nach jedem Schlag; `holds()`: hält er das Stück noch? */
export function rhythm({ ease = 1, struck, holds, id = "" } = {}) {
  const zones = Array.from({ length: STRIKES }, () => Math.round(rand(0.18, 0.82) * CHANNEL / 2) * 2 / CHANNEL), hits = [];
  // halbe Breiten: gut und – golden in der Mitte – meisterhaft
  // seit wann der Zeiger läuft und von welcher Seite; der wievielte Lauf es ist; meisterhafte Schläge in Folge; wo der Zeiger des Geräts war, als der Schlag ankam
  let from, side = 0, beat = 0, place = 0, rest = 0, wide = 1, run = 0, shown = 0;
  // (Die goldene Mitte bleibt gleich breit, schwerer macht sie schon das Tempo. Einem mittleren Spieler, der auf 55 Millisekunden genau trifft, gelingt so über einen Realm jedes zweite
  // legendäre Stück, einem ungeübten jedes achte. In Java ist sie seit 1.1 breiter, 0,068 bis 0,060, und es sind gut vier von zehn: Hier zählt dafür die beste von drei Stellen des Ticks, in
  // dem er drückte, und auf einem langen Weg zum Server werden die Felder breiter.)
  const good = n => clamp(Math.round((0.12 - 0.012 * n) * ease * wide * CHANNEL), 6, 40) / CHANNEL, best = () => clamp(Math.round(0.046 * ease * wide * CHANNEL), 3, 20) / CHANNEL;
  const n = () => Math.min(hits.length - (rest ? 1 : 0), STRIKES - 1), time = () => TIMES[n()];
  /** Wo steht der Zeiger zu diesem Zeitpunkt, und wohin läuft er? */
  const at = now => {
    const gone = Math.max(0, now - from) / time(), leg = Math.floor(gone), part = gone - leg, left = (leg + side) % 2 === 0;
    return { place: left ? part : 1 - part, way: left ? 1 : -1, leg };
  };
  const begin = (me, where = 0) => {
    from = me.now;
    side = where;
    beat = (beat + 1) % 10;
    wide = me.wide ?? 1;                                               // nur hier: Mitten im Lauf oder nach dem Schlag spränge das Feld
  };
  return {
    icon: G.hammer_iron, title: t("gui.kingdomsatwar.forge.title"), how: [t("kaw.forge.how.1"), t("kaw.forge.how.2")],
    state: () => ({ place, way: from === undefined ? 1 : at(Date.now()).way, pace: 50 / time(), zone: zones[hits.length], hits, rest }),
    step(input, me) {
      if (holds && me.t % 5 === 0 && !holds()) return [];
      if (from === undefined) begin(me);
      if (rest) {
        if (--rest) return undefined;
        if (hits.length >= STRIKES) return hits;
        begin(me);
      }
      const { place: here, leg } = at(me.now);
      place = here;
      // das Gerät lässt ihn von allein hin und her laufen; erst nach vier Läufen fängt das Bild am Rand neu an, damit Gerät und Server im selben Takt bleiben
      if (leg >= RUNS) begin(me, (leg + side) % 2);
      if (!input.tap) return undefined;
      const zone = zones[hits.length], seen = moments(input, me).map(at), middle = seen[1];
      const hit = seen.reduce((a, b) => (Math.abs(b.place - zone) < Math.abs(a.place - zone) ? b : a)), off = Math.abs(hit.place - zone);
      learnLag(me.player, (middle.place - zone) * middle.way * time() / 50);
      const rating = off <= best() ? 2 : off <= good(hits.length) ? 1 : 0;
      shown = here;
      place = hit.place;
      hits.push(rating);
      rest = hits.length >= STRIKES ? LAST : PAUSE;
      run = rating === 2 ? run + 1 : 0;
      if (run) chime(me, run);
      me.say(t(`gui.kingdomsatwar.forge.${["miss", "good", "perfect"][rating]}`), ["§7", "§a", "§6"][rating]);
      struck?.(rating);
      return undefined;
    },
    picture(me) {
      if (from === undefined) return `F${tag("i", 1)}${pieceOf(id)}${me.keys}`;
      const zone = digits("z", zones[n()] * CHANNEL / 2) + tag("w", good(n()) * CHANNEL, 2) + tag("g", best() * CHANNEL, 2), done = hits.map((hit, i) => tag("abcde"[i], hit)).join("");
      const same = `${zone}${done}${pieceOf(id)}${me.keys}`;
      if (rest) return `F${digits("r", shown * CHANNEL / 2)}${digits("p", place * CHANNEL / 2)}${tag("v", hits[hits.length - 1])}${same}`;
      return `F${tag("h", side)}${tag("s", n())}${tag("x", beat)}${same}`;
    },
    draw(me) {
      const marks = Array.from({ length: STRIKES }, (_, i) => (hits[i] === undefined ? G.star_empty : [G.hammer_iron, G.hammer_steel, G.hammer_gold][hits[i]])).join("");
      const cell = 0.5 / WIDTH, zone = zones[n()];
      return [
        [G.hammer_steel, " §l§6", t("gui.kingdomsatwar.forge.title"), "§r  ", marks, ...(me.said ? [" ", me.said.color, me.said.text] : [])],
        bar(x => {
          const off = Math.abs(x - zone);
          return off <= Math.max(best(), cell) ? "best" : off <= Math.max(good(n()), cell) ? "good" : "empty";
        }, place),
      ];
    },
  };
}

async function forge(player, block) {
  const stack = mainhand(player), id = stack.typeId, need = materials(stack);
  const pay = () => plan(player, [{ match: s => s.typeId !== id && isMaterial(s, need), count: 1 }]);
  const lacking = () => void actionbar(player, "§c", t("block.kingdomsatwar.smithing_anvil.material", nameOf(materialId(need))));
  if (!creative(player) && !pay()) return lacking();
  const at = block.location, dimension = block.dimension, top = { x: at.x + 0.5, y: at.y + 1.05, z: at.z + 0.5 };
  sound(dimension, "smithing_table.use", top, { volume: 0.7, pitch: 0.9 });
  const hits = await play(player, rhythm({
    id, ease: 1 + stat(player, "smith_zone"),
    holds: () => mainhand(player)?.typeId === id,                      // wer das Stück aus der Hand gibt, bricht ab
    struck(hit) {
      sound(dimension, "random.anvil_use", top, { volume: hit ? 0.6 : 0.35, pitch: [0.7, 1.05, 1.35][hit] });
      if (hit) particle(dimension, "lava", top, { count: hit * 2, spread: { x: 0.15, y: 0.05, z: 0.15 } });
      particle(dimension, "small_flame", top, { count: 4 + hit * 3, spread: { x: 0.2, y: 0.05, z: 0.2 }, speed: 0.04 });
    },
  }), { at, block });
  // (am Mausrad gedreht: Das Bild verschwindet, und er soll wissen, warum)
  if (hits && !hits.length) actionbar(player, "§7", t("kaw.play.stopped"));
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
  if (master) particle(dimension, "wax_off", top, { count: 12, spread: { x: 0.3, y: 0.2, z: 0.3 }, speed: 0.6 });
  finale(player, `F${hits.map((hit, i) => tag("abcde"[i], hit)).join("")}${tag("q", grade)}${pieceOf(id)}`, 45);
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
