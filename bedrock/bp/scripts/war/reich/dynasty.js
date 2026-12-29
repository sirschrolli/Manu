// Was aus besiegten Herrschern wird (Java: war/Dynasty). Ein Herrscher stirbt nicht unter der Klinge eines Spielers: Er kniet nieder, die Waffen ruhen, und der Sieger spricht das Urteil.
//   begnadigen      Er behält Thron und Krone, schließt Frieden und zahlt Tribut. Mancher bricht nach einer Weile seinen Schwur – das hängt an seinem Wesen.
//   absetzen        Der Thron ist leer, die Burg lässt sich erobern. Der Verjagte kehrt stärker zurück, oder ein Erbe greift nach der Krone und will ihn rächen.
//   gefangen nehmen Er geht an der Kette mit; im Kerker einer Siedlung zahlt sein Reich nach einem Tag Lösegeld. Dem Richter ausgeliefert, sinnt seine Familie auf Rache.
// Wer zu lange zögert, dem entkommt er. Kehrt einer zurück oder erhebt sich ein Erbe, führt er sein Heer beim nächsten Mal selbst an.
//
// Der Thron steht im Eintrag des Reichs (state.js): throne: { reign: der wievielte Herrscher, grudge: so oft kam er schon stärker zurück, defeats, fate: "reigns"|"pardoned"|"exiled"|
//   "captive"|"dead", plan: "return"|"heir"|"oath", due: wann er aufgeht, victor: wer ihn besiegte, vacant: Er herrscht wieder, saß aber noch nicht, campaign: Er zieht selbst ins Feld }
import { pictured } from "../../core/board.js";
import { emit } from "../../core/bus.js";
import { gameTime } from "../../core/clock.js";
import { give as pay, price as money } from "../../core/coins.js";
import { everyone } from "../../core/everyone.js";
import { sound, soundTo } from "../../core/fx.js";
import { list } from "../../core/menu.js";
import { actionbar, join, lines, t, tell, title } from "../../core/text.js";
import { every } from "../../core/time.js";
import { dist } from "../../core/vec.js";
import { owner } from "../../boss/core/party.js";
import { giveReputation, ownTownOf } from "../links.js";
import { lordsAllied, outOfPlay } from "../sides.js";
import { touch } from "../touch.js";
import { declareWar, tributePerDay } from "../realm/diplomacy.js";
import { fullName, has, heirs, realmOf, ruler, rulerName, shortName } from "../realm/realms.js";
import { atWar, entry, isConquered, isLordless, knownRealms, makePeace, pact, peek, save } from "../realm/state.js";
import { warriorsOf } from "../realm/warriors.js";
import { wrap } from "./beings.js";
import { Realm, RulerHead } from "./realm.js";
import { showVerdict } from "./verdict.js";

const DAY = 24000, NEWS = 96, MAX_GRUDGE = 3, KNEELS = 1, BOUND = 4, PATIENCE = 3600;
/** So lange (Spieltage) dauert es wenigstens und höchstens, bis der Plan aufgeht. */
const RETURNS = [4, 7], HEIR = [4, 6], OATH = [7, 12];
export const LORD = "kingdomsatwar:realm_lord";
const V = (key, ...args) => t(`dynasty.kingdomsatwar.${key}`, ...args);

export function throneOf(id) {
  return (entry(id).throne ??= { reign: 0, grudge: 0, defeats: 0, fate: "reigns", due: 0 });
}
/** (nur nachsehen) */
const throneIf = id => peek(id)?.throne;
heirs(realm => {
  const reign = throneIf(realm.id)?.reign;
  return reign ? new RulerHead(Realm.of(realm), reign).names() : undefined;
});
/** Reich -> bis dahin ruhen die Waffen (Spielzeit): Sein Herrscher kniet. */
const hushed = new Map();
export const atRest = (id, now = gameTime()) => (hushed.get(id) ?? 0) > now;

