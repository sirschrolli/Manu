// Das Fenster der Siedlung (Antippen des Banners oder „Chronik“ → Siedlung): Übersicht mit Rat, Bauen, Anheuern, Baustellen, Gebäude, Bewohner,
// Herrschaft, Rat der Mitregenten, Krone. Alles sind Listen zum Antippen – für Handys und wer die einfachen Fenster mag. Mit Maus oder Controller ist es das
// Fenster mit Reitern aus Java (board.js): Dorthin führt jedes `open…` gleich zu Beginn, getan wird alles hier.
import { world } from "@minecraft/server";
import { pictured } from "../core/board.js";
import { everyone } from "../core/everyone.js";
import { canAfford, charge, hand, pay, price, total } from "../core/coins.js";
import { emit } from "../core/bus.js";
import { menuEntry, openHub } from "../core/hub.js";
import { confirm, drawn, form, list, turnsOf } from "../core/menu.js";
import { actionbar, join, lines, t, tell } from "../core/text.js";
import { sound } from "../core/fx.js";
import { advice } from "./advice.js";
import { showTown } from "./board.js";
import { blueprint } from "./blueprint.js";
import { bodyOfPerson, dismiss, idleReason, say, spawnCitizen } from "./citizens.js";
import { crown } from "./coronation.js";
import { window as banner } from "./founding.js";
import { lackText } from "./jobs/builder.js";
import { COOKED_MEAL, MEAL, WELCOMING, alarm, comforts, cooks, direction, eaters, food, meal, outlook, paces, spirit, tooled } from "./life.js";
import { designs, drawingOf, planOf, sketchOf, spot } from "./plans.js";
import { HUNGER, capacity as treasuryRoom, collect, decreed, fiefs, income, moodName, setDecree, setTax, starving, taxes, trend, uprisingChance } from "./reign.js";
import { addReputation, discount, discounted, points, rank, rankName } from "./reputation.js";
import { begun, buildPrice, buildingName, cancelSite, costLine, costs, nameOf, prefer, siteName } from "./sites.js";
import { CAMP_BEDS, P, awake, beds, capacity, count, freeBeds, hasWork, having, homeless, homelessCount, jobs, now, radius, ruled, rules, save, tier, town as townById, workers, workplaceOf } from "./state.js";
import { hasStorage, pantry, stock, sum, yesterday } from "./storage.js";
import { CAMP, DAY, BUILDINGS, BUILDING_IDS, CITY, DECREES, GAIN, JOBS, JOB_IDS, RANKS, TAXES, TIERS, VILLAGE, jobName, materialIcon, materialName, tierName } from "./types.js";
import { demolish, isDamaged, large, outlying, repair, stateOf } from "./upkeep.js";
import { lack, workOf } from "./work.js";
import { DECREE_LINES } from "./reigntexts.js";

const G = (id, ...args) => t(`gui.kingdomsatwar.town.${id}`, ...args);
const UI = "textures/ui/";
const back = run => ({ text: t("kaw.town.back"), icon: `${UI}arrow_left_white`, run });
const percent = f => `${Math.floor(f * 100)} %`;
/** Kurze Rückmeldung über der Leiste. */
const notice = (player, good, text) => actionbar(player, good ? "§a" : "§c", text);
/** Ein Fenster kann lange offen stehen: Wer inzwischen abgesetzt wurde oder wessen Siedlung es nicht mehr gibt, ändert darin nichts mehr. */
export const still = (player, town, lord = false) => !!townById(town.id) && (lord ? town.owner === player.id : rules(town, player.id)) || void tell(player, "§c", t("reign.kingdomsatwar.refused.not_ruler"));

