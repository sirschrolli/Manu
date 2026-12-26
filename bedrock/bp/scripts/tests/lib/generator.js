// Prüft, was der Weltgenerator von unseren Bauwerken wirklich in die Welt setzt: Steht dort, was grid.js vorhergesagt hat? Meldet sich der Anker? Stimmt jeder
// Block mit der Vorlage überein, auch gedreht? Sitzt der Boden auf der Höhe des Landes, und schließt der Keller an?
//
//   survey("Generator 1", "land", kinds => kinds.slice(0, 20))        // tests/lang/generator_1.js …
import { BlockVolume, system, world } from "@minecraft/server";
import { emit } from "../../core/bus.js";
import { biomeOf, tempo } from "../../world/climate.js";
import { PIECES } from "../../world/generated/pieces.js";
import { PUZZLE } from "../../world/generated/puzzle.js";
import { SITES } from "../../world/generated/sites.js";
import { foretell } from "../../world/grid.js";
import { withLoaded } from "../../world/load.js";
import { cellPlaces, spin } from "../../world/places.js";
import { work } from "../../world/pace.js";
import { probe } from "./probe.js";

const say = text => console.warn(`[KAW] MESS ${text}`), SOFT = /leaves|_log$|_wood$|vine|short_grass|tall_grass|fern|flower|bush|snow_layer|mushroom|bamboo|cactus|reeds|sapling|dandelion|poppy|orchid|tulip|bluet|daisy|allium|lilac|peony|petals|propagule|roots|azalea|cobweb|kingdomsatwar:/;
const ROCK = /:(?:stone|andesite|diorite|granite|tuff|deepslate|gravel|dirt|sandstone|mossy_cobblestone|cobblestone)$/, VEIN = /_ore$|:(?:granite|andesite|diorite|tuff|gravel|dirt|clay|deepslate|calcite|smooth_basalt|sand)$/;

/** Die Felder um (mx, mz), das nächste zuerst */
function* ring(mx, mz, far) {
  for (let r = 0; r <= far; r++) for (let i = -r; i <= r; i++) for (let j = -r; j <= r; j++) if (Math.max(Math.abs(i), Math.abs(j)) === r) yield [mx + i, mz + j];
}
/** Zu jedem Los (Art und Bauart) die nächsten Felder, in denen der Generator es setzt */
function* locate(dimension, layer, lots, each, [mx, mz], far) {
  const found = new Map(lots.map(lot => [lot, []]));
  let open = lots.length * each, n = 0;
  for (const [cx, cz] of ring(mx, mz, far)) {
    const told = yield* foretell(dimension, layer, cx, cz), list = told && found.get(told.lot);
    n++;
    if (list && list.length < each && !list.some(t => t.variant === told.variant)) {
      list.push({ cx, cz, ...told });
      if (--open === 0) break;
    }
    yield;
  }
  say(`${layer}: ${n} Felder durchgerechnet`);
  return found;
}

/** Wie ein Zustand nach q Vierteldrehungen im Uhrzeigersinn aussehen muss */
const RING = ["north", "east", "south", "west"], turnName = (v, q) => (RING.includes(v) ? RING[(RING.indexOf(v) + q) % 4] : v);
const FACES = [2, 5, 3, 4], STAIRS = [3, 0, 2, 1], turnIn = (list, v, q) => (list.includes(v) ? list[(list.indexOf(v) + q) % 4] : v);
const TURNS = { "minecraft:cardinal_direction": turnName, "minecraft:facing_direction": turnName, torch_facing_direction: (v, q) => turnName(v, q), facing_direction: (v, q) => turnIn(FACES, v, q),
  weirdo_direction: (v, q) => turnIn(STAIRS, v, q), ground_sign_direction: (v, q) => (v + 4 * q) % 16, pillar_axis: (v, q) => (q % 2 ? { x: "z", z: "x", y: "y" }[v] : v), "minecraft:block_face": turnName };
/** Welche Richtungen nach dem Drehen falsch stehen: Block und Zustand */
function* askew(want, is, q) {
  const wanted = want.getAllStates(), found = is.getAllStates();
  for (const [state, turn] of Object.entries(TURNS)) if (wanted[state] !== undefined && turn(wanted[state], q) !== found[state]) yield `${want.type.id.split(":")[1]}.${state.split(":").pop()} ${wanted[state]}+${q}=${found[state]}`;
}

