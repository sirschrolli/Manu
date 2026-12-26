// Schaden, Stöße, Wirkungen.
import { EntityDamageCause, system, world } from "@minecraft/server";
import { epitaph } from "./epitaph.js";
import { dist, norm, sub } from "./vec.js";

export const alive = entity => {
  if (!entity?.isValid) return false;
  const health = entity.getComponent("minecraft:health");
  return !health || health.currentValue > 0;
};

export const health = entity => entity.getComponent("minecraft:health");

/** Wer hinter einem Schaden steckt. Unsere eigenen Geschosse nennen sich selbst als Angreifer – gemeint ist, wer sie geworfen hat. */
export function culprit(source) {
  const attacker = source.damagingEntity, shot = source.damagingProjectile;
  if (!attacker?.isValid) return undefined;
  if (!shot?.isValid || shot.id !== attacker.id) return attacker;
  const owner = shot.getComponent("minecraft:projectile")?.owner;
  return owner?.isValid ? owner : undefined;
}

/** Kommt der Schaden, der gerade gerechnet wird, von einem Script (Fähigkeit, Talent) und nicht vom Hieb des Spiels? Siehe `hit.scripted`. */
let scripted = 0;
export const isScripted = () => scripted > 0;
/** … und soll er nichts weiter auslösen (Dornen, der Funke einer Krone, ein Rundschlag)? Sonst riefe ein Funke den nächsten. Siehe `hit.quiet`. */
let hushed = 0;
export const isQuiet = () => hushed > 0;

// ------------------------------------------------------------------------------------------------ Das Trefferfenster
/**
 * Nach jedem Treffer nimmt das Spiel zehn Ticks lang keinen weiteren an – ganz gleich, von wem er kommt. Gemessen: Vier Spieler, die zusammen auf dasselbe
 * Wesen einschlugen, richteten genau so viel aus wie einer. In der Java-Mod zählen die Hiebe verschiedener Spieler darum immer (group/Combos). So auch hier:
 * Jeder Spieler hat gegen jedes Wesen sein eigenes Fenster; schlägt er zu, während nur das eines anderen offen ist (eines Freundes, eines Soldaten, der
 * Flammen, in denen es brennt), geht sein Treffer hindurch. Die Hiebe, die das Spiel deshalb verschluckt, holt core/window.js nach.
 */
export const WINDOW = 10;
/** Wesen -> { by: Kennung dessen, der es zuletzt traf (oder nichts), at: Tick, own: Map(Spieler -> Tick seines letzten Treffers), meant: wofür ein Treffer
 *  stand, der hindurchging, raw: was das Spiel für einen Hieb rechnete, lets: wie viel davon durch seine Rüstung kommt } */
const windows = new Map();
const isPlayer = entity => entity?.typeId === "minecraft:player";
/** Ein Treffer hat gezählt (core/damage.js sagt es, ehe er abgezogen wird): Das Spiel nimmt jetzt zehn Ticks lang keinen anderen an. `raw`: sein Hieb, wie ihn das Spiel rechnete. */
export function landed(target, attacker, now = system.currentTick, raw = undefined) {
  let found = windows.get(target.id);
  if (!found) windows.set(target.id, (found = { own: new Map() }));
  Object.assign(found, { by: attacker?.id, at: now, meant: standing?.cause, raw });
  if (isPlayer(attacker)) found.own.set(attacker.id, now);
}
/**
 * Was ein Wesen trägt, verrät das Spiel den Scripts nicht. Wie viel von einem Hieb hindurchkommt, lernen wir darum aus dem, den es gerade selbst rechnete:
 * `full` ist derselbe Hieb ohne Rüstung.
 */
export function learn(target, player, full, now = system.currentTick) {
  const found = windows.get(target.id);
  if (found?.raw && full > 0 && found.at === now && found.by === player.id) found.lets = Math.min(1, Math.max(0.2, found.raw / full));
}
/** Woran dieses Wesen starb: Ging der letzte Treffer durch das Fenster eines anderen, nennt das Spiel nur „override“. */
export const meant = (target, cause) => (cause === EntityDamageCause.override && windows.get(target.id)?.meant) || cause;
/** Läuft gerade das Fenster eines Treffers? */
export const guarded = (target, now = system.currentTick) => now - (windows.get(target.id)?.at ?? -WINDOW) < WINDOW;
/** Verschluckt das Spiel gerade die Treffer dieses Spielers, nur weil ein anderer schneller war? */
export function shut(target, player, now = system.currentTick) {
  const found = windows.get(target.id);
  return !!found && now - found.at < WINDOW && found.by !== player.id && now - (found.own.get(player.id) ?? -WINDOW) >= WINDOW && !isPlayer(target);
}
world.afterEvents.entityRemove.subscribe(({ removedEntityId }) => windows.delete(removedEntityId));

