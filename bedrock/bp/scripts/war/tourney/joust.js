// Der Ablauf einer Tjost (Java: tourney/Joust), jeden Tick geführt:
//   enter      der Ritter reitet an sein Ende der Schranken
//   ready      er wartet, bis der Spieler am anderen Ende bereit ist: zu Pferd, die Lanze in der Hand, neben der Schranke, auf der anderen Seite als er
//   switch     steht der Spieler auf seiner Seite, wendet der Ritter um das Ende der Schranke
//   countdown  drei, zwei, eins
//   charge     beide sprengen an. Der Stoß des Spielers zählt, wenn die eingelegte Lanze auf den Ritter zeigt: am Schild einen Punkt, im Galopp gebrochen
//              zwei, am Helm einen mehr; ein Meisterstoß (drei) kann ihn aus dem Sattel heben. Wo sie aneinander vorbei sind, stößt der Ritter
//   turn       er wendet zum nächsten Gang
//   result     die Tjost ist entschieden: Verkündung, Gruß, Abritt
// Nach drei Gängen gewinnt, wer mehr Punkte hat; bei Gleichstand wird weitergeritten, nach sechs Gängen entscheiden die Richter für den Ritter.
import { system, world } from "@minecraft/server";
import { pose } from "../../core/body.js";
import { emit } from "../../core/bus.js";
import { alive, effect, health, hurt, push } from "../../core/combat.js";
import { onDamage } from "../../core/damage.js";
import { everyone } from "../../core/everyone.js";
import { particle, sound } from "../../core/fx.js";
import { kind } from "../../core/kinds.js";
import { late } from "../../core/lag.js";
import { tappable } from "../../core/tap.js";
import { guard, later, report } from "../../core/time.js";
import { pick, randInt } from "../../core/vec.js";
import { actionbar, join, t, title } from "../../core/text.js";
import { arm, gesture, hands } from "../blows.js";
import { mount, saddleUp } from "../army/steed.js";
import { couched, mainhand, isSpear, mountOf, speedOf } from "../knight/couch.js";
import { splinter } from "../knight/riding.js";
import { greatRealms, realmOf } from "../realm/realms.js";
import { liveryOf, LIVERY } from "../realm/warriors.js";
import { LANE, along, at, center, compassOf, face, intact, nearerEnd, out, side, stand, turnAt, yawAlong } from "./lists.js";
import { nameOf, riderOf, save, skillOf, store } from "./ranking.js";
import { abort, bar, boutOver, forfeit, herald, nextRound } from "./tournament.js";

export const KNIGHT = "kingdomsatwar:tourney_knight", TIED = "kaw:tourney";
/** Unter diesem Tempo (Blöcke je Sekunde) zählt ein Treffer nicht; ab dem zweiten bricht die Lanze. */
export const MIN_SPEED = 4, GALLOP = 8;
/** So nah muss die Blicklinie an seinem Helm vorbeigehen (Helm), so weit daneben darf der Stoß treffen (Leib) und so weit darunter. */
const HELM = 0.42, BODY = 0.55, BODY_LOW = 1.15, REACH = [2.5, 5.5], COUCH = 11;
/** So viele Stellen, an denen sein Helm eben war, gelten; so viele merken wir uns (für den, der am weitesten vom Server weg ist). */
const TRAIL = 5, MEMORY = 13;
export const PASSES = 3, MAX_PASSES = 6, ROUNDS = 3;
const COUNTDOWN = 60, COUCH_AT = 4, RAISE_AFTER = 14, RESULT = 120, AWAY_LIMIT = 300, AWAY_RANGE = 64, ENTER_FROM = 12;
const TROT = 0.2, ENTER = 0.25, CHARGE_MIN = 0.4, CHARGE_SKILL = 0.1, ACCELERATION = 0.06;