/** Die Stücke einer Vorlage: [{ structure, a, c }] – a, c: ihre Ecke im Ganzen */
const pieces = name => {
  const corners = PIECES[name.split("/").pop()] ?? [0, 0], out = [];
  for (let i = 0; i < corners.length; i += 2) out.push({ structure: world.structureManager.get(i ? `${name}_t${i / 2}` : name), a: corners[i], c: corners[i + 1] });
  return out;
};
/** Vergleicht eine Vorlage mit der Welt; `origin`: Weltort und Versatz des Blocks 0,0,0 der Vorlage */
export function* compare(dimension, name, origin, q) {
  const wrong = new Map();
  let all = 0, bad = 0, states = 0, trees = 0, veins = 0, missing = 0;
  const tilted = new Map(), special = new Map(), roots = new Map(), chests = [];
  for (const { structure, a: cornerX, c: cornerZ } of pieces(name)) for (let y = 0; y < structure.size.y; y++) {
    for (let x = 0; x < structure.size.x; x++) {
      for (let z = 0; z < structure.size.z; z++) {
        const want = structure.getBlockPermutation({ x, y, z });
        if (!want || /:(?:jigsaw|site_anchor|site_hush)$/.test(want.type.id)) continue;
        const [a, c] = spin(origin.a + cornerX + x, origin.c + cornerZ + z, q), at = { x: origin.x + a, y: origin.y + origin.b + y, z: origin.z + c };
        const is = dimension.getBlock(at);
        if (!is) {
          missing++;
          continue;
        }
        all++;
        if (/frame$|banner|_sign$|skull|_head$|chest|barrel|_bed$|bed$/.test(want.type.id)) {
          const key = want.type.id.replace("minecraft:", ""), sum = special.get(key) ?? [0, 0];
          sum[is.typeId === want.type.id ? 0 : 1]++;
          special.set(key, sum);
        }
        if (/:(?:trapped_)?chest$|:barrel$/.test(is.typeId)) chests.push(at);
        if (is.typeId === want.type.id) {
          for (const wrongWay of askew(want, is.permutation, q)) tilted.set(wrongWay, (tilted.get(wrongWay) ?? 0) + 1);
          if (!q && JSON.stringify(is.permutation.getAllStates()) !== JSON.stringify(want.getAllStates())) states++;
          continue;
        }
        // (Adern und Linsen aus Kies, Granit und Erz ziehen sich auch durch unseren Fels: So soll es sein)
        // (und im Tiefen Dunkel überwächst der Sculk auch Ziegel, wie in Java)
        if ((ROCK.test(want.type.id) && VEIN.test(is.typeId)) || /:sculk(?:_vein)?$/.test(is.typeId)) {
          veins++;
          continue;
        }
        // (und in kaltem Land schneit es hinein, und das Wasser friert)
        if ((want.type.id === "minecraft:air" && is.typeId === "minecraft:snow_layer") || (/:(?:flowing_)?water$/.test(want.type.id) && is.typeId === "minecraft:ice")) {
          trees++;
          continue;
        }
        if (want.type.id === "minecraft:air" && SOFT.test(is.typeId)) trees++;
        // wo steht dieser Baum? Der unterste Stamm: was die Vorlage dort und darunter hat
        if (/_log$/.test(is.typeId) && want.type.id !== is.typeId) {
          let low = y;
          while (low > 0 && /_log$/.test(dimension.getBlock({ ...at, y: at.y - (y - low) - 1 })?.typeId ?? "")) low--;
          const planned = [low, low - 1].map(l => (l < 0 ? "tiefer" : structure.getBlockPermutation({ x, y: l, z })?.type.id.split(":")[1] ?? "leer")).join(" auf "), key = `${planned} (Welt: ${dimension.getBlock({ ...at, y: at.y - (y - low) - 1 })?.typeId.split(":")[1]})`;
          roots.set(key, (roots.get(key) ?? 0) + 1);
        }
        bad++;
        const key = `${want.type.id.replace("minecraft:", "")}>${is.typeId.replace("minecraft:", "")}`;
        wrong.set(key, (wrong.get(key) ?? 0) + 1);
      }
      if (x % 4 === 3) yield;
    }
  }
  const top = [...wrong].sort((a, b) => b[1] - a[1]).slice(0, 5).map(([k, n]) => `${k} ${n}`).join(", ");
  const list = map => [...map].sort((a, b) => b[1] - a[1]).slice(0, 6).map(([k, n]) => `${k} ${n}`).join(", ");
  return { all, bad, states, trees, veins, missing, top, chests, roots: list(roots), tilted: list(tilted), special: [...special].map(([k, [good, gone]]) => `${k} ${good}${gone ? ` (${gone} FEHLEN)` : ""}`).join(", ") };
}
/** Zerschlägt Truhen, bis Beute herausfällt (manche Fässer sind nur Zierde; ein Probenspieler öffnet nach der ersten keine weitere): Wie viele Stapel lagen darin? */
async function spill(dimension, chests, wait) {
  let tried;
  // (Truhen zuerst: Fässer stehen oft nur zur Zierde da)
  const wood = at => (/chest$/.test(dimension.getBlock(at)?.typeId ?? "") ? 0 : 1);
  for (const { x, y, z } of chests.slice().sort((a, b) => wood(a) - wood(b)).slice(0, 8)) {
    dimension.runCommand(`setblock ${x} ${y} ${z} air destroy`);
    await wait(3);
    const found = dimension.getEntities({ type: "minecraft:item", location: { x: x + 0.5, y: y + 0.5, z: z + 0.5 }, maxDistance: 3 }).filter(item => !/chest$|barrel$/.test(item.getComponent("minecraft:item")?.itemStack.typeId ?? ""));
    if (found.length) return found.length;
    tried = 0;
  }
  return tried;
}
/** Der feste Boden bei x, z: ohne Bäume und Pflanzen */
function solid(dimension, x, z, from) {
  let block = dimension.getTopmostBlock({ x, z }, from);
  for (let i = 0; block && i < 40 && SOFT.test(block.typeId); i++) block = dimension.getTopmostBlock({ x, z }, block.y - 1);
  return block;
}
/** Wie hoch das Land rings um den Kasten gegen den Boden des Bauwerks liegt, `out` Blöcke außerhalb */
function* edge(dimension, box, floor, out) {
  const list = [];
  let wet = 0;
  const look = (x, z) => {
    const b = solid(dimension, x, z, Math.min(floor + 60, 310));
    if (!b) return;
    if (/water|kelp|seagrass|ice/.test(b.typeId)) wet++;
    list.push(b.y - floor);
  };
  for (let x = box.x0 - out; x <= box.x1 + out; x += 5) for (const z of [box.z0 - out, box.z1 + out]) look(x, z);
  yield;
  for (let z = box.z0 - out; z <= box.z1 + out; z += 5) for (const x of [box.x0 - out, box.x1 + out]) look(x, z);
  yield;
  list.sort((a, b) => a - b);
  return `${out}: ${list[0]}/${list[list.length >> 1]}/${list[list.length - 1]}${wet ? ` (nass ${wet}/${list.length})` : ""}`;
}

