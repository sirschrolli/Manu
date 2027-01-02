// Die Steckbrieftafel, der Steckbrief in der Hand und das Kerkerbuch, wie sie in Java aussehen (client/bounty/…): drei Blätter an der Holztafel, das große Blatt mit dem Stempel quer über dem Bild,
// das Buch mit seinen Gefangenen. Gemalt in tools/kaw/boards_court.py; die Listen für Finger und einfache Fenster: board.js, jail.js.
import { ART, board, coins } from "../../core/board.js";
import { join, lines, t } from "../../core/text.js";
import { BROKEN, CAMPED, CAPTURED, CLOSED, WAITING, gangName, wayTo } from "./gangs.js";

const W = (key, ...args) => t(`gui.kingdomsatwar.wanted.${key}`, ...args), B = (key, ...args) => t(`gui.kingdomsatwar.wanted_board.${key}`, ...args), G = (key, ...args) => t(`gui.kingdomsatwar.jail.${key}`, ...args);
const portrait = face => `${ART}gesicht/bandit_captain_${face % 3}_gross`;
const STATE = { [WAITING]: "waiting", [CAMPED]: "camped", [BROKEN]: "broken", [CLOSED]: "closed", [CAPTURED]: "captured" }, STAMP = { ...STATE, [WAITING]: "taken", [CAMPED]: "taken" };
const stamp = state => ({ text: W(`stamp.${STAMP[state]}`), look: state === CLOSED ? 2 : 0 });

/** Die Tafel im Dorf: bis zu drei Gesuchte, `take(offer)` nimmt einen Steckbrief ab. */
export function showWanted(player, at, found, take, again) {
  const slots = { keiner: !found.length && B("none") };
  found.slice(0, 3).forEach((offer, i) => {
    const gone = STAMP[offer.state] !== undefined;
    Object.assign(slots, { [`brief${i}`]: { text: gangName(offer), icon: portrait(offer.face) }, [`geld${i}`]: coins(offer.reward), [`weg${i}`]: wayTo(at, offer),
      ...(gone ? { [`stempel${i}`]: stamp(offer.state), [`hinweis${i}`]: W(`stamp.${STAMP[offer.state]}.hint`) } : { [`nehmen${i}`]: { run: () => take(offer) } }) });
  });
  return board(player, "steckbriefe", { title: B("title"), again, slots });
}
/** Der Steckbrief in der Hand; `over`: In der Oberwelt weiß er, wohin es geht. */
export function showPoster(player, wanted, over, again) {
  if (!wanted) return board(player, "steckbrief", { title: W("title"), again, slots: { leer: t("item.kingdomsatwar.wanted_poster.blank") } });
  const done = wanted.state === CLOSED;
  return board(player, "steckbrief", { title: W("title"), again, slots: {
    bild: { icon: portrait(wanted.face) }, name: gangName(wanted), geld: coins(wanted.reward), beute: wanted.loot > 0 && lines(W("loot"), coins(wanted.loot)), lager: over && W("camp", wayTo(player.location, wanted)),
    ort: over && W("coords", Math.floor(wanted.x), Math.floor(wanted.z)), stand: join(done ? "§2" : "", W(`state.${STATE[wanted.state] ?? "unknown"}`)), stempel: wanted.state >= BROKEN && stamp(wanted.state) } });
}

/** Das Kerkerbuch. `held`: [{ name, face (etwa „bandit_archer_2“), since, chief, ransom (undefined: noch kein Angebot), bounty, free(), judge() }] */
export function showLedger(player, held, again) {
  const slots = { titel: G("title"), leer: !held.length && G("empty"), leer_text: !held.length && G("empty.hint") };
  held.slice(0, 6).forEach(({ name, face, since, chief, ransom, bounty, free, judge }, i) => void Object.assign(slots, {
    [`mann${i}`]: { text: name, icon: `${ART}gesicht/${face}` }, [`tage${i}`]: since, [`stempel${i}`]: chief && { text: G("captain") }, [`frei${i}_geld`]: ransom === undefined ? join("§8", G("no_offer")) : coins(ransom), [`gericht${i}_geld`]: coins(bounty),
    [`frei${i}`]: { text: ransom === undefined ? G("ransom.wait") : chief ? lines(G("ransom.hint"), join("§c", G("rules.captain"))) : G("ransom.hint"), run: ransom === undefined ? undefined : free },
    [`gericht${i}`]: { text: G("hand_over.hint"), run: judge },
  }));
  if (held.length <= 3) Object.assign(slots, { ordnung: G("rules"), regeln: lines(...["ransom", "hand_over", "captain"].flatMap(key => [join("§4", G(`rules.${key}.title`), "§r"), G(`rules.${key}`), ""])) });
  return board(player, "kerker", { title: G("title"), again, slots });
}
