// Die vier Minispiele der Küche, nach den Regeln der Java-Mod (client/kitchen), für Tastatur, Bildschirm und Knöpfe: Rühren mit WASD oder dem Stick, Hitze halten
// mit der gehaltenen Leertaste, Wenden und Schneiden mit dem richtigen Augenblick. Jedes gibt 0 bis 100 Punkte. `ease` > 1 (Kochkunst) macht alle
// Felder breiter. `dish` ist das Gericht (für Titel und Bilder), `step` [1, 2]: das erste von zwei Spielen. `quick`: die kurze Fassung für die einfache Küche (home.js) –
// halb so lang rühren und schüren, jede Seite einmal wenden, drei Schnitte ohne Würzen; das Bild erkennt sie an der Marke Q1_.
//
// Was sich vorhersehen lässt, läuft nach der Uhr (Bräune, Messer, Salz): Das Gerät bewegt es selbst, gewertet wird, was der Spieler sah, als er drückte
// (`moments`). Was von seiner Hand abhängt (Hitze, Löffel, der wandernde Punkt), rechnet der Server Tick für Tick; das Gerät lässt es zu dem Ort gleiten, an dem es
// gleich sein wird (AHEAD), und bekommt fünfmal je Sekunde oder sofort, wenn sich etwas tut, das nächste Stück.
import { DIAL, G, SWIRL } from "../data/craft_glyphs.js";
import { t } from "../core/text.js";
import { clamp, rand, randInt } from "../core/vec.js";
import { bar, stars, zone, WIDTH } from "./bar.js";
import { HOME } from "../data/recipes_home.js";
import { SOUPS } from "../data/spiele.js";
import { nameOf } from "../core/icons.js";
import { DISHES, qualityOf } from "./dishes.js";
import { chime, digits, glide, learnLag, moments, RUNS, sheet, tag } from "./play.js";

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

/** Name und Bild des Gerichts; dahinter, das wievielte Spiel es ist. */
export const titleOf = (dish, step) => dish && ["K", nameOf(dish.item ?? `kingdomsatwar:${dish.id}`), ...(step ? [` §7${step[0]}/${step[1]}`] : [])];
/** Alle, erst die Gerichte mit Rezept, dann die einfachen (sie haben ein `item`: was herauskommt). Unsere Bilder liegen in dieser Reihenfolge auf Blättern, die von Minecraft
 *  stehen für sich (dieselbe Ordnung in tools/kaw/spiele.py, Kitchen). */
const ALL = [...DISHES, ...HOME], foreign = dish => !!dish?.item?.startsWith("minecraft:");
const OURS = ALL.filter(dish => !foreign(dish)).map(dish => dish.id), THEIRS = [...new Set(HOME.filter(foreign).map(dish => dish.item))];
const numberOf = dish => ALL.findIndex(other => other.id === dish?.id);
export const plate = dish => (foreign(dish) ? sheet(THEIRS.indexOf(dish.item), true) : sheet(OURS.indexOf(dish?.id)));
/** Liegt Fisch in der Pfanne oder auf dem Brett? */
const fishy = (dish, words) => dish.needs.some(need => need.fish) || words.test(dish.id);
const keysOf = me => me.keys ?? "", shortly = quick => (quick ? tag("Q", 1) : "");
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

