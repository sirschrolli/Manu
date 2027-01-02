// Das Stadtfenster, wie es in Java aussieht (client/town/TownScreen.java): ein Fenster, oben das blaue Tuch mit Name und Stufe, darunter acht Reiter. Gemalt ist es in tools/kaw/boards.py, hier
// steht, was in jedem Reiter steht und was ein Klick tut. Wer mit den Fingern spielt oder die einfachen Fenster hat, bekommt dasselbe als Listen (windows.js); getan wird es immer dort.
import { ART, board, coins, face, tick } from "../core/board.js";
import { canAfford, total } from "../core/coins.js";
import { nameOf as itemName } from "../core/icons.js";
import { confirm } from "../core/menu.js";
import { join, lines, t } from "../core/text.js";
import { G as SIGNS } from "../data/town_glyphs.js";
import { BUILD_SPOTS } from "../data/boards.js";
import { advice } from "./advice.js";
import { bodyOfPerson, dismiss, idleReason } from "./citizens.js";
import { crown } from "./coronation.js";
import { COOKED_MEAL, GLUM, MEAL, MERRY, START_MOOD, UNREST, comforts, cooks, direction, eaters, food, outlook, paces, spirit, tooled } from "./life.js";
import { bounds, designs, inside, planOf } from "./plans.js";
import { HUNGER, capacity as treasuryRoom, collect, fiefs, income, setDecree, setTax, starving, taxes, trend, uprisingChance } from "./reign.js";
import { discount, points, rank, rankName } from "./reputation.js";
import { buildPrice, buildingName, cancelSite, costs, nameOf, prefer, siteName } from "./sites.js";
import { P, awake, beds, capacity, count, freeBeds, hasWork, having, homeless, homelessCount, radius, rules, save, tier, town as townById, workers, workplaceOf } from "./state.js";
import { hasStorage, stock, sum, yesterday } from "./storage.js";
import { BUILDINGS, BUILDING_IDS, CAMP, CITY, DECREES, JOBS, JOB_IDS, RANKS, TAXES, TIERS, VILLAGE, jobName, materialName, tierName } from "./types.js";
import { demolish, isDamaged, large, outlying, repair, stateOf } from "./upkeep.js";
import { lack, workOf } from "./work.js";
import * as W from "./windows.js";

const G = (id, ...args) => t(`gui.kingdomsatwar.town.${id}`, ...args), R = (id, ...args) => G(`reign.${id}`, ...args);
const ITEMS = "textures/items/", BLOCKS = "textures/blocks/";
const percent = f => `${Math.floor(f * 100)} %`;
/** Was andere Themen hier zeigen (war/links.js trägt sich ein): `levy(town)`, `spies(player, town)`, `realms(player, town)` – fehlt eines, bleibt sein Platz leer. */
export const guests = {};

/** Die Reiter in der Reihenfolge von Java: Wer die Siedlung (mit)verwaltet, sieht alle bis auf die Krone, die bleibt beim Herrn; Gäste sehen Übersicht, Bewohner und Bauten. */
const ORDER = [["siedlung", "overview"], ["heuern", "hire"], ["leute", "residents"], ["bauen", "build"], ["herrschaft", "reign"], ["reiche", "realms"], ["rat", "council"], ["krone", "crown"]];
const open = (mine, lord) => ORDER.filter(([tab]) => (["siedlung", "leute", "bauen"].includes(tab) ? true : tab === "krone" ? lord : mine)).map(([tab]) => tab);

/** Zeigt einen Reiter. `state`: was er sich merkt (die Seite, das Ziel der Spione …), `note`: { good, text } steht unten im Fenster, bis zum nächsten Klick. */
export async function showTown(player, town, tab = "siedlung", state = {}) {
  if (!townById(town.id)) return undefined;
  const mine = rules(town, player.id), lord = town.owner === player.id, shown = open(mine, lord);
  if (!shown.includes(tab)) tab = "siedlung";
  const go = (to, more = {}) => showTown(player, town, to, more), again = (more = {}) => go(tab, { ...state, note: undefined, ...more });
  const { page = tab, slots, quick = [], focus } = await TABS[tab]({ player, town, mine, lord, state, go, again });
  if (!player.isValid) return undefined;
  const { note } = state;
  return board(player, page, {
    title: town.name, again: () => W.openTown(player, town), focus, quick: [...ORDER.map(([one]) => `reiter_${one}`), ...quick],
    slots: {
      rang: tierName(tier(town)), gekroent: town.crowned && { text: " " },
      umbenennen: lord && { text: G("rename"), run: () => W.rename(player, town, () => again()) },
      ...Object.fromEntries(ORDER.filter(([one]) => shown.includes(one)).map(([one, key]) => [`reiter_${one}`, { text: G(`tab.${key}`), run: one === tab ? undefined : () => go(one) }])),
      ...(note ? { meldung: { text: note.text, look: note.good ? 0 : 4 } } : {}), ...slots,
    },
  });
}
/** Ein Knopf, dessen Wort und Hinweis verschieden sind (`sign` in boards.py): `gold`: gewählt, ohne `run`: stumpf. */
const sign = (name, text, { tip = "", run, gold } = {}) => ({ [name]: { text, look: gold ? 3 : run ? 0 : 4 }, [`${name}_tipp`]: { text: tip, run } });
/** Ein Blatt aus einer langen Reihe, dazu die Pfeile. */
function leaf(all, size, at, again) {
  const last = Math.max(0, Math.ceil(all.length / size) - 1), now = Math.min(at ?? 0, last);
  return { rows: all.slice(now * size, (now + 1) * size), from: now * size, slots: last ? {
    davor: { run: now ? () => again({ at: now - 1 }) : undefined }, danach: { run: now < last ? () => again({ at: now + 1 }) : undefined },
    blatt: `${now * size + 1}–${Math.min(all.length, (now + 1) * size)} / ${all.length}` } : {} };
}