// ------------------------------------------------------------------------------------------------ Übersicht
export async function openTown(player, town, note) {
  if (!town || !townById(town.id)) return undefined;
  if (pictured(player)) return showTown(player, town, "siedlung", { note });
  const mine = rules(town, player.id), stage = tier(town), people = town.people.length;
  if (note) notice(player, note.good, note.text);
  const near = town.up && player.dimension.id === world.getDimension(town.dim).id && Math.hypot(player.location.x - town.banner[0], player.location.z - town.banner[2]) < 16;
  const body = [];
  if (!mine) body.push(G("foreign", town.ownerName));
  body.push(join("§l", tierName(stage), "§r · ", stage === CITY ? G("max_tier", people) : G("next_tier", people, TIERS[stage + 1].people, tierName(stage + 1))));
  body.push(G("radius", radius(town)));
  body.push(join(G("mood", moodName(town.rule.mood)), ` (${town.rule.mood})`));
  if (awake(town)) {
    body.push(food(town) || eaters(town) ? (food(town) === 1 ? G("food.day", 1) : G("food.days", food(town))) : G("food.none_needed"));
    body.push(hasStorage(town) ? join(G("storage"), " ", ...stock(town).flatMap((n, m) => [m ? ", " : "", `${n} `, materialName(m)])) : G("storage.none"));
  }
  body.push(stage === CAMP ? G("beds.places", people, capacity(town)) : homelessCount(town) ? G("beds.without", homelessCount(town), people) : G("beds", people, beds(town).length));
  if (tooled(town)) body.push(G("tools"));
  const tips = mine && awake(town) ? advice(town) : [];
  if (tips.length) body.push("", join("§l", G("advice"), "§r"), ...tips.map(tip => join("• ", tip)));
  body.push("");
  const site = town.sites[0];
  return list(player, {
    title: town.name,
    body: lines(...body),
    entries: [
      mine && { text: G("tab.build"), icon: `${UI}icon_recipe_construction`, run: () => openBuild(player, town, 0) },
      mine && { text: G("tab.hire"), icon: `${UI}FriendsDiversity`, run: () => openHire(player, town) },
      town.sites.length > 0 && { text: join(G("projects"), ` (${town.sites.length})`), info: join(siteName(site), ` · ${percent(workOf(town, site).fraction)}`), icon: "textures/items/iron_shovel", run: () => openSites(player, town) },
      town.buildings.length > 0 && { text: join(G("build.page.buildings"), ` (${town.buildings.length})`), icon: "textures/items/door_wood", run: () => openBuildings(player, town) },
      people > 0 && { text: join(G("tab.residents"), ` (${people})`), icon: `${UI}icon_steve`, run: () => openPeople(player, town) },
      stage < CITY && { text: t("kaw.town.next", tierName(stage + 1)), icon: `${UI}up_arrow`, run: () => openNext(player, town) },
      mine && { text: G("tab.reign"), info: town.rule.treasury ? join(G("reign.treasury"), ": ", price(town.rule.treasury)) : undefined, icon: "textures/kaw/item/gold_coin", run: () => openReign(player, town) },
      { text: G("storage.title"), icon: "textures/blocks/chest_front", run: () => openStorage(player, town) },
      { text: G("tab.council"), icon: `${UI}permissions_op_crown`, run: () => openCouncil(player, town, near) },
      mine && { text: G("tab.crown"), icon: "textures/kaw/item/gemstone_crown", run: () => openCrown(player, town) },
      mine && { text: t("kaw.town.settings"), icon: `${UI}icon_setting`, run: () => openSettings(player, town) },
    ],
  });
}
banner.open = openTown;
/** Was die nächste Stufe bringt (in Java ein Hinweis an der Stufe): mehr Land, neue Bauten, ein zweiter Baumeister. */
function openNext(player, town) {
  const next = tier(town) + 1, types = BUILDING_IDS.filter(type => BUILDINGS[type].tier === next);
  if (next > CITY) return openTown(player, town);
  return list(player, {
    title: t("kaw.town.next", tierName(next)),
    body: lines(G("tier.next", TIERS[next].people, tierName(next)), "", join("• ", G("tier.next.radius", TIERS[next].radius)), ...(next === VILLAGE ? [join("• ", G("tier.next.builder"))] : []),
      ...(types.length ? [join("• ", G("tier.next.builds", join(...types.flatMap((type, i) => [i ? ", " : "", buildingName(type)]))))] : []), "", join("§7", G("tier.next.how"), "§r")),
    entries: [back(() => openTown(player, town))],
  });
}
/** Betten in den Häusern, Plätze am Banner – und wer ohne Bett auskommen muss. */
export const bedTip = town => {
  const without = homeless(town), camp = tier(town) === CAMP;
  return [join("§7", G("beds.hint", beds(town).length, CAMP_BEDS), "§r"), ...(without ? [join(camp ? "§7" : "§6", G(camp ? "beds.camp" : "beds.homeless", without), "§r")] : [])];
};
/** Wer noch keine Siedlung hat, liest hier, wie man eine gründet. */
const openStart = player => list(player, {
  title: t("kaw.town.menu"),
  body: lines(t("kaw.town.start"), ...[1, 2, 3].flatMap(n => ["", join(`§6${n}.§r `, t(`kaw.town.start.${n}`))])),
  entries: [{ text: t("kaw.town.back"), icon: `${UI}arrow_left_white`, run: openHub }],
});
menuEntry({
  order: 20,
  text: t("kaw.town.menu"),
  icon: "textures/kaw/item/gold_coin",
  run: player => {
    const all = ruled(player.id);
    if (!all.length) return openStart(player);
    if (all.length === 1) return openTown(player, all[0]);
    return list(player, { title: t("kaw.town.menu"), entries: all.map(town => ({ text: town.name, info: tierName(tier(town)), icon: "textures/kaw/item/gold_coin", run: () => openTown(player, town) })) });
  },
});

// ------------------------------------------------------------------------------------------------ Bauen
function openBuild(player, town, page) {
  if (pictured(player)) return showTown(player, town, "bauen", { page });
  const have = stock(town);
  const entries = BUILDING_IDS.filter(type => (BUILDINGS[type].page ?? 0) === page).map(type => {
    const b = { type, d: designs(type)[0] }, open = BUILDINGS[type].tier <= tier(town), n = having(town, type).length;
    const enough = costs(b).every((need, m) => have[m] >= need);
    return {
      text: join(open ? "" : "§8", buildingName(type), n ? ` §8×${n}` : ""),
      info: open ? join(charge(buildPrice(town, b, player)), enough ? "" : join(" §8· §4", t("kaw.town.build.short"))) : join("§8", G("build.locked", tierName(BUILDINGS[type].tier))),
      icon: sketchOf(b) ?? BUILDINGS[type].icon,
      run: () => openType(player, town, type, page),
    };
  });
  return list(player, {
    title: G(page ? "build.page.castle" : "tab.build"),
    body: G("build.hint"),
    entries: [
      { text: G(page ? "build.page.settlement" : "build.page.castle"), icon: page ? BUILDINGS.house.icon : BUILDINGS.castle.icon, run: () => openBuild(player, town, page ? 0 : 1) },
      ...entries,
      extra.plans && { text: G("plans"), icon: "textures/kaw/item/surveyors_rod", run: () => extra.plans(player, town) },
      back(() => openTown(player, town)),
    ],
  });
}
/** Weitere Fenster, die andere Dateien einhängen: plans(player, town) – eigene Baupläne (architect.js). */
export const extra = {};

