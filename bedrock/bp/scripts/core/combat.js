// Schaden, Stöße, Wirkungen.
import { EntityDamageCause, system, world } from "@minecraft/server";
import { ARMORED, through, warded, wornBy } from "./armor.js";
import { epitaph } from "./epitaph.js";
import { dist, norm, sub } from "./vec.js";

/** Wer schon besiegt ist und nur noch zu Boden geht (Kennungen): Niemand schlägt mehr nach ihm. */
export const fallen = new Set();
/**
 * Wer erst fällt und dann stirbt (Zombies, Krieger der Reiche): Kennung -> { tick, weapon } des letzten Treffers. Er zählte schon, als er fiel (`countHit` in core/damage.js); was ihn danach
 * wirklich sterben lässt (`finish`), ist kein Treffer mehr. Womit und wann er besiegt wurde, richtet sich nach jenem Augenblick.
 */
export const felled = new Map();
export const fellAt = entity => felled.get(entity.id)?.tick ?? system.currentTick;
world.afterEvents.entityRemove.subscribe(({ removedEntityId }) => felled.delete(removedEntityId));
export const alive = entity => {
  if (!entity?.isValid || fallen.has(entity.id)) return false;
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
 * Nach einem Treffer zählt zehn Ticks lang vom nächsten nur, um wie viel er härter ist – ganz gleich, von wem er kommt (in Java `damageCooldownTime` und `lastHurt`).
 * Bedrock hält es ebenso, verliert diesen Überschuss aber, sobald eine Regel den Schaden ändert, und kennt Javas beide Ausnahmen nicht:
 * - Schlagen Freunde abwechselnd zu, zählt der Hieb ganz, mit dem die Kombo wechselt: höchstens alle vier Ticks einer (group/Combos.java; story/combos.js setzt dafür
 *   `hit.fresh`). Ohne das richteten vier Spieler zusammen genau so viel aus wie einer; zählten dagegen immer alle, fiele ein Boss doppelt so schnell wie in Java (beides gemessen).
 * - An den Drachen zählt jeder Treffer, auch die eines ganzen Heeres auf einmal (`everyHit`).
 * Darum rechnen wir selbst: was Scripts austeilen, in `hurt`; die Hiebe und Pfeile der Spieler, die das Spiel verschluckt, holt core/window.js nach, die der Soldaten
 * war/blows.js. Nur was ein Spieler binnen zehn Ticks ein zweites Mal selbst schlägt, bleibt beim Spiel: In Java hält ihn seine Waffe zurück, die erst ausholen muss.
 */
export const WINDOW = 10;
/**
 * Wesen -> { at: Tick, in dem das Fenster aufging, by: Kennung dessen, der es öffnete (oder nichts), last: der härteste Treffer darin, ehe die Rüstung etwas abhielt,
 * own: Map(Spieler -> Tick, in dem er zuletzt selbst traf), seal: Tick des letzten Treffers (so lange nimmt das Spiel vielleicht keinen an), meant: wofür ein Treffer stand, der
 * hindurchging, raw: was das Spiel für einen Hieb rechnete, lets: wie viel davon durch seine Rüstung kommt }
 */
const windows = new Map();
const isPlayer = entity => entity?.typeId === "minecraft:player";
/** Arten, an denen jeder Treffer zählt (Java: `DragonBossEntity.damageBoss`; boss/core/define.js meldet sie an). */
const windowless = new Set();
export const everyHit = id => void windowless.add(id);
/**
 * Ein Treffer hat gezählt (core/damage.js sagt es, ehe er abgezogen wird). `raw`: sein Hieb, wie ihn das Spiel rechnete; `force`: wie hart er war, ehe die Rüstung etwas
 * abhielt; `rest`: Er zählte nur mit seinem Überschuss, das Fenster läuft weiter.
 */
export function landed(target, attacker, now = system.currentTick, { raw, force = 0, rest = false } = {}) {
  let found = windows.get(target.id);
  if (!found) windows.set(target.id, (found = { own: new Map() }));
  if (!rest) Object.assign(found, { at: now, by: attacker?.id, raw, last: 0 });
  Object.assign(found, { seal: now, meant: standing?.cause, last: Math.max(found.last, force) });
  if (isPlayer(attacker) && !scripted) found.own.set(attacker.id, now);
}
/** So viel verschluckt das Fenster von einem Treffer, gleich von wem beide kommen (wechselt mit ihm die Kombo, gilt es nicht: `hit.fresh`). */
function swallowed(target, now = system.currentTick) {
  const found = windows.get(target.id);
  return found && now - found.at < WINDOW && !windowless.has(target.typeId) ? found.last : 0;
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
/** Nähme das Spiel diesen Treffer gerade nicht oder nicht richtig an? Dann rechnen wir ihn selbst (`pierce`). `ours`: Ein Script teilt ihn aus, es ist kein eigener Hieb eines Spielers. */
export function shut(target, attacker, now = system.currentTick, ours = false) {
  const found = windows.get(target.id);
  if (!found || now - found.seal >= WINDOW || isPlayer(target)) return false;
  return ours || (isPlayer(attacker) && now - (found.own.get(attacker.id) ?? -WINDOW) >= WINDOW);
}
world.afterEvents.entityRemove.subscribe(({ removedEntityId }) => windows.delete(removedEntityId));

/** Wofür der Treffer steht, der gerade durch das Fenster eines anderen geht: { cause, projectile } – oder nichts. */
let standing;
export const standsFor = () => standing;
/** Was von einem Treffer übrig bleibt, den das Spiel selbst nicht mindert. Nur Spieler verraten, was sie tragen; bei allen anderen gilt, was ihr letzter Hieb lehrte (`learn`). */
const kept = (target, amount, cause) => (isPlayer(target) ? (ARMORED.has(cause) ? through(amount, ...wornBy(target)) : 1) * warded(target, cause)
  : (ARMORED.has(cause) ? windows.get(target.id)?.lets : undefined) ?? warded(target, cause));
/** Wie viel ein Treffer nach allen Zuschlägen und Abzügen ausrichtet (`onDamage`); core/damage.js trägt sich hier ein. */
let reckon = hit => hit;
export const reckoning = fn => void (reckon = fn);
/** Spieler und Ziel -> ein Treffer, von dem das Spiel nur den Rest gelten ließe (`owe`). */
const owed = new Map();
const pair = (target, player) => `${target.id}|${player.id}`;
/**
 * Im Fenster eines anderen ließe das Spiel nur gelten, um wie viel dieser Treffer härter ist als der letzte. Den Hieb und den Pfeil rechnet core/window.js gleich
 * richtig nach; was ein Script an `hurt` vorbei selbst austeilte, kommt danach wenigstens mit diesem Rest. (Zwei Ticks: Dass jemand zuschlug, meldet das Spiel erst nach
 * dem nächsten `system.run` – gemessen, sonst zählte vom Hieb eines Freundes nur der Rest.)
 */
export function owe(target, player, rest, cause, projectile) {
  const key = pair(target, player);
  owed.set(key, rest);
  system.runTimeout(() => {
    if (owed.delete(key) && alive(target) && player.isValid) pierce(target, rest, player, cause, projectile, { left: true });
  }, 2);
}
/** Wartet ein Treffer dieses Spielers darauf, dass core/window.js ihn nachrechnet? */
export const owes = (target, player) => owed.has(pair(target, player));
/**
 * Ein Treffer, der auch durch ein offenes Fenster geht – ganz oder mit dem, was er über den letzten hinaus wert ist (`swallowed`). Das kann nur die Ursache „override“, und
 * nur, wenn an ihrem Schaden niemand mehr etwas ändert (beides gemessen). Darum wird er vorher ganz durchgerechnet; wer in core/damage.js zuhört, erfährt nur, wofür er
 * steht (`cause`). Rüstung und Widerstandskraft, die das Spiel dabei übergeht, rechnen wir selbst. `whole`: Er zählt auf jeden Fall ganz; `left`: `amount` ist schon der Rest,
 * den das Spiel gelten ließe.
 */
export function pierce(target, amount, source, cause = EntityDamageCause.entityAttack, projectile, { whole = false, left = false } = {}) {
  if (source && owed.size) owed.delete(pair(target, source));
  const hit = reckon({ target, attacker: source, projectile, cause, amount: left ? amount : amount * kept(target, amount, cause), over: whole || left ? 0 : swallowed(target) });
  if (!(hit?.amount > 0)) return false;
  const before = standing;
  standing = { cause, projectile, force: hit.force, rest: left || hit.over > 0 };
  try {
    return target.applyDamage(hit.amount, source?.isValid ? { cause: EntityDamageCause.override, damagingEntity: source } : { cause: EntityDamageCause.override });
  } finally {
    standing = before;
  }
}
/** Der letzte Treffer eines Wesens, schon ganz durchgerechnet (companions/farewell.js): Keine Regel, keine Rüstung und kein Fenster hält ihn mehr auf. */
export function finish(target, amount, source, cause = EntityDamageCause.entityAttack, projectile) {
  const before = standing;
  standing = { cause, projectile, force: amount, told: felled.has(target.id) };
  try {
    return target.applyDamage(amount, source?.isValid ? { cause: EntityDamageCause.override, damagingEntity: source } : { cause: EntityDamageCause.override });
  } finally {
    standing = before;
  }
}
/** Ein Treffer für sich, gleich nach einem anderen und an dessen Fenster vorbei (Java: `damageCooldownTime = 0`). Wie bei `hurt` ist `amount` schon alles, was der Angreifer kann. */
export function besides(target, amount, source, cause) {
  if (!alive(target)) return false;
  scripted++;
  try {
    return pierce(target, amount, source, cause, undefined, { whole: true });
  } finally {
    scripted--;
  }
}
/** Das prüft das Spiel selbst (feuerfest, kältefest, `damage_sensor`): Solche Treffer bleiben ihm ganz. */
const SENSED = new Set(["fire", "fireTick", "lava", "magma", "campfire", "soulCampfire", "freezing", "fall", "suffocation", "drowning", "flyIntoWall", "starve", "void", "override", "selfDestruct"]);
/** Ein Hieb oder Schuss: gewöhnlich – oder, ist gerade ein Fenster offen, hindurch. */
export function blow(target, amount, by, cause = EntityDamageCause.entityAttack, projectile) {
  if (!SENSED.has(cause) && shut(target, by, undefined, !isPlayer(by))) return pierce(target, amount, by, cause, projectile);
  return target.applyDamage(amount, projectile?.isValid ? { damagingEntity: by, damagingProjectile: projectile } : { cause: cause === "projectile" ? EntityDamageCause.entityAttack : cause, damagingEntity: by });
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
    // (durch ein offenes Fenster oder gewöhnlich: Was alle lesen, hängt nur daran, ob er danach noch lebt)
    const by = source?.isValid ? source : undefined;
    const strike = () => (!SENSED.has(cause) && shut(target, by, undefined, true) ? pierce(target, amount, by, cause)
      : target.applyDamage(amount, by ? { cause, damagingEntity: by } : { cause }));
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
