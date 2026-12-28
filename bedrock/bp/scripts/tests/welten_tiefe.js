// Unter dem Land der eigenen Welten wächst die Tiefe nach, sobald jemand hinuntergeht (worlds/depths.js): Fels bis zum neuen Grundgestein, in der Schattenwelt mit Höhlen. Nirgends
// bricht jemand mehr ins Nichts durch, die Räume der Kristallmine bleiben frei, Fremdes bleibt unberührt, und was jemand abgebaut hat, wächst nicht nach.
import { probe as test } from "./lib/probe.js";
import { BlockVolume, system, world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { populate } from "../mobs/realms.js";
import { withLoaded } from "../world/load.js";
import { nearest, realize } from "../world/plan.js";
import { DEEPENS } from "../worlds/deepens.js";
import { forget, look, mouth } from "../worlds/depths.js";
import { hollows, windAt } from "../worlds/hollows.js";
import { realmOf } from "../worlds/realms.js";
import { ensure, finished, pieceNow } from "../worlds/settle.js";

// (Der Schalter in worlds/deepens.js steht auf Aus: Dann gibt es hier nichts zu prüfen. Wer ihn umlegt, prüft alles.)
const probe = DEEPENS ? test : (name) => console.warn(`[KAW] ${name}: ausgeschaltet`);

const steps = [];
let last = 0;
system.runInterval(() => {
  const now = Date.now();
  if (last) steps.push(now - last);
  last = now;
}, 1);
const pace = () => {
  const late = steps.filter(s => s > 60).length, most = Math.max(0, ...steps), n = steps.length;
  steps.length = 0;
  return `${n} Ticks, längster ${most} ms, ${late} über 60 ms`;
};
const FLOOR = { shadow: -59, fae: 3, urmeer: -29 }, ROCK = { shadow: /shadow_stone|_ore$/, fae: /faestone|_ore$/, urmeer: /tide_stone|_ore$/ };
const own = piece => (x, z) => piece.layers[0].low[(x - piece.X) * 64 + z - piece.Z], roof = piece => (x, z) => piece.layers[0].top[(x - piece.X) * 64 + z - piece.Z];
const box = (x, z, r) => ({ x0: x - r, z0: z - r, x1: x + r, z1: z + r });
/** Bringt den Spieler hin und wartet, bis ringsum alles fertig ist; ruft dann `fn(piece)` bei geladenem Land */
async function there({ me, name, x, z, wait, ok }, fn) {
  const realm = realmOf(name);
  await ask("travel", { player: me, to: realm.id, at: { x, y: 90, z } });
  // (er landet vielleicht ein Stück weiter weg: Das Land hier entsteht dann nur auf Wunsch)
  await Promise.race([ensure(realm, x, z, 72), wait(4000)]);
  const all = () => [-1, 0, 1].every(a => [-1, 0, 1].every(b => finished(realm, (x >> 6) + a, (z >> 6) + b)));
  for (let i = 0; i < 100 && !all(); i++) await wait(20);
  ok(all(), `${name}: das Land ringsum ist nach gut drei Minuten nicht fertig`);
  return withLoaded(me.dimension, box(x, z, 56), () => fn(pieceNow(realm, x >> 6, z >> 6), realm), "probe");
}
const deep = (dimension, name, cx, cz) => dimension.getBlock({ x: cx * 16 + 8, y: FLOOR[name] - 1, z: cz * 16 + 8 })?.typeId === "minecraft:bedrock";
/** Hält ihn an Ort und Stelle und wartet, bis seine Umgebung (`ring` Chunks weit) Tiefe hat */
async function until({ me, name, wait }, at, ring, most = 600) {
  const cx = Math.floor(at.x) >> 4, cz = Math.floor(at.z) >> 4, start = system.currentTick;
  let first;
  for (let i = 0; i < most; i += 2) {
    me.teleport(at);
    if (deep(me.dimension, name, cx, cz)) first ??= system.currentTick - start;
    let all = true;
    for (let a = -ring; a <= ring; a++) for (let b = -ring; b <= ring; b++) all &&= deep(me.dimension, name, cx + a, cz + b);
    if (all) return [first, system.currentTick - start];
    await wait(2);
  }
  return [first, undefined];
}

for (const [name, x, z, ring] of [["shadow", 40, 40, 2], ["fae", 40, 40, 1], ["urmeer", 40, 40, 1]]) {
  probe(`Tiefe: ${name}`, async ({ ok, equal, player, wait }) => {
    const { me } = await player({ mode: "Creative" });
    await there({ me, name, x, z, wait, ok }, async (piece, realm) => {
      const { dimension } = me, sole = own(piece)(x, z), hole = { x: x + 0.5, y: sole + 3, z: z + 0.5 };
      equal(dimension.getBlock({ x, y: sole, z })?.typeId, "minecraft:bedrock", "die alte Sohle vorher");
      look(me);
      await wait(20);
      ok(!deep(dimension, name, x >> 4, z >> 4), "die Tiefe wächst schon, obwohl er oben steht");
      dimension.fillBlocks(new BlockVolume({ x: x - 1, y: sole + 2, z: z - 1 }, { x: x + 1, y: sole + 5, z: z + 1 }), "minecraft:air");
      pace();
      const [first, near] = await until({ me, name, wait }, hole, 1);
      console.warn(`[KAW] ${name}: Sohle ${sole}, eigener Chunk nach ${first} Ticks, Umkreis nach ${near}; ${pace()}`);
      // (im Urmeer füllt sich gleich nach der Ankunft noch das Meer ringsum, das geht vor)
      ok(first < (name === "urmeer" ? 160 : 80), `der eigene Chunk braucht ${first} Ticks`);
      ok(near < 400, `die acht ringsum brauchen ${near} Ticks`);
      ok(dimension.getBlock({ x, y: sole, z })?.typeId !== "minecraft:bedrock", "die alte Sohle ist noch da");
      // unter die Sohle: in den Höhlen der Schattenwelt noch ein Ring mehr
      dimension.fillBlocks(new BlockVolume({ x: x - 1, y: sole - 6, z: z - 1 }, { x: x + 1, y: sole + 1, z: z + 1 }), "minecraft:air");
      const [, wide] = await until({ me, name, wait }, { ...hole, y: sole - 5 }, ring, 1200);
      console.warn(`[KAW] ${name}: ${ring === 2 ? "der zweite Ring" : "der ganze Ring"} nach ${wide} Ticks; ${pace()}`);
      ok(wide !== undefined, "die Umgebung hat nach einer Minute noch keine Tiefe");
      if (name === "shadow") equal(ask("land", { dimension: realm.id, x, z, y: sole - 5 }), "shadow_depths", "die Gegend dort unten");
      // Nirgends ein Loch: Jede Zelle ist Fels, Höhle oder was darin wächst; unter der alten Sohle liegt Grundgestein erst ganz unten
      const kinds = {}, side = 32 * ring + 16, x0 = (x >> 4) * 16 - 16 * ring, z0 = (z >> 4) * 16 - 16 * ring, wrong = [];
      let floors = 0, beds = 0, cells = 0;
      const open = new Set();
      if (name === "shadow") for (let a = 0; a < 5; a++) for (let b = 0; b < 5; b++) {
        const steps = hollows(x0 + a * 16, z0 + b * 16, 60);
        let r;
        do r = steps.next(); while (!r.done);
        for (let k = 0; k < r.value.length; k += 3) for (let y = r.value[k + 1]; y <= r.value[k + 2]; y++) open.add(`${a * 16 + (r.value[k] >> 4)},${y},${b * 16 + (r.value[k] & 15)}`);
        await wait(1);
      }
      for (let i = 0; i < 6000; i++) {
        const a = Math.floor(Math.random() * side), b = Math.floor(Math.random() * side), there = pieceNow(realm, (x0 + a) >> 6, (z0 + b) >> 6);
        if (!there) continue;
        const low = own(there)(x0 + a, z0 + b), y = FLOOR[name] + 1 + Math.floor(Math.random() * (low - FLOOR[name] - 1)), id = dimension.getBlock({ x: x0 + a, y, z: z0 + b })?.typeId ?? "nichts geladen";
        if (Math.abs(x0 + a - x) < 3 && Math.abs(z0 + b - z) < 3) continue;
        kinds[id.replace(/.*:/, "")] = (kinds[id.replace(/.*:/, "")] ?? 0) + 1;
        cells++;
        const cave = open.has(`${a},${y},${b}`), rocky = ROCK[name].test(id);
        if (!rocky && !cave && !there.mouth) wrong.push(`${id} bei ${x0 + a} ${y} ${z0 + b}`);
        if (i < 600) {
          beds += dimension.getBlock({ x: x0 + a, y: low, z: z0 + b })?.typeId === "minecraft:bedrock" ? 1 : 0;
          floors += dimension.getBlock({ x: x0 + a, y: FLOOR[name], z: z0 + b })?.typeId === "minecraft:bedrock" ? 0 : 1;
        }
        if (i % 1000 === 999) await wait(1);
      }
      console.warn(`[KAW] ${name}: ${cells} Zellen: ${Object.entries(kinds).sort((p, q) => q[1] - p[1]).map(([k, n]) => `${k} ${((100 * n) / cells).toFixed(1)}`).join(", ")}`);
      equal(wrong.length, 0, `Zellen, die weder Fels noch Höhle sind (${wrong.slice(0, 3).join(", ")})`);
      equal(beds, 0, "Säulen, in denen die alte Sohle noch liegt");
      equal(floors, 0, "Säulen ohne neues Grundgestein");
      if (name === "shadow") {
        ok((kinds.air ?? 0) > cells * 0.01, "keine Höhlen");
        let came = 0;
        for (let i = 0; i < 120; i++) came += populate(me).length;
        console.warn(`[KAW] in der Tiefe kamen bei 120 Versuchen ${came}`);
        ok(came > 0, "in der Tiefe erscheint niemand");
      }
      me.teleport({ x: x + 0.5, y: 140, z: z + 0.5 });
    });
  }, { seconds: 300 });
}

// Nichts Gebautes wird überschrieben, und nichts wächst zweimal
probe("Tiefe: Gebautes bleibt", async ({ ok, equal, player, wait }) => {
  const { me } = await player({ mode: "Creative" }), x = 616, z = 40;
  await there({ me, name: "shadow", x, z, wait, ok }, async (piece, realm) => {
    const { dimension } = me, cx = x >> 4, cz = z >> 4, sole = own(piece)(x, z), hut = { x: (cx + 1) * 16 + 5, z: cz * 16 + 5 }, low = own(pieceNow(realm, hut.x >> 6, hut.z >> 6))(hut.x, hut.z);
    // Im Land: ein Keller, der bis auf die alte Sohle reicht; darunter, im Nichts des Nachbarchunks, etwas Fremdes
    const cellar = [];
    dimension.fillBlocks(new BlockVolume({ x: x - 4, y: sole + 1, z: z - 4 }, { x: x + 4, y: sole + 5, z: z + 4 }), "minecraft:oak_planks");
    dimension.fillBlocks(new BlockVolume({ x: x - 3, y: sole + 1, z: z - 3 }, { x: x + 3, y: sole + 4, z: z + 3 }), "minecraft:air");
    for (let a = -4; a <= 4; a++) for (let b = -4; b <= 4; b++) for (let y = sole + 1; y <= sole + 5; y++) cellar.push([x + a, y, z + b, dimension.getBlock({ x: x + a, y, z: z + b })?.typeId]);
    dimension.setBlockType({ x: hut.x, y: low - 9, z: hut.z }, "minecraft:gold_block");
    // … und auf der anderen Seite ein Steg aus demselben Stein, den es hier überall gibt
    const pier = { x: (cx - 1) * 16 + 4, z: cz * 16 + 5 }, under = own(pieceNow(realm, pier.x >> 6, pier.z >> 6))(pier.x, pier.z);
    for (let a = 0; a < 5; a++) dimension.setBlockType({ x: pier.x + a, y: under - 6, z: pier.z }, "kingdomsatwar:shadow_stone");
    const [first, near] = await until({ me, name: "shadow", wait }, { x: x + 0.5, y: sole + 1, z: z + 0.5 }, 0);
    ok(first !== undefined && near !== undefined, "unter dem Keller wächst keine Tiefe");
    await wait(300);
    equal(cellar.filter(([a, y, b, id]) => dimension.getBlock({ x: a, y, z: b })?.typeId !== id).length, 0, "Blöcke des Kellers haben sich geändert");
    let holes = 0;
    for (let a = -4; a <= 4; a++) for (let b = -4; b <= 4; b++) if (dimension.getBlock({ x: x + a, y: sole, z: z + b })?.isAir || dimension.getBlock({ x: x + a, y: sole - 1, z: z + b })?.isAir) holes++;
    equal(holes, 0, "Löcher im Boden des Kellers");
    ok(!deep(dimension, "shadow", hut.x >> 4, hut.z >> 4), "der Chunk mit dem Fremden bekam trotzdem eine Tiefe");
    equal(dimension.getBlock({ x: hut.x, y: low - 9, z: hut.z })?.typeId, "minecraft:gold_block", "das Fremde darunter");
    equal(dimension.getBlock({ x: hut.x, y: low, z: hut.z })?.typeId, "minecraft:bedrock", "die Sohle über dem Fremden");
    let filled = 0;
    for (let a = 0; a < 5; a++) for (const up of [-5, -4, -7]) if (!dimension.getBlock({ x: pier.x + a, y: under + up, z: pier.z })?.isAir) filled++;
    ok(!deep(dimension, "shadow", pier.x >> 4, pier.z >> 4) && !filled, `um den Steg aus Schattenstein ist es zugewachsen (${filled} Zellen)`);
    // Abgebaut bleibt abgebaut, auch nach einem Neustart
    const pit = new BlockVolume({ x: x - 2, y: sole - 20, z: z - 2 }, { x: x + 2, y: sole, z: z + 2 });
    dimension.fillBlocks(pit, "minecraft:air");
    forget();
    for (let i = 0; i < 60; i++) {
      me.teleport({ x: x + 0.5, y: sole - 18, z: z + 0.5 });
      look(me);
      await wait(2);
    }
    let back = 0;
    for (const at of pit.getBlockLocationIterator()) if (!dimension.getBlock(at)?.isAir) back++;
    equal(back, 0, "Blöcke, die nachgewachsen sind");
  });
}, { seconds: 240 });

// Am Grund eines Abgrunds: Die Wände haben Höhlen, und wer sich hineingräbt, steht im Fels statt über dem Nichts
probe("Tiefe: am Abgrund", async ({ ok, player, wait }) => {
  const { me } = await player({ mode: "Creative" }), x = 308, z = -512;
  await there({ me, name: "shadow", x, z, wait, ok }, async (piece, realm) => {
    const top = roof(piece)(x, z);
    console.warn(`[KAW] Abgrund: Grund ${top}, Gegend ${ask("land", { dimension: realm.id, x, z, y: top + 1 })}`);
    ok(top < 20, `hier ist kein Abgrund (Grund ${top}); hängt die Probe an einem anderen Startwert als 7?`);
    let holes = 0;
    const until = system.currentTick + 500, { dimension } = me;
    const exposed = () => {
      // Wo in den acht Chunks ringsum liegt seitlich neben dem Fels eines Chunks das Nichts unter der Sohle des nächsten?
      let bad = 0;
      for (let a = -1; a <= 1; a++) for (let b = -1; b <= 1; b++) {
        const cx = (x >> 4) + a, cz = (z >> 4) + b, there = pieceNow(realm, cx >> 2, cz >> 2), low = there && own(there)(cx * 16, cz * 16);
        if (low > top - 8 && !deep(dimension, "shadow", cx, cz)) bad++;
      }
      return bad;
    };
    const before = exposed();
    for (; system.currentTick < until && exposed();) {
      me.teleport({ x: x + 0.5, y: top + 1, z: z + 0.5 });
      await wait(5);
    }
    ok(before > 0 && !exposed(), `Nichts neben dem Fels: vorher ${before} Chunks, danach ${exposed()}`);
    for (let a = -40; a <= 40; a += 1) for (let b = -40; b <= 40; b += 1) {
      const px = x + a, pz = z + b, there = pieceNow(realm, px >> 6, pz >> 6);
      if (!there) continue;
      const h = roof(there)(px, pz);
      for (let y = Math.max(own(there)(px, pz) + 1, h - 40); y < h - 3; y += 6) if (dimension.getBlock({ x: px, y, z: pz })?.isAir) holes++;
      if (b === 40 && a % 8 === 0) await wait(1);
    }
    console.warn(`[KAW] Abgrund: ${holes} Luftzellen in den Wänden (jede sechste gezählt)`);
    ok(holes > 5, "in den Wänden öffnet sich keine Höhle");
  });
}, { seconds: 240 });

// Die Kristallmine liegt tiefer als das alte Land: Ihre Stollen bleiben frei, ringsum ist Fels
probe("Tiefe: Kristallmine", async ({ ok, player, wait }) => {
  const { me } = await player({ mode: "Creative" }), planned = await nearest("crystal_mine", "kingdomsatwar:shadow_world", { x: 0, y: 80, z: 0 });
  if (!ok(planned, "keine Kristallmine gefunden")) return;
  await ask("travel", { player: me, to: "kingdomsatwar:shadow_world", at: { x: planned.x, y: 90, z: planned.z } });
  const mine = planned.standing ? planned : await realize(planned);
  if (!ok(mine, "die Kristallmine lässt sich nicht bauen")) return;
  const { dimension } = me, b = mine.box, realm = realmOf("shadow");
  for (let i = 0; i < 120 && !finished(realm, mine.x >> 6, mine.z >> 6); i++) await wait(20);
  await withLoaded(dimension, { x0: b.x0 - 24, z0: b.z0 - 24, x1: b.x1 + 24, z1: b.z1 + 24 }, async () => {
    const rooms = [], count = async () => {
      let filled = 0;
      for (const [i, at] of rooms.entries()) {
        if (!dimension.getBlock(at)?.isAir) filled++;
        if (i % 1000 === 999) await wait(1);
      }
      return filled;
    };
    // Räume sind, was die Kacheln der Mine selbst als Luft setzen
    for (const [i, [a, c, e]] of mine.spec.tiles.entries()) {
      const tile = world.structureManager.get(`kaw:${mine.spec.name}_${i}`);
      if (!tile) continue;
      for (let x = 0; x < tile.size.x; x++) {
        for (let y = 0; y < tile.size.y; y++) for (let z = 0; z < tile.size.z; z++) {
          if (tile.getBlockPermutation({ x, y, z })?.type.id !== "minecraft:air") continue;
          const at = { x: mine.x + a + x, y: mine.y + c + y, z: mine.z + e + z };
          if (at.y < mine.y - 6 && dimension.getBlock(at)?.isAir) rooms.push(at);
        }
        if (x % 4 === 3) await wait(1);
      }
    }
    const mx = Math.floor((b.x0 + b.x1) / 2), mz = Math.floor((b.z0 + b.z1) / 2);
    ok(rooms.length > 300, `nur ${rooms.length} Zellen Luft in der Mine`);
    const inside = rooms[Math.floor(rooms.length / 2)], [first, near] = await until({ me, name: "shadow", wait }, { x: inside.x + 0.5, y: inside.y, z: inside.z + 0.5 }, 1, 900), filled = await count();
    console.warn(`[KAW] Kristallmine bei ${mx} ${mz}: ${rooms.length} Zellen Luft, danach ${filled} gefüllt; Tiefe nach ${first}/${near} Ticks`);
    ok(near !== undefined, "um die Mine wächst keine Tiefe");
    ok(filled < rooms.length * 0.01, `${filled} von ${rooms.length} Zellen der Stollen sind zugeschüttet`);
  }, "probe");
}, { seconds: 400 });

// Ein Eingang im Waldboden führt ohne Unterbrechung bis in den obersten Gang
probe("Tiefe: Eingang", async ({ ok, player, wait }) => {
  const { me } = await player({ mode: "Creative" }), realm = realmOf("shadow");
  await ask("travel", { player: me, to: realm.id, at: { x: -205, y: 90, z: -30 } });
  let found;
  for (let i = 0; i < 90 && !found; i++) {
    for (let a = -7; a <= 1 && !found; a++) for (let b = -4; b <= 3 && !found; b++) {
      const piece = finished(realm, a, b) && pieceNow(realm, a, b);
      if (piece) found = mouth(realm, piece);
    }
    await wait(20);
  }
  if (!ok(found, "in keiner fertigen Scholle ist ein Eingang")) return;
  await withLoaded(me.dimension, box(found.x, found.z, 40), async () => {
    const { dimension } = me, piece = pieceNow(realm, found.x >> 6, found.z >> 6), top = roof(piece)(found.x, found.z);
    console.warn(`[KAW] Eingang bei ${found.x} ${top} ${found.z}, hinab bis ${found.foot}`);
    let shut = "";
    // er geht hinab, einen Block nach dem anderen
    for (let y = top; y >= found.foot + 1; y--) {
      const [x, z] = windAt(found, y);
      for (let i = 0; i < 100 && dimension.getBlock({ x, y, z })?.typeId !== "minecraft:air"; i++) {
        me.teleport({ x, y: y + 1, z });
        await wait(2);
      }
      const there = dimension.getBlock({ x, y, z });
      if (!there?.isAir && !/vines|crystal/.test(there?.typeId)) shut ||= `${there?.typeId} auf Höhe ${y}`;
    }
    ok(!shut, `der Weg hinab ist versperrt: ${shut}`);
  }, "probe");
}, { seconds: 240 });
