// Der Bauhelfer eines Raums: Die übersetzten Baumeister setzen hier hinein (wie in Java in den `VillageBuilder`), und erst wenn der Raum fertig
// gerechnet ist, geht er Stück für Stück in die Welt (world.js). Reine Rechnung ohne das Spiel.
import { BlockPos, Direction, RandomSource, mix } from "./java.js";
import { B } from "./generated/blocks.js";
import { STATES } from "./state.js";

const AIR = B.air.base;

export class Site {
  /**
   * `level`: was schon steht (`read(x, y, z)` -> Zustand), `origin`: Ecke des Dungeons, `box`: so weit darf gebaut werden (Weltkoordinaten, y gleich).
   * Alle Angaben der Baumeister zählen ab `origin`.
   */
  constructor(level, origin, box, seed) {
    Object.assign(this, { level, origin, seed });
    this.x0 = box.min.x;
    this.z0 = box.min.z;
    this.y0 = box.min.y;
    this.y1 = box.max.y;
    this.wide = box.max.x - box.min.x + 1;
    this.deep = box.max.z - box.min.z + 1;
    /** Je Höhe ein Feld mit den Nummern der Zustände (0: nicht angefasst). */
    this.layers = new Map();
    this.random = RandomSource.create(seed);
    this.chests = [];
    this.mobs = [];
  }

  /** Die Zelle in ihrer Schicht oder −1, wenn sie außerhalb liegt. */
  cell(x, y, z) {
    const cx = x + this.origin.x - this.x0, cz = z + this.origin.z - this.z0;
    return cx < 0 || cz < 0 || cx >= this.wide || cz >= this.deep || y < this.y0 || y > this.y1 ? -1 : cx * this.deep + cz;
  }
  set(x, y, z, what) {
    const at = this.cell(x, y, z);
    if (at < 0) return;
    let layer = this.layers.get(y);
    if (!layer) this.layers.set(y, (layer = new Int32Array(this.wide * this.deep)));
    layer[at] = (what.base ?? what).number;
  }
  get(x, y, z) {
    const at = this.cell(x, y, z);
    if (at < 0) return AIR;
    const number = this.layers.get(y)?.[at];
    return number ? STATES[number] : this.level.read(x + this.origin.x, y, z + this.origin.z);
  }
  fill(x0, y0, z0, x1, y1, z1, what) {
    const state = what.base ?? what;
    for (let y = Math.min(y0, y1); y <= Math.max(y0, y1); y++)
      for (let x = Math.min(x0, x1); x <= Math.max(x0, x1); x++)
        for (let z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) this.set(x, y, z, state);
  }
  air(x0, y0, z0, x1, y1, z1) {
    this.fill(x0, y0, z0, x1, y1, z1, AIR);
  }
  /** Nur der Rand eines Rechtecks. */
  ring(x0, z0, x1, z1, y, state) {
    for (let x = x0; x <= x1; x++) for (const z of [z0, z1]) this.set(x, y, z, state);
    for (let z = z0 + 1; z < z1; z++) for (const x of [x0, x1]) this.set(x, y, z, state);
  }
  world(x, y, z) {
    return new BlockPos(this.origin.x + x, y, this.origin.z + z);
  }
  /** Ein fester Zufallswert 0 … 1 je Block. */
  noise(x, y, z) {
    return (mix(this.seed ^ Math.imul(x, 0x9e3779b9) ^ Math.imul(y, 0xc2b2ae35) ^ Math.imul(z, 0x165667b1)) >>> 0) / 4294967296;
  }
  chance(x, y, z, probability) {
    return this.noise(x, y, z) < probability;
  }

  // ---- Bauteile
  door(x, y, z, door, facing) {
    const state = door.base.setValue("facing", facing);
    this.set(x, y, z, state.setValue("half", "lower"));
    this.set(x, y + 1, z, state.setValue("half", "upper"));
  }
  /** Das Fußende steht bei (x, y, z), das Kopfende einen Block weiter. */
  bed(x, y, z, bed, facing) {
    const state = bed.base.setValue("facing", facing);
    this.set(x, y, z, state.setValue("part", "foot"));
    this.set(x + facing.x, y, z + facing.z, state.setValue("part", "head"));
  }
  /** `facing` zeigt von der Wand weg in den Raum. */
  ladder(x, y0, y1, z, facing) {
    for (let y = y0; y <= y1; y++) this.set(x, y, z, B.ladder.base.setValue("facing", facing));
  }
  hangingLantern(x, y, z, lantern) {
    this.hang(x, y, z, lantern.base.setValue("hanging", true));
  }
  /** Hängt eine Laterne oder einen Leuchter auf: Fehlt der Halt gleich darüber, an einer Kette vom nächsten Block herab. */
  hang(x, y, z, state) {
    let top = -1;
    for (let above = y + 1; above <= y + 10 && this.cell(x, above, z) >= 0; above++) {
      if (!this.get(x, above, z).isAir()) {
        top = above;
        break;
      }
    }
    for (let above = y + 1; above < top; above++) this.set(x, above, z, B.iron_chain);
    this.set(x, y, z, state);
  }
  chest(x, y, z, state, loot) {
    if (this.cell(x, y, z) < 0) return;
    this.set(x, y, z, state);
    this.chests.push({ at: this.world(x, y, z), loot });
  }
  spawn(mob) {
    this.mobs.push(mob);
  }

  /** Zum Schluss: Was Halt braucht und keinen hat, bekommt eine Wand (Leitern) oder fällt weg – sonst läge es gleich als Gegenstand herum. */
  finish() {
    for (const { x, y, z, state } of [...this.touched()]) {
      const { id } = state.block;
      if (id === "minecraft:ladder") {
        const back = state.getValue("facing").getOpposite();
        if (!this.get(x + back.x, y, z + back.z).isFaceSturdy(null, null, back.getOpposite())) this.set(x + back.x, y, z + back.z, this.solidNear(x + back.x, y, z + back.z));
      } else if (/lantern$/.test(id)) {
        const hanging = state.values.hanging, held = dy => this.holds(x, y + dy, z, dy > 0 ? Direction.DOWN : Direction.UP);
        if (!held(hanging ? 1 : -1)) this.set(x, y, z, held(hanging ? -1 : 1) ? state.setValue("hanging", !hanging) : AIR);
      } else if (/wall_torch$/.test(id)) {
        const back = state.getValue("facing").getOpposite();
        if (!this.get(x + back.x, y, z + back.z).isFaceSturdy(null, null, back.getOpposite())) this.set(x, y, z, AIR);
      }
    }
  }
  /** Hält dieser Block etwas, das an seiner Seite `side` hängt oder steht (auch Ketten, Zäune, Mauern)? */
  holds(x, y, z, side) {
    const state = this.get(x, y, z);
    return state.isFaceSturdy(null, null, side) || /chain$|_wall$|_fence$|_bars$|chandelier|leaves$/.test(state.block.id);
  }
  solidNear(x, y, z) {
    for (let d = 1; d <= 4; d++) for (const dy of [-d, d]) if (this.get(x, y + dy, z).isSolidRender()) return this.get(x, y + dy, z);
    return B.stone.base;
  }
  /** Alle gesetzten Zellen, die Halt brauchen könnten. */
  *touched() {
    for (const [y, layer] of this.layers)
      for (let i = 0; i < layer.length; i++) {
        if (!layer[i]) continue;
        const state = STATES[layer[i]];
        if (state.block.hangs) yield { x: Math.floor(i / this.deep) + this.x0 - this.origin.x, y, z: (i % this.deep) + this.z0 - this.origin.z, state };
      }
  }
}
