// Bepflanzt eine Scholle der eigenen Welten: Bäume, Pilze, Felsen, Ruinen, Kristalle, Blumen, Tang, Korallen. Was in welcher Gegend wächst, steht in
// data/flora.js (aus den Biomen der Java-Mod, tools/kaw/flora.py); wo Land ist und wie hoch, weiß die Scholle selbst.
//
//   grow(realm, piece)      nach Boden, Wasser und Erzen (`adorn` am Ende); gibt nach jedem kleinen Schritt mit `yield` ab
//
// Große Formen kommen einzeln in die Welt, alles Kleine sammelt sich auf einer Schiefertafel (world/slate.js) und kommt am Ende je Chunk auf einmal.
// Dieselbe Scholle wird immer gleich bepflanzt (der Würfel hängt nur am Startwert der Welt und am Ort). Formen ragen höchstens 16 Blöcke über den Rand.
import { StructureMirrorAxis, StructureRotation, world } from "@minecraft/server";
import { FLORA, SHAPES, SOILS } from "../data/flora.js";
import { turn as breathe } from "../world/pace.js";
import { Dice, mix } from "../world/random.js";
import { Slate } from "../world/slate.js";
import { block, nearest, NONE, SIDE } from "./piece.js";
import { adorn } from "./settle.js";

const AIR = "minecraft:air", WATER = "minecraft:water";
const TURNS = [StructureRotation.None, StructureRotation.Rotate90, StructureRotation.Rotate180, StructureRotation.Rotate270];
const AROUND = [[1, 0], [-1, 0], [0, 1], [0, -1]], RING = [...AROUND, [0.7, 0.7], [-0.7, 0.7], [0.7, -0.7], [-0.7, -0.7]];
/** So viel Arbeit (in Schreib- und Lesezugriffen) liegt zwischen zwei Pausen: gut eine halbe Millisekunde. */
const BITE = 160;
/** Ein Block im Wasser kostet das Spiel so viel wie so viele an der Luft (er stößt das Wasser ringsum an) … */
const WET = 5;
/** Formen eines Chunks kommen zusammen, bis ihre Kästen so viele Blöcke fassen (rund vier Millisekunden; das meiste davon ist leer) */
const BULK = 9000;
/** … darum danach jedes Mal erst im nächsten Tick weiter: Je länger die Warteschlange des Wassers, desto teurer der nächste Block. */
const SOAK = 1;
const inside = (x, z) => x >= 0 && z >= 0 && x < SIDE && z < SIDE;
/** Was über den Rand hinausginge, wird hineingespiegelt: So wird es am Rand der Scholle nicht dünner. */
const fold = v => (v < 0 ? -v : v >= SIDE ? 2 * SIDE - 2 - v : v);
const hold = v => Math.max(0, Math.min(SIDE - 1, v));

/** Eine Säule im Wasser: einmal gemerkt, danach mit einem einzigen Aufruf gesetzt – das Wasser bleibt darin stehen. */
const columns = new Map();
function wetColumn(cells) {
  const key = cells.join();
  let made = columns.get(key);
  if (!made) {
    const id = `kaw:nass_${columns.size}`;
    world.structureManager.delete(id);
    made = world.structureManager.createEmpty(id, { x: 1, y: cells.length, z: 1 });
    cells.forEach((name, y) => made.setBlockPermutation({ x: 0, y, z: 0 }, block(name)));
    columns.set(key, made);
  }
  return made;
}

class Site {
  /** `only`: Nach einem Absturz wächst nur in diesen Chunks („cx,cz“) etwas, sie fehlen (settle.js: `examine`) – gewürfelt wird trotzdem alles, sonst stünde jeder Baum anderswo */
  constructor(realm, piece, only) {
    this.only = only;
    this.realm = realm;
    this.piece = piece;
    this.dimension = world.getDimension(realm.id);
    this.slate = new Slate(this.dimension);
    this.dice = new Dice(0xf10a, piece.X, piece.Z);
    this.big = [];
    /** Große Formen, die noch gesetzt werden wollen, je Chunk: [Vorlage, Ort, Drehung und Spiegelung, Größe] */
    this.waiting = Array.from({ length: 16 }, () => []);
    this.used = piece.layers.map(() => new Uint8Array(SIDE * SIDE));
    this.fits = new Map();
    this.work = 0;
  }

  /** Zählt die Arbeit; wahr, wenn eine Pause fällig ist. */
  tired(n = 1) {
    this.work += n;
    if (this.work < BITE) return false;
    this.work = 0;
    return true;
  }