/** Wofür der Treffer steht, der gerade durch das Fenster eines anderen geht: { cause, projectile } – oder nichts. */
let standing;
export const standsFor = () => standing;
/** Dagegen hilft Rüstung; für die anderen Ursachen (Zauber, Feuer …) nicht. */
const PLATED = new Set(["entityAttack", "projectile", "entityExplosion", "blockExplosion", "thorns", "ramAttack", "maceSmash"]);
/** Wie viel ein Treffer nach allen Zuschlägen und Abzügen ausrichtet (`onDamage`); core/damage.js trägt sich hier ein. */
let reckon = ({ amount }) => amount;
export const reckoning = fn => void (reckon = fn);
/** Spieler und Ziel -> ein Treffer, von dem das Spiel nur den Rest gelten ließe (`owe`). */
const owed = new Map();
const pair = (target, player) => `${target.id}|${player.id}`;
/**
 * Im Fenster eines anderen ließe das Spiel nur gelten, um wie viel dieser Treffer härter ist als der letzte. Den Hieb und den Pfeil schlägt core/window.js noch
 * im selben Tick ganz nach; was ein Script an `hurt` vorbei selbst austeilte, kommt gleich danach wenigstens mit diesem Rest.
 */
export function owe(target, player, rest, cause, projectile) {
  const key = pair(target, player);
  owed.set(key, rest);
  system.run(() => {
    if (owed.delete(key) && alive(target) && player.isValid) pierce(target, rest, player, cause, projectile, false);
  });
}
/**
 * Ein Treffer, der auch durch ein offenes Fenster geht. Das kann nur die Ursache „override“ – und nur, wenn an ihrem Schaden niemand mehr etwas ändert (beides
 * gemessen). Darum wird er vorher ganz durchgerechnet; wer in core/damage.js zuhört, erfährt nur, wofür er steht (`cause`). Rüstung und Widerstandskraft, die das
 * Spiel dabei übergeht, rechnen wir selbst.
 */
export function pierce(target, amount, source, cause = EntityDamageCause.entityAttack, projectile, worn = true) {
  if (owed.size) owed.delete(pair(target, source));
  const firm = target.getEffect("resistance"), known = PLATED.has(cause) ? windows.get(target.id)?.lets : undefined;
  const lets = worn ? known ?? (firm ? Math.max(0, 0.8 - 0.2 * firm.amplifier) : 1) : 1;            // (`worn` falsch: `amount` ist schon damit gerechnet)
  const due = reckon({ target, attacker: source, projectile, cause, amount: amount * lets });
  if (!(due > 0)) return false;
  const before = standing;
  standing = { cause, projectile };
  try {
    return target.applyDamage(due, { cause: EntityDamageCause.override, damagingEntity: source });
  } finally {
    standing = before;
  }
}
/** Ein Hieb oder Schuss dieses Spielers: gewöhnlich – oder, ist gerade das Fenster eines anderen offen, hindurch. */
export function blow(target, amount, player, cause = EntityDamageCause.entityAttack, projectile) {
  if (isPlayer(player) && shut(target, player)) return pierce(target, amount, player, cause, projectile);
  return target.applyDamage(amount, projectile?.isValid ? { damagingEntity: player, damagingProjectile: projectile } : { cause: cause === "projectile" ? EntityDamageCause.entityAttack : cause, damagingEntity: player });
}

/**
 * Was alle lesen, wenn der Treffer, der gerade fällt, einen Spieler das Leben kostet (epitaph.js). Manche sterben daran erst später: am Boden, wenn niemand
 * aufhilft (story/downed.js), im Dungeon einen Augenblick danach (dungeon/passage.js). Wer den Tod so aufschiebt, fragt hier, woran er war (`doom`), und meldet es dann.
 */
let dooming;
export const doom = () => dooming;
/** Führt `run` aus; woran jemand dabei stirbt, sagt `death`. */
export function dooms(death, run) {
  const before = dooming;
  dooming = death;
  try {
    return run();
  } finally {
    dooming = before;
  }
}

