// Die vier Minispiele der Küche, Zahl für Zahl nach der Java-Mod (client/kitchen): Rühren mit der Maus (Stick und WASD gehen auch), Hitze halten mit der gehaltenen Taste, Wenden und
// Schneiden mit dem richtigen Augenblick. Jedes gibt 0 bis 100 Punkte. `ease` > 1 (Kochkunst) macht alle Felder breiter. `dish` ist das Gericht (für Titel und Bilder), `step` [1, 2]: das
// erste von zwei Spielen. `quick`: die kurze Fassung für die einfache Küche (home.js) – halb so lang rühren und schüren, jede Seite einmal wenden, drei Schnitte ohne Würzen; das Bild
// erkennt sie an der Marke Q1_.
//
// Was sich vorhersehen lässt, läuft nach der Uhr (Bräune, Messer, Salz): Das Gerät bewegt es selbst, gewertet wird, was der Spieler sah, als er drückte (`moments`). Was von seiner Hand
// abhängt (Hitze, Löffel) und der wandernde Punkt gleiten auf dem Gerät zu dem Ort, an dem sie gleich sein werden (AHEAD); fünfmal je Sekunde oder sofort, wenn sich etwas tut, kommt das
// nächste Stück. Die Hitze rechnet zurück, sobald ein Druck ankommt (rewind.js).
import { DIAL, G, SWIRL } from "../data/craft_glyphs.js";
import { t } from "../core/text.js";
import { soon } from "../core/time.js";
import { clamp, rand, randInt } from "../core/vec.js";
import { bar, stars, zone, WIDTH } from "./bar.js";
import { HOME } from "../data/recipes_home.js";
import { SOUPS } from "../data/spiele.js";
import { nameOf } from "../core/icons.js";
import { DISHES, qualityOf, QUALITY } from "./dishes.js";
import { astrayBy, digits, glide, learnLag, moments, RUNS, sheet, show, tag } from "./play.js";
import { rewind } from "./rewind.js";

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

/** Oben im Rahmen: „Küchenherd – Goulasch“ (K: dort steht es). */
export const titleOf = dish => dish && ["K", t("kitchen.kingdomsatwar.title_dish", t(`kitchen.kingdomsatwar.station.${dish.station}`), nameOf(dish.item ?? `kingdomsatwar:${dish.id}`))];
/** Alle, erst die Gerichte mit Rezept, dann die einfachen (sie haben ein `item`: was herauskommt). Unsere Bilder liegen in dieser Reihenfolge auf Blättern, die von Minecraft
 *  stehen für sich (dieselbe Ordnung in tools/kaw/spiele.py, Kitchen). */
const ALL = [...DISHES, ...HOME], foreign = dish => !!dish?.item?.startsWith("minecraft:");
const OURS = ALL.filter(dish => !foreign(dish)).map(dish => dish.id), THEIRS = [...new Set(HOME.filter(foreign).map(dish => dish.item))];
const numberOf = dish => ALL.findIndex(other => other.id === dish?.id);
export const plate = dish => (foreign(dish) ? sheet(THEIRS.indexOf(dish.item), true) : sheet(OURS.indexOf(dish?.id)));
/** Liegt Fisch in der Pfanne oder auf dem Brett? */
const fishy = (dish, words) => dish.needs.some(need => need.fish) || words.test(dish.id);
const keysOf = me => me.keys ?? "", cardOf = (me, quick) => tag("i", 1) + tag("G", (quick ? 1 : 0) + (/k[12]_/.test(me.keys) ? 2 : 0)), shortly = quick => (quick ? tag("Q", 1) : "");
/** „1/2 · Rühren“ unten links */
const partOf = step => tag("V", (step?.[0] ?? 1) * 10 + (step?.[1] ?? 1), 2);
/** So weit (Ticks) gleitet voraus, was der Server steuert, und so oft kommt das nächste Stück. */
const AHEAD = 7, EVERY = 4;
/** Ist ein neues Stück fällig? Im Takt – oder weil sich etwas tat, dann sofort (aber nie zwei Ticks nacheinander). `s`: { stirred, last } */
export const due = (s, me) => {
  if (!(s.stirred && me.t - s.last >= 2) && me.t - s.last < EVERY) return false;
  Object.assign(s, { stirred: false, last: me.t });
  return true;
};
/** Takt der Schleifen im Bild (Flammen, Strudel, Dampf): zehn Bilder je Sekunde, acht im Kreis. */
const beatOf = me => tag("n", (me.t >> 1) % 8);
/** Der Augenblick, der dem Ziel am nächsten kam: { off (mit Vorzeichen), value }. */
const nearest = (values, goal) => values.reduce((best, value) => (Math.abs(value - goal) < Math.abs(best - goal) ? value : best)) - goal;

