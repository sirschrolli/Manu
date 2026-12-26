// Ein Hieb zählt an einem Boss, was er in Java zählte. Dort holt man mit dem Schwert zwölfeinhalb Ticks lang aus, und wer früher zuschlägt, trifft schwächer. Bedrock kennt das nicht:
// Hier zählt alle zehn Ticks ein voller Hieb, Schwerter treffen einen Punkt härter und Schärfe wirkt stärker – ein Boss hielt darum mit derselben Lebenskraft nur drei Viertel so lang
// (gemessen, tests/lib/kampf.js). Gemessen wird der Takt an den Treffern, die zählten, nicht an den Klicks: Wer schnell klickt, verliert nichts.
import { system } from "@minecraft/server";
import { SLOW, WEAPONS as OURS } from "../../data/magic.js";
import { WEAPONS as HERE } from "../../data/weapons.js";
import { ask } from "../../core/bus.js";
import { onDamage } from "../../core/damage.js";
import { steps } from "../../core/effects.js";
import { every } from "../../core/time.js";
import { bossOf } from "./define.js";
import { isPlayer } from "./foes.js";

/** Minecrafts eigene Waffen in Java: [Schaden, Ticks bis er voll ausgeholt hat]. */
const row = (kind, ticks, table) => Object.entries(table).map(([metal, damage], i) => [`${metal}_${kind}`, [damage, Array.isArray(ticks) ? ticks[i] : ticks]]);
const JAVA = Object.fromEntries([
  ...row("sword", 12.5, { wooden: 4, golden: 4, stone: 5, copper: 5, iron: 6, diamond: 7, netherite: 8 }),
  ...row("axe", [25, 20, 25, 25, 22.2, 20, 20], { wooden: 7, golden: 7, stone: 9, copper: 9, iron: 9, diamond: 9, netherite: 10 }),
  ...row("pickaxe", 16.7, { wooden: 2, golden: 2, stone: 3, copper: 3, iron: 4, diamond: 5, netherite: 6 }),
  ...row("shovel", 20, { wooden: 2.5, golden: 2.5, stone: 3.5, copper: 3.5, iron: 4.5, diamond: 5.5, netherite: 6.5 }),
  ["trident", [9, 18.2]], ["mace", [6, 33.3]],
]);
/** Weniger lässt auch die schnellste Folge von Hieben nicht übrig: So weit hat in Java ausgeholt, wer sein Schwert alle zehn Ticks führt. */
const LEAST = 0.55;

/** Welcher Teil dieses Hiebs in Java angekommen wäre. `since`: Ticks seit seinem letzten Treffer an diesem Boss. */
export function share(player, stack, since) {
  const id = stack?.typeId, name = id?.replace(/^\w+:/, ""), here = HERE[id] ?? 1, [damage, ticks] = OURS[name] ?? JAVA[name] ?? [here, 5];
  const sharp = stack?.getComponent("minecraft:enchantable")?.getEnchantment("sharpness")?.level ?? 0;
  const more = 3 * steps(player, "strength") - 4 * steps(player, "weakness"), swing = here + Math.floor(1.25 * sharp) + more;
  const java = damage + (sharp ? Math.min(Math.floor(1.25 * sharp), 0.75 * sharp + 0.5) : 0) + more;
  const drawn = SLOW[name] ? 1 : Math.min(1, 0.2 + 0.8 * ((since + 0.5) / ticks) ** 2);      // (die schweren mit einer Fähigkeit rechnet gear/use.js)
  return swing > 0 && java > 0 ? Math.min(1, java / swing) * Math.max(LEAST, drawn) : 1;
}

/** Diese Bosse kennt `bossOf` nicht: die beiden des Spiels und den Wilden Jäger. Den Herrscher eines Reichs meldet war/realm/lordfight.js. */
const OTHERS = new Set(["minecraft:ender_dragon", "minecraft:wither", "kingdomsatwar:wild_huntsman"]);
const mighty = target => bossOf(target)?.state === "fight" || OTHERS.has(target.typeId) || ask("like_boss", { target }, false);

/** „Boss|Spieler“ -> Tick seines letzten Treffers */
const last = new Map();
onDamage("Schlagkraft an Bossen", 209.6, hit => {
  const { attacker: player, target, now } = hit;
  if (!hit.melee || hit.scripted || !isPlayer(player) || !mighty(target)) return;
  const key = `${target.id}|${player.id}`;
  const fixed = target.typeId === "minecraft:ender_dragon" ? Math.min(1, hit.amount) : 0;        // (sein Rumpf nimmt ein Viertel und einen Punkt: Der bleibt, wie er ist)
  hit.amount = (hit.amount - fixed) * share(player, hit.weapon, now - (last.get(key) ?? -99)) + fixed;
  last.set(key, now);
});
every(200, () => {
  for (const [key, tick] of last) if (system.currentTick - tick > 100) last.delete(key);
}, "Schlagtakt vergessen");