/** Wie ein Entwurf heißt und wie groß er ist. */
const designName = (type, d) => t(`building.kingdomsatwar.${type}.design.${d}`);
const designSize = (type, d) => {
  const [x0, , z0, x1, , z1] = planOf({ type, d }).box;
  return `${x1 - x0 + 1} × ${z1 - z0 + 1}`;
};
/** Gibt ihm den Bauplan eines Entwurfs in die Hand. */
export function take(player, type, d) {
  hand(player, blueprint(type, d));
  sound(player.dimension, "item.book.page_turn", player.location);
  tell(player, "§a", t("message.kingdomsatwar.town.blueprint_taken", nameOf({ type, d })), " §7", t("kaw.town.plan.how"));
}
/** Ein Bau und seine Entwürfe. In den gezeichneten Fenstern liegt einer nach dem anderen auf dem Tisch (`at`), mit Bild und seinen eigenen Kosten; sonst stehen alle in einer Liste. */
export function openType(player, town, type, page, at = 0) {
  const own = drawn(player), info = BUILDINGS[type], every = designs(type), all = own ? [every[at]] : every, have = stock(town), open = info.tier <= tier(town);
  const facts = [costLine(buildPrice(town, { type, d: all[0] }, player))];
  if (info.beds) facts.push(G("build.beds", info.beds));
  if (info.jobs) facts.push(G("build.jobs", info.jobs, jobName(JOB_IDS.find(job => JOBS[job].place === type))));
  if (["well", "herb_garden", "rose_garden", "hedge_garden"].includes(type)) facts.push(G("build.mood"));
  if (type === "tavern") facts.push(G("build.mood.innkeeper"));
  const least = [0, 1, 2].map(m => Math.min(...all.map(d => costs({ type, d })[m]))), most = [0, 1, 2].map(m => Math.max(...all.map(d => costs({ type, d })[m])));
  if (most.some(Boolean)) {
    facts.push(G("build.materials"));
    most.forEach((n, m) => n && facts.push(join("  ", have[m] >= n ? "§2" : have[m] >= least[m] ? "§6" : "§4", G("build.material", least[m] === n ? n : `${least[m]}–${n}`, materialName(m), have[m]), "§r")));
  } else facts.push(G("build.no_materials"));
  if (!open) facts[own ? "unshift" : "push"](join("§4", G("build.needs_tier", tierName(info.tier)), "§r"), ...(own ? [""] : []));
  const random = open && every.length > 1 && type !== "castle" && { text: t("kaw.town.build.random"), icon: `${UI}icon_new_item`, run: () => take(player, type, every[Math.floor(Math.random() * every.length)]) };
  return list(player, {
    title: buildingName(type),
    body: lines(own && join("§l", designName(type, all[0]), "§r"), t(`building.kingdomsatwar.${type}.description`)), facts: lines(...facts),
    page: "plan", picture: drawingOf({ type, d: all[0] }), turns: own && turnsOf(player, at, every.length, to => () => openType(player, town, type, page, to)),
    entries: [
      ...(own ? [open && { text: t("kaw.town.build.take"), info: designSize(type, all[0]), icon: "textures/kaw/item/blueprint", run: () => take(player, type, all[0]) }, random]
        : [random, ...(open ? all.map(d => ({ text: designName(type, d), info: designSize(type, d), icon: sketchOf({ type, d }) ?? info.icon, run: () => take(player, type, d) })) : [])]),
      back(() => openBuild(player, town, page)),
    ],
  });
}

// ------------------------------------------------------------------------------------------------ Anheuern
export const hirePrice = (town, job, player) => (town.crowned && town.owner === player.id ? 0 : discounted(JOBS[job].price, discount(player)));

/** Heuert jemanden an; Ergebnis wie in Java (Texte: message.kingdomsatwar.town.hire.*). */
export function hire(player, town, job) {
  if (!rules(town, player.id)) return "not_owner";
  if (!town.up) return "no_banner";
  if (!hasWork(town, job)) return "no_workplace";
  if (freeBeds(town) <= 0) return "no_bed";
  const cost = hirePrice(town, job, player);
  if (!canAfford(player, cost)) return "not_enough";
  const me = spawnCitizen(town, job);
  if (!me) return "no_space";
  pay(player, cost, "hire");
  addReputation(player, GAIN.hire);
  say({ woman: me.look === 2, entity: bodyOfPerson(me)?.entity ?? player }, "yes");
  tell(player, "§a", t("message.kingdomsatwar.town.hired", me.name, jobName(job)));
  emit("recruited", { player, entity: bodyOfPerson(me)?.entity, id: "kingdomsatwar:citizen" });
  return "hired";
}

function openHire(player, town) {
  if (pictured(player)) return showTown(player, town, "heuern");
  // Am Anfang kommt jeder am Feuer unter; danach zählen richtige Betten, auch wenn zwei noch am Banner lagern könnten
  const camp = tier(town) === CAMP, places = freeBeds(town), free = camp ? places : Math.max(0, beds(town).length - (town.people.length - homeless(town)));
  const body = [join(G("purse"), " ", price(total(player))), G(camp ? "free_places" : "free_beds", free), ...bedTip(town)];
  if (free <= 0) body.push(join("§4", places ? G("free_beds.only_camp", places) : G("hire.no_bed"), "§r"));
  if (awake(town) && eaters(town) && food(town) < 2) body.push(join("§4", food(town) === 1 ? G("food.day", 1) : G("food.days", food(town)), "§r"));
  if (discount(player)) body.push(G("discount", discount(player)));
  return list(player, {
    title: G("tab.hire"),
    body: lines(...body, ""),
    entries: [
      ...JOB_IDS.map(job => {
        const ok = hasWork(town, job), cost = hirePrice(town, job, player), place = JOBS[job].place;
        return {
          text: join(ok ? "" : "§8", jobName(job), ` (${count(town, job)}/${jobs(town, job)})`),
          info: ok ? join(charge(cost), JOBS[job].trader ? join(" §8· ", t("kaw.town.hire.trader")) : "") : join("§8", place ? t("kaw.town.hire.needs", buildingName(place)) : t("kaw.town.hire.builder_limit")),
          icon: JOBS[job].icon,
          run: () => openJob(player, town, job),
        };
      }),
      back(() => openTown(player, town)),
    ],
  });
}
/** Ein Beruf: was er tut und was die Siedlung davon hat (in Java ein Hinweis an seiner Karte), was er kostet – und was noch fehlt, um jemanden anzuheuern. */
function openJob(player, town, job) {
  const { icon, place, trader } = JOBS[job], cost = hirePrice(town, job, player), told = part => t(`profession.kingdomsatwar.${job}.${part}`);
  const short = !hasWork(town, job) ? (place ? G("hire.needs", buildingName(place)) : G("hire.builder_limit")) : freeBeds(town) <= 0 ? G("hire.no_bed") : !canAfford(player, cost) ? G("hire.not_enough") : undefined;
  return list(player, {
    title: jobName(job), picture: icon,
    body: lines(told("description"), job !== "glassblower" && join("§2", told("benefit"), "§r"), "", place && join("§7", G("hire.workplace", buildingName(place)), "§r"), trader && join("§3", G("hire.trader"), "§r"),
      costLine(cost), join(G("purse"), " ", price(total(player))), ...(short ? ["", join("§4", short, "§r")] : [])),
    entries: [
      !short && { text: join("§l", G("hire")), icon, run: () => {
        const result = hire(player, town, job);
        if (result === "hired") return openHire(player, town);
        tell(player, "§c", result === "no_workplace" && place ? G("hire.needs", buildingName(place)) : t(`message.kingdomsatwar.town.hire.${result}`));
        return undefined;
      } },
      back(() => openHire(player, town)),
    ],
  });
}

