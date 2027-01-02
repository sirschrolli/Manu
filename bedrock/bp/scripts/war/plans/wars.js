// Geplante Kriege (Java: war/WarPlans, seit 2.0): Wird ein Spieler den Reichen zu mächtig (realm/threat.js), verbünden sie sich. Ihre Herrscher treffen sich zum Rat (council.js: man kann
// ihn belauschen oder stören), schicken Späher vor die Siedlung, schlagen in der Nacht davor ein Heerlager auf (camp.js: man kann es überfallen und die Vorräte verbrennen) und greifen im
// Morgengrauen an – mit mehr als hundertfünfzig Kriegern, in Wellen, aus mehreren Richtungen. Läuft es schlecht, ziehen sie sich zurück, sammeln sich und kommen mit einem neuen Plan
// wieder. Steht am Banner niemand mehr, plündern sie die Siedlung.
import { ItemStack, world } from "@minecraft/server";
import { emit } from "../../core/bus.js";
import { gameTime } from "../../core/clock.js";
import { everyone } from "../../core/everyone.js";
import { sound, soundTo } from "../../core/fx.js";
import { join, t, tell, title } from "../../core/text.js";
import { every, job } from "../../core/time.js";
import { ground } from "../../story/ambush.js";
import { spoken, written } from "../../events/words.js";
import { everyFighter, fighterOf, mend, share } from "../fighter.js";
import { dragonsDefend, ownTownOf, townPlunder, townRadius, townStore } from "../links.js";
import { field, lead, nameOf, returned } from "../reich/dynasty.js";
import { rules } from "../siege/impacts.js";
import { towards } from "../compass.js";
import { declareWar } from "../realm/diplomacy.js";
import { lessonOf } from "../realm/lessons.js";
import { troop } from "../realm/muster.js";
import { barColor, realmOf, realmsAround, ruler, seatOf } from "../realm/realms.js";
import { atWar, isConquered, isLordless, losses, makeEnemy, pactIf } from "../realm/state.js";
import { BOUNTY, COUNCIL, KING, threatOf } from "../realm/threat.js";
import { chores, falls, keep, muster, swaps, vanish } from "../realm/warriors.js";
import { burnt, pitch as erect, resume, strike } from "./camp.js";
import { adjourn, convene, whereabouts } from "./council.js";
import { hunt, wanted } from "./bounty.js";
import { BAR_RANGE, DAY, HEARD, LETTER, OVER, PRESENT, W, apart, audience, block, book$, clock, details, hostileTo, leader, loaded, middle, mod, names, near, overworld, present, ring, ringSpot, save, say, townOfWar, until, wars } from "./common.js";

/** So viele Krieger stehen höchstens zugleich im Feld (weniger, wenn das Spiel nicht mitkommt). / So viele Leute hat eine Kolonne – jede kommt aus einer Richtung und hat ihren Hauptmann. */
const FIELD = 48, FIELD_SLOW = 30;
export const COLUMN = 12;
/** So stark ist das kleinste Heer und das größte. */
export const LEAST = 150, MOST = 240;
/** So lange (Ticks) sammeln sie sich nach einem Rückzug. / So lange muss das Banner unverteidigt sein, bis sie plündern. / So lange wartet das Heer auf einen Spieler, der nicht da ist. /
 *  So lange haben die Reiche nach einem Krieg genug. */
const REGROUP = 2600, PLUNDER = 500, PATIENCE = DAY * 6, PEACE_WON = DAY * 14, PEACE_LOST = DAY * 10, AT_BANNER = 10;
const KINDS = ["barony", "county", "march", "principality", "duchy", "kingdom"];

/** Der geplante Krieg gegen diese Siedlung (oder keiner). */
export const against = town => wars().find(war => war.town === town);
const byId = id => wars().find(war => war.id === id);

// ------------------------------------------------------------------------------------------------ Was die anderen wissen müssen
const { quarry } = field;
Object.assign(field, {
  /** Gegen wen dieser Heerhaufen zieht. */
  quarry: id => byId(id)?.player ?? quarry(id),
  /** Während sie einen großen Krieg vorbereiten, schicken sie keine kleinen Heerhaufen mehr. */
  planned: town => !!against(town) && against(town).stage !== "council",
  marching: realm => wars().some(war => war.kingOut && war.allies[0] === realm.id),
  /** Sperrt dieses Reich dem Spieler den Handel (es hat sich mit anderen gegen ihn verbündet)? */
  blockaded: (realm, player) => wars().some(war => war.player === player && war.stage !== "council" && war.allies.includes(realm)) || (book$().bounty[player] ?? 0) > gameTime() && atWar(realm, player),
});

