// Das Fenster des Helden, wie es in Java aussieht (client/hero/CharacterScreen.java): links er selbst mit seinen Werten und dem nächsten Ziel, rechts Stufe und Erfahrung, darunter je nach
// Lesezeichen die acht Wege des Talentbaums oder seine acht Fähigkeiten – ein Klick auf einen Weg zeigt ihn im Baum, ein Klick auf eine Fähigkeit legt sie auf die Taste. Gemalt ist es in
// tools/kaw/boards_hero.py; wer mit den Fingern spielt, behält die Fenster aus menu_window.js.
import { ART, board } from "../core/board.js";
import { soundTo } from "../core/fx.js";
import { maxMana } from "../core/mana.js";
import { join, lines, t } from "../core/text.js";
import { ABILITIES, ARMS, BRANCHES, CRYSTAL, NODES, PER } from "../data/hero.js";
import { choose, chosen, restTicks, waiting } from "./abilities.js";
import { decimal, number } from "./format.js";
import { body as vitals } from "./hud.js";
import { triggerText } from "./learn.js";
import { tone } from "./level.js";
import { strikeDamage } from "./powers.js";
import { set, setting } from "./settings.js";
import { has, hero, levelFor, progress, rank, total } from "./state.js";
import { immortalRest } from "./strikes.js";
import { skillName } from "./texts.js";
import { blocked, crownOf, CROWNS, earned, GATES, IN_BRANCH, LEGEND, nextGoal, points, spent, standing } from "./tree.js";
import { showTree } from "./tree_view.js";

const C = (id, ...args) => t(`gui.kingdomsatwar.character.${id}`, ...args), TOP = 1000, ICONS = "textures/kaw/gui/hero/", LOCK = `${ART}koennen_schloss`;
/** Was menu_window.js beisteuert: die weiteren Lesezeichen (Zubehör, Rucksack …) und die Werte in voller Länge. */
export const more = { marks: () => [], stats: () => undefined };

// ------------------------------------------------------------------------------------------------ Hinweise
/** Was die Heldentalente des Baums gerade bringen (Herz, Hand, Haut und Geist), die Legende und das Licht der Unsterblichkeit. */
function might(player) {
  const r = name => rank(player, name), legend = r(LEGEND) * PER.LEGEND_BONUS, rest = has(player, "immortal") && immortalRest(player);
  return [
    r("hero_heart") && join("§c", C("might.health", decimal(PER.HERO_HEART_HEALTH * r("hero_heart") / 2))), r("hero_might") && join("§e", C("might.damage", decimal(PER.HERO_MIGHT_DAMAGE * r("hero_might"), 2))),
    r("hero_spirit") && join("§b", C("might.mana", PER.HERO_SPIRIT_MANA * r("hero_spirit"), Math.round(PER.HERO_SPIRIT_REGEN * r("hero_spirit") * 100))),
    r("hero_hide") && join("§f", C("might.toughness", decimal(PER.HERO_HIDE_TOUGHNESS * r("hero_hide"), 2))), legend && join("§e", C("legend", decimal(legend * 100))),
    has(player, "immortal") && (rest ? join("§8", C("immortal.rest", Math.ceil(rest / 1200))) : join("§6", C("immortal.ready"))),
  ].filter(Boolean);
}
const goalName = goal => (goal.known.length ? skillName(goal.known[0]) : t(goal.count === 1 ? "hero.kingdomsatwar.goal.talent" : "hero.kingdomsatwar.goal.talents", goal.count));
const goalIcon = goal => (goal.known.length ? NODES[goal.known[0]].i : LOCK);
const goalTone = goal => (goal.known.length ? tone(BRANCHES[NODES[goal.known[0]].b]?.color ?? 0xF2C14E) : "");