/** Was alle vier gemeinsam haben: Die Titelkarte steht 1,7 Sekunden (die kurze Fassung 0,8), danach die Punkte eine Sekunde (eine halbe) über dem fertigen Spiel. */
const frame = (kind, dish, step, quick, sound) => ({
  kind, name: titleOf(dish), icon: G[kind], title: t(`kitchen.kingdomsatwar.game.${kind}`), intro: quick ? 16 : 34,
  after: { ticks: quick ? 10 : 20, sound, line: score => ["P", QUALITY[qualityOf(score)].color, t("kitchen.kingdomsatwar.points", t(`kitchen.kingdomsatwar.game.${kind}`), String(score))] },
});

// ------------------------------------------------------------------------------------------- Rühren
/** Der Topf (Bildpunkte): so weit reicht der Löffel; so nah am Punkt zählt es voll, doppelt so weit halb. */
const POT = 40, NEAR = 11;
/** So viele Bildpunkte wandert der Löffel je Grad, das er die Maus dreht. Wie schnell seine Maus ist, weiß nur sein Gerät: Drückt er den Löffel immerzu gegen den Rand, wird es
 *  weniger, bis er im Topf bleibt – und das merken wir uns. */
const HAND = "kaw:loeffel", USUAL = 2.2;
/** Das leuchtende Feld wandert um den Topf, mal schneller, mal langsamer, mal enger, ab und zu kehrt es um: mit dem Löffel folgen. */
export function stir({ ease = 1, dish, step: which, quick = false } = {}) {
  const TICKS = quick ? 80 : 160, soup = tag("y", SOUPS[numberOf(dish)] ?? 0) + shortly(quick) + partOf(which);
  // die Bahn des Punkts steht vorher fest: je Tick { angle, far, way }
  const p1 = rand(0, TWO_PI), p2 = rand(0, TWO_PI), turns = [], path = [];
  for (let at = rand(1.6, 2.8); at < 9; at += rand(1.8, 3.4)) turns.push(at);
  let angle = rand(0, TWO_PI), way = 1, last = -1;
  for (let i = 0; i <= TICKS + 20; i++) {
    path.push({ angle, far: wave(i / 20, p2, 16, 32), way });
    for (let k = 0; k < 3; k++) {
      const time = (i + k / 3) / 20;
      if (time >= turns[0]) {
        turns.shift();
        way = -way;
        last = time;
      }
      angle += way * wave(time, p1, 1.3, 2.5) * (last < 0 ? 1 : clamp((time - last) / 0.4, 0.15, 1)) / 60;
    }
  }
  const spotOf = i => {
    const { angle: a, far } = path[clamp(i, 0, path.length - 1)];
    return { x: Math.cos(a) * far, y: Math.sin(a) * far };
  };
  const spoon = spotOf(0), news = { stirred: true, last: -9 }, slides = Array.from({ length: 4 }, glide);
  let near = NEAR * ease, gain, tuned = 0, spin = 0, swirl = 0, credit = 0, counted = 0, right = 0, popped = -9, seen = 0, marks = "";
  /** Wo der Löffel in `n` Ticks wäre, wenn seine Hand so weiterkreist: So hinkt er auch über einen Realm der Maus nicht nach. */
  const soonAt = n => {
    const a = spin * n * 0.92 ** n, c = Math.cos(a), s = Math.sin(a);
    return { x: spoon.x * c - spoon.y * s, y: spoon.x * s + spoon.y * c };
  };
  const apart = (a, b) => Math.hypot(a.x - b.x, a.y - b.y), rate = far => (far <= near ? 1 : far <= near * 2 ? 0.5 : 0);
  const move = input => {
    const stick = Math.hypot(input.x, input.y), before = Math.atan2(spoon.y, spoon.x);
    if (stick > 0.35) {
      // Stick und WASD zeigen nur, wohin; wie weit hinaus, macht die Hand von selbst richtig
      const { far } = path[clamp(seen, 0, path.length - 1)];
      spoon.x += (input.x / stick * far - spoon.x) * 0.6;
      spoon.y += (-input.y / stick * far - spoon.y) * 0.6;
    } else {
      spoon.x += input.turn.x * gain;
      spoon.y += input.turn.y * gain;
      const far = Math.hypot(spoon.x, spoon.y);
      if (far > POT) {
        spoon.x *= POT / far;
        spoon.y *= POT / far;
        gain = Math.max(0.2, gain * (1 - Math.min(0.08, (far - POT) * 0.012)));
        tuned++;
      } else if (far < 10 && Math.hypot(input.turn.x, input.turn.y) * gain > 0.5) gain = Math.min(12, gain * 1.01);
    }
    const turned = turn(before, Math.atan2(spoon.y, spoon.x)), reach = clamp(Math.hypot(spoon.x, spoon.y) / POT, 0, 1);
    spin += ((reach > 0.2 ? clamp(turned, -0.6, 0.6) : 0) - spin) * 0.4;
    swirl = swirl * 0.25 ** 0.05 + turned * 20 * reach * 0.24;
  };
  return {
    ...frame("stir", dish, which, quick, me => me.sound("random.potion.brewed", 1.2, 0.5)), how: [t("kaw.cook.how.stir.1"), t("kaw.cook.how.stir.2")], stick: true, mouse: true, ticks: TICKS,
    /** (für Proben) wohin er lenken müsste: rechts und hinunter, in Bildpunkten vom Löffel aus */
    aim: me => {
      const goal = spotOf(me.t + 1);
      return { x: goal.x - spoon.x, y: goal.y - spoon.y, gain: gain ?? USUAL };
    },
    state: () => ({ spoon: { ...spoon }, hit: right, gain, turned: swirl }),
    step(input, me) {
      if (gain === undefined) {
        gain = clamp(Number(me.player.getDynamicProperty(HAND)) || USUAL, 0.2, 12);
        near += clamp((input.lag - 4) * 0.7, 0, 3.5);                  // (wer weit weg spielt, sieht seinen eigenen Löffel später: Dafür zählt es etwas weiter daneben noch)
      }
      seen = me.t - input.shift;
      move(input);
      // was er sah, als er die Hand bewegte – oder, wenn das besser passt, was jetzt auf seinem Bild nebeneinander steht
      const hit = Math.max(rate(apart(spoon, spotOf(seen))), rate(apart(soonAt(me.early), spotOf(me.t + me.early))));
      if (me.t > input.shift) {
        credit += hit;
        counted++;
      }
      right += (hit - right) * 0.4;
      if (hit === 1 && me.t - popped >= 6) {
        popped = me.t;
        me.sound("bubble.pop", rand(0.9, 1.4), 0.35);
      }
      if (me.t < TICKS) return undefined;
      if (tuned > 4) me.player.setDynamicProperty(HAND, Math.round(gain * 100) / 100);
      return points(credit / counted);
    },
    picture(me) {
      if (!me.t) return `R${cardOf(me, quick)}${soup}${keysOf(me)}`;
      if (due(news, me)) {
        const here = [spotOf(me.t + me.early), soonAt(me.early)], there = [spotOf(me.t + me.early + AHEAD), soonAt(me.early + AHEAD)], { angle: a, way: w } = path[Math.min(path.length - 1, me.t + me.early)];
        const place = ([first, then], slide, from, to) => {
          const [p, q] = slide(me, to + POT, from + POT);
          return digits(first, clamp(p, 0, 80)) + digits(then, clamp(q, 0, 80));
        };
        const score = points(counted ? credit / counted : 1);
        marks = `R${place("ab", slides[0], here[0].x, there[0].x)}${place("cd", slides[1], here[0].y, there[0].y)}${place("ef", slides[2], here[1].x, there[1].x)}${place("gh", slides[3], here[1].y, there[1].y)}`
          + `${tag("o", right > 0.6 ? 1 : 0)}${tag("s", Math.round((((a % TWO_PI) + TWO_PI) % TWO_PI) / TWO_PI * 16) % 16 + (w > 0 ? 0 : 16), 2)}${tag("r", Math.abs(swirl) < 0.5 ? 2 : swirl > 0 ? 1 : 0)}`
          + `${tag("p", score * 0.15, 2)}${digits("z", score)}${tag("t", (TICKS - me.t) / TICKS * 16, 2)}${soup}${beatOf(me)}${keysOf(me)}`;
      }
      return marks;
    },
    draw(me) {
      // (die Zeichen zählen von oben im Uhrzeigersinn)
      const cell = ({ x, y }) => Math.round((Math.atan2(x, -y) + TWO_PI) % TWO_PI / (Math.PI / 4)) % 8, at = cell(spotOf(me.t)), ahead = cell(spotOf(me.t + 8)), own = cell(spoon);
      const field = i => DIAL[i === at && i === own ? "hit" : i === at ? "target" : i === own ? "spoon" : i === ahead ? "soft" : "off"][i];
      const score = points(counted ? credit / counted : 1), { way: w } = path[me.t] ?? path[0];
      return [
        head(G.stir, t("kitchen.kingdomsatwar.game.stir"), "  ", seconds(TICKS - me.t), "  ", color(score), score),
        `${field(7)}${field(0)}${field(1)}`,
        `${field(6)}${SWIRL[(w > 0 ? me.t >> 2 : 400 - (me.t >> 2)) % 4]}${field(2)}`,
        `${field(5)}${field(4)}${field(3)}`,
      ];
    },
  };
}