// ------------------------------------------------------------------------------------------------ Es braut sich zusammen
/** Aus welchen Richtungen: die erste von der Burg des Anführers her, die anderen über die Flanken. */
function plan(war) {
  const seat = seatOf(leader(war)), [bx, , bz] = war.banner, some = n => Math.floor(Math.random() * n);
  const base = Math.round(Math.atan2(seat.z - bz, seat.x - bx) * 180 / Math.PI) + war.attempt * (60 + some(60));
  const count = Math.max(2, Math.min(4, war.allies.length + (war.attempt > 0 ? 1 : 0))), step = count === 2 ? 100 + some(60) : 360 / count;
  war.sides = Array.from({ length: count }, (_, i) => Math.round(mod(base + i * step, 360)));
}
/** Die Herrscher verabreden sich: Das mächtigste verfeindete Reich lädt ein, die anderen kommen dazu – und wer von den Nachbarn nichts mit ihm abgemacht hat, lässt sich überreden. */
export function call(player, town, threat) {
  const hostile = hostileTo(player.id).sort((a, b) => b.great - a.great || KINDS.indexOf(b.kind) - KINDS.indexOf(a.kind));
  if (!hostile.length) return undefined;
  const count = threat >= 140 ? 4 : threat >= 100 ? 3 : 2, allies = hostile.slice(0, count).map(realm => realm.id), [x, , z] = town.banner;
  for (const realm of realmsAround(x, z)) {
    const pact = realm && pactIf(realm.id, player.id);
    if (realm && allies.length < count && !allies.includes(realm.id) && !pact?.treaty && !pact?.tributary && !isConquered(realm.id) && !isLordless(realm.id)) allies.push(realm.id);
  }
  const war = create(player.id, town, allies);
  war.due = war.since + until(14000) + DAY;
  war.king = threat >= KING;
  war.total = Math.max(LEAST, Math.min(MOST, LEAST + (allies.length - 2) * 16 + Math.floor((threat - COUNCIL) / 2)));
  wars().push(war);
  save();
  tell(player, "§6", W("council.rumour", names(allies), whereabouts(war, player)));
  tell(player, "§e", W("council.hint"));
  soundTo(player, "event.raid.horn", { volume: 0.5, pitch: 0.7 });
  return war;
}
function create(player, town, allies) {
  const war = { id: `war${book$().next++}`, player, town: town.id, name: town.name, banner: [...town.banner], allies: [...allies], stage: "council", since: gameTime(), due: gameTime(), total: 0, left: 0, fallen: 0,
    before: 0, attempt: 0, wave: 0, waveAt: 0, sides: [], scouted: 0, known: 0, quiet: 0, men: [], supplies: [], heard: 0 };
  plan(war);
  return war;
}
every(1200, () => {
  if (rules().raids === false) return;
  const now = gameTime(), { quiet, bounty } = book$();
  for (const player of everyone()) {
    const town = ownTownOf(player.id);
    if (player.getGameMode() === "Spectator" || !town?.up || town.dim !== OVER || against(town.id)) continue;
    const hostile = hostileTo(player.id);
    if (!hostile.length) continue;
    const threat = threatOf(player, town);
    if (threat >= BOUNTY && (bounty[player.id] ?? 0) < now) wanted(player, hostile, threat);
    if (threat < COUNCIL) continue;
    if (quiet[player.id] === undefined) {
      quiet[player.id] = now + DAY;                                       // sie merken es, aber sie brauchen eine Weile
      save();
    } else if (now >= quiet[player.id]) return void call(player, town, threat);
  }
}, "Bedrohung");

