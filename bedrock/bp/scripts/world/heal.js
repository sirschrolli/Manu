// Heilt Land: Etwas Fremdes verschwindet, und der Boden darunter schließt sich, als wäre dort nie etwas gewesen – so hoch wie ringsum, mit demselben Boden,
// denselben Pflanzen, am Ufer wieder mit Wasser. Vorlage ist immer das gesunde Land gleich nebenan; darum kennt diese Datei keine einzige Landschaft.
//
//   const wound = new Wound(dimension, { x0, z0, x1, z1 });     // das Gebiet, ringsum mit einigen Blöcken gesundem Land (muss geladen sein)
//   wound.take(x, y, z, BASE);                                  // dieser Block gehört nicht hierher – und so lag er:
//        BASE    er ersetzt den Boden; wie hoch der vorher lag, weiß niemand (Haus, Sockel)
//        LEVEL   er liegt genau dort, wo vorher die oberste Schicht war (Weg, Acker, Netherrack rings um ein Portal)
//        UPON    er steht nur auf dem Boden (Laterne, Heuballen, ausgelaufene Lava)
//   yield* wound.heal(slate);                                   // rechnet und schreibt auf die Tafel (slate.js); danach `yield* slate.carve()`
//
// Alles läuft in kleinen Schritten: Nach `most` Millisekunden ist für diesen Tick Schluss.
import { isFirm, isNatural, isSoft, isWater, under, weed } from "./ground.js";

export const BASE = 1, LEVEL = 2, UPON = 3;
const AIR = "minecraft:air", WATER = "minecraft:water", ICE = "minecraft:ice", GRASS = "minecraft:grass_block", DIRT = "minecraft:dirt";
const NONE = -999, SEA = 62, DEEP = -64, WORDS = 12;
/** So weit rings um eine Wunde wird das gesunde Land angesehen */
const RING = 7;
/** So tief unter der Oberfläche zählt die Schichtung (Gras, Erde, Erde, Erde, Stein) */
const LAYERS = 6;

/** Gibt für diesen Tick ab, sobald genug gerechnet ist: `const rest = breath(1); … yield* rest();` */
export function breath(most) {
  let from = 0, last = 0;
  return function* () {
    const now = Date.now();
    // (war zwischendurch etwas anderes an der Reihe, hat die Zeit längst neu begonnen)
    if (now - last > 20) from = now;
    last = now;
    if (now - from < most) return;
    yield 1;
    from = last = Date.now();
  };
}

const ORE = /_ore$|ancient_debris|amethyst/, FALLS = /(?:sand|gravel|_powder)$/, TREE = /(?:_log|_wood|_stem|_hyphae)$/;
/** Was auf dem Boden steht und doch keine Pflanze ist, die man einfach noch einmal hinsetzen könnte */
const NOT_SOWN = new RegExp(":(?:air|.*(?:_leaves|leaves_flowered|_log|_wood|_stem|_hyphae|_vines?|vines?_.*|_roots|_nest|_cap|_block|_fungus|_sprouts|_coral|_fan|_crystal_cluster|_berries)|vine|web|kelp|seagrass|"
  + "reeds|bamboo|cactus|waterlily|sea_pickle|shroomlight|mangrove_propagule|cocoa|bubble_column|fire|soul_fire|pointed_dripstone|big_dripleaf|small_dripleaf_block|pumpkin|melon_block|creaking_heart|resin_clump|"
  + "glow_lichen|cactus_flower|reed|sweet_berry_bush)$");
const sown = new Map();
const grows = id => {
  let found = sown.get(id);
  if (found === undefined) sown.set(id, (found = isSoft(id) && !NOT_SOWN.test(id)));
  return found;
};
/** Was entsteht, wo Lava und Wasser sich treffen */
const SLAG = new Set(["minecraft:stone", "minecraft:cobblestone", "minecraft:obsidian"]);
const TURF = new Set([GRASS, "minecraft:podzol", "minecraft:mycelium", "minecraft:grass_path", "minecraft:farmland", "kingdomsatwar:shadow_grass", "kingdomsatwar:fae_grass"]);
const GREEN = new Set([GRASS, "minecraft:podzol", "minecraft:mycelium"]);
/** Ein Boden, den man nirgends nachmachen will */
const NO_MODEL = /lava|magma|obsidian|farmland|grass_path|bedrock/;
/** Liegt lose auf einem Dach und fiele mit ihm */
const LOOSE = /:(?:snow_layer|leaf_litter|.*_carpet|vine)$/;
const wet = block => block && (isWater(block.typeId) || block.isWaterlogged || /kelp|seagrass|bubble_column/.test(block.typeId));

