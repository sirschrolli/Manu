// Gesetzlose: Banditen und Piraten werfen aus ein paar Schritten ein Messer, Piraten rufen einander herbei, und ein Bandit, den ein Spieler fast
// besiegt hat, wirft oft die Waffe weg und kniet nieder. Wer ihn dann noch erschlägt, verliert Ansehen; nach zwei Minuten macht er sich davon.
import { world } from "@minecraft/server";
import { pose } from "../../core/body.js";
import { emit } from "../../core/bus.js";
import { health } from "../../core/combat.js";
import { onDamage } from "../../core/damage.js";
import { all, kind } from "../../core/kinds.js";
import { actionbar, t } from "../../core/text.js";
import { guard, soon } from "../../core/time.js";
import { chance, dist, rand, yawTo } from "../../core/vec.js";
import { beast, fightOf } from "../fight.js";
import { foeOf, forget, remember } from "../foes.js";
import { dust, snd } from "../fx.js";
import { pace } from "../pace.js";
import { gravity, shoot } from "../shots.js";
import { middle } from "../strike.js";

const BANDITS = ["kingdomsatwar:bandit", "kingdomsatwar:bandit_archer"], PIRATE = "kingdomsatwar:pirate";

const knife = {
  windup: 3, recover: 5, root: false, cooldown: [82, 80], first: () => rand(40, 120), reach: [5, 14], sight: true, ready: f => !kneels(f.mob) && chance(0.35),
  act(f) {
    const { mob, target } = f;
    if (!target?.isValid) return false;
    const from = f.beside(0, 0.5, 0.8), to = middle(target), dx = to.x - from.x, dz = to.z - from.z, flat = Math.hypot(dx, dz) || 1, dy = to.y - from.y + flat * 0.06;
    const len = Math.hypot(dx, dy, dz), off = () => rand(-0.035, 0.035);
    shoot(mob, "KNIFE", from, { x: (dx / len + off()) * 1.9, y: (dy / len + off() * 0.6) * 1.9, z: (dz / len + off()) * 1.9 }, 4, { gravity: gravity("KNIFE") });
    snd(mob, "mob.witch.throw", 0.8, rand(0.9, 1.1));
    return false;
  },
};

// ------------------------------------------------------------------------------------------- Ergeben
const YIELDS = "kaw:yields", KNEELS = "kaw:kneels", WOUNDED = 0.3, SHARE = 0.5, SECONDS = 120;
/** Kniet er schon (oder ist er gefangen)? */
export const kneels = mob => mob.getDynamicProperty(KNEELS) !== undefined;
/** Ob dieser aufgibt, ist einmal ausgewürfelt. */
function gives(mob) {
  const known = mob.getDynamicProperty(YIELDS);
  if (known !== undefined) return known;
  const roll = chance(SHARE);
  mob.setDynamicProperty(YIELDS, roll);
  return roll;
}
/** Legt fest, ob einer aufgibt (für Kopfgelder und Proben). */
export const setGives = (mob, yes) => mob.setDynamicProperty(YIELDS, yes);

export function surrender(mob, player) {
  mob.setDynamicProperty(KNEELS, SECONDS);
  mob.triggerEvent("kaw:yield");
  fightOf(mob)?.stop(true);
  forget(mob.id);
  settle(mob);
  mob.runCommand("replaceitem entity @s slot.weapon.mainhand 0 air");
  mob.runCommand("replaceitem entity @s slot.weapon.offhand 0 air");
  if (player) {
    mob.setRotation({ x: 0, y: yawTo(mob.location, player.location) });
    actionbar(player, "§6", t("bounty.kingdomsatwar.surrender", mob.nameTag || { translate: mob.localizationKey }));
  }
  mob.dimension.playSound("armor.equip_chain", mob.location, { volume: 1, pitch: 0.8 });
  emit("surrendered", { entity: mob, player });
}
function settle(mob) {
  pose(mob, "kneel", true);
  pace(mob, "Ergeben", 0);
}

onDamage("Ergeben", 295, hit => {
  const { target, attacker } = hit;
  if (BANDITS.includes(attacker?.typeId) && kneels(attacker)) return void (hit.cancel = true);
  if (!BANDITS.includes(target.typeId) || attacker?.typeId !== "minecraft:player" || hit.cancel || kneels(target)) return;
  const life = health(target);
  if (!life || hit.health - hit.amount > life.effectiveMax * WOUNDED || !gives(target)) return;
  const left = Math.max(2, Math.min(hit.health, hit.health - hit.amount));
  hit.cancel = true;
  soon(() => {
    if (!target.isValid) return;
    health(target)?.setCurrentValue(left);
    surrender(target, attacker.isValid ? attacker : undefined);
  }, "Bandit ergibt sich");
});

kind(BANDITS, {
  every: 20,
  load: mob => kneels(mob) && settle(mob),
  tick(mob) {
    const left = mob.getDynamicProperty(KNEELS);
    if (left === undefined || left < 0) return;                  // frei – oder in Ketten (dann zählt niemand mehr)
    if (left > 0) return void mob.setDynamicProperty(KNEELS, left - 1);
    dust(mob.dimension, middle(mob), 0xb8b8b0, { count: 14, wide: 0.3, high: 0.6, speed: 0.6, rise: 0.4, size: 1.6 });
    mob.remove();
  },
});
world.afterEvents.entityDie.subscribe(guard("Gefangener erschlagen", ({ deadEntity, damageSource }) => {
  if (!BANDITS.includes(deadEntity.typeId) || !deadEntity.isValid || !kneels(deadEntity)) return;
  const player = damageSource.damagingEntity;
  if (player?.typeId !== "minecraft:player") return;
  emit("reputation", { player, amount: -2, reason: "slain_captive" });
  player.sendMessage({ rawtext: [{ text: "§c" }, t("bounty.kingdomsatwar.slain_captive", deadEntity.nameTag || { translate: deadEntity.localizationKey })] });
}));

const foe = f => (kneels(f.mob) ? undefined : foeOf(f.mob, f.range));
beast("kingdomsatwar:bandit", { foe, arts: { knife: { ...knife } } });
beast("kingdomsatwar:bandit_archer", { foe });
beast(PIRATE, {
  arts: { knife: { ...knife } },
  think(f, foe) {
    if (!foe || foe.id === f.data.called) return;
    f.data.called = foe.id;
    for (const mate of all(PIRATE)) if (mate.id !== f.id && mate.dimension.id === f.dimension.id && dist(mate.location, f.mob.location) <= 16) remember(mate, foe);
  },
});
