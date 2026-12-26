// Verhandeln mit den Reichen: Frieden gegen Sühnegeld (je mehr Krieger das Reich verloren hat, desto weniger), Unterwerfung und Tribut, Handelsvertrag,
// nach drei Tagen Handel ein Bündnis mit Waffenhilfe, Gefangene tauschen, Lösegeld, eigene Leute freikaufen. Wer mit einer weißen Fahne kommt, den lassen die
// Wachen in Ruhe; Krieg bricht alle Abmachungen, Verrat und Wortbruch haben ein Nachspiel. Reine Regeln – Zahlen und Fristen wie in der Java-Mod.
//
//   standing(reich, spieler)          "war", "peace", "trade", "alliance", "conquered"
//   options(reich, spieler, lage)     was der Gesandte anbietet: [{ offer, price (Bronze, negativ: das Reich zahlt), ok, note }]
//   declareWar(reich, spieler)        Krieg – mit allem, was daraus folgt; gibt zurück, was gesagt werden muss
import { price as money } from "../../core/coins.js";
import { gameTime } from "../../core/clock.js";
import { t } from "../../core/text.js";
import { variants } from "../../world/build.js";
import { shortName, size, has, tributeScale } from "./realms.js";
import { atWar, isConquered, isLordless, makeEnemy, makePeace, pact, pactIf, peek, prisonersIf, save } from "./state.js";

export const DAY = 24000, TRUCE = 3 * DAY, REFUSE = 3 * DAY, FAITHLESS = DAY, ALLIANCE_AFTER = 3 * DAY, AID_EVERY = 3 * DAY, AID_TIME = DAY;
export const MAX_PRISONERS = 6, MAX_TRIBUTE_DAYS = 7, TRADE_DISCOUNT = 10, ALLIANCE_DISCOUNT = 15;
/** Wie oft ein eigener Soldat in Gefangenschaft gerät, statt zu fallen; wie oft sich Ritter und Hauptmann ergeben. */
export const CAPTURE = 0.4, YIELDS = { knight: 0.3, captain: 0.2 };

// ------------------------------------------------------------------------------------------------ Die Besatzung
const posts = new Map();
/** Die Posten einer Burg nach ihrem Bauplan: [{ role, … }] ohne den Gesandten; schwach besetzte Reiche haben an jedem dritten einfachen Posten niemanden. */
export function garrisonOf(realm) {
  if (!posts.has(realm.id)) {
    const all = (variants("realm_castle")[realm.variant]?.people ?? []).filter(([id]) => id.startsWith("kingdomsatwar:realm_") && !id.endsWith("envoy"));
    let plain = 0;
    posts.set(realm.id, !has(realm, "undermanned") ? all : all.filter(([id]) => !/footman|archer|crossbowman/.test(id) || plain++ % 3 !== 2));
  }
  return posts.get(realm.id);
}
/** Anteil der Besatzung, den das Reich verloren hat (0 bis 1; ersetzte zählen nicht mehr). */
export function losses(realm) {
  const all = garrisonOf(realm).length;
  return all ? Math.min(1, (peek(realm.id)?.lost ?? 0) / all) : 0;
}
export const beaten = realm => losses(realm) >= 0.5;

// ------------------------------------------------------------------------------------------------ Preise
export const rumoured = (realm, player, now = gameTime()) => (pactIf(realm.id, player)?.rumour ?? 0) > now;
/** 4 Silber je Größe, bei der Hälfte Verluste nichts mehr; gehen Gerüchte um, ein Drittel weniger. */
export function peacePrice(realm, player, now) {
  const full = Math.round(36 * size(realm) * Math.max(0, 1 - 2 * losses(realm)));
  return rumoured(realm, player, now) ? full - Math.floor(full / 3) : full;
}
export const tradePrice = realm => 27 * size(realm);
export const alliancePrice = realm => 81 * size(realm);
export const tributePerDay = realm => Math.max(1, Math.round(6 * tributeScale(realm)));
export const ransom = (realm, role) => Math.max(1, Math.round((role === "captain" ? 27 : 18) * (has(realm, "rich") ? 1.5 : has(realm, "poor") ? 0.5 : 1)));
export const buyBack = me => 27 * (1 + (me.r ?? 0));
export const aidSize = realm => Math.min(4, 1 + size(realm));

