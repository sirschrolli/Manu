// Die Künste des Allmächtigen: Sonnensturz, Prismenkäfig, Klingenkranz, Sonneneruption und – zu ihrer Zeit, bei zwei Dritteln und bei einem Viertel – das
// Gericht der Sonne.
import { fx } from "../core/index.js";
import { actionbar } from "../../core/text.js";
import { flat, rand } from "../../core/vec.js";
import { touches } from "./props.js";
import { scorch } from "./schrolli_wahr.js";
import {
  AMBER, CYAN, EMBER, GOLD, HEX, HOLY, ROSE, STAR, SUN, WHITE, above, almighty, around, art, at, circle, dirOf, falling, gather, glare, headline, keepNear, lead, light, plus, raised, ray, sample, snd, sparks, speak,
  spear, warnPillar, word, turnBy,
} from "./schrolli_licht.js";

const RAD = Math.PI / 180, own = weight => boss => (almighty(boss) ? weight : 0);

/** Sonnensturz: Kleine Sonnen stürzen nacheinander auf leuchtende Kreise und lassen Glut zurück. */
const sunfall = art("sunfall", 42, 132, {
  weight: own(4),
  tick(boss, target, t) {
    keepNear(boss, target, 14, 13);
    if (t === 1) snd(boss, "charge", 4, 0.8);
    if (t < 16 || t > 106 || (t - 16) % 9) return;
    const [e] = Math.random() < 0.75 ? sample(boss, 1) : [], mark = e ? lead(boss, e, 20) : around(boss, boss.arena, 30, 4);
    circle(boss, mark, 4.6, falling(boss, mark, { look: SUN, size: 0.48, speed: 1.25, radius: 4.6, damage: 18, color: EMBER, then: p => scorch(boss, p, 3.2, 60) }), EMBER);
    snd(boss, "tick", 2, 0.7 + (t - 16) * 0.006);
  },
});

/**
 * Prismenkäfig: Sechs Prismen erscheinen im Kreis um die Mitte, zwischen ihnen spannen sich Strahlen – erst dünn, dann gleißend. Der Käfig dreht sich,
 * zieht sich zusammen und weitet sich wieder; die Strahlen liegen dicht über dem Boden: darüberspringen!
 */
const ARM = 32, END = 162, TINT = [CYAN, ROSE, GOLD];
const prism = art("prism", 43, 176, {
  weight: own(3),
  tick(boss, target, t, run) {
    const hub = raised(boss.ground(boss.arena, 2, 12), 0.7);
    above(boss, 14, 0.06, 0.5);
    turnBy(boss, 3);
    if (t === 1) {
      snd(boss, "charge", 4, 1.1);
      run.sweep = Math.random() * 60;
      run.dir = Math.random() < 0.5 ? 1 : -1;
    }
    if (t < 10 || t > END) return;
    // zweimal zur Mitte und zurück
    const r = t < ARM ? 26 : 16 + 10 * Math.cos((t - ARM) / (END - ARM) * Math.PI * 4), spots = Array.from({ length: 6 }, (_, i) => plus(hub, dirOf(run.sweep + i * 60), r));
    if (t === 10) {
      run.stars = spots.map(p => light(boss, STAR, p, { size: 1.6, kind: "stern", life: END - 4 }));
      run.rays = spots.map((p, i) => ray(boss, GOLD, p, spots[(i + 1) % 6], { width: 0.1, life: ARM - 9 }));
      snd(boss, "halo", 3, 1.8);
    }
    if (t === ARM) {
      run.rays.forEach(p => p?.remove());
      run.rays = spots.map((p, i) => ray(boss, TINT[i % 3], p, spots[(i + 1) % 6], { width: 0.7, life: END - ARM + 2 }));
      snd(boss, "beam", 5, 1.2);
    }
    if (t === 97) {
      run.dir = -run.dir;
      snd(boss, "halo", 3, 1.4);
    }
    if (t > ARM) run.sweep += run.dir * 1.35;
    run.stars.forEach((p, i) => p?.valid && p.go(spots[i]));
    run.rays.forEach((p, i) => p?.span(spots[i], spots[(i + 1) % 6]));
    if (t > ARM) for (const e of boss.around(hub, r + 2, 3)) {
      if (e.location.y > hub.y + 0.35 || (run.seen.get(e.id) ?? 0) > t || !spots.some((p, i) => touches(e, p, spots[(i + 1) % 6], 0.55))) continue;         // drübergesprungen
      run.seen.set(e.id, t + 10);
      boss.hit([e], { damage: 10, cause: "magic" });
      boss.fling(e, { x: 0, y: 0.55, z: 0 });
    }
    if (t > ARM && (t - ARM) % 30 === 0) snd(boss, "beam", 3, 1.1);
    if (t !== END) return;
    for (const p of spots) {
      glare(boss, p, WHITE, 3);
      sparks(boss, p, 14, 0.6, 4);
    }
    run.rays.forEach(p => p?.remove());
  },
});

