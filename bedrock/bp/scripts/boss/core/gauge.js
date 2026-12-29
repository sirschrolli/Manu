// Die Leisten oben am Bildschirm: Wer einem Boss nah genug ist, sieht seine. Gemalt werden sie in rp/ui/kaw_bosse.json (tools/kaw/bossbars.py; dort steht auch,
// was das Gerät aus welcher Stelle macht). Der Zustand aller Leisten eines Spielers – bis zu drei – ist ein einziger Text aus festen Stellen (FIELDS). Er reist
// als Untertitel mit jeder Nachricht von core/screen.js mit und wird dafür jedes Mal frisch erfragt (`carry`): Geht eine verloren, bringt die nächste alles.
//
//   const gauge = openGauge({ bar: "fire", range: 96, life: () => 0.4, at: () => ({ where: dimension, spot: location }), state: () => ({ shield, rage, last, calm }) })
//   state: () => ({ poise: 0.7, reels: false, crown: "c" })         ein Herrscher: seine Standfestigkeit, ob er taumelt, seine Krone
//   gauge.bar = "schrolli_true"            mitten im Kampf eine andere Leiste
//   openGauge({ …, title: german => "Graf Otto der Kühne" })       der Name, wo auf dem Bogen keiner gemalt ist (`free`: die Herrscher der kleineren Reiche)
//   gauge.close({ fallen: true })          besiegt: Sie läuft leer, leuchtet auf und vergeht
//
// Hier wird nur gerechnet: Aus dem Leben folgt alles andere – die Füllung zieht weich nach, die helle Spur bleibt nach einem Treffer kurz stehen und schließt dann
// auf, Treffer und Heilung blitzen, an einer Phase zerspringt ihr Edelstein. Jede Nachricht sagt, wo etwas jetzt steht und wo in einer Viertelsekunde; dazwischen
// bewegt es das Gerät. Eigens geschickt wird nur, solange sich etwas bewegt (`nudge`, höchstens fünfmal je Sekunde), dazu einmal eine Sekunde danach zur Sicherheit.
import { world } from "@minecraft/server";
import { answer, ask } from "../../core/bus.js";
import { everyone } from "../../core/everyone.js";
import { carry, nudge } from "../../core/screen.js";
import { actionbar, german } from "../../core/text.js";
import { every, now, report } from "../../core/time.js";
import { BARS, FIELDS, HEAD, LETTERS, MARKS, NO_CARD, NO_SIGHT, PLACES } from "../../data/bars.js";
import { fog } from "../../events/veil.js";
import { cardOf } from "./card.js";
import { sight } from "./sight.js";

/** So weit voraus sagt eine Nachricht, wohin etwas gleitet (Ticks; so lange gleitet es am Gerät, GLIDE in bossbars.py). */
const AHEAD = 5;
/** Wie lange die Spur eines Treffers stehen bleibt; so lange lädt sich eine neue Leiste auf (Ticks). */
const HOLD = 11, CHARGE = 24;
/** Vorab lädt das Gerät den Bogen (LOAD), dann Auftritt und Abgang, wie die Bewegungen in bossbars.py; so lange läuft die Leiste eines Besiegten vorher leer (Ticks). */
const LOAD = 10, ENTER = 10, LEAVE = 24, DRAIN = 9;
/** Wer sich so weit über die Reichweite hinaus entfernt, sieht die Leiste nicht mehr. */
const SLACK = 10;
/** Ohne Boss: leere Plätze. So oft wird das noch ausdrücklich geschickt, denn ein Untertitel ohne Kennzeichen ließe alles stehen. */
const NONE = FIELDS.map(([, , none]) => none).join(""), FAREWELL = 3;

const four = (letter, share) => letter + String(Math.round(Math.min(1, Math.max(0, share)) * 1000)).padStart(4, "0");
const ease = k => k * k * (3 - 2 * k);

const gauges = new Set();
let count = 0;