/** Laufendes Turnier (gespeichert) -> { knight, horse, a, s, yaw, route, … } (nicht gespeichert) */
const live = new Map();
export const liveOf = t => {
  if (!live.has(t.id)) live.set(t.id, { trail: [], missing: 0 });
  return live.get(t.id);
};
export const forgetLive = t => void live.delete(t.id);
export const opponent = t => riderOf(t.opponents[Math.min(t.round, t.opponents.length - 1)]);
const far = (a, b) => Math.hypot(a.x - b.x, a.y - b.y, a.z - b.z);
const say = (player, ...parts) => actionbar(player, ...parts);
const T = (key, ...args) => t(`tourney.kingdomsatwar.${key}`, ...args);
const horn = (dimension, p, volume, pitch) => sound(dimension, "kingdomsatwar:entity.robber_knight.horn", { ...p, y: p.y + 1 }, { volume, pitch });

// ------------------------------------------------------------------------------------------------ Jeder Tick
export function tick(t) {
  const dimension = world.getDimension(t.dim), own = liveOf(t), c = center(t.lists), found = everyone().find(p => p.id === t.player), player = found?.isValid ? found : undefined;
  const present = !!player && alive(player) && player.dimension.id === t.dim && far(player.location, c) < AWAY_RANGE;
  if (t.phase !== "result") {
    t.away = present ? 0 : (t.away ?? 0) + 1;
    if (t.away > AWAY_LIMIT || player && !alive(player)) return forfeit(t, player);
  }
  if (!dimension.isChunkLoaded(c)) return undefined;
  if (t.knight) {
    if (!own.knight?.isValid) own.knight = world.getEntity(t.knight);
    if (!own.horse?.isValid) own.horse = world.getEntity(t.horse);
    if ((!own.knight?.isValid || !own.horse?.isValid) && t.phase !== "result") {
      // Ritter oder Ross sind fort (oder noch nicht geladen): Nach einer Weile kommt der Ritter neu in die Schranken
      if (++own.missing > 60) {
        dismiss(t);
        Object.assign(t, { phase: "enter", timer: 0 });
        save();
      }
      return undefined;
    }
  }
  own.missing = 0;
  if (present) bar(t, player);
  PHASES[t.phase](t, own, dimension, present || t.phase === "result" ? player : undefined);
  t.timer++;
  return undefined;
}
const PHASES = { enter, ready, switch: turning, turn: turning, countdown, charge, result };

// ------------------------------------------------------------------------------------------------ Ritter und Ross
/** Der Ritter kommt: im Wappenrock seines Reichs, die Lanze mit dessen Wimpel, auf einem Ross mit Schabracke. */
export function summon(dimension, key, entry, place, yaw) {
  const realm = realmOf(entry.r), seed = [...key].reduce((n, c) => (n * 31 + c.charCodeAt(0)) >>> 0, 7), livery = liveryOf(realm);
  const horse = saddleUp(dimension, place, { yaw, armor: 2, breed: ["friese", "schimmel", "brauner", "fuchs"][(seed >>> 7) % 4] });
  horse.setProperty("kingdomsatwar:cloth", livery + 1);
  horse.setDynamicProperty(TIED, true);
  const knight = dimension.spawnEntity(KNIGHT, place, { initialRotation: yaw, initialPersistence: true });
  knight.setDynamicProperty(TIED, true);
  dress(knight, realm, (seed >>> 3) % 2);
  knight.nameTag = realm.names ? `${entry.n} · ${realm.names.place}` : `${entry.n} · ${{ eisenmark: "Eisenmark", rabenstein: "Rabenstein", dornfels: "Dornfels", silberau: "Silberau" }[realm.id]}`;
  mount(knight, horse);
  return { knight, horse };
}
export function dress(knight, realm, variant) {
  const livery = liveryOf(realm);
  knight.setProperty("kingdomsatwar:livery", livery * 3 + variant);
  arm(knight, "main", `kingdomsatwar:lance_${LIVERY[livery]}`);
  arm(knight, "off", realm.shield);
}
/** Ritter und Ross reiten davon: fort in einer Staubwolke. */
export function dismiss(t) {
  const own = liveOf(t);
  for (const entity of [own.knight ?? (t.knight && world.getEntity(t.knight)), own.horse ?? (t.horse && world.getEntity(t.horse))]) {
    if (!entity?.isValid) continue;
    const p = entity.location;
    particle(entity.dimension, "poof", { ...p, y: p.y + 1 }, { count: 12, spread: { x: 0.6, y: 0.8, z: 0.6 }, speed: 0.02 });
    entity.remove();
  }
  Object.assign(own, { knight: undefined, horse: undefined, route: undefined, a: undefined });
  t.knight = t.horse = undefined;
}