export const nameOf = lord => rulerName(lord.f.realm, lord.head().names());
const news = (lord, text) => everyone().filter(p => p.isValid && p.dimension.id === lord.e.dimension.id && dist(p.location, lord.e.location) < NEWS).forEach(p => tell(p, ...text));
function plan(throne, what, now, [least, most]) {
  throne.plan = what;
  throne.due = what ? now + least * DAY + Math.floor(Math.random() * (most - least) * DAY) : 0;
}

// ------------------------------------------------------------------------------------------------ Besiegt
/** Was sein Haus für ihn bietet (Bronze), nach Rang und Reichtum – und was der Richter zahlt. */
const WORTH = { barony: 90, county: 140, march: 170, principality: 220, duchy: 300, kingdom: 420 };
export const ransomFor = realm => Math.round((WORTH[realm.kind] ?? 140) * (has(realm, "rich") ? 1.5 : has(realm, "poor") ? 0.6 : 1));
export const bountyFor = realm => Math.floor(ransomFor(realm) / 3);
/** Wie leicht er seinen Schwur bricht: nach seinem Wesen (die vier großen: Harald und Ansgar halten Wort, Morwen selten). */
const FAITH = { cunning: 0.7, black: 0.7, grim: 0.7, proud: 0.45, bold: 0.45, red: 0.45, splendid: 0.45, pious: 0.05, just: 0.05, mild: 0.05, generous: 0.05, wise: 0.05, fair: 0.05 };
const treachery = head => (head.epithet() ? FAITH[head.epithet()] ?? 0.25 : { rabenstein: 0.6, dornfels: 0.35 }[head.realm().id()] ?? 0.1);

export const Dynasty = {
  /** Wem der Sieg gehört: dem Spieler, seinen Soldaten oder Drachen – oder dem, der ihn zuletzt getroffen hat; niemandem: Dann fällt er wirklich. */
  victor(level, lord, source) {
    const by = source.by?.e, player = by?.isValid && owner(by), here = p => p?.isValid && p.dimension.id === lord.e.dimension.id && p.getGameMode() !== "Spectator";
    if (here(player)) return wrap(player);
    const { struck } = lord.f, last = struck && lord.f.lastHurt - struck.at <= 100 && everyone().find(p => p.id === struck.id);
    return here(last) && !outOfPlay(last) ? wrap(last) : null;
  },
  /** Er kniet: Die Waffen ruhen, und wer in der Nähe ist, erfährt es. */
  beaten(level, lord, { e: player }) {
    const { realm } = lord.f, throne = throneOf(realm.id);
    throne.defeats++;
    throne.victor = player.id;
    if (lord.grudge() > 0 || lord.head().reign() > 0) emit("feat", { player, id: "kingdoms/once_more" });
    if (realm.great) {
      emit("feat", { player, id: `kingdoms/ruler_${realm.id}` });
      emit("feat", { player, id: "kingdoms/four_crowns", part: realm.id });
    }
    hushed.set(realm.id, gameTime() + PATIENCE + 200);
    save();
    for (const man of warriorsOf(realm.id)) if (man !== lord.f && man.entity.dimension.id === lord.e.dimension.id && dist(man.entity.location, lord.e.location) < 48) man.target = undefined;
    const name = nameOf(lord);
    for (const near of everyone()) {
      if (!near.isValid || near.dimension.id !== lord.e.dimension.id || dist(near.location, lord.e.location) >= NEWS) continue;
      title(near, join("§6", V("kneels.title")), join("§e", V("kneels", name)), { fadeIn: 15, stay: 80, fadeOut: 25 });
      tell(near, "§e", V("kneels.hint", name));
    }
    sound(lord.e.dimension, "UI_TOAST_CHALLENGE_COMPLETE", lord.e.location, { pitch: 0.85 });
    lord._keep();
  },
  /** Niemand hat das Urteil gesprochen (oder die Kette hielt nicht): Er ist entkommen – und kommt wieder. */
  escaped(level, lord) {
    const { realm } = lord.f, throne = throneOf(realm.id);
    entry(realm.id).lordless = true;
    hushed.delete(realm.id);
    throne.fate = "exiled";
    plan(throne, throne.grudge >= MAX_GRUDGE ? "heir" : "return", gameTime(), [3, 5]);
    save();
    news(lord, ["§c", V("escaped", nameOf(lord))]);
    lord.leave(level);
  },
  /** Er ist wirklich gefallen (nicht durch einen Spieler): Ein Erbe wird kommen. */
  slain(level, lord) {
    const throne = throneOf(lord.f.realm.id);
    throne.fate = "dead";
    plan(throne, "heir", gameTime(), HEIR);
    save();
  },
};

