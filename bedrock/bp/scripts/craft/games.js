// Die vier Minispiele der Küche, nach den Regeln der Java-Mod (client/kitchen), aber für Handy, Stick und Tasten: Rühren mit dem Stick, Hitze halten
// mit der gehaltenen Sprungtaste, Wenden und Schneiden mit dem richtigen Augenblick. Jedes gibt 0 bis 100 Punkte. `ease` > 1 (Kochkunst) macht
// alle Felder breiter. Das Spiel rechnet 20-mal in der Sekunde, und das Bild hinkt nach – darum läuft alles etwas gemächlicher als am PC in Java
// und jeder Schlag wird an der Stelle gewertet, die der Spieler gesehen hat (input.lag).
import { DIAL, G, SWIRL } from "../data/craft_glyphs.js";
import { t } from "../core/text.js";
import { clamp, rand } from "../core/vec.js";
import { bar, stars, zone, WIDTH } from "./bar.js";
import { learnLag } from "./play.js";

/** Sanftes Schwanken zwischen `low` und `high` (Zeit in Sekunden). */
export const wave = (time, phase, low, high) => {
  const f = Math.sin(time * 0.9 + phase) * 0.6 + Math.sin(time * 2.3 + phase * 1.7) * 0.4;
  return low + (high - low) * (f + 1) / 2;
};
const TWO_PI = Math.PI * 2;
/** Kürzester Weg von einem Winkel zum anderen (−π bis π). */
export const turn = (from, to) => ((to - from + Math.PI) % TWO_PI + TWO_PI) % TWO_PI - Math.PI;
const head = (icon, title, ...more) => [icon, " §l§6", title, "§r", ...more];
const seconds = ticks => `§7${Math.max(0, Math.ceil(ticks / 20))} s`;
const verdict = me => (me.said ? [" ", me.said.color, me.said.text] : []);
export const points = share => clamp(Math.round(share * 100), 0, 100);
/** Farbe einer Punktzahl, wie die Güte, die daraus würde. */
export const color = score => (score >= 90 ? "§d" : score >= 70 ? "§6" : score >= 45 ? "§a" : "§7");

// ------------------------------------------------------------------------------------------- Rühren
/** Das leuchtende Feld wandert um den Topf, mal schneller, mal langsamer, ab und zu kehrt es um: den Stick in seine Richtung halten. */
export function stir({ ease = 1 } = {}) {
  const TICKS = 160, GRACE = 12;
  const p1 = rand(0, TWO_PI);
  let angle = rand(0, TWO_PI), way = Math.random() < 0.5 ? 1 : -1, last = -99, next = rand(1.8, 3.0), credit = 0, counted = 0, spoon, hit = 0;
  const past = [];
  return {
    icon: G.stir, title: t("kitchen.kingdomsatwar.game.stir"), how: [t("kaw.cook.how.stir.1"), t("kaw.cook.how.stir.2")], stick: true, ticks: TICKS,
    get target() {
      return angle;
    },
    step(input, me) {
      const time = me.t / 20;
      if (time >= next) {
        way = -way;
        last = time;
        next += rand(2.2, 3.8);
      }
      const ramp = clamp((time - last) / 0.5, 0.15, 1);
      angle = (angle + way * wave(time, p1, 0.9, 1.7) * ramp / 20 + TWO_PI) % TWO_PI;
      past.unshift(angle);
      past.length = Math.min(past.length, 10);
      spoon = Math.hypot(input.x, input.y) > 0.35 ? (Math.atan2(input.x, input.y) + TWO_PI) % TWO_PI : undefined;
      if (me.t > GRACE) {
        const seen = past[Math.min(past.length - 1, Math.round(input.lag))];
        const off = spoon === undefined ? 9 : Math.abs(turn(seen, spoon));
        hit = off <= 0.52 * ease ? 1 : off <= 1.0 * ease ? 0.5 : 0;
        credit += hit;
        counted++;
        if (hit === 1 && me.t % 7 === 0) me.sound("bubble.pop", rand(0.9, 1.4), 0.35);
      }
      return me.t >= TICKS ? points(credit / counted) : undefined;
    },
    draw(me) {
      const cell = a => Math.round(a / (Math.PI / 4)) % 8;
      const at = cell(angle), ahead = cell((angle + way * 0.6 + TWO_PI) % TWO_PI), own = spoon === undefined ? -1 : cell(spoon);
      const field = i => DIAL[i === at && i === own ? "hit" : i === at ? "target" : i === own ? "spoon" : i === ahead ? "soft" : "off"][i];
      const score = points(counted ? credit / counted : 1);
      return [
        head(G.stir, t("kitchen.kingdomsatwar.game.stir"), "  ", seconds(TICKS - me.t), "  ", color(score), score),
        `${field(7)}${field(0)}${field(1)}`,
        `${field(6)}${SWIRL[(way > 0 ? me.t >> 2 : 400 - (me.t >> 2)) % 4]}${field(2)}`,
        `${field(5)}${field(4)}${field(3)}`,
      ];
    },
  };
}