/** Führt das Ross an diese Stelle der Bahn: genau so viel Schwung, dass es im nächsten Tick dort ist. */
function drive(t, own, a, s, yaw) {
  const { horse, knight } = own, p = horse.location, v = horse.getVelocity(), to = at(t.lists, a, s), dx = to.x - p.x, dz = to.z - p.z, long = Math.hypot(dx, dz), k = long > 0.9 ? 0.9 / long : 1;
  horse.applyImpulse({ x: dx * k - v.x, y: 0, z: dz * k - v.z });
  if (long > 6) horse.teleport(to);                                       // irgendwo hängen geblieben
  Object.assign(own, { a, s, yaw });
  horse.setRotation({ x: 0, y: yaw });
  if (!t.fallen) knight.setRotation({ x: 0, y: yaw + (own.lean ?? 0) });
}
const locate = (t, own) => {
  if (own.a === undefined) Object.assign(own, { a: along(t.lists, own.horse.location), s: side(t.lists, own.horse.location), yaw: own.horse.getRotation().y });
};
const wrap = d => ((d + 180) % 360 + 360) % 360 - 180;
const approach = (now, to, most) => now + Math.max(-most, Math.min(most, wrap(to - now)));
/** Auf der Stelle, den Blick zur Blickrichtung `yaw`. */
function stay(t, own, yaw) {
  locate(t, own);
  own.lean = 0;
  drive(t, own, own.a, own.s, approach(own.yaw, yaw, 12));
}
/** Ein Stück weiter den Weg entlang ([längs, quer], …); wahr, wenn er angekommen ist. */
function follow(t, own) {
  if (!own.route?.length) return true;
  locate(t, own);
  let { a, s, yaw } = own, step = own.pace, want = yaw;
  while (step > 1e-4 && own.route.length) {
    const [pa, ps] = own.route[0], da = pa - a, ds = ps - s, d = Math.hypot(da, ds);
    if (d > 1e-3) want = (t.lists.axis === "x" ? Math.atan2(-da, ds) : Math.atan2(-ds, da)) * 180 / Math.PI;
    if (d <= step) {
      [a, s] = own.route.shift();
      step -= d;
    } else {
      a += da / d * step;
      s += ds / d * step;
      step = 0;
    }
  }
  own.lean = 0;
  drive(t, own, a, s, approach(yaw, want, 24));
  if (system.currentTick % 7 === 0) sound(own.horse.dimension, "mob.horse.gallop", own.horse.location, { volume: 0.25, pitch: 0.9 });
  return !own.route.length;
}
/** Die Wende um das Ende der Schranke: hinaus bis dahinter, im Halbkreis herum und auf der anderen Seite zurück an den Platz, wo er wartet. */
export function uTurn(l, end, from, waiting) {
  const turn = turnAt(l, end), points = waiting ? [[turn, from * LANE]] : [];
  for (let i = 1; i <= 12; i++) {
    const phi = Math.PI * i / 12;
    points.push([turn + out(end) * LANE * Math.sin(phi), from * LANE * Math.cos(phi)]);
  }
  points.push([stand(l, end), -from * LANE]);
  return points;
}