  open = (x, z) => !this.only || this.only.has(`${(this.piece.X + x) >> 4},${(this.piece.Z + z) >> 4}`);
  top = (k, x, z) => this.piece.layers[k].top[hold(x) * SIDE + hold(z)];
  taken = (x, z) => inside(x, z) && this.piece.taken?.[x * SIDE + z] === 1;
  landAt = (i, k) => (this.piece.above !== undefined && k > 0 ? this.piece.above : this.piece.land[nearest(i)]);
  /** Wie viele Blöcke Wasser über dem Boden stehen (nur auf dem Grund, nicht auf schwebenden Inseln) */
  depth(i, k) {
    const { sea, dry } = this.realm, h = this.piece.layers[k].top[i];
    return k > 0 || sea === undefined || h >= sea || h === NONE || dry?.(this.piece, i) ? 0 : sea - h;
  }

  /** Steht hier schon ein Baum, ein Fels, eine Ruine darüber? */
  shaded = (x, z, k) => this.big.some(([a, b, c, , , , shade]) => c === k && shade && Math.hypot(a - x, b - z) < shade);

  /** Hält es auf diesem Boden? */
  suits(soil, k, i) {
    if (soil === undefined) return true;
    const skin = this.piece.layers[k].skin[i], key = soil * 256 + skin;
    let answer = this.fits.get(key);
    if (answer === undefined) {
      const { tags = [], names = [] } = SOILS[soil], ground = block(this.realm.skins[skin].top);
      answer = names.includes(ground.type.id) || tags.some(tag => ground.hasTag(tag));
      this.fits.set(key, answer);
    }
    return answer;
  }

  /** Die Stellen, an denen es diesmal wächst: { x, z, i, k, y } – y ist der erste Block über dem Boden (hängend: der erste unter der Insel). */
  *spots(e, land) {
    const { dice, piece } = this, { layers, floating, X, Z } = piece;
    for (let c = 0; c < 16; c++) {
      let times = Math.floor(e.n) + (dice.next() < e.n % 1 ? 1 : 0);
      if (e.every && !chosen(e.every, (X >> 4) + (c >> 2), (Z >> 4) + (c & 3))) times = 0;
      for (; times > 0; times--) {
        const x = (c >> 2) * 16 + dice.int(16), z = (c & 3) * 16 + dice.int(16), i = x * SIDE + z;
        if (this.taken(x, z)) continue;
        let here = [];
        for (let k = 0; k < layers.length; k++) if (layers[k].top[i] !== NONE && this.landAt(i, k) === land) here.push(k);
        if (e.side === "under") here = here.filter(k => k > 0 || floating);
        if (e.side === "free") {
          // schwebt frei zwischen den Lagen: gewürfelte Höhe, die Gegend zählt auch ohne Boden
          if (piece.land[nearest(i)] === land) yield { x, z, i, k: 0, y: dice.range(...e.high) };
          continue;
        }
        if (floating && here.length > 1) here = [here[dice.int(here.length)]];
        for (const k of here) yield { x, z, i, k, y: e.side === "under" ? layers[k].low[i] - 1 : layers[k].top[i] + 1 };
      }
    }
  }

  /** Merkt eine Form vor: gewürfelte Spielart, gedreht und gespiegelt; große in Scheiben. Gesetzt wird sie mit allen anderen ihres Chunks (`raise`). */
  stand(name, x, y, z, highest = 999, order = 0) {
    const { dice, piece } = this, all = SHAPES[name].forms, forms = highest < 999 ? all.filter(f => f[4] <= highest) : all;
    if (!forms.length) return false;
    const form = forms[dice.int(forms.length)], n = all.indexOf(form), [cx, cz, wide, long, , ...cuts] = form, turn = dice.int(4), flip = dice.int(2) === 1;
    // wo der Fuß in der gedrehten Vorlage liegt (erst gespiegelt, dann gedreht)
    let a = -cx, b = -cz;
    if (flip) b = long - 1 - b;
    [a, b] = turn === 1 ? [long - 1 - b, a] : turn === 2 ? [wide - 1 - a, long - 1 - b] : turn === 3 ? [b, wide - 1 - a] : [a, b];
    const options = { rotation: TURNS[turn], mirror: flip ? StructureMirrorAxis.X : StructureMirrorAxis.None }, corner = { x: piece.X + x - a, y, z: piece.Z + z - b };
    for (let k = 0; k < cuts.length; k++) {
      const tile = world.structureManager.get(`kaw:feature/${name}_${n}${cuts.length > 1 ? `_${k}` : ""}`);
      if (!tile) continue;
      const { x: east, y: high, z: south } = tile.size, [wide1, long1] = turn % 2 ? [south, east] : [east, south];
      let wanted = !this.only;
      for (let cx = 0; !wanted && cx < wide1 + 15; cx += 16) for (let cz = 0; !wanted && cz < long1 + 15; cz += 16) wanted = this.open(x - a + Math.min(cx, wide1 - 1), z - b + Math.min(cz, long1 - 1));
      if (!wanted) continue;
      this.waiting[(hold(x) >> 4) * 4 + (hold(z) >> 4)].push([tile, { x: corner.x, y: y + cuts[k], z: corner.z }, options, turn % 2 ? { x: south, y: high, z: east } : tile.size, order]);
    }
    return true;
  }