/** Was links und oben steht – in beiden Reitern dasselbe. */
function frame(player, data, level) {
  const { max, armor } = vitals(player), xp = data.xp, top = level >= TOP, { heart, mana } = data.crystals, goals = [0, 1, 2, 3].map(skip => nextGoal(data, skip)).filter(Boolean), [goal, ...later] = goals;
  const slots = {
    stufe_zahl: `§r${level}`, titel: C("level", level), name: player.name, von: C("level_of", TOP), erfahrung: { bar: ["gold", top ? 1 : progress(xp)] },
    noch: !top && C("to_next", number(total(level + 1) - Math.floor(xp))), zahlen: top ? C("experience.max", number(xp)) : C("experience", number(xp), number(total(level + 1))),
    stufe_tipp: lines(join("§6", C("level.tip", level, TOP)), join("§7", C("level.hint")), join("§e", C("spent", spent(data), earned(data))), ...might(player)),
    erfahrung_tipp: lines(join("§6", C("sources.title")), !top && join("§e", C("next", number(total(level + 1) - Math.floor(xp)), level + 1)), join("§7", C("sources"))),
    wert0: join("§r", decimal(max / 2)), wert1: `§r${Math.round(maxMana(player))}`, wert2: join("§r", decimal(armor)), wert3: join("§r", decimal(strikeDamage(player))),
    werte_tipp: { text: lines(join("§6", C("stats")), join("§7", C("stats.hint")), ...might(player)), run: () => more.stats(player) },
    fund0: `${heart >= CRYSTAL.MAX ? "§6" : "§r"}${heart}`, fund1: `${mana >= CRYSTAL.MAX ? "§6" : "§r"}${mana}`, fund2: `§r${data.biomes.length}`,
    funde_tipp: lines(join("§c", C("hearts", heart, CRYSTAL.MAX)), join("§b", C("mana", mana, CRYSTAL.MAX)), join("§a", C("biomes", data.biomes.length))),
    ziel_titel: C(goal ? "goal" : "goal.done"),
  };
  if (goal) {
    const from = total(GATES.filter(gate => gate <= level).at(-1) ?? 0), to = total(goal.level), left = goal.level - level;
    Object.assign(slots, {
      // (neben „noch 11“ ist wenig Platz: Hier steht „18 Talente“, wer mit der Maus hinzeigt, liest alles)
      ziel: { text: join(goalTone(goal), goal.known.length ? goalName(goal) : t(`kaw.hero.goal.talent${goal.count === 1 ? "" : "s"}`, goal.count)), icon: goalIcon(goal) }, ziel_rest: left === 1 ? C("goal.one") : C("goal.levels", left), ziel_balken: { bar: ["gold", to > from ? (xp - from) / (to - from) : 1] },
      ziel_tipp: lines(join("§6", C("goal")), join(goalTone(goal), C("goal.at", goalName(goal), goal.level)),
        join("§7", goal.known.length ? t("hero.kingdomsatwar.goal.reward.opens", join(...goal.known.flatMap((name, i) => [i ? ", " : "", skillName(name)]))) : t("hero.kingdomsatwar.goal.reward.hidden", goal.count)),
        join("§e", C("goal.experience", number(Math.max(0, to - Math.floor(xp))))), later.length > 0 && join("§8", C("goal.later")), ...later.map(next => join("§7", C("goal.at", goalName(next), next.level)))),
    });
    later.forEach((next, i) => Object.assign(slots, { [`spaeter${i}_stufe`]: `§r${next.level}`, [`spaeter${i}`]: { text: goalName(next), icon: goalIcon(next) } }));
  }
  return slots;
}

/** Was man in Java dabei hört: Umblättern, und ein Glöckchen, wenn eine Fähigkeit auf die Taste kommt. */
const leaf = player => soundTo(player, "BOOK_PAGE_TURN", { volume: 0.8, pitch: 1.2 });
const take = (player, id, pitch) => (soundTo(player, "AMETHYST_BLOCK_CHIME", { volume: 0.8, pitch }), choose(player, id));

