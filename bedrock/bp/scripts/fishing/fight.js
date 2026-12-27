// Der Drill: Halten (Sprungtaste) zieht die Fangzone nach rechts, Loslassen lässt sie zurückgleiten – bleibt der Fisch darin, kommt er näher.
// Gerechnet wie in der Java-Mod (fishing/FishFight), 120 Schritte in der Sekunde, aber gutmütiger (seit 1.0.12, gemeldet am 27.12.2026: „ein Klick ist viel zu stark, man kann die guten
// Fische nicht halten“). Dort sitzt der Spieler neben der Rechnung und tippt auf die Millisekunde; hier kommt jeder Druck in ganzen Ticks an, und ein Mausklick galt sieben Ticks lang als
// gehalten – einer allein warf die Zone durch die ganze Säule. Nachgespielt mit tausenden Fängen: Epische Fische gelangen einem von hundert, legendäre keinem. Darum zieht das Halten sanft
// an (`SOFT`), losgelassen hängt die Zone einen Augenblick, ehe sie fällt (`HANG`), ein Klick ist nur ein Schubs (`kick`), seltene Fische sind etwas langsamer und die Zone für sie breiter.
// Wer weit weg vom Server spielt, bekommt einen noch etwas langsameren Fisch und eine etwas breitere Zone (`manners`) – wie lange ein Fang dauert, bleibt gleich.
import { FISH, G } from "../data/craft_glyphs.js";
import { t } from "../core/text.js";
import { clamp } from "../core/vec.js";
import { bar, gauge, WIDTH } from "../craft/bar.js";
import { due } from "../craft/games.js";
import { digits, glide, sheet, tag } from "../craft/play.js";
import { ITEMS } from "./species.js";

/** `SOFT`: So viel vom Zug gilt sofort, der Rest kommt in `RAMP` Sekunden dazu; ebenso fällt die Zone erst mit `HANG`, nach vier Zehntelsekunden mit `GRAVITY`. `KICK`: ein Druck; folgen
 *  mehrere dicht aufeinander, wird jeder um `MORE` kräftiger */
const SOFT = 0.35, RAMP = 0.3, HANG = 1.1, FALLS = 0.4, MORE = 0.08;
/** Was die Zone in diesem Augenblick beschleunigt: seit so vielen Sekunden gehalten (`hold`) oder losgelassen (`free`) */
export const pull = (held, hold, free) => (held ? LIFT * (SOFT + (1 - SOFT) * Math.min(1, hold / RAMP)) : -(HANG + (GRAVITY - HANG) * Math.min(1, free / FALLS)));
const STEP = 1 / 120, START = 0.3, LIFT = 2.5, GRAVITY = 2, MAX = 1.5, KICK = 0.3, GRACE = 0.6, EDGE = 0.012, CHEST = 1.7, TIMEOUT = 20 * 150;
/**
 * So schnell läuft die Zeit im Wasser (`pace`), so viel breiter ist die Zone (`soft`), so viel langsamer reißt sich der Fisch los (`patient`); in Java alles 1.
 * Als Bild gilt dasselbe – das Gerät zeigt, was gerade ist –, nur gehorcht die Zone dem, der weit weg spielt (`lag`: Ticks, core/lag.js), um so viel später; dafür
 * schwimmt sein Fisch langsamer, und die Zone ist breiter. Durchgespielt (tests/verzug.js): So gelingen einem, der seine eigenen Tasten mitrechnet, bei sechs Ticks Weg
 * dieselben Fänge wie im eigenen Spiel; vorher war es bei den seltenen weniger als die Hälfte. Die Textzeile hinkt nach und springt; dort schwimmt er in Zeitlupe.
 */
export function manners(shown = "picture", lag = 1) {
  if (shown === "line") return { pace: 0.6, soft: 1.16, patient: 1.15 };
  const far = clamp(lag - 1.5, 0, 8.5);
  return { pace: 1 - 0.05 * far, soft: 1 + 0.025 * far, patient: 1 + 0.025 * far };
}
const AGILITY = [0, 0.3, 0.55, 0.8, 1];
export const catchSeconds = d => 3.4 + 3.2 * d;
export const loseSeconds = d => 7.8 - 2.5 * d;
export const zoneSize = (d, bonus, soft = 1) => clamp((0.38 - 0.11 * d) * (1 + bonus) * soft, 0.21, 0.56);
/** Schwierige Fische schwimmen hier langsamer als in Java (dort 1): beim schwersten zwei Fünftel */
const leisure = d => 1 - 0.8 * Math.max(0, d - 0.45);

