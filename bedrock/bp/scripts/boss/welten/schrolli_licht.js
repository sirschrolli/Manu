// Schrollis Handwerkszeug: Gestalt und Maße, Schweben und Schreiten, Strahlen, Speere, Säulen und Ringe aus Licht – und seine Stimme. Die Künste selbst
// stehen in schrolli_himmel.js (Luft), schrolli_klinge.js (Boden), schrolli_wahr.js und schrolli_sonne.js (Wahre Gestalt, der Allmächtige).
// Zeiten in Ticks seit Beginn der Kunst, wie in Java (SchrolliAttacks).
import { attack, bossCard, fx, height, middle, midst, over, segmentDistance, stands, unit, wrap } from "../core/index.js";
import { scene } from "../../core/screen.js";
import { join, t, tell, title } from "../../core/text.js";
import { dist, flat, lerp, rand, randInt } from "../../core/vec.js";
import { conceal, flash, groundWave } from "./common.js";
import { dart, prop, propsOf } from "./props.js";

export const VOICE = "kingdomsatwar:entity.schrolli";
/** Farben des Lichts: Nummer der Gestalt (tools/kaw/schrolli.py, LIGHT) und Farbwert für die Funken. */
export const GOLD = 0, WHITE = 1, HOLY = 2, AMBER = 3, COSMIC = 4, CYAN = 5, ROSE = 6, EMBER = 7;
export const HEX = [0xffd24a, 0xfff6d8, 0xffe89a, 0xffa838, 0xb070ff, 0x80e8ff, 0xff80c8, 0xff5a20];
/** Geschosse (schoepferlicht): Speer, Feder, Pfeil, Heiligenschein, Weltkugel, vier Welten, Sonne, Stern. */
export const SHOT = "schoepferlicht", SPEAR = 0, FEATHER = 1, BOLT = 2, DISC = 3, GLOBE = 4, WORLDS = [6, 7, 5, 8], SUN = 11, STAR = 12;
const RAD = Math.PI / 180, TAU = Math.PI * 2;

// ---------------------------------------------------------------------------------------------------------------- Gestalt, Stelle, Stimme
/** 1 der Schöpfer, 2 die Wahre Gestalt, 3 der Allmächtige. */
export const form = boss => boss.data.keep?.form ?? 1;
export const truly = boss => form(boss) > 1;
export const almighty = boss => form(boss) > 2;
/** So groß ist er gerade (1, 1,3, 1,55). */
export const grown = boss => [1, 1.3, 1.55][form(boss) - 1];
/** Am Boden, mit der Klinge? */
export const grounded = boss => boss.mode !== "air";
/**
 * Er leuchtet auf, oder das Leuchten vergeht wieder: `slow` 0 in einem Wimpernschlag, 1 in Sekunden (Aufstieg), 2 noch langsamer (Vergehen) – wie SchrolliRenderer.flash.
 * Dem Gerät sagen es zwei Haltungen, für die er kein eigenes Bild hat (tools/kaw/schrolli.py, p_flash).
 */