// ------------------------------------------------------------------------------------------- Hitze halten
/** So lange (Ticks) zählt es noch nicht: Das Feuer kommt erst hoch. Ein kurzer Druck facht drei Ticks lang an. */
const WARM = 20, BRIEF = 3;
/** Halten facht das Feuer an, Loslassen lässt es sinken; das grüne Feld wandert, und Windstöße rütteln daran (`calm`: nicht; für Proben). */
export function heat({ ease = 1, dish, step: which, quick = false, calm = false } = {}) {
  const TICKS = quick ? 100 : 200, meal = plate(dish) + shortly(quick) + partOf(which), TUBE = 104, half = 0.11 * ease;                                    // (so viele Bildpunkte ist das Thermometer hoch)
  const phase = rand(0, TWO_PI), gusts = new Map(), middle = time => wave(time, phase, 0.36, 0.72);
  for (let at = rand(1, 2); at < 10 && !calm; at += rand(1.2, 2.4)) gusts.set(Math.ceil(at * 20), (Math.random() < 0.5 ? 1 : -1) * rand(0.1, 0.2));
  const fire = { level: 0.25, speed: 0, credit: 0, counted: 0, brief: 0 };
  // (`wider`: Wer weit weg spielt, sieht das Feuer erst später gehorchen: Dafür zählt etwas mehr als das Feld)
  let marks = "", held = false, rang = -99, puffed = -99, wider = 0;
  const news = { stirred: true, last: -9 }, column = glide(), field = glide();
  /** Ein Tick weiter (der wievielte: `i`). */
  const swing = (now, i, on, presses = 0) => {
    if (presses) now.brief = BRIEF;
    now.speed += gusts.get(i) ?? 0;
    for (let k = 0; k < 3; k++) {
      now.speed = (now.speed + (on || now.brief ? 0.9 : -0.65) / 60) * 0.15 ** (1 / 60);
      now.level += now.speed / 60;
      if (now.level <= 0 || now.level >= 1) Object.assign(now, { level: clamp(now.level, 0, 1), speed: 0 });
    }
    now.brief = Math.max(0, now.brief - 1);
    return now;
  };
  const track = rewind((now, before, on, presses) => {
    const i = before + 1, off = Math.abs(swing(now, i, on, presses).level - middle(i / 20));
    if (i <= WARM) return;
    now.credit += off <= half + wider ? 1 : off <= (half + wider) * 2 ? 0.4 : 0;
    now.counted++;
  });
  return {
    ...frame("heat", dish, which, quick, me => me.sound("block.furnace.lit", 1, 0.8)), how: [t("kaw.cook.how.heat.1"), t("kaw.cook.how.heat.2")], ticks: TICKS,
    state: () => ({ level: fire.level, speed: fire.speed, half }),
    middle,
    step(input, me) {
      wider = clamp((input.lag - 1) * 0.006, 0, 0.04);
      if (gusts.has(me.t) || input.changes.length || input.presses.length) news.stirred = true;
      track(fire, input, input.shift);
      if (input.held && !held || input.presses.length || input.held && me.t - puffed >= 9) {
        puffed = me.t;
        me.sound("fire.fire", rand(1.4, 1.7), 0.5);
      }
      held = input.held;
      const right = Math.abs(fire.level - middle(me.t / 20)) <= half;
      if (right && me.t - rang > 14) me.sound("random.orb", 1.5, 0.12);                    // man hört, dass es jetzt stimmt
      if (right) rang = me.t;
      if (me.t % 24 === 0) me.sound("block.campfire.crackle", 1, 0.6);
      return me.t >= TICKS ? points(fire.credit / fire.counted) : undefined;
    },
    picture(me) {
      if (!me.t) return `H${cardOf(me, quick)}${meal}${keysOf(me)}`;
      if (due(news, me)) {
        const to = { ...fire }, place = middle((me.t + me.early) / 20);
        for (let i = 1; i <= me.early; i++) swing(to, me.t + i, held);
        const at = to.level, off = at - place;
        for (let i = 1; i <= AHEAD; i++) swing(to, me.t + me.early + i, held);
        const [a, b] = column(me, to.level * TUBE, at * TUBE), [c, d] = field(me, middle((me.t + me.early + AHEAD) / 20) * TUBE, place * TUBE);
        marks = `H${digits("a", a)}${digits("b", b)}${digits("c", c)}${digits("d", d)}${tag("w", clamp(half * TUBE, 8, 24), 2)}`
          + `${tag("e", clamp(Math.floor(at * 5), 0, 4))}${tag("h", held ? 1 : 0)}${tag("u", Math.abs(off) <= half ? 1 : off < 0 ? 0 : 2)}${tag("t", (TICKS - me.t) / TICKS * 20, 2)}${meal}${beatOf(me)}${keysOf(me)}`;
      }
      return marks;
    },
    draw(me) {
      const { level } = fire, place = middle(me.t / 20), off = level - place, score = points(fire.credit / Math.max(1, fire.counted));
      const state = Math.abs(off) <= half ? ["§a", t("kitchen.kingdomsatwar.heat.right")] : off < 0 ? ["§b", t("kitchen.kingdomsatwar.heat.cold")] : ["§c", t("kitchen.kingdomsatwar.heat.hot")];
      return [
        head(G.heat, t("kitchen.kingdomsatwar.game.heat"), "  ", seconds(TICKS - me.t), "  ", color(score), score, "  ", ...state),
        bar(zone(place, 0, half, half * 2), level),
      ];
    },
  };
}