// ------------------------------------------------------------------------------------------------ Wie man zueinander steht
export function standing(realm, player) {
  if (isConquered(realm.id)) return "conquered";
  if (atWar(realm.id, player)) return "war";
  return pactIf(realm.id, player)?.treaty ?? "peace";
}
export const allied = (realm, player) => standing(realm, player) === "alliance";
/** Rabatt in seinen Dörfern durch Verträge, in Prozent. */
export const discount = (realm, player) => ({ trade: TRADE_DISCOUNT, alliance: ALLIANCE_DISCOUNT })[standing(realm, player)] ?? 0;
export const tributeDays = (realm, player, now = gameTime()) => {
  const p = pactIf(realm.id, player);
  return p?.tributary ? Math.min(MAX_TRIBUTE_DAYS, Math.max(0, Math.floor((now - p.from) / DAY))) : 0;
};
/** Achtet das Reich seine weiße Fahne (er hat sie nicht verraten)? */
export const respectsFlag = (realm, player, now = gameTime()) => now >= (pactIf(realm.id, player)?.faithless ?? 0);
/** Wen die Krieger ziehen lassen: unter der weißen Fahne – und, solange kein Krieg ist, wer einen Vertrag hat oder dem das Reich Tribut zahlt. */
export function welcome(realm, player, flag = false, now = gameTime()) {
  if (flag && respectsFlag(realm, player, now)) return true;
  if (atWar(realm.id, player)) return false;
  const p = pactIf(realm.id, player);
  return !!p && (!!p.treaty || !!p.tributary);
}

// ------------------------------------------------------------------------------------------------ Krieg und Wortbruch
/** Der Spieler liegt nun mit dem Reich im Krieg. Gibt "oathbreaker" (Waffenruhe gebrochen), "void" (Verträge nichtig), "war" oder nichts (schon vorher) zurück. */
export function declareWar(realm, player, now = gameTime()) {
  if (atWar(realm.id, player) || isConquered(realm.id) && peek(realm.id).by === player) return undefined;
  makeEnemy(realm.id, player);
  const p = pactIf(realm.id, player);
  let news = "war";
  if (p) {
    if (p.peace !== undefined && now - p.peace < TRUCE) {
      p.refuse = Math.max(p.refuse ?? 0, now + REFUSE);
      news = "oathbreaker";
    } else if (p.treaty || p.tributary) news = "void";
    delete p.treaty;
    delete p.tributary;
  }
  save();
  return news;
}
/** Angriff unter der weißen Fahne. Wahr, wenn es ein neuer Verrat ist. */
export function treachery(realm, player, now = gameTime()) {
  const p = pact(realm.id, player);
  if (now < (p.faithless ?? 0)) return false;
  p.faithless = now + FAITHLESS;
  p.refuse = Math.max(p.refuse ?? 0, now + REFUSE);
  declareWar(realm, player, now);
  save();
  return true;
}
/** Der Gesandte wurde angegriffen. Wahr, wenn es etwas Neues ist. */
export function envoyAttacked(realm, player, now = gameTime()) {
  const p = pact(realm.id, player), news = (p.refuse ?? 0) <= now;
  p.refuse = Math.max(p.refuse ?? 0, now + REFUSE);
  declareWar(realm, player, now);
  save();
  return news;
}