// ------------------------------------------------------------------------------------------------ Siedlung
const moodWord = mood => (mood >= MERRY ? "jubilant" : mood >= START_MOOD ? "content" : mood >= GLUM ? "calm" : mood >= UNREST ? "grumbling" : "angry");
const moodColor = mood => (mood >= START_MOOD ? "gruen" : mood >= GLUM ? "gelb" : mood >= UNREST ? "orange" : "rot");
const trendText = n => (n > 0 ? join("§2", R("trend.up", n), "§r") : n < 0 ? join("§4", R("trend.down", -n), "§r") : join("§8", R("trend.steady"), "§r"));
/** Woran die Stimmung liegt: Steuern, Erlass, Hunger und wie es sich hier lebt – jeder Grund mit dem, was er am Tag ausmacht. */
function moodTip(town) {
  const { rule } = town, faster = Math.round((spirit(town) - 1) * 100), row = part => join("§7", part);
  return lines(join("§6", R("mood.hint.value", rule.mood), " · ", trendText(trend(town))), row(R("mood.hint.tax", t(`reign.kingdomsatwar.tax.${rule.tax}`), trendText(TAXES[rule.tax][1]))),
    rule.decree !== "none" && row(R("mood.hint.decree", t(`reign.kingdomsatwar.decree.${rule.decree}`), trendText(DECREES[rule.decree]))), starving(town) && row(R("mood.hint.hunger", trendText(HUNGER))),
    ...comforts(town).map(([reason, n]) => row(R("mood.hint.reason", t(`reign.kingdomsatwar.reason.${reason}`), trendText(n)))),
    faster && join(faster > 0 ? "§a" : "§c", G(faster > 0 ? "mood.faster" : "mood.slower", Math.abs(faster))), join("§8", R("mood.hint.rule")));
}
function tierTip(town, stage) {
  const next = TIERS[stage + 1], fresh = next && BUILDING_IDS.filter(type => BUILDINGS[type].tier === stage + 1), row = part => join("§7• ", part);
  return lines(join("§6", tierName(stage)), join("§7", G("radius", radius(town))), ...(next ? [join("§e", G("tier.next", next.people, tierName(stage + 1))), row(G("tier.next.radius", next.radius)),
    stage + 1 === VILLAGE && row(G("tier.next.builder")), fresh.length > 0 && row(G("tier.next.builds", join(...fresh.flatMap((type, i) => [i ? ", " : "", buildingName(type)])))), join("§8", G("tier.next.how"))] : []));
}
function foodTip(town) {
  const all = sum(town), cooked = cooks(town), [came, gone] = yesterday(town), one = cooked ? COOKED_MEAL : MEAL;
  return lines(join("§7", G("food.hint", Math.floor(all.food / one))), (came || gone) && join(came >= gone ? "§a" : "§e", G("food.yesterday", Math.floor(came / one), Math.floor(gone / one))),
    join(cooked ? "§a" : "§7", G(cooked ? "food.cook" : "food.no_cook")), join("§8", G("food.garrison")));
}
const lackSigns = [SIGNS.wood, SIGNS.stone, SIGNS.metal];
/** „Fehlt: 167 196 1“ mit den Bildern der Baustoffe. */
const lackLine = (need, color) => join(color, G("lack"), " ", ...need.flatMap((n, m) => (n > 0 ? [`§f${lackSigns[m]}§r${color}${n} `] : [])), need.items?.length ? `+${need.items.length}` : "");
const lackTip = (need, waits) => lines(join("§6", G("lack.title")), ...need.flatMap((n, m) => (n > 0 ? [join("§f• ", t("message.kingdomsatwar.town.lack.units", n, materialName(m)))] : [])),
  ...(need.items ?? []).map(([id, n]) => join("§f• ", `${n} × `, itemName(id))), waits && join("§c", G("lack.waiting")), join("§7", G("lack.hint")));

