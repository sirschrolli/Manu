// Der Eintrag des Vampirs in der Chronik: wie es um ihn steht, der Blutpfad, die Fledermausgestalt.
import { menuEntry } from "../../core/hub.js";
import { list } from "../../core/menu.js";
import { decimal, join, lines, t } from "../../core/text.js";
import { toggle } from "./bat.js";
import { bloodDamage, bloodSpeed } from "./blood.js";
import { openPath, pathLine } from "./path.js";
import { bloodOf, isVampire, MAX_BLOOD, nextExpiry, of, phase, rank, unspent } from "./state.js";

const hud = (name, ...args) => t(`hud.kingdomsatwar.vampire.${name}`, ...args);
const minutes = ticks => `${Math.floor(ticks / 1200)}:${String(Math.floor(ticks / 20) % 60).padStart(2, "0")}`;

export function openVampire(player) {
  const points = bloodOf(player), now = phase(player), own = of(player);
  return list(player, {
    title: join("§4", hud("title")),
    body: lines(
      join("§4", hud("blood", points, MAX_BLOOD)),
      points ? hud("bonus", decimal(bloodDamage(points), 1), decimal(bloodSpeed(points) * 100, 1), 2 * points + 3 * rank(player, "life_drain")) : hud("hungry"),
      ...(points ? [hud("fades", minutes(nextExpiry(player)))] : []),
      join(now === "day" ? "§6" : "§9", hud(now === "none" ? "timeless" : now)),
      join("§4", pathLine(player)), "",
      join("§8", t("gui.kingdomsatwar.character.vampire.keeps")),
    ),
    entries: [
      { text: t("gui.kingdomsatwar.blood_path.title"), info: unspent(player) ? join("§6", t("gui.kingdomsatwar.blood_path.points", unspent(player))) : pathLine(player), icon: "textures/kaw/gui/vampire/emblem", run: () => openPath(player) },
      { text: t(own.bat.on ? "kaw.events.vampire.bat_off" : "kaw.events.vampire.bat_on"), info: t("kaw.events.vampire.bat_info"), icon: "textures/kaw/gui/vampire/bat", run: () => toggle(player) },
    ],
  });
}
menuEntry({ order: 22, text: t("kaw.events.vampire.menu"), icon: "textures/kaw/gui/vampire/emblem", show: isVampire, run: openVampire });
