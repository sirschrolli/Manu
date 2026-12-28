// Herrschaft: Steuern, Stadtkasse, Stimmung von Tag zu Tag, Erlasse des gekrönten Herrschers – und der Aufstand, wenn man es übertreibt.
// Was mit Heeren zu tun hat (Heerbann, Spione, Lehensdörfer), gehört zu war/: Es trägt die Zahl der Lehen in `town.rule.fiefs` ein.
import { system } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { give, price } from "../core/coins.js";
import { onDamage } from "../core/damage.js";
import { everyone } from "../core/everyone.js";
import { particle, sound, soundTo } from "../core/fx.js";
import { bodyOf, face, nudge, quit } from "../core/mind.js";
import { pose } from "../core/body.js";
import { alive } from "../core/combat.js";
import { actionbar, t, tell } from "../core/text.js";
import { dist } from "../core/vec.js";
import { standNear, stopWalk, walkTo } from "../core/walk.js";
import { sees } from "../war/blows.js";
import { allNear, reside } from "../war/scene.js";
import { outOfPlay } from "../war/sides.js";
import { CITIZEN, citizensOf, hold, say, uprising } from "./citizens.js";
import { GLUM, MERRY, START_MOOD, UNREST, comfort, employed } from "./life.js";
import { P, contains, rules, rulersOnline, save, today, towns } from "./state.js";
import { puff } from "./strokes.js";
import { DECREES, JOBS, TAXES } from "./types.js";

const FIEF = 4, MARKET_FEE = 2, FEAST = 9, WEEK = 7, MAX_REBELS = 6;

export const decreed = (town, decree) => town.crowned && town.rule.decree === decree;
/** Frondienst: Die Bauern helfen auf den Baustellen. */
export const corvee = town => decreed(town, "corvee");
/** Marktrecht: Händler im eigenen Land geben fünf Prozent mehr Nachlass. */
export const marketBonus = town => (town && decreed(town, "market") ? 5 : 0);

export const taxes = ({ rule, people }) => {
  const base = TAXES[rule.tax][0] * people.length;
  return rule.decree === "market" ? Math.floor((base * 5 + 3) / 4) : base;
};
export const marketFee = town => MARKET_FEE * employed(town, "merchant");
export const fiefs = town => (town.rule.fiefs ?? 0) * FIEF;
export const income = town => (town.rule.rebels.length ? 0 : taxes(town) + marketFee(town) + fiefs(town));
export const capacity = town => Math.max(81, WEEK * (taxes(town) + marketFee(town) + fiefs(town)));
export const trend = town => TAXES[town.rule.tax][1] + DECREES[town.rule.decree] + comfort(town) + (starving(town) ? HUNGER : 0);
export const moodName = mood => t(`gui.kingdomsatwar.town.reign.mood.${mood >= MERRY ? "jubilant" : mood >= START_MOOD ? "content" : mood >= GLUM ? "calm" : mood >= UNREST ? "grumbling" : "angry"}`);

export function uprisingChance(town) {
  const { rule } = town;
  if (rule.rebels.length || rule.mood >= UNREST || rule.decree === "harsh_law" || town.people.length < 3) return 0;
  return Math.min(100, Math.round((UNREST - rule.mood) * 4));
}

/** Hungert ein Drittel der Bürger, sinkt die Stimmung jeden Tag um so viel mehr. */
export const HUNGER = -5;
export const starving = town => {
  const n = town.people.filter(p => p.hungry).length;
  return n > 0 && n * 3 >= town.people.length;
};