// ------------------------------------------------------------------------------------------------ Baustellen
/** Warum an dieser Baustelle gerade niemand arbeitet (Texte: gui.kingdomsatwar.town.pause.*); nichts, wenn einer dabei ist. */
export function pause(town, site, i) {
  if (i > 0) return i === 1 ? "next" : "next.later";
  if (!count(town, "builder")) return "no_builder";
  if (alarm(town)) return "alarm";
  if (town.rule.rebels.length) return "uprising";
  if (site.wait !== undefined) return "material";
  const crew = town.people.filter(p => p.job === "builder"), awakeCrew = crew.filter(bodyOfPerson);
  if (!awakeCrew.length) return "away";
  if (awakeCrew.every(p => idleReason(town, p) === "off")) return "off";
  if (awakeCrew.every(p => p.hungry)) return "hungry";
  if (awakeCrew.some(p => idleReason(town, p) === "far")) return "far";
  return undefined;
}
/** Eine Großbaustelle: wie viele Abschnitte stehen, wo es gerade weitergeht, und ihre Karte (Norden oben). */
const DONE = "§2", BUSY = "§6", OPEN = "§7", TILE = "■";
function progress(town, work) {
  const { part, parts, down, place, site } = work, done = down ? Math.max(0, (site.from ?? part) - part) : part, all = down ? (site.from ?? part) + 1 : parts.length;
  const crew = town.people.filter(p => p.job === "builder" && !idleReason(town, p)).length, at = parts.map(({ corner: [x, z] }) => spot(site, [x + 8, 0, z + 8]));
  const xs = [...new Set(at.map(p => p.x))].sort((a, b) => a - b), zs = [...new Set(at.map(p => p.z))].sort((a, b) => a - b), rows = zs.map(() => xs.map(() => OPEN));
  at.forEach((p, k) => (rows[zs.indexOf(p.z)][xs.indexOf(p.x)] = k === part ? BUSY : k < part ? DONE : OPEN));
  // (die Farbe nur, wo sie wechselt: Eine Burg hat mehr als dreihundert Abschnitte)
  const middle = { x: (place.x0 + place.x1) / 2, z: (place.z0 + place.z1) / 2 }, map = rows.map(row => row.map((color, i) => (color === row[i - 1] ? "" : color) + TILE).join("")).join("\n");
  return [G("site.done", done, all), G(crew === 1 ? "site.builder" : "site.builders", crew), t("kaw.town.site.part", paces(P(town.banner), middle), direction(P(town.banner), middle)), "", `${map}§r`,
    join(DONE, TILE, "§r ", G("site.done_key"), "  ", BUSY, TILE, "§r ", G("site.busy"), "  ", OPEN, TILE, "§r ", G("site.open"))];
}
async function openSites(player, town) {
  if (!town.sites.length || pictured(player)) return openTown(player, town);
  await Promise.all(town.sites.map(site => workOf(town, site).weighing));
  return list(player, {
    title: G("projects"),
    body: G("prefer.hint"),
    entries: [
      ...town.sites.map((site, i) => {
        const why = pause(town, site, i), work = workOf(town, site), missing = [undefined, "material", "next", "next.later"].includes(why) && !work.down ? lack(town, site) : [];
        // was fehlt, steht gleich hier: rot, wenn er schon darauf wartet, sonst golden – dann kann man sammeln, ehe er warten muss
        const short = missing.some(Boolean) || missing.items?.length;
        return {
          text: join(siteName(site), ` · ${percent(work.fraction)}`),
          info: short ? join(why === "material" ? "§4" : "§6", G("lack"), " ", lackText(missing)) : why ? G(`pause.${why}`) : t("citizen.kingdomsatwar.activity.working"),
          icon: sketchOf(site) ?? BUILDINGS[site.type]?.icon,
          run: () => openSite(player, town, site),
        };
      }),
      back(() => openTown(player, town)),
    ],
  });
}
export async function openSite(player, town, site) {
  await workOf(town, site).weighing;
  const i = town.sites.indexOf(site), mine = rules(town, player.id), why = pause(town, site, i), work = workOf(town, site), body = [];
  if (i < 0) return openSites(player, town);
  body.push(join("§l", percent(work.fraction), "§r · ", siteName(site)));
  if (why && why !== "next.later") body.push(G(`pause.${why}.full`), G(`pause.${why}.help`));
  if (site.kind === "repair" || site.kind === "demolish") body.push(G(`kind.${site.kind}.hint`));
  if (site.kind === "build") body.push(join("§7", G(site.fast ? "mode.fast" : "mode.slow"), ": ", G(site.fast ? "mode.fast.hint" : "mode.slow.hint"), "§r"));
  if (work.parts) body.push("", ...progress(town, work));
  const facts = [];                                                                // was noch fehlt, muss man sehen, ohne zu rollen
  if (!work.down) {
    const missing = lack(town, site), need = work.demand();
    if (missing.some(Boolean) || missing.items.length) facts.push(join("§4", G("lack.title"), ": ", lackText(missing), "§r"), G("lack.hint"));
    else if (need.some(Boolean)) facts.push(join("§2", t("kaw.town.site.supplied"), "§r"));
  }
  const again = note => {
    if (note) notice(player, true, note);
    return openSites(player, town);
  };
  return list(player, {
    title: siteName(site),
    body: lines(...body), facts: facts.length ? lines(...facts) : undefined,
    page: "plan", picture: drawingOf(site),
    entries: [
      mine && i > 0 && { text: G("prefer"), icon: `${UI}up_arrow`, run: () => still(player, town) && (prefer(town, site), again(G("notice.preferred", nameOf(site)))) },
      mine && site.kind === "build" && { text: G(site.fast ? "mode.fast" : "mode.slow"), info: G("mode.switch"), icon: `${UI}icon_timer`, run: () => {
        if (!still(player, town)) return undefined;
        site.fast = !site.fast;
        save();
        notice(player, true, G(site.fast ? "notice.fast" : "notice.slow", nameOf(site)));
        return openSite(player, town, site);
      } },
      mine && { text: site.kind === "build" ? G("cancel") : G(`cancel.${site.kind}`), info: site.kind === "build" ? t(begun(site) ? "kaw.town.cancel.half" : "kaw.town.cancel.full") : undefined, icon: `${UI}cancel`, run: async () => {
        if (!(await confirm(player, { title: siteName(site), body: site.kind === "build" ? lines(G("cancel.refund"), G("cancel.clears")) : G("cancel.demolish.hint"), yes: t("kaw.town.yes"), no: t("kaw.town.no") }))) return openSite(player, town, site);
        if (!still(player, town)) return undefined;
        const result = cancelSite(player, town, site);
        return again(result && G(`notice.${result}`, nameOf(site)));
      } },
      back(() => openSites(player, town)),
    ],
  });
}