/** Wo sitzt der Anker in einer Vorlage? [x, y, z] */
function* anchorIn(name) {
  for (const { structure, a, c } of pieces(name)) {
    const { x: sx, y: sy, z: sz } = structure.size;
    for (let y = 0; y < sy; y++) for (let x = 0; x < sx; x++) {
      for (let z = 0; z < sz; z++) if (structure.getBlockPermutation({ x, y, z })?.type.id === "kingdomsatwar:site_anchor") return [a + x, y, c + z];
      if (x % 16 === 15) yield;
    }
  }
  return undefined;
}

/** So gut stimmt eine Vorlage mit der Welt überein, in Worten */
const share = c => (c ? `${(100 - (100 * c.bad) / Math.max(1, c.all)).toFixed(2)} % von ${c.all}${c.states ? ` (Zustände ${c.states})` : ""}${c.veins ? ` Adern ${c.veins}` : ""}${c.trees ? ` Pflanzen ${c.trees}` : ""}${c.roots ? ` <Stämme: ${c.roots}>` : ""}${c.missing ? ` FEHLT ${c.missing}` : ""} [${c.top}]${c.tilted ? ` SCHIEF: ${c.tilted}` : ""}${c.special ? ` {${c.special}}` : ""}` : "–");
/** Vergleicht ein eingetragenes Bauwerk Block für Block mit seinen Vorlagen (oben, unten): zwei Zeilen fürs Protokoll */
export function* outline(dimension, place) {
  const { kind, turn: q } = place, variant = place.entry.v ?? 0, name = `kaw/gen/${kind}_${variant}`, at = yield* anchorIn(name), told = Object.values(PUZZLE.anchors).find(a => a[0] === kind && a[1] === variant);
  const origin = { x: place.x, y: place.y, z: place.z, a: told[2] - at[0], b: told[3] - at[1], c: told[4] - at[2] }, under = world.structureManager.get(`${name}_below`);
  const upper = yield* compare(dimension, name, origin, q), lower = under && (yield* compare(dimension, `${name}_below`, { ...origin, b: origin.b - under.size.y }, q));
  return [`oben ${share(upper)}`, `unten ${share(lower)}`];
}

