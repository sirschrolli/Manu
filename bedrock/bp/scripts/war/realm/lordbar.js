// Die Leiste des Herrschers: Solange er kämpft, sehen ihn die Spieler bis 40 Blöcke weit oben am Bildschirm, mit dem Wappen und in den Farben seines Reichs
// (Bilder: tools/kaw/lordbars.py; gerechnet und geschickt wird sie wie die der Bosse, boss/core/gauge.js). Der Edelstein sitzt dort, wo seine Rüstung bricht; danach
// zeigt das Medaillon ihn ohne sie. Unter dem Balken steht, wie fest er noch steht: Ist sie leer, taumelt er.
import { system } from "@minecraft/server";
import { openGauge } from "../../boss/core/gauge.js";
import { emit } from "../../core/bus.js";
import { everyone } from "../../core/everyone.js";
import { BARS, CROWNS, LETTERS } from "../../data/bars.js";
import { DESIGNS } from "../../data/reiche.js";
import { RULERS } from "../../data/rulers.js";
import { alive } from "../../core/combat.js";
import { share } from "../fighter.js";

/** So weit sieht man sie (Blöcke), und so lange bleibt sie stehen, wenn er sein Ziel kurz verliert; ein Treffer aus dem Hinterhalt zählt so lange als Kampf (Ticks). */
export const RANGE = 40;
const LINGER = 60, STRUCK = 100;

/** Name des Herrschers wie in Java: Titel, Vorname, Beiname. */
function called(realm, { first, epithet, female }, german) {
  const sex = female ? "f" : "m", words = RULERS[german ? "d" : "e"];
  return `${words[`${realm.kind}.${sex}`]} ${first} ${words[`${epithet}.${sex}`]}`;
}

/** Welche Leiste er trägt: jeder der vier großen seine, die übrigen (auch ihre Erben) die ihrer Kampfart in den Farben des Reichs, mit der Krone ihres Rangs. */
function barOf({ brain, realm }) {
  const head = brain.head(), look = brain.look().id();
  if (head.great()) return { bar: realm.id, crown: "z" };
  return { bar: `${look}_${Math.max(0, DESIGNS.indexOf(realm.design))}`, crown: LETTERS[CROWNS.styles.indexOf(look) * CROWNS.ranks.length + Math.max(0, CROWNS.ranks.indexOf(realm.kind))] };
}

/** Wer seine Leiste zum ersten Mal sieht, hört den Erzähler (Java: BossNarration) – über jeden der vier großen etwas Eigenes, sonst über seinen Rang. */
function introduce({ entity, brain, realm, gauge }) {
  gauge.next = system.currentTick + 20;
  const head = brain.head(), id = `kingdomsatwar:ruler_${head.great() ? head.look().id() : realm.kind}`, { dimension, location: at } = entity;
  for (const player of everyone()) {
    const p = player.location;
    if (gauge.told.has(player.id) || player.dimension.id !== dimension.id || Math.hypot(p.x - at.x, p.y - at.y, p.z - at.z) > RANGE) continue;
    gauge.told.add(player.id);
    emit("lord_faced", { player, id });
  }
}

/** Bei jedem Gedanken des Herrschers gefragt: zeigt die Leiste, solange er kämpft. (Fällt er, schließt sie lordfight.js.) */
export function lordBar(f, now) {
  const { entity, realm } = f, fights = !f.yields && !f.brain.fate() && (!!f.target || now - f.lastHurt < STRUCK);
  if (fights) f.fought = now;
  if (f.gauge?.closed) f.gauge = undefined;
  if (f.gauge) {
    if (now - f.fought > LINGER) f.gauge.close(), (f.gauge = undefined);
    else if (now >= f.gauge.next) introduce(f);
    return;
  }
  if (!fights || !alive(entity)) return;
  const names = f.brain.head().names(), { bar, crown } = barOf(f);
  if (!BARS[bar]) return;
  f.gauge = openGauge({
    bar, range: RANGE, title: names && (german => called(realm, names, german)),
    life: () => (entity.isValid ? share(f) : 0), at: () => (entity.isValid ? { where: entity.dimension, spot: entity.location } : undefined),
    state: () => ({ poise: f.brain.poiseShare(), reels: f.brain.isStaggered(), crown, last: f.brain.isBroken() }),
  });
  f.gauge.told = new Set();
  introduce(f);
}