// ------------------------------------------------------------------------------------------- Hitze halten
/** Halten facht das Feuer an, Loslassen lässt es sinken; das grüne Feld wandert, und Windstöße rütteln daran. */
export function heat({ ease = 1 } = {}) {
  const TICKS = 200;
  const phase = rand(0, TWO_PI);
  // Wer weit weg vom Server spielt, sieht alles später: Ihm hilft beim Halten nur ein breiteres Feld (bis zwei Fünftel mehr)
  let level = 0.25, speed = 0, gust = rand(1, 2), credit = 0, half = 0.11 * ease;
  const middle = time => wave(time, phase, 0.34, 0.7);
  return {
    icon: G.heat, title: t("kitchen.kingdomsatwar.game.heat"), how: [t("kaw.cook.how.heat.1"), t("kaw.cook.how.heat.2")], ticks: TICKS,
    state: () => ({ level, speed, half }),
    middle,
    step(input, me) {
      const time = me.t / 20;
      half = 0.11 * ease * (1 + clamp((input.lag - 2) * 0.1, 0, 0.4));
      if (time >= gust) {
        speed += (Math.random() < 0.5 ? 1 : -1) * rand(0.2, 0.38);
        gust += rand(1.4, 2.6);
      }
      speed = (speed + (input.held ? 1.7 : -1.2) / 20) * 0.3 ** 0.05;
      level += speed / 20;
      if (level <= 0 || level >= 1) {
        level = clamp(level, 0, 1);
        speed = 0;
      }
      const off = Math.abs(level - middle(time));
      credit += off <= half ? 1 : off <= half * 2 ? 0.4 : 0;
      if (input.tap || (input.held && me.t % 9 === 0)) me.sound("mob.ghast.fireball", rand(1.5, 1.8), 0.12);
      if (me.t % 24 === 0) me.sound("block.campfire.crackle", 1, 0.6);
      return me.t >= TICKS ? points(credit / TICKS) : undefined;
    },
    draw(me) {
      const place = middle(me.t / 20), off = level - place, score = points(credit / Math.max(1, me.t));
      const state = Math.abs(off) <= half ? ["§a", t("kitchen.kingdomsatwar.heat.right")] : off < 0 ? ["§b", t("kitchen.kingdomsatwar.heat.cold")] : ["§c", t("kitchen.kingdomsatwar.heat.hot")];
      return [
        head(G.heat, t("kitchen.kingdomsatwar.game.heat"), "  ", seconds(TICKS - me.t), "  ", color(score), score, "  ", ...state),
        bar(zone(place, 0, half, half * 2), level),
      ];
    },
  };
}

// ------------------------------------------------------------------------------------------- Wenden
const RATED = { 100: ["perfect", "§6"], 75: ["good", "§a"], 70: ["good", "§a"], 35: ["close", "§e"], 0: ["miss", "§7"] };

/** Die Bräune wächst: im goldenen Feld drücken – dreimal, jedes Mal schneller und enger. */
export function flip({ ease = 1 } = {}) {
  const ROUNDS = 3, PAUSE = 19;
  const speeds = Array.from({ length: ROUNDS }, (_, i) => rand(0.3, 0.4) * (1 + 0.15 * i));
  const zones = Array.from({ length: ROUNDS }, () => rand(0.56, 0.76));
  const results = [];
  let done = 0, flying = 0;
  const half = () => 0.075 * ease * (1 - 0.12 * Math.min(results.length, ROUNDS - 1));
  const rate = (score, key, me) => {
    results.push(score);
    flying = PAUSE;
    me.say(t(`kitchen.kingdomsatwar.flip.${key}`), RATED[score][1]);
    me.sound(score === 100 ? "note.bell" : score ? "armor.equip_leather" : "random.fizz", score === 100 ? 1.5 : score ? 1.3 : 0.8, 0.6);
  };
  return {
    icon: G.flip, title: t("kitchen.kingdomsatwar.game.flip"), how: [t("kaw.cook.how.flip.1"), t("kaw.cook.how.flip.2")],
    state: () => ({ done, flying, zone: zones[results.length], speed: speeds[results.length], results }),
    step(input, me) {
      if (flying) {
        if (--flying === 0) done = 0;
        return flying === 0 && results.length >= ROUNDS ? Math.round(results.reduce((a, b) => a + b, 0) / ROUNDS) : undefined;
      }
      const round = results.length, pace = speeds[round] / 20 * (1 + done * 0.4);
      done += pace;
      if (me.t % 10 === 0) me.sound("random.fizz", rand(1.8, 2), 0.08);
      if (input.tap) {
        const off = done - pace * input.lag - zones[round], w = half();
        learnLag(me.player, off / pace);
        rate(Math.abs(off) <= w * 0.5 ? 100 : Math.abs(off) <= w ? 75 : Math.abs(off) <= w * 2 ? 35 : 0,
          Math.abs(off) <= w * 0.5 ? "perfect" : Math.abs(off) <= w ? "good" : Math.abs(off) <= w * 2 ? "close" : off < 0 ? "raw" : "dark", me);
      } else if (done >= 1) {
        done = 1;
        rate(0, "burnt", me);
      }
      return undefined;
    },
    draw(me) {
      const round = Math.min(results.length - (flying ? 1 : 0), ROUNDS - 1), w = 0.075 * ease * (1 - 0.12 * round);
      const marks = Array.from({ length: ROUNDS }, (_, i) => (results[i] === undefined ? G.star_empty : results[i] >= 75 ? G.star : results[i] ? "§e◆§r" : G.no)).join("");
      return [head(G.flip, t("kitchen.kingdomsatwar.game.flip"), "  ", marks, ...verdict(me)), bar(zone(zones[round], w * 0.5, w, w * 2), done)];
    },
  };
}