/** Darf dieser Spieler über ihn richten? Der Sieger und seine Freunde; ist der Sieger fort, jeder, mit dem das Reich im Krieg liegt. */
export function mayJudge(player, lord) {
  const { realm } = lord.f, victor = lord.victor$;
  if (player.getGameMode() === "Spectator" || lord.fate() !== KNEELS || dist(player.location, lord.e.location) > 8) return false;
  return !victor || victor === player.id || lordsAllied(victor, player.id) || !everyone().some(p => p.id === victor) && atWar(realm.id, player.id);
}
/** Ein Griff nach dem Knienden: das Fenster mit den drei Urteilen. */
export function ask(player, lord) {
  if (!mayJudge(player, lord)) return void actionbar(player, "§c", V("not_yours", nameOf(lord)));
  const { realm } = lord.f, conquered = isConquered(realm.id), G = (key, ...args) => t(`gui.kingdomsatwar.verdict.${key}`, ...args);
  const cards = [["pardon", "minecraft:writable_book", money(tributePerDay(realm))], ["depose", "minecraft:golden_helmet"], ["capture", "kingdomsatwar:shackles", money(ransomFor(realm))]].map(([id, icon, sum]) => ({
    id, icon, name: G(id), text: G(`${id}.${conquered && id !== "capture" ? "conquered" : "desc"}`, ...(sum ? [sum] : [])), run: () => void judge(player, lord, id) }));
  if (pictured(player)) return showVerdict(player, lord, { name: nameOf(lord), realm, cards });
  return list(player, { title: G("title"), body: lines(nameOf(lord), join("§7", fullName(realm)), ""), entries: cards.map(({ name, text, icon, run }) => ({ text: name, info: text, icon: `textures/kaw/item/${icon.split(":")[1]}`, run })) });
}
touch([LORD], ({ entity, player }) => {
  const lord = wrap(entity);
  if (lord.fate?.() === KNEELS) return void ask(player, lord);
  if (lord.fate?.() === BOUND && lord.victor$ === player.id) return void hold(player, lord);
  return false;
}, { before: ({ entity }) => [KNEELS, BOUND].includes(wrap(entity)?.fate?.()) });

/** Bleibt stehen oder kommt wieder mit. */
function hold(player, lord) {
  sound(lord.e.dimension, "block.chain.hit", lord.e.location, { volume: 0.8, pitch: 1.2 });
  if (lord.isLeashed()) {
    lord.removeLeash();
    actionbar(player, "§7", t("kaw.bounty.waits", nameOf(lord)));
  } else lord.setLeashedTo(wrap(player));
}

export function judge(player, lord, verdict) {
  if (!lord.e.isValid || !player.isValid || !mayJudge(player, lord)) return false;
  const { realm } = lord.f, throne = throneOf(realm.id), now = gameTime(), conquered = isConquered(realm.id), level = lord.level(), name = nameOf(lord), who = wrap(player);
  Object.assign(throne, { victor: player.id, vacant: false, campaign: false });
  hushed.delete(realm.id);
  if (verdict === "pardon") {
    throne.fate = "pardoned";
    plan(throne, !conquered && Math.random() < treachery(lord.head()) ? "oath" : undefined, now, OATH);
    if (!conquered) {
      entry(realm.id).lordless = false;
      makePeace(realm.id, player.id);
      Object.assign(pact(realm.id, player.id), { peace: now, tributary: true, from: now });
    }
    giveReputation(player, 4, "mercy");
    emit("feat", { player, id: "kingdoms/mercy" });
    lord.spared();
  } else {
    entry(realm.id).lordless = true;
    if (verdict === "depose") {
      throne.fate = "exiled";
      const heir = throne.grudge >= MAX_GRUDGE || Math.random() < 0.4;
      plan(throne, heir ? "heir" : "return", now, heir ? HEIR : RETURNS);
      emit("feat", { player, id: "kingdoms/depose" });
      lord.dismissed();
    } else {
      throne.fate = "captive";
      plan(throne, undefined, now, HEIR);
      emit("feat", { player, id: "kingdoms/royal_captive" });
      lord.bind(level, who);
    }
  }
  save();
  lord._keep();
  news(lord, ["§6", V(`verdict.${verdict}${conquered && verdict === "pardon" ? ".conquered" : ""}`, name, shortName(realm), player.name)]);
  return true;
}

