// Der Drill, Zahl für Zahl nach der Java-Mod (fishing/FishFight): Halten zieht die Fangzone hinauf – erst sanft, dann stärker –, Loslassen lässt sie sinken, jeder Klick gibt ihr einen
// kleinen Schubs. Bleibt der Fisch darin, kommt er näher; liegt die Zone ungehalten am Boden, hängt die Schnur durch. 120 Schritte in der Sekunde.
//
// Java rechnet auf dem Gerät des Spielers, hier rechnet der Server, und sein Druck kommt ein paar Ticks später an. Darum zählt jeder zu dem Augenblick, den er dabei sah: Die Zone wird von
// dort an neu gerechnet (rewind.js; der Fisch nicht, der schwimmt, wie er will), und das Bild gleitet dorthin, wo sie jetzt wäre. So bewegt sich hier nichts schneller oder langsamer als
// in Java. Was bleibt, ist, dass er die Antwort auf seinen Druck erst nach dem Weg hin und zurück sieht: Dafür reißt sich der Fisch bei einem weiten Weg etwas langsamer los (`patient`).
import { FISH, G } from "../data/craft_glyphs.js";
import { t } from "../core/text.js";
import { clamp } from "../core/vec.js";
import { bar, gauge, WIDTH } from "../craft/bar.js";
import { due } from "../craft/games.js";
import { digits, glide, sheet, tag } from "../craft/play.js";
import { rewind } from "../craft/rewind.js";
import { ITEMS } from "./species.js";

const STEP = 1 / 120, STEPS = 6;                                      // (so viele je Tick)
/** Womit die Zone steigt und sinkt (Säulen je Sekunde²). `SOFT`: So viel vom Zug gilt sofort, der Rest kommt in `RAMP` Sekunden dazu. `KICK`: ein Klick; fällt die Zone gerade, nimmt er ihr
 *  dazu den Anteil `CATCH` ihres Schwungs, und er gilt `TAP` Sekunden lang als gehalten. */
const LIFT = 1.35, GRAVITY = 1.65, SOFT = 0.35, RAMP = 0.25, MAX = 1.05, KICK = 0.2, CATCH = 0.4, TAP = 0.08;
const START = 0.3, GRACE = 0.6, EDGE = 0.012, CHEST = 1.7, TIMEOUT = 20 * 150;
/** Was die Zone in diesem Augenblick beschleunigt: seit so vielen Sekunden gehalten (`hold`) – oder losgelassen (0) */
export const pull = (held, hold) => (held ? LIFT * (SOFT + (1 - SOFT) * Math.min(1, hold / RAMP)) : -GRAVITY);
/**
 * Was für wen gilt: `pace`: so schnell läuft die Zeit im Wasser, `patient`: so viel langsamer reißt sich der Fisch los, `edge`: so weit darf er über den Rand der Zone ragen (Anteil der
 * Säule; zu sehen ist beides nicht). Als Bild ist alles wie in Java, nur wer sehr weit vom Server weg spielt (`lag`: Ticks, core/lag.js; bis fünf gleicht es das Nachrechnen aus), bekommt mehr Geduld. Nachgespielt (tests/verzug.js):
 * So gelingen ihm so viele Fänge wie im eigenen Spiel. Die Textzeile hinkt nach und springt; dort schwimmt der Fisch in Zeitlupe.
 */
export function manners(shown = "picture", lag = 1) {
  if (shown === "line") return { pace: 0.6, patient: 1.3, edge: 0.05 };
  const far = clamp(lag - 5, 0, 5);
  return { pace: 1, patient: 1 + 0.1 * far, edge: EDGE + 0.008 * far };
}
const AGILITY = [0, 0.3, 0.55, 0.8, 1];
export const catchSeconds = d => 3.4 + 3.2 * d;
export const loseSeconds = d => 7.8 - 2.3 * d;
export const zoneSize = (d, bonus) => clamp((0.38 - 0.07 * d) * (1 + bonus), 0.21, 0.56);
/** Schwierige Fische lassen sich mehr Zeit (1: so schnell wie die anderen). */
const leisure = d => 1 - 0.4 * Math.max(0, d - 0.45);