export class Wound {
  /** `cut`: Der Boden unter dem Fremden ist selbst aufgeschüttet – er darf auch abgetragen werden. `rooms`: Es hat Keller, die sich füllen sollen (sonst bleibt
   *  tief unten alles, wie es ist: Das sind Höhlen). `most`: Millisekunden je Tick */
  constructor(dimension, { x0, z0, x1, z1 }, { most = 1, cut = false, rooms = false } = {}) {
    const wide = x1 - x0 + 1, many = wide * (z1 - z0 + 1);
    Object.assign(this, { dimension, x0, z0, x1, z1, wide, many, cut, rooms, rest: breath(most) });
    /** Je Säule 384 Bit: Welche Blöcke gehören nicht hierher? */
    this.bits = new Uint32Array(many * WORDS);
    this.low = new Int16Array(many).fill(-NONE);
    this.high = new Int16Array(many).fill(NONE);
    /** Oberster LEVEL-Block; 1, wo ein BASE-Block liegt */
    this.flat = new Int16Array(many).fill(NONE);
    this.base = new Uint8Array(many);
  }

  index(x, z) {
    return x < this.x0 || x > this.x1 || z < this.z0 || z > this.z1 ? -1 : (z - this.z0) * this.wide + x - this.x0;
  }
  take(x, y, z, how = BASE) {
    const i = this.index(x, z);
    if (i < 0) return;
    this.bits[i * WORDS + ((y - DEEP) >> 5)] |= 1 << ((y - DEEP) & 31);
    if (y < this.low[i]) this.low[i] = y;
    if (y > this.high[i]) this.high[i] = y;
    if (how === BASE) this.base[i] = 1;
    else if (how === LEVEL && y > this.flat[i]) this.flat[i] = y;
  }
  taken(i, y) {
    return y >= DEEP && y < 320 && (this.bits[i * WORDS + ((y - DEEP) >> 5)] & (1 << ((y - DEEP) & 31))) !== 0;
  }

  /** Welche Säulen zählen: die verletzten und RING Blöcke ringsum */
  *near() {
    const { wide, many, high } = this, across = new Uint8Array(many), out = new Uint8Array(many);
    for (let row = 0; row < many; row += wide) {
      for (let i = row, left = 0; i < row + wide; i++) if ((left = high[i] > NONE ? RING + 1 : left - 1) > 0) across[i] = 1;
      for (let i = row + wide - 1, left = 0; i >= row; i--) if ((left = high[i] > NONE ? RING + 1 : left - 1) > 0) across[i] = 1;
      yield* this.rest();
    }
    for (let c = 0; c < wide; c++) {
      for (let i = c, left = 0; i < many; i += wide) if ((left = across[i] ? RING + 1 : left - 1) > 0) out[i] = 1;
      for (let i = many - wide + c, left = 0; i >= 0; i -= wide) if ((left = across[i] ? RING + 1 : left - 1) > 0) out[i] = 1;
      yield* this.rest();
    }
    return out;
  }