async function overview({ player, town, mine, go, again }) {
  const stage = tier(town), people = town.people.length, up = awake(town), { rule } = town, next = TIERS[stage + 1], mood = rule.mood;
  await Promise.all(town.sites.map(site => workOf(town, site).weighing));
  const r = rank(player), above = RANKS[r + 1], mark = points(player), free = town.crowned && town.owner === player.id, without = homelessCount(town);
  const { state: way, chance } = outlook(town), days = up ? food(town) : 0, stores = up && hasStorage(town), have = stores ? stock(town) : [];
  const slots = {
    stufe: join("§l", tierName(stage)), stufe_balken: { bar: next ? ["gruen", (people - TIERS[stage].people) / Math.max(1, next.people - TIERS[stage].people)] : ["gold", 1] },
    stufe_text: next ? G("next_tier", people, next.people, tierName(stage + 1)) : G("max_tier", people), stufe_tipp: tierTip(town, stage),
    betten: join(without ? "§6" : "", stage === CAMP ? G("beds.places", people, capacity(town)) : without ? G("beds.without", without, people) : G("beds", people, beds(town).length)), betten_tipp: lines(...W.bedTip(town)),
    zuzug: join(way === "open" ? "§2" : way === "closed" ? "§8" : "", way === "open" ? G("settlers.open", chance) : G(`settlers.${way}`)),
    zuzug_tipp: { text: lines(join("§6", G("settlers.title")), join("§7", G("settlers.hint")), mine && join("§a", G(town.life.settlers ? "settlers.stop" : "settlers.allow"))), run: mine && (() => {
      if (!W.still(player, town)) return undefined;
      town.life.settlers = !town.life.settlers;
      save();
      return again({ note: { good: true, text: G(town.life.settlers ? "notice.settlers_on" : "notice.settlers_off") } });
    }) },
    ...(mine ? { stimmung: { icon: `${ART}stimmung_${moodWord(mood)}`, text: rule.rebels.length ? join("§4", R("rising", rule.rebels.length, rule.risen)) : join(mood < UNREST ? "§4" : mood < GLUM ? "§6" : "", G("mood", R(`mood.${moodWord(mood)}`))) },
      stimmung_tipp: moodTip(town) } : { stimmung: { icon: "textures/kaw/item/gemstone_crown", text: G("owner", town.ownerName) } }),
    essen: !up ? G("buildings.unknown") : !people && !eaters(town) ? join("§6", G("food.none_needed")) : join(town.people.some(p => p.hungry) || days < 1 ? "§4" : days < 3 ? "§6" : "", days === 1 ? G("food.day", 1) : G("food.days", days)),
    essen_tipp: up && foodTip(town),
    ansehen: join("§l", rankName(r)), ansehen_balken: { bar: above ? ["kupfer", (mark - RANKS[r][1]) / Math.max(1, above[1] - RANKS[r][1])] : ["gold", 1] },
    ansehen_text: above ? G("reputation_next", mark, above[1] - mark, rankName(r + 1)) : G("reputation_max", mark), rabatt: free ? join("§2", G("all_free")) : G("discount", discount(player)),
    fremd: !mine && G("foreign", town.ownerName),
    bau_titel: join("§l", G("projects")), baumeister: G("builders", count(town, "builder")), bau_leer: !town.sites.length && G("no_projects"),
    ...(stores ? { lager: G("storage"), ...Object.fromEntries(have.map((n, m) => [`lager${m}`, String(n)])), lager_tipp: lines(join("§6", G("storage.title")), ...have.map((n, m) => join("§7", G("storage.line", n, materialName(m)))), join("§8", G("storage.hint"))) }
      : up ? { lager_leer: G("storage.none") } : { lager: G("storage"), lager0: "?", lager1: "?", lager2: "?" }),
  };
  let lackLines = 0;
  town.sites.slice(0, 3).forEach((site, i) => {
    const why = W.pause(town, site, i), work = workOf(town, site), need = [undefined, "material", "next", "next.later"].includes(why) && !work.down ? lack(town, site) : [], short = need.some(Boolean) || need.items?.length;
    const waits = why === "material", calm = ["next", "next.later", "off"].includes(why), building = site.kind === "build", n = `bau${i}`;
    lackLines += short ? 1 : 0;
    Object.assign(slots, {
      [n]: { text: siteName(site), icon: BUILDINGS[site.type]?.icon ?? "textures/kaw/item/blueprint" }, [`${n}_zahl`]: percent(work.fraction),
      [`${n}_zeichen`]: !building && { icon: `${ITEMS}${site.kind === "repair" ? "iron_shovel" : "iron_pickaxe"}` },
      [`${n}_balken`]: { bar: [waits ? "rot" : work.down ? "braun" : "gruen", work.fraction] }, [`${n}_ruht`]: why && !waits && join(calm ? "" : "§4", G(`pause.${why}`)),
      [`${n}_fehlt`]: short ? lackLine(need, waits ? "§4" : "§6") : undefined,
      [`${n}_tipp`]: { text: lines(join("§6", siteName(site)), why && join(calm ? "§f" : "§c", G(`pause.${why.replace(".later", "")}.full`)), why && join("§7", G(`pause.${why.replace(".later", "")}.help`)),
        short ? lackTip(need, waits) : !why && join("§7", t("citizen.kingdomsatwar.activity.working"))), run: () => W.openSite(player, town, site) },
      ...(mine ? {
        [`${n}_vor`]: i > 0 && { text: lines(join("§6", G("prefer")), join("§7", G("prefer.hint"))), run: () => W.still(player, town) && (prefer(town, site), again({ note: { good: true, text: G("notice.preferred", nameOf(site)) } })) },
        [`${n}_art`]: building && { icon: site.fast ? `${BLOCKS}brick` : `${ITEMS}brick`, text: lines(join("§6", G(site.fast ? "mode.fast" : "mode.slow")), join("§7", G(site.fast ? "mode.fast.hint" : "mode.slow.hint")), join("§8", G("mode.switch"))), run: () => {
          if (!W.still(player, town)) return undefined;
          site.fast = !site.fast;
          save();
          return again({ note: { good: true, text: G(site.fast ? "notice.fast" : "notice.slow", nameOf(site)) } });
        } },
        [`${n}_ende`]: { text: building ? lines(G("cancel"), join("§7", G("cancel.refund")), join("§7", G("cancel.clears"))) : lines(G(`cancel.${site.kind}`), site.kind === "demolish" && join("§7", G("cancel.demolish.hint"))), run: async () => {
          if (!(await confirm(player, { title: siteName(site), body: building ? lines(G("cancel.refund"), G("cancel.clears")) : G("cancel.demolish.hint"), yes: t("kaw.town.yes"), no: t("kaw.town.no") }))) return again();
          if (!W.still(player, town)) return undefined;
          const result = cancelSite(player, town, site);
          return again(result && { note: { good: true, text: G(`notice.${result}`, nameOf(site)) } });
        } },
      } : {}),
    });
  });
  // Der Rat füllt, was zwischen Baustellen und Lager frei bleibt; der Rest steht unter der Maus – und ist gar kein Platz, weist ein „!“ neben „Baustellen“ darauf hin
  const tips = mine && up ? advice(town) : [], fits = Math.min(tips.length, [2, lackLines ? 1 : 2, lackLines ? 0 : 1, 0][town.sites.length] ?? 0);
  const all = lines(join("§6", G("advice")), ...tips.map(tip => join("§f• ", tip)));
  if (fits) Object.assign(slots, { rat: lines(...tips.slice(0, fits).map(tip => join("§6•§r ", tip))), rat_titel: join("§l", G("advice")), rat_mehr: tips.length > fits ? `+${tips.length - fits}` : undefined, rat_tipp: all });
  else if (tips.length) slots.bau_achtung = { text: all };
  return { slots };
}

