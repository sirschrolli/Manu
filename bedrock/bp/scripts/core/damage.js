// Ein einziger Weg für allen Schaden: Talente, Waffen, Rüstungen, Zubehör, Flüche und Bosse melden hier an, was sie daran ändern.
//
//   onDamage("fürst-siegel", 50, hit => { if (hit.attacker?.typeId === "minecraft:player") hit.amount *= 1.2; });
//   afterDamage("dornen", hit => { … });
//
// `hit`: { target, attacker, projectile, cause, amount, cancel, weapon (Gegenstand in der Haupthand des Angreifers), melee, now (Tick),
//          scripted (kam über `hurt` in core/combat.js: eine Fähigkeit oder ein Talent, kein Hieb des Spielers),
//          quiet (über `hurt(…, { quiet: true })`: ein Funke, ein Dorn, ein Rundschlag – der löst selbst nichts mehr aus),
//          handed (ein Glied reichte ihn an seinen Boss weiter, die Fledermaus an den Vampir: `relay` in core/combat.js),
//          fresh (selbst setzen: Das Trefferfenster beginnt mit ihm von vorn, er zählt also ganz), over (so viel verschluckt es sonst davon) }.
// `hit.health`: das Leben des Ziels VOR dem Treffer. Nie selbst nachsehen: In `onDamage` hat das Spiel den Schaden dort schon abgezogen (bei hundert
// Leben und zehn Schaden steht da neunzig, bei tödlichem sogar weniger als null). Tödlich ist ein Treffer also mit `hit.amount >= hit.health`.
// Stärke und Schwäche rechnen wie in Java (0.5: core/window.js); was `hit.amount` nennt, ist damit nie ungeheuer groß.
// Kurz nach einem Treffer zählt vom nächsten nur, was darüber hinausgeht (Regel „Trefferfenster“, 159.5; core/combat.js), gleich von wem er kommt – außer wenn unter
// Freunden die Kombo wechselt, und an den Drachen. `cause` nennt auch dann, wofür der Treffer steht.
// Reihenfolge: kleine Zahl zuerst. 0 nimmt einem Spieler ab, was seine Rüstung schon abhielt: Bis 159 ist `hit.amount` der Hieb, wie er kam. 1–99 Zuschläge des Angreifers (bis 16 sein Gegenstand:
// In Java steckt das schon im Hieb, ehe er irgendwo ankommt); 101–159 Regeln des Ziels, die in Java vor seiner Rüstung greifen; 160 die Rüstung (core/attributes.js, mobs/armor.js, war/fighter.js);
// 161–199 was danach kommt (Schutzzauber); 200–299 Obergrenzen, Unverwundbarkeit, Trefferfenster.
import { system, world } from "@minecraft/server";
import { DAMAGE } from "../data/shots.js";
import { unarmored, warded, wornBy } from "./armor.js";
import { alive, blow, culprit, felled, guarded, isQuiet, isScripted, landed, owe, passed, reckoning, shut, standsFor } from "./combat.js";
import { report } from "./time.js";

/** Hier steht fest, wie hart die Waffe schlug; was Talente, Wirkungen und das Ziel daran ändern, kommt erst danach. Glieder und Arme von Bossen fangen einen Treffer an dieser
 *  Stelle ab und reichen ihn weiter (`relay` in core/combat.js): Zählten die Zuschläge schon an ihnen, zählten sie zweimal. */
export const CAUGHT = 17;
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

