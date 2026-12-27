// Was das Spiel im Trefferfenster eines anderen verschluckt, holen wir nach: den Hieb und den Pfeil eines Spielers, wenn dasselbe Wesen eben erst getroffen wurde. An den Drachen
// zählt er ganz, ebenso der Hieb, mit dem unter Freunden die Kombo wechselt (höchstens alle vier Ticks einer, story/combos.js) – jeder andere wie in Java nur mit seinem Überschuss,
// gleich ob ein Freund, ein Soldat oder eine Flamme vor ihm traf. Warum das nötig ist und wie es hindurchgeht, steht in core/combat.js (`WINDOW`, `shut`, `pierce`); Schaden aus
// Scripts (Zauber, Fähigkeiten) rechnet sich dort von selbst.
import { system, world } from "@minecraft/server";
import { DAMAGE } from "../data/shots.js";
import { ask } from "./bus.js";
import { alive, learn, owes, pierce, shut } from "./combat.js";
import { onDamage } from "./damage.js";
import { guard } from "./time.js";

const isPlayer = entity => entity?.isValid && entity.typeId === "minecraft:player";
/** Hat das Spiel diesen Hieb oder Schuss verschluckt? (Es meldet ihn erst einen Tick später: Da kann das Fenster schon zu sein.) */
const swallowed = (target, player) => owes(target, player) || shut(target, player, system.currentTick - 1);
const held = player => player.getComponent("minecraft:equippable")?.getEquipment("Mainhand");
const stage = (player, id) => (player.getEffect(id)?.amplifier ?? -1) + 1;
/** Wer im Fallen zuschlägt, trifft anderthalbfach – wie im Spiel. */
const falls = player => !player.isOnGround && !player.isInWater && !player.isFlying && !player.isGliding && player.getVelocity().y < -0.05;

/** Bann, Nemesis der Gliederfüßer und Harpune: Das Spiel gibt je Stufe 2,5 dazu, abgerundet – den Rest rechnet craft/gear.js. */
const SLAYERS = [["smite", "undead"], ["bane_of_arthropods", "arthropod"], ["impaling", "aquatic"]];
/** Ein Hieb mit dem, was er in der Hand hält, ohne Stärke und Schwäche. */
function plainBlow(player, target) {
  const stack = held(player), magic = stack?.getComponent("minecraft:enchantable");
  const level = id => magic?.getEnchantment(id)?.level ?? 0;
  let damage = ask("weapon_damage", { player, stack }, 1);
  if (magic?.getEnchantments().length) {
    damage -= (1.25 * level("sharpness")) % 1;                          // auch Schärfe zählt nur in ganzen Punkten
    for (const [id, family] of SLAYERS) if (level(id) && target.matches({ families: [family] })) damage += Math.floor(2.5 * level(id));
  }
  return damage;
}
/** Was das Spiel aus ihm macht: Stärke ist hier mal 1,3 je Stufe und etwas dazu, Schwäche mal 0,8 und etwas weniger (gemessen bis Stufe 256, tests/staerke.js). */
function swollen(damage, player) {
  const strong = 1.3 ** stage(player, "strength"), weak = 0.8 ** stage(player, "weakness");
  return Math.max(0, (damage * strong + (strong - 1) / 0.3) * weak + (weak - 1) / 0.4);
}
/** Was ein Hieb dieses Spielers jetzt ausrichtete, vor der Rüstung des Ziels und ehe jemand etwas dazutut – so, wie das Spiel ihn rechnet (gemessen). */
export const rawBlow = (player, target) => swollen(plainBlow(player, target), player) * (falls(player) ? 1.5 : 1);
/**
 * Stärke und Schwäche wie in Java: drei Punkte je Stufe mehr, vier weniger. Bedrock nimmt mal: Mit Stärke II träfe ein Schwert anderthalbmal so hart wie dort, mit Stärke 10 viermal,
 * mit Stärke 255 mit 10^30 – da fiel jeder Boss auf einen Schlag. Gerechnet wird mit dem Verhältnis beider Hiebe: So bleibt im Treffer, was ihn sonst härter oder milder machte (der
 * Sprung, die Rüstung eines Zombies). Was Scripts austeilen, rechnet selbst (`might` in core/effects.js), und was ein Glied weiterreicht, zählte schon dort. Ein Script kann auch an
 * `hurt` vorbei in seinem Namen Schaden machen (der Tod eines Gefallenen, ein Stups, der nur zornig macht): Was viel härter oder viel milder ist als sein Hieb, bleibt darum, wie es ist.
 */