// ------------------------------------------------------------------------------------------------ Einreiten und Warten
function enter(t, own, dimension, player) {
  const l = t.lists;
  if (!t.knight) {
    const entry = opponent(t);
    if (!player) return undefined;
    if (!entry) return abort(t, "board");
    // Er kommt am Ende herein, das vom Spieler weiter weg ist, auf der Seite gegenüber
    t.end = 1 - nearerEnd(l, player.location);
    t.side = side(l, player.location) > 0.3 ? -1 : 1;
    const d = out(t.end), from = at(l, stand(l, t.end) + d * ENTER_FROM, t.side * LANE);
    const { knight, horse } = summon(dimension, t.opponents[t.round], entry, from, yawAlong(l, -d));
    Object.assign(own, { knight, horse, a: undefined, route: [[stand(l, t.end), t.side * LANE]], pace: ENTER });
    Object.assign(t, { knight: knight.id, horse: horse.id, timer: 0, fallen: false });
    save();
    herald(t, t.round === ROUNDS - 1 ? T("herald.final", t.round + 1, nameOf(entry, "§e")) : T("herald.enter", t.round + 1, nameOf(entry, "§e")));
    return horn(dimension, from, 0.5, 1.25);
  }
  own.route ??= [[stand(l, t.end), t.side * LANE]];                       // nach dem Laden: auf geradem Weg an sein Ende
  own.pace ??= ENTER;
  if (follow(t, own)) go(t, "ready");
  return undefined;
}
const go = (t, phase, timer = 0) => {
  Object.assign(t, { phase, timer: timer - 1 });                          // tick() zählt gleich weiter
  save();
};
function turning(t, own) {
  if (!own.route) return go(t, "ready");
  if (follow(t, own)) go(t, "ready");
  return undefined;
}

/** Was dem Spieler noch fehlt, um an diesem Ende anzureiten: "mount", "lance", "end", "beside" – oder nichts. */
export function lacking(l, player, end) {
  if (!mountOf(player)) return "mount";
  if (!isSpear(mainhand(player))) return "lance";
  const beyond = (along(l, player.location) - face(l, end)) * out(end), off = Math.abs(side(l, player.location));
  if (beyond < -4 || beyond > 9) return "end";
  return off < 0.6 || off > 5 ? "beside" : undefined;
}
function ready(t, own, dimension, player) {
  const l = t.lists, end = 1 - t.end;
  stay(t, own, yawAlong(l, -out(t.end)));
  hands({ entity: own.knight, hands: undefined }, 0);
  if (t.timer % 40 === 0 && !intact(dimension, l)) return abort(t, "lists");
  if (!player) return undefined;
  const missing = lacking(l, player, end);
  if (!missing) {
    if ((side(l, player.location) > 0 ? 1 : -1) === t.side) {
      Object.assign(own, { route: uTurn(l, t.end, t.side, true), pace: TROT });
      t.side = -t.side;
      return go(t, "switch");
    }
    gesture(own.knight, "salute");
    return go(t, "countdown");
  }
  if (t.timer % 50 === 10) say(player, "§6", missing === "end" ? T("hint.end", T(`dir.${compassOf(l, end)}`)) : T(`hint.${missing}`));
  return undefined;
}

// ------------------------------------------------------------------------------------------------ Drei, zwei, eins – los
function countdown(t, own, dimension, player) {
  const l = t.lists, c = center(l);
  stay(t, own, yawAlong(l, -out(t.end)));
  if (!player) return undefined;
  if (lacking(l, player, 1 - t.end)) {
    say(player, "§c", T("hint.back"));
    return go(t, "ready", 1);
  }
  if (t.timer < COUNTDOWN && t.timer % 20 === 0) {
    const n = 3 - t.timer / 20;
    title(player, join("§6", T("pass_title", t.pass + 1)), `§e§l${n}`, { fadeIn: 0, stay: 25, fadeOut: 5 });
    sound(dimension, "note.bell", { ...c, y: c.y + 1 }, { volume: 1.2, pitch: n === 1 ? 1.2 : 0.9 });
  }
  if (t.timer < COUNTDOWN) return undefined;
  title(player, join("§a§l", T("go")), join("§e", T("go.sub")), { fadeIn: 0, stay: 18, fadeOut: 8 });
  horn(dimension, c, 0.7, 1.3);
  Object.assign(own, { trail: [], speed: 0, struck: undefined });
  Object.assign(t, { crossed: false, pp: -1, pk: -1 });
  return go(t, "charge");
}