  /** Sieht sich eine Säule von oben an: Wo ist gewachsener Boden, steht Wasser darüber, was wächst darauf, hat dort jemand gebaut? */
  read(i) {
    const { dimension } = this, x = this.x0 + (i % this.wide), z = this.z0 + Math.floor(i / this.wide);
    let block, above, second;
    try {
      block = dimension.getTopmostBlock({ x, z });
      for (let k = 0; block && k < 260; k++) {
        const { y } = block;
        if (!this.taken(i, y)) {
          const id = block.typeId;
          if (this.taken(i, y - 1) && (this.base[i] ? isNatural(id) && !isSoft(id) : SLAG.has(id))) {
            // (Kies oder Stein mitten auf dem Fremden: dort hingeraten, oder aus Lava und Wasser entstanden)
            this.take(x, y, z, BASE);
            block = block.below();
            continue;
          }
          if (isNatural(id) && !isSoft(id) && !isWater(id) && !(id === ICE && wet(block.below()))) {
            this.ground[i] = y;
            this.ids[i] = id;
            break;
          }
          if (!isSoft(id) && !isWater(id) && id !== ICE && isFirm(block)) this.kept[i] = 1;
          [above, second] = [block, above];
        }
        block = block.below();
      }
      const y = this.ground[i];
      if (y === NONE) return;
      const next = above?.y === y + 1 ? above : this.taken(i, y + 1) ? undefined : dimension.getBlock({ x, y: y + 1, z });
      if (next && TREE.test(next.typeId)) this.trunk[i] = 1;
      // Steht Wasser darüber, und bis wohin? (Meist bis zum Meeresspiegel: dort zuerst nachsehen)
      if (y < SEA && this.watery(i, x, SEA, z) && !this.watery(i, x, SEA + 1, z)) this.lake[i] = SEA;
      else if (wet(next) || (y < SEA && (this.high[i] > y || (next && isSoft(next.typeId) && wet(next.above()))))) {
        const most = Math.max(y + 60, this.high[i]);
        for (let up = y + 1; up <= most; up++) {
          if (this.taken(i, up)) continue;
          if (this.watery(i, x, up, z)) this.lake[i] = up;
          else if (up > this.high[i] && up > y + 1) break;
        }
      }
      if (this.lake[i] > y) this.floor[i] = 1;
      if (next?.typeId === "minecraft:seagrass") this.plants[i] = [next.permutation];
      else if (next && !this.floor[i] && grows(next.typeId)) this.plants[i] = second?.y === y + 2 && second.typeId === next.typeId ? [next.permutation, second.permutation] : [next.permutation];
    } catch {
      // am Rand des Geladenen: Diese Säule zählt nicht mit
      this.ground[i] = NONE;
    }
  }
  watery(i, x, y, z) {
    if (this.taken(i, y)) return false;
    const block = this.dimension.getBlock({ x, y, z });
    return wet(block) || (block?.typeId === ICE && wet(block.below()));
  }

  /** Für jede Säule die nächste, die `source` gefällt: { from: Nummer oder -1, far: Schritte } */
  *spread(near, source) {
    const { wide, many } = this, from = new Int32Array(many).fill(-1), far = new Uint16Array(many).fill(9999), queue = new Int32Array(many);
    let end = 0;
    for (let i = 0; i < many; i++) {
      if (!near[i] || !source(i)) continue;
      from[i] = i;
      far[i] = 0;
      queue[end++] = i;
    }
    yield* this.rest();
    for (let k = 0; k < end; k++) {
      const i = queue[k], c = i % wide;
      for (const j of [c ? i - 1 : -1, c < wide - 1 ? i + 1 : -1, i - wide, i + wide]) {
        if (j < 0 || j >= many || !near[j] || from[j] >= 0) continue;
        from[j] = from[i];
        far[j] = far[i] + 1;
        queue[end++] = j;
      }
      if (k % 200 === 199) yield* this.rest();
    }
    return { from, far };
  }

  /** Kleine Gewässer: Säulen, die zu weniger als sechzehn gehören und nirgends aus dem Blickfeld laufen (dort könnte ein See beginnen) – und alles Wasser über
   *  dem Meeresspiegel: Quellen und Bäche am Hang breiten sich nicht unter Häusern aus */
  *ponds(near, source) {
    const { wide, many, lake } = this, out = new Uint8Array(many), seen = new Uint8Array(many);
    for (let i = 0; i < many; i++) {
      if (i % 400 === 399) yield* this.rest();
      if (!near[i] || seen[i] || !source(i)) continue;
      const pool = [i];
      let small = true, high = 0;
      seen[i] = 1;
      for (let k = 0; k < pool.length; k++) {
        const c = pool[k] % wide;
        if (lake[pool[k]] > SEA) high++;
        for (const j of [c ? pool[k] - 1 : -1, c < wide - 1 ? pool[k] + 1 : -1, pool[k] - wide, pool[k] + wide]) {
          if (j < 0 || j >= many || !near[j]) small = false;
          else if (!seen[j] && source(j)) {
            seen[j] = 1;
            pool.push(j);
          }
        }
        if (k % 200 === 199) yield* this.rest();
      }
      if (small && pool.length < 16 || high > pool.length / 2) for (const j of pool) out[j] = 1;
    }
    return out;
  }