/** Fisch und Truhe – was von der Hand des Spielers nicht abhängt. */
class Fish {
  constructor({ behavior, difficulty, rarity = 0 }, size, chest, random) {
    this.random = random;
    this.between = (a, b) => a + random() * (b - a);
    Object.assign(this, { base: behavior, behavior: behavior === "mixed" ? "steady" : behavior, d: difficulty, agile: AGILITY[rarity], size, slow: leisure(difficulty) });
    Object.assign(this, { time: 0, speed: 0, dashing: false, centerTime: 0, bursting: 0, dart: 0, chest: -1 });
    this.at = this.target = size / 2;                                  // er beginnt in der Zone: Wer gleich mithält, kann perfekt fangen
    this.center = this.between(0.3, 0.7);
    this.retarget = 0.45;
    this.moodTime = this.between(2.5, 4.5);
    this.burstIn = this.between(1.6, 3);
    this.chestAt = chest ? this.between(1.6, 4.2) : Infinity;
  }
  /** Wie er schwimmt: ruhig, stetig, oben, unten, zappelnd, in Schüssen oder launisch – seltene lebhafter, mit Ausbrüchen. */
  step() {
    const { d, between, random } = this, a = this.agile * (1 - 0.5 * d) * (this.base === "mixed" ? 0.6 : 1), pace = (1.25 - 0.6 * d) * (1 - 0.3 * a), range = 1 + 0.55 * a;
    this.time += STEP;
    this.dart = Math.max(0, this.dart - STEP * 2.5);
    this.retarget -= STEP * this.slow;
    this.moodTime -= STEP;
    if (this.base === "mixed" && this.moodTime <= 0) {
      this.behavior = ["steady", "floater", "sinker", "jitter", "darter"][Math.floor(random() * 5)];
      this.moodTime = between(3, 5);
      this.retarget = 0;
      this.dashing = false;
      this.center = this.at;
    }
    const wander = (low, high, edge) => {
      const step = between(low, high) * range * (random() < 0.5 ? 1 : -1), next = this.at + step;
      this.target = next < edge || next > 1 - edge ? this.at - step : next;
    };
    let stiff = (9 + 9 * d) * (1 + 0.4 * a), fast = (0.35 + 0.55 * d) * (1 + 0.4 * a);
    const ready = this.retarget <= 0;
    switch (this.behavior) {
      case "calm":
        if (ready) {
          wander(0.1, 0.3, 0.04);
          this.retarget = between(1.4, 2.8) * pace;
        }
        stiff = (6 + 6 * d) * (1 + 0.5 * a);
        fast = (0.22 + 0.35 * d) * (1 + 0.5 * a);
        break;
      case "floater":
      case "sinker":
        if (ready) {
          const usual = random() < 0.78 - 0.18 * a, up = this.behavior === "floater";
          this.target = usual === up ? between(0.5, up ? 0.96 : 0.88) : between(up ? 0.12 : 0.04, 0.5);
          this.retarget = between(0.9, 1.8) * pace;
        }
        break;
      case "jitter":
        this.centerTime -= STEP;
        if (this.centerTime <= 0) {
          this.center = between(0.14, 0.86);
          this.centerTime = between(1.8, 3.4) * pace;
        }
        if (ready) {
          this.target = this.center + between(-1, 1) * Math.min((0.05 + 0.05 * d) * range, this.size * (0.33 + 0.1 * a));
          this.retarget = between(0.14, 0.3);
        }
        stiff = 38 + 30 * d;
        fast = (0.45 + 0.6 * d) * (1 + 0.4 * a);
        break;
      case "darter":
        if (ready && this.dashing) {
          this.dashing = false;
          this.retarget = random() < 0.3 * d + 0.1 * a ? 0.1 : between(1, 1.9) * (1.1 - 0.1 * d) * (1 - 0.15 * a);
        } else if (ready) {
          this.dashing = true;
          const far = between(0.22, 0.26 + 0.22 * d) + 0.04 * a, up = this.at + far > 0.95 ? this.at - far < 0.05 : this.at - far < 0.05 || random() < 0.5;
          this.target = this.at + (up ? far : -far);
          this.retarget = between(0.45, 0.7);
          this.dart = 1;
        }
        stiff = this.dashing ? 30 + 30 * d : 18;
        fast = this.dashing ? (0.7 + 0.6 * d) * (1 + 0.15 * a) : 0.12 + 0.06 * a;
        break;
      default:
        if (ready) {
          wander(0.15, 0.45, 0.05);
          this.retarget = between(1, 2) * pace;
        }
    }
    if (a >= 0.4 && this.behavior !== "darter") {
      this.burstIn -= STEP;
      if (this.bursting > 0) {
        this.bursting -= STEP;
        stiff = Math.max(stiff, 34 + 20 * a);
        fast = Math.max(fast, 0.75 + 0.45 * a);
      } else if (this.burstIn <= 0) {
        this.burstIn = between(2.4, 4.2) * (1.45 - 0.6 * a);
        const far = between(0.18, 0.26) + 0.08 * a, up = this.at + far <= 0.95 && (this.at - far < 0.05 || random() < 0.5);
        this.target = this.at + (up ? far : -far);
        this.retarget = Math.max(this.retarget, between(0.5, 0.8));
        this.bursting = 0.42;
        this.dart = 1;
      }
    }
    this.target = clamp(this.target, 0.03, 0.97);
    this.speed = clamp(this.speed + ((this.target - this.at) * stiff - this.speed * 1.8 * Math.sqrt(stiff)) * STEP, -fast, fast);
    this.at += this.speed * STEP * this.slow;
    if (this.at < 0.02 || this.at > 0.98) {
      this.at = clamp(this.at, 0.02, 0.98);
      this.speed = 0;
    }
    // die Truhe treibt möglichst weit weg vom Fisch: Sie kostet Mut
    if (this.chest < 0 && this.time >= this.chestAt) this.chest = this.at > 0.5 ? between(0.08, 0.38) : between(0.62, 0.92);
  }
}

