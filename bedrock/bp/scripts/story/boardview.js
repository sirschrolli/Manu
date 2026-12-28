// Die Auftragstafel, wie sie in Java aussieht (client/quest/QuestScreen.java): links die Angebote des Tages, rechts die eigenen Aufträge mit Balken – annehmen und abgeben mit einem Klick –,
// im zweiten Reiter die Questreihen. Ohne Herold ist sie das Auftragsbuch aus dem Hauptmenü. Gemalt in tools/kaw/boards_quest.py; am Handy bleiben die Listen aus board.js.
import { board, coins, portrait } from "../core/board.js";
import { price } from "../core/coins.js";
import { iconOf } from "../core/icons.js";
import { join, lines, t } from "../core/text.js";
import { G as SIGNS } from "../data/town_glyphs.js";
import { icon, near, openBoard, questGoal, shrug, whereabouts } from "./board.js";
import * as chains from "./chains.js";
import { aim, toVillage } from "./guide.js";
import * as icons from "./icons.js";
import { minutes } from "./names.js";
import { abandon, accept, log, MAX_ACTIVE, progressOf, questName, ready, template, turnIn, untilTomorrow } from "./quests.js";
import { own } from "./state.js";

const Q = (id, ...args) => t(`gui.kingdomsatwar.quests.${id}`, ...args), C = (id, ...args) => t(`gui.kingdomsatwar.chains.${id}`, ...args);
/** Ab welcher Heldenstufe eine Reihe dieser Schwierigkeit beginnt; ihr Bild */
const FROM = [0, 0, 30, 80], PICTURES = { caravan: iconOf("kingdomsatwar:caravan_casket"), crypt: "textures/items/bone", masters: iconOf("kingdomsatwar:mithril_ingot") };
const stars = tier => `§f${[1, 2, 3].map(n => (n <= tier ? SIGNS.star : SIGNS.star_off)).join("")}`;
const rewardOf = ({ coins: money, xp }) => join(money ? coins(money) : "", xp ? ` §f${SIGNS.xp}§r§2${xp}` : "");
const rewardTip = (title, { coins: money, xp, reputation }, ...more) => lines(join("§6", title), money && price(money), xp && join("§a", Q("reward_xp", xp)), reputation && join("§b", Q("reward_reputation", reputation)), ...more);
const about = quest => [join("§6", questName(quest)), join("§f", questGoal(quest)), whereabouts(quest)];
const extra = quest => quest.bonus && join("§d", Q("reward_bonus", t(`item.${quest.bonus}`)));
const face = (n, quest) => ({ [n]: { text: join("§l", questName(quest)), icon: icon(quest) }, [`${n}_sterne`]: stars(template(quest).tier), [`${n}_ziel`]: questGoal(quest) });

function questTab(player, herald, state, again) {
  const mine = log(player), full = mine.active.length >= MAX_ACTIVE, act = done => (done ? again() : shrug(player, herald));
  const slots = {
    erfuellt: Q("done", mine.done), links: join("§l", Q("offers")), rechts: join("§l", Q("active", mine.active.length, MAX_ACTIVE)), neue: herald && t("kaw.quest.fresh", minutes(untilTomorrow())),
    keine_angebote: herald ? !mine.offers.length && Q("no_offers") : t("kaw.quest.where"), weg_dorf: !herald && player.dimension.id === "minecraft:overworld" && { run: () => toVillage(player) },
    keine: !mine.active.length && (herald ? Q("none") : t("kaw.quest.none")),
  };
  (herald ? mine.offers : []).slice(0, 3).forEach((quest, i) => {
    const n = `angebot${i}`;
    Object.assign(slots, face(n, quest), {
      [`${n}_lohn`]: rewardOf(quest), [`${n}_dazu`]: quest.bonus && { text: "", icon: iconOf(quest.bonus) }, [`${n}_tipp`]: lines(...about(quest), join("§7", Q("tier", template(quest).tier))),
      [`${n}_lohn_tipp`]: rewardTip(Q("reward"), quest, extra(quest)), [`annehmen${i}`]: { text: full ? Q("full") : "", run: full ? undefined : () => act(near(player, herald) && accept(player, quest)) },
    });
  });
  mine.active.slice(0, 3).forEach((quest, i) => {
    const n = `meiner${i}`, now = progressOf(player, quest), can = ready(player, quest), armed = state.drop === i;
    Object.assign(slots, face(n, quest), {
      [`${n}_zahl`]: join(can ? "§2" : "", Q("count", now, quest.amount)), [`${n}_balken`]: { bar: [can ? "gruen" : "kupfer", now / Math.max(1, quest.amount)] },
      [`${n}_tipp`]: lines(...about(quest), "", rewardTip(Q("reward"), quest, extra(quest))),
      [`abgeben${i}`]: { text: !can ? Q("not_ready") : herald ? "" : t("kaw.quest.ready"), run: can && herald ? () => act(near(player, herald) && turnIn(player, quest)) : undefined },
      // (wie in Java: Aufgeben verlangt einen zweiten Klick auf dieselbe Stelle)
      [`${armed ? "wirklich" : "aufgeben"}${i}`]: { text: Q(armed ? "abandon_confirm" : "abandon"), run: () => (armed ? (abandon(player, quest), again()) : again({ drop: i })) },
    });
  });
  return slots;
}

