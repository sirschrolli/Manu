// Der Brief der Taube, wie er in Java aussieht (client/pigeon/PigeonScreen): Marke und Siegel, die Fracht, die Frage und je Empfänger eine Karte; ein Klick schickt sie los. Gemalt in
// tools/kaw/boards_misc.py; die Liste für Finger und einfache Fenster: window.js.
import { board } from "../../core/board.js";
import { iconOf } from "../../core/icons.js";
import { lines, t } from "../../core/text.js";

const G = (name, ...args) => t(`gui.kingdomsatwar.pigeon.${name}`, ...args), SPOTS = 8;
/** (Die Haut der anderen kennt ein Fenster hier nicht: Alle tragen denselben Kopf.) */
const FACE = { "@bed": "textures/items/bed_red", "@town": "textures/kaw/item/town_banner" };

/** `stack`: was sie trägt, `choices`: [{ id, name, label, far (undefined: andere Welt) }], `duration(weit)`: wie lange sie fliegt, `pick(wer)`. */
export function showPigeon(player, stack, choices, duration, pick, page = 0) {
  const slots = { fracht: { text: stack?.nameTag || { translate: stack?.localizationKey ?? "item.paper.name" }, icon: iconOf(stack?.typeId ?? "minecraft:paper") } }, last = Math.ceil(choices.length / SPOTS) - 1;
  choices.slice(page * SPOTS, (page + 1) * SPOTS).forEach((to, i) => void Object.assign(slots, {
    [`wer${i}`]: { text: typeof to.name === "string" && to.name.length > 12 ? `${to.name.slice(0, 11)}…` : to.name, icon: FACE[to.id] ?? "textures/ui/icon_steve", run: () => pick(to) },
    [`wer${i}_weg`]: to.far === undefined ? G("elsewhere") : lines(t("kaw.begleiter.post.far", Math.round(to.far)), t("kaw.begleiter.post.time", duration(to.far))),
  }));
  const leaf = to => showPigeon(player, stack, choices, duration, pick, to);
  if (last > 0) Object.assign(slots, { davor: { run: page ? () => leaf(page - 1) : undefined }, danach: { run: page < last ? () => leaf(page + 1) : undefined } });
  return board(player, "taube", { title: G("title"), again: () => leaf(page), slots });
}