/** Ein Schritt der Zone (`own`: nur einfache Werte, rewind.js) – der Fisch ist bei `fish`, die Truhe bei `chest` (unter 0: keine). */
function reel(own, { d, size, patient, edge }, down, fish, chest) {
  if (own.result) return;
  const held = down || own.tapped > 0;
  own.tapped = Math.max(0, own.tapped - STEP);
  own.time += STEP;
  own.hold = held ? own.hold + STEP : 0;
  own.speed = clamp(own.speed + pull(held, own.hold) * STEP, -MAX, MAX);
  own.zone += own.speed * STEP;
  const top = 1 - size;
  if (own.zone < 0) {
    own.zone = 0;
    own.speed = own.speed < -0.3 ? -own.speed * 0.42 : 0;
  } else if (own.zone > top) {
    own.zone = top;
    own.speed = 0;
  }
  own.inside = fish >= own.zone - edge && fish <= own.zone + size + edge;
  // liegt die Zone ungehalten am Boden, hängt die Schnur durch – so fängt niemand, der nichts tut
  own.reeling = own.inside && (held || own.zone > 0.004 || own.speed > 0);
  if (own.reeling) own.progress += STEP / catchSeconds(d);
  else if (!own.inside && own.time > GRACE) {
    own.perfect = false;
    own.progress -= STEP / patient / loseSeconds(d);
  }
  if (chest >= 0 && !own.taken) {
    own.lifted = clamp(own.lifted + (chest >= own.zone && chest <= own.zone + size ? STEP / CHEST : -STEP / (CHEST * 3)), 0, 1);
    own.taken = own.lifted >= 1;
  }
  own.result = own.progress >= 1 ? 1 : own.progress <= 0 ? -1 : 0;
}
function kick(own) {
  if (own.result) return;
  own.speed = Math.min(MAX, (own.speed < 0 ? own.speed * (1 - CATCH) : own.speed) + KICK);
  own.tapped = TAP;
}