  /** Setzt die vorgemerkten Formen, Chunk für Chunk: Stehen drei Bäume beieinander, werden ihre Würfel nur einmal neu gezeichnet. */
  *raise() {
    const { realm: { sea }, dimension, piece } = this;
    for (const [chunk, list] of this.waiting.entries()) {
      // Kleines zuerst: Ragt es in einen Riesen hinein, bleibt der ganz
      list.sort((a, b) => a[4] - b[4]);
      for (let i = 0; i < list.length;) {
        const touched = new Set(), group = [];
        let wet = false;
        for (let bulk = 0; i < list.length && (!bulk || bulk < BULK); i++) {
          const [, { x, y, z }, , size] = list[i];
          const drowned = sea !== undefined && y <= sea;
          wet ||= drowned;
          bulk += size.x * size.y * size.z * (drowned ? WET : 1);
          for (let a = x >> 4; a <= x + size.x - 1 >> 4; a++) for (let b = y >> 4; b <= y + size.y - 1 >> 4; b++) for (let c = z >> 4; c <= z + size.z - 1 >> 4; c++) touched.add(`${a},${b},${c}`);
          group.push(list[i]);
        }
        yield* breathe(dimension, piece.X + (chunk >> 2) * 16 + 8, piece.Z + (chunk & 3) * 16 + 8, touched.size);
        for (const [tile, at, options] of group) world.structureManager.place(tile, dimension, at, options);
        // (nur wo wirklich Wasser angestoßen wurde: Auf trockenem Land kostete das je Scholle eine Sekunde)
        yield wet ? SOAK : undefined;
      }
      list.length = 0;
    }
  }

  /** Setzt einzelne Pflanzen, wenn dort noch nichts steht; `cells`: von unten nach oben. */
  plant(x, y, z, cells, wet) {
    const free = wet ? WATER : AIR;
    for (let h = 0; h < cells.length; h++) if (this.id(x, y + h, z) !== free) return false;
    cells.forEach((name, h) => this.set(x, y + h, z, name, wet));
    return true;
  }
  set(x, y, z, name, wet) {
    if (this.open(x, z)) this.slate.run(this.piece.X + x, this.piece.Z + z, y, y, block(name), wet);
  }
  id(x, y, z) {
    return this.slate.block({ x: this.piece.X + x, y, z: this.piece.Z + z })?.typeId;
  }
}

/** Seltenes in einem Raster aus `spacing` Chunks: Trifft das Los diesen Chunk? (SpacedPlacement in Java) */
function chosen([spacing, separation, salt], cx, cz) {
  const gx = Math.floor(cx / spacing), gz = Math.floor(cz / spacing), room = spacing - separation, lot = mix(salt, gx, gz);
  return cx - gx * spacing === lot % room && cz - gz * spacing === (lot >>> 12) % room;
}
/** −r … r, zur Mitte hin öfter */
const bell = (dice, r) => dice.int(r + 1) - dice.int(r + 1);
/** Eine Glocke wie bei den Beeten am Meeresgrund */
const hill = (dice, r) => Math.round((dice.next() + dice.next() + dice.next() - 1.5) * r * 0.8);
/** [[Gewicht, …Blöcke], …] -> Blöcke */
function draw(dice, list) {
  let roll = dice.next() * list.reduce((sum, [w]) => sum + w, 0);
  const found = list.find(([w]) => (roll -= w) < 0) ?? list[0];
  return found.slice(1);
}