// ------------------------------------------------------------------------------------------------ Die Krieger dieses Kriegs
/** Wer in keinem Verzeichnis (mehr) steht, zieht ab: Sein Krieg ist vorbei, oder für ihn kam längst ein anderer. */
chores.push(f => {
  if (!/^war\d/.test(f.w.raid ?? "") || byId(f.w.raid)?.men.includes(f.id)) return false;
  vanish(f);
  return true;
});
/** Die geladenen, lebenden Krieger (wer spurlos verschwand, rückt später nach). */
function men(war) {
  const out = [], watched = war.stage === "assault" && loaded(war.banner);
  for (const id of [...war.men]) {
    const entity = world.getEntity(id), f = entity?.isValid ? fighterOf(entity) : undefined;
    if (f?.w) out.push(f);
    else if (watched && !entity) {
      war.men.splice(war.men.indexOf(id), 1);
      war.left++;
    }
  }
  return out;
}
/** Ein Krieger dieses Kriegs an dieser Stelle, auf dem Weg zum Banner. */
export function recruit(war, role, realm, at, goal = war.banner, more = {}) {
  const [bx, , bz] = war.banner, yaw = Math.atan2(bz - at.z, bx - at.x) * 180 / Math.PI - 90;
  const f = muster(overworld(), role, realm, { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { raid: war.id, goal: [...goal], ...more }, yaw);
  if (f) war.men.push(f.id);
  return f;
}
const goTo = (f, at) => {
  f.w.goal = Array.isArray(at) ? [...at] : block(at);
  keep(f);
};
/** Der Krieg ist vorbei: Er zieht dorthin ab und verschwindet (realm/towers.js, `hunt`). Wer ihn unterwegs angreift, bekommt es noch mit ihm zu tun. */
function goHome(f, home) {
  const at = block(home);
  delete f.w.spy;
  Object.assign(f.w, { raid: "patrol", goal: at, hunt: { home: at, until: gameTime() } });
  f.target = undefined;
  f.man?.fighter()?.order$1(null);
  keep(f);
}
/** Er ist gefallen (oder hat sich ergeben). */
falls.push((f, by) => {
  const war = f.w.raid && byId(f.w.raid), i = war ? war.men.indexOf(f.id) : -1;
  if (i < 0) return;
  war.men.splice(i, 1);
  if (war.stage !== "scouts") war.fallen++;
  else if (by) letter(war, f.entity.location, by);
  save();
});
/** Ein Reiter kämpft zu Fuß weiter. */
swaps.push((f, g) => {
  const war = f.w.raid && byId(f.w.raid), i = war ? war.men.indexOf(f.id) : -1;
  if (i >= 0) war.men[i] = g.id, save();
});
/** Noch zwei Mann mehr: Lenker und Schütze eines Streitwagens. */
const { enlist } = field;
field.enlist = (id, f) => {
  const war = byId(id);
  if (!war) return enlist(id, f);
  if (war.men.includes(f.id)) return undefined;
  war.men.push(f.id);
  war.total++;
  return save();
};

// ------------------------------------------------------------------------------------------------ Späher
function scouts(war, town) {
  const now = gameTime(), hour = clock(), player = present(war, PRESENT), radius = townRadius(town), center = middle(war.banner);
  if (!war.scoutsOut && player && hour > 800 && hour < 10500 && now - war.since > 600) {
    for (let i = 0; i < 3; i++) {
      const at = ring(war.banner, Math.random() * 360, Math.min(58, radius + 26)) ?? ring(war.banner, Math.random() * 360, 40);
      if (at && recruit(war, "scout", realmOf(war.allies[i % war.allies.length]), at, block(at), { spy: 1 })) war.scoutsOut = true;
    }
    if (war.scoutsOut) save();
  }
  const list = war.scoutsOut && war.men.length ? men(war) : [], enough = war.scouted >= 100 || hour > 11200;
  for (const f of list) {
    const p = f.entity.location;
    if (enough) {
      war.men.splice(war.men.indexOf(f.id), 1);
      goHome(f, ringSpot(war.banner, war.sides[0] ?? 0, radius + 90));
      continue;
    }
    if (apart(p, center) < radius + 34 && !f.target) war.scouted = Math.min(100, war.scouted + 1);
    // er hält sich von allen fern und schaut sich die Siedlung von allen Seiten an
    const close = everyone().filter(o => o.dimension.id === OVER && !["Spectator", "Creative"].includes(o.getGameMode()) && apart(o.location, p) < 17).sort((a, b) => apart(a.location, p) - apart(b.location, p))[0];
    if (close) {
      const q = close.location, d = Math.hypot(p.x - q.x, p.z - q.z) || 1, to = ground(overworld(), p.x + (p.x - q.x) / d * 22, p.z + (p.z - q.z) / d * 22);
      if (to) goTo(f, to);
    } else if (Math.random() < 1 / 14) {
      const angle = Math.atan2(p.z - center.z, p.x - center.x) * 180 / Math.PI + 25 + Math.random() * 30, to = ring(war.banner, angle, Math.min(58, radius + 8 + Math.random() * 16));
      if (to) goTo(f, to);
    }
  }
  if (list.length) {
    if (now % 600 < 20 && player && !enough) {
      const p = list[0].entity.location;
      say(war, "§e", W("scouts", war.name, towards(p.x - center.x, p.z - center.z)));
    }
    save();
  }
  if (now >= war.due && player) pitch(war, town);
  else if (now > war.due + PATIENCE) cancel(war);
}
/** Ein Späher ist gefallen: Er trug einen Brief bei sich. */
function letter(war, at, player) {
  war.total = Math.max(60, war.total - Math.round(war.total * 0.06));
  if (war.known & LETTER) return;
  war.known |= LETTER;
  const stack = new ItemStack("minecraft:writable_book"), pages = stack.getComponent("minecraft:book");
  pages.setContents([W("letter.page1", ruler(leader(war)), player.name), W("letter.page2", names(war.allies), details(war))].map(page => written(page, player).slice(0, 256)));
  pages.signBook("Kriegsbrief", "Späher");
  stack.nameTag = `§r§f${spoken("war.kingdomsatwar.letter", player)}`;
  overworld().spawnItem(stack, { x: at.x, y: at.y + 0.6, z: at.z });
  tell(player, "§6", W("letter.found"));
  emit("feat", { player, id: "kingdoms/war_letter" });
}

// ------------------------------------------------------------------------------------------------ Rat und Heerlager
function council(war) {
  convene(war);
  if (gameTime() < war.due || !wars().includes(war)) return;
  // sie sind sich einig
  adjourn(war);
  const now = gameTime(), wait = until(11800);
  Object.assign(war, { stage: "scouts", since: now, due: now + wait + (wait < 8000 ? DAY : 0) });
  for (const id of war.allies) declareWar(realmOf(id), war.player);
  say(war, "§c", W("declared", names(war.allies)));
  if (war.known & HEARD) say(war, "§6", details(war));
  save();
}
function pitch(war, town) {
  const now = gameTime();
  men(war).forEach(f => f.entity.remove());
  Object.assign(war, { men: [], stage: "camp", since: now, due: now + until(23200), building: true });
  if (war.due - now < 5000) war.due += DAY;
  save();
  encamp(war, town);
}
/** Das Lager entsteht (camp.js); steht es, erfährt es der Spieler – findet sich kein Platz, lagern sie, wo niemand sie sieht. */
const encamp = (war, town) => void erect(war, town, recruit, at => {
  const [bx, by, bz] = war.banner;
  if (at) say(war, "§c", W("camp", towards(at.x - bx, at.z - bz), war.name, Math.round(Math.hypot(at.x - bx, at.y - by, at.z - bz))));
  else say(war, "§c", W("camp.hidden", war.name));
});
function camp(war, town) {
  const now = gameTime();
  bar(war);
  if (resume(war)) encamp(war, town);
  if (war.camp && !war.building) {
    const burned = burnt(war);
    if (burned) {
      const loss = Math.round(war.total * 0.08) * burned;
      war.total = Math.max(40, war.total - loss);
      say(war, "§a", W("camp.supplies", loss, war.supplies.length));
      save();
    }
    if (!war.supplies.length && !war.men.length && loaded(war.camp)) {
      // das Lager ist geschleift, die Wachen sind geschlagen: Der Krieg fällt aus
      say(war, "§a", W("camp.razed", names(war.allies)));
      for (const player of near(middle(war.camp), 64)) emit("feat", { player, id: "kingdoms/war_camp" });
      return void win(war, town);
    }
  }
  if (now >= war.due && !war.building && present(war, PRESENT)) begin(war, town);
  else if (now > war.due + PATIENCE) {
    say(war, "§7", W("leaves", names(war.allies)));
    cancel(war);
  }
}

// ------------------------------------------------------------------------------------------------ Der Angriff
export function begin(war, town) {
  const now = gameTime();
  Object.assign(war, { stage: "assault", attempt: war.attempt + 1, wave: 0, waveAt: now - 10000, since: now, quiet: 0, before: war.fallen });
  if (!war.sides.length) plan(war);
  for (const id of war.allies) declareWar(realmOf(id), war.player);
  // die Lagerwache zieht mit der ersten Welle
  men(war).forEach(f => goTo(f, war.banner));
  war.left = Math.max(0, war.total - war.fallen - war.men.length);
  const strong = war.total - war.fallen;
  for (const player of audience(war)) {
    title(player, join("§4§l", W(war.attempt === 1 ? "title" : "title.again")), join("§6", W("subtitle", names(war.allies), strong)), { stay: 80 });
    tell(player, "§c", W("begins", names(war.allies), war.name, strong));
    if (war.known || war.attempt > 1) tell(player, "§6", details(war));
  }
  emit("raid", { phase: "start", players: everyone().filter(p => p.id === war.player) });
  dragonsDefend(overworld(), war.player, middle(war.banner), DAY / 2);
  if (town) emit("town_alarm", { town });
  save();
}
/** Kommt das Spiel nicht mit? (gemessen über fünf Sekunden) */
const pace = { at: Date.now(), slow: false };
every(100, () => {
  const now = Date.now();
  pace.slow = now - pace.at > 6000;
  pace.at = now;
}, "Takt");
/** Kriege, deren nächste Kolonne gerade antritt. */
const forming = new Set();
function assault(war, town) {
  const now = gameTime();
  bar(war);
  if (!present(war, BAR_RANGE)) return;                                    // ohne Verteidiger ruht der Kampf (sie warten auf ihn)
  const list = men(war), most = pace.slow ? FIELD_SLOW : FIELD, gap = war.wave < war.sides.length ? 60 : 320;
  if (forming.has(war.id)) return;
  if (war.left > 0 && war.men.length <= most - COLUMN && now - war.waveAt >= gap) column(war, town);
  const lost = war.fallen - war.before, strength = war.total - war.before;
  if (war.left <= 0 && !war.men.length && !forming.has(war.id)) return void win(war, town);
  if (war.attempt === 1 && strength >= 60 && lost >= Math.round(strength * 0.5)) return void retreat(war);
  if (war.attempt > 1 && lost >= Math.round(strength * 0.85)) return void win(war, town);
  const center = middle(war.banner);
  if (list.some(f => apart(f.entity.location, center) < AT_BANNER) && !defended(war)) {
    war.quiet += 20;
    if (war.quiet >= PLUNDER) return void lose(war, town);
  } else war.quiet = 0;
  if (town) emit("town_alarm", { town });
  if (now % 100 < 20) save();
}
/** Verteidigt jemand das Banner? */
function defended(war) {
  const center = middle(war.banner);
  return !!present(war, 24) || [...everyFighter()].some(f => f.me && f.side.lord === war.player && f.entity.isValid && f.entity.dimension.id === OVER && apart(f.entity.location, center) < 24);
}
/** Die nächste Kolonne: aus der Richtung, die an der Reihe ist, mit eigenem Hauptmann und den Farben ihres Reichs. */
function column(war, town) {
  const side = war.sides[war.wave % war.sides.length], realm = realmOf(war.allies[war.wave % war.allies.length]);
  let at;
  for (const distance of [Math.max(46, Math.min(76, townRadius(town) * 0.6 + 26)), 52, 42, 34]) for (const off of [0, 12, -12, 25, -25]) at ??= ring(war.banner, side + off, distance);
  war.waveAt = gameTime();
  if (!at) return void war.wave++;
  const might = 2 + war.attempt + Math.floor(war.wave / 3), roles = troop(realm, Math.min(COLUMN, war.left), might, lessonOf(war.player));
  forming.add(war.id);
  job((function* () {
    try {
      for (const role of roles) {
        if (!wars().includes(war) || war.stage !== "assault") return;
        const beside = ground(overworld(), at.x + Math.floor(Math.random() * 9) - 4, at.z + Math.floor(Math.random() * 9) - 4), f = recruit(war, role, realm, beside && Math.abs(beside.y - at.y) <= 3 ? beside : at);
        if (f) {
          war.left = Math.max(0, war.left - 1);
          if (war.attempt > 1 && f.role.archer) f.man.lightArrows(Number.MAX_SAFE_INTEGER);   // beim zweiten Mal mit Feuer
        }
        yield;
      }
      war.wave++;
      // der Herrscher selbst führt die letzte Kolonne
      if (war.king && war.attempt > 1 && war.left <= 0) {
        war.king = false;
        const lord = lead(leader(war)) && recruit(war, "lord", leader(war), at);
        if (lord) {
          war.kingOut = true;
          war.total++;
          say(war, "§4", W("king", nameOf(lord.brain)));
        }
      }
      for (const player of near(at, 160)) soundTo(player, "kingdomsatwar:entity.troop.horn_charge", { at, volume: 10, pitch: 0.94 + Math.random() * 0.1 });
      save();
    } finally {
      forming.delete(war.id);
    }
  })(), "Kolonne");
}

// ------------------------------------------------------------------------------------------------ Zurück und noch einmal
function retreat(war) {
  const now = gameTime(), to = war.camp ?? block(ringSpot(war.banner, war.sides[0], 78));
  Object.assign(war, { stage: "regroup", since: now, due: now + REGROUP });
  for (const f of men(war)) {
    f.target = undefined;
    f.man?.fighter()?.order$1(null);
    goTo(f, to);
  }
  say(war, "§6", W("retreat", names(war.allies)));
  for (const player of near(middle(war.banner), 100)) soundTo(player, "kingdomsatwar:entity.troop.horn_retreat", { at: middle(war.banner), volume: 5, pitch: 0.95 });
  save();
}
function regroup(war, town) {
  const now = gameTime();
  bar(war);
  for (const f of men(war)) if (!f.target && share(f) < 1) mend(f, 1.5);
  if (war.total - war.fallen < 20) return void win(war, town);
  if (now >= war.due && present(war, BAR_RANGE)) {
    plan(war);                                                             // aus anderen Richtungen, mit anderen Leuten
    begin(war, town);
  } else if (now > war.due + PATIENCE) cancel(war);
}

// ------------------------------------------------------------------------------------------------ Ausgang
/** Geschlagen: Kriegskasse, Ruhm – und ihre Burgen stehen eine Weile fast leer. */
function win(war, town) {
  const silver = 10 + Math.floor(war.total / 6), [x, y, z] = war.banner, at = { x, y, z };
  const goods = [["kingdomsatwar:silver_coin", Math.min(64, silver)], ["kingdomsatwar:gold_coin", Math.max(1, Math.floor(war.total / 70))], ["minecraft:iron_ingot", 24], ["kingdomsatwar:steel_ingot", 8], ["minecraft:emerald", 8],
    ["kingdomsatwar:gemstone", 3], ["minecraft:arrow", 64]];
  if (loaded(war.banner)) for (const [id, n] of (town && townStore(town, goods, at)) ?? goods) overworld().spawnItem(new ItemStack(id, n), { x: x + 0.5, y: y + 1, z: z + 0.5 });
  for (const id of war.allies) losses(id, 8);
  say(war, "§a", W("won", names(war.allies), silver));
  say(war, "§e", W("won.hint"));
  for (const player of audience(war)) for (const id of ["kingdoms/war_won", "war/warband"]) emit("feat", { player, id });
  sound(overworld(), "ui.toast.challenge_complete", at, { volume: 1.5, pitch: 0.9 });
  book$().quiet[war.player] = gameTime() + PEACE_WON;
  end(war, true);
}
/** Verloren: Sie plündern die Siedlung und ziehen ab. */
function lose(war, town) {
  const taken = town ? townPlunder(town, 0.3) + townPlunder(town, 0.3) : 0;
  say(war, "§4", W("lost", names(war.allies), war.name, taken));
  sound(overworld(), "entity.pillager.celebrate", middle(war.banner), { volume: 3, pitch: 0.8 });
  for (const f of men(war)) f.man?.fighter()?.gesture("jubelt");
  book$().quiet[war.player] = gameTime() + PEACE_LOST;
  end(war, false);
}
/** Der Krieg findet nicht statt. */
export function cancel(war) {
  adjourn(war);
  book$().quiet[war.player] = gameTime() + DAY * 5;
  end(war);
}
function end(war, won) {
  // wer noch lebt, zieht ab
  const away = ringSpot(war.banner, war.sides[0] ?? 0, 110), fought = war.stage === "assault" || war.stage === "regroup";
  men(war).forEach(f => goHome(f, away));
  strike(war);
  wars().splice(wars().indexOf(war), 1);
  if (war.kingOut) returned(leader(war));
  shown.delete(war.id);
  for (const player of everyone()) emit("plain_bar", { player, source: war.id });
  if (fought) emit("raid", { phase: "end", won: !!won, players: near(middle(war.banner), BAR_RANGE) });
  save();
}
/** Krieg -> wer seine Leiste oben sieht. */
const shown = new Map();
function bar(war) {
  const here = near(middle(war.banner), BAR_RANGE), before = shown.get(war.id) ?? [], alive = Math.max(0, war.total - war.fallen);
  shown.set(war.id, here.map(player => player.id));
  for (const player of everyone()) if (before.includes(player.id) && !here.includes(player)) emit("plain_bar", { player, source: war.id });
  const content = [W(`bar.${war.stage}`, names(war.allies), alive, war.total)];
  for (const player of here) emit("plain_bar", { player, source: war.id, order: 5, content, color: barColor(leader(war)), share: war.total ? alive / war.total : 0, notches: 20 });
}

const STAGES = { council, scouts, camp, assault, regroup };
every(20, () => {
  if (!wars().length) return;
  for (const war of [...wars()]) {
    const town = townOfWar(war);
    if (!town?.up || !war.allies.length || !leader(war)) cancel(war);
    else STAGES[war.stage](war, town);
  }
}, "Geplante Kriege");
every(200, () => void (rules().raids !== false && hunt()), "Kopfgeldjäger");

// ------------------------------------------------------------------------------------------------ Für den Spielleiter und Proben
const NOTE = key => t(`command.kingdomsatwar.war.${key}`), HOMELESS = t("command.kingdomsatwar.raid.no_town"), GREAT = ["eisenmark", "rabenstein", "dornfels", "silberau"], MEN = 160;
/** Beginnt einen Krieg gegen die Siedlung des Spielers, gleich in dieser Stufe (Java: /kaw krieg rat | lager | angriff). Gibt zurück, was dabei herauskam. */
export function start(player, stage) {
  const town = ownTownOf(player.id);
  if (!town?.up || town.dim !== OVER) return HOMELESS;
  if (against(town.id)) return t("kaw.war.admin.plan.running");
  // wer mitmacht: die verfeindeten Reiche, dazu so viele der vier großen, dass es drei sind (sie erklären den Krieg)
  const allies = hostileTo(player.id).slice(0, 3).map(realm => realm.id);
  for (const id of GREAT) if (allies.length < 3 && !allies.includes(id) && !isConquered(id) && !isLordless(id) && realmOf(id)) makeEnemy(id, player.id), allies.push(id);
  if (!allies.length) return t("command.kingdomsatwar.raid.conquered");
  if (stage === "council") call(player, town, Math.max(COUNCIL + 40, threatOf(player, town)));
  else force(player.id, town, allies, stage, MEN);
  return NOTE(stage);
}
/** Der Krieg gegen die eigene Siedlung kommt sofort in die nächste Stufe. */
export function next(player) {
  const town = ownTownOf(player.id), war = town && against(town.id);
  if (!war) return town ? NOTE("none") : HOMELESS;
  hurry(war);
  return NOTE("next");
}
/** Alle geplanten Kriege sind abgesagt: Die Krieger verschwinden, die Lager werden abgebrochen. */
export function callOff() {
  [...wars()].forEach(dismiss);
  Object.assign(book$(), { quiet: {}, bounty: {}, hunted: {} });
  save();
  return NOTE("stopped");
}
/** Ein Krieg gegen diese Siedlung, gleich in dieser Stufe. */
export function force(player, town, allies, stage, total) {
  const war = create(player, town, allies);
  Object.assign(war, { total, stage });
  wars().push(war);
  if (stage === "camp") pitch(war, town);
  else if (stage === "assault") begin(war, town);
  save();
  return war;
}
/** Dieser Krieg findet nicht statt; seine Krieger verschwinden. */
export function dismiss(war) {
  men(war).forEach(f => f.entity.remove());
  war.men = [];
  cancel(war);
}
/** Die nächste Stufe beginnt, sobald es geht. */
export function hurry(war) {
  war.due = gameTime();
  war.waveAt = gameTime() - 10000;
  save();
}
export const delay = (war, ticks) => {
  war.due = gameTime() + ticks;
  save();
};
export const menOf = men;