// ------------------------------------------------------------------------------------------- Schneiden und Würzen
/** Das Messer gleitet hin und her: drücken, wenn es über der goldenen Marke steht – fünf Schnitte. Dann halten zum Würzen und an der Marke loslassen. */
export function chop({ ease = 1 } = {}) {
  const CUTS = 5, SPEED = 0.42, FILL = 0.42;                      // Balken je Sekunde
  const marks = Array.from({ length: CUTS }, (_, i) => 0.15 + i * 0.174 + rand(-0.035, 0.035));
  const goal = rand(0.5, 0.8);
  const cuts = [];
  let knife = 0.02, way = 1, rest = 0, salt = 0, seasoned, over = 0;
  const grade = (off, a, b, c) => (off <= a * ease ? 100 : off <= b * ease ? 70 : off <= c * ease ? 35 : 0);
  const pace = () => SPEED * (1 + 0.1 * cuts.length) / 20;
  const season = me => {
    const off = salt - goal, score = salt >= 1 ? 0 : grade(Math.abs(off), 0.045, 0.09, 0.16);
    seasoned = score;
    over = 14;
    const key = salt >= 1 ? "over" : score === 100 ? "perfect" : score === 70 ? "good" : score === 35 ? (off < 0 ? "little" : "much") : off < 0 ? "bland" : "over";
    me.say(t(`kitchen.kingdomsatwar.season.${key}`), RATED[score][1]);
    me.sound(score === 100 ? "note.bell" : "random.pop", score === 100 ? 1.7 : 1, 0.5);
  };
  return {
    icon: G.chop, title: t("kitchen.kingdomsatwar.game.chop"), how: [t("kaw.cook.how.chop.1"), t("kaw.cook.how.chop.2")],
    state: () => ({ knife, way, pace: pace(), mark: marks[cuts.length], cuts, salt, goal, fill: FILL / 20, seasoning: cuts.length >= CUTS && !rest, over }),
    step(input, me) {
      if (over) return --over === 0 ? Math.round(0.7 * cuts.reduce((a, b) => a + b, 0) / CUTS + 0.3 * seasoned) : undefined;
      if (rest) {
        rest--;
        return undefined;
      }
      if (cuts.length < CUTS) {
        const step = pace();
        knife += way * step;
        if (knife >= 1 || knife <= 0) {
          knife = clamp(knife, 0, 1);
          way = -way;
        }
        if (input.tap) {
          const off = (knife - way * step * input.lag - marks[cuts.length]) * way;
          learnLag(me.player, off / step);
          // je Schlag zählt die Zeit neben der Marke: 1,3 Ticks sind perfekt, knapp drei gut, fünf knapp
          const score = grade(Math.abs(off) / step, 1.3, 2.8, 5);
          cuts.push(score);
          rest = 4;
          me.say(t(`kitchen.kingdomsatwar.chop.${RATED[score][0]}`), RATED[score][1]);
          me.sound("dig.wood", rand(1.4, 1.6), 0.8);
          if (score === 100) me.sound("note.hat", 1.6, 0.5);
        }
        return undefined;
      }
      if (input.held) {
        salt += FILL / 20;
        if (me.t % 3 === 0) me.sound("dig.sand", rand(1.8, 2), 0.25);
        if (salt >= 1) {
          salt = 1;
          season(me);
        }
      } else if (salt > 0) {
        salt = Math.max(0, salt - FILL / 20 * (input.lag * 0.5 - 0.5));     // so weit war es, als er losließ
        season(me);
      }
      return undefined;
    },
    draw(me) {
      if (cuts.length >= CUTS && !rest) {
        const w = [0.045, 0.09, 0.16].map(x => x * ease), place = zone(goal, w[0], w[1], w[2]);
        return [head(G.chop, t("kitchen.kingdomsatwar.hint.season"), "  ", G.jump, ...verdict(me)), bar(x => (x <= salt && place(x) === "empty" ? "fill" : place(x)), salt)];
      }
      const at = place => Math.floor(place * WIDTH);
      return [
        head(G.chop, t("kitchen.kingdomsatwar.game.chop"), "  ", stars(cuts.filter(c => c >= 70).length, CUTS), ...verdict(me)),
        bar((_, i) => {
          const n = marks.findIndex(mark => at(mark) === i);
          return n < 0 ? "empty" : n < cuts.length ? (cuts[n] ? "done" : "bad") : n === cuts.length ? "best" : "mark";
        }, knife),
      ];
    },
  };
}

export const GAMES = { stir, heat, flip, chop };