// ------------------------------------------------------------------------------------------------ Anheuern
function hiring({ player, town, again }) {
  const purse = total(player), camp = tier(town) === CAMP, places = freeBeds(town), free = camp ? places : Math.max(0, beds(town).length - (town.people.length - homeless(town))), up = awake(town), days = up ? food(town) : 9;
  const slots = {
    geld: join(G("purse"), " ", coins(purse)), plaetze: join(free > 0 ? "" : "§6", G(camp ? "free_places" : "free_beds", free)),
    satt: town.people.length > 0 && days < 2 && join(days < 1 ? "§4" : "§6", days === 1 ? G("food.day", 1) : G("food.days", days)),
    plaetze_tipp: lines(...W.bedTip(town), free <= 0 && join("§e", places ? G("free_beds.only_camp", places) : G("hire.no_bed"))),
  };
  JOB_IDS.forEach((job, i) => {
    const { place, trader } = JOBS[job], cost = W.hirePrice(town, job, player), enough = canAfford(player, cost);
    const why = !hasWork(town, job) ? (place ? G("hire.needs", buildingName(place)) : G("hire.builder_limit")) : places <= 0 ? G("hire.no_bed") : !enough ? G("hire.not_enough") : undefined;
    Object.assign(slots, {
      [`name${i}`]: join("§l", jobName(job)), [`preis${i}`]: cost ? coins(cost, enough ? "" : "§4") : join("§2", G("free")), [`zahl${i}`]: `×${count(town, job)}`,
      [`tipp${i}`]: lines(join("§6", jobName(job)), join("§7", t(`profession.kingdomsatwar.${job}.description`)), job !== "glassblower" && join("§a", t(`profession.kingdomsatwar.${job}.benefit`)),
        place && join("§8", G("hire.workplace", buildingName(place))), trader && join("§3", G("hire.trader")), why && join("§c", why)),
      [`heuern${i}`]: { run: why ? undefined : () => {
        const result = W.hire(player, town, job);
        if (result === "hired") return again({ note: { good: true, text: G("notice.hired", jobName(job)) } });
        return again({ note: { good: false, text: result === "no_workplace" && place ? G("hire.needs", buildingName(place)) : t(`message.kingdomsatwar.town.hire.${result}`) } });
      } },
    });
  });
  return { slots };
}