// ------------------------------------------------------------------------------------------------ Gebäude
function openBuildings(player, town) {
  if (pictured(player)) return showTown(player, town, "bauen", { page: 2 });
  return list(player, {
    title: G("build.page.buildings"),
    entries: [
      ...town.buildings.map(b => {
        const state = stateOf(town, b), busy = town.sites.some(s => s.at.join() === b.at.join());
        return {
          text: join(isDamaged(state) ? "§4" : "", nameOf(b)),
          info: busy ? G("buildings.busy") : isDamaged(state) ? G("buildings.missing", state.missing) : usage(town, b),
          icon: sketchOf(b) ?? BUILDINGS[b.type]?.icon,
          run: () => openBuilding(player, town, b),
        };
      }),
      back(() => openTown(player, town)),
    ],
  });
}
function usage(town, b) {
  const jobsHere = BUILDINGS[b.type]?.jobs, bedsHere = BUILDINGS[b.type]?.beds, sleepers = town.people.filter(p => p.bed && planOf(b)?.beds.length && inHouse(b, p.bed)).length;
  if (jobsHere) return G("buildings.workers", workers(town, b), jobsHere);
  if (bedsHere) return G("buildings.sleepers", sleepers, bedsHere);
  return G("buildings.whole");
}
import { bounds, inside } from "./plans.js";
const inHouse = (b, bed) => inside(bounds(b), P(bed));

export function openBuilding(player, town, b) {
  const state = stateOf(town, b), mine = rules(town, player.id), at = P(b.at), body = [];
  if (!b.plan && b.type !== "castle") body.push(t(`building.kingdomsatwar.${b.type}.design.${b.d}`));
  body.push(G("buildings.distance", paces(P(town.banner), at), direction(P(town.banner), at)));
  body.push(join(G("buildings.state"), ": ", state.unknown ? G("buildings.unknown") : state.missing ? G("buildings.damage", state.missing, state.total) : G("buildings.whole")));
  if (BUILDINGS[b.type]?.jobs) body.push(G("buildings.workers", workers(town, b), BUILDINGS[b.type].jobs));
  if (BUILDINGS[b.type]?.beds) body.push(G("buildings.sleepers", town.people.filter(p => p.bed && inHouse(b, p.bed)).length, BUILDINGS[b.type].beds));
  const people = town.people.filter(p => p.work === b.at.join() || p.bed && inHouse(b, p.bed));
  if (people.length) body.push(join(...people.flatMap((p, i) => [i ? ", " : "", p.name])));
  body.push("");
  const report = result => {
    tell(player, ["repair", "demolish", "released"].includes(result) ? "§a" : "§e", ["repair", "demolish", "released", "whole", "too_large", "far"].includes(result) ? G(`upkeep.${result}`, nameOf(b)) : G(`upkeep.${result}`));
  };
  return list(player, {
    title: nameOf(b),
    body: lines(...body),
    page: "plan", picture: drawingOf(b),
    entries: [
      mine && { text: G("buildings.repair"), info: t("kaw.town.repair.cost"), icon: "textures/items/iron_shovel", run: async () => report(await repair(player, town, b)) },
      mine && { text: G("buildings.demolish"), icon: "textures/items/iron_pickaxe", run: async () => {
        const sure = await confirm(player, { title: G("buildings.demolish"), body: lines(G(large(b) ? "buildings.release" : outlying(town, b) ? "buildings.release.far" : "kind.demolish.hint"), G("buildings.demolish.people")), yes: t("kaw.town.yes"), no: t("kaw.town.no") });
        if (sure) report(demolish(player, town, b));
        else return openBuilding(player, town, b);
      } },
      back(() => openBuildings(player, town)),
    ],
  });
}

