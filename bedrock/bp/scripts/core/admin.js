// Werkzeuge für Spielleiter: ein Eintrag im Hauptmenü, den nur sieht, wer im Kreativmodus spielt (Wunsch des Nutzers: Beim Überleben soll er nicht stören); dazu
// der Befehl /kingdomsatwar:kaw. Jedes Thema meldet hier an, was man zum Ausprobieren und Aushelfen braucht:
//   adminEntry({ order: 30, text: t("kaw.ereignisse.admin"), run: player => … })
import { CommandPermissionLevel, GameMode } from "@minecraft/server";
import { command } from "./components.js";
import { menuEntry } from "./hub.js";
import { list } from "./menu.js";
import { t, tell } from "./text.js";
import { soon } from "./time.js";

const tools = [];
export function adminEntry(entry) {
  tools.push(entry);
  tools.sort((a, b) => (a.order ?? 100) - (b.order ?? 100));
}

export const mayAdmin = player => player.getGameMode() === GameMode.Creative;
/** Leitet er diese Welt (Gastgeber, Besitzer des Realms, Spielleiter eines Servers)? Er darf Einstellungen ändern, die für alle gelten – in jedem Spielmodus. */
export const leads = player => player.commandPermissionLevel >= CommandPermissionLevel.GameDirectors;

export const openAdmin = player => list(player, {
  title: t("kaw.hub.admin"), body: t("kaw.hub.admin.body"),
  entries: tools.filter(tool => !tool.show || tool.show(player)).map(({ text, icon, run }) => ({ text: typeof text === "function" ? text(player) : text, icon, run })),
});

menuEntry({ order: 950, text: t("kaw.hub.admin"), icon: "textures/kaw/item/command_baton", show: mayAdmin, run: openAdmin });

command({ name: "kingdomsatwar:kaw", description: "Spielleiter / Game master (Kingdoms at War)", permissionLevel: CommandPermissionLevel.Any, cheatsRequired: false }, origin => {
  const player = origin.sourceEntity;
  if (player?.typeId !== "minecraft:player") return;
  soon(() => (mayAdmin(player) ? openAdmin(player) : tell(player, t("kaw.hub.admin.no"))));
});