function chainTab(player, herald, state, again) {
  const mine = chains.log(player), all = chains.CHAINS, how = chain => chains.stateOf(player, chain);
  const picked = all.find(chain => chain.id === state.chain) ?? chains.chainOf(player) ?? all.find(chain => how(chain) === "open") ?? all[0], now = how(picked);
  const slots = { erfuellt: C("finished", mine.done.length, all.length), links: join("§l", C("title")), rechts: join("§l", chains.chainName(picked)), geschichte: t(`quest.kingdomsatwar.chain.${picked.id}.intro`) };
  const pay = chain => rewardTip(C("reward"), chain, chain.bonus && join("§d", C("reward_bonus")), join("§7", C("reward_chapters")));
  all.slice(0, 3).forEach((chain, i) => {
    const n = `reihe${i}`, at = how(chain), count = chain.steps.length, past = at === "done" ? count : at === "active" ? mine.chapter : 0;
    Object.assign(slots, {
      [n]: { text: join(at === "locked" ? "§8" : "", chains.chainName(chain)), icon: PICTURES[chain.id], look: chain === picked ? 3 : 0 }, [`${n}_sterne`]: stars(chain.tier),
      [`${n}_stand`]: at === "locked" ? C("locked", FROM[chain.tier]) : at === "done" ? join("§2", C("done")) : at === "active" ? join("§6", C("chapter_of", mine.chapter + 1, count)) : C("chapters", count),
      [`${n}_punkte`]: `§f${chain.steps.map((_, c) => (c < past ? SIGNS.dot_done : at === "active" && c === past ? SIGNS.dot_now : SIGNS.dot_open)).join(" ")}`,
      [`${n}_lohn`]: rewardOf(chain), [`${n}_dazu`]: chain.bonus && "?", [`${n}_tipp`]: { text: pay(chain), run: chain === picked ? undefined : () => again({ chain: chain.id }) },
    });
  });
  const current = now === "active" ? mine.chapter : now === "done" ? picked.steps.length : -1, step = now === "active" ? picked.steps[current] : undefined;
  picked.steps.slice(0, 5).forEach((one, i) => {
    const line = C("chapter_line", i + 1, i <= current || !i ? chains.stepName(picked, one) : C("future"));
    slots[`kapitel${i}`] = i < current ? join(`§f${icons.CHECK} §2`, line) : i === current ? join(`§f${icons.HERE} §6§l`, line) : join(`§f${icons.OPEN} §8`, line);
  });
  Object.assign(slots, { lohn: rewardOf(picked), lohn_dazu: picked.bonus && "?", lohn_tipp: pay(picked), fertig: now === "done" && join("§l", C("done")) });
  const close = fine => void (fine || shrug(player, herald));
  if (step) {
    const many = step.kind === "hunt" || step.kind === "bring", have = chains.progressOf(player, step), here = chains.atHerald(step), can = here && (step.kind !== "bring" || have >= step.amount), where = chains.whereOf(player);
    Object.assign(slots, {
      jetzt: chains.goalOf(player, picked, step), ...(many ? { jetzt_zahl: Q("count", Math.min(have, step.amount), step.amount), jetzt_balken: { bar: [have >= step.amount ? "gruen" : "kupfer", have / Math.max(1, step.amount)] } } : {}),
      jetzt_wo: step.kind === "report" ? join("§2", C("report_here")) : mine.target ? (where ? C("where", where) : t("chronicle.kingdomsatwar.where.unknown")) : step.kind === "slay" && C("where_unknown"),
      weisen: mine.target && own.of(player).guide && { text: t("kaw.quest.point"), run: () => (aim(player, null), again({ note: { good: true, text: t("kaw.quest.star") } })) },
      abgeben: { text: can ? (herald ? "" : t("kaw.quest.ready")) : C(here ? "missing" : "outside"), run: can && herald ? () => close(near(player, herald) && chains.turnIn(player)) : undefined },
      [state.drop === "reihe" ? "wirklich" : "aufgeben"]: { text: C(state.drop === "reihe" ? "abandon_confirm" : "abandon"), run: () => (state.drop === "reihe" ? (chains.abandon(player), again()) : again({ drop: "reihe" })) },
    });
  } else if (now !== "done") {
    slots.beginnen = { text: now === "locked" ? C("locked", FROM[picked.tier]) : now === "busy" ? C("busy") : herald ? "" : t("kaw.quest.chain.begin"), run: now === "open" && herald ? () => close(near(player, herald) && chains.start(player, picked)) : undefined };
  }
  return slots;
}

/** Zeigt die Tafel (mit Herold) oder das Auftragsbuch (ohne). `state`: { tab, chain, drop, note } */
export function showBoard(player, herald, state = {}) {
  const tab = state.tab ?? "auftraege", again = (more = {}) => showBoard(player, herald, { ...state, note: undefined, drop: undefined, ...more });
  const turn = to => ({ text: " ", look: to === tab ? 3 : 0, run: to === tab ? undefined : () => again({ tab: to }) });
  return board(player, tab, {
    title: herald ? herald.nameTag || t("entity.kingdomsatwar:guild_herald.name") : t("kaw.quest.book"), again: () => openBoard(player, herald), quick: ["reiter_auftraege", "reiter_reihen"],
    slots: {
      kopfbild: { text: "", icon: herald ? portrait(herald) : "textures/kaw/item/wanted_poster" }, reiter_auftraege: turn("auftraege"), reiter_reihen: turn("reihen"),
      meldung: state.note && { text: state.note.text, look: state.note.good ? 0 : 4 }, ...(tab === "reihen" ? chainTab : questTab)(player, herald, state, again),
    },
  });
}