// ------------------------------------------------------------------------------------------------ Im Kerker: Lösegeld und Richter
/** Lösegeld genommen: Er kehrt heim (auf den Thron, wenn die Burg noch seinem Haus gehört) und hält eine Weile Frieden. */
export function ransomed(player, lord) {
  const { realm } = lord.f, throne = throneOf(realm.id), amount = ransomFor(realm);
  pay(player, amount, "ransom");
  if (isConquered(realm.id)) {
    throne.fate = "exiled";
    plan(throne, "return", gameTime(), [6, 9]);
  } else {
    Object.assign(throne, { fate: "reigns", vacant: true, plan: undefined, due: 0 });
    entry(realm.id).lordless = false;
    makePeace(realm.id, player.id);
    pact(realm.id, player.id).peace = gameTime();
  }
  save();
  tell(player, "§6", V("ransomed", nameOf(lord), money(amount)));
  lord.leave(lord.level());
}
/** Dem Richter ausgeliefert: Er kommt nie wieder – aber seine Familie vergisst es nicht. */
export function handedOver(player, lord) {
  const { realm } = lord.f, throne = throneOf(realm.id), amount = bountyFor(realm);
  pay(player, amount, "bounty");
  giveReputation(player, 8, "bounty");
  throne.fate = "dead";
  plan(throne, "heir", gameTime(), HEIR);
  save();
  tell(player, "§a", V("handed_over", nameOf(lord), money(amount)));
  lord.leave(lord.level());
}
/** Er sitzt nicht mehr auf seiner Pritsche: wieder darauf. */
export const Jail = { reseat: (level, lord) => lord.lieDown() };

// ------------------------------------------------------------------------------------------------ Rückkehr, Erben, gebrochene Schwüre
/** Was die Heerhaufen dazu wissen (realm/raids.js trägt sich ein): `start(reich, spieler, siedlung)` -> zieht einer los?, `hurry(reich, spieler)`: bald, `against(siedlung)`, `led(reich)` – und die
 *  geplanten Kriege (plans/wars.js): `quarry(haufen)` -> gegen welchen Spieler, `planned(siedlung)`: wird schon ein großer Krieg vorbereitet?, `marching(reich)`: Ist sein Herrscher selbst im Feld?,
 *  `blockaded(reich, spieler)`: Sperrt es ihm den Handel? – `enlist(haufen, krieger)`: Einer mehr gehört dazu (die Besatzung eines Streitwagens). */
export const field = { start: () => undefined, hurry() {}, against: () => undefined, led: () => false, quarry: () => undefined, planned: () => false, marching: () => false, blockaded: () => false,
  enlist() {} };

