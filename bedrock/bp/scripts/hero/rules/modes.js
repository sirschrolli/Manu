// Die Art der Welt (rules/WorldModes der Java-Mod). Dort wählt man sie beim Erstellen; hier fragt die Welt den Ersten, der sie betritt: Standard,
// Hardcore oder Vampir. Danach steht sie fest. (Kreativ ist auch in Bedrock eine Einstellung der Welt, und wer sie schon als Hardcore-Welt des Spiels
// anlegt, wird nicht mehr gefragt.)
//
//   on("world_ready", ({ mode, hardcore, vampire }) => …)     bei jedem Laden und gleich nach der Wahl       ask("world_mode")   dasselbe zum Nachfragen
//   emit("world_mode", { mode: "vampire" })                   stellt sie um (Spielleiter, Proben)
import { GameMode, system, world } from "@minecraft/server";
import { adminEntry } from "../../core/admin.js";
import { answer, emit, on } from "../../core/bus.js";
import { confirm, list } from "../../core/menu.js";
import { book } from "../../core/store.js";
import { join, lines, t, tell, title } from "../../core/text.js";
import { guard, later, report } from "../../core/time.js";
import { isPlayer } from "../foes.js";
import { sound } from "../light.js";
import { hero, saveNow } from "../state.js";

const MODES = { standard: "textures/kaw/gui/hero/emblem", hardcore: "textures/kaw/gui/hero/hud/hearts_0_20", vampire: "textures/kaw/gui/vampire/emblem" };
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
world.afterEvents.worldLoad.subscribe(guard("Art der Welt", () => worldMode() && emit("world_ready", facts())));

// ------------------------------------------------------------------------------------------------ Die Wahl
async function choose(player) {
  const mode = await list(player, {
    title: t("kaw.mode.title"), body: lines(t("kaw.mode.body"), "", join("§7", t("kaw.mode.fixed"))),
    entries: Object.entries(MODES).map(([name, icon]) => ({ text: join("§l", t(`kaw.mode.${name}`)), info: join("§8", t(`kaw.mode.${name}.short`)), icon, run: () => name })),
  });
  if (!mode) return undefined;
  const sure = await confirm(player, { title: t(`kaw.mode.${mode}`), body: lines(t(`kaw.mode.${mode}.long`), "", join("§7", t("kaw.mode.fixed"))), yes: t("kaw.mode.yes"), no: t("kaw.mode.no") });
  return sure ? mode : choose(player);
}
let asking = false;
async function begin(player) {
  if (worldMode() || asking || !player.isValid) return;
  asking = true;
  try {
    for (let i = 0; i < 3 && player.isValid && !worldMode(); i++) {
      const mode = await choose(player);
      if (mode && !worldMode()) {
        fix(mode);
        sound(player.dimension, "block.beacon.activate", player.location, { volume: 0.8, pitch: mode === "standard" ? 1.2 : 0.7 });
      } else if (!mode) await system.waitTicks(60);
    }
    // Wer dreimal zumacht, will nicht wählen: Dann ist es eine gewöhnliche Welt
    if (player.isValid && !worldMode()) fix("standard");
  } finally {
    asking = false;
  }
}
world.afterEvents.playerSpawn.subscribe(({ player, initialSpawn }) => {
  if (initialSpawn && !worldMode()) later(60, () => begin(player).catch(error => report("Art der Welt", error)), "Art der Welt");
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
