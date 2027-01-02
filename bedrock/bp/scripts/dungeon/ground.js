// Die Welt unter einem Dungeon: liest, was schon steht, und setzt fertige Räume hinein – das Feste zuerst, dann, was daran hängt, zuletzt Wasser,
// Kacheln (Betten, Banner, Köpfe) und Truhen. Alles in kleinen Schritten (work.js).
import { BlockPermutation, BlockVolume, ListBlockVolume, world } from "@minecraft/server";
import { report } from "../core/time.js";
import { Mob } from "./java.js";
import { DungeonBuilder } from "./generated/rooms.js";
import { DungeonRealm } from "./generated/plan.js";
import { B, M } from "./generated/blocks.js";
import { Site } from "./site.js";
import { STATES, translate } from "./state.js";
import { TAG } from "./tags.js";

/** So weit um einen Raum darf er bauen (falsche Türen ragen in leere Felder). */
const MARGIN = 7;
/** Über allem liegt eine schwarze Decke: In einer leeren Welt scheint sonst der Himmel in jede offene Stelle. */
export const ROOF = 250;
/** So viele Blöcke auf einmal. */
const PIECE = 350;

const AIR = B.air.base;
/** Name in Bedrock -> Zustand, für das Lesen (die Baumeister fragen nur, ob dort Luft, Wasser oder etwas Festes ist). */
const known = new Map();
for (const block of [...Object.values(B), ...Object.values(M)]) if (!known.has(block.name)) known.set(block.name, block.base);

/** Der Block von Bedrock zu einem Zustand: { permutation, tile, water }. */
export function look(state) {
  if (!state.look) {
    const { name, states, entity } = translate(state);
    let permutation;
    try {
      permutation = BlockPermutation.resolve(name, states);
    } catch (error) {
      report(`Block ${state}`, error);
      permutation = BlockPermutation.resolve("minecraft:stone");
    }
    state.look = { permutation, tile: entity === undefined ? undefined : `kaw:dungeon/teil/${entity}`, water: state.water && !state.block.wet };
  }
  return state.look;
}

export class Ground {
  constructor(dimension) {
    this.dimension = dimension;
  }
  read(x, y, z) {
    const block = this.dimension.getBlock({ x, y, z });
    if (!block || block.isAir) return AIR;
    return known.get(block.typeId) ?? B.stone.base;
  }
  /** Der Bauhelfer für einen Raum (ohne Raum: für die ganze Ebene). */
  builder(d, room) {
    const corner = DungeonRealm.corner(d.index), size = d.plan.grid * DungeonRealm.CELL;
    const [x0, x1, z0, z1] = room ? [DungeonBuilder.x0(room), DungeonBuilder.x1(room), DungeonBuilder.z0(room), DungeonBuilder.z1(room)] : [0, size, 0, size];
    const box = { min: { x: corner.x + x0 - MARGIN, y: 1, z: corner.z + z0 - MARGIN }, max: { x: corner.x + x1 + MARGIN, y: ROOF - 1, z: corner.z + z1 + MARGIN } };
    return new Site(this, corner, box, d.seed ^ d.floor ^ (room ? Math.imul(room.id, 0x2545f491) : 0));
  }
  /** Die Beschreibung eines Gegners; stärker machen ihn die Flüche und die Stufe des Dungeons (mobs.js hängt sich hier ein). */
  mob(d, type, at, yaw) {
    const mob = new Mob(type, { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, yaw);
    mob.addTag(TAG.mob);
    this.toughen?.(mob, d);
    return mob;
  }
  trader(d, at, yaw, room) {
    const mob = new Mob("kingdomsatwar:goblin_trader", { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, yaw);
    mob.data.trader = { floor: room.floor, seed: d.seed ^ Math.imul(room.id, 0x9e3779b9) };
    return mob;
  }

  /** Sind alle Chunks um diesen Kasten geladen? */
  loaded({ x0, z0, wide, deep }) {
    for (let x = x0 >> 4; x <= (x0 + wide - 1) >> 4; x++) for (let z = z0 >> 4; z <= (z0 + deep - 1) >> 4; z++) if (!this.dimension.isChunkLoaded({ x: x << 4, y: 100, z: z << 4 })) return false;
    return true;
  }

  /**
   * Setzt einen fertigen Raum in die Welt. `own`: der Kasten des Raums selbst (Weltkoordinaten) – darin war vorher nichts, Luft muss nur am Rand und
   * außerhalb wirklich gesetzt werden; ohne ihn überall (wenn ein halb gebauter Raum noch einmal entsteht).
   */
  *write(site, own) {
    const { dimension } = this, solid = new Map(), late = [], air = [];
    for (const [y, layer] of site.layers) {
      for (let i = 0; i < layer.length; i++) {
        const number = layer[i];
        if (!number) continue;
        const x = Math.floor(i / site.deep) + site.x0, z = (i % site.deep) + site.z0, state = STATES[number];
        if (state.block.air) {
          if (!own || x <= own.x0 || x >= own.x1 || z <= own.z0 || z >= own.z1) air.push({ x, y, z });
        } else if (state.block.hangs || look(state).tile || state.water) late.push({ at: { x, y, z }, state });
        else {
          const list = solid.get(state);
          if (list) list.push({ x, y, z });
          else solid.set(state, [{ x, y, z }]);
        }
      }
      yield;
    }
    if (air.length) {
      const clear = BlockPermutation.resolve("minecraft:air");
      for (let i = 0; i < air.length; i += PIECE) {
        dimension.fillBlocks(new ListBlockVolume(air.slice(i, i + PIECE)), clear, { blockFilter: { excludeTypes: ["minecraft:air"] } });
        yield;
      }
    }
    let count = 0;
    for (const [state, list] of solid) {
      for (let i = 0; i < list.length; i += PIECE) {
        const piece = list.slice(i, i + PIECE);
        dimension.fillBlocks(new ListBlockVolume(piece), look(state).permutation);
        count += piece.length;
        if (count >= PIECE) {
          count = 0;
          yield;
        }
      }
    }
    // von unten nach oben: Was steht, steht auf etwas; was hängt, findet seine Decke schon vor
    late.sort((a, b) => a.at.y - b.at.y);
    for (let i = 0; i < late.length; i++) {
      this.single(late[i].at, late[i].state);
      if (i % 60 === 59) yield;
    }
  }
  single(at, state) {
    const { permutation, tile, water } = look(state);
    if (tile) {
      try {
        world.structureManager.place(tile, this.dimension, at);
        return;
      } catch {
        // (die Kacheln fehlen in den Probebauten: dann eben ohne Farbe)
      }
    }
    this.dimension.setBlockPermutation(at, permutation);
    if (water) this.dimension.getBlock(at)?.setWaterlogged(true);
  }

  /** Die Decke über den Chunks dieses Kastens, einer je Schritt. */
  *roof({ x0, z0, wide, deep }) {
    const black = (this.black ??= BlockPermutation.resolve("minecraft:black_concrete"));
    for (let x = x0 >> 4; x <= (x0 + wide - 1) >> 4; x++)
      for (let z = z0 >> 4; z <= (z0 + deep - 1) >> 4; z++) {
        const from = { x: x << 4, y: ROOF, z: z << 4 };
        if (!this.dimension.getBlock(from)?.isAir) continue;
        this.dimension.fillBlocks(new BlockVolume(from, { x: from.x + 15, y: ROOF, z: from.z + 15 }), black);
        yield;
      }
  }
}