// ------------------------------------------------------------------------------------------------ Bewohner
function stateText(town, me) {
  const body = bodyOfPerson(me);
  if (me.rebel) return G(me.rebel === 2 ? "state.6" : "state.5");
  if (!body) return G("state.3");
  const why = idleReason(town, me, body);
  if (body.doing === "schlafen") return G("state.2");
  if (why && why !== "off") return t(`citizen.kingdomsatwar.idle.${why}`);
  return G(body.doing?.startsWith("arbeit") ? "state.1" : why === "off" ? "state.8" : "state.0");
}
function openPeople(player, town) {
  if (pictured(player)) return showTown(player, town, "leute");
  return list(player, {
    title: join(G("tab.residents"), ` (${town.people.length})`), body: join("§7", G(tooled(town) ? "tools" : "no_tools")),
    entries: [
      ...town.people.map(me => ({ text: join(me.hungry ? "§4" : "", me.name, ", ", jobName(me.job)), info: stateText(town, me), icon: JOBS[me.job].icon, run: () => openPerson(player, town, me) })),
      back(() => openTown(player, town)),
    ],
  });
}
export function openPerson(player, town, me) {
  const body = bodyOfPerson(me), work = workplaceOf(town, me), mine = rules(town, player.id), info = [stateText(town, me)], why = body && idleReason(town, me, body);
  if (why && why !== "off" && why !== "wounded") info.push(join("§7", t(`citizen.kingdomsatwar.idle.${why}.help`), "§r"));
  if (body) {
    const health = body.entity.getComponent("minecraft:health"), at = body.entity.location;
    if (health && health.currentValue < health.effectiveMax * 0.9) info.push(G("residents.health", Math.round(health.currentValue / health.effectiveMax * 100)));
    info.push(paces(P(town.banner), at) < 6 ? G("residents.at_banner") : G("residents.where", paces(P(town.banner), at), direction(P(town.banner), at)));
  } else info.push(G("residents.away"));
  info.push(me.bed ? G("residents.bed") : G("residents.no_bed"));
  if (JOBS[me.job].place) info.push(work ? G("residents.work", nameOf(work)) : G("residents.no_work", buildingName(JOBS[me.job].place)));
  info.push("");
  return list(player, {
    title: join(me.name, ", ", jobName(me.job)), picture: JOBS[me.job].icon,
    body: lines(...info),
    entries: [
      mine && { text: G("dismiss", me.name), icon: `${UI}trash_default`, run: async () => {
        if (!(await confirm(player, { title: G("dismiss", me.name), body: t("kaw.town.dismiss.sure", me.name), yes: t("kaw.town.yes"), no: t("kaw.town.no") }))) return openPerson(player, town, me);
        if (!still(player, town)) return undefined;
        if (town.people.includes(me)) dismiss(town, me);
        notice(player, true, G("notice.dismissed", me.name));
        return openPeople(player, town);
      } },
      back(() => openPeople(player, town)),
    ],
  });
}

// ------------------------------------------------------------------------------------------------ Lager und Essen
function openStorage(player, town) {
  const body = [];
  if (!awake(town)) body.push(G("buildings.unknown"));
  else if (!hasStorage(town)) body.push(G("storage.none"));
  else {
    const all = sum(town), [came, gone] = yesterday(town), one = meal(town);
    all.stock.forEach((n, m) => body.push(G("storage.line", n, materialName(m))));
    body.push("", G("food.hint", Math.floor(all.food / one)), food(town) === 1 ? G("food.day", 1) : G("food.days", food(town)));
    if (came || gone) body.push(G("food.yesterday", Math.floor(came / one), Math.floor(gone / one)));
    body.push(G(cooks(town) ? "food.cook" : "food.no_cook"), join("§7", G("food.garrison"), "§r"), "", t("kaw.town.storage.slots", all.slots - all.free, all.slots));
  }
  body.push("", G("storage.hint"), "");
  return list(player, { title: G("storage.title"), body: lines(...body), entries: [back(() => openTown(player, town))] });
}

