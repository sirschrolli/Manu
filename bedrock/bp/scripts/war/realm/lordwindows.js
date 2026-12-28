// Fenster und Boten zu den Reichen der anderen Spieler: Bündnis, Fehde, Frieden, Lehnseid. Zu finden im Kriegsmenü („Reiche der anderen Spieler“). Wer ein
// Angebot bekommt und gerade im Spiel ist, liest es im Chat und nimmt es im Fenster an. Dazu der tägliche Tribut der Vasallen.
import { emit, on } from "../../core/bus.js";
import { gameTime } from "../../core/clock.js";
import { give, pay, price as money, total as purseOf } from "../../core/coins.js";
import { everyone } from "../../core/everyone.js";
import { soundTo } from "../../core/fx.js";
import { confirm, list } from "../../core/menu.js";
import { join, lines, t, tell } from "../../core/text.js";
import { every } from "../../core/time.js";
import { allTowns, townBoard, townOf, townTier } from "../links.js";
import { MAX_DEBT, act, answer, bonds, fealty, forget, offer, offerFrom, refusal, save, standing, top, tributeOf, truceUntil, vassalsOf } from "./lords.js";

const L = (id, ...args) => t(`lords.kingdomsatwar.${id}`, ...args), R = (id, ...args) => t(`gui.kingdomsatwar.town.realms.${id}`, ...args);
const COLOR = { alliance: "§2", fellow: "§2", war: "§4", vassal: "§6", liege: "§6", truce: "§3", peace: "§7" };
const lordOf = town => everyone().find(p => p.id === town.owner);
const others = mine => allTowns().filter(town => town.up && town.id !== mine.id);
const townById = id => allTowns().find(town => town.id === id);

function herald(what, a, b, color) {
  const loud = what === "feud" || what === "renounced";
  for (const player of everyone()) {
    tell(player, color, L(`herald.${what}`, a.name, b.name));
    soundTo(player, loud ? "event.raid.horn" : "block.note_block.bell", { volume: loud ? 0.35 : 0.6, pitch: loud ? 1 : 0.8 });
  }
}
/** Führt eine Handlung aus und sagt allen, was sie wissen müssen. Gibt { ok, text } zurück. */
export function deal(player, mine, other, action) {
  if (mine.owner !== player.id) return { ok: false, text: L("refused.not_lord") };
  if (!other?.up) return { ok: false, text: L("refused.gone") };
  const no = id => ({ ok: false, text: L(`refused.${id}`) }), them = lordOf(other);
  if (action === "accept" || action === "decline") {
    const what = offerFrom(other.id, mine.id)?.what, result = answer(mine.id, other.id, action === "accept");
    if (result === "declined") {
      if (them) tell(them, "§7", L(`declined.${what}`, mine.name));
      return { ok: true, text: L("done.declined", other.name) };
    }
    if (result !== "concluded") return no(result);
    return concluded(player, mine, other, what, them);
  }
  const reason = refusal(mine.id, other.id, action);
  if (reason) return no(reason);
  if (["alliance", "peace", "fealty"].includes(action)) {
    if (offer(mine.id, other.id, action) === "concluded") return concluded(player, mine, other, action, them);
    if (them) {
      tell(them, "§e", L(`offer.${action}`, mine.name, mine.ownerName ?? player.name), " §7", t("kaw.war.lords.answer"));
      soundTo(them, "item.book.page_turn", { pitch: 0.9 });
    }
    return { ok: true, text: L(`done.offered.${action}`, other.name) };
  }
  const { due } = act(mine.id, other.id, action);
  if (action === "war") {
    herald("feud", mine, other, "§c");
    emit("feat", { player, id: "kingdoms/feud" });
    return { ok: true, text: L("done.war", other.name) };
  }
  if (action === "release" && due > 0) give(player, due, "tribute");
  const what = { dissolve: "dissolved", release: "released", renounce: "renounced" }[action];
  herald(what, mine, other, { dissolve: "§7", release: "§6", renounce: "§c" }[action]);
  return { ok: true, text: L(`done.${what}`, other.name) };
}
function concluded(player, mine, other, what, them) {
  herald(what, other, mine, { alliance: "§a", peace: "§b", fealty: "§6" }[what]);
  if (them) tell(them, "§a", L(`accepted.${what}`, mine.name));
  const feats = { alliance: [player, them], fealty: [player] }[what] ?? [];
  for (const p of feats) if (p) emit("feat", { player: p, id: what === "alliance" ? "kingdoms/lords_alliance" : "kingdoms/liege" });
  return { ok: true, text: L(`done.concluded.${what}`, other.name) };
}

