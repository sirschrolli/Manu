// Nach einem Absturz gilt manches als fertig, was es nie auf die Platte schaffte (world/recent.js). Hier stürzt nichts ab: Die Probe macht selbst kaputt, was ein Absturz kaputt macht – sie
// leert Chunks, als hätte das Spiel sie nie gesichert –, und sieht zu, wie es wieder ganz wird, ohne dass jemand etwas verliert oder etwas doppelt dasteht. (Mit kill -9:
// tests/lang/absturz_welten.js)
import { BlockVolume, world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { pretendCrash } from "../core/store.js";
import { withLoaded } from "../world/load.js";
import { work } from "../world/pace.js";
import { cellPlaces, PEOPLED, placesNear, STANDING } from "../world/places.js";
import { gaps } from "../world/torn.js";
import { chores, settleCell } from "../world/yard.js";
import { SIDE } from "../worlds/piece.js";
import { realmOf } from "../worlds/realms.js";
import { distrust, ensure, pieceOf, SEAL, sealAt, settled } from "../worlds/settle.js";
import { probe } from "./lib/probe.js";

const say = text => console.warn(`[KAW] ABST ${text}`);
/** Leert einen Chunk ganz und gar (oder von y0 bis y1), als hätte es ihn nie gegeben */
function wipe(dimension, cx, cz, y0 = dimension.heightRange.min, y1 = dimension.heightRange.max - 1) {
  for (let y = y0; y <= y1; y += 64) dimension.fillBlocks(new BlockVolume({ x: cx * 16, y, z: cz * 16 }, { x: cx * 16 + 15, y: Math.min(y1, y + 63), z: cz * 16 + 15 }), "minecraft:air");
}
/** Ein Chunk auf einen Blick: der oberste Block in 64 Säulen – ohne Gras und Blumen, die würfeln anders, sobald daneben schon Kristalle stehen */
const SMALL = /sprouts|blossom|flower|bush|roots|fern|tubers|vine|grass_plant|seagrass|kelp$|anemone|coral|shroom|mushroom$|berry|clover|petals|lily/;
function glance(dimension, cx, cz) {
  const out = [];
  for (let a = 0; a < 16; a += 2) for (let b = 0; b < 16; b += 2) {
    let top = dimension.getTopmostBlock({ x: cx * 16 + a, z: cz * 16 + b });
    for (let i = 0; i < 3 && top && SMALL.test(top.typeId); i++) top = top.below();
    out.push(top ? `${top.typeId.split(":")[1]}@${top.y}` : "nichts");
  }
  return out;
}
const alike = (a, b) => a.filter((v, i) => v === b[i]).length / a.length;

probe("Nach einem Absturz: Land", async ({ ok, player, dimension: home, at: start, wait }) => {
  const { me } = await player({ mode: "Creative" });
  for (const [name, x0, z] of [["fae", 9040, -7010], ["shadow", -6010, 8040], ["urmeer", 7000, 7000], ["void", 5000, -5000]]) {
    const realm = realmOf(name), dimension = world.getDimension(realm.id), low = dimension.heightRange.min;
    // (in der Leere ist nicht überall eine Insel)
    let x = x0;
    const lands = async () => {
      const shape = await pieceOf(realm, Math.floor(x / SIDE), Math.floor(z / SIDE));
      return Array.from({ length: 16 }, (_, c) => c).filter(c => sealAt(shape, c, low)).length;
    };
    for (let i = 0; i < 30 && (await lands()) < 6; i++) x += SIDE;
    const sx = Math.floor(x / SIDE), sz = Math.floor(z / SIDE);
    // (im Meer kommt der Bewuchs erst im zweiten Durchgang, und nur, wenn jemand dort ist)
    await ask("travel", { player: me, to: realm.id, at: { x, y: 90, z } });
    await ensure(realm, x, z, 40);
    for (let i = 0; i < 60 && !(await sealed()); i++) await wait(20);
    async function sealed() {
      const piece = await pieceOf(realm, sx, sz);
      return withLoaded(dimension, { x0: sx * SIDE, z0: sz * SIDE, x1: sx * SIDE + 63, z1: sz * SIDE + 63 }, () => {
        const all = Array.from({ length: 16 }, (_, c) => sealAt(piece, c, low)).filter(Boolean);
        return all.length > 0 && all.every(at => dimension.getBlock(at)?.typeId === SEAL);
      }, "probe");
    }
    const piece = await pieceOf(realm, sx, sz), land = Array.from({ length: 16 }, (_, c) => c).filter(c => sealAt(piece, c, low));
    if (!ok(await sealed(), `${name}: Jeder Chunk mit Land trägt sein Siegel (${land.length} von 16)`)) continue;
    const key = c => [(piece.X >> 4) + (c >> 2), (piece.Z >> 4) + (c & 3)], lost = [land[0], land[Math.floor(land.length / 2)]], kept = land.find(c => !lost.includes(c));
    await withLoaded(dimension, { x0: piece.X - 32, z0: piece.Z - 32, x1: piece.X + 95, z1: piece.Z + 95 }, async () => {
      const before = new Map(land.map(c => [c, glance(dimension, ...key(c))]));
      // in einem Chunk, den das Spiel gesichert hat, hat jemand gebaut
      const [kx, kz] = key(kept), gold = { x: kx * 16 + 7, y: (dimension.getTopmostBlock({ x: kx * 16 + 7, z: kz * 16 + 7 })?.y ?? realm.home ?? 90) + 1, z: kz * 16 + 7 };
      dimension.setBlockType(gold, "minecraft:gold_block");
      for (const c of lost) wipe(dimension, ...key(c));
      await wait(20);
      distrust([`${name}/${sx},${sz}`]);
      ok(!settled(realm, x, z), `${name}: Die Scholle gilt nicht mehr als fertig`);
      const since = Date.now();
      await ensure(realm, x, z, 8);
      await wait(40);
      ok(settled(realm, x, z), `${name}: und danach wieder`);
      const same = lost.map(c => alike(before.get(c), glance(dimension, ...key(c))));
      for (const c of lost) {
        const now = glance(dimension, ...key(c)), other = before.get(c).flatMap((v, i) => (v === now[i] ? [] : [`${v} -> ${now[i]}`]));
        if (other.length) say(`${name}, Chunk ${c}: anders ${other.length} von 64: ${other.slice(0, 8).join("; ")}`);
      }
      say(`${name}: nach ${((Date.now() - since) / 1000).toFixed(1)} s, so ähnlich wie vorher: ${same.map(v => v.toFixed(2)).join(", ")}`);
      ok(same.every(v => v > 0.8), `${name}: Die leeren Chunks sehen aus wie zuvor (${same.map(v => v.toFixed(2)).join(", ")})`);
      ok(dimension.getBlock(gold)?.typeId === "minecraft:gold_block", `${name}: Was jemand gebaut hat, steht noch`);
      ok(lost.every(c => dimension.getBlock(sealAt(piece, c, low))?.typeId === SEAL), `${name}: neu versiegelt`);
      const rest = land.filter(c => !lost.includes(c) && c !== kept).map(c => alike(before.get(c), glance(dimension, ...key(c))));
      ok(rest.every(v => v > 0.9), `${name}: Die übrigen Chunks blieben, wie sie waren (${Math.min(...rest).toFixed(2)})`);
    }, "probe");
  }
  // ein Bauwerk drüben, dem Chunks fehlen
  const realm = realmOf("fae"), dimension = world.getDimension(realm.id);
  await ask("travel", { player: me, to: realm.id, at: { x: 9040, y: 90, z: -7010 } });
  let place;
  for (let i = 0; i < 90 && !place; i++) {
    await wait(20);
    place = placesNear(realm.id, me.location, 400).find(p => p.box.x1 - p.box.x0 > 20);
    // (steht hier keins, ein Stück weiter: Das nächste ist nie weit)
    if (i % 20 === 19 && !place) me.teleport({ ...me.location, x: me.location.x + 200, y: 160 });
  }
  if (ok(place, "drüben entsteht ein Bauwerk")) {
    const { x0, z0, x1, z1 } = place.box, sx0 = Math.floor(x0 / SIDE), sz0 = Math.floor(z0 / SIDE), cx = (x0 + x1) >> 5, cz = (z0 + z1) >> 5;
    say(`Bauwerk ${place.kind} bei ${place.x},${place.y},${place.z}`);
    await withLoaded(dimension, { x0: x0 - 16, z0: z0 - 16, x1: x1 + 16, z1: z1 + 16 }, async () => wipe(dimension, cx, cz), "probe");
    distrust([`fae/${Math.floor((cx * 16) / SIDE)},${Math.floor((cz * 16) / SIDE)}`]);
    place.entry.a = 1;
    for (let i = 0; i < 90 && place.entry.a; i++) await wait(20);
    ok(!place.entry.a, "Das Bauwerk ist nachgesehen");
    const left = await withLoaded(dimension, place.box, () => work(gaps(place), "Nachsehen"), "probe");
    ok(left.gone.size === 0, `und wieder ganz (es fehlen ${left.gone.size} von ${left.all}, Scholle ${sx0},${sz0})`);
  }
  await ask("travel", { player: me, to: home.id, at: start });
  me.teleport(start, { dimension: home });
}, { seconds: 420 });

probe("Nach einem Absturz: Dorf und Burg", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player({ mode: "Creative" });
  for (const wanted of [/^village_/, /^realm_castle$/]) {
    const plan = await work((function* () {
      for (let r = 9; r <= 26; r++) for (let i = -r; i <= r; i++) for (let j = -r; j <= r; j++) {
        if (Math.max(Math.abs(i), Math.abs(j)) !== r) continue;
        const jobs = yield* chores("overworld", i, j);
        yield;
        if (jobs.length === 1 && wanted.test(jobs[0].kinds[0]) && !jobs[0].place) return jobs[0];
      }
      return undefined;
    })(), "Umschau");
    if (!ok(plan, `${wanted}: ein Bauplatz`)) continue;
    await settleCell("overworld", plan.cx, plan.cz);
    const place = [...cellPlaces("overworld", plan.cx, plan.cz)].find(p => p.standing && wanted.test(p.kind));
    if (!ok(place, `${plan.kinds[0]} steht`)) continue;
    const { x0, y0, z0, x1, y1, z1 } = place.box, heights = JSON.stringify(place.entry.h), { x, y, z } = place, now = () => [...cellPlaces("overworld", plan.cx, plan.cz)].find(p => p.kind === place.kind);
    await withLoaded(dimension, place.box, async () => {
      const first = await work(gaps(place), "Nachsehen");
      ok(first.all > 2 && first.gone.size === 0, `${place.kind}: Woran man es erkennt, steht da (${first.all} Chunks, ${first.gone.size} fehlen)`);
      const cx = (x0 + x1) >> 5, cz = (z0 + z1) >> 5;
      // (so sieht ein Chunk aus, den der Weltgenerator noch einmal erzeugt: Land, und nichts darauf)
      for (const [a, b] of [[cx, cz], [cx - 1, cz]]) {
        wipe(dimension, a, b, y0, y1 + 4);
        dimension.fillBlocks(new BlockVolume({ x: a * 16, y: y0, z: b * 16 }, { x: a * 16 + 15, y: y - 2, z: b * 16 + 15 }), "minecraft:dirt");
        dimension.fillBlocks(new BlockVolume({ x: a * 16, y: y - 1, z: b * 16 }, { x: a * 16 + 15, y: y - 1, z: b * 16 + 15 }), "minecraft:grass_block");
      }
      const second = await work(gaps(place), "Nachsehen");
      ok(second.gone.size > 0, `${place.kind}: ${second.gone.size} Chunks fehlen`);
    }, "probe");
    place.entry.a = 1;
    place.save();
    me.teleport({ x: x0 - 100, y: 200, z: (z0 + z1) / 2 });
    for (let i = 0; i < 180 && (!now()?.standing || now().entry.a || now().entry.c); i++) await wait(20);
    const after = now();
    ok(after?.standing && !after.entry.a && !after.entry.c, `${place.kind}: Der Bauhof war da (${JSON.stringify({ s: after?.entry.s, a: after?.entry.a, c: after?.entry.c })})`);
    equal([after.x, after.y, after.z, JSON.stringify(after.entry.h)], [x, y, z, heights], `${place.kind}: am selben Fleck, jedes Haus so hoch wie vorher`);
    await withLoaded(dimension, after.box, async () => {
      const last = await work(gaps(after), "Nachsehen");
      ok(last.gone.size === 0, `${place.kind}: wieder ganz (${last.gone.size} von ${last.all} fehlen)`);
      // wer schon da ist, kommt nicht noch einmal; wer fehlt, kommt wieder
      me.teleport({ x: (x0 + x1) / 2, y: y1 + 20, z: (z0 + z1) / 2 });
      for (let i = 0; i < 60 && now().entry.s !== PEOPLED; i++) await wait(20);
      const folk = () => dimension.getEntities({ location: { x: x0 - 24, y: y0 - 24, z: z0 - 24 }, volume: { x: x1 - x0 + 48, y: y1 - y0 + 48, z: z1 - z0 + 48 } }).filter(e => e.getDynamicProperty("kaw:place") === place.id);
      const before = folk(), kinds = list => list.map(e => (/realm_/.test(e.typeId) ? "krieger" : e.typeId.split(":")[1]) + ` ${e.getDynamicProperty("kaw:nummer")}`).sort();      // (welche Truppe auf einem Posten steht, würfelt das Reich)
      if (!ok(now().entry.s === PEOPLED && before.length > 2, `${place.kind}: ${before.length} Bewohner`)) return;
      const census = kinds(before);
      pretendCrash(true);
      try {
        for (const e of before.slice(0, 2)) e.remove();
        now().entry.s = STANDING;
        for (let i = 0; i < 40 && now().entry.s !== PEOPLED; i++) await wait(20);
        equal(kinds(folk()), census, `${place.kind}: Nach dem Absturz sind es dieselben, keiner doppelt`);
      } finally {
        pretendCrash(false);
      }
    }, "probe");
  }
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
}, { seconds: 600 });
