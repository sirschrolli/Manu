// Herrschen mit dem Schwert: Lehensdörfer im eigenen Land, der Heerbann (Bauern mit Spieß und Bogen für einen Tag) und Spione, die Kriegspläne stehlen,
// sabotieren und Gerüchte streuen. Steuern, Stimmung und Erlasse gehören der Siedlung (town/reign.js); dort hängen sich diese Knöpfe ein.
import { emit } from "../../core/bus.js";
import { gameTime } from "../../core/clock.js";
import { canAfford, pay, price as money } from "../../core/coins.js";
import { everyone } from "../../core/everyone.js";
import { particle, sound, soundTo } from "../../core/fx.js";
import { list } from "../../core/menu.js";
import { book } from "../../core/store.js";
import { actionbar, join, lines, t, tell } from "../../core/text.js";
import { every } from "../../core/time.js";
import { standNear } from "../../core/walk.js";
import { duty } from "../army/brain.js";
import { towards } from "../compass.js";
import { dismiss, nameOf, raise, report, returnGear, salute } from "../army/men.js";
import { today } from "../army/roster.js";
import { edges } from "../fight.js";
import { allTowns, reignButtons, townBoard } from "../links.js";
import { fighterOf } from "../fighter.js";
import { declareWar, garrisonOf } from "./diplomacy.js";
import { countFiefs, realmsSeen } from "./land.js";
import { fullName, has, realmOf, ruler, seatOf, shortName } from "./realms.js";
import { atWar, entry, isConquered, isLordless, pact, pactIf, peek, sabotaged, save } from "./state.js";
import { announceWar } from "./warriors.js";

const DAY = 24000, PER_FIEF = 2, MOST = 3, COOLDOWN = 3, SPY_COST = 18, SPY_TIME = 12000, EFFECT = 3 * DAY, CHANCE = 0.65, INTEL = 1.15, WEAKNESS = 0.8;
/** Siedlung -> { levy: Tag des letzten Heerbanns, spy: { realm, mission, by, back }, report: { realm, mission, outcome } } */
const store = book("kaw:reign", () => ({}));
const ruleOf = town => (store.data[town.id] ??= {});
const say = (id, ...args) => t(`reign.kingdomsatwar.${id}`, ...args), G = (id, ...args) => t(`gui.kingdomsatwar.town.reign.${id}`, ...args);
const drafted = town => town.crowned && town.rule?.decree === "conscription";

// ------------------------------------------------------------------------------------------------ Heerbann
export const levySize = town => (PER_FIEF + (drafted(town) ? 1 : 0)) * Math.min(MOST, town.rule?.fiefs ?? 0);
export const levyWait = town => {
  const last = ruleOf(town).levy;
  return last === undefined ? 0 : Math.max(0, last + COOLDOWN - (drafted(town) ? 1 : 0) - today());
};
/** Ruft die Bauern der Lehensdörfer: { ok, text } */
export function levy(player, town) {
  const fiefs = town.rule?.fiefs ?? 0, wait = levyWait(town), n = levySize(town);
  if (!fiefs) return { ok: false, text: say("refused.no_fiefs") };
  if (wait) return { ok: false, text: wait === 1 ? say("refused.levy_day") : say("refused.levy_days", wait) };
  const { dimension, location: p } = player;
  for (let i = 0; i < n; i++) {
    const a = Math.random() * Math.PI * 2, r = 2.5 + Math.random() * 3.5, spot = standNear(dimension, { x: p.x + Math.cos(a) * r, y: p.y, z: p.z + Math.sin(a) * r }, { to: 4, up: 3, down: 3 }) ?? p;
    const f = raise(player, i % 3 === 2 ? "archer" : "spearman", dimension, spot, { more: { lv: gameTime() + DAY } });
    particle(dimension, "cloud", { ...spot, y: spot.y + 0.4 }, { count: 6, spread: 0.3, speed: 0.02 });
    if (f) salute(f);
  }
  ruleOf(town).levy = today();
  store.touch();
  sound(dimension, "event.raid.horn", p, { volume: 0.5, pitch: 1.3 });
  emit("feat", { player, id: "kingdoms/levy" });
  return { ok: true, text: say("levy", n, Math.min(MOST, fiefs)) };
}
// Ist der Tag um, gehen sie heim in ihr Dorf
duty((f, now) => {
  if (!f.me.lv || now < (f.recall ?? 0)) return false;
  f.recall = now + 100;
  if (gameTime() < f.me.lv || f.target) return false;
  report(f.me, f.entity.location, ["§7", say("levy_home", nameOf(f.me))], { chat: true, range: 96 });
  returnGear(f);
  dismiss(f.me, true);
  return true;
});