export function shine(boss, on, slow = 0) {
  boss.pose("wing", slow > 0);
  boss.pose("attack_time", slow > 1);
  boss.pose("flash", on);
}
/** Eine Stelle an seinem Körper: rechts, hoch, vor – in Blöcken bei normaler Größe. */
export function at(boss, right, up, ahead) {
  const s = grown(boss);
  return boss.point(-right * s, up * s, ahead * s);
}
export const scepter = boss => at(boss, 0.95, 5, 0.8);
export const orbHand = boss => at(boss, -1, 3.4, 1.2);
export const eyes = boss => at(boss, 0, 5.55, 0.5);
/** Waagerechte Richtung zu einem Winkel in Grad (0 = Süden, wie der Blick der Wesen). */
export const dirOf = yaw => ({ x: -Math.sin(yaw * RAD), y: 0, z: Math.cos(yaw * RAD) });
export const yawTo = (a, b) => Math.atan2(a.x - b.x, b.z - a.z) / RAD;
export const plus = (p, d, s = 1, up = 0) => ({ x: p.x + d.x * s, y: p.y + up, z: p.z + d.z * s });
export const raised = (p, up) => ({ x: p.x, y: p.y + up, z: p.z });
/** Waagerechte Richtung zu einem Punkt. */
export function toward(boss, p) {
  const x = p.x - boss.pos.x, z = p.z - boss.pos.z, l = Math.hypot(x, z);
  return l < 0.01 ? { ...boss.forward, y: 0 } : { x: x / l, y: 0, z: z / l };
}
/** Der Boden dort, wohin ein Wesen in `ticks` Ticks läuft. */
export function lead(boss, e, ticks) {
  const v = e.getVelocity(), l = e.location;
  return boss.ground({ x: l.x + v.x * ticks, y: l.y, z: l.z + v.z * ticks }, 3, 48);
}
/** Ein zufälliger Punkt im Kreis um `c` (auf dem Boden). */
export function around(boss, c, far, near = 0) {
  const a = Math.random() * TAU, r = near + Math.sqrt(Math.random()) * (far - near);
  return boss.ground({ x: c.x + Math.cos(a) * r, y: c.y, z: c.z + Math.sin(a) * r }, 6, 48);
}
/** Höchstens `most` seiner Gegner, zufällig gewählt. */
export function sample(boss, most) {
  const all = [...boss.foes.all()];
  for (let i = all.length - 1; i > 0; i--) {
    const k = randInt(0, i);
    [all[i], all[k]] = [all[k], all[i]];
  }
  return all.slice(0, most);
}
/** Nicht über den Rand seines Hofs hinaus (die Säulen stehen auf 35). */
export const inCourt = (boss, p) => (flat(p, boss.arena) <= 33 ? p : boss.ground(boss.inside(p, 33), 6, 48));

/** Helle Töne werden gestaucht: Er klingt nie schrill. */
export const snd = (boss, name, volume = 2, pitch = 1, where) => boss.sound(`${VOICE}.${name}`, volume, pitch > 1 ? 1 + (pitch - 1) * 0.35 : pitch, where ?? raised(boss.pos, 3));
const hearers = boss => boss.dimension.getPlayers({ location: boss.pos, maxDistance: 160 });
/** Eine Zeile Schrollis für alle im Hof, dazu ein Chorakkord. */
export function speak(boss, line) {
  const color = ["§e", "§d", "§6"][form(boss) - 1];
  for (const player of hearers(boss)) tell(player, `${color}§l`, t("boss.kingdomsatwar.schrolli.speaker"), "§r §g§o", t(`entity.kingdomsatwar.schrolli.line.${line}`));
  snd(boss, "voice", 4, [1, 0.8, 0.7][form(boss) - 1]);
}
/** Nur beim ersten Mal. */
export function speakOnce(boss, line) {
  const said = (boss.data.said ??= {});
  if (said[line]) return;
  said[line] = true;
  speak(boss, line);
}
export const word = name => t(`entity.kingdomsatwar.schrolli.${name}`);
/** Große Schrift für alle im Hof; `bar`: die Leiste der neuen Gestalt – dann erscheint ihre Karte. */
export function headline(boss, color, main, sub, stay = 60, bar = "") {
  for (const player of hearers(boss)) title(player, join(color, main), sub && join(...sub), { fadeIn: 8, stay, fadeOut: 20, draw: bossCard(bar) });
}
/** Weißes Licht hüllt den Blick eines Spielers ein (Sekunden). */
export function whiten(player, { rise = 0.2, hold = 0.2, fall = 0.8 } = {}) {
  try {
    player.camera.fade({ fadeColor: { red: 1, green: 0.98, blue: 0.92 }, fadeTime: { fadeInTime: rise, holdTime: hold, fadeOutTime: fall } });
  } catch {
    // gerade ohne Kamera
  }
}
/** Der Hof wechselt: weißes Licht über allem, und wenn es am hellsten ist, steht darin der Name der neuen Bühne (CreatorClient; gemalt in tools/kaw/szenen.py, `stage`,
 *  mit denselben Zeiten). */
export function curtain(player, name, seconds) {
  whiten(player, seconds);
  const ticks = Math.round((seconds.rise + seconds.hold + seconds.fall) * 20), key = `arena.kingdomsatwar.creation.${name}`;
  if (!scene(player, name, ticks + 4)) title(player, t(key), t(`${key}.subtitle`), { fadeIn: 8, stay: ticks - 30, fadeOut: 8 });
}

