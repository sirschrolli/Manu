// Die Leiste des Herrschers: Solange er kämpft, sehen ihn die Spieler bis 28 Blöcke weit oben am Bildschirm, mit dem Wappen und in den Farben seines Reichs
// (Bilder: tools/kaw/lordbars.py; gerechnet und geschickt wird sie wie die der Bosse, boss/core/gauge.js). Der Edelstein sitzt dort, wo seine Rüstung bricht; danach
// brennt am Medaillon die Flamme.
import { openGauge } from "../../boss/core/gauge.js";
import { BARS } from "../../data/bars.js";
import { RULERS } from "../../data/rulers.js";
import { alive } from "../../core/combat.js";
import { share } from "../fighter.js";

/** So weit sieht man sie (Blöcke), und so lange bleibt sie stehen, wenn er sein Ziel kurz verliert; ein Treffer aus dem Hinterhalt zählt so lange als Kampf (Ticks). */
const RANGE = 28, LINGER = 60, STRUCK = 100;

/** Name des Herrschers wie in Java: Titel, Vorname, Beiname. */
function called(realm, { first, epithet, female }, german) {
  const sex = female ? "f" : "m", words = RULERS[german ? "d" : "e"];
  return `${words[`${realm.kind}.${sex}`]} ${first} ${words[`${epithet}.${sex}`]}`;
}

/** Bei jedem Gedanken des Herrschers gefragt: zeigt die Leiste, solange er kämpft. (Fällt er, schließt sie lordfight.js.) */
export function lordBar(f, now) {
  const { entity, realm } = f, fights = !f.yields && !f.brain.fate() && (!!f.target || now - f.lastHurt < STRUCK);
  if (fights) f.fought = now;
  if (f.gauge?.closed) f.gauge = undefined;
  if (f.gauge) {
    if (now - f.fought > LINGER) f.gauge.close(), (f.gauge = undefined);
    return;
  }
  // (der Erbe eines großen Herrschers trägt noch dessen Leiste, aber seinen eigenen Namen)
  const names = f.brain.head().names(), bar = realm.names ? realm.design : realm.id;
  if (!fights || !BARS[bar] || !alive(entity)) return;
  f.gauge = openGauge({
    bar, range: RANGE, title: names && (german => called(realm, names, german)),
    life: () => (entity.isValid ? share(f) : 0), at: () => (entity.isValid ? { where: entity.dimension, spot: entity.location } : undefined),
    state: () => ({ rage: f.brain.isBroken(), shield: f.brain.isStaggered() }),
  });
}