/** `death`: Was alle lesen, wenn dieser Schaden einen Spieler das Leben kostet (epitaph.js) */
export function hurt(target, amount, source, cause = EntityDamageCause.entityAttack, { quiet = false, death } = {}) {
  if (!alive(target)) return false;
  if (cause === "projectile") cause = EntityDamageCause.entityAttack;       // „projectile“ nimmt das Spiel nur mit dem Geschoss selbst an, sonst wirft es
  scripted++;
  if (quiet) hushed++;
  try {
    // (durch das Fenster eines anderen oder gewöhnlich: Was alle lesen, hängt nur daran, ob er danach noch lebt)
    const strike = () => (isPlayer(source) && source.isValid && shut(target, source) ? pierce(target, amount, source, cause)
      : target.applyDamage(amount, source?.isValid ? { cause, damagingEntity: source } : { cause }));
    if (!death) return strike();
    const done = dooms(death, strike);
    epitaph(target, death, source);
    return done;
  } finally {
    scripted--;
    if (quiet) hushed--;
  }
}

/** Der Treffer, der gerade weitergereicht wird: { to, from, at (Tick, in dem er fiel), cause, projectile } – oder nichts. Siehe `hit.handed`. */
let passing;
export const passed = target => (passing?.to === target.id ? passing : undefined);
/**
 * Reicht einen Treffer an den weiter, dem er gilt: vom Glied an seinen Boss, von der Fledermaus an den Vampir. In Java ist beides ein Leib und jeder Treffer nur einer;
 * hier fing ihn einen Augenblick früher eine Regel der Reihenfolge `from` ab (core/damage.js, `hit.cancel`). Was davor kam, zählt darum kein zweites Mal, alles danach
 * erst hier – im Übrigen ist er ein Hieb oder Schuss wie jeder andere.
 */
export function relay(target, { attacker, cause, projectile, scripted: ours, quiet, now }, amount, from) {
  if (!alive(target) || !(amount > 0)) return false;
  const before = passing, by = attacker?.isValid ? attacker : undefined;
  passing = { to: target.id, from, at: now, cause, projectile };
  try {
    if (ours) return hurt(target, amount, by, cause, { quiet });
    return by ? blow(target, amount, by, cause, projectile) : target.applyDamage(amount, { cause });
  } finally {
    passing = before;
  }
}

let stronger = () => 1;
/** Wie viel stärker Heilung auf jemanden wirkt (core/attributes.js trägt sich hier ein). */
export const healFactor = fn => void (stronger = fn);

/** Heilt; `plain`: genau so viel, ohne Zuschläge für Heilung. */
export function heal(target, amount, { plain = false } = {}) {
  const h = health(target);
  if (h) h.setCurrentValue(Math.min(h.effectiveMax, h.currentValue + (plain ? amount : amount * stronger(target))));
}

/** Stößt `target` von `from` weg: waagerecht `strength`, nach oben `lift`. */
export function push(target, from, strength, lift = 0.35) {
  if (!alive(target)) return;
  const d = norm({ ...sub(target.location, from), y: 0 });
  try {
    target.applyKnockback({ x: d.x * strength, z: d.z * strength }, lift);
  } catch {
    target.applyImpulse({ x: d.x * strength, y: lift, z: d.z * strength });
  }
}

/** Ohne `showParticles` gilt: Wesen dampfen, Spieler nicht (core/quiet.js). */
export function effect(target, id, ticks, amplifier = 0, showParticles = undefined) {
  if (alive(target)) target.addEffect(id, ticks, showParticles === undefined ? { amplifier } : { amplifier, showParticles });
}

/** Alle Lebewesen im Umkreis außer `except`. */
export function around(dimension, at, radius, except, filter) {
  return dimension.getEntities({ location: at, maxDistance: radius })
    .filter(e => e.id !== except?.id && e.getComponent("minecraft:health") && alive(e) && (!filter || filter(e)));
}

export const players = (dimension, at, radius) => dimension.getPlayers({ location: at, maxDistance: radius }).filter(alive);

export function nearestPlayer(dimension, at, radius) {
  let best;
  for (const player of players(dimension, at, radius)) if (!best || dist(player.location, at) < dist(best.location, at)) best = player;
  return best;
}