// ------------------------------------------------------------------------------------------------ Bewohner
/** Was er gerade tut, in einem Wort: Nummer des Texts (gui.kingdomsatwar.town.state.*) und Farbe – wie in Java. */
const STATE_COLOR = { 1: "§2", 2: "§9", 3: "§8", 4: "§4", 5: "§4", 6: "§8", 7: "§6", 8: "§8", 9: "§4" };
function doing(town, me) {
  const body = bodyOfPerson(me);
  if (me.rebel) return me.rebel === 2 ? 6 : 5;
  if (!body) return 3;
  const why = idleReason(town, me, body);
  return body.doing === "schlafen" ? 2 : why === "hungry" ? 4 : why === "alarm" ? 9 : why === "off" ? 8 : why ? 7 : body.doing?.startsWith("arbeit") ? 1 : 0;
}
function personTip(town, me) {
  const body = bodyOfPerson(me), why = body && idleReason(town, me, body), { place } = JOBS[me.job], home = P(town.banner);
  const health = body?.entity.getComponent("minecraft:health"), share = health ? Math.round(health.currentValue / health.effectiveMax * 100) : 100;
  return lines(join("§6", me.name, " §7– ", jobName(me.job)), why && join("§f", t(`citizen.kingdomsatwar.idle.${why}`)), why && !["off", "wounded"].includes(why) && join("§7", t(`citizen.kingdomsatwar.idle.${why}.help`, place ? buildingName(place) : "–")),
    share < 90 && join(share < 60 ? "§c" : "§e", G("residents.health", share)), join("§7", me.bed ? G("residents.bed") : G("residents.no_bed")),
    place && join("§7", workplaceOf(town, me) ? G("residents.work", nameOf(workplaceOf(town, me))) : G("residents.no_work", buildingName(place))),
    join("§8", !body ? G("residents.away") : paces(home, body.entity.location) < 6 ? G("residents.at_banner") : G("residents.where", paces(home, body.entity.location), direction(home, body.entity.location))));
}
function residents({ player, town, mine, state, again }) {
  const { rows, slots } = leaf(town.people, 8, state.at, again), good = tooled(town);
  Object.assign(slots, { werkzeug: tick(good), werkzeug_tipp: join(good ? "§a" : "§7", G(good ? "tools" : "no_tools")), leer: !town.people.length && G("residents.empty") });
  rows.forEach((me, i) => {
    const what = doing(town, me), body = bodyOfPerson(me), health = body?.entity.getComponent("minecraft:health"), hurt = health && health.currentValue < health.effectiveMax * 0.6;
    Object.assign(slots, {
      [`wer${i}`]: { text: join(me.name, hurt ? " §4❤" : ""), icon: face("citizen", me.job, me.look ?? 0) }, [`was${i}`]: { text: jobName(me.job), icon: JOBS[me.job].icon },
      [`tut${i}`]: join(STATE_COLOR[what] ?? "", G(`state.${what}`)), [`bett${i}`]: tick(me.bed), [`werk${i}`]: tick(!JOBS[me.job].place || workplaceOf(town, me)),
      [`tipp${i}`]: { text: personTip(town, me), run: () => W.openPerson(player, town, me) },
      [`weg${i}`]: mine && { text: G("dismiss", me.name), run: async () => {
        if (!(await confirm(player, { title: G("dismiss", me.name), body: t("kaw.town.dismiss.sure", me.name), yes: t("kaw.town.yes"), no: t("kaw.town.no") }))) return again();
        if (!W.still(player, town)) return undefined;
        if (town.people.includes(me)) dismiss(town, me);
        return again({ note: { good: true, text: G("notice.dismissed", me.name) } });
      } },
    });
  });
  return { slots, quick: ["davor", "danach"] };
}