/** Jeden Morgen: Steuern einnehmen, Stimmung weiterdrehen, vielleicht ein Aufstand. War niemand da, wird es nachgeholt (höchstens eine Woche). */
export function newDay(town) {
  const { rule } = town, day = today();
  if (rule.day === undefined || rule.day > day) {
    rule.day = day;
    save();
  }
  if (day <= rule.day) return;
  const days = Math.min(WEEK, day - rule.day), more = comfort(town), hunger = starving(town) ? HUNGER : 0;
  rule.day = day;
  for (let i = 0; i < days; i++) {
    const room = capacity(town);
    if (rule.treasury < room) rule.treasury = Math.min(room, rule.treasury + income(town));
    if (rule.decree === "feast") {
      if (rule.treasury >= FEAST) rule.treasury -= FEAST;
      else {
        rule.decree = "none";
        for (const player of rulersOnline(town)) tell(player, "§e", t("reign.kingdomsatwar.feast_over", town.name));
      }
    }
    if (!town.crowned) rule.decree = "none";
    rule.mood = Math.max(0, Math.min(100, rule.mood + TAXES[rule.tax][1] + DECREES[rule.decree] + more + hunger));
  }
  save();
  if (rule.rebels.length || rule.mood >= UNREST) return;
  if (Math.random() * 100 < uprisingChance(town) && rise(town)) return;
  for (const player of rulersOnline(town)) tell(player, "§e", t(`reign.kingdomsatwar.${rule.decree === "harsh_law" ? "unrest.law" : "unrest"}`, town.name));
}

// ------------------------------------------------------------------------------------------------ Im Fenster
const fail = key => ({ ok: false, text: t(`reign.kingdomsatwar.refused.${key}`) });
export function setTax(town, tax, player) {
  const { rule } = town;
  if (player && TAXES[tax][0]) emit("feat", { player, id: "kingdoms/taxes" });
  if (rule.tax !== tax) {
    rule.tax = tax;
    if (rule.rebels.length && tax === "none") appease(town);
    save();
  }
  return { ok: true, text: t("reign.kingdomsatwar.tax.set", t(`reign.kingdomsatwar.tax.${tax}`)) };
}
export function setDecree(town, decree, player) {
  const { rule } = town;
  if (!town.crowned) return fail("not_crowned");
  if (rule.decree !== decree) {
    if (rule.decreeDay === today()) return fail("decree_today");
    if (decree === "feast" && rule.treasury < FEAST) return { ok: false, text: t("reign.kingdomsatwar.refused.feast", price(FEAST)) };
    rule.decree = decree;
    rule.decreeDay = today();
    save();
    if (decree !== "none") {
      if (player) emit("feat", { player, id: "kingdoms/decree" });
      // ein Herold verkündet den Erlass allen, die gerade in der Siedlung sind
      for (const player of everyone()) {
        if (!contains(town, player.dimension.id, player.location)) continue;
        tell(player, "§6", t("reign.kingdomsatwar.decree.herald", town.name, t(`reign.kingdomsatwar.decree.${decree}`)));
        soundTo(player, "note.bell", { volume: 0.5, pitch: 0.8 });
      }
    }
  }
  return { ok: true, text: t(`reign.kingdomsatwar.decree.set.${decree}`) };
}
export function collect(player, town) {
  const amount = town.rule.treasury;
  if (amount <= 0) return fail("empty");
  town.rule.treasury = 0;
  save();
  give(player, amount, "taxes");
  sound(player.dimension, "block.chain.place", player.location, { volume: 0.8, pitch: 1.4 });
  emit("feat", { player, id: "kingdoms/taxes" });
  return { ok: true, text: t("reign.kingdomsatwar.collected", price(amount)) };
}

// ------------------------------------------------------------------------------------------------ Aufstand
export function rise(town, wanted) {
  const present = citizensOf(town).filter(b => !b.me.rebel);
  if (present.length < 2) return false;
  present.sort(() => Math.random() - 0.5);
  const n = wanted ?? Math.min(present.length, Math.max(2, Math.min(MAX_REBELS, Math.floor(town.people.length / 3))));
  const { rule } = town;
  rule.rebels = [];
  for (const body of present.slice(0, n)) {
    body.me.rebel = 1;
    reside(body.entity.id);                                // (er gehört jetzt zu niemandem: Das Heer seines Herrn soll es gleich wissen)
    rule.rebels.push(body.me.id);
    const at = body.entity.location;
    particle(body.entity.dimension, "angry_villager", { ...at, y: at.y + 2.1 }, { count: 3, spread: { x: 0.3, y: 0.1, z: 0.3 } });
    nudge(body);
  }
  rule.risen = rule.rebels.length;
  save();
  for (const player of rulersOnline(town)) {
    tell(player, "§c", t("reign.kingdomsatwar.uprising", town.name, rule.risen));
    tell(player, "§7", t("reign.kingdomsatwar.uprising.hint"));
    soundTo(player, "event.raid.horn", { volume: 0.5, pitch: 0.85 });
  }
  return true;
}

