// Schmiedeamboss: fünf Schläge im Takt. Der Zeiger läuft hin und her, mit jedem Schlag deutlich schneller und die Zone sichtbar schmaler; aus den Punkten
// wird die Güte des Stücks. Das kostet ein Stück seines Materials, gleich zu Beginn: Wer aufhört, bekommt es nicht zurück (Java 1.1.2). Regeln: Java
// smithing/ForgeRhythm, Forging, ForgeQuality.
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
import { asPicture, astrayBy, digits, learnLag, moments, play, playing, RUNS, sheet, show, tag, wipe } from "./play.js";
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
/** So lange (Millisekunden) braucht der Zeiger bei jedem Schlag über die Leiste (Java ForgeRhythm.SPEED: 0,66 bis 1,25 Leisten je Sekunde). */
const TIMES = [1515, 1266, 1075, 926, 800];                           // dieselben in tools/kaw/spiele.py (FORGE_TIMES)
/** Halbe Breite der Zone und der goldenen Mitte bei jedem Schlag (ForgeRhythm.GOOD_HALF, PERFECT_HALF). */
export const GOOD_HALF = [0.125, 0.106, 0.088, 0.072, 0.057], BEST_HALF = [0.058, 0.048, 0.038, 0.029, 0.022];
/** Wie genau der Server den Druck kennt: auf einen Tick. So viel davon (Anteil zu beiden Seiten) kommt dem Schmied zugute; dann ist es so schwer wie in Java (nachgerechnet: legendär
 *  gelingt einem geübten Schmied dort in 21, hier in 22 von hundert Gängen, einem mittleren in 3 und 5). */