// ---------------------------------------------------------------------------------------------------------------- Bewegung
/** Lenkt ihn weich zu einem Punkt: Schub, Höchsttempo (Blöcke je Tick), mit dem Schwung von eben. */
export function steer(boss, want, accel, most) {
  const { pos, vel } = boss, d = { x: want.x - pos.x, y: want.y - pos.y, z: want.z - pos.z }, l = Math.hypot(d.x, d.y, d.z), k = l < 1e-3 ? 0 : Math.min(l, 4) * accel * 0.25 / l;
  const v = { x: vel.x * 0.88 + d.x * k, y: vel.y * 0.88 + d.y * k, z: vel.z * 0.88 + d.z * k }, s = Math.hypot(v.x, v.y, v.z), f = s > most ? most / s : 1;
  boss.vel = { x: v.x * f, y: v.y * f, z: v.z * f };
}
/** Dreht ihn um so viele Grad weiter. */
export const turnBy = (boss, degrees) => (boss.yaw = wrap(boss.yaw + degrees));
export const slow = (boss, f) => (boss.vel = { x: boss.vel.x * f, y: boss.vel.y * f, z: boss.vel.z * f });
/** Zieht in `radius` Blöcken Abstand und `height` Blöcken Höhe seine Kreise um das Ziel. */
export function hover(boss, target, radius, height) {
  const a = boss.age * (truly(boss) ? 0.022 : 0.016), l = target.location;
  if (boss.age % 4 === 0 || boss.data.floorOf !== target.id) {
    boss.data.floor = boss.ground(l, 3, 48).y;
    boss.data.floorOf = target.id;
  }
  const want = boss.inside({ x: l.x + Math.cos(a) * radius, y: boss.data.floor + height + Math.sin(boss.age * 0.05) * 1.2, z: l.z + Math.sin(a) * radius }, 60);
  steer(boss, want, 0.06, [0.65, 0.85, 1][form(boss) - 1]);
}
/** … und behält es dabei im Blick (die Haltung der meisten Künste). */
export function keepNear(boss, target, radius, height) {
  hover(boss, target, radius, height);
  boss.turnTo(target.location, 10);
}
/** Schwebt über der Mitte seines Hofs. */
export const above = (boss, height, accel = 0.06, most = 0.6) => steer(boss, raised(boss.arena, height), accel, most);
/** Schreitet (sanft beschleunigt), nicht über den Rand seines Hofs hinaus. Die Füße hält `stick` am Boden. */
export function walk(boss, dir, speed = 1) {
  const { vel, pos } = boss, c = boss.arena;
  const v = { x: vel.x * 0.7 + dir.x * speed * 0.3, y: vel.y, z: vel.z * 0.7 + dir.z * speed * 0.3 }, next = { x: pos.x + v.x, z: pos.z + v.z }, d = flat(next, c), limit = 34;
  if (d > limit) {
    v.x += (c.x - next.x) / d * (d - limit);
    v.z += (c.z - next.z) / d * (d - limit);
  }
  boss.vel = v;
}
export const still = boss => walk(boss, { x: 0, z: 0 }, 0);
export function stick(boss) {
  const y = boss.ground(boss.pos, 3, 48).y - boss.pos.y;
  boss.vel = { x: boss.vel.x, y: Math.max(-1.6, Math.min(1.6, y)), z: boss.vel.z };
}
/** Auf einer Bahn: Anteil 0 … 1 zwischen zwei Punkten. */
export const along = (boss, a, b, k) => boss.glide(lerp(a, b, k));