/** Die Krone geht an den Rückkehrer (stärker) oder an den Erben. */
function crown(throne) {
  if (throne.plan === "heir") {
    throne.reign = throne.reign >= RulerHead.LAST ? 1 : throne.reign + 1;
    throne.grudge = Math.min(1, throne.grudge);
  } else throne.grudge = Math.min(MAX_GRUDGE, throne.grudge + 1);
  Object.assign(throne, { fate: "reigns", plan: undefined, due: 0 });
}
function announce(player, realm, what) {
  const name = ruler(realm);
  title(player, join("§4", V(`${what}.title`)), join("§6", V(`${what}.subtitle`, name)), { fadeIn: 15, stay: 90, fadeOut: 25 });
  tell(player, "§c", V(what, name, fullName(realm)));
  soundTo(player, "event.raid.horn", { volume: 0.8, pitch: 0.8 });
}
/** Die Zeit ist um. Alles wartet, bis der, dem es gilt, auch da ist. */
function come(realm, throne) {
  const player = everyone().find(p => p.id === throne.victor), what = throne.plan;
  if (!player?.isValid || player.getGameMode() === "Spectator") return false;
  if (isConquered(realm.id) && what !== "oath") {
    // die Burg ist verloren: Er zieht mit einem Heer gegen die Siedlung des Eroberers – sobald der dort ist
    const town = ownTownOf(player.id);
    if (!town?.up || town.dim !== "minecraft:overworld" || player.dimension.id !== town.dim || field.against(town) || Math.hypot(player.location.x - town.banner[0], player.location.z - town.banner[2]) > 96) return false;
    const before = { ...throne };
    crown(throne);
    throne.campaign = true;
    declareWar(realm, player.id);
    if (!field.start(realm, player, town)) {
      Object.assign(throne, before, { due: gameTime() + 2400, campaign: false });          // kein Sammelplatz: später noch einmal
      save();
      return false;
    }
    save();
    announce(player, realm, what);
    return true;
  }
  crown(throne);
  entry(realm.id).lordless = false;
  if (what !== "oath") throne.vacant = true;
  throne.campaign = true;
  declareWar(realm, player.id);
  save();
  field.hurry(realm, player.id);
  announce(player, realm, what);
  return true;
}
/** Für Befehle und Proben: Der Plan dieses Reichs geht sofort auf. */
export function hasten(realm) {
  const throne = throneOf(realm.id);
  if (!throne.plan) return false;
  throne.due = Math.min(throne.due, gameTime());
  return come(realm, throne);
}
every(200, () => {
  const now = gameTime();
  for (const id of knownRealms()) {
    const throne = throneIf(id), realm = throne?.plan && throne.due > 0 && now >= throne.due && realmOf(id);
    if (realm) come(realm, throne);
  }
}, "Herrscherhäuser");

/** Führt der Herrscher diesen Heerhaufen selbst an? Er verlässt dafür seinen Thron. */
export function leads(realm) {
  const throne = throneIf(realm.id);
  if (!throne?.campaign) return false;
  throne.campaign = false;
  if (!isConquered(realm.id)) {
    const home = warriorsOf(realm.id, f => f.role.id === "lord" && !f.w.raid && !f.w.guest && f.brain.fate() === 0);
    home.forEach(f => f.entity.remove());                                  // er geht eben selbst aus dem Tor
    if (!home.length) throne.vacant = true;                                // der auf dem Thron ist nicht geladen: Er macht Platz, sobald seine Burg geladen wird
  }
  save();
  return true;
}
/** Im geplanten Krieg führt er die letzte Kolonne: Geht er mit? */
export function lead(realm) {
  const throne = throneOf(realm.id);
  if (isConquered(realm.id) || isLordless(realm.id) || throne.fate !== "reigns") return false;
  throne.campaign = true;
  return leads(realm);
}
/** Der Heerhaufen, den er selbst anführte, ist vorbei. Wurde er nicht besiegt, kehrt er heim – oder versucht es später noch einmal. */
export function returned(realm) {
  const throne = throneOf(realm.id);
  if (throne.fate !== "reigns" || isLordless(realm.id) && !isConquered(realm.id)) return;
  if (isConquered(realm.id)) plan(throne, "return", gameTime(), RETURNS);
  else throne.vacant = true;
  save();
}
/** Soll auf diesem Thron jemand Platz nehmen? (Ein Zurückgekehrter, ein Erbe – oder einer, der inzwischen stärker wurde.) */
export function awaited(realm) {
  const throne = throneIf(realm.id);
  return !!throne?.vacant && !isConquered(realm.id) && !isLordless(realm.id) && !field.led(realm) && !field.marching(realm);
}
export function seated(realm) {
  throneOf(realm.id).vacant = false;
  save();
}