const DOUBT = 0.1;
const CHANNEL = 176;                                                  // so viele Bildpunkte hat die Bahn
const PAUSE = 10;
/** Wo das Bild dieses Stücks liegt. */
const pieceOf = id => (id.startsWith("minecraft:") ? sheet(VANILLA.indexOf(id.slice(10)), true) : sheet(Object.keys(MATERIALS).indexOf(id)));
/** `ease`: um so viel breiter sind die Zonen (Schmiedekunst); `struck(hit)`: nach jedem Schlag; `holds()`: hält er das Stück noch? `name`: wie es heißt */
export function rhythm({ ease = 1, struck, holds, id = "", name } = {}) {
  const zones = Array.from({ length: STRIKES }, () => Math.round(rand(0.18, 0.82) * CHANNEL / 2) * 2 / CHANNEL), hits = [];
  // halbe Breiten in ganzen Bildpunkten, damit gilt, was zu sehen ist: gut und – golden in der Mitte – meisterhaft
  const good = n => clamp(Math.round(GOOD_HALF[n] * ease * CHANNEL), 6, 44) / CHANNEL, best = n => clamp(Math.round(BEST_HALF[n] * ease * CHANNEL), 3, 24) / CHANNEL;
  // seit wann der Zeiger läuft und von welcher Seite (und wie er lief, ehe er zuletzt am Rand neu ansetzte); der wievielte Lauf es ist; wo der Zeiger des Geräts war, als der Schlag ankam
  let from, side = 0, past, beat = 0, place = 0, rest = 0, shown = 0;
  const n = () => Math.min(hits.length - (rest ? 1 : 0), STRIKES - 1), time = () => TIMES[n()];
  /** Wo steht der Zeiger zu diesem Zeitpunkt, und wohin läuft er? (Wessen Schlag gleich nach dem Neuansetzen ankommt, der sah noch den Lauf davor: Ein Treffer dicht am Rand galt sonst als daneben.) */
  const at = now => {
    const run = past && now < from ? past : { from, side };
    const gone = Math.max(0, now - run.from) / time(), leg = Math.floor(gone), part = gone - leg, left = (leg + run.side) % 2 === 0;
    return { place: left ? part : 1 - part, way: left ? 1 : -1, leg };
  };
  const begin = (me, where = 0, before = undefined) => {
    from = me.now;
    side = where;
    past = before;
    beat = (beat + 1) % 10;
  };
  return {
    kind: "forge", name: name && ["S", t("gui.kingdomsatwar.forge.title_item", name)], icon: G.hammer_iron, title: t("gui.kingdomsatwar.forge.title"), how: [t("kaw.forge.how.1"), t("kaw.forge.how.2"), t("gui.kingdomsatwar.forge.warning")], intro: 9,
    state: () => ({ place, way: from === undefined ? 1 : at(Date.now()).way, pace: 50 / time(), zone: zones[hits.length], hits, rest }),
    step(input, me) {
      if (holds && me.t % 5 === 0 && !holds()) return [];
      if (from === undefined) begin(me);
      if (rest) {
        if (--rest) return undefined;
        begin(me);
      }
      const { place: here, leg } = at(me.now);
      place = here;
      // das Gerät lässt ihn von allein hin und her laufen; erst nach ein paar Läufen fängt das Bild am Rand neu an, damit Gerät und Server im selben Takt bleiben
      if (leg >= RUNS) begin(me, (leg + side) % 2, { from, side });
      if (!input.tap) return undefined;
      const zone = zones[hits.length], seen = moments(input, me, DOUBT).map(at);
      const hit = seen.reduce((a, b) => (Math.abs(b.place - zone) < Math.abs(a.place - zone) ? b : a)), off = Math.max(0, Math.abs(hit.place - zone) - me.slack / time());
      learnLag(me.player, astrayBy(t => at(me.now - t * 50 - input.since * 0.5).place, zone, input.lag), true);
      const rating = off <= best(hits.length) ? 2 : off <= good(hits.length) ? 1 : 0;
      shown = here;
      place = hit.place;
      if (rating === 2) me.sound("note.bell", 1.6 + hits.length * 0.1, 0.35);
      if (!rating) me.sound("note.bass", 0.6, 0.35);
      hits.push(rating);
      rest = PAUSE;
      me.say(t(`gui.kingdomsatwar.forge.${["miss", "good", "perfect"][rating]}`), ["§7", "§f", "§6"][rating]);
      struck?.(rating);
      return hits.length >= STRIKES ? hits : undefined;
    },
    picture(me) {
      // (beim ersten Mal steht da, wie es geht; danach geht es wie in Java gleich los)
      if (from === undefined) return `F${tag("i", me.first ? 1 : 2)}${pieceOf(id)}${me.keys}`;
      const zone = hits.length >= STRIKES ? "" : digits("z", zones[n()] * CHANNEL / 2) + tag("w", good(n()) * CHANNEL, 2) + tag("g", best(n()) * CHANNEL, 2), done = hits.map((hit, i) => tag("abcde"[i], hit)).join("");
      const same = `${zone}${done}${pieceOf(id)}${me.keys}`;
      if (rest) return `F${digits("r", shown * CHANNEL / 2)}${digits("p", place * CHANNEL / 2)}${tag("v", hits[hits.length - 1])}${hits.length < STRIKES ? tag("u", hits.length) : ""}${same}`;
      return `F${tag("h", side)}${tag("s", n())}${tag("x", beat)}${tag("u", hits.length)}${same}`;
    },
    draw(me) {
      const marks = Array.from({ length: STRIKES }, (_, i) => (hits[i] === undefined ? G.star_empty : [G.hammer_iron, G.hammer_steel, G.hammer_gold][hits[i]])).join("");
      const cell = 0.5 / WIDTH, zone = zones[n()];
      return [
        [G.hammer_steel, " §l§6", t("gui.kingdomsatwar.forge.title"), "§r  ", marks, ...(me.said ? [" ", me.said.color, me.said.text] : [])],
        bar(x => {
          const off = Math.abs(x - zone);
          return off <= Math.max(best(n()), cell) ? "best" : off <= Math.max(good(n()), cell) ? "good" : "empty";
        }, place),
      ];
    },
  };
}