// ---------------------------------------------------------------------------------------------------------------- Funken
export const sparks = (boss, p, n, spread = 0.5, speed = 3, color = HEX[GOLD]) => fx.burst(boss.dimension, "star", p, { n: Math.min(60, n), radius: spread, speed, lift: 0.5, size: 0.3, ticks: 20, color });
/** Licht strömt von allen Seiten auf eine Stelle zu. */
export const gather = (boss, p, radius, n = 8, color = HEX[WHITE]) => fx.burst(boss.dimension, "glow", p, { n, radius, speed: -radius * 1.35, drag: 0, size: 0.26, ticks: 14, color });
export const glare = (boss, p, color, size = 4, ticks = 7) => flash(boss.dimension, p, HEX[color], size, ticks);
export const circle = (boss, p, radius, ticks, color) => fx.circle(boss.dimension, p, radius, ticks, { color: HEX[color] });
/** Staub vom Boden, im Kreis. */
export const dust = (boss, p, radius, n = 16) => fx.ring(boss.dimension, "dust", raised(p, 0.2), radius, { n, grow: 3, up: 1.5, size: 0.5, ticks: 16 });
/** Ein Riss läuft über den Boden: ein gezackter Spalt, in dem Licht glüht. */
export function fissure(boss, a, b, color, width = 1, ticks = 40) {
  const d = flat(a, b), n = Math.max(2, Math.min(10, Math.round(d / 3.2)));
  fx.line(boss.dimension, "glow", raised(a, 0.12), raised(b, 0.12), { n: d * 3, spread: width * 0.22, size: 0.32 * width, ticks, up: 0.1, color: HEX[color] });
  for (let i = 0; i < n; i++) fx.flat(boss.dimension, "cracks", lerp(a, b, (i + 0.5) / n), width * 1.5, width * 1.7, ticks, { color: HEX[color], alpha: 0.95, angle: randInt(0, 360) });
}

// ---------------------------------------------------------------------------------------------------------------- Licht, das trifft
/** Eine Säule aus Licht: trifft alles in ihr und schleudert es hoch. Von vielen zugleich erklingt nur eine. */
export function pillar(boss, p, radius, height, damage, color) {
  const { dimension } = boss;
  fx.pillar(dimension, p, radius, height, 18, HEX[color]);
  glare(boss, raised(p, 1), color, radius * 1.2, 5);
  if (boss.data.pillarAt !== boss.age) {
    boss.data.pillarAt = boss.age;
    snd(boss, "pillar", 2.4, rand(0.85, 1.15), p);
  }
  for (const e of boss.around(p, radius + 0.3, height)) {
    if (e.location.y < p.y - 1.5) continue;
    boss.hit([e], { damage, cause: "magic" });
    boss.fling(e, { x: 0, y: 0.8, z: 0 });
  }
}
/** Erst der Kreis, nach `fuse` Ticks bricht die Säule hervor. */
export function warnPillar(boss, p, radius, fuse, damage, color, height = 26) {
  circle(boss, p, radius, fuse, color);
  boss.after(fuse, () => pillar(boss, p, radius, height, damage, color));
}
/** Ein Ring rollt über den Boden (springen!): Anfang, Tempo und Dauer wie in Java. */
export const ring = (boss, p, { size = 2, speed = 0.6, life = 30, damage, color = GOLD, hit = new Set() }) =>
  groundWave(boss, p, { from: size, to: size + speed * life, speed, damage, up: 0.35, out: 0.7, tall: 0.9, band: 0.7, cause: "magic", color: HEX[color], sprite: "star", hit });