/** Klingenkranz: Um jeden Gegner ein Kranz aus Speeren – mit einer Lücke. Nach einem Atemzug stoßen alle zugleich hinein. Drei Kränze, jeder enger. */
const WAVES = [8, 44, 78], HOLD = [28, 24, 20], COUNT = 16;
const blades = art("blades", 44, 112, {
  weight: own(4),
  tick(boss, target, t) {
    keepNear(boss, target, 15, 10);
    const w = WAVES.indexOf(t);
    if (w < 0) return;
    snd(boss, "charge", 3, 1.3 + w * 0.15);
    const radius = 6 - w * 0.8;
    for (const e of sample(boss, 5)) {
      const c = raised(e.location, 1), gap = Math.floor(Math.random() * COUNT), spot = (k, up) => ({ x: c.x + Math.cos(k * 2 * Math.PI / COUNT) * radius, y: c.y + up, z: c.z + Math.sin(k * 2 * Math.PI / COUNT) * radius });
      for (let k = 0; k < COUNT; k++) if (k !== gap && k !== (gap + 1) % COUNT) spear(boss, spot(k, 0.2 + k % 2 * 0.5), undefined, { wait: HOLD[w], damage: 9, speed: 1.5 + w * 0.25, mark: c });
      // die Lücke leuchtet: dort hinaus!
      const out = boss.ground(spot(gap + 0.5, 0), 2, 12);
      fx.pillar(boss.dimension, out, 0.9, 4, HOLD[w], HEX[CYAN]);
      sparks(boss, raised(out, 1), 10, 0.4, 1, HEX[CYAN]);
    }
  },
});

/** Sonneneruption: Wände aus Glut wandern über den Hof, eine nach der anderen aus anderer Richtung – jede mit einer Lücke. Durch die Lücke! */
const WALLS = [12, 46], STEP = 5, GRID = 5;
const flare = art("flare", 45, 124, {
  weight: own(4),
  start: (boss, target, run) => (run.walls = WALLS.map((_, w) => ({ yaw: Math.random() * 360 + w * 90, gap: rand(-15, 15), drift: Math.random() < 0.5 ? 1 : -1 }))),
  tick(boss, target, t, run) {
    keepNear(boss, target, 16, 13);
    if (t === 1) snd(boss, "charge", 4, 0.7);
    const c = boss.arena;
    WALLS.forEach((begin, w) => {
      const n = (t - begin) / STEP;
      if (n < 0 || n % 1 || n > 12) return;
      const { yaw, gap, drift } = run.walls[w], f = dirOf(yaw), side = { x: -f.z, z: f.x }, open = gap + drift * n * 1.2;
      for (let s = -40 + n % 2 * GRID / 2; s <= 40; s += GRID) {                 // (jede zweite Reihe versetzt, sonst blieben Löcher)
        if (Math.abs(s - open) < GRID * 0.75) continue;                          // die Lücke
        const p = plus(plus(c, f, -30 + n * 5), side, s);
        if (flat(p, c) <= 41) warnPillar(boss, boss.ground(p, 4, 24), 2.6, 14, 14, n % 2 ? AMBER : EMBER, 20);
      }
      if (n % 3 === 0) snd(boss, "tick", 2.5, 0.6 + n * 0.04);
    });
  },
});