const WORK = {
  /** Alles, was es als Vorlage gibt */
  *shape(site, e, land) {
    const { foot, reach, deep, forms, room = foot } = SHAPES[e.of], { layers } = site.piece, sea = site.realm.sea, wide = Math.max(1, foot);
    for (const p of site.spots(e, land)) {
      const { x, z, i, k } = p;
      let { y } = p, highest = 999;
      if (site.tired(4)) yield;
      if (e.side === "free") {
        if (!floats(site, x, y, z, reach)) continue;
      } else if (e.side === "under") {
        if (layers[k].top[i] - layers[k].low[i] < 2) continue;
      } else {
        const depth = site.depth(i, k);
        if (depth > (e.wet ?? 0) || !site.suits(e.soil, k, i)) continue;
        if (e.fit && (highest = depth - 1) < 3) continue;
        if (e.side === "sea") {
          if (depth < 4) continue;
          y = sea - 19;
        } else {
          // der Boden rund um den Fuß: nichts hängt in der Luft, nichts steckt im Hang
          let least = y - 1, most = y - 1, gap = false;
          for (const [a, b] of RING) {
            const t = site.top(k, x + Math.round(a * wide), z + Math.round(b * wide));
            if (t === NONE) gap = true;
            least = Math.min(least, t);
            most = Math.max(most, t);
          }
          if (gap || most > y + (foot > 3 ? 1 : 2)) continue;
          if (e.sink && y - 1 - least > deep) {
            if (y - 1 - least > 5) continue;
            y = least + 1 + Math.min(deep, 1);
          } else if (y - 1 - least > deep + 1) continue;
          if (!headroom(site, x, y, z, k, forms)) continue;
        }
      }
      if (crowded(site, x, z, k, room, reach)) continue;
      if (site.stand(e.of, x, y, z, highest, e.o)) site.big.push([x, z, k, room, reach, false, SHAPES[e.of].shade]);
    }
  },

  /** Grüppchen von Blumen, Gras und Kristallen */
  *patch(site, e, land) {
    const { dice, piece } = site;
    for (const p of site.spots(e, land)) {
      if (e.sky && site.shaded(p.x, p.z, p.k)) continue;
      for (let t = 0; t < e.m; t++) {
        const x = fold(p.x + bell(dice, e.r)), z = fold(p.z + bell(dice, e.r)), i = x * SIDE + z, top = piece.layers[p.k].top[i];
        if (site.tired(3)) yield;
        if (top === NONE || site.used[p.k][i] || site.taken(x, z)) continue;
        const depth = site.depth(i, p.k);
        if (e.where === "lily") {
          if (depth < 1) continue;
          site.used[p.k][i] = 1;
          site.plant(x, site.realm.sea + 1, z, draw(dice, e.of));
        } else if (depth === 0 && dice.next() * 3 < 3 - Math.abs(top + 1 - p.y) && site.suits(e.soil, p.k, i)) {      // (die gewürfelte Höhe: je steiler, desto seltener trifft sie)
          site.used[p.k][i] = 1;
          site.plant(x, top + 1, z, draw(dice, e.of));
        }
      }
    }
  },

  /** Beete am Meeresgrund: Seegras, Korallen, Anemonen, Leuchtalgen, Muscheln */
  *bed(site, e, land) {
    const { dice, piece } = site;
    for (const p of site.spots(e, land)) {
      // (Anemonen: je Beet nur eine der ersten vier Farben)
      const of = e.one ? [e.of[dice.int(e.one)], ...e.of.slice(e.one)] : e.of;
      for (let t = 0; t < e.m; t++) {
        const x = fold(p.x + hill(dice, e.r)), z = fold(p.z + hill(dice, e.r)), i = x * SIDE + z;
        if (site.tired(WET + 2)) yield SOAK;
        if (!inside(x, z) || site.used[p.k][i] || site.taken(x, z)) continue;
        const cells = draw(dice, of), depth = site.depth(i, p.k);
        if (depth < Math.max(e.deep, cells.length + 1)) continue;
        site.used[p.k][i] = 1;
        site.plant(x, piece.layers[p.k].top[i] + 1, z, cells, true);
      }
    }
  },

  /** Tang vom Grund bis knapp unter die Oberfläche, in der Mitte des Waldes dichter */
  *kelp(site, e, land) {
    const { dice, piece } = site;
    for (const p of site.spots(e, land)) {
      for (let t = 0; t < e.m; t++) {
        const x = fold(p.x + hill(dice, e.r)), z = fold(p.z + hill(dice, e.r)), i = x * SIDE + z;
        if (!inside(x, z) || site.used[p.k][i] || site.taken(x, z)) continue;
        const giant = dice.next() < e.giant, high = Math.min(60, site.depth(i, p.k) - (giant ? 2 + dice.int(2) : 3 + dice.int(5)));
        if (high < 2) continue;
        site.used[p.k][i] = 1;
        const [stem, tip] = giant ? ["kingdomsatwar:giant_kelp_plant", "kingdomsatwar:giant_kelp|kaw:age=6"] : ["minecraft:kelp|kelp_age=15", "minecraft:kelp|kelp_age=15"];
        const y = piece.layers[p.k].top[i] + 1, at = { x: piece.X + x, y, z: piece.Z + z };
        // (unten frei heißt: hier steht kein Baum und kein Fels; ganz oben schaut es noch einmal nach Kronen)
        if (!site.open(x, z) || site.id(x, y, z) !== WATER || site.id(x, y + high - 1, z) !== WATER) continue;
        world.structureManager.place(wetColumn([...Array(high - 1).fill(stem), tip]), site.dimension, at, { waterlogged: true });
        if (site.tired(high * WET)) yield SOAK;
      }
    }
  },

  /** Schilf im knietiefen Wasser und am Ufer; Zuckerrohr nur am Ufer */
  *reeds(site, e, land) {
    const { dice, piece, realm } = site;
    for (const p of site.spots(e, land)) {
      if (p.k > 0) continue;
      for (let t = 0; t < e.m; t++) {
        const x = fold(p.x + dice.int(15) - 7), z = fold(p.z + dice.int(15) - 7), i = x * SIDE + z, depth = site.depth(i, 0), top = piece.layers[0].top[i];
        if (site.tired(3)) yield;
        if (depth > 1 || site.used[0][i] || site.taken(x, z) || !site.suits(e.soil, 0, i)) continue;
        if (e.stack) {
          if (depth || top !== realm.sea || !AROUND.some(([a, b]) => inside(x + a, z + b) && site.depth((x + a) * SIDE + z + b, 0) > 0)) continue;
          site.used[0][i] = 1;
          site.plant(x, top + 1, z, Array(1 + dice.int(e.stack)).fill(e.of[0]));
          continue;
        }
        if (!depth && (top > realm.sea + 1 || !AROUND.some(([a, b]) => inside(x + a, z + b) && site.depth((x + a) * SIDE + z + b, 0) > 0))) continue;
        site.used[0][i] = 1;
        if (!depth) site.plant(x, top + 1, z, e.of);
        else if (site.id(x, top + 1, z) === WATER && site.id(x, top + 2, z) === AIR) {
          site.set(x, top + 1, z, e.of[0], true);
          site.set(x, top + 2, z, e.of[1]);
        }
      }
    }
  },

  /** Hexenring: Laternenpilze im Kreis, innen Moos und Mondglocken, manchmal ein Feenstein in der Mitte */
  *ring(site, e, land) {
    const { dice } = site, [moss, lantern, bellflower, base, stone] = e.of;
    for (const { x, z, i, k, y } of site.spots(e, land)) {
      const radius = 3 + dice.next() * 2.2, wide = Math.ceil(radius) + 1;
      if (!inside(x - wide, z - wide) || !inside(x + wide, z + wide) || site.depth(i, k) || !site.suits(e.soil, k, i)) continue;
      if (RING.some(([a, b]) => Math.abs(site.top(k, x + Math.round(a * wide), z + Math.round(b * wide)) + 1 - y) > 2) || crowded(site, x, z, k, wide, wide)) continue;
      site.big.push([x, z, k, wide, wide]);
      for (let a = -wide; a <= wide; a++) {
        for (let b = -wide; b <= wide; b++) {
          const d = Math.hypot(a, b), j = (x + a) * SIDE + z + b, top = site.top(k, x + a, z + b);
          if (d > radius + 0.6 || Math.abs(top + 1 - y) > 2 || site.depth(j, k) || site.taken(x + a, z + b)) continue;
          site.used[k][j] = 1;
          if (site.tired(2)) yield;
          if (Math.abs(d - radius) < 0.55) {
            if (dice.next() < 0.88) site.plant(x + a, top + 1, z + b, [lantern]);
          } else if (d < radius - 0.6) {
            site.set(x + a, top, z + b, moss);
            if (d > 1.3 && dice.next() < 0.12) site.plant(x + a, top + 1, z + b, [bellflower]);
          }
        }
      }
      if (dice.next() < 0.4) site.plant(x, y, z, [base, stone]);
    }
  },

  /** Dornendickicht: eine gewundene Hecke, ringsum Ranken */
  *thicket(site, e, land) {
    const { dice } = site, [hedge, briar] = e.of;
    for (const p of site.spots(e, land)) {
      if (site.depth(p.i, p.k) || !site.suits(e.soil, p.k, p.i)) continue;
      let turn = dice.next() * Math.PI * 2, u = p.x + 0.5, w = p.z + 0.5;
      const put = (x, z, cells, reach) => {
        x = Math.floor(x);
        z = Math.floor(z);
        if (!inside(x, z) || site.taken(x, z)) return;
        const i = x * SIDE + z, top = site.piece.layers[p.k].top[i];
        if (top === NONE || Math.abs(top + 1 - p.y) > reach || site.depth(i, p.k) || site.used[p.k][i] || !site.suits(e.soil, p.k, i)) return;
        site.used[p.k][i] = 1;
        site.plant(x, top + 1, z, cells);
      };
      for (let s = 6 + dice.int(8); s > 0; s--) {
        turn += (dice.next() - 0.5) * 0.9;
        u += Math.cos(turn);
        w += Math.sin(turn);
        for (let side = dice.int(3) === 0 ? 2 : 1; side > 0; side--) put(u - (side - 1) * Math.sin(turn), w + (side - 1) * Math.cos(turn), Array(1 + (dice.next() < 0.55 ? 1 : 0) + (dice.next() < 0.12 ? 1 : 0)).fill(hedge), 4);
        if (site.tired(8)) yield;
      }
      for (let n = 0; n < 8; n++) put(p.x + dice.int(11) - 5, p.z + dice.int(11) - 5, [briar], 3);
      if (site.tired(16)) yield;
    }
  },

  /** Ranken: unter Baumkronen oder unter schwebenden Inseln, unten die leuchtende Spitze */
  *vines(site, e, land) {
    const { dice, piece, dimension } = site, [stem, tip] = e.of;
    const hang = (x, y, z, room) => {
      const long = Math.min(room, 2 + dice.int(Math.max(1, e.long - 1)));
      for (let n = 0; n < long; n++) site.set(x, y - n, z, n === long - 1 ? tip : stem);
      return long;
    };
    for (const p of site.spots(e, land)) {
      for (let t = 0; t < e.m; t++) {
        const x = p.x + dice.int(9) - 4, z = p.z + dice.int(9) - 4;
        if (site.tired(4)) yield;
        if (!inside(x, z) || site.taken(x, z)) continue;
        const layer = piece.layers[p.k], i = x * SIDE + z;
        if (layer.top[i] === NONE) continue;
        if (e.side === "under") {
          if (layer.top[i] - layer.low[i] > 1 && site.id(x, layer.low[i] - 1, z) === AIR) site.tired(hang(x, layer.low[i] - 1, z, e.long));
          continue;
        }
        // vom Boden aus nach oben: das erste Laub (höchstens 16 Blöcke hoch)
        const from = Math.max(layer.top[i], site.depth(i, p.k) ? site.realm.sea : NONE) + 1;
        const roof = dimension.getBlockAbove({ x: piece.X + x, y: from, z: piece.Z + z }, { maxDistance: 16 });
        if (!roof || !roof.typeId.endsWith("leaves") || roof.y - from < 4) continue;
        if (site.id(x, roof.y - 1, z) === AIR) site.tired(hang(x, roof.y - 1, z, roof.y - from - 2));
      }
    }
  },

  /** Nachtkristalle an den Wänden und auf dem Grund der Abgründe */
  *crystals(site, e, land) {
    const { dice, piece } = site, { top, skin } = piece.layers[0], [crystal, cluster] = e.of, rock = site.realm.skins.map(s => e.on.includes(s.rock)), bare = site.realm.skins.map(s => e.on.includes(s.top));
    for (let i = 0; i < top.length; i++) {
      if ((i & 511) === 511) yield;
      const h = top[i], x = i >> 6, z = i & 63;
      if (h >= e.to || h === NONE || site.landAt(i, 0) !== land || site.depth(i, 0) || site.taken(x, z)) continue;
      if (bare[skin[i]] && !site.used[0][i] && dice.next() < e.share) {
        site.used[0][i] = 1;
        if (site.id(x, h + 1, z) !== AIR) continue;
        if (dice.int(5)) site.set(x, h + 1, z, cluster);
        else {
          const high = 2 + dice.int(4);
          for (let n = 1; n <= high; n++) site.set(x, h + n, z, crystal);
          site.set(x, h + high + 1, z, cluster);
          for (const [a, b] of AROUND) {
            if (dice.int(3) || !inside(x + a, z + b) || site.top(0, x + a, z + b) !== h) continue;
            site.used[0][i + a * SIDE + b] = 1;
            site.set(x + a, h + 1, z + b, crystal);
          }
        }
      }
      // die Wand daneben: vom eigenen Boden bis unter die Erde des höheren Nachbarn
      for (const [a, b] of AROUND) {
        if (!inside(x + a, z + b)) continue;
        const j = i + a * SIDE + b, up = Math.min(e.to, top[j] - 4);
        if (up - h < 2 || !rock[skin[j]]) continue;
        for (let n = (up - h) * e.share * 0.6; n > 0; n--) {
          if (dice.next() >= n) continue;
          let u = x, w = z, y = h + 1 + dice.int(up - h);
          for (let s = 1 + dice.int(3); s > 0; s--) {
            if (!inside(u, w) || site.top(0, u, w) >= y || site.id(u, y, w) !== AIR) break;
            site.set(u, y, w, crystal);
            u -= a;
            w -= b;
            if (dice.int(2)) y++;
          }
          if (site.tired(8)) yield;
        }
      }
    }
  },

  /** Weltennaht: eine glühende Ader an der Oberfläche, darunter manchmal Chronit (geronnene Zeit) */
  *vein(site, e, land) {
    const { dice, piece } = site, [seam, ore] = e.of;
    for (const p of site.spots(e, land)) {
      const { top, low } = piece.layers[p.k];
      let { x, z } = p, way = dice.int(4);
      for (let n = 6 + dice.int(12), last = top[p.i]; n > 0; n--) {
        const i = x * SIDE + z;
        if (!inside(x, z) || top[i] === NONE || Math.abs(top[i] - last) > 1 || site.taken(x, z)) break;
        last = top[i];
        site.set(x, last, z, seam);
        if (dice.next() < 0.14 && low[i] < last) site.set(x, last - 1, z, ore);
        if (site.tired(2)) yield;
        if (dice.int(3) === 0) way = (way + (dice.int(2) ? 1 : 3)) % 4;
        const [a, b] = [[1, 0], [0, 1], [-1, 0], [0, -1]][way];
        x += a;
        z += b;
      }
    }
  },

  /** Felsbrücke über einen Abgrund: ein flacher Bogen von Kante zu Kante, oben Gras, darunter hängen Ranken */
  *bridge(site, e) {
    const { dice, piece } = site, { top } = piece.layers[0], [grass, stone, dark, stem, tip] = e.of, at = (x, z) => (inside(x, z) ? top[x * SIDE + z] : NONE);
    for (let c = 0; c < 16; c++) {
      if (dice.next() >= e.n) continue;
      const cx = (c >> 2) * 16 + 8, cz = (c & 3) * 16 + 8, floor = at(cx, cz), angle = dice.next() * Math.PI, dx = Math.cos(angle), dz = Math.sin(angle);
      const edge = way => {
        for (let s = 5; s <= 20; s++) {
          const h = at(Math.round(cx + dx * s * way), Math.round(cz + dz * s * way));
          if (h === NONE) return undefined;
          if (h >= floor + 10) return [s, h];
        }
        return undefined;
      };
      const [a, b] = [edge(-1), edge(1)];
      if (!a || !b || Math.abs(a[1] - b[1]) > 8 || a[0] + b[0] < 12 || site.big.some(g => g[5] && Math.hypot(g[0] - cx, g[1] - cz) < 22)) continue;
      const from = -(a[0] + 2), long = a[0] + b[0] + 4, width = 1.7 + dice.next() * 0.9, seen = new Set();
      site.big.push([cx, cz, 0, 3, 3, true]);
      for (let s = 0; s <= long * 2; s++) {
        const t = s / (long * 2), arch = Math.sin(Math.PI * t), roof = a[1] - 2 + (b[1] - a[1]) * t + 2.2 * arch, thick = 2.2 + 2 * (1 - arch);
        for (let w = -width - 0.6; w <= width + 0.6; w += 0.5) {
          const rim = 1 - (w * w) / (width + 0.6) ** 2, x = Math.floor(cx + 0.5 + dx * (from + long * t) - dz * w), z = Math.floor(cz + 0.5 + dz * (from + long * t) + dx * w), key = x * SIDE + z;
          if (rim <= 0 || !inside(x, z) || seen.has(key) || site.taken(x, z)) continue;
          seen.add(key);
          const high = Math.floor(roof - (1 - rim) * 1.2), deep = Math.floor(roof - thick * Math.sqrt(rim));
          for (let y = Math.max(deep, at(x, z) + 1); y <= high; y++) site.set(x, y, z, y === high ? (dice.next() < 0.75 ? grass : stone) : y <= deep + 1 ? dark : stone);
          if (high > at(x, z)) site.used[0][key] = 1;
          if (arch > 0.5 && dice.next() < 0.06 && deep - at(x, z) > 9) for (let n = 1, l = 2 + dice.int(5); n <= l; n++) site.set(x, deep - n, z, n === l ? tip : stem);
          if (site.tired(6)) yield;
        }
      }
    }
  },
};