// ------------------------------------------------------------------------------------------------ Der Ansturm
function charge(t, own, dimension, player) {
  const l = t.lists, dir = -out(t.end), { knight, horse } = own;
  locate(t, own);
  const rest = (turnAt(l, 1 - t.end) - own.a) * dir, entry = opponent(t);
  own.speed = Math.min(CHARGE_MIN + CHARGE_SKILL * skillOf(entry), (own.speed ?? 0) + ACCELERATION);
  if (rest < 4) own.speed = Math.max(0.1, Math.min(own.speed, rest * 0.15 + 0.08));
  const next = own.a + dir * Math.min(own.speed, Math.max(0, rest)), seated = !t.fallen;
  // er wendet sich dem Spieler zu, die Lanze zeigt über die Schranke auf ihn
  const p = player?.location, before = p && !t.crossed && seated, aim = before ? wrap(Math.atan2(horse.location.x - p.x, p.z - horse.location.z) * 180 / Math.PI - yawAlong(l, dir)) : 0;
  own.lean = Math.max(-38, Math.min(38, aim));
  drive(t, own, next, t.side * LANE, yawAlong(l, dir));
  if (system.currentTick % 5 === 0) sound(dimension, "mob.horse.gallop", horse.location, { volume: 0.7, pitch: 1 });
  if (seated) {
    // wo sein Helm war: Beim Spieler kommt das Bild ein paar Ticks später an – gezielt wird auf das, was er sieht
    own.trail.unshift(helmet(knight));
    if (own.trail.length > MEMORY) own.trail.pop();
    if (t.timer === COUCH_AT) hands({ entity: knight }, 5);
    if (player && t.pp < 0) aimed(t, own, dimension, player);
  }
  if (!t.crossed && p && (along(l, p) - next) * dir <= 0) {
    t.crossed = true;
    own.crossedAt = t.timer;
    strike(t, own, dimension, entry, player);
  }
  if (t.crossed && t.timer - own.crossedAt === RAISE_AFTER && seated) hands({ entity: knight }, 0);
  if (rest > 0.02) return undefined;
  if (seated) hands({ entity: knight }, 0);
  return passOver(t, own, player);
}
const helmet = knight => {
  const p = knight.location;
  return { x: p.x, y: p.y + 1.62 - 0.4, z: p.z };                          // der Reiter sitzt vier Zehntel tiefer, als er steht (rp/animations/krieg: ride)
};

/** Wo sein Helm war, als der Spieler ihn dort sah: Je weiter er vom Server weg ist (core/lag.js), desto weiter zurück – beide reiten, da sind es schnell drei Blöcke. */
export const sighted = (trail, player) => trail.slice(late(player), late(player) + TRAIL);