// ------------------------------------------------------------------------------------------------ Was der Gesandte anbietet
const days = ticks => {
  const n = Math.max(1, Math.ceil(ticks / DAY));
  return t(n === 1 ? "diplomacy.kingdomsatwar.day" : "diplomacy.kingdomsatwar.days", n);
};
const note = (id, ...args) => t(`diplomacy.kingdomsatwar.note.${id}`, ...args);
/** `lage`: { now, purse (Bronze; Infinity im Kreativmodus), paroles: [{ role, n }] } */
export function options(realm, player, { now = gameTime(), purse = Infinity, paroles = [] } = {}) {
  if (isConquered(realm.id) || isLordless(realm.id)) return [];
  const p = pactIf(realm.id, player), state = standing(realm, player), out = [];
  const refusal = (p?.refuse ?? 0) > now ? note("refuses", days(p.refuse - now)) : undefined;
  const poor = cost => (purse >= cost ? undefined : note("poor", money(cost)));
  const add = (offer, price, blocked, info) => out.push({ offer, price, ok: !blocked, note: blocked ?? info });
  if (state === "war") {
    if (beaten(realm)) add("submit", 0, refusal, note("submit", money(tributePerDay(realm))));
    const cost = peacePrice(realm, player, now);
    add("peace", cost, refusal ?? poor(cost));
  } else {
    if (p?.tributary) {
      const n = tributeDays(realm, player, now);
      add("tribute", -n * tributePerDay(realm), n ? undefined : note("tribute_wait", t("diplomacy.kingdomsatwar.minutes", Math.max(1, Math.floor((DAY - (now - p.from) % DAY) / 1200)))));
    }
    if (state === "peace") add("trade", tradePrice(realm), refusal ?? poor(tradePrice(realm)));
    if (state === "peace" || state === "trade") {
      const wait = state === "peace" ? note("trade_first") : now - p.since < ALLIANCE_AFTER ? note("alliance_wait", days(ALLIANCE_AFTER - (now - p.since))) : undefined;
      add("alliance", alliancePrice(realm), refusal ?? wait ?? poor(alliancePrice(realm)));
    }
    if (state === "alliance") {
      const since = p.aid === undefined ? Infinity : now - p.aid;
      add("aid", 0, refusal ?? (since < AID_EVERY ? note("aid_wait", days(AID_EVERY - since)) : undefined), note("aid", aidSize(realm)));
    }
  }
  const words = paroles.reduce((sum, w) => sum + w.n, 0), captives = prisonersIf(realm.id, player);
  if (words && captives.length) add("exchange", 0, refusal, note("exchange", Math.min(words, captives.length)));
  if (words) add("ransom", -paroles.reduce((sum, w) => sum + w.n * ransom(realm, w.role), 0), refusal, note("ransom", words));
  if (captives.length) {
    const cost = buyBack(captives[0]);
    add("buyback", cost, refusal ?? poor(cost), note("buyback", captives.length, captives[0].name));
  }
  return out;
}

/** Was ein Abschluss an den Abmachungen ändert (bezahlt wird vorher, siehe envoy.js). Gibt die Antwort des Gesandten zurück. */
export function agree(realm, player, offer, now = gameTime()) {
  const p = pact(realm.id, player), done = (id, ...args) => t(`diplomacy.kingdomsatwar.done.${id}`, ...args);
  let answer;
  if (offer === "peace" || offer === "submit") {
    makePeace(realm.id, player);
    p.peace = now;
    if (offer === "submit") Object.assign(p, { tributary: true, from: now });
    answer = done(offer, shortName(realm));
  } else if (offer === "trade" || offer === "alliance") {
    Object.assign(p, { treaty: offer, since: now });
    answer = done(offer, shortName(realm), offer === "trade" ? TRADE_DISCOUNT : ALLIANCE_DISCOUNT);
  } else if (offer === "tribute") {
    const n = tributeDays(realm, player, now);
    p.from = now - p.from >= MAX_TRIBUTE_DAYS * DAY ? now : p.from + n * DAY;
    answer = done("tribute", money(n * tributePerDay(realm)), n);
  } else if (offer === "aid") {
    p.aid = now;
    answer = done("aid", aidSize(realm), shortName(realm));
  }
  save();
  return answer;
}