// ------------------------------------------------------------------------------------------------ Talentbaum
/** Die Karte eines Wegs: Punkte, erforschte Knoten, Kronen, und ob er gerade einen Punkt nehmen kann. */
function wayOf(data, arm, now) {
  const own = Object.keys(BRANCHES).filter(branch => BRANCHES[branch].arm === arm), names = own.flatMap(branch => IN_BRANCH[branch]), crowns = own.map(crownOf).filter(Boolean);
  return { sum: names.reduce((n, name) => n + points(data, name), 0), known: names.filter(name => points(data, name) > 0).length, open: names.some(name => !blocked(data, name, now)),
    crowns: crowns.length, worn: crowns.filter(name => points(data, name) > 0).length };
}
function treeTab(player, data, home) {
  const free = Math.max(0, earned(data) - spent(data)), crowned = CROWNS.some(name => points(data, name)), aura = setting(player, "aura"), now = standing(data);
  const slots = {
    punkte: free ? join(C("points", free), " §e★") : join("§7", C("points.none")), verteilt: C("spent", spent(data), earned(data)),
    punkte_tipp: lines(join("§6", C("spent", spent(data), earned(data))), join("§7", C("points.hint", TOP, TOP))),
    [crowned ? "baum_kurz" : "baum"]: { text: lines(join("§6", C("tree.spent_talent", spent(data), earned(data))), C("tree.hint")), run: () => showTree(player, { back: home }) },
    aura: crowned && { look: aura ? 3 : 0, text: lines(join("§6", C(aura ? "aura.on" : "aura.off")), join("§7", C("aura.hint"))), run: () => (set(player, "aura", !aura), home(player)) },
  };
  Object.entries(ARMS).forEach(([arm, { color, icon }], i) => {
    const { sum, known, open, crowns, worn } = wayOf(data, arm, now), name = t(`hero.kingdomsatwar.arm.${arm}`);
    Object.assign(slots, {
      [`weg${i}_bild`]: { text: " ", icon: arm === "craft" ? `${ART}amboss` : icon, look: sum ? 3 : 0 }, [`weg${i}_punkte`]: C("tree.arm_points", sum), [`weg${i}_kronen`]: { text: `${worn ? "§6" : ""}${worn}/${crowns}`, look: worn ? 3 : 0 }, [`weg${i}_stern`]: open && " ",
      [`weg${i}`]: { run: () => showTree(player, { arm, back: home }), text: lines(join(tone(color), "§l", name, "§r"), join("§7", t(`hero.kingdomsatwar.arm.${arm}.desc`)), join("§e", C("tree.arm", sum, known)),
        join(worn ? "§6" : "§8", t("gui.kingdomsatwar.tree.crowns", worn, crowns)), open && join("§a", C("tree.arm_ready")), join("§6", C("tree.arm_click"))) },
    });
  });
  return slots;
}

// ------------------------------------------------------------------------------------------------ Fähigkeiten
function abilityTab(player, level, home) {
  const all = Object.keys(ABILITIES), picked = chosen(player), slots = { anzahl: C("abilities", all.filter(id => has(player, id)).length, all.length), taste: triggerText(player) };
  all.forEach((id, i) => {
    const known = has(player, id), ready = !known && level >= NODES[id].l, wait = known ? waiting(player, id) : 0, name = t(`hero.kingdomsatwar.ability.${id}`), mine = known && id === picked, tint = tone(ABILITIES[id].color);
    Object.assign(slots, {
      [`kann${i}_bild`]: { text: join(known ? tint : "§7", name), icon: `${ICONS}ability/${id}${known && !wait ? "" : "_rest"}`, look: mine ? 3 : known ? 0 : 4 },
      [`kann${i}_stand`]: ready ? join("§e", C("ability.in_tree")) : !known ? C("ability.from", NODES[id].l) : wait ? join("§e", C("ability.rest", Math.ceil(wait / 20))) : mine ? join("§6", C("ability.chosen")) : join("§a", C("ability.ready")),
      [`kann${i}`]: {
        text: lines(join(tint, "§l", name, "§r"), join("§7", t(`hero.kingdomsatwar.ability.${id}.desc`)), join("§3", C("ability.cooldown", Math.round(restTicks(id, Math.max(1, rank(player, id))) / 20))),
          ...(known ? [join("§e", C("ability.rank", rank(player, id), NODES[id].m)), join("§6", C(mine ? "ability.on_key" : "ability.click", triggerText(player)))]
            : [ready ? join("§6", C("ability.waiting")) : join("§8", C("ability.locked", NODES[id].l))])),
        // (wie in Java: eine gelernte kommt auf die Taste, eine, die im Baum wartet, zeigt ihr Knoten; liegt sie schon auf der Taste, ist nichts mehr zu tun)
        run: mine ? undefined : known ? () => (take(player, id, 1.4), home(player)) : ready ? () => (leaf(player), showTree(player, { name: id, back: home })) : undefined,
      },
    });
  });
  return { ...slots, rad: { text: t("kaw.hero.abilities.round"), run: () => showWheel(player) } };
}

