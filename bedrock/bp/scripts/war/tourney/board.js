// Die Turniertafel (Java: tourney/TourneyBoardBlock und client/army/TourneyScreen): Antippen öffnet das Fenster des Herolds – die Schranken, wie die Tjost
// geht, Startgeld und Preis, der eigene Rang, die Rangliste der Ritter. Wird sie abgebaut, ist das Turnier aus. Dazu die Schranke selbst: Sie richtet sich
// nach der daneben, sonst nach dem Blick dessen, der sie setzt.
import { pictured } from "../../core/board.js";
import { block } from "../../core/components.js";
import { price as money, total } from "../../core/coins.js";
import { everyone } from "../../core/everyone.js";
import { particle, sound } from "../../core/fx.js";
import { list } from "../../core/menu.js";
import { actionbar, join, lines, t } from "../../core/text.js";
import { every } from "../../core/time.js";
import { TILES } from "../../data/war.js";
import { realmsSeen } from "../realm/land.js";
import { realmOf } from "../realm/realms.js";
import { opponent } from "./joust.js";
import { TILT, count, find, longEnough, obstruction } from "./lists.js";
import { ensureRoster, isPlayer, nameOf, newDay, rankOf, riderOf, sorted } from "./ranking.js";
import { FEE, PRIZE, abort, enlist, forfeit, refusal, running } from "./tournament.js";
import { showTourney } from "./view.js";

const G = (key, ...args) => t(`gui.kingdomsatwar.tourney.${key}`, ...args), T = (key, ...args) => t(`tourney.kingdomsatwar.${key}`, ...args), LANCE = "textures/kaw/item/knight_lance", SHOWN = 6;

/** Was mit den Schranken ist – oder wie das laufende Turnier steht. */
function status(dimension, at) {
  const now = running(dimension, at);
  if (now) return join("§a", G("status.running", now.round + 1, { text: riderOf(now.player)?.n ?? now.name }, nameOf(opponent(now), "§a"), now.sp, now.sk));
  const l = find(dimension, at);
  if (!l) return join("§c", G("status.no_lists"));
  const good = longEnough(l) && !obstruction(dimension, l);
  return join(good ? "§a" : "§c", G(good ? "status.lists" : "status.lists_bad", count(l)));
}
/** Eine Zeile der Rangliste: Platz, Wappen, Name, Turniersiege, Ruhm. */
function row([id, entry], i, player) {
  const own = id === player.id, crowns = entry.t > 1 ? ` §6${entry.t}${TILES.crown}` : entry.t ? ` §6${TILES.crown}` : "";
  return join(i ? "§7" : "§6", `${i + 1}. `, "§r", isPlayer(entry) ? "" : `${realmOf(entry.r).sign} `, own ? "§f§l" : "", nameOf(entry), "§r", crowns, `  §8${entry.m}`, "§r");
}
export function openBoard(player, dimension, at, feedback) {
  ensureRoster(realmsSeen(player));
  const now = running(dimension, at), riding = now?.player === player.id, no = riding ? undefined : refusal(dimension, at, player), all = sorted(), rank = rankOf(player.id);
  // (nur dieses: Ist es inzwischen aus, reitet an derselben Tafel vielleicht schon der Nächste)
  const leave = () => (running(dimension, at) === now ? (forfeit(now, player), actionbar(player, "§c", T("gave_up"))) : openBoard(player, dimension, at));
  const enter = () => {
    if (no?.at) warn(dimension, no.at);
    const answer = enlist(dimension, at, player);
    if (!answer.good) return openBoard(player, dimension, at, answer);
    sound(dimension, "random.levelup", player.location, { volume: 0.5, pitch: 1.4 });
    return actionbar(player, "§a", answer.text);
  };
  if (pictured(player)) return showTourney(player, { status: status(dimension, at), riding, busy: !!now, no, join: enter, leave, note: feedback, again: () => openBoard(player, dimension, at) });
  const body = [
    feedback && join(feedback.good ? "§a" : "§c", feedback.text), status(dimension, at), "",
    join("§6", G("rules")), join("§7", G("join.desc")), ...[0, 1, 2, 3].map(n => join("§n", TILES.lance, " §7", G(`rule.${n}`))), "",
    join("§6", G("fee"), "§r: ", money(FEE), "   §6", G("prize"), "§r: ", money(PRIZE)), join("§7", G("runner_up"), " · ", G("daily")), "",
    join("§6", G("ranking")), ...all.slice(0, SHOWN).map((entry, i) => row(entry, i, player)), rank > SHOWN && join("§8…\n", row(all[rank - 1], rank - 1, player)), "",
    rank ? G("own_rank", rank, all.length, riderOf(player.id).m) : join("§7", G("unranked")), no && !now ? join("§c", no.text) : undefined, join("§7", t("gui.kingdomsatwar.town.purse"), " ", money(total(player))),
  ].filter(line => line !== undefined && line !== false);
  return list(player, {
    title: G("title"), body: lines(...body),
    entries: [
      riding && { text: join("§4", G("leave")), icon: "textures/kaw/gui/arms/army", run: leave },
      !now && { text: G("join"), info: no ? join("§4", no.text) : money(FEE), icon: LANCE, run: enter },
      { text: G("ranking"), icon: "textures/items/book_writable", run: () => openRanking(player, dimension, at) },
    ],
  });
}
function openRanking(player, dimension, at) {
  const rows = sorted();
  return list(player, {
    title: G("ranking"), body: lines(...rows.flatMap((entry, i) => [row(entry, i, player), entry[1].b ? join("§8   ", G("row.bouts", entry[1].b, entry[1].w), "§r") : undefined].filter(Boolean))),
    entries: [{ text: t("kaw.war.back"), run: () => openBoard(player, dimension, at) }],
  });
}
/** Zeigt, was in der Bahn stört. */
function warn(dimension, at) {
  for (let y = 0; y < 3; y++) particle(dimension, "angry_villager", { x: at.x + 0.5, y: at.y + 0.6 + y * 0.8, z: at.z + 0.5 }, { count: 3, spread: 0.3 });
}

block("kingdomsatwar:tourney_board", {
  onPlayerInteract: ({ player, block: b, dimension }) => void (player && openBoard(player, dimension, b.location)),
  onBreak({ block: b, dimension }) {
    const now = running(dimension, b.location);
    if (now) abort(now, "board");
  },
});
block("kingdomsatwar:tilt", {
  beforeOnPlayerPlace(event) {
    const { block: b, player } = event, next = (x, z, axis) => {
      const beside = b.dimension.getBlock({ x: b.x + x, y: b.y, z: b.z + z });
      return beside?.typeId === TILT && beside.permutation.getState("kaw:axis") === axis;
    };
    const axis = next(1, 0, "x") || next(-1, 0, "x") ? "x" : next(0, 1, "z") || next(0, -1, "z") ? "z" : Math.abs(Math.sin((player?.getRotation().y ?? 0) * Math.PI / 180)) > 0.7 ? "x" : "z";
    event.permutationToPlace = event.permutationToPlace.withState("kaw:axis", axis);
  },
});
every(100, () => everyone().length && newDay(), "Turnier: neuer Tag");
