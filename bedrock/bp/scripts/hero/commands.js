// Befehle: `/kingdomsatwar:held` öffnet das Fenster des Helden (jeder); alles andere nur für Operatoren – zum Ausprobieren und Aushelfen.
//   /kingdomsatwar:held_xp <Menge> [Spieler]      Heldenerfahrung dazu (auch negativ)      /kingdomsatwar:held_stufe <Stufe> [Spieler]
//   /kingdomsatwar:held_neu [Spieler]             fängt von vorn an (Biome und Kristalle bleiben)
import { CommandPermissionLevel, CustomCommandParamType, CustomCommandStatus } from "@minecraft/server";
import { command } from "../core/components.js";
import { t } from "../core/text.js";
import { soon } from "../core/time.js";
import { setXp } from "./level.js";
import { openHero } from "./menu_window.js";
import { number } from "./format.js";
import { refresh } from "./powers.js";
import { hero, levelFor, save, total } from "./state.js";
import { unspent } from "./tree.js";

const TEXTS = {
  hero: "Fenster des Helden / Hero window", held_xp: "Heldenerfahrung dazu / Add hero experience", held_stufe: "Heldenstufe setzen / Set hero level", held_neu: "Von vorn anfangen / Start over",
};
const text = key => TEXTS[key];
const self = origin => (origin.sourceEntity?.typeId === "minecraft:player" ? [origin.sourceEntity] : []);

command({ name: "kingdomsatwar:held", description: text("hero"), permissionLevel: CommandPermissionLevel.Any, cheatsRequired: false }, origin => {
  const [player] = self(origin);
  if (!player) return { status: CustomCommandStatus.Failure };
  soon(() => openHero(player), "Fenster des Helden");
  return { status: CustomCommandStatus.Success };
});

/** Ein Befehl mit einer Zahl und, wenn man will, für andere Spieler. */
function change(name, parameter, run) {
  command({
    name: `kingdomsatwar:${name}`, description: text(name), permissionLevel: CommandPermissionLevel.GameDirectors, cheatsRequired: false,
    mandatoryParameters: parameter ? [{ name: parameter, type: CustomCommandParamType.Integer }] : [],
    optionalParameters: [{ name: "spieler", type: CustomCommandParamType.PlayerSelector }],
  }, (origin, ...args) => {
    const value = parameter ? args.shift() : 0, players = args[0]?.length ? args[0] : self(origin);
    if (!players.length) return { status: CustomCommandStatus.Failure };
    soon(() => {
      for (const player of players) {
        run(player, value);
        const data = hero(player), level = levelFor(data.xp);
        player.sendMessage(t("kaw.command.hero.status", player.name, level, number(data.xp), number(total(level + 1)), unspent(data)));
      }
    }, name);
    return { status: CustomCommandStatus.Success };
  });
}
change("held_xp", "menge", (player, value) => setXp(player, hero(player).xp + value));
change("held_stufe", "stufe", (player, value) => setXp(player, total(value)));
change("held_neu", undefined, player => {
  Object.assign(hero(player), { xp: 0, skills: {} });
  save(player);
  setXp(player, 0);
  refresh(player);
});