export function survey(name, layer, choose, { each = 1, middle = [12, 12], far = 40, seconds = 560 } = {}) {
  probe(name, async ({ ok, wait, player }) => {
    const { me, act } = await player({ name: "Finder" });
    me.addEffect("resistance", 99999, { amplifier: 5, showParticles: false });
    const dimension = world.getDimension("overworld");
    dimension.runCommand("gamerule domobspawning false");
    dimension.runCommand("gamerule randomtickspeed 0");
    const lots = choose(PUZZLE.layers[layer].order.filter(([kind]) => kind !== "nothing" && !kind.startsWith("village_")));
    tempo.rest = 0;
    const spots = await work(locate(dimension, layer, lots, each, middle, far), "Suche");
    for (const [[kind, , variants], list] of spots) {
      if (!list.length) say(`${kind} (${variants}): in ${far} Feldern Umkreis nirgends`);
      for (const { cx, cz, variant, q, start: [x, z] } of list) {
        const [px, pz] = [x >> 4, z >> 4], start = Date.now();
        const spec = SITES[kind].variants[variant], wide = Math.max(...[0, 2].map(i => Math.max(-spec.box[i], spec.box[i + 3]))) + 16, r = Math.min(6, Math.ceil(wide / 16));
        await withLoaded(dimension, { x0: (px - r) * 16, z0: (pz - r) * 16, x1: (px + r) * 16 - 1, z1: (pz + r) * 16 - 1 }, async () => {
          const took = Date.now() - start;
          let place;
          for (let i = 0; i < 60 && !place; i++) {
            await wait(5);
            // (im selben Feld steht vielleicht noch etwas anderes, das der Bauhof baut)
            const all = [...cellPlaces("overworld", cx, cz)].filter(one => one.standing && (one.key.split("/")[1] === "t") === (layer === "deep"));
            place = all.find(one => one.kind === kind) ?? all[0];
          }
          const biome = await work(biomeOf(dimension, x, z), "Biom");
          if (!place) {
            // steht er da, ohne sich zu melden?
            let anchors = 0;
            for (let y = dimension.heightRange.min; y < dimension.heightRange.max; y += 32) {
              for (const one of dimension.getBlocks(new BlockVolume({ x: x - 64, y, z: z - 64 }, { x: x + 63, y: y + 31, z: z + 63 }), { includeTypes: ["kingdomsatwar:site_anchor"] }, true).getBlockLocationIterator()) if (one) anchors++;
              await wait(1);
            }
            return ok(false, `${kind}/${variant} bei ${x},${z} (${biome}) kam nicht an; Anker dort: ${anchors}`);
          }
          const same = place.kind === kind && (place.entry.v ?? 0) === variant && place.turn === q;
          for (let i = 0; i < 40 && place.entry.f; i++) {
            await wait(5);
            if (i % 4 === 3) emit("place_unfinished", { place });
          }
          const at = await work(anchorIn(`kaw/gen/${kind}_${variant}`), "Anker"), told = Object.values(PUZZLE.anchors).find(a => a[0] === kind && a[1] === variant);
          const origin = { x: place.x, y: place.y, z: place.z, a: told[2] - at[0], b: told[3] - at[1], c: told[4] - at[2] };
          const upper = await work(compare(dimension, `kaw/gen/${kind}_${variant}`, origin, q), "Vergleich"), under = world.structureManager.get(`kaw/gen/${kind}_${variant}_below`);
          const lower = under && (await work(compare(dimension, `kaw/gen/${kind}_${variant}_below`, { ...origin, b: origin.b - under.size.y }, q), "Vergleich"));
          const floor = place.y - 1 + (SITES[kind].ground === "rock" ? 31 : 0), rim = layer === "deep" ? "" : `Rand ${await work(edge(dimension, place.box, floor, 2), "Rand")} ${await work(edge(dimension, place.box, floor, 14), "Rand")}`;
          say(`${kind}/${variant} q${q} bei ${place.x},${place.y},${place.z} ${biome} ${took} ms: oben ${share(upper)}; unten ${share(lower)}; ${rim}`);
          ok(same, `${kind}/${variant} q${q}: eingetragen ${place.kind}/${place.entry.v} q${place.turn}`);
          ok(!place.entry.f, `${kind}: fertig gezogen (${place.entry.f})`);
          ok(upper.bad <= Math.max(50, upper.all * 0.03), `${kind}: Blöcke oben`);
          ok(!lower || lower.bad <= Math.max(30, lower.all * 0.02), `${kind}: Blöcke unten`);
          const full = await spill(dimension, [...upper.chests, ...(lower?.chests ?? [])], wait);
          if (full !== undefined) ok(full > 0, `${kind}: in der Truhe liegt etwas (${full} Stapel)`);
          ok(!upper.tilted && !lower?.tilted, `${kind}: nichts steht schief`);
        }, "probe");
      }
    }
    await system.waitTicks(20);
  }, { seconds });
}
