// Die Art der Welt (rules/WorldModes der Java-Mod). Dort wählt man sie beim Erstellen; hier fragt die Welt den Ersten, der sie betritt: Standard,
// Hardcore oder Vampir. Danach steht sie fest. (Kreativ ist auch in Bedrock eine Einstellung der Welt, und wer sie schon als Hardcore-Welt des Spiels
// anlegt, wird nicht mehr gefragt.)
//
//   on("world_ready", ({ mode, hardcore, vampire }) => …)     bei jedem Laden und gleich nach der Wahl       ask("world_mode")   dasselbe zum Nachfragen
//   emit("world_mode", { mode: "vampire" })                   stellt sie um (Spielleiter, Proben)
import { GameMode, system, world } from "@minecraft/server";
import { adminEntry } from "../../core/admin.js";
import { answer, emit, on } from "../../core/bus.js";
import { everyone } from "../../core/everyone.js";
import { confirm, engage, list } from "../../core/menu.js";
import { book } from "../../core/store.js";
import { join, lines, t, tell, title } from "../../core/text.js";
import { guard, later, report } from "../../core/time.js";
import { isPlayer } from "../foes.js";
import { sound } from "../light.js";
import { hero, saveNow } from "../state.js";

const MODES = { standard: "textures/kaw/gui/hero/emblem", hardcore: "textures/kaw/gui/hero/heart", vampire: "textures/kaw/gui/vampire/emblem" };
const chosen = book("kaw:world", () => ({ mode: "" }));
/** "standard", "hardcore", "vampire" – oder nichts, solange niemand gewählt hat. */
export const worldMode = () => (world.isHardcore ? "hardcore" : chosen.data.mode);
const facts = () => ({ mode: worldMode(), hardcore: worldMode() === "hardcore", vampire: worldMode() === "vampire" });
answer("world_mode", () => (worldMode() ? facts() : undefined));

function fix(mode) {
  if (!(mode in MODES)) return;
  chosen.data.mode = mode;
  chosen.now();
  emit("world_ready", facts());
}
on("world_mode", ({ mode }) => fix(mode));
/** Nur für Proben: als hätte noch niemand gewählt. */
export const forgetMode = () => void (chosen.data.mode = "");
world.afterEvents.worldLoad.subscribe(guard("Art der Welt", () => worldMode() && emit("world_ready", facts())));

// ------------------------------------------------------------------------------------------------ Die Wahl
async function choose(player) {
  const mode = await list(player, {
    title: t("kaw.mode.title"), body: lines(t("kaw.mode.body"), "", join("§7", t("kaw.mode.fixed"))),
    cards: true, entries: Object.entries(MODES).map(([name, icon]) => ({ text: join("§l", t(`kaw.mode.${name}`), "§r"), info: join("§8", t(`kaw.mode.${name}.short`)), icon, card: `textures/kaw/gui/karten/art_${name}`, run: () => name })),
  });
  if (!mode) return undefined;
  const sure = await confirm(player, { title: t(`kaw.mode.${mode}`), body: lines(t(`kaw.mode.${mode}.long`), "", join("§7", t("kaw.mode.fixed"))), yes: t("kaw.mode.yes"), no: t("kaw.mode.no") });
  return sure ? mode : choose(player);
}
/** So oft darf er das Fenster wegtippen, ehe es eine gewöhnliche Welt wird. (Ein Fenster, das nie zu sehen war, zählt nicht: Es versucht es selbst
 *  gut 280 Ticks lang – beim Laden, oder wenn der Chat offen ist.) */
const CHANCES = 4, UNSEEN = 280;
let asking = false;
export async function begin(player) {
  if (worldMode() || asking || !player.isValid) return;
  asking = true;
  engage(player, true);                                // solange wartet „allein oder gemeinsam?“ (story/start.js), und der Erzähler schweigt
  try {
    for (let away = 0; away < CHANCES && player.isValid && !worldMode();) {
      const since = system.currentTick, mode = await choose(player);
      if (mode && !worldMode()) {
        fix(mode);
        sound(player.dimension, "block.beacon.activate", player.location, { volume: 0.8, pitch: mode === "standard" ? 1.2 : 0.7 });
      } else if (!mode) {
        if (system.currentTick - since < UNSEEN) away++;
        await system.waitTicks(20);
      }
    }
    if (player.isValid && !worldMode()) fix("standard");
  } finally {
    asking = false;
    engage(player, false);
  }
  // Er ging, ohne zu wählen: Dann entscheidet der Nächste
  const next = worldMode() ? undefined : everyone().find(other => other.isValid && other !== player);
  if (next) await begin(next);
}
// Früh genug, dass die Frage nach der Art der Welt vor allen anderen kommt
world.afterEvents.playerSpawn.subscribe(({ player, initialSpawn }) => {
  if (initialSpawn && !worldMode()) later(5, () => begin(player).catch(error => report("Art der Welt", error)), "Art der Welt");
});
adminEntry({ order: 35, text: t("kaw.admin.mode"), icon: MODES.standard, run: async player => {
  const mode = world.isHardcore ? undefined : await choose(player);
  if (mode) fix(mode);
  if (worldMode()) tell(player, "§7", t("kaw.admin.mode.now", t(`kaw.mode.${worldMode()}`)));
} });

// ------------------------------------------------------------------------------------------------ Hardcore: nur ein Leben
/** `data.fallen`: Er ist in einer Hardcore-Welt gestorben und sieht nur noch zu. (In einer Hardcore-Welt des Spiels regelt es das Spiel.) */
world.afterEvents.entityDie.subscribe(guard("Hardcore", ({ deadEntity: player }) => {
  if (!isPlayer(player) || !player.isValid || worldMode() !== "hardcore" || world.isHardcore) return;
  hero(player).fallen = true;
  saveNow(player);
}));
world.afterEvents.playerSpawn.subscribe(guard("Hardcore", ({ player, initialSpawn }) => {
  const data = hero(player);
  if (!data.fallen) return;
  if (worldMode() !== "hardcore") {                    // ein Spielleiter hat die Welt umgestellt
    data.fallen = false;
    saveNow(player);
    if (player.getGameMode() === GameMode.Spectator) player.setGameMode(GameMode.Survival);
    return;
  }
  if (player.getGameMode() !== GameMode.Spectator) player.setGameMode(GameMode.Spectator);
  if (initialSpawn) return;
  later(20, () => {
    if (!player.isValid) return;
    title(player, join("§4", t("kaw.mode.fallen")), join("§7", t("kaw.mode.fallen.sub")), { stay: 100 });
    tell(player, "§7", t("kaw.mode.fallen.text"));
  }, "Hardcore");
}));
