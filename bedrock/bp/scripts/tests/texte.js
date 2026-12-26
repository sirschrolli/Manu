// Texte: derselbe Satz für Maus, Controller und Finger („Rechtsklick“, „LT/L2“, „antippen“), „1 Soldat folgt dir“ – und jeden davon gibt es in der Sprachdatei.
import { pretendDevice } from "../core/device.js";
import { answers, clearAnswers, confirm, form, list, watchWindows } from "../core/menu.js";
import { actionbar, join, suited, t, tell, title, watchTexts } from "../core/text.js";
import { KEYS } from "../data/keys.js";
import { DEVICES, ONES } from "../data/wording.js";
import { probe } from "./lib/probe.js";

const PC = "KeyboardAndMouse", PAD = "Gamepad", FINGER = "Touch", HINT = "kaw.begleiter.hint", BUILD = "gui.kingdomsatwar.town.build.hint", BACK = "kaw.town.stall.back";

probe("Texte: Gerät und Einzahl", async ({ ok, equal, player, wait }) => {
  equal([...ONES].filter(key => !KEYS.has(key) || !KEYS.has(`${key}.one`)), [], "jeden Text für genau eins gibt es");
  equal([...DEVICES].filter(key => !KEYS.has(key) || !KEYS.has(`${key}.maus`) || !KEYS.has(`${key}.pad`)), [], "jeden Text für Maus und Controller gibt es");
  ok(DEVICES.size > 60 && ONES.size > 80, `${DEVICES.size} Texte je Gerät, ${ONES.size} für genau eins`);

  const said = (key, ...values) => t(key, ...values).translate.replace(key, "");
  const FOLLOW = "message.kingdomsatwar.command.follow";
  equal([said(FOLLOW, 1), said(FOLLOW, 2), said(FOLLOW, 0), said(FOLLOW, "1"), said(FOLLOW, 11)], [".one", "", "", ".one", ""], "1 Soldat folgt dir, 2 Soldaten folgen dir");
  equal([said("group.kingdomsatwar.troops.received", "Anna", 1), said("group.kingdomsatwar.troops.received", "Anna", 3)], [".one", ""], "es zählt die erste Zahl, kein Name");
  equal([said("hud.kingdomsatwar.hero.points", 1), said("hud.kingdomsatwar.hero.points", 5)], [".one", ""], "1 Punkt frei, 5 Punkte frei");
  equal([said("gui.kingdomsatwar.group.away", 1), said("kaw.begleiter.hint")], [".one", ""], "1 Block entfernt; ohne Werte bleibt alles, wie es ist");

  const { me } = await player(), read = [], seen = [];
  watchTexts((who, kind, text, more) => who.id === me.id && read.push(JSON.stringify([kind, text, more])));
  watchWindows((who, window) => who.id === me.id && seen.push(JSON.stringify(window)));
  try {
    for (const [device, ending] of [[PC, ".maus"], [PAD, ".pad"], [FINGER, ""]]) {
      pretendDevice(me, device);
      const says = (text, key) => text.includes(`"${key}${ending}"`) && (ending === "" || !text.includes(`"${key}"`));
      read.length = seen.length = 0;
      const nested = suited(me, join("§7", t("message.kingdomsatwar.dungeon.brittle", t(HINT)), { rawtext: [t(HINT)] }));
      ok(says(JSON.stringify(nested), HINT) && JSON.stringify(nested).split(HINT).length === 3, `${device}: auch tief im Satz (${JSON.stringify(nested)})`);
      tell(me, "§7", t(HINT));
      title(me, t("message.kingdomsatwar.town.founded", "Neuheim"), t(HINT), { stay: 5, loud: true });
      await wait(25);
      actionbar(me, "§7", t(HINT));
      const mine = read.filter(line => line.includes(HINT));                          // (dazwischen redet vielleicht jemand anders)
      ok(mine.length === 3 && mine.every(line => says(line, HINT)) && says(mine[1], "message.kingdomsatwar.town.founded"), `${device}: Chat, Titel und Zeile (${mine.join(" ")})`);
      answers(me, [0, true, [true]]);
      await list(me, { title: t("kaw.town.settings"), body: t(BUILD), entries: [{ text: t("kaw.town.stall.close"), run: () => true }, { text: t("kaw.war.command.follow"), info: t(BACK), run: () => true }, { header: t(HINT) }] });
      await confirm(me, { title: t("kaw.town.settings"), body: t(BUILD), yes: t("gui.yes"), no: t("gui.no") });
      await form(me, { title: t("kaw.town.settings"), fields: [{ type: "toggle", label: t("kaw.hero.settings.pat"), value: true }] });
      ok(seen.length === 3 && says(seen[0], BUILD) && says(seen[0], BACK) && says(seen[0], HINT) && says(seen[1], BUILD) && says(seen[2], "kaw.hero.settings.pat"), `${device}: Liste, Ja/Nein und Formular (${seen.join(" ").slice(0, 900)})`);
    }
  } finally {
    watchTexts(undefined);
    watchWindows(undefined);
    pretendDevice(me);
    clearAnswers();
  }
});
