// Wie die Fenster bei wem aussehen: gezeichnet in drei Größen oder als Mojangs graue Listen. Kein Gerät sagt uns, wie groß seine Oberfläche gerade ist – darum
// fragt die Mod vor dem ersten Fenster einmal nach und legt dazu Rahmen in den drei Größen auf den Bildschirm. Am Handy sind es von Haus aus die Listen: Dort ist
// die Oberfläche so groß, dass die Zeichnung nicht hineinpasst.
import { plainWay } from "../core/board.js";
import { onTouch } from "../core/device.js";
import { grid, windowLook } from "../core/menu.js";
import { join, para, t, tell } from "../core/text.js";
import { PAGES } from "../data/windows.js";
import { set, setting } from "./settings.js";
import { hero, save } from "./state.js";

const ART = "textures/kaw/gui/fenster/";
export const LOOKS = ["normal", "big", "huge", "plain"];

/** Wer schon gefragt wurde, seit er da ist; und wie oft jemand Fenster nur geschlossen hat, ohne je etwas anzuklicken. */
const asked = new Set(), blind = new Map();

/** Die Frage nach der Größe. Nichts gewählt: Es bleibt, wie es war. */
export function chooseLook(player, done = () => undefined) {
  const cells = [undefined, ...LOOKS.map(name => ({
    text: t(`kaw.hero.windows.${name}`), icon: `${ART}wahl_${name}`, run: () => (set(player, "windows", name), done(player)),
  }))];
  return grid(player, { page: PAGES.size, title: t("kaw.hero.windows"), body: para("kaw.hero.windows.how"), cells });
}

windowLook({
  of: player => (setting(player, "windows") === "plain" ? undefined : setting(player, "windows")),
  async first(player) {
    const { windows, plain, asked: before } = hero(player).settings;
    if (windows || before || plain || asked.has(player.id) || onTouch(player)) return;      // (plain: false schrieb bis 1.0.2 schon das bloße Speichern)
    asked.add(player.id);
    await chooseLook(player);
  },
  used(player) {
    const { settings } = hero(player);
    if (settings.asked) return;
    settings.asked = true;                                                            // er sieht unsere Fenster und kommt damit zurecht
    save(player);
  },
  closed(player) {
    if (hero(player).settings.asked) return;
    const times = (blind.get(player.id) ?? 0) + 1;
    blind.set(player.id, times);
    if (times < 3) return;
    // Dreimal geöffnet und nie etwas angeklickt: Vielleicht zeigt sein Gerät unsere Zeichnung gar nicht. Die Listen von Minecraft gehen immer.
    set(player, "windows", "plain");
    tell(player, "§e", t("kaw.hero.windows.blind"));
  },
});
export const forgetLook = player => (asked.delete(player.id), blind.delete(player.id));

/** Der erste Knopf jedes Fensters mit festen Plätzen. In der Zeichnung hat er keinen Platz; zu sehen ist er nur als Liste, wenn ein Gerät die Zeichnung nicht
 *  kennt (ein älteres Ressourcenpaket) – dann stellt er auf die einfachen Fenster um. */
export const plainly = (player, again) => ({ text: join(t("kaw.hero.plain"), "\n", t("kaw.hero.plain.why")), run: () => (set(player, "windows", "plain"), again()) });
plainWay(plainly);