const ACTIONS = ["accept", "decline", "alliance", "war", "peace", "fealty", "dissolve", "release", "renounce"];
const ICONS = { accept: "textures/ui/confirm", decline: "textures/ui/cancel", alliance: "textures/kaw/item/command_baton", war: "textures/items/iron_sword", peace: "textures/items/banner_pattern", fealty: "textures/kaw/item/charter",
  dissolve: "textures/items/shears", release: "textures/items/lead", renounce: "textures/items/iron_sword" };
function possible(player, mine, other) {
  if (mine.owner !== player.id) return [];
  if (offerFrom(other.id, mine.id)) return ["accept", "decline"];
  if (offerFrom(mine.id, other.id)) return [];
  return ACTIONS.slice(2).filter(action => !refusal(mine.id, other.id, action));
}
function about(mine, other) {
  const state = standing(mine.id, other.id), out = [join(COLOR[state], state === "truce" ? R("status.truce", Math.max(1, Math.ceil((truceUntil(top(mine.id), top(other.id)) - gameTime()) / 24000)))
    : state === "vassal" ? R("status.vassal", money(tributeOf(townTier(other)))) : state === "liege" ? R("status.liege", money(tributeOf(townTier(mine)))) : L(`standing.${state}`), "§r")];
  const incoming = offerFrom(other.id, mine.id), owed = state === "vassal" ? fealty(other.id).owed : state === "liege" ? fealty(mine.id).owed : 0;
  if (incoming) out.push(join("§6", R(`incoming.${incoming.what}`), "§r"));
  if (offerFrom(mine.id, other.id)) out.push(join("§7", R("outgoing"), "§r"));
  if (owed) out.push(join("§c", R("owed", money(owed)), "§r"));
  // steht einer von beiden unter einem Lehnsherrn, gilt, was der mit den anderen ausgemacht hat
  if (["alliance", "war", "truce"].includes(state) && (top(mine.id) !== mine.id || top(other.id) !== other.id)) out.push(join("§7", R("derived"), "§r"));
  return out;
}
/** Das eigene Reich: frei, Vasall von …, Lehnsherr über … */
const selfOf = mine => (fealty(mine.id) ? R("vassal_of", townById(fealty(mine.id).liege)?.name ?? "?") : vassalsOf(mine.id).length ? R("liege_of", vassalsOf(mine.id).map(id => townById(id)?.name ?? "?").join(", ")) : R("free"));
/** (wer dem Feind den Lehnseid leistet, ergibt sich ihm) */
const called = (mine, other, action) => (action === "fealty" && standing(mine.id, other.id) === "war" ? "surrender" : action);
/** Was eine Handlung bewirkt. */
const told = (mine, other, action) => join(R(`hint.${called(mine, other, action)}`, other.name, ...(action === "fealty" ? [money(tributeOf(townTier(mine)))] : [])),
  ...(action === "accept" ? ["\n§7", L(`accept_hint.${offerFrom(other.id, mine.id)?.what ?? "peace"}`), "§r"] : []));
