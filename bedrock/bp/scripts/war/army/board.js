// Der Feldherrentisch und die Söldnertafel, wie sie in Java aussehen (client/army/WarTableScreen, MercenaryScreen): links die Leute, in der Mitte der gewählte im Bilderrahmen, rechts Rang, Werte
// und Preise. Gemalt sind sie in tools/kaw/boards_war.py. Wer mit den Fingern spielt oder die einfachen Fenster hat, bekommt dasselbe als Listen (windows.js); getan wird es immer dort.
import { ART, board, coins, face } from "../../core/board.js";
import { canAfford, count, split, total as purse } from "../../core/coins.js";
import { iconOf, nameOf as goodsName } from "../../core/icons.js";
import { join, lines, t } from "../../core/text.js";
import { G as SIGNS } from "../../data/town_glyphs.js";
import { campInfo } from "../camp/camp.js";
import { fullLife, life, stats } from "../fighter.js";
import { townOf } from "../links.js";
import { march, returnHome } from "./garrison.js";
import { levelOf, nameOf } from "./men.js";
import { mercenariesAt } from "./mercenaries.js";
import { missing, supply } from "./provisions.js";
import { armyLimit, armySize, room } from "./roster.js";
import { CAMP, LIFE_PER_COIN, MAX_RANK, MAX_RATIONS, PROMOTIONS, TYPES, hirePrice, promotions, rankCost, rankName, typeName } from "./types.js";
import { MAX_LEVEL, minLevel, progress, total } from "./veterancy.js";
import * as W from "./windows.js";

const R = (id, ...args) => t(`gui.kingdomsatwar.recruitment.${id}`, ...args), M = (id, ...args) => t(`gui.kingdomsatwar.mercenaries.${id}`, ...args);
const V = "textures/items/", SHOWN = 4;
const free = player => player.getGameMode() === "Creative";
const portraitOf = ({ me }) => `${me.t}_${me.f + 1}`;
const stars = rank => `${SIGNS.star.repeat(rank)}${SIGNS.star_off.repeat(MAX_RANK - rank)}`;
const role = type => join("§7", t(`soldier.kingdomsatwar.${type}.description`));

/** Ein Blatt der Liste: Der Gewählte ist immer dabei, außer man blättert gerade. */
function leaf(men, state, again) {
  const last = Math.max(0, Math.ceil(men.length / SHOWN) - 1), chosen = men.find(f => f.me === state.me) ?? men[0], page = Math.min(state.at ?? Math.floor(Math.max(0, men.indexOf(chosen)) / SHOWN), last), from = page * SHOWN;
  return { chosen, page, rows: men.slice(from, from + SHOWN), slots: last ? {
    davor: { run: page ? () => again({ at: page - 1 }) : undefined }, danach: { run: page < last ? () => again({ at: page + 1 }) : undefined }, blatt: `${from + 1}–${Math.min(men.length, from + SHOWN)} / ${men.length}` } : {} };
}
/** Ein Name, der in seine Zeile passt (Namensschilder dürfen lang sein). */
const cut = (name, most) => (name.length > most ? `${name.slice(0, most - 1).trimEnd()}…` : name);
/** Eine Karte der Liste: Gesicht mit Stufe, Name, Rangsterne (nur die verdienten), Art. */
const card = (f, i, chosen, run, tip = "") => ({
  [`mann${i}`]: { text: cut(f.me.name, 18 - 2 * f.me.r), icon: face("soldier", f.me.t, f.me.f), look: f === chosen ? 3 : 0 }, [`mann${i}_tipp`]: { text: tip, run }, [`mann${i}_art`]: typeName(f.me.t),
  [`mann${i}_sterne`]: f.me.r > 0 && SIGNS.star.repeat(f.me.r), [`mann${i}_stufe`]: levelOf(f.me) > 1 && String(levelOf(f.me)),
});
/** Was es kostet, Fach für Fach: erst die Münzen, dann die Ausrüstung; was fehlt, ist rot. */
function prices(player, name, cost) {
  const out = {}, rich = canAfford(player, cost.coins), pay = lines(R("pay", coins(cost.coins)), join(rich ? "§7" : "§c", R("purse", coins(purse(player)))));
  const goods = [...split(cost.coins).filter(({ n }) => n).map(({ coin, n }) => ({ icon: `textures/kaw/item/${coin.id}_coin`, n, lack: !rich, tip: pay })),
    ...cost.items.map(([id, n]) => {
      const have = count(player, id), lack = !free(player) && have < n;
      return { icon: iconOf(id), n, lack, tip: lines(join(`${n}× `, goodsName(id)), join(lack ? "§c" : "§7", R("have", have))) };
    })];
  goods.forEach(({ icon, n, lack, tip }, i) => void Object.assign(out, { [`${name}${i}`]: { icon, text: n > 1 ? `${lack ? "§c" : ""}${n}` : " ", look: lack ? 4 : 0 }, [`${name}${i}_tipp`]: tip }));
  return out;
}