class Gauge {
  constructor({ bar, range = 64, dark = false, life, at, state = () => ({}), title }) {
    Object.assign(this, { name: bar, range, dark, read: life, at, state, title, id: ++count, born: now() + LOAD, changed: now() });
    this.life = this.goal = 0;
    /** Füllung: läuft von `from` (seit `since`) auf `life` zu; Spur: steht bis `begin` auf `trail`, dann folgt sie. */
    this.from = this.trail = 0;
    this.since = this.begin = this.born;
    this.signs = { hit: "o", heal: "o", phase: "o", crack: "o", reel: "o" };
    this.ends = {};
    this.turns = { hit: 0, heal: 0, phase: 0, reel: 0 };
    this.passed = -1;
    this.flags = {};
    this.poise = 99;
    this.crown = "o";
  }
  get entry() {
    return BARS[this.name];
  }
  get bar() {
    return this.name;
  }
  set bar(name) {
    if (name === this.name || !BARS[name]) return;
    this.name = name;
    this.passed = -1;
    this.changed = now();
  }
  /** So heißt, wem sie gehört. */
  called(german) {
    return this.title?.(german) ?? this.entry.names?.[german ? 0 : 1] ?? "";
  }
  /** Beendet: Wer sie sieht, sieht sie noch vergehen. */
  close({ fallen = false } = {}) {
    if (this.closed) return;
    if (fallen) this.follow(0, now());
    this.closed = this.changed = now();
    this.drain = fallen ? DRAIN : 0;
  }

  // ---------------------------------------------------------------------------------------------------------- Rechnen
  /** Die Füllung zu diesem Tick. */
  shown(t) {
    if (t < this.born + CHARGE) return this.life * ease(Math.max(0, t - this.born - 4) / (CHARGE - 4));
    const rest = (this.from - this.life) * 0.74 ** Math.max(0, t - this.since);
    return Math.abs(rest) < 0.0006 ? this.life : this.life + rest;
  }
  /** Die helle Spur: erst steht sie, dann schließt sie auf – je weiter zurück, desto schneller. */
  traced(t) {
    const shown = this.shown(t), dt = Math.max(0, t - this.begin) / 20;
    if (this.trail <= this.life) return shown;
    return Math.max(shown, this.life + (this.trail - this.life + 0.12) * Math.exp(-3 * dt) - 0.12);
  }
  follow(life, t) {
    if (life === this.life) return;
    const lost = life < this.life, trail = this.traced(t);
    this.from = this.shown(t);
    this.since = t;
    this.trail = trail;
    if (lost && t > this.begin + 6) this.begin = t + HOLD;
    else if (this.begin < t) this.begin = t;
    this.life = life;
    this.changed = t;
  }
  /** Ein kurzes Zeichen. Es wechselt zwischen zweien, damit das Gerät auch das zweite Mal hintereinander als neu erkennt. */
  spark(kind, ticks, t, sign) {
    this.signs[kind] = sign ?? "ab"[(this.turns[kind] ^= 1)];
    this.ends[kind] = t + ticks;
    this.changed = t;
  }
  /** Fragt nach dem Leben und merkt, was geschehen ist. */
  look(t) {
    for (const kind in this.ends) {
      if (t < this.ends[kind]) continue;
      this.signs[kind] = "o";
      delete this.ends[kind];
    }
    if (this.closed) return;
    if (!this.at()) return this.close({ fallen: this.life < 0.2 });     // fort: gefallen oder mit seiner Gegend entladen
    const { shield = false, rage = false, last = false, calm = false, poise = 1, reels = false, crown = "o" } = this.state(), life = Math.min(1, Math.max(0, this.read())), was = this.life, { phases } = this.entry;
    if (shield !== this.flags.shield || rage !== this.flags.rage || last !== this.flags.last) {
      this.flags = { shield, rage, last };
      this.changed = t;
    }
    const firm = Math.round(99 * Math.min(1, Math.max(0, poise)));
    if (firm !== this.poise || crown !== this.crown) {
      Object.assign(this, { poise: firm, crown });
      this.changed = t;
    }
    if (reels && !this.reels) this.spark("reel", 20, t);
    this.reels = reels;
    const passed = phases.filter(f => life <= f).length, ready = !calm && t >= this.born + CHARGE;
    if (Math.abs(life - was) > 0.0004 || (life !== was && (life === 0 || life === 1))) this.follow(life, t);
    if (ready && was - life > 0.0008 && !(this.ends.hit > t + 4)) this.spark("hit", 10, t);
    if (ready && life - was > 0.002 && !(this.ends.heal > t + 6)) this.spark("heal", 16, t);
    if (ready && this.passed >= 0 && passed > this.passed) {
      this.spark("phase", 30, t);
      this.spark("crack", 18, t, LETTERS[MARKS.indexOf(phases[passed - 1]) + this.turns.phase * MARKS.length]);
    }
    this.passed = passed;
  }
  /** Bewegt sich gerade etwas, das schon wieder eine Nachricht braucht? */
  gliding(t) {
    return this.shown(t) !== this.shown(t + AHEAD) || this.traced(t) !== this.traced(t + AHEAD);
  }
  /** Seine Stellen der Nachricht (bis auf die letzte, die ist für jeden Spieler anders). Für alle Spieler dieselben, darum nur einmal je Tick gerechnet. */
  record(t) {
    if (this.madeAt === t) return this.made;
    this.madeAt = t;
    const { id, phases } = this.entry, number = String(id).padStart(3, "0"), charging = t < this.born + CHARGE, { signs, flags } = this;
    const life = this.shown(t), soon = this.shown(t + AHEAD), trail = this.traced(t), later = this.traced(t + AHEAD), level = charging ? life : this.life;
    const last = flags.last || (this.passed > 0 && this.passed === phases.length), near = charging ? -1 : phases.findIndex(f => this.life > f && this.life - f < 0.08);
    const gems = [0, 1, 2].map(i => (level > (phases[i] ?? 1) ? "x" : "o")).join("");
    return (this.made = `b${number}c${this.passed > 0 ? number : "000"}d${last ? number : "000"}${four("l", Math.max(life, soon))}${four("n", life)}${four("s", soon)}${four("q", Math.max(trail, later))}${four("t", trail)}${four("u", later)}`
      + `${gems}${near < 0 ? "o" : "abc"[near]}${flags.shield ? "x" : "o"}${flags.rage ? "x" : "o"}${signs.hit}${signs.heal}${signs.phase}${signs.crack}p${String(this.poise).padStart(2, "0")}${this.crown}${signs.reel}`);
  }
}

