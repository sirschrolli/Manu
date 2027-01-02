// Woran jemand gestorben ist, wenn Minecraft kein Wort dafür hat (Treibsand, Felskugel, Steinkugel, Verbluten …): Alle lesen es in Grau, dazu die Meldung des
// Spiels, die sich nicht unterdrücken lässt. Wie in Java nennt der Satz den Täter und seine Waffe, wenn sie einen Namen trägt – und wo es keinen Täter gibt,
// den, vor dem er gerade floh.
//
//   hurt(player, 4, undefined, "contact", { death: "dungeon_trap" })      // meldet von selbst, wenn es der letzte Treffer war (combat.js)
//   epitaph(player, "bleeding")                                           // nach eigenem applyDamage
import { system, world } from "@minecraft/server";
import { culprit } from "./combat.js";
import { everyone } from "./everyone.js";
import { entityName, t, tell } from "./text.js";
import { guard } from "./time.js";

/** Todesarten ohne Täter; ihr Satz mit „.player“ nennt, wer ihn zuletzt traf. */
const ALONE = ["bleeding", "divine", "dungeon_collapse", "dungeon_trap", "quagmire", "quicksand", "rolling_boulder", "sunlight"];
/** … und die, deren Satz den Täter braucht. */
const BY = ["ballista_bolt", "battering_ram", "kobold_pinch", "siege_stone"];

/** Spieler -> { by: Name, at: Tick } – wer ihn zuletzt traf, zählt fünf Sekunden */
const foes = new Map(), FRESH = 100;
/** Wie er heißt: sein Name, sonst seine Art (unter manchem Namen steht noch ein Balken). */
export const titled = entity => (entity.typeId === "minecraft:player" ? entity.name : entity.nameTag?.split("\n")[0].replace(/§./g, "").trim() || entityName(entity.typeId));
world.afterEvents.entityHurt.subscribe(guard("Zuletzt getroffen", ({ hurtEntity: player, damageSource }) => {
  const foe = culprit(damageSource);                                        // (wer das Messer warf, nicht das Messer selbst)
  if (foe?.isValid && foe.id !== player.id) foes.set(player.id, { by: titled(foe), at: system.currentTick });
}), { entityTypes: ["minecraft:player"] });
world.afterEvents.playerLeave.subscribe(({ playerId }) => foes.delete(playerId));

/** Steht da und lebt nicht mehr? Nur dann (und nur für Spieler) gibt es etwas zu melden. */
export function epitaph(victim, death, killer) {
  if (!ALONE.includes(death) && !BY.includes(death) || victim?.typeId !== "minecraft:player" || !victim.isValid || victim.getComponent("minecraft:health")?.currentValue > 0) return;
  const own = killer?.isValid ? killer : undefined, foe = foes.get(victim.id), chased = !own && foe && system.currentTick - foe.at < FRESH && death !== "kobold_pinch";
  if (BY.includes(death) && !own && !chased) return;
  const weapon = BY.includes(death) && own?.typeId === "minecraft:player" && own.getComponent("minecraft:equippable")?.getEquipment("Mainhand")?.nameTag;
  const words = chased ? t(`death.attack.kingdomsatwar.${death}.player`, victim.name, foe.by)
    : weapon ? t(`death.attack.kingdomsatwar.${death}.item`, victim.name, titled(own), `[${weapon}]`)
      : BY.includes(death) ? t(`death.attack.kingdomsatwar.${death}`, victim.name, titled(own)) : t(`death.attack.kingdomsatwar.${death}`, victim.name);
  for (const player of everyone()) tell(player, "§7", words);
}