// ------------------------------------------------------------------------------------------------ Bauen
const PAGES = 3;
/** Die drei Seiten im Reiter „Bauen“: Siedlung, Burg und Garten, die fertigen Gebäude – mit einem roten „!“, wenn an einem etwas fehlt. */
const pageKnobs = (town, page, again) => ({
  ...Object.fromEntries(Array.from({ length: PAGES }, (_, i) => [`seite${i}`, i === page ? { look: 3 } : { run: () => again({ page: i, at: 0 }) }])),
  schaden: town.buildings.some(b => isDamaged(stateOf(town, b)) && !busy(town, b)) && { text: " " },
});
const busy = (town, b) => town.sites.some(site => site.at.join() === b.at.join());
function buildTip(town, type, player, usable) {
  const info = BUILDINGS[type], every = designs(type), have = awake(town) && hasStorage(town) ? stock(town) : [0, 0, 0], allowed = info.tier <= tier(town);
  const sizes = every.map(d => planOf({ type, d }).box), size = [Math.max(...sizes.map(([x0, , , x1]) => x1 - x0 + 1)), Math.max(...sizes.map(([, , z0, , , z1]) => z1 - z0 + 1))];
  const all = every.map(d => costs({ type, d })), least = [0, 1, 2].map(m => Math.min(...all.map(one => one[m]))), most = [0, 1, 2].map(m => Math.max(...all.map(one => one[m]))), job = JOB_IDS.find(one => JOBS[one].place === type);
  return lines(join("§6", buildingName(type)), join("§7", t(`building.kingdomsatwar.${type}.description`)),
    ...(every.length > 1 ? [join("§6", G(type === "castle" ? "build.castle_pieces" : "build.designs", every.length)), join("§8", G("build.size_max", ...size))] : [join("§8", G("build.size", ...size))]),
    info.beds > 0 && join("§8", G("build.beds", info.beds)), ["well", "herb_garden", "rose_garden", "hedge_garden"].includes(type) && join("§a", G("build.mood")), type === "tavern" && join("§a", G("build.mood.innkeeper")),
    ...(most.some(Boolean) ? [join("§7", G("build.materials")), ...most.map((n, m) => n > 0 && join(have[m] >= n ? "§a" : have[m] >= least[m] ? "§6" : "§c", G("build.material", least[m] === n ? n : `${least[m]}–${n}`, materialName(m), have[m])))]
      : [join("§a", G("build.no_materials"))]),
    job && join("§8", G("build.jobs", info.jobs, jobName(job))), !allowed ? join("§c", G("build.needs_tier", tierName(info.tier))) : usable && join("§a", G("build.take")));
}
function build(context) {
  const { player, town, mine, state, again } = context, page = state.page ?? 0;
  if (page === 2) return buildings(context);
  const slots = { ...pageKnobs(town, page, again), hinweis: G(mine ? "build.take" : "build.foreign") }, types = BUILDING_IDS.filter(type => (BUILDINGS[type].page ?? 0) === page).slice(0, BUILD_SPOTS - 1);
  types.forEach((type, i) => {
    const every = designs(type), allowed = BUILDINGS[type].tier <= tier(town), usable = mine && allowed, cost = buildPrice(town, { type, d: every[0] }, player), n = having(town, type).length;
    const take = d => (W.take(player, type, d), again({ note: { good: true, text: t("message.kingdomsatwar.town.blueprint_taken", nameOf({ type, d })) } }));
    Object.assign(slots, {
      [`grund${i}`]: { icon: `${ART}bauplatz${allowed ? "" : "_zu"}` }, [`bau${i}`]: { text: join(allowed ? "" : "§8", buildingName(type)), icon: BUILDINGS[type].icon }, [`zahl${i}`]: n ? `×${n}` : undefined,
      [`preis${i}`]: allowed && (cost ? coins(cost, canAfford(player, cost) ? "" : "§4") : join("§2", G("free"))), [`erst${i}`]: !allowed && G("build.locked", tierName(BUILDINGS[type].tier)),
      // (ein Klick nimmt wie in Java einen Plan, bei mehreren Entwürfen irgendeinen; wer sich einen aussuchen will, nimmt die Lupe – Burgteile sucht man immer aus)
      [`nimm${i}`]: { text: buildTip(town, type, player, usable), run: usable ? () => (type === "castle" ? W.openType(player, town, type, page) : take(every[Math.floor(Math.random() * every.length)])) : undefined },
      [`lupe${i}`]: usable && type !== "castle" && { text: t("kaw.town.build.look"), run: () => W.openType(player, town, type, page) },
    });
  });
  if (!page && mine && W.extra.plans) {
    const i = types.length, own = W.extra.count?.(player) ?? 0;
    Object.assign(slots, { [`grund${i}`]: { icon: `${ART}bauplatz_plan` }, [`bau${i}`]: { night: true, text: join("§f", G("plans")), icon: "textures/kaw/item/surveyors_rod" }, [`erst${i}`]: { night: true, text: join("§f", own ? G("plans.count", own) : G("plans.scan")) },
      [`nimm${i}`]: { text: lines(join("§6", G("plans")), join("§7", G("plans.description"))), run: () => W.extra.plans(player, town) } });
  }
  return { slots, quick: ["seite0", "seite1", "seite2"] };
}
/** Die Gebäude: Beschädigtes zuerst, dann nach Art und Entfernung vom Banner. */
function buildings({ player, town, mine, state, again }) {
  const home = P(town.banner), far = b => paces(home, P(b.at)), order = type => BUILDING_IDS.indexOf(type) + (BUILDINGS[type] ? 0 : 99);
  const all = [...town.buildings].sort((a, b) => isDamaged(stateOf(town, b)) - isDamaged(stateOf(town, a)) || order(a.type) - order(b.type) || far(a) - far(b)), { rows, slots } = leaf(all, 7, state.at, more => again({ page: 2, ...more }));
  Object.assign(slots, pageKnobs(town, 2, again), { leer: !all.length && G("buildings.empty") });
  const report = (b, result) => again({ page: 2, note: { good: ["repair", "demolish", "released"].includes(result), text: ["repair", "demolish", "released", "whole", "too_large", "far"].includes(result) ? G(`upkeep.${result}`, nameOf(b)) : G(`upkeep.${result}`) } });
  rows.forEach((b, i) => {
    const info = BUILDINGS[b.type], damage = stateOf(town, b), site = town.sites.find(one => one.at.join() === b.at.join()), broken = isDamaged(damage), name = nameOf(b), away = far(b), at = P(b.at);
    const places = info?.jobs || info?.beds || 0, people = info?.jobs ? workers(town, b) : town.people.filter(p => p.bed && inside(bounds(b), P(p.bed))).length;
    Object.assign(slots, {
      [`was${i}`]: { text: name, icon: info?.icon ?? "textures/kaw/item/blueprint" }, [`wo${i}`]: away < 3 ? "–" : join(`${away} `, G(`direction.short.${direction(home, at).translate.split(".").at(-1)}`)),
      [`wer${i}`]: places > 0 && { text: join(people < places ? "§2" : "", `${people}/${places}`), icon: info.jobs ? `${BLOCKS}crafting_table_top` : `${ITEMS}bed_red` },
      [`wie${i}`]: site ? join("§6", G("buildings.busy")) : damage.unknown ? join("§8", G("buildings.unknown")) : broken ? join("§4", G("buildings.missing", damage.missing)) : join("§2", G("buildings.whole")),
      [`tipp${i}`]: { text: lines(join("§6", name), join("§7", away < 3 ? G("buildings.at_banner") : G("buildings.distance", away, direction(home, at))), places > 0 && join("§7", G(info.jobs ? "buildings.workers" : "buildings.sleepers", people, places)),
        damage.missing > 0 && join(broken ? "§c" : "§7", G("buildings.damage", damage.missing, damage.total))), run: () => W.openBuilding(player, town, b) },
      ...(mine && !site ? {
        [`flicken${i}`]: { text: lines(join("§6", G("buildings.repair")), join("§7", damage.missing > 0 ? G("buildings.repair.cost") : damage.unknown ? G("upkeep.far", name) : G("upkeep.whole", name))),
          run: damage.missing > 0 ? async () => report(b, await repair(player, town, b)) : undefined },
        [`abriss${i}`]: { text: lines(join("§6", G("buildings.demolish")), join("§7", G(large(b) ? "buildings.release" : outlying(town, b) ? "buildings.release.far" : "kind.demolish.hint")), join("§7", G("buildings.demolish.people"))), run: async () => {
          const sure = await confirm(player, { title: G("buildings.demolish"), body: lines(name, "", G(large(b) ? "buildings.release" : outlying(town, b) ? "buildings.release.far" : "kind.demolish.hint"), G("buildings.demolish.people")), yes: t("kaw.town.yes"), no: t("kaw.town.no") });
          return sure ? report(b, demolish(player, town, b)) : again({ page: 2 });
        } },
      } : {}),
    });
  });
  return { page: "gebaeude", slots, quick: ["seite0", "seite1", "seite2", "davor", "danach"] };
}