/** Zeigt die eingelegte Lanze auf ihn – vom Helm bis zum Sattel, in Reichweite? Am Handy zielt man gröber: Dort gilt etwas mehr. */
function aimed(t, own, dimension, player) {
  const heads = sighted(own.trail, player);
  if (own.struck && system.currentTick - own.struck < 4) {                 // das Spiel selbst hat den Stoß gemeldet
    own.struck = undefined;
    if (!mountOf(player)) return void ((t.pp = 0), hit(player, "§c", "on_foot"));
    return score(t, own, dimension, player, helmHit(player, heads, 1.15));
  }
  if (couched(player) < COUCH || !mountOf(player)) return undefined;
  const eye = player.getHeadLocation(), look = player.getViewDirection(), ease = player.inputInfo?.lastInputModeUsed === "Touch" ? 1.4 : 1;
  for (const head of heads) {
    const reach = (head.x - eye.x) * look.x + (head.y - eye.y) * look.y + (head.z - eye.z) * look.z;
    if (reach < REACH[0] || reach > REACH[1]) continue;
    const q = { x: eye.x + look.x * reach, y: eye.y + look.y * reach, z: eye.z + look.z * reach }, below = head.y - q.y;
    if (Math.hypot(q.x - head.x, q.z - head.z) <= BODY * ease && below >= -0.35 * ease && below <= BODY_LOW) return score(t, own, dimension, player, helmHit(player, heads, ease));
  }
  return undefined;
}
/** Geht die Blicklinie nah genug an der Mitte des Helms vorbei (wo er ist oder eben noch war)? */
function helmHit(player, heads, ease) {
  const eye = player.getHeadLocation(), look = player.getViewDirection();
  return heads.some(({ x, y, z }) => {
    const head = { x, y: y + 0.05, z }, reach = (head.x - eye.x) * look.x + (head.y - eye.y) * look.y + (head.z - eye.z) * look.z;
    return reach > 0 && far({ x: eye.x + look.x * reach, y: eye.y + look.y * reach, z: eye.z + look.z * reach }, head) <= HELM * ease;
  });
}
/** Zu langsam: keiner; sonst einer, im Galopp einer mehr, am Helm noch einer. */
export const points = (speed, helm) => (speed < MIN_SPEED ? 0 : 1 + (speed >= GALLOP ? 1 : 0) + (helm ? 1 : 0));
export const unhorseChance = skill => 0.5 - 0.3 * skill;
const hit = (player, color, key) => title(player, "§r", join(color, T(`hit.${key}`)), { fadeIn: 0, stay: 30, fadeOut: 10 });
/** Der Herold wertet den Stoß. */
function score(t, own, dimension, player, helm) {
  const n = points(speedOf(player), helm), p = own.knight.location, spot = helm ? own.trail[0] : { ...p, y: p.y + 0.9 };
  t.pp = n;
  sound(dimension, n ? "kingdomsatwar:entity.robber_knight.lance_hit" : "item.shield.block", spot, { volume: 1, pitch: n ? 1.05 : 0.7 });
  if (n >= 2) {
    sound(dimension, "kingdomsatwar:entity.robber_knight.lance_break", spot, { volume: 1, pitch: 1 });
    splinter(dimension, spot);
  }
  if (n === 3) {
    sound(dimension, "game.player.attack.strong", spot, { volume: 1, pitch: 1.2 });
    particle(dimension, "crit", spot, { count: 18, spread: 0.3, speed: 0.3 });
  }
  hit(player, n === 0 ? "§c" : n === 3 ? "§6" : "§e", n === 0 ? "weak" : n === 1 ? "shield" : n === 3 ? "master" : helm ? "helm" : "broken");
  if (n === 3 && (tests.unhorse ?? Math.random() < unhorseChance(skillOf(opponent(t))))) unhorse(t, own, dimension, player);
}
/** Nur für Proben: Ein Meisterstoß hebt ihn immer aus dem Sattel (`unhorse`), den Spieler hebt keiner heraus (`firm`). */
export const tests = { unhorse: undefined, firm: false };

/** Der Ritter fliegt aus dem Sattel: Er landet neben seinem Ross und sinkt auf ein Knie; das Ross läuft weiter. */
function unhorse(t, own, dimension, player) {
  const { knight, horse } = own, p = knight.location, s = Math.sign(t.side), away = at({ ...t.lists }, along(t.lists, p), side(t.lists, p) + s * 1.1);
  t.fallen = true;
  horse.getComponent("minecraft:rideable")?.ejectRider(knight);
  hands({ entity: knight }, 0);
  system.run(guard("Aus dem Sattel", () => {
    if (!knight.isValid) return;
    knight.teleport({ x: away.x, y: horse.isValid ? horse.location.y + 0.6 : p.y, z: away.z });
    knight.applyImpulse({ x: (away.x - p.x) * 0.25, y: 0.25, z: (away.z - p.z) * 0.25 });
    pose(knight, "kneel", true);
  }));
  sound(dimension, "game.player.attack.strong", p, { volume: 1, pitch: 0.6 });
  sound(dimension, "armor.equip_iron", p, { volume: 1, pitch: 0.7 });
  if (!player) return;
  title(player, join("§6", T("master")), join("§e", T("knight_unhorsed", nameOf(opponent(t), "§e"))), { fadeIn: 0, stay: 45, fadeOut: 12 });
  emit("feat", { player, id: "kingdoms/unhorse" });
}