export class Fight {
  constructor({ behavior, difficulty, rarity = 0 }, bonus = 0, chest = false, random = Math.random, { pace, soft, patient } = manners()) {
    Object.assign(this, { pace, patient });
    this.random = random;
    this.between = (a, b) => a + random() * (b - a);
    Object.assign(this, { base: behavior, behavior: behavior === "mixed" ? "steady" : behavior, d: difficulty, agile: AGILITY[rarity], size: zoneSize(difficulty, bonus, soft), hasChest: chest });
    Object.assign(this, { zone: 0, speed: 0, fishSpeed: 0, progress: START, perfect: true, inside: true, reeling: false, time: 0, result: 0, dashing: false, centerTime: 0, bursting: 0, hold: 0, free: FALLS, slow: leisure(difficulty) });
    this.fish = this.target = this.size / 2;                          // er beginnt in der Zone: Wer gleich mithält, kann perfekt fangen
    this.center = this.between(0.3, 0.7);
    this.retarget = 0.45;
    this.moodTime = this.between(2.5, 4.5);
    this.burstIn = this.between(1.6, 3);
    this.chestAt = this.between(1.6, 4.2);
    Object.assign(this, { chest: -1, chestProgress: 0, chestTaken: false });
  }

  /** Ein Druck. `run`: der wievielte dicht nacheinander (0: ein einzelner) */
  kick(run = 0) {
    this.speed = Math.min(MAX, Math.max(this.speed, 0) + KICK + MORE * Math.min(3, run));
    this.free = 0;
  }

  step(held) {
    if (this.result) return;
    this.time += STEP;
    this.hold = held ? this.hold + STEP : 0;
    this.free = held ? 0 : this.free + STEP;
    this.speed = clamp(this.speed + pull(held, this.hold, this.free) * STEP, -MAX, MAX);
    this.zone += this.speed * STEP;
    const top = 1 - this.size;
    if (this.zone < 0) {
      this.zone = 0;
      this.speed = this.speed < -0.3 ? -this.speed * 0.42 : 0;
    } else if (this.zone > top) {
      this.zone = top;
      this.speed = 0;
    }
    this.swim();
    this.inside = this.fish >= this.zone - EDGE && this.fish <= this.zone + this.size + EDGE;
    // liegt die Zone ungehalten am Anfang, hängt die Schnur durch – so fängt niemand, der nichts tut
    this.reeling = this.inside && (held || this.zone > 0.004 || this.speed > 0);
    if (this.inside) {
      if (this.reeling) this.progress += STEP / this.pace / catchSeconds(this.d);
    } else {
      if (this.time > 0.6) this.perfect = false;
      if (this.time > GRACE) this.progress -= STEP / this.pace / this.patient / loseSeconds(this.d);
    }
    if (this.hasChest && !this.chestTaken) {
      if (this.chest < 0 && this.time >= this.chestAt) this.chest = this.fish > 0.5 ? this.between(0.08, 0.38) : this.between(0.62, 0.92);
      if (this.chest >= 0) {
        const covered = this.chest >= this.zone && this.chest <= this.zone + this.size;
        this.chestProgress = clamp(this.chestProgress + ((covered ? STEP / CHEST : -STEP / (CHEST * 3)) / this.pace), 0, 1);
        if (this.chestProgress >= 1) this.chestTaken = true;
      }
    }
    if (this.progress >= 1) this.result = 1;
    else if (this.progress <= 0) this.result = -1;
  }