async function forge(player, block) {
  const stack = mainhand(player), id = stack.typeId, need = materials(stack);
  const pay = () => plan(player, [{ match: s => s.typeId !== id && isMaterial(s, need), count: 1 }]);
  const lacking = () => void actionbar(player, "§c", t("block.kingdomsatwar.smithing_anvil.material", nameOf(materialId(need))));
  // Das Material liegt im Feuer, sobald es losgeht (Java Forging.start, seit 1.1.2): Wer nach einem schlechten Schlag aufhört, fängt nicht umsonst von vorn an
  const free = creative(player);
  if (!free) {
    const takes = pay();
    if (!takes) return lacking();
    consume(player, takes);
  }
  const at = block.location, dimension = block.dimension, top = { x: at.x + 0.5, y: at.y + 1.05, z: at.z + 0.5 };
  sound(dimension, "smithing_table.use", top, { volume: 0.7, pitch: 0.9 });
  const game = rhythm({
    id, name: stack.nameTag ?? nameOf(id), ease: 1 + stat(player, "smith_zone"),
    holds: () => mainhand(player)?.typeId === id,                      // wer das Stück aus der Hand gibt, bricht ab
    struck(hit) {
      sound(dimension, "random.anvil_use", top, { volume: hit ? 0.6 : 0.35, pitch: [0.7, 1.05, 1.35][hit] });
      if (hit) particle(dimension, "lava", top, { count: hit * 2, spread: { x: 0.15, y: 0.05, z: 0.15 } });
      particle(dimension, "small_flame", top, { count: 4 + hit * 3, spread: { x: 0.2, y: 0.05, z: 0.2 }, speed: 0.04 });
    },
  });
  const hits = await play(player, game, { at, block, keep: true });
  if (!player.isValid) return undefined;
  const slot = player.getComponent("minecraft:equippable")?.getEquipmentSlot("Mainhand"), piece = slot?.hasItem() ? slot.getItem() : undefined;
  // aufgehört, weggegangen oder das Stück aus der Hand gegeben: Es zischt, und das Material ist fort
  if (!hits?.length || piece?.typeId !== id) {
    wipe(player);
    if (free) actionbar(player, "§7", t("kaw.play.stopped"));
    else {
      actionbar(player, "§c", t("block.kingdomsatwar.smithing_anvil.wasted"));
      sound(dimension, "random.fizz", top, { volume: 0.4, pitch: 1.3 });
    }
    return undefined;
  }
  let grade = gradeOf(hits.reduce((a, b) => a + b, 0));
  const master = grade > 0 && grade < 4 && Math.random() < stat(player, "master_smith");
  if (master) grade++;
  slot.setItem(setGrade(piece, grade));
  refit(player);
  sound(dimension, "random.anvil_use", top, { volume: 0.8, pitch: 0.6 });
  const [noise, pitch, volume] = [["note.bass", 0.5, 0.5], ["random.orb", 0.9, 0.45], ["random.orb", 0.9, 0.45], ["random.levelup", 1.2, 0.45], ["random.levelup", 1, 0.6]][grade];
  sound(dimension, noise, top, { volume, pitch });
  if (master) {
    sound(dimension, "block.amethyst_block.resonate", top, { pitch: 1.3 });
    particle(dimension, "wax_off", top, { count: 12, spread: { x: 0.3, y: 0.2, z: 0.3 }, speed: 0.6 });
  }
  emit("forged", { player, id, grade });
  // über dem Amboss steht die Güte, bis er klickt (höchstens vier Sekunden)
  const told = [COLORS[grade], t(`block.kingdomsatwar.smithing_anvil.${master ? "master_hand" : "done"}`, gradeName(grade), stars(grade, 4))];
  if (asPicture(player)) show(player, `${game.picture({ keys: "" })}${tag("q", grade)}`, { stay: 80, wait: 12, name: game.name, line: master ? ["M", ...told] : undefined, at, block });
  else actionbar(player, ...told);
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