/** Rang, Stufe und Werte des Gewählten; `cost`: Es gibt einen nächsten Rang, dahinter steht, was er bringt; `hall`: ein Söldner an der Tafel (noch gesund, und was für eine Waffe er führt). */
function about(f, cost, hall = false) {
  const { me } = f, level = levelOf(me), max = level >= MAX_LEVEL, now = stats(f), type = TYPES[me.t], then = (is, next) => join(is, cost ? `§2 → ${next}` : "");
  return {
    figur: { icon: `${ART}figur/${portraitOf(f)}` }, wer: cut(me.name, 14), art: join("§l", typeName(me.t)), rang: join(me.r ? "" : "§7", rankName(me.r), " ", stars(me.r)),
    stufe: t("soldier.kingdomsatwar.level", level), stufe_balken: { bar: ["gold", max ? 1 : progress(me.x)] },
    stufe_tipp: lines(join("§6", max ? t("gui.kingdomsatwar.soldier.experience.max", me.x) : t("gui.kingdomsatwar.soldier.experience", me.x - total(level), total(level + 1) - total(level))), join("§7", t("gui.kingdomsatwar.soldier.experience.hint"))),
    wert0: then(hall ? String(Math.ceil(fullLife(f))) : `${Math.ceil(life(f))}/${Math.ceil(fullLife(f))}`, Math.ceil(fullLife(f) + type.health * 0.25)), wert1: then(String(Math.round(now.armor)), Math.round(now.armor + 2)),
    wert2: { text: then(hall ? join(R(type.ranged ? "ranged" : "melee"), ` ${Math.round(now.attack)}`) : String(Math.round(now.attack)), Math.round(now.attack + 1)), icon: W.typeIcon[me.t] },
  };
}
const note = result => ({ text: R(`result.${result}`), look: ["healed", "trained", "promoted", "supplied", "marched", "returned", "hired"].includes(result) ? 0 : 4 });