/** Gericht der Sonne: Erst brennt alles außen, dann innen, dann wieder außen; zuletzt schützen nur vier Kreise aus Licht vor der berstenden Sonne. */
const SPLIT = 14, SAFE = 3.2, OUTER = [24, 104], OUT = [64, 132], INNER = 68, IN = 100, LIGHTS = 140, FINAL = 214;
function strikeSun(boss, g, outer) {
  const { dimension } = boss;
  snd(boss, "impact", 6, outer ? 0.6 : 0.8);
  boss.shake(90, 0.8, 16);
  if (outer) {
    fx.wave(dimension, g, SPLIT, 42, 28, { color: HEX[EMBER], sprite: "flame" });
    for (let k = 0; k < 12; k++) fx.pillar(dimension, boss.ground(plus(g, dirOf(k * 30), 20 + k % 2 * 10), 4, 24), 3.4, 22, 18, HEX[EMBER]);
  } else {
    fx.pillar(dimension, g, SPLIT * 0.8, 30, 22, HEX[GOLD]);
    fx.disc(dimension, "flame", g, SPLIT, { n: 80, up: 4, ticks: 20, size: 0.8 });
    glare(boss, raised(g, 3), WHITE, 12);
  }
  for (const e of boss.foes.all()) {
    const d = flat(e.location, g);
    if ((outer ? d <= SPLIT + 0.4 : d >= SPLIT - 0.4) || e.location.y - g.y > 8) continue;
    boss.hit([e], { damage: 22, cause: "magic", push: [outer ? -0.4 : 0.8, 0.5], from: g, afflict: v => v.setOnFire(4, true) });
  }
}
const solar = art("solar_judgment", 46, 236, {
  weight: 0,
  tick(boss, target, t, run) {
    const { dimension } = boss, g = boss.ground(boss.arena, 2, 12);
    above(boss, 16, 0.06, 0.5);
    turnBy(boss, 2.5);
    if (t === 1) {
      speak(boss, "solar_judgment");
      snd(boss, "charge", 5, 0.5);
      headline(boss, "§6§l", word("solar"), ["§e", word("solar.hint")], 70);
      run.sun = light(boss, SUN, at(boss, 0, 9, 0), { size: 0.6, kind: "sonne", life: FINAL + 4 });
    }
    if (t < FINAL && run.sun?.valid) {
      const k = t / FINAL, p = at(boss, 0, 9 + 2 * k, 0);
      run.sun.go(p);
      if (t % 5 === 0) {
        run.sun.grow(0.6 + 3.4 * k);
        gather(boss, p, 12, 9, HEX[GOLD]);
      }
    }
    const first = OUTER.indexOf(t);
    if (first >= 0) {
      fx.flat(dimension, "wave", g, 41, 41, OUT[first] - t, { color: HEX[EMBER], alpha: 0.8 });
      fx.ring(dimension, "flame", g, 28, { n: 80, up: 1, ticks: OUT[first] - t, size: 0.5 });
      fx.circle(dimension, g, SPLIT, OUT[first] - t, { color: HEX[WHITE] });
      boss.announce("§f", word("solar.in"));
      snd(boss, "tick", 3, 0.6);
    }
    if (OUT.includes(t)) strikeSun(boss, g, true);
    if (t === INNER) {
      circle(boss, g, SPLIT, IN - INNER, EMBER);
      boss.announce("§e", word("solar.out"));
      snd(boss, "tick", 3, 0.8);
    }
    if (t === IN) strikeSun(boss, g, false);
    if (t === LIGHTS) {
      const base = Math.random() * 90;
      run.spots = Array.from({ length: 4 }, (_, k) => boss.ground(plus(boss.arena, dirOf(base + k * 90 + rand(-15, 15)), rand(16, 25)), 4, 24));
      for (const p of run.spots) {
        fx.circle(dimension, p, SAFE, FINAL - LIGHTS, { color: HEX[WHITE], sprite: "star" });
        ray(boss, HOLY, p, raised(p, 30), { width: 1.1, life: FINAL - LIGHTS });
      }
      headline(boss, "§f§l", word("solar.light"), undefined, 50);
      snd(boss, "charge", 5, 0.9);
    }
    if (t > LIGHTS && t < FINAL && t % 10 === 0) {
      snd(boss, "tick", 3, 0.6 + (t - LIGHTS) / 100);
      fx.flat(dimension, "wave", g, 41, 41, 10, { color: HEX[AMBER], alpha: 0.7 });
    }
    if (t === FINAL - 12) boss.pose("flash");
    if (t !== FINAL) return;
    const p = run.sun?.valid ? run.sun.at : at(boss, 0, 11, 0);
    boss.pose("flash", false);
    snd(boss, "supernova", 8, 0.8);
    boss.shake(140, 1.2, 30);
    for (let k = 0; k < 4; k++) glare(boss, { x: p.x + rand(-3, 3), y: p.y + rand(-3, 3), z: p.z + rand(-3, 3) }, k % 2 ? EMBER : WHITE, 15, 12);
    sparks(boss, p, 60, 5, 20, HEX[EMBER]);
    fx.wave(dimension, g, 4, 60, 36, { color: HEX[EMBER], sprite: "flame" });
    for (const e of boss.foes.all()) {
      const l = e.location;
      if (run.spots.some(s => flat(l, s) <= SAFE + 0.4 && Math.abs(l.y - s.y) < 3)) {
        if (e.typeId === "minecraft:player") actionbar(e, "§a", word("solar.safe"));
        continue;
      }
      boss.hit([e], { damage: 38, cause: "magic", push: [1.2, 0.5], from: p, afflict: v => v.setOnFire(6, true) });
    }
    run.sun?.remove();
  },
  stop: boss => boss.pose("flash", false),
});

export const SUN_ARTS = [sunfall, prism, blades, flare, solar];