// ------------------------------------------------------------------------------------------------ Spione
export const MISSIONS = ["plans", "sabotage", "rumours"];
/** Zerstrittene und schwach besetzte Höfe sind leichter, wehrhafte schwerer. */
export const spyChance = realm => Math.max(0.3, Math.min(0.9, CHANCE + (has(realm, "quarrelsome") ? 0.15 : 0) + (has(realm, "undermanned") ? 0.1 : 0) - (has(realm, "stalwart") ? 0.1 : 0)));
export const targets = player => realmsSeen(player).map(realmOf).filter(realm => realm && !isConquered(realm.id) && !isLordless(realm.id));
export function sendSpy(player, town, realm, mission) {
  const rule = ruleOf(town);
  if (rule.spy) return { ok: false, text: say("refused.spy_away") };
  if (!targets(player).includes(realm)) return { ok: false, text: say("refused.unknown_realm") };
  if (!canAfford(player, SPY_COST) || !pay(player, SPY_COST, "spy")) return { ok: false, text: say("refused.poor", money(SPY_COST)) };
  rule.spy = { realm: realm.id, mission, by: player.id, back: gameTime() + SPY_TIME };
  store.touch();
  sound(player.dimension, "item.book.page_turn", player.location, { pitch: 0.8 });
  return { ok: true, text: say(`spy.sent.${mission}`, fullName(realm)) };
}
/** Der Spion ist zurück; `outcome` erzwingt einen Ausgang (für Proben): "success", "failed", "caught". */
export function spyReturns(town, outcome) {
  const rule = ruleOf(town), { spy } = rule, realm = spy && realmOf(spy.realm), now = gameTime();
  delete rule.spy;
  store.touch();
  if (!realm) return undefined;
  const result = outcome ?? (Math.random() < spyChance(realm) ? "success" : Math.random() < 0.5 ? "failed" : "caught");
  rule.report = { realm: realm.id, mission: spy.mission, outcome: result };
  const lords = [...new Set([town.owner, ...town.rulers.map(r => r.id), spy.by])], reader = everyone().find(p => p.id === spy.by) ?? everyone().find(p => p.id === town.owner), out = [];
  if (result === "success") {
    if (spy.mission === "sabotage") entry(realm.id).sabotaged = Math.max(entry(realm.id).sabotaged ?? 0, now + EFFECT);
    else for (const id of lords) {
      const p = pact(realm.id, id), what = spy.mission === "plans" ? "intel" : "rumour";
      p[what] = Math.max(p[what] ?? 0, now + EFFECT);
    }
    save();
    out.push(["§6", say(`spy.${spy.mission}`, fullName(realm))]);
    if (spy.mission === "plans") {
      const all = garrisonOf(realm).length, left = Math.max(0, all - (peek(realm.id)?.lost ?? 0)), seat = seatOf(realm), dx = seat.x - town.banner[0], dz = seat.z - town.banner[2];
      out.push(["§7", t("kaw.war.spy.where", Math.round(Math.hypot(dx, dz) / 10) * 10, towards(dx, dz), town.name, Math.round(seat.x), Math.round(seat.z), left, all)]);
    }
    if (reader) emit("feat", { player: reader, id: "kingdoms/spy" });
  } else if (result === "failed") out.push(["§7", say("spy.failed", fullName(realm))]);
  else {
    out.push(["§c", say(atWar(realm.id, spy.by) ? "spy.caught_war" : "spy.caught", fullName(realm), ruler(realm))]);
    const news = declareWar(realm, spy.by);
    if (reader && news && news !== "war") announceWar(reader, realm, news);
  }
  if (reader) {
    for (const line of out) tell(reader, ...line);
    soundTo(reader, result === "caught" ? "event.raid.horn" : "item.book.page_turn", { volume: result === "caught" ? 0.4 : 1, pitch: result === "caught" ? 0.8 : 1.1 });
  }
  return result;
}
// Gestohlene Pläne: Unsere Soldaten treffen seine Krieger härter; Sabotage: Seine Krieger schlagen schwächer zu
edges.push((f, target) => {
  if (f.w) return sabotaged(f.realm.id) ? WEAKNESS : 1;
  const foe = f.side.lord && fighterOf(target);
  return foe?.w && (pactIf(foe.realm.id, f.side.lord)?.intel ?? 0) > gameTime() ? INTEL : 1;
});

every(100, () => {
  const now = gameTime();
  for (const town of allTowns()) {
    if (!town.up) continue;
    const rule = store.data[town.id];
    if (rule?.spy && now >= rule.spy.back) spyReturns(town);
    if (town.rule && (rule?.counted ?? 0) <= now) {
      ruleOf(town).counted = now + 1200;
      town.rule.fiefs = countFiefs(town);
    }
  }
}, "Lehen und Spione");