function calm(town) {
  for (const me of town.people) delete me.rebel;
  for (const body of citizensOf(town)) {
    pose(body.entity, "rebel", false);
    pose(body.entity, "yielded", false);
    hold(body, undefined);
    reside(body.entity.id);
    body.entity.getComponent("minecraft:health")?.resetToMaxValue();
    nudge(body);
  }
}
function appease(town) {
  town.rule.rebels = [];
  town.rule.mood = Math.min(100, town.rule.mood + 10);
  calm(town);
  for (const player of rulersOnline(town)) tell(player, "§a", t("reign.kingdomsatwar.appeased", town.name));
}
function quelled(town) {
  town.rule.rebels = [];
  town.rule.mood = Math.max(town.rule.mood, 40);
  calm(town);
  for (const player of rulersOnline(town)) {
    tell(player, "§6", t("reign.kingdomsatwar.quelled", town.name));
    soundTo(player, "block.bell.use", { volume: 0.6, pitch: 0.9 });
    emit("feat", { player, id: "kingdoms/uprising" });
  }
}

/** Tempo wie in Java (Blöcke je Tick): 1,15-mal so schnell wie sonst auf einen Gegner los, 0,95-mal zum Banner. So weit sieht er seine Gegner, so hart schlägt er zu, und
 *  mit so viel Leben gibt er auf. */
const CHASE = 0.26, MARCH = 0.18, SIGHT = 48, BLOW = 3, YIELD = 6;
/** Wen er angreift: den Herrn, seine Mitregenten und die Soldaten beider – den Nächsten, den er sieht. */
function oppressor({ entity, town }) {
  const at = entity.location, { dimension } = entity, lords = rulersOnline(town).filter(p => p.dimension.id === dimension.id && !outOfPlay(p));
  const men = allNear(dimension, at, SIGHT, ({ kind, side }) => kind.soldier && !!side.lord && rules(town, side.lord)).map(({ e }) => e);
  return [...lords, ...men].map(e => ({ e, far: dist(e.location, at) })).filter(({ far }) => far < SIGHT).sort((a, b) => a.far - b.far).slice(0, 4).find(({ e }) => sees(entity, e))?.e;
}
/** Wo sie sich zusammenrotten: drei bis sechs Blöcke vor dem Stadtbanner, auf der Seite, von der er kommt. */
function square({ entity, town }) {
  const banner = P(town.banner), at = entity.location, dx = at.x - banner.x - 0.5, dz = at.z - banner.z - 0.5, close = dx * dx + dz * dz < 1;
  for (let i = 0; i < 4; i++) {
    const a = close ? Math.random() * 2 * Math.PI : Math.atan2(dz, dx) + (Math.random() - 0.5) * 0.8, r = 3 + Math.random() * 3;
    const spot = standNear(entity.dimension, { x: banner.x + 0.5 + Math.cos(a) * r, y: banner.y, z: banner.z + 0.5 + Math.sin(a) * r }, { to: 1, up: 3, down: 3 });
    if (spot) return spot;
  }
  return standNear(entity.dimension, banner, { from: 1, to: 5, up: 3, down: 3 });
}
/** Ein Aufständischer: läuft auf den Herrn, seine Mitregenten und seine Soldaten los. Sieht er keinen, rottet er sich mit den anderen am Banner zusammen und murrt. */
uprising.task = function* (body) {
  const { entity, town, me } = body;
  if (me.rebel === 2) {
    hold(body, undefined);
    pose(entity, "rebel", false);
    pose(entity, "yielded", true);
    while (true) yield 100;
  }
  hold(body, JOBS[me.job].tool ?? "minecraft:torch");
  pose(entity, "rebel", true);
  let foe, spot, look = 0, unseen = 0, next = 0, shout = system.currentTick + 20 + Math.random() * 60;
  try {
    while (true) {
      const now = system.currentTick;
      if (foe && (!foe.isValid || !alive(foe) || outOfPlay(foe) || foe.dimension.id !== entity.dimension.id || dist(foe.location, entity.location) > SIGHT)) foe = undefined;
      if (now >= look) {
        look = now + 20;
        if (!foe) foe = oppressor(body);
        else if ((unseen = sees(entity, foe) ? 0 : unseen + 1) > 3) foe = undefined;
        if (foe) spot = undefined;
        else unseen = 0;
      }
      if (!foe) {
        spot ??= square(body);
        const way = spot && walkTo(entity, spot, { speed: MARCH, reach: 1.5 });
        if (way === "lost") spot = undefined;                // da kommt er nicht hin: ein anderer Platz
        else if (way === "there") face(entity, entity.dimension.getPlayers({ location: entity.location, maxDistance: 16, closest: 1 })[0]?.location ?? P(town.banner));
        if (now >= shout) {
          shout = now + 50 + Math.random() * 90;
          say(body, "no", 0.9);
        }
        yield 10;
        continue;
      }
      if (dist(foe.location, entity.location) > 1.9) walkTo(entity, foe.location, { speed: CHASE, reach: 1.4, jump: false });
      else {
        stopWalk(entity);
        face(entity, foe.location);
        if (now >= next) {
          next = now + 20;
          entity.playAnimation("animation.kaw.people.work", { controller: "kaw_people" });
          foe.applyDamage(BLOW, { cause: "entityAttack", damagingEntity: entity });
          if (!JOBS[me.job].tool && Math.random() < 0.25) foe.setOnFire(2, true);
        }
      }
      yield 4;
    }
  } finally {
    if (entity.isValid) pose(entity, "rebel", false);
  }
};

