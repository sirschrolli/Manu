// Ein einziger Weg für allen Schaden: Talente, Waffen, Rüstungen, Zubehör, Flüche und Bosse melden hier an, was sie daran ändern.
//
//   onDamage("fürst-siegel", 50, hit => { if (hit.attacker?.typeId === "minecraft:player") hit.amount *= 1.2; });
//   afterDamage("dornen", hit => { … });
//
// `hit`: { target, attacker, projectile, cause, amount, cancel, weapon (Gegenstand in der Haupthand des Angreifers), melee, now (Tick) }.
// Reihenfolge: kleine Zahl zuerst. 0–99 Zuschläge des Angreifers, 100–199 Schutz des Ziels, 200–299 Obergrenzen, Unverwundbarkeit, Trefferfenster.
import { system, world } from "@minecraft/server";
import { report } from "./time.js";

const before = [];
const after = [];

export function onDamage(name, order, fn) {
  before.push({ name, order, fn });
  before.sort((a, b) => a.order - b.order);
}

export function afterDamage(name, fn) {
  after.push({ name, fn });
}

function hitOf(event) {
  const source = event.damageSource;
  const attacker = source.damagingEntity?.isValid ? source.damagingEntity : undefined;
  let weapon;
  return {
    target: event.hurtEntity,
    attacker,
    projectile: source.damagingProjectile?.isValid ? source.damagingProjectile : undefined,
    cause: source.cause,
    amount: event.damage,
    cancel: false,
    melee: source.cause === "entityAttack" && !!attacker,
    now: system.currentTick,
    get weapon() {
      weapon ??= attacker?.getComponent("minecraft:equippable")?.getEquipment("Mainhand") ?? null;
      return weapon ?? undefined;
    },
  };
}

world.beforeEvents.entityHurt.subscribe(event => {
  if (!before.length || !event.hurtEntity?.isValid) return;
  const hit = hitOf(event);
  for (const { name, fn } of before) {
    try {
      fn(hit);
    } catch (error) {
      report(`Schaden ${name}`, error);
    }
    if (hit.cancel) {
      event.cancel = true;
      return;
    }
  }
  // Nur Geändertes zurückschreiben: Kurz nach einem Treffer zählt nur, was darüber hinausgeht, und wer da den Wert auch nur bestätigt, verliert ihn ganz
  const amount = Math.max(0, hit.amount);
  if (amount !== event.damage) event.damage = amount;
});

world.afterEvents.entityHurt.subscribe(event => {
  if (!after.length || !event.hurtEntity?.isValid) return;
  const hit = hitOf(event);
  for (const { name, fn } of after) {
    try {
      fn(hit);
    } catch (error) {
      report(`nach Schaden ${name}`, error);
    }
  }
});