// ------------------------------------------------------------------------------------------------ Knöpfe im Stadtfenster
const notice = (player, { ok, text }) => actionbar(player, ok ? "§a" : "§c", text);
export function openLevy(player, town) {
  const wait = levyWait(town), fiefs = town.rule?.fiefs ?? 0;
  return list(player, {
    title: G("levy"), body: lines(join("§6", fiefs ? G("fiefs", fiefs) : G("no_fiefs"), "§r"), ...(fiefs ? [] : [G("no_fiefs.hint")]), G("fiefs.hint", money(4)), "", G("levy.hint", COOLDOWN - (drafted(town) ? 1 : 0))),
    entries: [
      fiefs && !wait && { text: G("levy.call"), info: G("levy.men", levySize(town)), icon: "textures/items/goat_horn", run: () => notice(player, levy(player, town)) },
      wait && { text: join("§8", wait === 1 ? G("levy.tomorrow") : G("levy.days", wait)) },
      { text: t("kaw.war.back"), run: () => undefined },
    ],
  });
}
export function openSpies(player, town) {
  const { spy, report: last } = ruleOf(town), known = targets(player), M = id => G(`mission.${id}`);
  const body = [G("spies.idle")];
  if (last && realmOf(last.realm)) body.push("", G(`spies.report.${last.outcome}`, M(last.mission), fullName(realmOf(last.realm))));
  if (spy) body.push("", join("§6", G("spies.away", M(spy.mission), Math.max(1, Math.ceil((spy.back - gameTime()) / 1200))), " ", G("spies.away.hint", fullName(realmOf(spy.realm))), "§r"));
  else if (!known.length) body.push("", G("spies.none"));
  return list(player, {
    title: G("spies"), body: lines(...body),
    entries: [
      ...(spy ? [] : known.map(realm => ({ text: fullName(realm), info: G("mission.chance", Math.round(spyChance(realm) * 100)), icon: realm.icon, run: () => openMission(player, town, realm) }))),
      { text: t("kaw.war.back"), run: () => undefined },
    ],
  });
}
const openMission = (player, town, realm) => list(player, {
  title: fullName(realm), body: lines(G("mission.cost", money(SPY_COST)), G("mission.risk")),
  entries: [
    ...MISSIONS.map(mission => ({ text: G(`mission.${mission}`), icon: { plans: "textures/items/map_filled", sabotage: "textures/items/flint_and_steel", rumours: "textures/items/feather" }[mission], run: () => list(player, {
      title: G(`mission.${mission}`), body: G(`mission.${mission}.hint`),
      entries: [{ text: t("kaw.war.spy.send"), info: money(SPY_COST), icon: "textures/items/leather_boots", run: () => notice(player, sendSpy(player, town, realm, mission)) }, { text: t("kaw.war.back"), run: () => openMission(player, town, realm) }],
    }) })),
    { text: t("kaw.war.back"), run: () => openSpies(player, town) },
  ],
});
reignButtons((player, town) => ({ text: G("levy"), info: levyWait(town) === 1 ? G("levy.tomorrow") : levyWait(town) ? G("levy.days", levyWait(town)) : town.rule?.fiefs ? G("fiefs", town.rule.fiefs) : G("no_fiefs"), icon: "textures/items/goat_horn", run: () => openLevy(player, town) }));
reignButtons((player, town) => ({ text: G("spies"), info: ruleOf(town).spy ? G("spies.away", G(`mission.${ruleOf(town).spy.mission}`), Math.max(1, Math.ceil((ruleOf(town).spy.back - gameTime()) / 1200))) : undefined, icon: "textures/items/spyglass", run: () => openSpies(player, town) }));
// … und dasselbe für das Fenster mit Reitern (town/board.js)
townBoard({
  levy: town => ({ size: levySize(town), wait: levyWait(town), cooldown: COOLDOWN - (drafted(town) ? 1 : 0), call: player => levy(player, town) }),
  spies: (player, town) => {
    const { spy, report: last } = ruleOf(town), there = last && realmOf(last.realm);
    return {
      player, cost: SPY_COST, missions: MISSIONS, known: targets(player).map(realm => ({ id: realm.id, name: fullName(realm), short: shortName(realm), icon: realm.icon, chance: Math.round(spyChance(realm) * 100) })),
      away: spy && { mission: spy.mission, minutes: Math.max(1, Math.ceil((spy.back - gameTime()) / 1200)) }, last: there && { mission: last.mission, outcome: last.outcome, name: shortName(there) },
      send: (id, mission) => sendSpy(player, town, realmOf(id), mission),
    };
  },
});