// Dieselben Reiche im Fenster der Siedlung (town/board.js), in der Reihenfolge der Knöpfe von Java; wer etwas anbietet, steht oben. Fehde, Lehnseid, Lösen, Freilassen und Lossagen fragen erst nach.
const ORDER = ["accept", "decline", "alliance", "peace", "fealty", "war", "dissolve", "release", "renounce"], AT_ONCE = new Set(ORDER.slice(0, 4));
townBoard({
  realms: (player, mine, again) => ({
    self: selfOf(mine),
    rows: others(mine).map(other => {
      const incoming = offerFrom(other.id, mine.id), war = standing(mine.id, other.id) === "war", [state, ...more] = about(mine, other), can = possible(player, mine, other);
      return { name: other.name, lord: other.ownerName ?? "?", look: incoming ? "angebot" : war ? "krieg" : "frieden", status: incoming || offerFrom(mine.id, other.id) ? more[0] : join(state, ...more.flatMap(part => [" · ", part])),
        acts: ORDER.filter(action => can.includes(action)).map(action => ({ word: R(`do.${called(mine, other, action)}`), tip: told(mine, other, action), run: async () => {
          const word = R(`do.${called(mine, other, action)}`);
          if (!AT_ONCE.has(action) && !await confirm(player, { title: word, body: told(mine, other, action), yes: word, no: t("kaw.war.back") })) return again();
          const { ok, text } = deal(player, mine, other, action);
          return again({ note: { good: ok, text } });
        } })) };
    }).sort((a, b) => (b.look === "angebot") - (a.look === "angebot")),
  }),
});
export function openLords(player, back) {
  const mine = townOf(player.id);
  if (!mine) return list(player, { title: R("title"), body: L("refused.no_realm"), entries: [{ text: t("kaw.war.back"), run: back ?? (() => undefined) }] });
  const all = others(mine), free = selfOf(mine);
  return list(player, {
    title: R("title"), body: lines(join("§6", free, "§r"), "", all.length ? R("rules") : R("none")),
    entries: [
      ...all.map(other => ({ text: `${other.name} (${other.ownerName ?? "?"})`, info: about(mine, other)[0], icon: ICONS[{ war: "war", alliance: "alliance", fellow: "alliance", vassal: "fealty", liege: "fealty" }[standing(mine.id, other.id)] ?? "peace"], run: () => openLord(player, mine, other, back) })),
      { text: t("kaw.war.back"), run: back ?? (() => undefined) },
    ],
  });
}
function openLord(player, mine, other, back) {
  const again = () => openLords(player, back);
  return list(player, {
    title: other.name, body: lines(L("lord_of", other.ownerName ?? "?"), ...about(mine, other), "", ...(mine.owner === player.id ? [] : [R("co_ruler", mine.ownerName ?? "?")])),
    entries: [
      ...possible(player, mine, other).map(action => ({
        text: R(`do.${called(mine, other, action)}`), info: undefined, icon: ICONS[action],
        run: async () => {
          const word = R(`do.${called(mine, other, action)}`);
          if (!await confirm(player, { title: word, body: told(mine, other, action), yes: word, no: t("kaw.war.back") })) return again();
          const { ok, text } = deal(player, mine, other, action);
          tell(player, ok ? "§a" : "§c", text);
          return again();
        },
      })),
      { text: t("kaw.war.back"), run: again },
    ],
  });
}

// Jeden Tag Tribut: Der Vasall zahlt, sobald er im Spiel ist; der Lehnsherr bekommt es, sobald er da ist
every(200, () => {
  const all = bonds(), now = gameTime(), live = all.truces.filter(e => e.until > now);
  if (live.length !== all.truces.length) {
    all.truces = live;
    save();
  }
  for (const [vassalId, f] of Object.entries(all.fealties)) {
    const vassal = townById(vassalId), liege = townById(f.liege);
    if (!vassal?.up || !liege?.up) continue;
    const each = tributeOf(townTier(vassal)), days = Math.floor((now - (f.paid ?? f.since)) / 24000);
    if (days > 0) {
      f.owed = Math.min(each * MAX_DEBT, (f.owed ?? 0) + Math.min(MAX_DEBT, days) * each);
      f.paid = (f.paid ?? f.since) + days * 24000;
      save();
    }
    const payer = lordOf(vassal), receiver = lordOf(liege);
    if (f.owed > 0 && payer && payer.getGameMode() !== "Creative") {
      const sum = Math.min(f.owed, purseOf(payer));
      if (sum > 0 && pay(payer, sum, "tribute")) {
        f.owed -= sum;
        f.due = (f.due ?? 0) + sum;
        tell(payer, "§6", L("tribute.paid", money(sum), liege.name));
        save();
      }
    }
    if (f.due > 0 && receiver) {
      give(receiver, f.due, "tribute");
      tell(receiver, "§6", L("tribute.received", money(f.due), vassal.name));
      soundTo(receiver, "block.chain.place", { volume: 0.7, pitch: 1.4 });
      f.due = 0;
      save();
    }
  }
}, "Tribut der Vasallen");
on("town_disbanded", ({ town }) => forget(town));