// ------------------------------------------------------------------------------------------------ Herrschaft
const DECREE_ORDER = ["market", "corvee", "conscription", "harsh_law", "feast"];
function reign({ player, town, state, again }) {
  const { rule } = town, held = rule.treasury, room = treasuryRoom(town), rising = rule.rebels.length > 0, tax = name => t(`reign.kingdomsatwar.tax.${name}`), decree = (id, side) => t(`reign.kingdomsatwar.decree.${id}${side ? `.${side}` : ""}`);
  const does = change => () => {
    if (!W.still(player, town)) return undefined;
    const { ok, text } = change();
    return again({ note: { good: ok, text } });
  };
  const slots = {
    steuern: join("§l", R("taxes")), steuer_tag: join(coins(taxes(town)), " ", R("per_day")),
    steuer_text: TAXES[rule.tax][0] ? R("tax_line", tax(rule.tax), coins(TAXES[rule.tax][0])) : R("tax_free", tax(rule.tax)),
    stimmung_balken: { bar: [moodColor(rule.mood), rule.mood / 100] }, stimmung_tipp: moodTip(town),
    stimmung: rising ? join("§4§l", R("rising", rule.rebels.length, rule.risen)) : uprisingChance(town) ? join("§4", R("unrest", uprisingChance(town))) : join("§l", R(`mood.${moodWord(rule.mood)}`), "§r · ", trendText(trend(town))),
    kasse: join("§l", R("treasury")), kasse_geld: coins(held), kasse_balken: { bar: ["gold", room ? held / room : 0] }, einnehmen: { text: R("collect.hint", coins(room)), run: held > 0 ? does(() => collect(player, town)) : undefined },
    einkommen: rising ? join("§4", R("income.rising")) : join("§2+§r", coins(income(town)), " ", R("per_day_short")),
    einkommen_tipp: !rising && lines(R("income.hint", coins(taxes(town)), coins(fiefs(town))), income(town) !== taxes(town) + fiefs(town) && t("reign.kingdomsatwar.market_fee", coins(income(town) - taxes(town) - fiefs(town)))),
    lehen: rule.fiefs ? R("fiefs", rule.fiefs) : join("§8", R("no_fiefs")), lehen_tipp: rule.fiefs ? R("fiefs.hint", coins(fiefs(town) / rule.fiefs)) : R("no_fiefs.hint"),
    erlass: join("§l", R("decree")), erlass_krone: town.crowned && { text: " " },
  };
  Object.keys(TAXES).forEach((name, i) => Object.assign(slots, sign(`steuer${i}`, TAXES[name][0] ? String(TAXES[name][0]) : "–", { gold: name === rule.tax, run: name === rule.tax ? undefined : does(() => setTax(town, name, player)),
    tip: lines(join("§6", tax(name)), join("§7", TAXES[name][0] ? R("tax.pays", coins(TAXES[name][0])) : R("tax.free")), TAXES[name][1] ? join(TAXES[name][1] > 0 ? "§a" : "§c", R("tax.mood", `${TAXES[name][1] > 0 ? "+" : "−"}${Math.abs(TAXES[name][1])}`))
      : join("§7", R("tax.mood_steady")), !TAXES[name][0] && rising && join("§e", R("tax.appease"))) })));
  DECREE_ORDER.forEach((id, i) => {
    const chosen = rule.decree === id;
    slots[`erlass${i}`] = { look: chosen ? 3 : undefined, run: town.crowned ? does(() => setDecree(town, chosen ? "none" : id, player)) : undefined,
      text: lines(join("§6", decree(id)), join("§a", decree(id, "pro")), join("§c", decree(id, "con")), join("§8", !town.crowned ? R("decree.crown_only") : R(chosen ? "decree.revoke" : "decree.proclaim"))) };
  });
  if (!town.crowned) slots.erlass_text = R("decree.crown_only");
  else if (rule.decree === "none") slots.erlass_text = lines(join("§l", R("decree.none"), "§r"), R("decree.choose"));
  else Object.assign(slots, { erlass_name: join("§l", decree(rule.decree)), erlass_gut: decree(rule.decree, "short_pro"), erlass_schlecht: decree(rule.decree, "short_con") });
  const levy = guests.levy?.(town);
  if (levy) Object.assign(slots, {
    heerbann: { text: lines(join("§6", R("levy.call")), join("§7", rule.fiefs ? R("levy.hint", levy.cooldown) : R("no_fiefs.hint"))), run: rule.fiefs && !levy.wait ? does(() => levy.call(player)) : undefined },
    heerbann_text: rule.fiefs > 0 && (levy.wait ? (levy.wait === 1 ? R("levy.tomorrow") : R("levy.days", levy.wait)) : R("levy.men", levy.size)),
  });
  const spies = guests.spies?.(player, town);
  if (spies) spyCard(slots, spies, state, again, does);
  return { slots, quick: ["ziel_davor", "ziel_danach"] };
}
/** Das Feld der Spione: Ziel, drei Aufträge und was der letzte brachte. Ein Auftrag kostet Geld und birgt Gefahr – er fragt nach. */
function spyCard(slots, { player, cost, known, missions, away, last, send }, state, again, does) {
  Object.assign(slots, { spione: join("§l", R("spies")), spione_preis: coins(cost) });
  const at = Math.max(0, known.findIndex(({ id }) => id === state.spy)), goal = known[at];
  if (!goal) slots.spione_leer = R("spies.none");
  else {
    const turn = by => ({ run: known.length > 1 ? () => again({ spy: known[(at + by + known.length) % known.length].id }) : undefined });
    Object.assign(slots, { ziel: { text: goal.short, icon: goal.icon }, ziel_zahl: `${goal.chance} %`, ziel_davor: turn(-1), ziel_danach: turn(1),
      ziel_tipp: lines(join("§6", goal.name), join("§7", R("mission.chance", goal.chance)), join("§8", R("spies.target"))) });
    missions.forEach((mission, i) => {
      const about = lines(join("§6", R(`mission.${mission}`), " – ", goal.short), join("§7", R(`mission.${mission}.hint`)), join("§e", R("mission.chance", goal.chance)), join("§7", R("mission.cost", coins(cost))), join("§c", R("mission.risk")));
      Object.assign(slots, sign(`mission${i}`, R(`mission.${mission}`), { tip: about, run: away ? undefined : async () => (await confirm(player, { title: R(`mission.${mission}`), body: about, yes: t("kaw.war.spy.send"), no: t("kaw.town.no") })
        ? does(() => send(goal.id, mission))() : again()) }));
    });
  }
  slots.spione_text = away ? R("spies.away", R(`mission.${away.mission}`), away.minutes) : last ? join({ success: "§2", caught: "§4" }[last.outcome] ?? "", R(`spies.report.${last.outcome}`, R(`mission.${last.mission}`), last.name)) : goal ? R("spies.idle") : undefined;
}