onDamage("Stärke und Schwäche", 0.5, hit => {
  const { attacker: player, target } = hit, smash = hit.cause === "maceSmash";
  if (!(hit.melee || smash) || hit.scripted || !isPlayer(player)) return;
  const strong = stage(player, "strength"), weak = stage(player, "weakness");
  if (!strong && !weak) return;
  if (smash && Number.isFinite(hit.amount)) {
    // der Sprung mit dem Streitkolben: dieselbe Rechnung auf Hieb und Fallhöhe zusammen, dann anderthalbmal (gemessen, tests/streitkolben.js) – rückwärts gerechnet und neu wie in Java
    const s = 1.3 ** strong, w = 0.8 ** weak, blow = ((hit.amount / 1.5 - (w - 1) / 0.4) / w - (s - 1) / 0.3) / s;
    hit.amount = Math.max(0, blow + 3 * strong - 4 * weak) * 1.5;
    if (!(hit.amount > 0)) hit.cancel = true;
    return;
  }
  const plain = plainBlow(player, target), here = swollen(plain, player), java = Math.max(0, plain + 3 * strong - 4 * weak), share = java / here;
  if (hit.amount < Math.max(0.05, here / 50) || (hit.amount > 2 * here + 2 && hit.amount < 1e7)) return;
  hit.amount = Number.isFinite(hit.amount) && Number.isFinite(share) ? hit.amount * share : java;
  if (!(hit.amount > 0)) hit.cancel = true;
});
world.afterEvents.entityHitEntity.subscribe(guard("Hieb im Fenster eines anderen", ({ damagingEntity: player, hitEntity: target }) => {
  if (!isPlayer(player) || !alive(target) || isPlayer(target)) return;
  if (swallowed(target, player)) pierce(target, rawBlow(player, target), player);
  else if (!falls(player)) learn(target, player, rawBlow(player, target));
}));

const ARROW = "minecraft:arrow", TRIDENT = "minecraft:thrown_trident";
/** Pfeil -> { speed, tick } beim Abschuss: Vom Tempo hängt ab, was er ausrichtet; je Tick verliert er ein Hundertstel. */
const flights = new Map();
world.afterEvents.entitySpawn.subscribe(guard("Pfeil", ({ entity }) => {
  if (!entity.isValid || entity.typeId !== ARROW) return;
  const { x, y, z } = entity.getVelocity();
  flights.set(entity.id, { speed: Math.hypot(x, y, z), tick: system.currentTick });
}));
world.afterEvents.entityRemove.subscribe(({ removedEntityId }) => flights.delete(removedEntityId));
/** Wie schnell dieser Pfeil jetzt noch fliegt (`now`, Blöcke je Tick) und ob er vom voll gespannten Bogen kam (`full`: Dann trifft er zufällig bis zur Hälfte härter). */
export function flight(id) {
  const { speed, tick } = flights.get(id) ?? { speed: 2.5, tick: system.currentTick };
  return { now: speed * 0.99 ** (system.currentTick - tick), full: speed > 2.8 };
}
/** Was ein Geschoss ausrichtet: ein Pfeil je nach Tempo und Bogen, voll gespannt zufällig bis zur Hälfte mehr; die eigenen wie in Java. */
function rawShot(player, { id, typeId }) {
  if (typeId !== ARROW) return typeId === TRIDENT ? 8 : DAMAGE[typeId];
  const { now, full } = flight(id), power = held(player)?.getComponent("minecraft:enchantable")?.getEnchantment("power")?.level ?? 0;
  const whole = Math.ceil(now * (2 + (power ? 0.5 * power + 0.5 : 0)));
  return full ? whole + Math.floor(Math.random() * (whole / 2 + 2)) : whole;
}
world.afterEvents.projectileHitEntity.subscribe(guard("Schuss im Fenster eines anderen", event => {
  const { projectile, source: player } = event, target = event.getEntityHit()?.entity;
  if (!isPlayer(player) || !alive(target) || !projectile?.isValid || !swallowed(target, player)) return;
  const raw = rawShot(player, projectile);
  if (raw) pierce(target, raw, player, "projectile", projectile);
}));
