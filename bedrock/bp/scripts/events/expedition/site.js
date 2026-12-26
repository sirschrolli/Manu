// Baukasten für die Lager der Expedition: setzt Blöcke in den Maßen des Lagers (y = 0: erste freie Schicht über dem Boden), gedreht um 0 bis 3 Viertel.
// Richtungen heißen wie in Java („north“ …); was Bedrock daraus macht, steht hier.
import { BlockPermutation } from "@minecraft/server";
import { idAt, isAir } from "../land.js";

const SIDES = ["north", "east", "south", "west"];
const WEIRDO = { east: 0, west: 1, south: 2, north: 3 }, FACING = { down: 0, up: 1, north: 2, south: 3, west: 4, east: 5 };

export class Site {
  constructor(dimension, origin, turn = 0) {
    Object.assign(this, { dimension, origin, turn });
  }
  /** Eine Stelle des Lagers in der Welt. */
  at(x, y, z) {
    const [a, b] = [[x, z], [-z, x], [-x, -z], [z, -x]][this.turn], { origin: o } = this;
    return { x: o.x + a, y: o.y + y, z: o.z + b };
  }
  /** Eine Himmelsrichtung nach der Drehung. */
  side(facing) {
    return SIDES[(SIDES.indexOf(facing) + this.turn) % 4];
  }
  id(x, y, z) {
    return idAt(this.dimension, this.at(x, y, z));
  }
  free(x, y, z) {
    return isAir(this.id(x, y, z));
  }
  set(x, y, z, name, states) {
    this.dimension.setBlockPermutation(this.at(x, y, z), BlockPermutation.resolve(`minecraft:${name}`, states));
  }
  stairs(x, y, z, name, facing) {
    this.set(x, y, z, name, { weirdo_direction: WEIRDO[this.side(facing)], upside_down_bit: false });
  }
  slab(x, y, z, name, half = "bottom") {
    this.set(x, y, z, name, { "minecraft:vertical_half": half });
  }
  /** Ein liegender oder stehender Stamm; `axis`: x, y oder z des Lagers. */
  log(x, y, z, name, axis) {
    this.set(x, y, z, name, { pillar_axis: axis === "y" || this.turn % 2 === 0 ? axis : axis === "x" ? "z" : "x" });
  }
  barrel(x, y, z, facing) {
    this.set(x, y, z, "barrel", { facing_direction: FACING[facing === "up" ? "up" : this.side(facing)] });
  }
  campfire(x, y, z) {
    this.set(x, y, z, "campfire", { extinguished: true });
  }
  /** Eine Truhe; gibt ihren Inhalt zurück. */
  chest(x, y, z, facing) {
    this.set(x, y, z, "chest", { "minecraft:cardinal_direction": this.side(facing) });
    return this.dimension.getBlock(this.at(x, y, z)).getComponent("minecraft:inventory")?.container;
  }
  /** Ein Schild am Pfahl, Vorderseite nach `facing`. */
  sign(x, y, z, facing, text) {
    this.set(x, y, z, "spruce_standing_sign", { ground_sign_direction: [8, 12, 0, 4][SIDES.indexOf(this.side(facing))] });
    this.dimension.getBlock(this.at(x, y, z)).getComponent("minecraft:sign")?.setText(text, "Front");
  }
  /** Zufall, der für jede Stelle feststeht (0 bis 1): Löcher in der Leinwand, Moos und Steine. */
  noise(x, y, z) {
    const p = this.at(x, y, z);
    let h = Math.imul(p.x, 374761393) ^ Math.imul(p.y, 668265263) ^ Math.imul(p.z, 1274126177);
    h = Math.imul(h ^ (h >>> 13), 1274126177);
    return ((h ^ (h >>> 16)) >>> 0) / 4294967296;
  }
}