// ------------------------------------------------------------------------------------------------ Feldherrentisch
/** `state`: me – der Gewählte, at – die Seite, way – welche Ausbildung, note – was eben geschah. */
export function showTable(player, at, state = {}) {
  if (!W.atTable(player, at)) return undefined;
  const men = W.camp(player, at), again = (more = {}) => showTable(player, at, { ...state, at: undefined, note: undefined, ...more }), did = (result, more) => again({ note: note(result), ...more });
  const { chosen, rows, slots: pages } = leaf(men, state, again), surgeon = W.surgeonIn(men), info = campInfo(player.dimension, at), surgeons = men.filter(f => f.me.t === "field_surgeon").length;
  const slots = {
    armee: R("army", armySize(player.id), armyLimit(player.id)), meldung: state.note, ...pages, ...bar(player, at, men, surgeon, did),
    ...(info.tents ? { lager0: String(info.tents), lager0_tipp: R("camp.tents", info.tents) } : {}), ...(info.meals >= 0 ? { lager1: String(info.meals), lager1_tipp: R("camp.kitchen", info.meals) } : {}),
    ...(surgeons ? { lager2: String(surgeons), lager2_tipp: R("camp.surgeon", surgeons) } : {}),
  };
  if (!chosen) Object.assign(slots, { niemand: R("no_soldiers", CAMP), wachsen: join("§l", R("villages_title")), wachsen_text: R("villages_hint") });
  else {
    for (const [i, f] of rows.entries()) {
      const { me } = f, part = life(f) / fullLife(f), where = R(me.ca ? "on_campaign" : townOf(me.o) ? "in_garrison" : "no_garrison");
      Object.assign(slots, card(f, i, chosen, f === chosen ? undefined : () => again({ me, way: 0, at: state.at }), join(me.hu ? "§c" : "", me.hu ? R("rations.hungry") : R("rations", me.ra), "§7", where)), {
        [`mann${i}_leben`]: { bar: [part > 0.66 ? "gruen" : part > 0.33 ? "gelb" : "rot", part] }, [`mann${i}_zug`]: me.ca && " ", [`mann${i}_brot`]: me.hu ? "§4!" : `${me.ra <= 1 ? "§6" : ""}${me.ra}` });
    }
    Object.assign(slots, training(player, at, chosen, state, again, did));
  }
  return board(player, "heer", { title: R("title"), again: () => W.openTable(player, at), quick: rows.map((_, i) => `mann${i}_tipp`), slots });
}
/** Rechts: der nächste Rang und die Ausbildung zu einer anderen Art. */
function training(player, at, f, state, again, did) {
  const { me } = f, cost = rankCost(me.t, me.r), next = me.r + 1, ready = W.ready(f), ways = me.lent ? [] : promotions(me.t), way = ways.length ? ((state.way ?? 0) + ways.length) % ways.length : 0, type = ways[way];
  const price = type && PROMOTIONS[me.t][type], can = one => W.affordable(player, one), poor = one => can(one) ? "" : join("§c", t("message.kingdomsatwar.recruit.not_enough"));
  const rankTip = !cost ? R("max_rank") : ready ? lines(R("rank_up.hint", rankName(next)), next >= 3 && join("§6", R(`rank_up.perk.${next}`)), poor(cost))
    : lines(R("rank_up.needs", rankName(next), minLevel(next), Math.max(0, total(minLevel(next)) - me.x)), "", join("§7", t("gui.kingdomsatwar.soldier.experience.hint")));
  const typeTip = type && lines(join("§6", typeName(type)), join("§e", t(`soldier.kingdomsatwar.${type}.role`)), role(type));
  return {
    ...about(f, cost), mehr: { text: t("kaw.war.order.more"), run: () => W.openSoldier(player, f, () => again({ me })) },
    rang_titel: cost && (ready ? R("rank_cost") : join("§4", R("rank_requirement", minLevel(next)))), ...(cost ? prices(player, "rangpreis", cost) : { hoechster: R("max_rank.short") }),
    befoerdern: { text: rankTip, run: cost && ready && can(cost) ? () => did(W.rankUp(player, f), { me }) : undefined },
    ...(type ? { neue_art: ways.length > 1 ? typeName(type) : join("→ ", typeName(type)), neue_art_tipp: typeTip, ...prices(player, "artpreis", price),
      ...(ways.length > 1 ? { davor_art: { run: () => again({ me, way: way - 1 }) }, danach_art: { run: () => again({ me, way: way + 1 }) } } : {}) } : { keine_art: R("promote.none.short") }),
    ausbilden: { text: type ? lines(R("promote.hint", typeName(type)), "", join("§e", t(`soldier.kingdomsatwar.${type}.role`)), role(type), poor(price)) : R("promote.none"),
      run: type && can(price) ? () => did(W.promote(player, f, type), { me, way: 0 }) : undefined },
  };
}
/** Die Leiste unten gilt für alle im Feldlager: heilen, Proviant, Schlachtzug oder Heimkehr. */
function bar(player, at, men, surgeon, did) {
  const wounded = men.filter(f => W.costOf(f) > 0), price = wounded.reduce((sum, f) => sum + W.costOf(f, surgeon), 0), rations = missing(men.map(f => f.me)), home = men.filter(f => !f.me.ca).length, away = men.length - home;
  const rich = free(player) || canAfford(player, price), town = !!townOf(player.id), out = home > 0 || !away;
  const sign = (name, text, icon, tip, run) => ({ [name]: { text, icon, look: run ? 0 : 4 }, [`${name}_tipp`]: { text: tip, run } });
  return {
    ...sign("heilen", wounded.length ? join(R("heal.short"), " ", coins(price)) : R("heal.none.short"), `${V}apple_golden`, wounded.length ? lines(R("heal.cost", wounded.length, coins(price)), surgeon && join("§a", R("heal.surgeon")),
      rich ? join("§7", R("heal.hint", CAMP, LIFE_PER_COIN)) : join("§c", t("message.kingdomsatwar.recruit.not_enough"))) : R("heal.none.hint", CAMP), wounded.length && rich ? () => did(W.healAll(player, at)) : undefined),
    ...sign("proviant", rations ? R("provisions.short", rations) : R("provisions.full.short"), `${V}bread`, lines(rations ? R("provisions.cost", rations) : R("provisions.full"), join("§7", R("provisions.hint", MAX_RATIONS))),
      rations ? () => did(supply(player, W.camp(player, at), at)) : undefined),
    ...sign("zug", out ? R("march.short", home) : R("return.count", away), out ? `${V}iron_sword` : `${V}bed_red`, out ? R("march.hint") : R(town ? "return.hint" : "return.no_town"),
      out ? (home ? () => did(march(W.camp(player, at))) : undefined) : town ? () => did(returnHome(player, W.camp(player, at))) : undefined),
  };
}

