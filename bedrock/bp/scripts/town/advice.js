// Der Rat im Stadtfenster: Was jetzt am meisten hilft, das Dringendste zuerst (Texte: advice.kingdomsatwar.*). Regeln wie in der Java-Mod.
import { system } from "@minecraft/server";
import { join, t } from "../core/text.js";
import { bodyOfPerson, idleReason } from "./citizens.js";
import { GLUM, alarm, direction, eaters, employed, food, paces, vacancy } from "./life.js";
import { lackText, waitingFor } from "./jobs/builder.js";
import { P, count, freeBeds, freeWorkplace, having, homelessCount, tier } from "./state.js";
import { REACH, hasStorage, stray } from "./storage.js";
import { damaged, stateOf } from "./upkeep.js";
import { buildingName, nameOf } from "./sites.js";
import { BUILDINGS, BUILDING_IDS, CITY, JOBS, TIERS, jobName, materialName, tierName } from "./types.js";

const MOST = 6;
const text = (id, ...args) => t(`advice.kingdomsatwar.${id}`, ...args);
const allowed = (town, type) => BUILDINGS[type].tier <= tier(town);
const withSites = (town, type) => having(town, type).length + town.sites.filter(s => s.type === type && s.kind === "build").length;
const home = town => (allowed(town, "townhouse") ? "townhouse" : "house");

const strays = new Map();
function strayHint(town, m) {
  let entry = strays.get(town.id);
  if (!entry || system.currentTick - entry.at > 600) strays.set(town.id, (entry = { at: system.currentTick, chest: stray(town, m) }));
  return entry.chest && text("stray", paces(P(town.banner), entry.chest), direction(P(town.banner), entry.chest), materialName(m), REACH);
}

export function advice(town) {
  const out = [], { rule } = town, days = food(town), stores = hasStorage(town);
  if (alarm(town)) out.push(text("alarm"));
  if (rule.rebels.length) out.push(text("uprising"));
  if (!count(town, "builder")) out.push(text("no_builder"));
  if (!stores) out.push(text("no_storage", REACH));
  const hungry = town.people.filter(p => p.hungry).length, idle = town.people.map(p => idleReason(town, p, bodyOfPerson(p)));
  if (stores && town.people.length && (hungry || days < 2 && eaters(town))) {
    if (hungry) out.push(hungry === 1 ? text("hungry_one") : text("hungry", hungry));
    if (freeWorkplace(town, "farmer")) {
      if (freeBeds(town)) out.push(text("food_farmer"));
    } else if (withSites(town, "field") === having(town, "field").length) out.push(text(having(town, "field").length ? "food_field" : "food_no_field", buildingName("field")));
    else if (!hungry) out.push(text("food_low"));
  }
  const site = town.sites[0], need = count(town, "builder") ? waitingFor(town) : undefined;
  if (need) {
    const hint = site.wait < 3 && strayHint(town, site.wait), helper = site.wait === 0 ? "lumberjack" : "miner", what = need.some(Boolean) || need.items?.length ? lackText(need) : materialName(site.wait);
    if (hint) out.push(hint);
    out.push(site.wait < 3 && !employed(town, helper) && allowed(town, JOBS[helper].place) ? text("waiting_helper", nameOf(site), what, jobName(helper)) : text("waiting", nameOf(site), what));
  }
  if (idle.includes("full")) out.push(text("full", buildingName("storehouse")));
  const homeless = homelessCount(town);
  if (homeless && withSites(town, home(town)) === having(town, home(town)).length) out.push(text(homeless === 1 ? "homeless_one" : "homeless", homeless, buildingName(home(town))));
  const jobless = town.people.find(p => JOBS[p.job].place && !p.work);
  if (jobless) {
    const place = JOBS[jobless.job].place;
    out.push(allowed(town, place) ? text("no_workplace", jobless.name, jobName(jobless.job), buildingName(place)) : text("no_workplace_yet", jobless.name, jobName(jobless.job), buildingName(place), tierName(BUILDINGS[place].tier)));
  }
  const broken = town.buildings.find(b => damaged(town, b));
  if (broken) out.push(text("damaged", nameOf(broken), stateOf(town, broken).missing));
  if (idle.includes("no_tree")) out.push(text("no_tree"));
  if (!rule.rebels.length && rule.mood < GLUM && town.people.length) out.push(text("glum"));
  if (out.length < 3 && count(town, "builder")) out.push(next(town, days));
  return out.slice(0, MOST);
}

const FIRST = ["storehouse", "field", "lumber_hut", "well", "smithy", "mine", "tavern", "market"];
function next(town, days) {
  const vacant = vacancy(town, days), bed = freeBeds(town) > 0, stage = tier(town);
  if (vacant && vacant !== "builder" && bed) return text("vacancy", buildingName(JOBS[vacant].place), jobName(vacant));
  const first = FIRST.find(type => allowed(town, type) && !withSites(town, type));
  if (first) return text("next_build", buildingName(first));
  if (stage === CITY) return withSites(town, "throne_hall") ? text("all_well") : text("next_build", buildingName("throne_hall"));
  const more = TIERS[stage + 1].people - town.people.length, goal = tierName(stage + 1);
  if (!bed) return withSites(town, home(town)) > having(town, home(town)).length ? text("next_wait", more, goal) : text("next_homes", more, goal, buildingName(home(town)));
  if (vacant) return text("next_hire", more, goal, jobName(vacant));
  const workshop = town.sites.some(s => BUILDINGS[s.type]?.jobs && s.kind === "build") ? undefined
    : BUILDING_IDS.find(type => BUILDINGS[type].jobs && allowed(town, type) && !having(town, type).length)
      ?? ["field", "lumber_hut", "mine", "market"].filter(type => allowed(town, type)).sort((a, b) => having(town, a).length - having(town, b).length)[0];
  return workshop ? text("next_work", more, goal, buildingName(workshop)) : text("next_wait", more, goal);
}
export { join };