// ------------------------------------------------------------------------------------------------ Herrschaft
function openReign(player, town) {
  if (pictured(player)) return showTown(player, town, "herrschaft");
  const { rule } = town, body = [join(G("mood", moodName(rule.mood)), " · ", G("reign.mood.hint.value", rule.mood))], change = trend(town);
  body.push(change > 0 ? G("reign.trend.up", change) : change < 0 ? G("reign.trend.down", -change) : G("reign.trend.steady"));
  const signed = n => (n > 0 ? `+${n}` : `${n}`);
  if (TAXES[rule.tax][1]) body.push(join("  ", G("reign.mood.hint.tax", t(`reign.kingdomsatwar.tax.${rule.tax}`), signed(TAXES[rule.tax][1]))));
  if (rule.decree !== "none") body.push(join("  ", G("reign.mood.hint.decree", t(`reign.kingdomsatwar.decree.${rule.decree}`), signed(DECREES[rule.decree]))));
  if (starving(town)) body.push(join("  ", G("reign.mood.hint.hunger", signed(HUNGER))));
  for (const [reason, n] of comforts(town)) body.push(join("  ", G("reign.mood.hint.reason", t(`reign.kingdomsatwar.reason.${reason}`), signed(n))));
  const faster = Math.round((spirit(town) - 1) * 100);
  if (faster) body.push(join(faster > 0 ? "§2" : "§4", G(faster > 0 ? "mood.faster" : "mood.slower", Math.abs(faster)), "§r"));
  if (rule.rebels.length) body.push(join("§4", G("reign.rising", rule.rebels.length, rule.risen), "§r"));
  else if (uprisingChance(town)) body.push(join("§4", G("reign.unrest", uprisingChance(town)), "§r"));
  body.push("", join(G("reign.treasury"), ": ", price(rule.treasury), " / ", price(treasuryRoom(town))));
  body.push(rule.rebels.length ? G("reign.income.rising") : G("reign.income.hint", price(taxes(town)), price(fiefs(town))));
  if (income(town) !== taxes(town) + fiefs(town) && !rule.rebels.length) body.push(t("reign.kingdomsatwar.market_fee", price(income(town) - taxes(town) - fiefs(town))));
  body.push(join("§7", G("reign.collect.hint", price(treasuryRoom(town))), "§r"), "");
  return list(player, {
    title: G("tab.reign"),
    body: lines(...body),
    entries: [
      { text: G("reign.collect"), info: price(rule.treasury), icon: "textures/kaw/item/gold_coin", run: () => {
        if (!still(player, town)) return undefined;
        const { ok, text } = collect(player, town);
        notice(player, ok, text);
        return openReign(player, town);
      } },
      { text: G("reign.taxes"), info: rule.tax === "none" ? G("reign.tax.free") : G("reign.tax_line", t(`reign.kingdomsatwar.tax.${rule.tax}`), price(TAXES[rule.tax][0])), icon: "textures/kaw/item/bronze_coin", run: () => openTaxes(player, town) },
      { text: G("reign.decree"), info: rule.decree === "none" ? G("reign.decree.none") : t(`reign.kingdomsatwar.decree.${rule.decree}`), icon: `${UI}book_edit_default`, run: () => openDecrees(player, town) },
      ...reignEntries.map(make => make(player, town)),
      back(() => openTown(player, town)),
    ],
  });
}
/** war/ hängt hier Heerbann und Spione ein: reignEntries.push((player, town) => ({ text, info, icon, run })). */
export const reignEntries = [];

function openTaxes(player, town) {
  const { rule } = town;
  return list(player, {
    title: G("reign.taxes"),
    body: lines(t("kaw.town.tax.body"), "", G("reign.mood.hint.rule"), ...(rule.rebels.length ? ["", join("§6", t("reign.kingdomsatwar.tax.none"), ": ", G("reign.tax.appease"), "§r")] : [])),
    entries: [
      ...Object.entries(TAXES).map(([tax, [head, mood]]) => ({
        text: join(tax === rule.tax ? "§l" : "", t(`reign.kingdomsatwar.tax.${tax}`)),
        info: t("kaw.town.tax", head ? price(head) : t("kaw.town.tax.free"), mood > 0 ? `+${mood}` : mood < 0 ? `−${-mood}` : "±0"),
        icon: tax === rule.tax ? `${UI}confirm` : "textures/kaw/item/bronze_coin",
        run: () => {
          if (!still(player, town)) return undefined;
          const { ok, text } = setTax(town, tax, player);
          notice(player, ok, text);
          return openReign(player, town);
        },
      })),
      back(() => openReign(player, town)),
    ],
  });
}
function openDecrees(player, town) {
  const { rule } = town;
  return list(player, {
    title: G("reign.decree"),
    body: town.crowned ? lines(G("reign.decree.choose"), G("reign.decree.locked")) : G("reign.decree.crown_only"),
    entries: [
      ...Object.keys(DECREES).filter(id => town.crowned || id === "none" && rule.decree !== "none").map(id => ({
        text: join(id === rule.decree ? "§l" : "", t(`reign.kingdomsatwar.decree.${id}`)),
        info: id === "none" ? undefined : join("§2", DECREE_LINES(id, "pro"), "\n§4", DECREE_LINES(id, "con")),
        icon: id === rule.decree ? `${UI}confirm` : `${UI}book_edit_default`,
        run: () => {
          if (!still(player, town)) return undefined;
          const { ok, text } = setDecree(town, id, player);
          notice(player, ok, text);
          return openReign(player, town);
        },
      })),
      back(() => openReign(player, town)),
    ],
  });
}

