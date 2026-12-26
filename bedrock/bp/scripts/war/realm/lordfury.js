// Der Zorn des Herrschers (Java: entity/boss/fury, der Fürst eines Reichs): Stahl – „Kriegswellen“, drei Ringe zum Überspringen, und „Klingenbahnen“, fünf Risse im
// Boden. Ab halber Kraft bricht er aus: eine Druckwelle, zwölf Hundertstel mehr Tempo und Schaden, die Zornangriffe kommen doppelt so oft, und dazu das „Letzte
// Gefecht“, vor dem nur Deckung schützt.
//
// Gerechnet wird wie bei allen Bossen (boss/core/fury.js). Der Herrscher ist aber ein Krieger (warriors.js) und kein Boss: Für den Zorn bekommt er nur die Maske eines
// solchen – genau das, was `Fury` von ihm wissen will.
import { system } from "@minecraft/server";
import { Fury } from "../../boss/core/fury.js";
import { shake, sound } from "../../boss/core/fx.js";
import { hurt } from "../../core/combat.js";
import { every } from "../../core/time.js";
import { fighterOf, share } from "../fighter.js";
import { allNear } from "../scene.js";
import { outOfPlay } from "../sides.js";
import { ruler } from "./realms.js";

const PROFILE = { element: "steel", attacks: ["waves", "lines"], voice: "warcry" };
/** So viel schneller und härter ist er im Zorn; so weit reichen die Zornangriffe; so oft wird neu nachgesehen, wer da ist (Ticks). */
const FURIOUS = 1.12, RANGE = 32, LOOK = 2;

class Lord {
  constructor(f) {
    Object.assign(this, { f, name: "realm_lord", body: { width: 0.6, height: 1.95 }, data: {}, transition: 0, shielded: false, foes: { all: () => this.enemies() }, seen: [], looked: -LOOK });
  }
  get entity() {
    return this.f.entity;
  }
  get dimension() {
    return this.entity.dimension;
  }
  get pos() {
    return this.entity.location;
  }
  get center() {
    const { x, y, z } = this.pos;
    return { x, y: y + this.body.height / 2, z };
  }
  get target() {
    return this.f.target;
  }
  /** Ob er kämpft, sagt sein Ziel (`near` in Fury): Verliert er es kurz, läuft ein begonnener Angriff wie in Java zu Ende. */
  get fighting() {
    return true;
  }
  get share() {
    return share(this.f);
  }
  get age() {
    return system.currentTick;
  }
  get title() {
    return ruler(this.f.realm);
  }
  /** Spieler, Soldaten, Tiere der Spieler und sein Ziel – keine Monster, keine Bürger, keiner der Seinen. */
  enemies() {
    const now = system.currentTick;
    if (now - this.looked >= LOOK) {
      this.looked = now;
      const { id, target } = this.f;
      this.seen = allNear(this.dimension, this.pos, RANGE, ({ e, id: other, kind, side }) => other !== id && (kind.player ? !outOfPlay(e) : other === target?.id || kind.soldier || !kind.people && !!side.lord));
    }
    return this.seen.filter(({ e }) => e.isValid).map(({ e }) => e);
  }
  hurt(target, damage) {
    return hurt(target, damage, this.entity);
  }
  sound(id, volume = 1, pitch = 1) {
    sound(this.dimension, id, this.pos, volume, pitch);
  }
  say(word, volume) {
    this.sound(`kingdomsatwar:entity.soldier.${word}`, volume, 0.95);
  }
  shake(radius, strength, ticks) {
    shake(this.dimension, this.pos, radius, strength, ticks);
  }
}

const lords = new Set();
/** Was der Zorn an seinen Werten ändert (`haste` liest fight.js, `rage` warriors.js). */
function temper(f) {
  f.haste = f.rage = f.fury.enraged ? FURIOUS : 1;
  f.fresh = false;
}
/** Er hat seinen Zorn, sobald er da ist – und war er schon unter halber Kraft, als er zuletzt ging, ist er gleich wieder darin. */
export function arouse(f) {
  f.fury = new Fury(new Lord(f), PROFILE);
  f.fury.resume();
  temper(f);
  lords.add(f);
}
every(1, () => {
  for (const f of lords) {
    if (f.dead || !f.entity.isValid || fighterOf(f.entity) !== f) {
      f.fury.stop();
      lords.delete(f);
      continue;
    }
    const before = f.fury.enraged;
    f.fury.tick();
    if (f.fury.enraged !== before) temper(f);
  }
}, "Zorn des Herrschers");