// ------------------------------------------------------------------------------------------- Rühren
/** Das leuchtende Feld wandert um den Topf, mal schneller, mal langsamer, ab und zu kehrt es um: in seine Richtung lenken. */
export function stir({ ease = 1, dish, step: which, quick = false } = {}) {
  const TICKS = quick ? 80 : 160, GRACE = 12, soup = tag("y", SOUPS[numberOf(dish)] ?? 0) + shortly(quick);
  const p1 = rand(0, TWO_PI);
  let angle = rand(0, TWO_PI), way = Math.random() < 0.5 ? 1 : -1, last = -99, next = rand(1.8, 3.0), credit = 0, counted = 0, spoon, hit = 0;
  let marks = "", before = 99, turns = 0;
  const news = { stirred: true, last: -9 }, dot = glide();
  const past = [], around = (a, steps) => Math.round(((a % TWO_PI) + TWO_PI) % TWO_PI / TWO_PI * steps) % steps, begin = angle;
  const speed = time => way * wave(time, p1, 0.9, 1.7) * clamp((time - last) / 0.5, 0.15, 1) / 20;
  return {
    name: titleOf(dish, which), icon: G.stir, title: t("kitchen.kingdomsatwar.game.stir"), how: [t("kaw.cook.how.stir.1"), t("kaw.cook.how.stir.2")], stick: true, ticks: TICKS,
    get target() {
      return angle;
    },
    step(input, me) {
      const time = me.t / 20;
      if (time >= next) {
        way = -way;
        last = time;
        next += rand(2.2, 3.8);
        news.stirred = true;
        me.sound("note.hat", 0.8, 0.35);                               // man hört, dass es umkehrt
      }
      turns += speed(time);                                            // wie weit insgesamt, ohne bei einer vollen Runde von vorn zu zählen
      angle = (angle + speed(time) + TWO_PI) % TWO_PI;
      past.unshift(angle);
      past.length = Math.min(past.length, 10);
      spoon = Math.hypot(input.x, input.y) > 0.35 ? (Math.atan2(input.x, input.y) + TWO_PI) % TWO_PI : undefined;
      if (me.t > GRACE) {
        const seen = past[clamp(Math.round(input.lag) - me.early, 0, past.length - 1)];
        const off = spoon === undefined ? 9 : Math.abs(turn(seen, spoon));
        // (ein Umkehren sieht, wer weit weg spielt, erst später, und sein Lenken kommt später an: Für ihn ist das Feld bis zu einem Sechstel breiter)
        hit = off <= 0.52 * ease * (1 + 0.4 * ((me.wide ?? 1) - 1)) ? 1 : off <= 1.0 * ease ? 0.5 : 0;
        credit += hit;
        counted++;
        if (hit === 1 && me.t % 7 === 0) me.sound("bubble.pop", rand(0.9, 1.4), 0.35);
      }
      return me.t >= TICKS ? points(credit / counted) : undefined;
    },
    picture(me) {
      if (!me.t) return `R${tag("i", 1)}${soup}${keysOf(me)}`;
      const now = spoon === undefined ? 99 : around(spoon, 16);
      if (now !== before) news.stirred = true;
      if (due(news, me)) {
        let to = begin + turns;
        const steps = a => a / TWO_PI * 64, wrapped = n => ((n % 64) + 64) % 64, here = to;
        for (let i = 1; i <= me.early + AHEAD; i++) to += speed((me.t + i) / 20);
        const [a, b] = dot(me, steps(to), steps(here));
        const score = points(counted ? credit / counted : 1);
        marks = `R${tag("a", wrapped(a), 2)}${tag("b", wrapped(b), 2)}${tag("c", before, 2)}${tag("d", now, 2)}${tag("g", hit === 1 ? 1 : 0)}${tag("r", way > 0 ? 1 : 0)}`
          + `${tag("p", score * 0.15, 2)}${digits("z", score)}${tag("t", (TICKS - me.t) / TICKS * 16, 2)}${soup}${beatOf(me)}${keysOf(me)}`;
        before = now;
      }
      return marks;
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
/** `PUFF`: Ein Mausklick ist ein Stoß mit dem Blasebalg – wie lange die Maus drückt, meldet das Spiel nicht. `RISE`: So viele Ticks (und den Weg zum Server) lang zählt noch
 *  nichts, da kommt das Feuer erst hoch. `HALF`: das halbe Feld (in Java 0,11, dort ohne Weg). Das Feuer ist so träge wie in Java seit 1.1: Mit 1,7 und 1,2 schoss es beim
 *  kleinsten Druck durch das Feld (nachgespielt mit 250 ms Reaktion: 82 statt 62 Punkte, misslungen 0 statt 13 von 100) */
const PUFF = 0.25, RISE = 20, HALF = 0.12;
/** Halten facht das Feuer an, Loslassen lässt es sinken; das grüne Feld wandert, und Windstöße rütteln daran. */
export function heat({ ease = 1, dish, step: which, quick = false } = {}) {
  const TICKS = quick ? 100 : 200, meal = plate(dish) + shortly(quick), TUBE = 104;                                    // so viele Bildpunkte ist das Thermometer hoch
  const phase = rand(0, TWO_PI);
  let level = 0.25, speed = 0, gust = rand(1, 2), credit = 0, counted = 0, half = HALF * ease;
  // So schnell geht hier alles: Wer weit weg vom Server spielt, dem gehorcht das Feuer später; ginge es gleich schnell, pendelte es weiter, als das Feld breit ist (nachgespielt)
  let pace = 1;
  let marks = "", held = false, right = false, rang = -99;
  const news = { stirred: true, last: -9 }, column = glide(), field = glide();
  const middle = time => wave(time * pace, phase, 0.34, 0.7);
  const swing = (now, on) => {
    now.speed = (now.speed + (on ? 0.9 : -0.65) / 20 * pace) * 0.15 ** (0.05 * pace);
    now.level += now.speed / 20 * pace;
    if (now.level <= 0 || now.level >= 1) Object.assign(now, { level: clamp(now.level, 0, 1), speed: 0 });
    return now;
  };
  return {
    name: titleOf(dish, which), icon: G.heat, title: t("kitchen.kingdomsatwar.game.heat"), how: [t("kaw.cook.how.heat.1"), t("kaw.cook.how.heat.2")], ticks: TICKS,
    state: () => ({ level, speed, half }),
    middle,
    step(input, me) {
      if (me.t === 1) pace = 1 - 0.05 * clamp(input.lag - 1.5, 0, 8.5);
      const time = me.t / 20;
      half = HALF * ease * (me.wide ?? 1);
      if (time >= gust) {
        speed += (Math.random() < 0.5 ? 1 : -1) * rand(0.1, 0.2);
        gust += rand(1.4, 2.6) / pace;
        news.stirred = true;
      }
      if (input.sure !== held || input.presses.length) news.stirred = true;
      held = input.sure;
      if (!held) speed += PUFF * input.presses.length;
      ({ level, speed } = swing({ level, speed }, held));
      const off = Math.abs(level - middle(time));
      if (me.t > RISE + input.lag) {
        credit += off <= half ? 1 : off <= half * 2 ? 0.4 : 0;
        counted++;
      }
      if (off <= half && !right && me.t - rang > 14) me.sound("random.orb", 1.5, 0.15);     // man hört, dass es jetzt stimmt
      if (off <= half) rang = me.t;
      right = off <= half;
      if (input.tap || (held && me.t % 9 === 0)) me.sound("mob.ghast.fireball", rand(1.5, 1.8), 0.12);
      if (me.t % 24 === 0) me.sound("block.campfire.crackle", 1, 0.6);
      return me.t >= TICKS ? points(credit / counted) : undefined;
    },
    picture(me) {
      if (!me.t) return `H${tag("i", 1)}${meal}${keysOf(me)}`;
      if (due(news, me)) {
        const time = (me.t + me.early) / 20, place = middle(time), to = { level, speed };
        for (let i = 0; i < me.early; i++) swing(to, held);
        const at = to.level, off = at - place;
        for (let i = 0; i < AHEAD; i++) swing(to, held);
        const [a, b] = column(me, to.level * TUBE, at * TUBE), [c, d] = field(me, middle(time + AHEAD / 20) * TUBE, place * TUBE);
        marks = `H${digits("a", a)}${digits("b", b)}${digits("c", c)}${digits("d", d)}${tag("w", clamp(half * TUBE, 8, 24), 2)}`
          + `${tag("e", clamp(Math.floor(at * 5), 0, 4))}${tag("h", held ? 1 : 0)}${tag("u", Math.abs(off) <= half ? 1 : off < 0 ? 0 : 2)}${tag("t", (TICKS - me.t) / TICKS * 20, 2)}${meal}${beatOf(me)}${keysOf(me)}`;
      }
      return marks;
    },
    draw(me) {
      const place = middle(me.t / 20), off = level - place, score = points(credit / Math.max(1, counted));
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
/** Punkte als Stern im Bild: 3 golden, 2 silbern, 1 bronzen, 0 leer. */
const star = score => (score >= 100 ? 3 : score >= 70 ? 2 : score >= 35 ? 1 : 0);

/** So lange (Millisekunden) dauert es, bis es verbrennt (dieselben in tools/kaw/spiele.py). */
const BROWNING = [2800, 2500, 2250, 2000, 1800];
/** Die Bräune zu einem Teil dieser Zeit: erst langsam, dann schneller. */
const browned = f => (f < 0.5 ? f * 0.916 : Math.min(1, 0.458 + (f - 0.5) * 1.084));

/** Die Bräune wächst: im goldenen Feld drücken – dreimal (kurz: jede Seite einmal), jedes Mal schneller und enger. */
export function flip({ ease = 1, dish, step: which, quick = false } = {}) {
  const ROUNDS = quick ? 2 : 3, PAUSE = 19, BAR = 160;
  const paces = Array.from({ length: ROUNDS }, (_, i) => i + randInt(0, 2));
  const zones = Array.from({ length: ROUNDS }, () => Math.round(rand(0.56, 0.76) * BAR / 2) * 2 / BAR);
  const results = [];
  let from, done = 0, shown = 0, flying = 0, beat = 0, said = 0, wide = 1, run = 0;
  const round = () => Math.min(results.length - (flying ? 1 : 0), ROUNDS - 1);
  /** Halbe Breite des goldenen Felds; die innere Hälfte ist perfekt. */
  const half = () => Math.round(0.075 * ease * wide * (1 - 0.12 * round()) * BAR / 2) * 2 / BAR;
  const at = now => browned(Math.max(0, now - from) / BROWNING[paces[round()]]);
  // was in der Pfanne liegt: Fladen, Fisch oder Schnitzel
  const form = tag("o", !dish ? 2 : dish.id.includes("pancake") || dish.id.endsWith("_cakes") ? 0 : fishy(dish, /fish|cod|salmon/) ? 1 : 2) + shortly(quick);
  const WORDS = ["perfect", "good", "close", "raw", "dark", "burnt"];
  const rate = (score, key, me) => {
    results.push(score);
    flying = PAUSE;
    said = WORDS.indexOf(key);
    me.say(t(`kitchen.kingdomsatwar.flip.${key}`), RATED[score][1]);
    run = score === 100 ? run + 1 : 0;
    if (run) chime(me, run);
    me.sound(score ? "armor.equip_leather" : "random.fizz", score ? 1.3 : 0.8, 0.6);
  };
  return {
    name: titleOf(dish, which), icon: G.flip, title: t("kitchen.kingdomsatwar.game.flip"), how: [t("kaw.cook.how.flip.1"), t(quick ? "kaw.cook.how.quick.flip" : "kaw.cook.how.flip.2")],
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
        wide = me.wide ?? 1;
      }
      done = shown = at(me.now);
      if (me.t % 10 === 0) me.sound("random.fizz", rand(1.8, 2), 0.08);
      if (input.tap) {
        const seen = moments(input, me).map(at), goal = zones[results.length], off = nearest(seen, goal), w = half(), far = Math.max(0, Math.abs(off) - 0.004);
        learnLag(me.player, (seen[1] - goal) / Math.max(0.01, at(me.now) - at(me.now - 50)));
        done = goal + off;
        rate(far <= w * 0.5 ? 100 : far <= w ? 75 : far <= w * 2 ? 35 : 0, far <= w * 0.5 ? "perfect" : far <= w ? "good" : far <= w * 2 ? "close" : off < 0 ? "raw" : "dark", me);
      } else if (done >= 1) rate(0, "burnt", me);
      return undefined;
    },
    picture(me) {
      if (from === undefined) return `W${tag("i", 1)}${form}${keysOf(me)}`;
      const n = round(), goal = zones[n], same = `${digits("z", goal * BAR / 2)}${tag("w", half() * BAR, 2)}${results.map((score, i) => tag("abc"[i], star(score))).join("")}${form}${keysOf(me)}`;
      if (!flying) return `W${tag("s", paces[n])}${tag("x", beat % 10)}${same}`;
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
/** So lange (Millisekunden) gleitet das Messer einmal über das Brett, bei jedem Schnitt schneller; so lange rieselt es, bis alles versalzen ist. */
const GLIDES = [2300, 2100, 1950, 1800, 1650], POUR = 2400;            // dieselben in tools/kaw/spiele.py
/** Das Messer gleitet hin und her: drücken, wenn es über der goldenen Marke steht – fünf Schnitte. Dann halten zum Würzen und an der Marke loslassen. (Kurz: drei Schnitte, und
 *  gewürzt wird nicht. Sie liegen auf dem ersten, dritten und fünften der Plätze, die das Bild kennt.) */
export function chop({ ease = 1, dish, step: which, quick = false } = {}) {
  const CUTS = quick ? 3 : 5, PATH = 144, SALT = 84, REST = 10, OVER = 16, spot = i => (quick ? 2 * i : i);
  const marks = Array.from({ length: CUTS }, (_, i) => Math.round((0.15 + spot(i) * 0.174 + rand(-0.035, 0.035)) * PATH) / PATH);
  const goal = Math.round(rand(0.5, 0.8) * SALT) / SALT;
  const cuts = [];
  let from, side = 0, beat = 0, knife = 0, shown = 0, rest = 0, pouring, salt = 0, seasoned, over = 0, said = 0, wide = 1, run = 0;
  const n = () => Math.min(cuts.length - (rest ? 1 : 0), CUTS - 1), time = () => GLIDES[n()];
  const grade = (off, a, b, c, more = ease * wide) => (off <= a * more ? 100 : off <= b * more ? 70 : off <= c * more ? 35 : 0);
  const at = now => {
    const gone = Math.max(0, now - from) / time(), leg = Math.floor(gone), part = gone - leg, left = (leg + side) % 2 === 0;
    return { place: left ? part : 1 - part, way: left ? 1 : -1, leg };
  };
  const begin = (me, where = 0) => {
    from = me.now;
    side = where;
    beat = (beat + 1) % 10;
    wide = me.wide ?? 1;
  };
  const SEASON = ["perfect", "good", "little", "much", "bland", "over"];
  const season = me => {
    const off = salt - goal, score = salt >= 1 ? 0 : grade(Math.abs(off), 0.05, 0.095, 0.165);
    seasoned = score;
    over = OVER;
    const key = salt >= 1 ? "over" : score === 100 ? "perfect" : score === 70 ? "good" : score === 35 ? (off < 0 ? "little" : "much") : off < 0 ? "bland" : "over";
    said = SEASON.indexOf(key);
    me.say(t(`kitchen.kingdomsatwar.season.${key}`), RATED[score][1]);
    me.sound(score === 100 ? "note.bell" : "random.pop", score === 100 ? 1.7 : 1, 0.5);
  };
  const seasoning = () => !quick && cuts.length >= CUTS && !rest;
  // was auf dem Brett liegt: Fisch, Wurzel oder Grünes
  const kind = tag("j", !dish ? 1 : fishy(dish, /fish|sushi/) ? 0 : /salad|wraps|cold_soup/.test(dish.id) ? 2 : 1) + shortly(quick);
  return {
    name: titleOf(dish, which), icon: G.chop, title: t("kitchen.kingdomsatwar.game.chop"), how: [t("kaw.cook.how.chop.1"), t(quick ? "kaw.cook.how.quick.chop" : "kaw.cook.how.chop.2")],
    state: () => ({ knife, way: from === undefined ? 1 : at(Date.now()).way, pace: 50 / time(), mark: marks[cuts.length], cuts, salt, goal, fill: 50 / POUR, seasoning: seasoning(), over }),
    step(input, me) {
      if (over) return --over === 0 ? Math.round(0.7 * cuts.reduce((a, b) => a + b, 0) / CUTS + 0.3 * seasoned) : undefined;
      if (from === undefined) begin(me);
      if (rest) {
        if (--rest) return undefined;
        if (quick && cuts.length >= CUTS) return Math.round(cuts.reduce((a, b) => a + b, 0) / CUTS);
        begin(me);
        return undefined;
      }
      if (cuts.length < CUTS) {
        const { place, leg } = at(me.now);
        knife = shown = place;
        if (leg >= RUNS) begin(me, (leg + side) % 2);
        if (!input.tap) return undefined;
        const goalAt = marks[cuts.length], seen = moments(input, me).map(at), middle = seen[1], ticks = time() / 50;
        const best = seen.reduce((a, b) => (Math.abs(b.place - goalAt) < Math.abs(a.place - goalAt) ? b : a));
        learnLag(me.player, (middle.place - goalAt) * middle.way * ticks);
        // je Schlag zählt die Zeit neben der Marke (in Ticks), etwa so eng wie in Java
        // (die Marke ist ein Strich: Schwankt der Weg zum Server, trifft das hier doppelt)
        const score = grade(Math.abs(best.place - goalAt) * ticks, 0.65, 1.7, 3.2, ease * wide * wide);
        knife = best.place;
        cuts.push(score);
        rest = REST;
        said = ["perfect", "good", "close", "miss"].indexOf(RATED[score][0]);
        me.say(t(`kitchen.kingdomsatwar.chop.${RATED[score][0]}`), RATED[score][1]);
        me.sound("dig.wood", rand(1.4, 1.6), 0.8);
        run = score === 100 ? run + 1 : 0;
        if (run) chime(me, run);
        return undefined;
      }
      if (input.held) {
        pouring ??= me.now - input.since / 2;
        salt = Math.min(1, (me.now - pouring) / POUR);
        if (me.t % 3 === 0) me.sound("dig.sand", rand(1.8, 2), 0.25);
        if (salt >= 1) season(me);
      } else if (pouring !== undefined) {
        salt = clamp((me.now - input.over - input.since / 2 - pouring - input.lag * 50) / POUR, 0, 1);       // so viel sah er, als er losließ
        // Nur angetippt – ein Mausklick, oder er schnitt noch weiter: Das Ziel liegt nie unter der Hälfte, so wollte es niemand. Es geht von vorn los, statt fade zu enden
        if (salt < 0.2) [pouring, salt] = [undefined, 0];
        else season(me);
      }
      return undefined;
    },
    picture(me) {
      if (from === undefined) return `S${tag("i", 1)}${kind}${keysOf(me)}`;
      const same = marks.map((mark, i) => tag("m", spot(i) * 1000 + Math.round(mark * PATH), 4)).join("") + cuts.map((score, i) => tag("abcde"[spot(i)], star(score))).join("") + kind + keysOf(me);
      if (!seasoning()) {
        if (rest || cuts.length >= CUTS) return `S${digits("r", shown * PATH / 2)}${digits("p", knife * PATH / 2)}${tag("v", said)}${same}`;
        return `S${tag("s", cuts.length)}${tag("h", side)}${tag("x", beat)}${tag("u", spot(cuts.length))}${same}`;
      }
      const salted = `${digits("z", goal * SALT)}${tag("w", clamp(0.05 * ease * wide * SALT, 3, 11), 2)}`;
      if (over) return `S${digits("l", salt * SALT)}${tag("q", said)}${tag("f", star(seasoned))}${salted}${same}`;
      return `S${tag("o", pouring === undefined ? 0 : 1)}${salted}${same}`;
    },
    draw(me) {
      if (seasoning()) {
        const w = [0.05, 0.095, 0.165].map(x => x * ease * wide), place = zone(goal, w[0], w[1], w[2]);
        return [head(G.chop, t("kitchen.kingdomsatwar.hint.season"), "  ", G.jump, ...verdict(me)), bar(x => (x <= salt && place(x) === "empty" ? "fill" : place(x)), salt)];
      }
      const cell = place => Math.floor(place * WIDTH);
      return [
        head(G.chop, t("kitchen.kingdomsatwar.game.chop"), "  ", stars(cuts.filter(c => c >= 70).length, CUTS), ...verdict(me)),
        bar((_, i) => {
          const which = marks.findIndex(mark => cell(mark) === i);
          return which < 0 ? "empty" : which < cuts.length ? (cuts[which] ? "done" : "bad") : which === cuts.length ? "best" : "mark";
        }, knife),
      ];
    },
  };
}

export const GAMES = { stir, heat, flip, chop };

/** Zwischen zwei Spielen eines Gerichts: wie gut das erste war. Geht nach anderthalb Sekunden oder mit einem Druck weiter. */
export const between = (dish, name, score, step) => ({
  name: titleOf(dish, step), icon: G[name], title: t(`kitchen.kingdomsatwar.game.${name}`), how: [], now: true,
  step(input, me) {
    if (me.t === 1) me.sound(score >= 45 ? "random.orb" : "random.pop", score >= 90 ? 1.3 : score >= 70 ? 1.15 : 1, 0.4);
    // (die ersten Klicks galten noch dem Spiel davor)
    return me.t >= 30 || (me.t > 14 && input.tap) ? true : undefined;
  },
  picture: () => `E${tag("q", qualityOf(score))}${tag("c", score, 3)}${tag("b", Object.keys(GAMES).indexOf(name))}`,
  draw: () => [[t("kitchen.kingdomsatwar.points", t(`kitchen.kingdomsatwar.game.${name}`), score)]],
});