// ------------------------------------------------------------------------------------------------ Rat
export const MAX_RULERS = 7;
/** Wer gerade am Banner steht und noch nicht im Rat sitzt. */
export function nearby(player, town) {
  const at = P(town.banner);
  return town.up ? everyone().filter(p => p.isValid && p.id !== player.id && !town.rulers.some(r => r.id === p.id) && p.dimension.id === world.getDimension(town.dim).id
    && Math.hypot(p.location.x - at.x, p.location.z - at.z) < 16) : [];
}
/** Ernennen, absetzen, das Amt niederlegen. `again({ note })` zeigt danach wieder das Fenster, aus dem der Klick kam. */
export function appoint(player, town, guest, again) {
  if (!still(player, town, true)) return undefined;
  if (town.rulers.length >= MAX_RULERS) return again({ note: { good: false, text: G("council.full") } });
  if (!guest.isValid || town.rulers.some(r => r.id === guest.id)) return again();
  town.rulers.push({ id: guest.id, name: guest.name });
  save();
  emit("town_founded", { player: guest, town: town.id });
  if (guest.isValid) tell(guest, "§6", t("message.kingdomsatwar.town.co_ruler.appointed", player.name, town.name));
  return again({ note: { good: true, text: G("council.appointed", guest.name) } });
}
export async function depose(player, town, { id, name }, again) {
  if (!(await confirm(player, { title: G("tab.council"), body: G("council.depose", name), yes: t("kaw.town.yes"), no: t("kaw.town.no") }))) return again();
  if (!still(player, town, true)) return undefined;
  town.rulers = town.rulers.filter(x => x.id !== id);
  save();
  const other = everyone().find(p => p.id === id);
  if (other) tell(other, "§7", t("message.kingdomsatwar.town.co_ruler.deposed", town.name));
  return again({ note: { good: true, text: G("council.deposed", name) } });
}
export async function resign(player, town) {
  if (!(await confirm(player, { title: G("council.resign"), body: G("council.resign_confirm"), yes: t("kaw.town.yes"), no: t("kaw.town.no") }))) return undefined;
  town.rulers = town.rulers.filter(x => x.id !== player.id);
  save();
  const other = everyone().find(p => p.id === town.owner);
  if (other) tell(other, "§7", t("message.kingdomsatwar.town.co_ruler.resigned", player.name, town.name));
  return notice(player, true, G("council.resigned"));
}
function openCouncil(player, town, near) {
  if (pictured(player)) return showTown(player, town, "rat");
  const again = ({ note } = {}) => (note && notice(player, note.good, note.text), openCouncil(player, town, near));
  const lord = town.owner === player.id, body = [join("§l", G("council.rulers"), "§r"), join(town.ownerName, " – ", G("council.lord"))];
  for (const r of town.rulers) body.push(join(r.name, " – ", G("council.co_ruler")));
  if (!town.rulers.length) body.push(G(lord ? "council.alone" : "council.none"));
  else if (!lord && rules(town, player.id)) body.push("", G("council.your_rights", town.ownerName));
  if (!rules(town, player.id) && town.rulers.length < MAX_RULERS) body.push("", t("kaw.step.town.friend", town.name, town.ownerName));      // (so kommt ein Freund in den Rat)
  body.push("", G("council.rules"), "");
  const guests = lord ? nearby(player, town) : [];
  if (lord && !guests.length) body.push(join("§7", G(town.rulers.length >= MAX_RULERS ? "council.full_hint" : "council.nobody"), "§r"), "");
  return list(player, {
    title: G("tab.council"), rows: true,                       // (ein langer Name hat nur in einer Reihe Platz, nicht im Knopf unten)
    body: lines(...body),
    entries: [
      ...guests.map(guest => ({ text: join(G("council.appoint"), ": ", guest.name), icon: `${UI}FriendsDiversity`, run: () => appoint(player, town, guest, again) })),
      ...(lord ? town.rulers.map(r => ({ text: G("council.depose", r.name), icon: `${UI}cancel`, run: () => depose(player, town, r, again) })) : []),
      !lord && rules(town, player.id) && { text: G("council.resign"), info: G("council.resign_hint"), icon: `${UI}cancel`, run: () => resign(player, town) },
      back(() => openTown(player, town)),
    ],
  });
}

// ------------------------------------------------------------------------------------------------ Krone und Einstellungen
function openCrown(player, town) {
  if (pictured(player)) return showTown(player, town, "krone");
  const steps = crown(player, town), body = [G("crown.text"), ""];
  if (town.crowned) body.push(join("§6§l", G("crown.done", town.ownerName), "§r"));
  else {
    steps.forEach((ok, i) => body.push(join(ok ? "§2✔ " : "§8✘ ", G(`crown.${i}`), "§r")));
    if (steps.every(Boolean)) body.push("", join("§6", G("crown.ready"), "§r"));
  }
  body.push("", join(G("reputation"), ": ", rankName(rank(player)), ` (${points(player)}${rank(player) < RANKS.length - 1 ? ` / ${RANKS[rank(player) + 1][1]}` : ""})`), "");
  return list(player, {
    title: G("crown.title"),
    body: lines(...body),
    entries: [
      town.owner === player.id && { text: join(G("crown.address"), " ", t(town.queen ? "kaw.town.queen" : "kaw.town.king")), info: G("mode.switch"), icon: "textures/kaw/item/gemstone_crown", run: () => {
        if (!still(player, town, true)) return undefined;
        town.queen = !town.queen;
        save();
        return openCrown(player, town);
      } },
      back(() => openTown(player, town)),
    ],
  });
}
async function openSettings(player, town) {
  const { state, chance } = outlook(town), lord = town.owner === player.id, age = Math.max(0, Math.floor((now() - town.founded) / DAY.length));
  return list(player, {
    title: t("kaw.town.settings"),
    body: lines(state === "open" ? G("settlers.open", chance) : G(`settlers.${state}`), G("settlers.hint"), "", age < 1 ? t("kaw.town.founded.today") : t("kaw.town.founded.at", age), ""),
    entries: [
      { text: G("settlers.title"), info: t(town.life.settlers ? "kaw.town.settlers.on" : "kaw.town.settlers.off"), icon: `${UI}FriendsDiversity`, run: () => {
        if (!still(player, town)) return undefined;
        town.life.settlers = !town.life.settlers;
        save();
        notice(player, true, G(town.life.settlers ? "notice.settlers_on" : "notice.settlers_off"));
        return openSettings(player, town);
      } },
      lord && { text: G("rename"), icon: `${UI}book_edit_default`, run: () => rename(player, town, () => openTown(player, town)) },
      back(() => openTown(player, town)),
    ],
  });
}
/** Fragt nach einem neuen Namen; danach geht es dort weiter, wo der Klick herkam. */
export async function rename(player, town, again) {
  const values = await form(player, { title: G("rename"), fields: [{ type: "text", label: G("name_hint"), value: town.name }], submit: t("kaw.town.ok") });
  const name = String(values?.[0] ?? "").replace(/[§\n]/g, "").trim();
  if (name && name.length <= 32 && still(player, town, true)) {
    town.name = name;
    save();
    notice(player, true, G("notice.renamed", name));
  }
  return again();
}
export { COOKED_MEAL, MEAL, WELCOMING, beds, decreed, pantry, materialIcon };