// Wer besiegt ist, gibt auf, statt zu fallen; dem Aufgebenden tun der Herr und seine Leute nichts mehr
onDamage("Aufständische", 280, hit => {
  if (hit.target?.typeId !== CITIZEN) return;
  const body = bodyOf(hit.target), me = body?.me;
  if (!me?.rebel) return;
  const by = hit.attacker, ours = by?.isValid && (by.typeId === "minecraft:player" && rules(body.town, by.id) || by.matches({ families: ["kaw_soldier"] }));
  if (me.rebel === 2) {
    if (ours) hit.cancel = true;
    return;
  }
  if (hit.health - hit.amount > YIELD) return;
  hit.cancel = true;
  me.rebel = 2;
  system.run(() => surrender(body, by));
});

function surrender(body, by) {
  const { town, me, entity } = body, { rule } = town;
  if (!entity.isValid) return;
  entity.getComponent("minecraft:health")?.setCurrentValue(YIELD);
  reside(entity.id);                                       // (wer aufgab, steht wieder unter dem Schutz seines Herrn)
  quit(body);
  nudge(body);
  say(body, "no", 1);
  puff(entity.dimension, { ...entity.location, y: entity.location.y + 0.6 }, 6, { x: 0.3, y: 0.2, z: 0.3 });
  rule.rebels = rule.rebels.filter(id => id !== me.id);
  save();
  if (by?.isValid && by.typeId === "minecraft:player") actionbar(by, "§6", t("reign.kingdomsatwar.rebel_yields", me.name, rule.risen - rule.rebels.length, rule.risen));
  if (!rule.rebels.length) quelled(town);
}
/** Ist ein Aufständischer tot oder entlassen, zählt er nicht mehr. */
export function checkRebels(town) {
  const { rule } = town;
  if (!rule.rebels.length) return;
  rule.rebels = rule.rebels.filter(id => town.people.some(p => p.id === id));
  if (!rule.rebels.length) quelled(town);
}
export { towns };
