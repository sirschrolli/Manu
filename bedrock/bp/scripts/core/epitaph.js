// Woran jemand gestorben ist, wenn Minecraft kein Wort dafür hat (Treibsand, Felskugel, Steinkugel, Verbluten …): Alle lesen es in Grau, dazu die Meldung des
// Spiels, die sich nicht unterdrücken lässt.
//
//   hurt(player, 4, undefined, "contact", { death: "dungeon_trap" })      // meldet von selbst, wenn es der letzte Treffer war (combat.js)
//   epitaph(player, "bleeding")                                           // nach eigenem applyDamage
import { everyone } from "./everyone.js";
import { entityName, t, tell } from "./text.js";

/** Todesart -> Text; „by“: Er nennt den Täter und erscheint nur, wenn es einen gibt. */
const WORDS = {
  bleeding: { text: "death.attack.kingdomsatwar.bleeding" }, divine: { text: "death.attack.kingdomsatwar.divine" }, dungeon_collapse: { text: "death.attack.kingdomsatwar.dungeon_collapse" },
  dungeon_trap: { text: "death.attack.kingdomsatwar.dungeon_trap" }, quagmire: { text: "death.attack.kingdomsatwar.quagmire" }, quicksand: { text: "death.attack.kingdomsatwar.quicksand" },
  rolling_boulder: { text: "death.attack.kingdomsatwar.rolling_boulder" }, sunlight: { text: "death.attack.kingdomsatwar.sunlight" },
  ballista_bolt: { text: "death.attack.kingdomsatwar.ballista_bolt", by: true }, battering_ram: { text: "death.attack.kingdomsatwar.battering_ram", by: true },
  kobold_pinch: { text: "death.attack.kingdomsatwar.kobold_pinch", by: true }, siege_stone: { text: "death.attack.kingdomsatwar.siege_stone", by: true },
};

/** Steht da und lebt nicht mehr? Nur dann (und nur für Spieler) gibt es etwas zu melden. */
export function epitaph(victim, death, killer) {
  const words = WORDS[death];
  if (!words || victim?.typeId !== "minecraft:player" || !victim.isValid || victim.getComponent("minecraft:health")?.currentValue > 0 || words.by && !killer?.isValid) return;
  const names = [victim.name];
  if (words.by) names.push(killer.typeId === "minecraft:player" ? killer.name : entityName(killer.typeId));
  for (const player of everyone()) tell(player, "§7", t(words.text, ...names));
}
