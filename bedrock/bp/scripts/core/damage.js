// Ein einziger Weg für allen Schaden: Talente, Waffen, Rüstungen, Zubehör, Flüche und Bosse melden hier an, was sie daran ändern.
//
//   onDamage("fürst-siegel", 50, hit => { if (hit.attacker?.typeId === "minecraft:player") hit.amount *= 1.2; });
//   afterDamage("dornen", hit => { … });
//
// `hit`: { target, attacker, projectile, cause, amount, cancel, weapon (Gegenstand in der Haupthand des Angreifers), melee, now (Tick),
//          scripted (kam über `hurt` in core/combat.js: eine Fähigkeit oder ein Talent, kein Hieb des Spielers),
//          quiet (über `hurt(…, { quiet: true })`: ein Funke, ein Dorn, ein Rundschlag – der löst selbst nichts mehr aus) }.
// `hit.health`: das Leben des Ziels VOR dem Treffer. Nie selbst nachsehen: In `onDamage` hat das Spiel den Schaden dort schon abgezogen (bei hundert
// Leben und zehn Schaden steht da neunzig, bei tödlichem sogar weniger als null). Tödlich ist ein Treffer also mit `hit.amount >= hit.health`.
// Reihenfolge: kleine Zahl zuerst. 0–99 Zuschläge des Angreifers, 100–199 Schutz des Ziels, 200–299 Obergrenzen, Unverwundbarkeit, Trefferfenster.
import { system, world } from "@minecraft/server";
import { DAMAGE } from "../data/shots.js";
import { armorLets, armorPoints } from "./armor.js";
import { alive, culprit, hurt, isQuiet, isScripted } from "./combat.js";
import { report } from "./time.js";

const before = [];
const after = [];
/** Treffer dieses Ticks, die ein Script austeilte: Das Spiel meldet sie erst später als geschehen, dann ist der Vermerk aus core/combat.js schon weg. */
let marks = [];
const markOf = source => `${source.hurtEntity.id}|${source.damageSource.damagingEntity?.id}|${source.damageSource.cause}`;

export function onDamage(name, order, fn) {
  before.push({ name, order, fn });
  before.sort((a, b) => a.order - b.order);
}

export function afterDamage(name, fn) {
  after.push({ name, fn });
}

function hitOf(event) {
  const source = event.damageSource;
  const attacker = culprit(source);
  let weapon;
  return {
    target: event.hurtEntity,
    attacker,
    projectile: source.damagingProjectile?.isValid ? source.damagingProjectile : undefined,
    cause: source.cause,
    amount: event.damage,
    cancel: false,
    melee: source.cause === "entityAttack" && !!attacker,
    scripted: false,
    quiet: false,
    now: system.currentTick,
    get health() {
      const life = event.hurtEntity.getComponent("minecraft:health");
      return life ? life.currentValue + event.damage : 0;
    },
    get weapon() {
      weapon ??= attacker?.getComponent("minecraft:equippable")?.getEquipment("Mainhand") ?? null;
      return weapon ?? undefined;
    },
  };
}

/**
 * Eigene Geschosse gelten dem Spiel selbst als Angreifer: Es gäbe keine Erfahrung, keine Beute für den Spieler und keinen Zorn auf ihn. Darum trifft
 * ihr Schaden erst im nächsten Tick, dann aber im Namen dessen, der sie geworfen hat.
 */
function inHisName(event) {
  const { damagingEntity: shot, damagingProjectile: projectile } = event.damageSource, target = event.hurtEntity;
  if (!shot?.isValid || !projectile?.isValid || shot.id !== projectile.id) return false;
  const owner = projectile.getComponent("minecraft:projectile")?.owner;
  if (!owner?.isValid || owner.typeId !== "minecraft:player") return false;
  event.cancel = true;
  if (owner.id === target.id) return true;
  const raw = DAMAGE[projectile.typeId] ?? event.damage / armorLets(armorPoints(target));
  system.run(() => {
    if (!alive(target) || !owner.isValid) return;
    if (projectile.isValid) target.applyDamage(raw, { damagingEntity: owner, damagingProjectile: projectile });
    else hurt(target, raw, owner);
  });
  return true;
}

world.beforeEvents.entityHurt.subscribe(event => {
  // „/kill“ und `kill()` gelten immer: Kein Schutz und kein halbes Herz darf dazwischenkommen, sonst überlebte einer mit 41 von 40 Punkten seinen Tod
  if (!event.hurtEntity?.isValid || event.damageSource.cause === "selfDestruct" || inHisName(event) || !before.length) return;
  const hit = hitOf(event);
  hit.scripted = isScripted();
  hit.quiet = isQuiet();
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
  if (hit.scripted) marks.push({ key: markOf(event), tick: hit.now, quiet: hit.quiet });
});

/** Der Vermerk zu diesem Treffer, wenn ihn ein Script austeilte. */
function scriptMark(event) {
  if (!marks.length) return undefined;
  marks = marks.filter(mark => mark.tick >= system.currentTick - 2);
  const key = markOf(event), i = marks.findIndex(mark => mark.key === key);
  return i >= 0 ? marks.splice(i, 1)[0] : undefined;
}

world.afterEvents.entityHurt.subscribe(event => {
  if (!event.hurtEntity?.isValid) return;
  const mark = scriptMark(event);
  if (!after.length) return;
  const hit = hitOf(event);
  hit.scripted = !!mark;
  hit.quiet = !!mark?.quiet;
  for (const { name, fn } of after) {
    try {
      fn(hit);
    } catch (error) {
      report(`nach Schaden ${name}`, error);
    }
  }
});