  /** So ist der Boden einer gesunden Säule geschichtet: [oberster, darunter, darunter …]; `rock(y)`: was tief darunter liegt */
  layers(i) {
    this.models ??= new Map();
    let found = this.models.get(i);
    if (found) return found;
    const { dimension } = this, x = this.x0 + (i % this.wide), z = this.z0 + Math.floor(i / this.wide), y = this.ground[i], list = [this.ids[i]], solid = new Map();
    const at = level => {
      const id = level > DEEP ? dimension.getBlock({ x, y: level, z })?.typeId : undefined;
      return id && !this.taken(i, level) && isNatural(id) && !isSoft(id) && !isWater(id) && id !== ICE && !/lava|magma|obsidian|bedrock/.test(id) ? id : undefined;
    };
    const plain = level => (level < 0 ? "minecraft:deepslate" : "minecraft:stone");
    for (let d = 1; d <= LAYERS; d++) {
      const id = at(y - d);
      list.push(!id || TURF.has(id) ? (d < 4 ? under(list[d - 1]) : plain(y - d)) : ORE.test(id) ? plain(y - d) : id);
    }
    const rock = level => {
      let id = solid.get(level);
      if (!id) {
        id = level < y - LAYERS ? at(level) : undefined;
        solid.set(level, (id = !id || ORE.test(id) || FALLS.test(id) || TURF.has(id) || id === DIRT ? plain(level) : id));
      }
      return id;
    };
    this.models.set(i, (found = { list, rock }));
    return found;
  }

