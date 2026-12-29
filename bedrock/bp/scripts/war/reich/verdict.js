// Das Fenster mit dem Urteil (Java: client/army/VerdictScreen): links kniet der besiegte Herrscher, darunter hängt sein Wappen; rechts drei Karten – begnadigen, absetzen, gefangen
// nehmen –, auf jeder steht, was daraus wird. Gemalt in tools/kaw/boards_court.py; was geschieht, steht in dynasty.js.
import { board } from "../../core/board.js";
import { join, t } from "../../core/text.js";
import { fullName } from "../realm/realms.js";

export function showVerdict(player, lord, { name, realm, cards }) {
  const slots = { figur: { icon: `textures/kaw/gui/bogen/figur/herrscher_${lord.look().id()}` }, wappen: { icon: realm.icon }, wer: join("§l", name), reich: fullName(realm) };
  cards.forEach(({ id, name: heading, text, run }) => Object.assign(slots, { [`tun_${id}`]: { text: " ", run }, [`name_${id}`]: join("§l", heading), [`text_${id}`]: text }));
  return board(player, "urteil", { title: t("gui.kingdomsatwar.verdict.title"), slots });
}
