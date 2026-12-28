// Zähmen ist schwerer (seit Java 1.1: Taming) – für alle zähmbaren Wesen, auch die von Minecraft. Im Mittel braucht es etwa dreimal so viele Versuche wie bis 1.0, bei denen, die sich schon selten
// zähmen ließen, zweimal. Dafür gibt es kein endloses Pech mehr: Das Tier merkt sich die Versuche (am Wesen gespeichert), die Aussicht steigt mit jedem, und spätestens beim Doppelten des Mittels
// gelingt es. Im Kreativmodus gilt überall die alte Aussicht.
//
//   wins(tier, spieler, odds)      ein Versuch; `odds`: Bis 1.0 gelang einer von so vielen. Zahm machen muss es, wer fragt.
//   trusts(tier, spieler, need)    es wäre jetzt so weit – aber erst beim `need`-ten Mal ist es das wirklich (Reittiere, Ozelot)
//   grant(reittier, spieler)       schenkt ihm ein wildes Reittier (auch, wenn er schon oben sitzt)
import { world } from "@minecraft/server";
import { heal, health } from "../core/combat.js";
import { everyone } from "../core/everyone.js";
import { sound } from "../core/fx.js";
import { mountBelow } from "../core/riding.js";
import { actionbar, t } from "../core/text.js";
import { every, guard, later, now } from "../core/time.js";
import { chance, randInt } from "../core/vec.js";
import { feelings, nameOf } from "./bond.js";
import { consume, touch } from "./touch.js";

const COUNT = "kaw:taming";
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
// Wie in Java: Ihr Gemüt beginnt bei null, jeder Ritt hebt es um fünf, Futter auch; je höher es steht, desto eher nehmen sie ihren Reiter hin – und erst beim siebten Mal für immer. (Im Mittel braucht
// ein Pferd so 17 Ritte statt 6.) Bedrock würfelt von sich aus anders: alle sechzig Ticks einmal, und das Gemüt beginnt irgendwo zwischen null und dem Höchsten, viele Pferde nähmen einen gleich beim
// ersten Ritt (gemessen: tests/zaehmen.js). Darum entscheiden wir, ehe das Spiel dazu kommt; fragt es doch einmal, heißt die Antwort nein.
export const RIDES = 7;
const TEMPER = "kaw:temper", STEP = 5;
/** So lange (Ticks) tobt es, bis es sich entscheidet – immer vor dem Wurf des Spiels. */
const RIDE = [18, 50];
/** Das höchste Gemüt (Java: getMaxTemper); die übrigen haben hundert. */
const MOST = { "minecraft:llama": 30, "minecraft:trader_llama": 30, "kingdomsatwar:mammoth": 150, "kingdomsatwar:primeval_elk": 120 };
const most = mount => MOST[mount.typeId] ?? 100;
export const temperOf = mount => Math.min(most(mount), mount.getDynamicProperty(TEMPER) ?? 0);
const cheer = (mount, by) => mount.setDynamicProperty(TEMPER, Math.min(most(mount), temperOf(mount) + by));

const seat = mount => mount.getComponent("minecraft:rideable");
const sits = (mount, rider) => !!seat(mount)?.getRiders().some(one => one.id === rider.id);
/** Noch wild, und durch Reiten zu gewinnen? */
const untamed = mount => mount.hasComponent("minecraft:tamemount") && !mount.hasComponent("minecraft:is_tamed");
const llama = mount => /llama/.test(mount.typeId);