/** Das Fähigkeitenrad (client/hero/AbilityWheelScreen.java): In der Mitte steht, was die Fähigkeit unter der Maus kann, ein Klick legt sie auf die Taste – und das Rad ist wieder zu. */
export function showWheel(player) {
  const W = (id, ...args) => t(`gui.kingdomsatwar.ability_wheel.${id}`, ...args), all = Object.keys(ABILITIES), picked = chosen(player), slots = { fuss: t("kaw.hero.abilities.round.hint") };
  const about = (id, wait) => {
    const known = has(player, id), rest = restTicks(id, Math.max(1, rank(player, id)));
    return lines(join(known ? tone(ABILITIES[id].color) : "§7", t(`hero.kingdomsatwar.ability.${id}`)), join(known ? "§f" : "§7", t(`hero.kingdomsatwar.ability.${id}.short`)),
      known ? join("§6", W("cooldown", Math.round(rest / 20))) : join("§7", W("locked", NODES[id].l)), known && (wait ? join("§e", W("resting", Math.ceil(wait / 20))) : join("§a", W("ready"))));
  };
  all.forEach((id, i) => {
    const known = has(player, id), wait = known ? waiting(player, id) : 0, step = wait ? Math.min(4, Math.ceil(4 * wait / restTicks(id, Math.max(1, rank(player, id))))) : "";
    const look = !known ? "rad_zu" : id === picked ? `rad_gewaehlt${step}` : wait ? `rad_ruht${step}` : undefined;
    Object.assign(slots, { [`kann${i}`]: { text: about(id, wait), icon: look && ART + look, run: known ? () => take(player, id, 1.3) : undefined }, [`ab${i}`]: !known && `§r${NODES[id].l}` });
  });
  slots.mitte = about(picked ?? all[0], picked ? waiting(player, picked) : 0);
  return board(player, "rad", { title: t("gui.kingdomsatwar.ability_wheel"), again: () => showWheel(player), slots, focus: `kann${Math.max(0, all.indexOf(picked))}` });
}

/** Zeigt das Fenster; `tab`: „held“ (Talentbaum) oder „koennen“ (Fähigkeiten). */
export function showHero(player, tab = "held") {
  const data = hero(player), level = levelFor(data.xp), home = who => showHero(who, tab);
  const marks = [["held", "tree", `${ICONS}rose`], ["koennen", "abilities", `${ICONS}ability/whirlwind`]]
    .map(([id, key, icon]) => ({ icon, look: id === tab ? 3 : 0, text: lines(join("§6", C(`tab.${key}`)), join("§7", C(`tab.${key}.hint`))), run: id === tab ? undefined : () => (leaf(player), showHero(player, id)) }));
  return board(player, tab, {
    title: C("title"), again: () => showHero(player, tab), quick: ["zeichen0", "zeichen1"],
    slots: { ...frame(player, data, level), ...(tab === "held" ? treeTab(player, data, home) : abilityTab(player, level, home)), ...Object.fromEntries([...marks, ...more.marks(player)].slice(0, 8).map((mark, i) => [`zeichen${i}`, mark])) },
  });
}
