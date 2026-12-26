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
// Schlagen mehrere Spieler zugleich zu, hat jeder sein eigenes Trefferfenster (`shut` in core/combat.js); `cause` nennt dann, wofür der Treffer steht.
// Reihenfolge: kleine Zahl zuerst. 0–99 Zuschläge des Angreifers, 100–199 Schutz des Ziels, 200–299 Obergrenzen, Unverwundbarkeit, Trefferfenster.
import { system, world } from "@minecraft/server";
import { DAMAGE } from "../data/shots.js";
import { unarmored, wornBy } from "./armor.js";
import { alive, blow, culprit, guarded, isQuiet, isScripted, landed, owe, reckoning, shut, standsFor } from "./combat.js";
import { report } from "./time.js";

const before = [];
const after = [];
/** Treffer dieses Ticks, die ein Script austeilte oder die durch das Fenster eines anderen gingen: Das Spiel meldet sie erst später als geschehen, dann ist
 *  der Vermerk aus core/combat.js schon weg. { key, tick, scripted, quiet, stands: wofür er steht } */
let marks = [];
const markOf = source => `${source.hurtEntity.id}|${source.damageSource.damagingEntity?.id}|${source.damageSource.cause}`;

export function onDamage(name, order, fn) {
  before.push({ name, order, fn });
  before.sort((a, b) => a.order - b.order);
}

export function afterDamage(name, fn) {
  after.push({ name, fn });
}
const measures = [];
/** So viele Lebenspunkte kostete der Treffer in Java: Bosse halten hier mehr aus, indem jeder Treffer weniger zählt; `hit.amount` in `afterDamage` (Lebensraub, Kampferfahrung, Zählungen)
 *  rechnet das zurück. `fn(target, amount)` gibt den Schaden zurück, wie er sein sollte (boss/core/health.js, events/hunt). */
export const measure = fn => void measures.push(fn);

/** Beschreibt einen Treffer. `gone`: So viel davon hat das Spiel vom Leben des Ziels schon abgezogen. */
function describe(target, attacker, projectile, cause, amount, gone = amount) {
  let weapon;
  return {
    target,
    attacker,
    projectile: projectile?.isValid ? projectile : undefined,
    cause,
    amount,
    cancel: false,
    melee: cause === "entityAttack" && !!attacker,
    scripted: false,
    quiet: false,
    now: system.currentTick,
    get health() {
      const life = target.getComponent("minecraft:health");
      return life ? life.currentValue + gone : 0;
    },
    get weapon() {
      weapon ??= attacker?.getComponent("minecraft:equippable")?.getEquipment("Mainhand") ?? null;
      return weapon ?? undefined;
    },
  };
}
const hitOf = ({ hurtEntity: target, damageSource: source, damage }, stands) => describe(target, culprit(source), stands?.projectile ?? source.damagingProjectile, stands?.cause ?? source.cause, damage);

/** Lässt jeden, der sich angemeldet hat, seinen Teil an dem Treffer ändern; falsch, wenn einer ihn aufhebt. */
function weigh(hit) {
  hit.scripted = isScripted();
  hit.quiet = isQuiet();
  for (const { name, fn } of before) {
    try {
      fn(hit);
    } catch (error) {
      report(`Schaden ${name}`, error);
    }
    if (hit.cancel) return false;
  }
  return true;
}
/** Ein Treffer, der durch das Fenster eines anderen soll, wird durchgerechnet, ehe er fällt: Änderte ihn erst das Ereignis, gälte er dem Spiel nicht mehr (gemessen). */
reckoning(({ target, attacker, projectile, cause, amount }) => {
  const hit = describe(target, attacker, projectile, cause, amount, 0);
  return weigh(hit) ? hit.amount : 0;
});

/** Geschoss -> { at, way }: wo und mit welchem Schwung es traf. Im nächsten Tick, wenn sein Schaden fällt, ist es schon abgeprallt. */
const impacts = new Map();
export const impactOf = shot => impacts.get(shot.id) ?? { at: shot.location, way: shot.getVelocity() };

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
  const { id } = projectile;
  impacts.set(id, { at: projectile.location, way: projectile.getVelocity() });
  system.runTimeout(() => impacts.delete(id), 3);
  const raw = DAMAGE[projectile.typeId] ?? unarmored(event.damage, ...wornBy(target));
  system.run(() => void (alive(target) && owner.isValid && blow(target, raw, owner, "projectile", projectile)));
  return true;
}

world.beforeEvents.entityHurt.subscribe(event => {
  // „/kill“ und `kill()` gelten immer: Kein Schutz und kein halbes Herz darf dazwischenkommen, sonst überlebte einer mit 41 von 40 Punkten seinen Tod
  const target = event.hurtEntity, stands = standsFor();
  if (!target?.isValid || event.damageSource.cause === "selfDestruct" || inHisName(event) || !before.length) return;
  const now = system.currentTick;
  if (stands) {
    landed(target, culprit(event.damageSource), now);
    marks.push({ key: markOf(event), tick: now, scripted: isScripted(), quiet: isQuiet(), stands });
    return;
  }
  const hit = hitOf(event), player = hit.attacker?.typeId === "minecraft:player" ? hit.attacker : undefined, raw = event.damage;
  if (player && shut(target, player, now)) {
    event.cancel = true;
    return owe(target, player, raw, hit.cause, hit.projectile);
  }
  if (!weigh(hit)) return void (event.cancel = true);
  // Nur Geändertes zurückschreiben: Kurz nach einem Treffer zählt nur, was darüber hinausgeht, und wer da den Wert auch nur bestätigt, verliert ihn ganz
  const amount = Math.max(0, hit.amount);
  if (amount !== event.damage) event.damage = amount;
  if (!guarded(target, now)) landed(target, hit.attacker, now, player && hit.melee && !hit.scripted ? raw : undefined);
  if (hit.scripted) marks.push({ key: markOf(event), tick: now, scripted: true, quiet: hit.quiet });
});

/** Der Vermerk zu diesem Treffer, wenn es einen gibt. */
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
  const hit = hitOf(event, mark?.stands);
  for (const fn of measures) hit.amount = fn(hit.target, hit.amount);
  hit.scripted = !!mark?.scripted;
  hit.quiet = !!mark?.quiet;
  for (const { name, fn } of after) {
    try {
      fn(hit);
    } catch (error) {
      report(`nach Schaden ${name}`, error);
    }
  }
});