/** Ein Ring in Kopfhöhe (ducken!). */
export function highRing(boss, p, { size = 2, speed = 0.6, life = 30, damage, color = CYAN, hit = new Set() }) {
  fx.wave(boss.dimension, raised(p, 1.5), size, size + speed * life, life, { color: HEX[color], sprite: "glow", height: 0.3 });
  boss.during(life + fx.DELAY, i => {
    const r = size + speed * (i + 1 - fx.DELAY);           // (er trifft, wenn man ihn bei sich sieht)
    if (r > size) for (const e of boss.around(p, r + 1.2, 4)) {
      const d = flat(e.location, p), tall = e.isSneaking || e.isSwimming ? 1.5 : 1.8;
      if (hit.has(e.id) || Math.abs(d - r) > 0.9 || e.location.y + tall < p.y + 1.62 || e.location.y > p.y + 2.4) continue;
      boss.hit([e], { damage, cause: "magic", push: [0.7, 0.35], from: p, once: hit });
    }
  });
}
/** Zerspringt in Licht: Schaden nach Nähe. */
export function burst(boss, p, radius, damage, color, { least = 0.4, away = 0.8, up = 0.4, sound = "blast", afflict } = {}) {
  glare(boss, p, color, radius * 1.3, 7);
  sparks(boss, p, 16 + radius * 7, radius * 0.35, 5, HEX[color]);
  if (sound) snd(boss, sound, radius > 4 ? 4 : 2.2, rand(0.9, 1.2), p);
  for (const e of inBall(boss, p, radius + 0.6)) {
    const f = Math.max(least, 1 - dist(middle(e), p) / (radius + 0.6));
    boss.hit([e], { damage: damage * f, cause: "magic", push: [away * f, up * f], from: p, afflict });
  }
}
/** Alle in einer Kugel um `p`. */
export const inBall = (boss, p, radius) => boss.foes.all().filter(stands((l, e) => dist(midst(l, e), p) <= radius));
/** Kommt der Strahl von `a` nach `b` seinen Füßen, seiner Mitte oder seinem Kopf näher als `width`? */
const grazes = (e, a, b, width) => [0.3, height(e) * 0.5, height(e) - 0.2].some(tall => segmentDistance(raised(e.location, tall), a, b) <= width);
/** Wer gerade einen Strahl berührt; `seen` merkt sich je Wesen, ab wann er ihn wieder trifft. */
export function rake(boss, a, b, width, damage, { rest = 4, seen, burn = 0, up = 0 }) {
  for (const e of boss.foes.all()) {
    if ((seen.get(e.id) ?? 0) > boss.age || !grazes(e, a, b, width)) continue;
    seen.set(e.id, boss.age + rest);
    boss.hit([e], { damage, cause: "magic" });
    if (burn) e.setOnFire(burn, true);
    if (up) boss.fling(e, { x: 0, y: up, z: 0 });
  }
}
/** Zieht ihn zu einer Stelle (Blöcke je Tick). */
export function pull(boss, e, p, strength, rise = 0.3) {
  const m = middle(e), d = { x: p.x - m.x, y: p.y - m.y, z: p.z - m.z }, l = Math.hypot(d.x, d.y, d.z);
  if (l > 0.5) boss.fling(e, { x: d.x / l * strength, y: d.y / l * strength * rise, z: d.z / l * strength });
}

/**
 * Ein Strahl aus Licht (Requisite „lichtstrahl“): `span(von, bis)` legt ihn, `thick(breite)`. Er verlischt mit der Kunst. `width`: Blöcke.
 */
export function ray(boss, color, from, to, { width = 1, life = 40, kind = "strahl" } = {}) {
  const p = prop(boss, "lichtstrahl", from, { kind, life });
  if (!p) return undefined;
  if (color) p.look(color);
  p.thick = w => p.valid && p.entity.setProperty("kingdomsatwar:dicke", w);
  p.span = (a, b) => {
    if (!p.valid) return;
    p.from = a;
    p.till = b;
    p.go(a);
    p.aim({ x: b.x - a.x, y: b.y - a.y, z: b.z - a.z }, true);
    const far = Math.min(96, Math.round(dist(a, b) * 20) / 20);
    if (far !== p.far) p.entity.setProperty("kingdomsatwar:laenge", (p.far = far));
  };
  p.thick(width);
  p.span(from, to);
  p.entity.setRotation({ x: p.pitch, y: p.yaw });
  return p;
}
/** Etwas aus Licht, das er bewegt: Welt, Sonne, Stern … `size` wächst im Client weich. */
export function light(boss, look, p, { size = 1, kind = "licht", life = 200, ...more } = {}) {
  const q = prop(boss, SHOT, p, { kind, life, ...more });
  if (!q) return undefined;
  if (look) q.look(look);
  q.grow = s => q.valid && q.entity.setProperty("kingdomsatwar:size", s);
  q.grow(size);
  return q;
}
/** Ein Schwarzes Loch (nur zu sehen). */
export function hole(boss, p, { size = 3, life = 60, kind = "loch" } = {}) {
  const q = prop(boss, "schwarzesloch", p, { kind, life });
  if (!q) return undefined;
  q.grow = s => q.valid && q.entity.setProperty("kingdomsatwar:size", s);
  q.grow(size);
  return q;
}
/**
 * Ein Lichtspeer: Er schwebt, die Spitze auf sein Ziel, und stößt nach `wait` Ticks zu. `mark`: fester Punkt statt eines Ziels (er vergeht gleich dahinter).
 */
