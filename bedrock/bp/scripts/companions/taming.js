// Zähmen ist schwerer (seit Java 1.1: Taming) – für alle zähmbaren Wesen, auch die von Minecraft. Im Mittel braucht es etwa dreimal so viele Versuche wie bis 1.0, bei denen, die sich schon selten
// zähmen ließen, zweimal. Dafür gibt es kein endloses Pech mehr: Das Tier merkt sich die Versuche (am Wesen gespeichert), die Aussicht steigt mit jedem, und spätestens beim Doppelten des Mittels
// gelingt es. Im Kreativmodus gilt überall die alte Aussicht.
//
//   wins(tier, spieler, odds)      ein Versuch; `odds`: Bis 1.0 gelang einer von so vielen. Zahm machen muss es, wer fragt.
//   trusts(tier, spieler, need)    es wäre jetzt so weit – aber erst beim `need`-ten Mal ist es das wirklich (Reittiere, Ozelot)
//
// Reittiere (alles mit `minecraft:tamemount`): Das Spiel würfelt selbst, ob sie ihren Reiter hinnehmen, und fragt vorher (`beforeEvents.entityTamed`). Erst beim siebten Mal darf es sie zahm machen;
// davor werfen sie ihn ab, wie es ein wildes Pferd eben tut.
import { world } from "@minecraft/server";
import { sound } from "../core/fx.js";
import { actionbar, t } from "../core/text.js";
import { guard, soon } from "../core/time.js";
import { chance } from "../core/vec.js";
import { feelings, nameOf } from "./bond.js";

const COUNT = "kaw:taming";
/** So oft muss ein Reittier seinen Reiter von selbst hinnehmen wollen (im Mittel 17 Ritte statt 6). */
export const RIDES = 7;

/** So viele Versuche braucht es im Mittel, wenn es bis 1.0 einer von `odds` war. */
export const mean = odds => (odds <= 4 ? 3 : 2) * odds;
/** Aussicht des Versuchs Nummer `attempt` (ab 1): Sie wächst gleichmäßig, beim Doppelten des Mittels ist es sicher. */
export const share = (attempt, odds) => (attempt >= 2 * mean(odds) ? 1 : Math.PI / 2 * attempt / mean(odds) ** 2);
/** Wie viele vergebliche Versuche dieses Tier schon erlebt hat. */
export const attempts = animal => animal.getDynamicProperty(COUNT) ?? 0;

const creative = player => player.getGameMode() === "Creative";
const say = (player, animal, key, ...more) => actionbar(player, "§e", t(`message.kingdomsatwar.taming.${key}`, nameOf(animal), ...more));

export function wins(animal, player, odds) {
  if (creative(player)) return chance(1 / odds);
  const attempt = attempts(animal) + 1, won = chance(share(attempt, odds));
  animal.setDynamicProperty(COUNT, won ? undefined : attempt);
  const far = attempt / (2 * mean(odds));
  if (!won && far >= 0.25) say(player, animal, far < 0.5 ? "wary" : far < 0.75 ? "warming" : "almost");
  return won;
}
export function trusts(animal, player, need) {
  const trust = attempts(animal) + 1, won = creative(player) || trust >= need;
  animal.setDynamicProperty(COUNT, won ? undefined : trust);
  if (!won) say(player, animal, "trust", trust, need);
  return won;
}

// ------------------------------------------------------------------------------------------- Reittiere
const riders = mount => mount.getComponent("minecraft:rideable")?.getRiders() ?? [];
/** Er nimmt ihn hin, aber noch nicht für immer: Er steigt, wirft ihn ab und schnaubt. */
function throwOff(mount, rider) {
  if (!mount.isValid || !rider.isValid || trusts(mount, rider, RIDES)) return;
  if (riders(mount).some(one => one.id === rider.id)) mount.getComponent("minecraft:rideable").ejectRiders();
  sound(mount.dimension, /llama/.test(mount.typeId) ? "mob.llama.angry" : "mob.horse.angry", mount.location, { volume: 0.9 });
  feelings(mount, false);
}
// (nur ein wirklicher Ritt: Sitzt er nicht oben, schenkt ihm ein Script das Tier)
world.beforeEvents.entityTamed.subscribe(guard("Zureiten", event => {
  const { entity: mount, tamingEntity: rider } = event;
  if (!mount?.isValid || !rider?.isValid || rider.typeId !== "minecraft:player" || !mount.hasComponent("minecraft:tamemount") || creative(rider) || !riders(mount).some(one => one.id === rider.id)) return;
  if (attempts(mount) + 1 >= RIDES) return void soon(() => mount.isValid && mount.setDynamicProperty(COUNT, undefined), "Zugeritten");
  event.cancel = true;
  soon(() => throwOff(mount, rider), "Zureiten");
}));