export function openGauge(options) {
  const gauge = new Gauge(options);
  gauges.add(gauge);
  return gauge;
}

// ------------------------------------------------------------------------------------------------------------ Wer was sieht
/** Spieler -> { list: [{ gauge, since, gone: seit wann sie vergeht }], fresh: hat sich die Liste geändert?, asked: letzte Nachricht, blank: so oft noch „leer“ sagen, german } */
const views = new Map();

function join(player, gauge, t) {
  let own = views.get(player.id);
  if (!own) views.set(player.id, (own = { list: [], fresh: true, asked: 0, blank: 0, german: german(player) }));
  own.list.push({ gauge, since: t });
  own.fresh = true;
}
/** Wer steht nah genug? */
function gather(t) {
  const spots = [...gauges].filter(gauge => !gauge.closed).map(gauge => [gauge, gauge.at()]);
  for (const player of everyone()) {
    if (!player.isValid) continue;
    const own = views.get(player.id), here = player.location, land = player.dimension.id, near = [];
    for (const [gauge, at] of spots) {
      const away = at && at.where.id === land ? Math.hypot(at.spot.x - here.x, at.spot.y - here.y, at.spot.z - here.z) : Infinity;
      const view = own?.list.find(one => one.gauge === gauge);
      if (!view) {
        if (away <= gauge.range) near.push([away, gauge]);
      } else if (!view.gone && away > gauge.range + SLACK) {
        view.gone = t;
        own.fresh = true;
      } else if (view.gone && away <= gauge.range) {
        Object.assign(view, { gone: undefined, since: t });
        own.fresh = true;
      }
    }
    near.sort((a, b) => a[0] - b[0]);
    for (const [, gauge] of near.slice(0, PLACES - (own?.list.length ?? 0))) join(player, gauge, t);
    if (views.has(player.id)) shade(player, views.get(player.id));
  }
}
/** Bei manchen wird es dunkel (Nyxar, der Zerbrochene König, der Weltenfresser). */
function shade(player, own) {
  const dark = own.list.some(({ gauge, gone }) => gauge.dark && !gauge.closed && !gone);
  if (dark === !!own.dark) return;
  own.dark = dark;
  fog(player, "boss", dark ? "boss_dark" : undefined, 40);
}