export function spear(boss, p, target, { wait = 20, damage = 14, speed = 2, mark } = {}) {
  const goal = () => mark ?? (target?.isValid ? middle(target) : undefined), first = goal() ?? raised(boss.pos, 0), far = mark ? Math.ceil(dist(p, mark) / speed) + 2 : 70;
  const q = dart(boss, SHOT, p, { x: 0, y: -1, z: 0 }, 0, {
    kind: "speer", damage, cause: "entityAttack", push: [0.5, 0.15], size: 0.35, life: wait + far, spark: undefined,
    guide(s, i) {
      if (i < wait) {
        const g = goal();
        if (g && !mark) s.aim(g);
        return;
      }
      if (i > wait) {
        if (i % 2 === 0) fx.line(s.dimension, "glow", s.at, { x: s.at.x - s.v.x, y: s.at.y - s.v.y, z: s.at.z - s.v.z }, { n: 3, size: 0.24, ticks: 7, spread: 0.04, color: HEX[HOLY] });
        return;
      }
      let g = goal();
      if (g && !mark) {
        const v = target.getVelocity(), travel = dist(g, s.at) / speed * 0.7;
        g = { x: g.x + v.x * travel, y: g.y, z: g.z + v.z * travel };
      }
      const d = g ? unit({ x: g.x - s.at.x, y: g.y - s.at.y, z: g.z - s.at.z }) : { x: 0, y: -1, z: 0 };
      s.v = { x: d.x * speed, y: d.y * speed, z: d.z * speed };
      snd(boss, "spear_fly", 1.4, rand(0.9, 1.2), s.at);
    },
    land: (s, end) => fx.burst(s.dimension, "star", end, { n: 8, radius: 0.15, speed: 3, size: 0.26, ticks: 12, color: HEX[HOLY] }),
  });
  if (!q) return undefined;
  q.end = undefined;
  q.aim(first);
  q.entity.setRotation({ x: q.pitch, y: q.yaw });
  return q;
}
/** Etwas stürzt aus dem Himmel genau auf `mark`: ein Stern oder eine kleine Sonne. */
export function falling(boss, mark, { look = STAR, size = 1, height = 30, speed = 1.15, radius = 2.6, damage = 12, color = GOLD, then }) {
  const a = Math.random() * TAU, off = height * 0.15, top = { x: mark.x + Math.cos(a) * off, y: mark.y + height, z: mark.z + Math.sin(a) * off }, ticks = Math.round(dist(top, mark) / speed);
  light(boss, look, top, {
    size, kind: "sturz", life: ticks,
    tick(q, i) {
      q.go(lerp(top, mark, Math.min(1, i / ticks)));
      if (i % 2 === 0) fx.burst(q.dimension, look === STAR ? "star" : "flame", q.at, { n: 2, radius: 0.25, speed: 0.4, size: 0.34, ticks: 12, color: look === STAR ? HEX[HOLY] : undefined });
    },
    end() {
      burst(boss, raised(mark, 0.5), radius, damage, color, { sound: look === STAR ? "star" : "blast" });
      then?.(mark);
    },
  });
  return ticks;
}
/** Eine Sichel aus Licht gleitet über den Boden (springen!). `span`: Breite. */
const BULGE = 1.1;
export function sickle(boss, from, yaw, { span = 8, speed = 0.85, life = 34, damage = 14, color = HOLY } = {}) {
  const f = dirOf(yaw), side = { x: -f.z, z: f.x }, half = span / 2, struck = new Set();
  const p = prop(boss, "lichtsichel", from, {
    kind: "sichel", life, yaw,
    tick(q, i) {
      const c = boss.ground({ x: q.at.x + f.x * speed, y: q.at.y, z: q.at.z + f.z * speed }, 2, 6);
      q.go(raised(c, 0.1));
      if (i % 3 === 0) {
        const x = rand(-0.9, 0.9), s = BULGE * (1 - x * x) - 0.2;
        fx.burst(q.dimension, "star", { x: c.x + side.x * x * half + f.x * s, y: c.y + 0.8, z: c.z + side.z * x * half + f.z * s }, { n: 2, radius: 0.2, speed: 0.5, size: 0.24, ticks: 14, color: HEX[color] });
      }
      if (i < fx.DELAY) return;
      const seen = { x: c.x - f.x * speed * fx.DELAY, y: c.y, z: c.z - f.z * speed * fx.DELAY };           // (sie trifft, wo man sie sieht)
      for (const e of boss.around(seen, half + 1.6, 2.2)) {
        const l = e.location, rx = l.x - seen.x, rz = l.z - seen.z, across = rx * side.x + rz * side.z, up = l.y - c.y;
        if (struck.has(e.id) || Math.abs(across) > half + 0.3 || up < -1 || over(e, c.y, 1.1)) continue;
        const x = Math.max(-1, Math.min(1, across / half)), ahead = rx * f.x + rz * f.z - BULGE * (1 - x * x);
        if (ahead < -1.2 || ahead > 0.8) continue;
        boss.hit([e], { damage, cause: "magic", once: struck });
        boss.fling(e, { x: f.x * 0.6, y: 0.35, z: f.z * 0.6 });
      }
    },
  });
  if (!p) return;
  if (color) p.look(color);
  p.entity.setProperty("kingdomsatwar:size", span / 8);
}
/** Die Spur eines Hiebs: Bogen aus Licht vor ihm. `tilt`: Neigung in Grad (positiv: rechts hoch, links tief), `right`: Er kommt von rechts. */
export function trail(boss, { yaw = boss.yaw, tilt = 0, right = true, size = 1, up = 3.2, color } = {}) {
  const p = prop(boss, "lichthieb", at(boss, 0, up, 0), { kind: "hieb", life: 7, yaw });
  if (!p) return;
  p.look(color ?? [HOLY, COSMIC, EMBER][form(boss) - 1]);
  p.entity.setProperty("kingdomsatwar:kipp", tilt);
  p.entity.setProperty("kingdomsatwar:size", size * grown(boss));
  if (right) p.stage(1);
}