/** Ist über dem Fuß genug Platz bis zur nächsten Lage? */
function headroom({ piece: { layers } }, x, y, z, k, forms) {
  if (layers.length === 1) return true;
  const i = x * SIDE + z, high = Math.max(...forms.map(f => f[4]));
  return layers.every((l, n) => n === k || l.top[i] === NONE || l.top[i] < y || l.low[i] > y + high + 1);
}
/** Schwebt es wirklich frei? (Mitte und Rand; ein wenig darf es sich verkeilen) */
function floats({ piece: { layers } }, x, y, z, reach) {
  for (const [a, b, r] of [[0, 0, reach + 1], ...RING.map(([a, b]) => [a, b, reach * 0.6])]) {
    const i = hold(x + Math.round(a * reach * 0.8)) * SIDE + hold(z + Math.round(b * reach * 0.8));
    for (const l of layers) if (l.top[i] !== NONE && l.top[i] > y - r && l.low[i] < y + r) return false;
  }
  return true;
}
/** Steht zu nah etwas Großes, oder kommt hier ein Bauwerk hin? */
function crowded(site, x, z, k, foot, reach) {
  for (const [a, b, c, f, r] of site.big) if (c === k && Math.hypot(a - x, b - z) < Math.max(foot + f + 1.5, 0.3 * Math.max(reach, r) + 1)) return true;
  if (!site.piece.taken) return false;
  return RING.some(([a, b]) => [0.5, 1].some(s => site.taken(Math.round(x + a * reach * s), Math.round(z + b * reach * s))));
}

