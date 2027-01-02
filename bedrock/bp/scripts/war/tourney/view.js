// Die Turniertafel, wie sie in Java aussieht (client/army/TourneyScreen): links die Schranken, die Regeln, Startgeld und Preis und der eigene Rang, rechts die Rangliste mit den Wappen. Gemalt in
// tools/kaw/boards_court.py; die Liste für Finger und einfache Fenster: board.js.
import { board, coins } from "../../core/board.js";
import { total as purse } from "../../core/coins.js";
import { join, lines, t } from "../../core/text.js";
import { RIDERS } from "../../data/boards.js";
import { G as SIGNS } from "../../data/town_glyphs.js";
import { realmOf } from "../realm/realms.js";
import { isPlayer, nameOf, rankOf, riderOf, sorted } from "./ranking.js";
import { FEE, PRIZE } from "./tournament.js";

const G = (key, ...args) => t(`gui.kingdomsatwar.tourney.${key}`, ...args);
const crowns = n => (n > 1 ? `§6${n}§r${SIGNS.crown} ` : n ? `${SIGNS.crown} ` : "");

/** `status`: was mit den Schranken ist, `riding`: Er reitet gerade, `busy`: Es läuft ein Turnier, `no`: warum er sich nicht melden kann, `join`/`leave`: was die Knöpfe tun, `note`: { good, text }. */
export function showTourney(player, { status, riding, busy, no, join: enter, leave, again, note }) {
  const all = sorted(), rank = rankOf(player.id), rows = all.slice(0, RIDERS), slots = {
    lage: G(riding ? "riding" : "subtitle"), stand: status, regeln: join("§l", G("rules")), startgeld: coins(FEE), preisgeld: coins(PRIZE), liste: join("§l", G("ranking")), boerse: coins(purse(player)),
    rang: no && !busy ? join("§4", no.text) : rank ? G("own_rank", rank, all.length, riderOf(player.id).m) : join("§8", G("unranked")), meldung: note && { text: note.text, look: note.good ? 0 : 4 },
  };
  if (rank > RIDERS) rows[RIDERS - 1] = all[rank - 1];                                                     // (wer weiter hinten steht, sieht sich ganz unten)
  rows.forEach(([id, entry], i) => {
    const own = id === player.id, realm = isPlayer(entry) ? undefined : realmOf(entry.r);
    Object.assign(slots, {
      [`ritter${i}`]: { text: join(own || !realm ? "§l" : "", nameOf(entry)), icon: realm?.icon ?? "textures/items/iron_helmet", look: own ? 3 : 0 }, [`ruhm${i}`]: join(crowns(entry.t), `${own ? "§0" : ""}${entry.m}`),
      [`ritter${i}_tipp`]: lines(nameOf(entry), join("§7", G("row", entry.m, entry.t)), join("§7", G("row.bouts", entry.b, entry.w))),
    });
  });
  if (riding) Object.assign(slots, { tun: { text: G("leave"), icon: "textures/kaw/gui/arms/army" }, tun_tipp: { run: leave } });
  else {
    const can = !busy && !no;
    // (wer nicht darf, darf trotzdem klicken: Dann zeigt die Bahn, was darin stört)
    Object.assign(slots, { tun: { text: join(G("join"), " ", coins(FEE)), icon: "textures/kaw/item/knight_lance", look: can ? 0 : 4 }, tun_tipp: { text: no && !busy ? join("§c", no.text) : G("join.desc"), run: busy ? undefined : enter } });
  }
  return board(player, "turnier", { title: G("title"), again, slots });
}