// ---------------------------------------------------------------------------------------------------------------- eine Kunst anmelden
/** Was mit der Kunst vergeht: Strahlen, Markierungen, was er noch hält. */
const MARKS = new Set(["strahl", "sonne", "stern", "welt", "loch", "kaefig"]);
export function tidy(boss) {
  for (const p of propsOf(boss)) if (MARKS.has(p.kind)) p.remove();
  if (boss.data.hidden) conceal(boss, "all", false);
}
/** War das eine seiner letzten `n` Künste? */
const recent = (boss, name, n) => (boss.data.recent ?? []).slice(0, n).includes(name);
/** In der Luft: So viele Künste seit der letzten Landung; am Boden: so viele in dieser Haltung, so viele sollen es werden. */
export const stance = boss => (boss.data.stance ??= { air: 0, low: 0, budget: 3 });
/** Muss er sich gleich emporschwingen? */
export const mustRise = (boss, target) => stance(boss).low >= stance(boss).budget || forced(boss) !== undefined || target.location.y - boss.pos.y > 8;
/** Künste, die zu ihrer Zeit kommen müssen. */
const TIMES = { 2: [["supernova", 0.6], ["apocalypse", 0.45], ["recreation", 0.25]], 3: [["solar", 0.66], ["solar2", 0.25]] };
export function forced(boss) {
  const done = boss.data.keep?.done ?? "", found = TIMES[form(boss)]?.find(([name, share]) => boss.share < share && !done.includes(`${name};`));
  return found?.[0];
}
/**
 * Eine Kunst: `n` ist ihre Nummer in SchrolliEntity.Attack (so heißt auch ihre Geste), `ticks` ihre Dauer; `tick(boss, target, t, run)` zählt ab 1 wie in
 * Java. `where`: "air" oder "ground"; `plain`: zählt nicht als Kunst (Landung, Aufschwung, Gegenschlag).
 */
export const art = (name, n, ticks, { weight = 1, where = "air", tick, start, stop, plain, clip = `attack_${n}`, ...more }) => attack({
  name, clip, ticks, cooldown: 0, steady: true, turn: 0, holds: false, where, ...more,
  weight(boss, target, d) {
    if (!plain && (recent(boss, name, where === "air" ? 3 : 2) || (where === "ground" && mustRise(boss, target)))) return 0;
    return typeof weight === "function" ? weight(boss, target, d) : weight;
  },
  start(boss, target, run) {
    if (!plain) boss.data.recent = [name, ...(boss.data.recent ?? [])].slice(0, 4);
    run.seen = new Map();
    start?.(boss, target, run);
  },
  tick: (boss, target, i, run) => tick(boss, target, i + 1, run),
  stop(boss, run) {
    if (!plain) stance(boss)[where === "air" ? "air" : "low"]++;
    stop?.(boss, run);
    tidy(boss);
  },
});