let beat = 0;
every(2, () => {
  if (!gauges.size && !views.size) return;
  const t = now();
  for (const gauge of gauges) {
    try {
      gauge.look(t);
    } catch (error) {
      gauge.close();                                                   // den, um den es ging, gibt es nicht mehr
      report(`Leiste ${gauge.name}`, error);
    }
    if (gauge.closed && t > gauge.closed + gauge.drain + LEAVE + 4) gauges.delete(gauge);
  }
  if (beat++ % 5 === 0) gather(t);
  for (const player of everyone()) {
    const own = views.get(player.id);
    if (!own) continue;
    let hot = own.fresh;
    const left = own.list.filter(({ gauge, gone }) => !(gone && t > gone + LEAVE) && !(gauge.closed && t > gauge.closed + gauge.drain + LEAVE));
    if (left.length < own.list.length) {
      own.list = left;
      own.fresh = hot = true;
      own.blank = left.length ? 0 : FAREWELL;
      if (!left.length) shade(player, own);
    }
    for (const view of own.list) {
      const { gauge, since, gone } = view, changed = Math.max(gauge.changed, since, t >= since + LOAD ? since + LOAD : 0, t >= since + LOAD + ENTER ? since + LOAD + ENTER : 0, gone ?? 0, gauge.closed && t >= gauge.closed + gauge.drain ? gauge.closed + gauge.drain : 0);
      hot ||= changed >= own.asked || (t >= changed + 20 && own.asked < changed + 20) || gauge.gliding(t);
    }
    if (hot || own.blank > 0) nudge(player);
    else if (!own.list.length) views.delete(player.id);
  }
}, "Bossleisten");

const stage = ({ gauge, since, gone }, t) => (gone || (gauge.closed && t >= gauge.closed + gauge.drain) ? "x" : t < since + LOAD ? "v" : t < since + LOAD + ENTER ? "i" : "o");

/** Was dieser Spieler oben und um sein Fadenkreuz sieht („“: noch nie etwas). `sending`: Es geht gerade hinaus. */
export function message(player, t = now(), sending = false) {
  const own = views.get(player.id), aim = sight(player, sending), card = cardOf(player, t, sending);
  if (!own && !aim && !card) return "";
  const places = own?.list.map(view => view.gauge.record(t) + stage(view, t)) ?? [], free = own?.list.find(({ gauge }) => gauge.entry.free)?.gauge.called(own.german) ?? "";
  return `${HEAD}${own?.german ?? german(player) ? "d" : "e"}${places.join("")}${NONE.repeat(PLACES - places.length)}${aim ?? NO_SIGHT}${card ?? NO_CARD}${free}`;
}
carry(player => {
  const own = views.get(player.id), t = now(), text = message(player, t, true);
  if (own) {
    own.asked = t;
    own.fresh = false;
    if (own.blank > 0) own.blank--;
  }
  return text;
});

// Wer statt unserer Oberfläche die einfache Zeile gewählt hat (Einstellungen), liest Name und Leben dort
answer("line_busy", ({ player }) => !!views.get(player.id)?.list.length);
every(20, () => {
  for (const player of everyone()) {
    const own = views.get(player.id), view = own?.list.find(({ gone }) => !gone);
    if (!view || !ask("plain_screen", { player }, false)) continue;
    const { life } = view.gauge, full = Math.max(life > 0 ? 1 : 0, Math.round(life * 20));
    actionbar(player, `§6${view.gauge.called(own.german)} §c${"|".repeat(full)}§8${"|".repeat(20 - full)} §f${Math.ceil(life * 100)}`);
  }
}, "Bosszeile");

/** Welche Leisten er gerade sieht (für Proben). */
export const gaugesOf = player => views.get(player.id)?.list.map(({ gauge }) => gauge) ?? [];

world.afterEvents.playerLeave.subscribe(event => views.delete(event.playerId));