export class Fight {
  constructor(kind, bonus = 0, chest = false, random = Math.random, { pace, patient, edge } = manners()) {
    const size = zoneSize(kind.difficulty, bonus);
    Object.assign(this, { pace, rules: { d: kind.difficulty, size, patient, edge }, swimmer: new Fish(kind, size, chest, random), path: [], rest: 0 });
    this.own = { zone: 0, speed: 0, progress: START, perfect: true, inside: true, reeling: false, time: 0, result: 0, hold: 0, tapped: 0, lifted: 0, taken: false };
    this.track = rewind((own, tick, held, kicks) => {
      for (let i = 0; i < kicks; i++) kick(own);
      for (const spot of this.path[tick % PAST]) reel(own, this.rules, held, spot.at, spot.chest);
    });
    this.ticks = 0;
  }
  /** Ein Tick (`input`, `shift`: siehe rewind.js). Der Fisch schwimmt weiter, die Zone rechnet, wenn nötig, ein Stück noch einmal. */
  tick(input, shift = 0) {
    const steps = [];
    for (this.rest += STEPS * this.pace; this.rest >= 1; this.rest--) {
      this.swimmer.step();
      steps.push({ at: this.swimmer.at, chest: this.swimmer.chest });
    }
    this.path[this.ticks++ % PAST] = steps;
    this.track(this.own, input, shift);
  }
  /** Wie es weiterginge, wenn er in den nächsten `ticks` nichts änderte. */
  *ahead(held, ...ticks) {
    const own = { ...this.own }, swimmer = Object.assign(Object.create(Fish.prototype), this.swimmer, { random: () => 0.5, between: (a, b) => (a + b) / 2 });
    for (const many of ticks) {
      for (let i = 0; i < many * STEPS * this.pace && !own.result; i++) {
        swimmer.step();
        reel(own, this.rules, held, swimmer.at, swimmer.chest);
      }
      yield { fish: swimmer.at, zone: own.zone, progress: own.progress };
    }
  }
  get size() { return this.rules.size; }
  get fish() { return this.swimmer.at; }
  get fishSpeed() { return this.swimmer.speed; }
  get chest() { return this.swimmer.chest; }
}
/** So viele Ticks des Fischs merkt er sich (mehr, als rewind.js je zurückgeht). */
const PAST = 32;
// (Proben lesen und stellen den Stand, als stünde er am Drill selbst)
for (const name of ["zone", "speed", "progress", "perfect", "inside", "reeling", "result", "time"]) {
  Object.defineProperty(Fight.prototype, name, { get() { return this.own[name]; }, set(value) { this.own[name] = value; } });
}

/** So hoch (Bildpunkte) ist die Säule, in der er schwimmt, und die Leiste daneben; so weit (Ticks) gleitet das Gerät voraus. */
const HIGH = 144, METER = 150, AHEAD = 7;
/** So lange (Ticks) steht erst nur „Biss!“ da; danach verblasst es in drei Stufen. */
const BITE = 11, FADES = [15, 19, 22];
/** So schnell zieht das Wasser durch die Säule (Bildpunkte je Sekunde): Wasser und Glut steigen, Sternenstaub sinkt. */
const DRIFT = { W: 14, L: 22, V: -5 };
/** Schießt der Fisch los, spritzt es, und die Säule zittert. */
const DARTS = { W: ["random.swim", 0.9, 0.8], L: ["liquid.lavapop", 0.8, 0.9], V: ["chime.amethyst_block", 0.7, 0.8] };
/** Der Drill als Minispiel (craft/play.js). Ergebnis: { success, perfect, chest, marks: das letzte Bild }. `name`: Text, `known`: Kennt das Buch die Art schon? `medium`: W, L oder V, `manner`: siehe
 *  `manners`, `grips`: Ist das eine Angel, deren Taste man halten kann? */