// ------------------------------------------------------------------------------------------- Wenden
const RATED = { 100: ["perfect", "§6"], 75: ["good", "§f"], 70: ["good", "§f"], 35: ["close", "§e"], 0: ["miss", "§7"] };
/** Punkte als Stern im Bild: 3 golden, 2 silbern, 1 bronzen, 0 leer. */
const star = score => (score >= 100 ? 3 : score >= 70 ? 2 : score >= 35 ? 1 : 0);

/** So lange (Millisekunden) dauert es, bis es verbrennt (dieselben in tools/kaw/spiele.py): in Java zwischen 2,8 und 2,1 Sekunden, bei jedem Wenden ein Siebtel schneller. */
const BROWNING = [2800, 2650, 2500, 2350, 2200, 2050, 1900, 1800, 1700, 1620];
/** Die Bräune zu einem Teil dieser Zeit: erst langsam, dann schneller. */
const browned = f => (f < 0.5 ? f * 0.916 : Math.min(1, 0.458 + (f - 0.5) * 1.084));

/** Die Bräune wächst: im goldenen Feld drücken – dreimal (kurz: jede Seite einmal), jedes Mal schneller und enger. */
export function flip({ ease = 1, dish, step: which, quick = false } = {}) {
  const ROUNDS = quick ? 2 : 3, PAUSE = 19, BAR = 160;
  const paces = Array.from({ length: ROUNDS }, (_, i) => {
    const time = 841.2 / ((0.3 + Math.random() * 0.1) * (1 + 0.15 * i));
    return BROWNING.reduce((best, ms, n) => (Math.abs(ms - time) < Math.abs(BROWNING[best] - time) ? n : best), 0);
  });
  const zones = Array.from({ length: ROUNDS }, () => Math.round(rand(0.56, 0.76) * BAR / 2) * 2 / BAR);
  const results = [];
  let from, done = 0, shown = 0, flying = 0, beat = 0, said = 0;
  const round = () => Math.min(results.length - (flying ? 1 : 0), ROUNDS - 1);
  /** Halbe Breite des goldenen Felds; die innere Hälfte ist perfekt. */
  const half = () => Math.round(0.075 * ease * (1 - 0.12 * round()) * BAR / 2) * 2 / BAR;
  const at = now => browned(Math.max(0, now - from) / BROWNING[paces[round()]]);
  // was in der Pfanne liegt: Fladen, Fisch oder Schnitzel
  const form = tag("o", !dish ? 2 : dish.id.includes("pancake") || dish.id.endsWith("_cakes") ? 0 : fishy(dish, /fish|cod|salmon/) ? 1 : 2) + shortly(quick) + partOf(which);
  const WORDS = ["perfect", "good", "close", "raw", "dark", "burnt"];
  const rate = (score, key, me) => {
    results.push(score);
    flying = PAUSE;
    said = WORDS.indexOf(key);
    me.say(t(`kitchen.kingdomsatwar.flip.${key}`), RATED[score][1]);
    if (score === 100) me.sound("note.bell", 1.4 + results.length * 0.1, 0.4);
    if (key === "burnt") me.sound("random.fizz", 0.7, 0.5);
    else me.sound("armor.equip_leather", 1.3, 0.6);
  };
  return {
    ...frame("flip", dish, which, quick, me => me.sound("random.pop", 0.8, 0.6)), how: [t("kaw.cook.how.flip.1"), t(quick ? "kaw.cook.how.quick.flip" : "kaw.cook.how.flip.2")],
    state: () => ({ done, flying, zone: zones[results.length], speed: 1000 / BROWNING[paces[round()]], results }),
    step(input, me) {
      if (flying) {
        if (--flying) return undefined;
        if (results.length >= ROUNDS) return Math.round(results.reduce((a, b) => a + b, 0) / ROUNDS);
        from = undefined;
      }
      if (from === undefined) {
        from = me.now;
        beat++;
      }
      done = shown = at(me.now);
      if (me.t % 10 === 0) me.sound("random.fizz", rand(1.8, 2), 0.12);
      if (input.tap) {
        const seen = moments(input, me).map(at), goal = zones[results.length], off = nearest(seen, goal), w = half(), tick = at(me.now) - at(me.now - 50), far = Math.max(0, Math.abs(off) - 0.004 - tick * me.slack / 50);
        learnLag(me.player, (seen[1] - goal) / Math.max(0.01, tick));
        done = goal + off;
        rate(far <= w * 0.5 ? 100 : far <= w ? 75 : far <= w * 2 ? 35 : 0, far <= w * 0.5 ? "perfect" : far <= w ? "good" : far <= w * 2 ? "close" : off < 0 ? "raw" : "dark", me);
      } else if (done >= 1) rate(0, "burnt", me);
      return undefined;
    },
    picture(me) {
      if (from === undefined) return `W${cardOf(me, quick)}${form}${keysOf(me)}`;
      const n = round(), goal = zones[n], same = `${digits("z", goal * BAR / 2)}${tag("w", half() * BAR, 2)}${results.map((score, i) => tag("abc"[i], star(score))).join("")}${form}${keysOf(me)}`;
      if (!flying) return `W${tag("s", paces[n])}${tag("x", beat % 10)}${tag("g", n)}${same}`;
      return `W${digits("r", shown * BAR / 2)}${digits("p", done * BAR / 2)}${tag("v", said)}${tag("f", done > goal + half() * 2.5 ? 2 : done < goal - half() * 2 ? 0 : 1)}${same}`;
    },
    draw(me) {
      const n = round(), w = half();
      const marks = Array.from({ length: ROUNDS }, (_, i) => (results[i] === undefined ? G.star_empty : results[i] >= 75 ? G.star : results[i] ? "§e◆§r" : G.no)).join("");
      return [head(G.flip, t("kitchen.kingdomsatwar.game.flip"), "  ", marks, ...verdict(me)), bar(zone(zones[n], w * 0.5, w, w * 2), done)];
    },
  };
}