// ------------------------------------------------------------------------------------------------ Söldnertafel
export function showMercenaries(player, at, state = {}) {
  const men = mercenariesAt(player.dimension, at), village = state.village ?? men.find(f => f.me.guardName)?.me.guardName, again = (more = {}) => showMercenaries(player, at, { ...state, village, at: undefined, note: undefined, ...more });
  const { chosen, rows, slots: pages } = leaf(men, state, again), slots = { armee: R("army", armySize(player.id), armyLimit(player.id)), boerse: coins(purse(player)), meldung: state.note, ...pages };
  const priceOf = ({ me }) => hirePrice(me.t, me.r, levelOf(me));
  rows.forEach((f, i) => void Object.assign(slots, card(f, i, chosen, f === chosen ? undefined : () => again({ me: f.me })), { [`mann${i}_sold`]: coins(priceOf(f)) }));
  if (rows.length < SHOWN) slots[`hinweis${rows.length}`] = M(men.length ? "hint" : "none");
  if (!chosen) Object.assign(slots, { schild: " ", tafel_titel: join("§l", M("title")), tafel_text: M("hint"), anheuern: {} });
  else {
    const cost = priceOf(chosen), space = room(player.id), rich = free(player) || canAfford(player, cost);
    Object.assign(slots, about(chosen, undefined, true), prices(player, "sold", { coins: cost, items: [] }), {
      sold_titel: M("wage"), text: t(`soldier.kingdomsatwar.${chosen.me.t}.description`),
      anheuern: { text: !space ? t("message.kingdomsatwar.recruit.army_full") : !rich ? t("message.kingdomsatwar.recruit.not_enough") : lines(M("hire.hint", nameOf(chosen.me), coins(cost)), join("§7", M("hint"))),
        run: space && rich ? () => again({ note: note(W.hire(player, chosen)), me: undefined }) : undefined },
    });
  }
  return board(player, "soeldner", { title: village ? M("title.village", village) : M("title"), again: () => W.openBoard(player, at), quick: rows.map((_, i) => `mann${i}_tipp`), slots });
}
/** Ein Klick auf den Söldner selbst: dasselbe Fenster mit ihm als Gewähltem. */
export const showMercenary = (player, f) => showMercenaries(player, { x: f.me.hall[0], y: f.me.hall[1], z: f.me.hall[2] }, { me: f.me });