// ------------------------------------------------------------------------------------------------ Rat, Reiche, Krone
function council({ player, town, mine, lord, again }) {
  const slots = { wer0: town.ownerName, amt0: join("§6", G("council.lord")), regeln: lord && G("council.rules") }, guestsHere = lord ? W.nearby(player, town) : [];
  town.rulers.slice(0, 7).forEach((one, i) => Object.assign(slots, { [`wer${i + 1}`]: one.name, [`amt${i + 1}`]: G("council.co_ruler"),
    [`weg${i + 1}`]: lord && { text: G("council.depose", one.name), run: () => W.depose(player, town, one, again) } }));
  if (!town.rulers.length) slots.allein = G(lord ? "council.alone" : "council.none");
  if (lord) {
    slots.rechts_titel = G("council.nearby");
    if (!guestsHere.length || town.rulers.length >= W.MAX_RULERS) slots.rechts = G(town.rulers.length >= W.MAX_RULERS ? "council.full_hint" : "council.nobody");
    else guestsHere.slice(0, 7).forEach((guest, i) => Object.assign(slots, { [`gast${i}`]: guest.name, [`ernennen${i}`]: { text: G("council.appoint_hint", guest.name), run: () => W.appoint(player, town, guest, again) } }));
  } else if (mine) Object.assign(slots, { rechts_titel: G("council.you"), rechts: G("council.your_rights", town.ownerName), abtreten: { text: G("council.resign_hint"), run: () => W.resign(player, town) } });
  return { slots };
}
function realms({ player, town, lord, state, again }) {
  const { rows = [], self } = guests.realms?.(player, town, again) ?? {}, slots = { selbst: self, regeln: lord ? G("realms.rules") : G("realms.co_ruler", town.ownerName) };
  if (!rows.length) return { slots: { ...slots, leer: G("realms.none") } };
  const { rows: now, slots: ways } = leaf(rows, 5, state.at, again);
  now.forEach(({ name, lord: who, status, look, acts }, i) => {
    Object.assign(slots, { [`feld${i}`]: { icon: `${ART}reich_${look}` }, [`reich${i}`]: lines(join("§l", name, "§r"), join("§8", who, " · §r", status)) });
    acts.slice(0, 3).forEach(({ word, tip, run }, k, all) => Object.assign(slots, sign(`tat${i}_${k + 3 - all.length}`, word, { tip, run })));
  });
  return { slots: { ...slots, ...ways }, quick: ["davor", "danach"] };
}
function crowning({ player, town, again }) {
  const steps = crown(player, town), r = rank(player), change = queen => () => {
    if (!W.still(player, town, true)) return undefined;
    town.queen = queen;
    save();
    return again();
  };
  const slots = { titel: join("§l", G("crown.title")), text: G("crown.text"), koenig: town.queen ? { run: change(false) } : { look: 3 }, koenigin: town.queen ? { look: 3 } : { run: change(true) },
    fertig: town.crowned && join("§l", G("crown.done", town.ownerName)), bereit: !town.crowned && steps.every(Boolean) && G("crown.ready"),
    ruf: join(G("reputation"), ": ", rankName(r), ` (${points(player)}${RANKS[r + 1] ? ` / ${RANKS[r + 1][1]}` : ""})`) };
  steps.forEach((ok, i) => Object.assign(slots, { [`zeichen${i}`]: tick(ok || town.crowned), [`schritt${i}`]: join(ok || town.crowned ? "§8" : "", G(`crown.${i}`)) }));
  return { slots };
}

const TABS = { siedlung: overview, heuern: hiring, leute: residents, bauen: build, herrschaft: reign, reiche: realms, rat: council, krone: crowning };