const lives = [];
/** Wie viel Leben hatte es zuletzt? `fn(target)` antwortet, wer es Tick für Tick mitliest (die Bosse, boss/core/health.js). Siehe `hit.health`. */
export const lastLife = fn => void lives.push(fn);
/** Bis hierher rechnet das Spiel das Leben auf ein Sechzehntel genau (es hält nur sieben Stellen): Darüber wäre „was übrig ist und was es abzog“ Unsinn. */
const EXACT = 2 ** 20;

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
      if (!life) return 0;
      if (Math.abs(gone) < EXACT) return life.currentValue + gone;
      // Mit Stärke 255 zieht das Spiel 10^30 ab: tausend weniger so viel und wieder so viel dazu ist null, und jeder Boss fiele auf der Stelle. (Auch bei „unendlich“ und „keine Zahl“.)
      for (const fn of lives) {
        const known = fn(target);
        if (known !== undefined) return known;
      }
      return life.effectiveMax;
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
  const handed = passed(hit.target);
  hit.scripted = isScripted();
  hit.quiet = isQuiet();
  hit.handed = !!handed;
  for (const { name, order, fn } of before) {
    if (order < handed?.from) continue;                        // das zählte schon, wo er zuerst traf
    try {
      fn(hit);
    } catch (error) {
      report(`Schaden ${name}`, error);
    }
    if (hit.cancel) return false;
  }
  return true;
}
/** Ein Treffer, der durch ein offenes Fenster soll, wird durchgerechnet, ehe er fällt: Änderte ihn erst das Ereignis, gälte er dem Spiel nicht mehr (gemessen). */
reckoning(({ target, attacker, projectile, cause, amount, over }) => {
  const hit = Object.assign(describe(target, attacker, projectile, cause, amount, 0), { over });
  return weigh(hit) ? hit : undefined;
});
// Was das Fenster davon schon verschluckt hat (`hit.over`, core/combat.js), zählt nicht noch einmal. Verglichen wird wie in Java nach allen Zuschlägen und vor der Rüstung
onDamage("Trefferfenster", 159.5, hit => {
  hit.force = hit.amount;
  if (hit.fresh) hit.over = 0;
  if (hit.over > 0 && (hit.amount -= hit.over) <= 0) hit.cancel = true;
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
  const raw = DAMAGE[projectile.typeId] ?? unarmored(event.damage / (warded(target, "projectile") || 1), ...wornBy(target));      // (im nächsten Tick rechnet das Spiel alles noch einmal)
  system.run(() => void (alive(target) && owner.isValid && blow(target, raw, owner, "projectile", projectile)));
  return true;
}

world.beforeEvents.entityHurt.subscribe(event => {
  // „/kill“ und `kill()` gelten immer: Kein Schutz und kein halbes Herz darf dazwischenkommen, sonst überlebte einer mit 41 von 40 Punkten seinen Tod
  const target = event.hurtEntity, stands = standsFor();
  if (!target?.isValid || event.damageSource.cause === "selfDestruct" || inHisName(event) || !before.length) return;
  const now = system.currentTick;
  if (stands) {
    landed(target, culprit(event.damageSource), now, stands);
    marks.push({ key: markOf(event), tick: now, scripted: isScripted(), quiet: isQuiet(), stands });
    return;
  }
  // (ein weitergereichter Treffer bleibt, was er war, auch wenn es sein Geschoss nicht mehr gibt und das Spiel darum einen Hieb daraus macht)
  const handed = passed(target), hit = hitOf(event, handed), player = hit.attacker?.typeId === "minecraft:player" ? hit.attacker : undefined, raw = event.damage;
  if (player && shut(target, player, now)) {
    event.cancel = true;
    return owe(target, player, raw, hit.cause, hit.projectile);
  }
  if (!weigh(hit)) return void (event.cancel = true);
  // Nur Geändertes zurückschreiben: Kurz nach einem Treffer zählt nur, was darüber hinausgeht, und wer da den Wert auch nur bestätigt, verliert ihn ganz
  const amount = Math.max(0, hit.amount);
  if (amount !== event.damage) event.damage = amount;
  if (!guarded(target, now)) landed(target, hit.attacker, now, { raw: player && hit.melee && !hit.scripted && !handed ? raw : undefined, force: hit.force });
  if (hit.scripted || handed) marks.push({ key: markOf(event), tick: now, scripted: hit.scripted, quiet: hit.quiet, stands: handed });
});

/** Der Vermerk zu diesem Treffer, wenn es einen gibt. */
function scriptMark(event) {
  if (!marks.length) return undefined;
  marks = marks.filter(mark => mark.tick >= system.currentTick - 2);
  const key = markOf(event), i = marks.findIndex(mark => mark.key === key);
  return i >= 0 ? marks.splice(i, 1)[0] : undefined;
}

function tell(hit) {
  for (const { name, fn } of after) {
    try {
      fn(hit);
    } catch (error) {
      report(`nach Schaden ${name}`, error);
    }
  }
}
world.afterEvents.entityHurt.subscribe(event => {
  if (!event.hurtEntity?.isValid) return;
  const mark = scriptMark(event);
  if (!after.length || mark?.stands?.told) return;                          // (`told`: Er fiel schon, und da zählte der Treffer: `countHit`)
  const hit = hitOf(event, mark?.stands);
  for (const fn of measures) hit.amount = fn(hit.target, hit.amount);
  hit.scripted = !!mark?.scripted;
  hit.quiet = !!mark?.quiet;
  tell(hit);
});
/**
 * Der letzte Treffer eines Wesens, das erst fällt und dann stirbt (`felled`): In `onDamage` hielt ihn einer auf, aber getroffen hat er. Alle, die auf Treffer hören, erfahren es jetzt – mit
 * dem, was er wirklich war, und nicht erst, wenn das Wesen am Ende vergeht. (Nicht in `onDamage` selbst rufen, sondern gleich danach mit `soon`.)
 */
export function countHit(hit) {
  if (!hit.target.isValid) return;
  const done = Object.defineProperties({}, Object.getOwnPropertyDescriptors(hit));
  done.cancel = false;
  if (!done.attacker?.isValid) done.attacker = undefined;
  if (!done.projectile?.isValid) done.projectile = undefined;
  felled.set(hit.target.id, { tick: system.currentTick, weapon: done.attacker && hit.weapon });
  tell(done);
}