export function drill(fish, { bonus = 0, chest = false, name, scene, known = false, medium = "W", manner = manners(), grips } = {}) {
  const fight = new Fight(fish, bonus, chest, Math.random, manner), own = fish.item.startsWith("kingdomsatwar:");
  // seine Gestalt: ein Platz auf den Blättern; die vier Fische von Minecraft stehen am Ende der Liste
  const place = own ? ITEMS.indexOf(fish.item) : ITEMS.indexOf(fish.item) - ITEMS.findIndex(id => !id.startsWith("kingdomsatwar:"));
  /** … und wie er liegt: Schwimmt er hinauf oder hinunter, neigt er sich (die geneigten stehen auf den Blättern in den Reihen darunter). */
  const shape = (speed = 0) => (own ? `y${Math.floor(place / 16)}_Y${place % 16 + (speed > 0.14 ? 16 : speed < -0.14 ? 32 : 0)}_` : sheet(place, true));
  const news = { stirred: true, last: -9 };
  let late = 0, held = false, marks = "", darted = 0, was = true, lifted = false, clicks = 0;
  const slides = { fish: glide(), zone: glide(), progress: glide() };
  /** Von hier nach dort, als Marken: `first` und `then` sind die beiden Buchstaben. */
  const slide = (me, what, first, then, from, to, long = HIGH) => {
    const [a, b] = slides[what](me, clamp(to, 0, 1) * long, clamp(from, 0, 1) * long);
    return digits(first, a) + digits(then, b);
  };
  return {
    // wen das Buch noch nicht kennt, von dem sieht man nur einen Schatten und keinen Namen
    name: known ? ["A", "§l", name] : undefined, icon: FISH[fish.rarity], title: name, how: [], now: true, fight, scene, grips, quiet: true,
    state: () => ({ fish: fight.fish, drift: fight.fishSpeed, zone: fight.zone, size: fight.size, speed: fight.speed }),
    step(input, me) {
      if (me.t <= BITE) return undefined;                              // „Biss!“ – noch liegt alles still
      if (input.presses.length || input.changes.length) news.stirred = true;
      if (input.presses.length) me.sound("random.click", 1.5 + Math.random() * 0.2, 0.18);
      held = input.held;
      if (!fight.result) fight.tick(input, input.shift);
      const { reeling, inside, taken, progress, time } = fight.own;
      if (reeling) {
        // die Rolle klickt, höher, je voller die Leiste
        if (++clicks % 2 === 0) me.sound("random.wood_click", 0.9 + progress * 0.9, 0.22);
      } else if (was && time > 0.4 && !inside) me.sound("note.bass", 0.6, 0.35);
      was = inside;
      if (fight.swimmer.dart > darted + 0.5) {
        const [id, low, loud] = DARTS[medium];
        me.sound(id, low + Math.random() * 0.4, loud);
        news.stirred = true;
      }
      darted = fight.swimmer.dart;
      if (taken && !lifted) {
        lifted = true;
        me.say(t("kaw.fish.chest"), "§6");
        me.sound("random.chestopen", 1.3, 0.5);
        me.sound("random.orb", 0.8, 0.4);
      }
      // (wer weit weg spielt, dessen letzter Druck kann noch unterwegs sein: So lange steht das Ende noch nicht fest)
      if (fight.result && ++late > input.shift || me.t >= TIMEOUT) return { success: fight.result === 1, perfect: fight.perfect, chest: fight.own.taken, marks: this.picture(me, true) };
      if (!fight.result) late = 0;
      return undefined;
    },
    picture(me, end = false) {
      const head = `A${tag("l", fish.rarity)}${tag("s", clamp(1 + Math.floor(fish.difficulty * 4.6), 1, 5))}${tag("u", known ? 1 : 0)}${tag("o", "WLV".indexOf(medium))}${me.keys ?? ""}${tag("w", clamp(Math.round(fight.size * HIGH / 2), 12, 41), 2)}`;
      if (me.t <= BITE) {
        // Karte und Säule gleiten herein, darüber springt „Biss!“ auf (nur einmal schicken: Die Bewegung macht das Gerät)
        const still = (letter, place, long = HIGH) => digits(letter, place * long);
        return `${head}${shape()}${tag("T", 0)}${still("a", fight.fish)}${still("b", fight.fish)}${still("c", 1 - fight.size)}${still("d", 1 - fight.size)}${tag("g", 0)}${still("e", START, METER)}${still("f", START, METER)}${digits("m", 8)}${digits("n", 8 + DRIFT[medium] * 0.35)}${tag("x", 0)}`;
      }
      if (end || due(news, me)) {
        // so geht es gleich weiter, wenn er nichts ändert: Dorthin gleitet das Bild
        const [at, to] = fight.ahead(held, end ? 0 : me.early, end ? 0 : AHEAD), top = f => 1 - f.zone - fight.size, { taken, lifted: raised, perfect, reeling, result, progress, time } = fight.own;
        // das Wasser zieht in Bögen zu 64 Bildpunkten (seine zweite Lage halb so schnell, darum erst nach 128 von vorn); der Schleier ist dafür lang genug
        const speed = DRIFT[medium], drawn = ((Math.round(me.t / 20 * speed) % 128) + 128) % 128 + 8, fading = FADES.findIndex(until => me.t < until);
        marks = `${head}${shape(end ? 0 : fight.fishSpeed)}${slide(me, "fish", "a", "b", at.fish, to.fish)}${slide(me, "zone", "c", "d", top(at), top(to))}${tag("g", reeling && !result ? 1 : 0)}`
          + `${slide(me, "progress", "e", "f", at.progress, to.progress, METER)}${tag("r", result || progress >= 0.16 ? 0 : me.t & 4 ? 2 : 1)}`
          + `${fight.chest >= 0 && !taken ? digits("h", fight.chest * HIGH + Math.sin(me.t * 0.15) * 1.2) + tag("i", raised * 7) : ""}${tag("j", taken ? 1 : 0)}${digits("m", drawn)}${digits("n", drawn + speed * AHEAD / 20)}`
          + `${fading >= 0 && !end ? tag("T", fading + 1) : ""}${fight.swimmer.dart > 0.5 && !end ? tag("q", fight.fishSpeed > 0 ? 1 : 2) : ""}${tag("x", perfect && time > 0.5 ? 1 : 0)}`;
      }
      return marks;
    },
    draw(me) {
      const { zone, size, progress, inside } = fight, box = fight.chest >= 0 && !fight.own.taken ? Math.floor(fight.chest * WIDTH) : -1;
      let line = bar(place => (place >= zone && place <= zone + size ? (inside ? "good" : "fair") : "empty"), fight.fish);
      if (box >= 0 && Math.floor(fight.fish * WIDTH) !== box) line = line.slice(0, box) + (fight.own.lifted > 0 ? G.chest_open : G.chest) + line.slice(box + 1);
      return [
        [FISH[fish.rarity], " ", ...(me.said ? [me.said.color, me.said.text] : ["§f", name]), "§r  ", gauge(progress, 12, progress > 0.8 ? "best" : progress < 0.15 ? "bad" : "fill"), fight.perfect ? ` ${G.star}` : ""],
        line,
        ...(me.t < 60 ? [[G.jump, " §7", t("kaw.fish.how")]] : []),
      ];
    },
  };
}