// ------------------------------------------------------------------------------------------- Schneiden und Würzen
/** So viele Bildpunkte fährt das Messer hin und her (der Fisch ist 128 breit und beginnt nach 8). So lange (Millisekunden) braucht es dafür, bei jedem Schnitt weniger; so lange rieselt es,
 *  bis alles versalzen ist. Dieselben Zahlen in tools/kaw/spiele.py. */
const PATH = 144, EDGE = 8, GLIDES = [1516, 1404, 1307, 1222, 1148], POUR = 2381;
/** Der erste Lauf beginnt mitten auf dem Weg, dort, wo eben geschnitten wurde: Seine Dauer schickt der Server in Schritten von so vielen Millisekunden. */
const NOTCH = 25;
/** Das Messer gleitet hin und her: drücken, wenn es über der leuchtenden Marke steht – fünf Schnitte. Dann halten zum Würzen und an der Marke loslassen. (Kurz: drei Schnitte, und
 *  gewürzt wird nicht. Sie liegen auf dem ersten, dritten und fünften der Plätze, die das Bild kennt.) */
export function chop({ ease = 1, dish, step: which, quick = false } = {}) {
  const CUTS = quick ? 3 : 5, SALT = 84, REST = 5, OVER = 12, spot = i => (quick ? 2 * i : i);
  const marks = Array.from({ length: CUTS }, (_, i) => EDGE + (quick ? 20 + 44 * i : 14 + 25 * i) + randInt(-5, 5));
  const goal = Math.round(rand(0.5, 0.8) * SALT) / SALT;
  const cuts = [], places = [];
  let from, side = 0, beat = 0, knife = 0, shown = 0, rest = 0, pouring, salt = 0, seasoned, over = 0, said = 0, first = 0, begun = 0;
  const n = () => Math.min(cuts.length - (rest ? 1 : 0), CUTS - 1), time = () => GLIDES[n()];
  const grade = (off, a, b, c) => (off <= a * ease ? 100 : off <= b * ease ? 70 : off <= c * ease ? 35 : 0);
  /** (`past`: wie es lief, ehe es zuletzt neu ansetzte – wessen Schnitt gleich danach ankommt, der sah es noch so.) */
  let past;
  const at = now => {
    const run = past && now < from ? past : { from, side };
    const gone = Math.max(0, now - run.from) / time(), leg = Math.floor(gone), part = gone - leg, left = (leg + run.side) % 2 === 0;
    return { place: (left ? part : 1 - part) * PATH, way: left ? 1 : -1, leg };
  };
  /** Das Messer läuft (weiter): von `place` aus nach rechts (`way` 1) oder links. */
  const begin = (me, place = 0, way = 1, before = undefined) => {
    side = way > 0 ? 0 : 1;
    past = before;
    beat = (beat + 1) % 10;
    // (der Rest dieses Laufs in ganzen Schritten: Dafür rückt der Anfang höchstens drei Bildpunkte weiter)
    first = Math.floor((way > 0 ? PATH - place : place) / PATH * time() / NOTCH);
    const left = first * NOTCH / time() * PATH;
    begun = Math.round(way > 0 ? PATH - left : left);
    from = me.now - (time() - first * NOTCH);
  };
  const SEASON = ["perfect", "good", "little", "much", "bland", "over"];
  const season = me => {
    const off = salt - goal, score = salt >= 1 ? 0 : grade(Math.max(0, Math.abs(off) - me.slack / POUR), 0.045, 0.09, 0.16);
    seasoned = score;
    over = OVER;
    const key = salt >= 1 ? "over" : score === 100 ? "perfect" : score === 70 ? "good" : score === 35 ? (off < 0 ? "little" : "much") : off < 0 ? "bland" : "over";
    said = SEASON.indexOf(key);
    me.say(t(`kitchen.kingdomsatwar.season.${key}`), RATED[score][1]);
    if (score === 100) me.sound("note.bell", 1.7, 0.4);
  };
  const seasoning = () => !quick && cuts.length >= CUTS && !rest;
  // was auf dem Brett liegt: Fisch, Wurzel oder Grünes
  const kind = tag("j", !dish ? 1 : fishy(dish, /fish|sushi/) ? 0 : /salad|wraps|cold_soup/.test(dish.id) ? 2 : 1) + shortly(quick) + partOf(which);
  return {
    ...frame("chop", dish, which, quick), how: [t("kaw.cook.how.chop.1"), t(quick ? "kaw.cook.how.quick.chop" : "kaw.cook.how.chop.2")],
    state: () => ({ knife: knife / PATH, way: from === undefined ? 1 : at(Date.now()).way, pace: 50 / time(), mark: marks[cuts.length] === undefined ? undefined : marks[cuts.length] / PATH, cuts, salt, goal, fill: 50 / POUR,
      seasoning: seasoning(), over, rest }),
    step(input, me) {
      if (over) return --over === 0 ? Math.round(0.7 * cuts.reduce((a, b) => a + b, 0) / CUTS + 0.3 * seasoned) : undefined;
      if (from === undefined) begin(me);
      if (rest) {
        if (--rest) return undefined;
        if (cuts.length < CUTS) begin(me, knife, side ? -1 : 1);
        else if (quick) return Math.round(cuts.reduce((a, b) => a + b, 0) / CUTS);
        return undefined;
      }
      if (cuts.length < CUTS) {
        const { place, way, leg } = at(me.now);
        knife = shown = place;
        if (leg >= RUNS) begin(me, place, way, { from, side });
        if (!input.tap) return undefined;
        const mark = marks[cuts.length], seen = moments(input, me).map(at), tick = 50 / time() * PATH;
        const best = seen.reduce((a, b) => (Math.abs(b.place - mark) < Math.abs(a.place - mark) ? b : a));
        learnLag(me.player, astrayBy(t => at(me.now - t * 50 - input.since * 0.5).place, mark, input.lag), true);
        const score = grade(Math.max(0, Math.abs(best.place - mark) - tick * me.slack / 50), 5, 9, 14);
        knife = best.place;
        side = best.way > 0 ? 0 : 1;
        cuts.push(score);
        places.push(clamp(Math.round(knife), EDGE + 2, PATH - EDGE - 2));
        rest = REST;
        said = ["perfect", "good", "close", "miss"].indexOf(RATED[score][0]);
        me.say(t(`kitchen.kingdomsatwar.chop.${RATED[score][0]}`), RATED[score][1]);
        me.sound("hit.wood", rand(1.4, 1.6), 0.9);
        if (score === 100) me.sound("note.hat", 1.6, 0.5);
        return undefined;
      }
      // Würzen: Es rieselt, sobald er drückt (dass er die Maustaste wirklich hält, meldet das Spiel manchmal erst ein paar Ticks später)
      if (pouring === undefined && (input.held || input.tap)) pouring = me.now;
      if (pouring === undefined) return undefined;
      const up = input.held ? undefined : input.changes.filter(change => !change.held).pop()?.ago ?? (me.now - pouring > 350 ? 0 : undefined);
      if (up === undefined) {
        salt = Math.min(1, (me.now - pouring) / POUR);
        if (me.t % 3 === 0) me.sound("dig.sand", rand(1.8, 2), 0.25);
        if (salt >= 1) season(me);
        return undefined;
      }
      salt = clamp((me.now - up * 50 - input.since / 2 - pouring - input.lag * 50) / POUR, 0, 1);       // so viel sah er, als er losließ
      // Nur angetippt – ein Mausklick, oder er schnitt noch weiter: Das Ziel liegt nie unter der Hälfte, so wollte es niemand. Es geht von vorn los, statt fade zu enden
      if (salt < 0.2) [pouring, salt] = [undefined, 0];
      else season(me);
      return undefined;
    },
    picture(me) {
      if (from === undefined) return `S${cardOf(me, quick)}${kind}${keysOf(me)}`;
      const same = marks.map((mark, i) => (i < cuts.length ? "" : tag("m", spot(i) * 1000 + mark, 4))).join("") + cuts.map((score, i) => tag("K", spot(i) * 10 + star(score), 2) + digits("abcde"[spot(i)], places[i])).join("") + kind + keysOf(me);
      if (!seasoning()) {
        if (rest || cuts.length >= CUTS) return `S${digits("r", shown / 2)}${digits("p", knife / 2)}${tag("v", said)}${same}`;
        return `S${tag("s", cuts.length)}${tag("h", side)}${digits("t", begun)}${tag("g", first, 2)}${tag("x", beat)}${tag("u", spot(cuts.length))}${same}`;
      }
      const salted = `${digits("z", goal * SALT)}${tag("w", clamp(0.045 * ease * SALT, 3, 11), 2)}`;
      if (over) return `S${digits("l", salt * SALT)}${tag("q", said)}${tag("f", star(seasoned))}${salted}${same}`;
      return `S${tag("o", pouring === undefined ? 0 : 1)}${salted}${same}`;
    },
    draw(me) {
      if (seasoning()) {
        const w = [0.045, 0.09, 0.16].map(x => x * ease), place = zone(goal, w[0], w[1], w[2]);
        return [head(G.chop, t("kitchen.kingdomsatwar.hint.season"), "  ", G.jump, ...verdict(me)), bar(x => (x <= salt && place(x) === "empty" ? "fill" : place(x)), salt)];
      }
      const cell = place => Math.floor(place / PATH * WIDTH);
      return [
        head(G.chop, t("kitchen.kingdomsatwar.game.chop"), "  ", stars(cuts.filter(c => c >= 70).length, CUTS), ...verdict(me)),
        bar((_, i) => {
          const which = marks.findIndex(mark => cell(mark) === i);
          return which < 0 ? "empty" : which < cuts.length ? (cuts[which] ? "done" : "bad") : which === cuts.length ? "best" : "mark";
        }, knife / PATH),
      ];
    },
  };
}

export const GAMES = { stir, heat, flip, chop };

/** Das fertige Gericht im Rahmen der Küche, mit Sternen und Punkten – bis er klickt: Dann steht er wieder vor seinen Rezepten (`again`), wie in Java. */
export async function proud(player, block, dish, { quality, line, again }) {
  player.playSound(quality > 1 ? "random.levelup" : "random.orb", { pitch: [0.9, 0.9, 1.2, 1][quality], volume: 0.6 });
  const how = await show(player, `E${tag("q", quality)}${plate(dish)}`, { stay: 300, wait: 12, name: titleOf(dish), line: ["E§r", ...line], at: block.location, block });
  if (how === "click" && again) soon(again, "Küche");
}