  /** Rechnet und schreibt alles auf die Tafel. Gibt zurück, wie viele Säulen geheilt wurden. */
  *heal(slate) {
    const { wide, many, low, high, flat, base, dimension } = this;
    const near = yield* this.near();
    Object.assign(this, { ground: new Int16Array(many).fill(NONE), lake: new Int16Array(many).fill(NONE), floor: new Uint8Array(many), kept: new Uint8Array(many), trunk: new Uint8Array(many), ids: [], plants: [] });
    const { ground, lake, floor, kept, trunk, ids, plants } = this;
    for (let i = 0, n = 0; i < many; i++) {
      if (!near[i]) continue;
      this.read(i);
      if (++n % 12 === 0) yield* this.rest();
    }
    // Gesund ist, was nichts Fremdes über dem Boden hat (was tief im Fels steckt, sieht man oben nicht)
    const hurt = i => high[i] > ground[i], sound = i => ground[i] > NONE && !hurt(i), lone = i => sound(i) && !kept[i] && !trunk[i] && !NO_MODEL.test(ids[i]);
    // Vorlage ist nur, was hier oft vorkommt: Ein einzelner nackter Stein unter dem Gras ist keine
    const tops = new Map();
    let meadows = 0;
    for (let i = 0; i < many; i++) {
      if (!near[i] || floor[i] || !lone(i)) continue;
      tops.set(ids[i], (tops.get(ids[i]) ?? 0) + 1);
      meadows++;
    }
    yield* this.rest();
    const model = i => lone(i) && (floor[i] === 1 || tops.get(ids[i]) >= meadows * 0.08);
    const pond = yield* this.ponds(near, i => floor[i] === 1 && !hurt(i));
    const land = yield* this.spread(near, i => !floor[i] && model(i)), calm = yield* this.spread(near, i => floor[i] === 1 && !pond[i] && lone(i));

    // ---- Wie hoch lag der Boden, und stand Wasser darüber? Das wissen auch viele verletzte Säulen
    const height = new Float32Array(many).fill(NONE), state = new Uint8Array(many), open = [], DRY = 1, WET = 2;
    const know = (i, y, how) => {
      height[i] = y;
      state[i] = how;
    };
    for (let i = 0; i < many; i++) {
      if (i % 400 === 399) yield* this.rest();
      const g = ground[i], f = flat[i];
      if (!near[i] || g === NONE) continue;
      if (base[i]) {
        // Liegt unter dem Sockel noch Gras, war dort die Oberfläche: Es wurde nur darauf gebaut
        if (hurt(i) && !floor[i] && GREEN.has(ids[i])) know(i, g, DRY);
        continue;
      }
      // ein Tümpel: Ringsum liegt das Land so hoch wie sein Wasser
      if (pond[i]) know(i, lake[i], DRY);
      // unberührt, oder es steht nur etwas darauf
      else if (!hurt(i) || f === NONE) know(i, g, floor[i] ? WET : DRY);
      // auf dem Grund eines Sees
      else if (lake[i] > f) know(i, f, WET);
      // auf dem Wasser: Darunter geht der See weiter
      else if (f <= SEA && lake[i] > NONE && !this.taken(i, g + 1)) know(i, g, WET);
      // höher als jeder See (steht darunter Wasser, ist es das einer Höhle) – außer mitten im See: Da liegt das Fremde eben einen Block hoch
      else if (f > SEA && (f > SEA + 2 || land.far[i] <= calm.far[i])) know(i, f, DRY);
    }
    const shore = yield* this.spread(near, i => state[i] === WET), dry = yield* this.spread(near, i => state[i] === DRY);
    const lakeside = i => state[i] === WET || (state[i] !== DRY && shore.from[i] >= 0 && shore.far[i] <= dry.far[i]);
    const tide = i => Math.max(state[i] === WET ? lake[i] : NONE, calm.from[i] >= 0 ? lake[calm.from[i]] : SEA);
    for (let i = 0; i < many; i++) {
      if (!near[i] || ground[i] === NONE || state[i]) continue;
      const wide = lakeside(i);
      if (!hurt(i)) height[i] = ground[i];
      else if (!base[i] && !(wide && flat[i] >= tide(i))) height[i] = flat[i];
      else if (wide && lake[i] > ground[i] && !this.taken(i, ground[i] + 1)) height[i] = ground[i];
      else open.push(i);
    }
    yield* this.rest();
    if (open.length) {
      const sure = yield* this.spread(near, i => height[i] > NONE);
      for (const i of open) height[i] = sure.from[i] >= 0 ? height[sure.from[i]] : ground[i];
      // Jede Lücke für sich (ein Haus neben dem anderen): Eine Fläche spannt sich wie eine Haut zwischen dem, was man kennt – je größer, desto öfter wird gezogen
      const waits = new Uint8Array(many), across = i => [i % wide ? i - 1 : -1, i % wide < wide - 1 ? i + 1 : -1, i - wide, i + wide];
      let work = 0;
      for (const i of open) waits[i] = 1;
      for (const first of open) {
        if (!waits[first]) continue;
        waits[first] = 0;
        const gap = [first];
        for (let k = 0; k < gap.length; k++) {
          for (const j of across(gap[k])) {
            if (j < 0 || j >= many || !waits[j]) continue;
            waits[j] = 0;
            gap.push(j);
          }
          if (++work % 100 === 0) yield* this.rest();
        }
        const rounds = Math.min(160, 20 + Math.round(Math.sqrt(gap.length) * 2));
        for (let round = 0; round < rounds; round++) {
          let moved = 0;
          for (const i of gap) {
            let sum = 0, n = 0;
            for (const j of across(i)) {
              if (j < 0 || j >= many || height[j] === NONE) continue;
              sum += height[j];
              n++;
            }
            if (!n) continue;
            let to = height[i] + (sum / n - height[i]) * 1.6;
            if (!this.cut && to < ground[i]) to = ground[i];
            moved = Math.max(moved, Math.abs(to - height[i]));
            height[i] = to;
            if (++work % 100 === 0) yield* this.rest();
          }
          if (moved < 0.02) break;
        }
      }
    }

    // ---- Was auf gesundem Boden wächst, je Bodenart (auch: nichts)
    const meadow = new Map(), seabed = [];
    for (let i = 0; i < many; i++) {
      if (!near[i] || !model(i)) continue;
      if (floor[i]) seabed.push(plants[i]);
      else {
        const list = meadow.get(ids[i]);
        if (list) list.push(plants[i]);
        else meadow.set(ids[i], [plants[i]]);
      }
      if (i % 400 === 399) yield* this.rest();
    }
    // (Wo Schnee liegt, liegt er überall: Kahl war es nur unter Dächern und Bäumen, und Gräser ragen selten heraus)
    for (const [id, list] of meadow) {
      const snow = list.filter(plant => plant?.[0].type.id === "minecraft:snow_layer");
      if (snow.length > list.length * 0.35) meadow.set(id, [...snow, ...list.filter((plant, k) => plant && k % 5 === 0 && !snow.includes(plant))]);
    }
    const sow = list => (list?.length ? list[Math.floor(Math.random() * list.length)] : undefined);

    // ---- Aufschreiben
    let healed = 0, lowest = 999, highest = NONE;
    for (let i = 0; i < many; i++) {
      if (high[i] === NONE || ground[i] === NONE) continue;
      const x = this.x0 + (i % wide), z = this.z0 + Math.floor(i / wide), g = ground[i], outside = hurt(i);
      let h = outside ? (this.cut && base[i] ? Math.round(height[i]) : Math.max(g, Math.round(height[i]))) : g;
      // Wasser darüber: wenn der See näher liegt als die Wiese. Am Ufer wird der Boden sonst nicht tiefer als er (es entstünden Pfützen im Gras)
      let level = !outside ? lake[i] : lakeside(i) ? tide(i) : NONE;
      const beside = outside && level === NONE && calm.from[i] >= 0 && calm.far[i] < 12 ? lake[calm.from[i]] : NONE, brink = beside <= SEA || calm.far[i] < 3;
      if (brink && beside > h + 2) level = beside;
      else if (brink && beside > h) h = beside;
      // (und ein Tümpel gleich daneben läuft nicht aus)
      if (outside && level === NONE) for (const j of [i % wide ? i - 1 : i, i % wide < wide - 1 ? i + 1 : i, i - wide, i + wide]) if (pond[j] && lake[j] > h && lake[j] < h + 5) h = lake[j];
      const flooded = level > h;
      const twin = flooded ? (calm.from[i] >= 0 ? calm.from[i] : land.from[i]) : land.from[i] >= 0 ? land.from[i] : calm.from[i];
      const { list, rock } = twin >= 0 ? this.layers(twin) : { list: [GRASS, DIRT, DIRT, DIRT], rock: y => (y < 0 ? "minecraft:deepslate" : "minecraft:stone") };
      const top = flooded && TURF.has(list[0]) ? DIRT : !flooded && twin >= 0 && floor[twin] && list[0] === DIRT ? GRASS : list[0];
      const fill = y => (y === h ? top : h - y < list.length ? list[h - y] : rock(y));
      const crust = flooded && twin >= 0 && floor[twin] && this.iced(twin) ? ICE : WATER;
      for (let y = Math.max(high[i] + 1, g, h); y >= Math.min(low[i], g, h); y--) {
        const alien = this.taken(i, y);
        if (y > h) {
          if (alien || y <= g || (this.taken(i, y - 1) && LOOSE.test(dimension.getBlock({ x, y, z })?.typeId ?? ""))) slate.run(x, z, y, y, y <= level ? (y === level ? crust : WATER) : AIR);
          // (ein Eingang, eine Kammer unter dem Wasserspiegel: läuft voll)
          else if (y <= level && !wet(dimension.getBlock({ x, y, z })) && !this.solid(x, y, z)) slate.run(x, z, y, y, y === level ? crust : WATER);
        } else if (alien) slate.run(x, z, y, y, fill(y));
        else if (y > g) {
          // eine Lücke unter der neuen Oberfläche; was jemand gebaut hat, bleibt, und tiefe Höhlen bleiben Höhlen
          if (base[i] && (this.rooms || h - y <= 8) && !this.solid(x, y, z)) slate.run(x, z, y, y, fill(y));
        } else if (this.rooms && y > low[i] && y < high[i] && !this.solid(x, y, z)) slate.run(x, z, y, y, fill(y));
        else if (outside && y === g) {
          if (g < h ? TURF.has(ids[i]) : ids[i] !== top && (TURF.has(top) || TURF.has(ids[i]) || ids[i] === DIRT)) slate.run(x, z, y, y, fill(y));
        }
        if (y <= g && y < low[i]) break;
      }
      // (über dem eigenen Boden bis zum Wasserspiegel: wo das Bauwerk trocken war, steht wieder Wasser)
      if (flooded) for (let y = Math.max(high[i], h) + 1; y <= level; y++) if (!wet(dimension.getBlock({ x, y, z })) && !this.solid(x, y, z)) slate.run(x, z, y, y, y === level ? crust : WATER);
      if (outside) {
        const plant = sow(flooded ? seabed : meadow.get(top));
        if (plant && (this.taken(i, h + 1) || h + 1 <= g || !this.solid(x, h + 1, z))) {
          if (!flooded) for (const [k, what] of plant.entries()) slate.run(x, z, h + 1 + k, h + 1 + k, what);
          else if (level > h + 1) slate.run(x, z, h + 1, h + 1, plant[0], true);
        }
        healed++;
        lowest = Math.min(lowest, h, g);
        highest = Math.max(highest, h, g, high[i]);
      }
      if (i % 6 === 0) yield* this.rest();
    }
    if (healed) yield* weed(slate, this.x0, lowest, this.z0, this.x1, highest + 3, this.z1);
    return healed;
  }

  /** Liegt auf dem Wasser dieser Säule Eis? */
  iced(i) {
    return this.lake[i] > NONE && this.dimension.getBlock({ x: this.x0 + (i % this.wide), y: this.lake[i], z: this.z0 + Math.floor(i / this.wide) })?.typeId === ICE;
  }
  /** Steht hier etwas Festes (oder ein Baum), das bleiben muss? */
  solid(x, y, z) {
    const block = this.dimension.getBlock({ x, y, z });
    return !block || (!block.isAir && !block.isLiquid && (isFirm(block) || TREE.test(block.typeId)));
  }
}
