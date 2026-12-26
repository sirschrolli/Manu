// Der Todeszähler (rules/DeathCounter der Java-Mod): Jeder Tod jedes Spielers zählt. Alle lesen im Chat „☠ Name – Tod Nr. 3“; der eigene steht in der
// Heldenleiste, die aller im Fenster des Helden und – wie in Java – neben den Namen in der Spielerliste (dort zeigt das Spiel ein Ziel der Anzeigetafel).
import { DisplaySlotId, world } from "@minecraft/server";
import { emit } from "../../core/bus.js";
import { list } from "../../core/menu.js";
import { onJoin } from "../../core/stats.js";
import { book } from "../../core/store.js";
import { join, lines, t } from "../../core/text.js";
import { guard } from "../../core/time.js";
import { isPlayer } from "../foes.js";
import { G } from "../glyphs.js";
import { heroEntry, openHero } from "../menu_window.js";
import { hero, saveNow } from "../state.js";

/** Spieler-Kennung -> { name, n } – auch die, die gerade nicht im Spiel sind */
const everybody = book("kaw:deaths", () => ({}));
const BOARD = "kaw_deaths";
function board() {
  const found = world.scoreboard.getObjective(BOARD) ?? world.scoreboard.addObjective(BOARD, "☠");
  if (!world.scoreboard.getObjectiveAtDisplaySlot(DisplaySlotId.List)) world.scoreboard.setObjectiveAtDisplaySlot(DisplaySlotId.List, { objective: found });
  return found;
}
function write(player) {
  const n = hero(player).deaths, own = everybody.data[player.id];
  if (own?.n !== n || own.name !== player.name) {
    everybody.data[player.id] = { name: player.name, n };
    everybody.touch();
  }
  board().setScore(player, n);
}
onJoin(guard("Todeszähler", write));
world.afterEvents.entityDie.subscribe(guard("Todeszähler", ({ deadEntity: player }) => {
  if (!isPlayer(player) || !player.isValid) return;
  const data = hero(player);
  data.deaths++;
  saveNow(player);
  world.sendMessage(join("§7", t("message.kingdomsatwar.death_counter", player.name, data.deaths)));
  write(player);
  emit("player_died", { player, count: data.deaths });
}));

const openDeaths = player => list(player, {
  title: t("kaw.hero.deaths"),
  body: lines(...Object.values(everybody.data).sort((a, b) => b.n - a.n || a.name.localeCompare(b.name)).slice(0, 60).map(({ name, n }) => join(`§7${G.skull} §f`, String(n), "  §7", name)), ""),
  entries: [{ text: join("§8", t("kaw.hero.back")), icon: "textures/kaw/gui/hero/lock", run: openHero }],
});
heroEntry({ order: 55, text: join("§l", t("kaw.hero.deaths")), icon: "textures/items/bone", run: openDeaths, tile: player => lines(t("kaw.hero.deaths.tile"), `§7${hero(player).deaths}`), info: player => join("§8", t("kaw.hero.deaths.own", hero(player).deaths)) });