export function* grow(realm, piece, only) {
  if (!piece.layers.length) return true;
  const site = new Site(realm, piece, only), present = new Set(piece.land), tasks = [];
  if (piece.above !== undefined && piece.layers.length > 1) present.add(piece.above);
  for (const land of present) for (const entry of FLORA[realm.lands[land]] ?? []) tasks.push([entry, land]);
  // über die ganze Scholle: erst, was den Boden ändert, dann Großes, dann Kleines. Unter den Formen suchen sich die Riesen ihren Platz zuerst (sonst ist er längst vergeben: In den
  // Glimmerwäldern stand kein einziger); gesetzt werden sie zuletzt (`raise`).
  const turnOf = ({ k, o }) => (k === "shape" && o >= 10 ? 80 - o : o);
  tasks.sort((a, b) => turnOf(a[0]) - turnOf(b[0]));
  // (fehlt kein Chunk von ihr, sondern einer nebenan, zählt nur, was dort hineinragt: die Formen. Was danach käme, bliebe in der Scholle – und sie ist jetzt nicht ganz geladen)
  if (only && !Array.from({ length: 16 }, (_, c) => site.open((c >> 2) * 16, (c & 3) * 16)).includes(true)) tasks.length = tasks.findLastIndex(([entry]) => entry.k === "shape") + 1;
  // frisch eingelassenes Wasser muss sich erst setzen
  if (site.realm.sea !== undefined && piece.layers[0].top.some((t, i) => site.depth(i, 0) > 0)) yield 10;
  for (const [entry, land] of tasks) {
    // was unter die Formen gehört (Felsbrücken, Adern), muss vor ihnen da sein
    if (entry.k === "shape") yield* site.slate.carve();
    else yield* site.raise();
    yield* WORK[entry.k](site, entry, land);
    yield;
  }
  yield* site.raise();
  yield* site.slate.carve();
  return true;
}

adorn("Bewuchs", grow, true);
