// Die beiden Bosse, die das Spiel selbst führt – der Aschenkönig (Wither) und der Sternenfresser (Enderdrache) –, halten dieselbe Himmelswacht wie alle
// anderen (Aschenkoenig.guardsSky und SkyWard.STAR_EATER in Java). Alles Übrige an ihnen macht das Spiel.
import { system } from "@minecraft/server";
import { alive, health, hurt } from "../../core/combat.js";
import { everyoneIn } from "../../core/everyone.js";
import { kind } from "../../core/kinds.js";
import { t } from "../../core/text.js";
import { dist } from "../../core/vec.js";
import { fighter, impulse, SkyWard } from "../core/index.js";
import { SKY } from "./common.js";

/** `wakes`: so lange lädt er sich nach dem Erscheinen auf (Ticks); `hunts`: er wacht nur, solange er in diesem Umkreis jemanden jagen kann (wen er jagt, verrät das Spiel nicht:
 *  `entity.target` ist beim Wither immer leer). */
export const GUESTS = {
  "minecraft:wither": { sky: SKY.ash, name: "entity.wither.name", body: { width: 0.9, height: 3.5 }, wakes: 220, hunts: 40 },
  "minecraft:ender_dragon": { sky: SKY.star, name: "entity.ender_dragon.name", body: { width: 16, height: 5 }, wakes: 0 },
};

/** Was die Himmelswacht von einem Boss wissen will. */
class Guest {
  constructor(entity) {
    this.entity = entity;
    this.own = GUESTS[entity.typeId];
    this.body = this.own.body;
    this.age = 0;
    this.wakes = 0;
    this.prey = !this.own.hunts;
    this.sky = new SkyWard(this, this.own.sky);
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
  get share() {
    const h = health(this.entity);
    return h ? h.currentValue / h.effectiveMax : 1;
  }
  get title() {
    return this.entity.nameTag || t(this.own.name);
  }
  get fighting() {
    return this.prey && system.currentTick >= this.wakes && alive(this.entity);
  }
  hurt(victim, damage, cause) {
    return hurt(victim, damage, this.entity, cause);
  }
  fling(victim, v) {
    impulse(victim, v);
  }
}

const guests = new WeakMap();
export function guestOf(entity) {
  let guest = guests.get(entity);
  if (!guest) guests.set(entity, (guest = new Guest(entity)));
  return guest;
}

kind(Object.keys(GUESTS), {
  every: 1,
  spawn: entity => void (guestOf(entity).wakes = system.currentTick + GUESTS[entity.typeId].wakes),
  tick(entity) {
    const guest = guestOf(entity), { hunts } = guest.own;
    if (hunts && guest.age % 10 === 0) guest.prey = everyoneIn(guest.dimension.id).some(player => fighter(player) && dist(player.location, guest.pos) <= hunts);
    guest.age++;
    guest.sky.tick();
  },
  die: entity => guestOf(entity).sky.bolt && guestOf(entity).sky.drop(),
});