/** Wo sie aneinander vorbei sind: der Stoß des Ritters, nach seinem Ruhm; ein Schild in der anderen Hand hilft. Die Lanzen sind stumpf, sie töten nicht. */
function strike(t, own, dimension, entry, player) {
  t.pk = 0;
  const l = t.lists, s = side(l, player.location), apart = Math.abs(s - t.side * LANE), skill = skillOf(entry), name = nameOf(entry, "§c"), horse = mountOf(player);
  if (t.fallen || !horse || s * t.side > 0 || apart < 1 || apart > 5.5 || Math.abs(player.location.y - own.knight.location.y) > 2.5) return;
  const p = player.location, spot = { ...p, y: p.y + 1.2 };
  if (Math.random() >= 0.45 + 0.4 * skill) {
    say(player, "§a", T("struck.miss", nameOf(entry, "§a")));
    sound(dimension, "item.trident.riptide_1", spot, { volume: 0.5, pitch: 1.6 });
    return;
  }
  let n = Math.random() < 0.08 + 0.17 * skill ? 3 : Math.random() < 0.35 + 0.25 * skill ? 2 : 1;
  const master = n === 3, shield = /shield$/.test(player.getComponent("minecraft:equippable")?.getEquipment("Offhand")?.typeId ?? "");
  if (shield && n > 1) n--;
  t.pk = n;
  sound(dimension, "kingdomsatwar:entity.robber_knight.lance_hit", spot, { volume: 1 });
  if (shield) sound(dimension, "item.shield.block", spot, { volume: 1, pitch: 0.9 });
  if (n >= 2) {
    sound(dimension, "kingdomsatwar:entity.robber_knight.lance_break", spot, { volume: 0.9 });
    splinter(dimension, spot);
  }
  const amount = Math.min(1 + n, (health(player)?.currentValue ?? 20) - 1);
  if (amount > 0) hurt(player, amount, own.knight);
  say(player, "§c", T(shield ? "struck.shield" : `struck.${n}`, name, n));
  if (!master || tests.firm || Math.random() >= (0.25 + 0.25 * skill) * (shield ? 0.4 : 1)) return;
  // aus dem Sattel gehoben
  t.thrown = true;
  horse.getComponent("minecraft:rideable")?.ejectRider(player);
  push(player, at(l, along(l, p), s - Math.sign(s)), 0.7, 0.35);
  effect(player, "slowness", 40, 2);
  sound(dimension, "game.player.attack.strong", spot, { volume: 1, pitch: 0.7 });
  title(player, join("§c", T("unhorsed")), join("§c", T("unhorsed.by", name)), { fadeIn: 2, stay: 40, fadeOut: 12 });
}
// Verletzen lässt er sich nicht (die Lanzen sind stumpf, der Herold zählt die Treffer), auch sein Ross nicht; und sein Stoß tötet niemanden
const LETHAL = new Set(["void", "selfDestruct", "override"]);
onDamage("Turnier", 1, hit => {
  if (LETHAL.has(hit.cause)) return;
  const { target } = hit;
  if (target.typeId === KNIGHT) hit.cancel = true;
  else if (target.typeId === "kingdomsatwar:warhorse" && target.getDynamicProperty(TIED)) hit.cancel = true;
  else return;
  if (hit.attacker?.typeId !== "minecraft:player" || target.typeId !== KNIGHT) return;
  const t = Object.values(store.data.running).find(one => one.knight === target.id && one.player === hit.attacker.id);
  if (t?.phase === "charge" && t.pp < 0 && !t.fallen && couched(hit.attacker) >= 0) liveOf(t).struck = hit.now;
});
onDamage("Stumpfe Lanzen", 290, hit => {
  if (hit.attacker?.typeId === KNIGHT) hit.amount = Math.min(hit.amount, Math.max(0, hit.health - 1));
});