  /** Wie der Fisch schwimmt: ruhig, stetig, oben, unten, zappelnd, in Schüssen oder launisch – seltene lebhafter, mit Ausbrüchen. */
  swim() {
    const { d, between, random } = this, a = this.agile * (1 - 0.5 * d) * (this.base === "mixed" ? 0.6 : 1), pace = (1.25 - 0.6 * d) * (1 - 0.3 * a), range = 1 + 0.55 * a;
    this.retarget -= STEP * this.slow;
    this.moodTime -= STEP;
    if (this.base === "mixed" && this.moodTime <= 0) {
      this.behavior = ["steady", "floater", "sinker", "jitter", "darter"][Math.floor(random() * 5)];
      this.moodTime = between(3, 5);
      this.retarget = 0;
      this.dashing = false;
      this.center = this.fish;
    }
    const wander = (low, high, edge) => {
      const step = between(low, high) * range * (random() < 0.5 ? 1 : -1), next = this.fish + step;
      this.target = next < edge || next > 1 - edge ? this.fish - step : next;
    };
    let stiff = (9 + 9 * d) * (1 + 0.4 * a), fast = (0.35 + 0.55 * d) * (1 + 0.4 * a);
    const due = this.retarget <= 0;
    switch (this.behavior) {
      case "calm":
        if (due) {
          wander(0.1, 0.3, 0.04);
          this.retarget = between(1.4, 2.8) * pace;
        }
        stiff = (6 + 6 * d) * (1 + 0.5 * a);
        fast = (0.22 + 0.35 * d) * (1 + 0.5 * a);
        break;
      case "floater":
      case "sinker":
        if (due) {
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
        if (due) {
          this.target = this.center + between(-1, 1) * Math.min((0.05 + 0.05 * d) * range, this.size * (0.33 + 0.1 * a));
          this.retarget = between(0.14, 0.3);
        }
        stiff = 38 + 30 * d;
        fast = (0.45 + 0.6 * d) * (1 + 0.4 * a);
        break;
      case "darter":
        if (due && this.dashing) {
          this.dashing = false;
          this.retarget = random() < 0.3 * d + 0.1 * a ? 0.1 : between(1, 1.9) * (1.1 - 0.1 * d) * (1 - 0.15 * a);
        } else if (due) {
          this.dashing = true;
          const far = between(0.22, 0.26 + 0.22 * d) + 0.04 * a, up = this.fish + far > 0.95 ? false : this.fish - far < 0.05 ? true : random() < 0.5;
          this.target = this.fish + (up ? far : -far);
          this.retarget = between(0.45, 0.7);
        }
        stiff = this.dashing ? 30 + 30 * d : 18;
        fast = this.dashing ? (0.7 + 0.6 * d) * (1 + 0.15 * a) : 0.12 + 0.06 * a;
        break;
      default:
        if (due) {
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
        const far = between(0.18, 0.26) + 0.08 * a, up = this.fish + far <= 0.95 && (this.fish - far < 0.05 || random() < 0.5);
        this.target = this.fish + (up ? far : -far);
        this.retarget = Math.max(this.retarget, between(0.5, 0.8));
        this.bursting = 0.42;
      }
    }
    this.target = clamp(this.target, 0.03, 0.97);
    this.fishSpeed = clamp(this.fishSpeed + ((this.target - this.fish) * stiff - this.fishSpeed * 1.8 * Math.sqrt(stiff)) * STEP, -fast, fast);
    this.fish += this.fishSpeed * STEP * this.slow;
    if (this.fish < 0.02 || this.fish > 0.98) {
      this.fish = clamp(this.fish, 0.02, 0.98);
      this.fishSpeed = 0;
    }
  }
}

/** So hoch (Bildpunkte) ist die Säule, in der er schwimmt, und die Leiste daneben; so weit (Ticks) gleitet das Gerät voraus. */
const HIGH = 144, METER = 150, AHEAD = 7;
/** So lange (Sekunden) steht auf der Karte, wie es geht; danach, ob der Fang noch makellos ist (in Java nur einen Augenblick: Das las niemand). */
const ADVICE = 3.5;
/** So schnell zieht das Wasser durch die Säule (Bildpunkte je Sekunde): Wasser und Glut steigen, Sternenstaub sinkt. */
const DRIFT = { W: 14, L: 22, V: -5 };
/** Der Drill als Minispiel (craft/play.js). Ergebnis: { success, perfect, chest }. `name`: Text, `known`: Kennt das Buch die Art schon? `medium`: W, L oder V, `manner`: siehe `manners` */
export function drill(fish, { bonus = 0, chest = false, name, scene, known = false, medium = "W", manner = manners() } = {}) {
  const fight = new Fight(fish, bonus, chest, Math.random, manner), HOLD_ON = 10, own = fish.item.startsWith("kingdomsatwar:");
  // seine Gestalt: ein Platz auf den Blättern; die vier Fische von Minecraft stehen am Ende der Liste
  const shape = sheet(own ? ITEMS.indexOf(fish.item) : ITEMS.indexOf(fish.item) - ITEMS.findIndex(id => !id.startsWith("kingdomsatwar:")), !own);
  const news = { stirred: true, last: -9 };
  let late = 0, rest = 0, held = false, marks = "";
  const slides = { fish: glide(), zone: glide(), progress: glide() };
  /** Von hier nach dort, als Marken: `first` und `then` sind die beiden Buchstaben. */
  const slide = (me, what, first, then, from, to, long = HIGH) => {
    const [a, b] = slides[what](me, clamp(to, 0, 1) * long, clamp(from, 0, 1) * long);
    return digits(first, a) + digits(then, b);
  };
  return {
    // wen das Buch noch nicht kennt, von dem sieht man nur einen Schatten und keinen Namen
    name: known ? ["A", name] : undefined, icon: FISH[fish.rarity], title: name, how: [], now: true, fight, scene,
    state: () => ({ fish: fight.fish, drift: fight.fishSpeed, zone: fight.zone, size: fight.size, speed: fight.speed }),
    step(input, me) {
      // (die Maus sagt nur, dass sie drückt, nie, wann sie loslässt: Jeder Klick ist ein Schubs, erst eine ganze Reihe davon gilt als gehalten – craft/play.js: `sure`)
      for (const run of input.presses) fight.kick(run);
      if (input.presses.length || input.sure !== held) news.stirred = true;
      held = input.sure;
      const before = fight.chestTaken;
      for (rest += 6 * fight.pace; rest >= 1 && !fight.result; rest--) fight.step(held);
      if (!before && fight.chestTaken) {
        me.say(t("kaw.fish.chest"), "§6");
        me.sound("random.chestopen", 1.2, 0.8);
      }
      if (fight.reeling && me.t % 6 === 0) me.sound("random.click", 1.5 + fight.progress * 0.5, 0.12);
      if (fight.result && !late) late = me.t;
      if (!fight.result && me.t < TIMEOUT) return undefined;
      return me.t - late >= HOLD_ON || me.t >= TIMEOUT ? { success: fight.result === 1, perfect: fight.perfect, chest: fight.chestTaken } : undefined;
    },
    picture(me) {
      if (me.t === late) news.stirred = true;
      if (due(news, me)) {
        // so geht es gleich weiter, wenn er nichts ändert: Dorthin gleitet das Bild
        const next = Object.assign(Object.create(Fight.prototype), fight, { random: () => 0.5, between: (a, b) => (a + b) / 2 });
        const ahead = ticks => {
          for (let i = 0; i < ticks * 6 * fight.pace && !next.result; i++) next.step(held);
          return { fish: next.fish, zone: next.zone, size: next.size, progress: next.progress };
        };
        const at = ahead(me.early), to = ahead(AHEAD);
        const top = f => 1 - f.zone - f.size, chestHere = fight.chest >= 0 && !fight.chestTaken;
        // das Wasser zieht in Bögen zu 64 Bildpunkten; der Schleier ist dafür lang genug
        const speed = DRIFT[medium], drawn = ((Math.round(me.t / 20 * speed) % 64) + 64) % 64 + 8;
        marks = `A${shape}${tag("l", fish.rarity)}${tag("s", clamp(1 + Math.floor(fish.difficulty * 4.6), 1, 5))}${tag("u", known ? 1 : 0)}${tag("o", "WLV".indexOf(medium))}`
          + `${slide(me, "fish", "a", "b", at.fish, to.fish)}${slide(me, "zone", "c", "d", top(at), top(to))}${tag("w", clamp(Math.round(fight.size * HIGH / 2), 12, 41), 2)}${tag("g", fight.reeling ? 1 : 0)}`
          + `${slide(me, "progress", "e", "f", at.progress, to.progress, METER)}${tag("r", !fight.result && fight.progress < 0.16 ? 1 : 0)}`
          + `${chestHere ? digits("h", fight.chest * HIGH) + tag("i", fight.chestProgress * 7) : ""}${tag("j", fight.chestTaken ? 1 : 0)}${digits("m", drawn)}${digits("n", drawn + speed * AHEAD / 20)}`
          + `${fight.result ? tag("z", fight.result < 0 ? 3 : fight.perfect ? 2 : 1) : tag("x", fight.perfect && fight.time > ADVICE ? 1 : 0)}${me.keys ?? ""}`;
      }
      return marks;
    },
    draw(me) {
      const { zone, size, progress, inside } = fight, box = fight.chest >= 0 && !fight.chestTaken ? Math.floor(fight.chest * WIDTH) : -1;
      let line = bar(place => (place >= zone && place <= zone + size ? (inside ? "good" : "fair") : "empty"), fight.fish);
      if (box >= 0 && Math.floor(fight.fish * WIDTH) !== box) line = line.slice(0, box) + (fight.chestProgress > 0 ? G.chest_open : G.chest) + line.slice(box + 1);
      return [
        [FISH[fish.rarity], " ", ...(me.said ? [me.said.color, me.said.text] : ["§f", name]), "§r  ", gauge(progress, 12, progress > 0.8 ? "best" : progress < 0.15 ? "bad" : "fill"), fight.perfect ? ` ${G.star}` : ""],
        line,
        ...(me.t < 60 ? [[G.jump, " §7", t("kaw.fish.how")]] : []),
      ];
    },
  };
}