/** Wem gerade ein Script ein Reittier schenkt */
const granted = new Set();
export function grant(mount, player, show = true) {
  granted.add(mount.id);
  later(3, () => granted.delete(mount.id), "Zugeritten");
  for (const key of [COUNT, TEMPER]) mount.setDynamicProperty(key, undefined);
  return mount.getComponent("minecraft:tamemount")?.tameToPlayer(show, player) ?? false;
}
/** Der Ritt ist zu Ende: Nimmt es ihn hin? Sonst steigt es, wirft ihn ab und schnaubt. Wahr, wenn es jetzt ihm gehört. */
export function judge(mount, rider) {
  const likes = randInt(0, most(mount) - 1) < temperOf(mount);
  if (likes && trusts(mount, rider, RIDES)) return grant(mount, rider);
  cheer(mount, STEP);
  if (sits(mount, rider)) seat(mount).ejectRider(rider);
  sound(mount.dimension, llama(mount) ? "mob.llama.angry" : "mob.horse.angry", mount.location, { volume: 0.9 });
  feelings(mount, false);
  return false;
}
/** Spieler -> { id, ends }: auf welchem wilden Reittier er sitzt und wann es sich entscheidet */
const rides = new Map();
every(3, () => {
  for (const player of everyone()) {
    if (!player.isValid) continue;
    const mount = mountBelow(player), ride = rides.get(player.id);
    if (!mount?.isValid || !untamed(mount) || creative(player)) {
      if (ride) rides.delete(player.id);
    } else if (ride?.id !== mount.id) rides.set(player.id, { id: mount.id, ends: now() + randInt(...RIDE) });
    else if (now() >= ride.ends) {
      rides.delete(player.id);
      judge(mount, player);
    }
  }
}, "Zureiten");
world.afterEvents.playerLeave.subscribe(({ playerId }) => rides.delete(playerId));
// (nur ein wirklicher Ritt: Sitzt er nicht oben, schenkt ihm ein Script das Tier)
world.beforeEvents.entityTamed.subscribe(guard("Zureiten", event => {
  const { entity: mount, tamingEntity: rider } = event;
  if (!mount?.isValid || !rider?.isValid || rider.typeId !== "minecraft:player" || granted.has(mount.id) || creative(rider) || !untamed(mount) || !sits(mount, rider)) return;
  event.cancel = true;
}));

/** Futter -> [so viel hebt es ihr Gemüt, so viel Leben gibt es zurück] (Java: handleEating) */
const OATS = { wheat: [3, 2], sugar: [3, 1], hay_block: [0, 20], apple: [3, 3], carrot: [3, 3], golden_carrot: [5, 4], golden_apple: [10, 10], enchanted_golden_apple: [10, 10] };
const FEED = {
  "minecraft:llama": { wheat: [3, 2], hay_block: [6, 10] }, "minecraft:trader_llama": { wheat: [3, 2], hay_block: [6, 10] }, "minecraft:zombie_horse": { red_mushroom: [10, 3] },
  "kingdomsatwar:primeval_elk": { ...OATS, sweet_berries: [4, 2], glow_berries: [4, 2] },
};
const EATS = { "kingdomsatwar:primeval_elk": "entity.primeval_elk.eat", "kingdomsatwar:mammoth": "entity.mammoth.eat" };
const MOUNTS = [...["horse", "donkey", "mule", "llama", "trader_llama", "zombie_horse"].map(name => `minecraft:${name}`), ...["mammoth", "primeval_elk", "warhorse"].map(name => `kingdomsatwar:${name}`)];
const meal = (mount, item) => (item?.typeId.startsWith("minecraft:") ? (FEED[mount.typeId] ?? OATS)[item.typeId.slice(10)] : undefined);
const hurtNow = mount => (life => !!life && life.currentValue < life.effectiveMax)(health(mount));
/** Will es davon etwas – solange es wild ist? (Was zahm oder jung ist, füttert das Spiel.) */
const wants = (mount, item) => {
  const [good, points] = meal(mount, item) ?? [0, 0];
  return untamed(mount) && !mount.hasComponent("minecraft:is_baby") && (good > 0 && temperOf(mount) < most(mount) || points > 0 && hurtNow(mount));
};
export function graze(mount, player, item) {
  if (!wants(mount, item)) return false;
  const [good, points] = meal(mount, item);
  consume(player);
  cheer(mount, good);
  if (hurtNow(mount)) heal(mount, points, { plain: true });
  sound(mount.dimension, EATS[mount.typeId] ?? (llama(mount) ? "mob.llama.eat" : "mob.horse.eat"), mount.location, { volume: 0.9 });
  return true;
}
touch(MOUNTS, [{
  name: "feed", when: ({ entity, player, item }) => !creative(player) && wants(entity, item),
  run: ({ entity, player, item }) => graze(entity, player, item),
}]);