// ------------------------------------------------------------------------------------------------ Nach dem Gang
function passOver(t, own, player) {
  const pp = Math.max(0, t.pp), pk = Math.max(0, t.pk);
  t.sp += pp;
  t.sk += pk;
  let won, judges = false;
  if (t.fallen || t.thrown) won = !!t.fallen && (!t.thrown || pp > pk);
  else if (t.pass + 1 >= PASSES && t.sp !== t.sk) won = t.sp > t.sk;
  else if (t.pass + 1 >= MAX_PASSES) [won, judges] = [false, true];
  if (player) say(player, T("pass_summary", t.pass + 1, pp, nameOf(opponent(t)), pk, t.sp, t.sk));
  if (won !== undefined) return boutOver(t, player, own.knight, won, judges);
  // weiter: Er wendet um das Ende der Schranke auf die andere Seite und wartet dort
  t.pass++;
  t.end = 1 - t.end;
  Object.assign(own, { route: uTurn(t.lists, t.end, t.side, false), pace: TROT, speed: 0 });
  t.side = -t.side;
  return go(t, "turn");
}
function result(t, own, dimension, player) {
  const { horse } = own;
  if (horse?.isValid) {
    if (t.timer === 40) {
      locate(t, own);
      const end = nearerEnd(t.lists, horse.location);
      Object.assign(own, { route: [[turnAt(t.lists, end) + out(end) * 14, own.s]], pace: ENTER });
    }
    if (own.route?.length) follow(t, own);
    else if (own.a !== undefined) stay(t, own, own.yaw);
  }
  if (t.timer < RESULT) return;
  dismiss(t);
  nextRound(t, player);
}

// ------------------------------------------------------------------------------------------------ Uhrwerk
system.runInterval(() => {
  const { running } = store.data;
  for (const id in running) {
    try {
      tick(running[id]);
    } catch (error) {
      report("Turnier", error);
      if ((liveOf(running[id]).faults = (liveOf(running[id]).faults ?? 0) + 1) > 20) abort(running[id], "board");
    }
  }
}, 1);
// Wer noch dasteht, obwohl sein Turnier längst vorbei ist, reitet davon; aufgestellte Ritter (Ei, Befehl) bekommen die Farben eines großen Reichs
kind(KNIGHT, {
  spawn: knight => later(1, () => knight.isValid && !knight.getDynamicProperty(TIED) && dress(knight, pick(greatRealms()), randInt(0, 1)), "Schauritter"),
  load: knight => leave(knight),
});
kind("kingdomsatwar:warhorse", { load: horse => leave(horse) });
function leave(entity) {
  if (!entity.getDynamicProperty(TIED)) return;
  later(100, () => entity.isValid && !Object.values(store.data.running).some(t => t.knight === entity.id || t.horse === entity.id) && entity.remove(), "Turnier vorbei");
}
tappable(KNIGHT, (knight, player) => {
  const p = knight.nameTag || T("knight_name", "?", "?");
  actionbar(player, "§6", T(`knight_says.${(Math.floor(system.currentTick / 200) + knight.id.length) % 4}`, { text: String(p) }));
});
// Sein Ross lässt sich weder besteigen noch füttern oder anbinden
world.beforeEvents.playerInteractWithEntity.subscribe(event => {
  if (event.target?.typeId === "kingdomsatwar:warhorse" && event.target.getDynamicProperty(TIED)) event.cancel = true;
});
