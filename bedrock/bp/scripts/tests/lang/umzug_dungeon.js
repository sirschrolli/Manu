// Mitten im Dungeon kommt eine neue Fassung: Vier Leute steckten mit der früheren in drei Dungeons, ein fünfter sah zu, zwei Schlünde standen offen
// (tools/strecke/nachlass/dungeon.js).
// Jetzt liegt die neue darüber. Alles muss weitergehen, wo es aufhörte: Grundriss, Stufe, Truhen, Beute, Wächter, Frist, Rückweg, Gefährten und Gruppe.
// Gestartet wird das mit `NACHLASS=dungeon tools/umzug.sh ALT NEU`.
import { BlockVolume, system, world } from "@minecraft/server";
import { gameTime } from "../../core/clock.js";
import { setStats } from "../../core/stats.js";
import { bossOf } from "../../boss/core/index.js";
import { companionsOf, owns } from "../../companions/bond.js";
import { visitOf } from "../../dungeon/banes.js";
import { clockOf } from "../../dungeon/collapse.js";
import { prepareRoom } from "../../dungeon/construction.js";
import { open } from "../../dungeon/curses/chests.js";
import { boxOf, doorsOf, VEIL } from "../../dungeon/floors.js";
import { DungeonPlan_Link as Link } from "../../dungeon/generated/plan.js";
import { guardians } from "../../dungeon/lairs.js";
import { CHART } from "../../dungeon/map.js";
import { attend, rootOf, table } from "../../dungeon/master.js";
import { marked } from "../../dungeon/loot.js";
import { escape } from "../../dungeon/passage.js";
import { entryOf } from "../../dungeon/realm.js";
import { allDungeons, byGate, byIndex, choice, dungeonOf } from "../../dungeon/record.js";
import { watching } from "../../dungeon/watch.js";
import { imprint } from "../lib/abdruck.js";
import { middle, slay, until } from "../lib/dungeon.js";
import { answers, probe } from "../lib/probe.js";
import { carried, left, people, word } from "../lib/nachlass.js";
import "../lib/takt.js";

const OWN = "kingdomsatwar:", OVER = "minecraft:overworld", began = Date.now();
const say = text => console.warn(`[KAW] UMZUG ${((Date.now() - began) / 1000).toFixed(0)} s: ${text}`), short = value => JSON.stringify(value)?.slice(0, 260);
const bag = player => player.getComponent("minecraft:inventory").container, inside = box => Array.from({ length: box.size }, (_, i) => word(box.getItem(i)) ?? "");
const near = (at, to, far = 2) => Math.hypot(at.x - to.x, at.z - to.z) < far;

async function come(name, at, id) {
  system.sendScriptEvent("kawprobe:spawn", JSON.stringify({ name, at, mode: "Survival", id }));
  for (let i = 0; i < 200; i++) {
    const found = world.getAllPlayers().find(p => p.name === name);
    if (found) return found;
    await system.waitTicks(1);
  }
  throw new Error(`${name} kommt nicht`);
}
probe("Umzug mitten im Dungeon", async ({ ok: count, player, dimension, wait }) => {
  const ok = (good, text) => (good || console.error(`[KAW] UMZUG SCHLECHT ${text}`), count(good, text));
  const equal = (is, wanted, text) => ok(JSON.stringify(is) === JSON.stringify(wanted), `${text}: ${short(is)} statt ${short(wanted)}`);
  const heirs = people(), was = left("soll");
  if (!ok(heirs.Dora && was?.dungeons?.D && was.paar && was.gerd && was.dora, `Die alte Fassung ist nicht fertig geworden (${Object.keys(was ?? {})})`)) return;
  const passed = () => gameTime() - was.zeit, spotOf = key => was.gates[key][0], front = key => ({ x: spotOf(key).x + 0.5, y: spotOf(key).y, z: spotOf(key).z - 1.7 });
  const door = key => [...dimension.getBlocks(new BlockVolume({ ...spotOf(key), x: spotOf(key).x - 3 }, { ...spotOf(key), x: spotOf(key).x + 3, y: spotOf(key).y + 4 }), { includeTypes: [`${OWN}dungeon_gate`] }, true).getBlockLocationIterator()];
  for (let i = 0; i < 100 && !dimension.isChunkLoaded(spotOf("E")); i++) await wait(10);

  // ---------------------------------------------------------------------------------------------- Die Welt, wie sie steht
  for (const key of Object.keys(was.gates)) {
    const cells = door(key), states = cells.map(at => dimension.getBlock(at).permutation.getAllStates());
    ok(cells.length === 9 && states.every(s => s["kaw:axis"] === "x" && s["kaw:theme"] === was.gates[key][1]), `Schlund ${key}: ${cells.length} Blöcke, ${short(states[0])}`);
  }
  equal(allDungeons().map(d => d.index), Object.values(was.dungeons).map(d => d.n), "alle Dungeons stehen im Buch");
  const dungeons = Object.fromEntries(Object.entries(was.dungeons).map(([key, d]) => [key, byIndex(d.n)]));
  for (const [key, old] of Object.entries(was.dungeons)) {
    const now = dungeons[key];
    equal([now?.seed, now?.theme.id(), now?.mastery, now?.data.banes, now?.data.open], [old.seed, old.theme, old.stage, old.banes, old.open], `Dungeon ${key}: Samen, Art, Stufe, Flüche, offene Ebenen`);
    // (die übrigen Flüche und Stufen kommen aus dem Buch, der Grundriss aber wird neu gerechnet)
    equal(imprint(now), old.imprint, `Dungeon ${key}: Grundriss, Durchgänge und Fallen sind dieselben`);
    ok(old.built.every(id => now.built(now.plan.rooms()[id])) && old.awake.every(id => now.awake(now.plan.rooms()[id])), `Dungeon ${key}: Was stand, gilt noch als gebaut`);
    await wait(2);
  }

  // ---------------------------------------------------------------------------------------------- Alle vier kommen wieder, dort wo sie waren
  const who = {}, area = [];
  // (Frida und Hans sind bei Emil: Mehr als dreihundert Chunks bekommt das Addon nicht, und die Dungeons brauchen selbst welche)
  for (const [name, at] of Object.entries(was.orte).filter(([one]) => !["Frida", "Hans"].includes(one))) {
    // (bei Dora alles von der Ankunft bis zu ihren Truhen)
    const there = world.getDimension(at.dimension), own = name === "Dora" ? [entryOf(dungeons.A, 0), ...was.dungeons.A.chests.map(([x, , z]) => ({ x, z }))] : [], id = `umzug_${name}`;
    const xs = [at.x - 24, at.x + 24, ...own.flatMap(({ x }) => [x - 12, x + 12])], zs = [at.z - 24, at.z + 24, ...own.flatMap(({ z }) => [z - 12, z + 12])];
    await world.tickingAreaManager.createTickingArea(id, { dimension: there, from: { x: Math.floor(Math.min(...xs)), y: 0, z: Math.floor(Math.min(...zs)) }, to: { x: Math.floor(Math.max(...xs)), y: 0, z: Math.floor(Math.max(...zs)) } });
    area.push(id);
  }
  const sweeper = system.runInterval(() => {
    for (const me of Object.values(who)) if (me.isValid && me.dimension.id !== OVER) for (const mob of me.dimension.getEntities({ location: me.location, maxDistance: 14, tags: ["kaw_dungeon_mob"] })) mob.remove();
  }, 5);
  for (const name of Object.keys(was.orte)) {
    // (Hans schickt das Addon gleich heim: Ihn setzt hier niemand noch einmal an seinen Platz)
    const heir = heirs[name], me = name === "Hans" ? await come(name, was.orte[name], heir.id) : (await player({ name, at: was.orte[name], id: heir.id })).me;
    who[name] = me;
    me.addEffect("resistance", 1000000, { amplifier: 255, showParticles: false });
    me.addEffect("saturation", 1000000, { amplifier: 0, showParticles: false });
    equal([me.id, heir.back, heir.lost?.length ?? 0], [heir.id, true, 0], `${name} kommt mit Kennung und Gepäck`);
  }
  await wait(30);
  const { Dora: dora, Emil: emil, Frida: frida, Gerd: gerd, Hans: hans } = who, { A, B, D } = dungeons;
  for (const [name, dungeon] of [["Dora", A], ["Emil", B], ["Frida", B], ["Gerd", D]]) {
    const me = who[name], at = was.orte[name], floor = me.dimension.getBlockBelow(me.location, { maxDistance: 6 });
    // (Emil und Frida stößt der Wächter in seiner Halle herum: Bei ihnen genügt derselbe Raum)
    const room = dungeon.roomAt(me.location), there = dungeon === B ? room?.id === was.paar.hall : near(me.location, at, 5);
    ok(dungeonOf(me) === dungeon && there && Math.abs(me.location.y - at.y) < 3 && floor, `${name} steht noch in seinem Dungeon (${me.dimension.id} ${short(me.location)} statt ${short(at)}, ${floor?.typeId})`);
    const back = dungeon.returnOf(me), key = { Dora: "A", Emil: "B", Frida: "B", Gerd: "D" }[name];
    ok(back?.d === OVER && near(back, front(key), 2.5), `${name} weiß noch, woher er kam (${short(back)})`);
    ok(visitOf(me)?.dungeon === dungeon && visitOf(me).banes.map(b => b.id()).join() === dungeon.own.map(b => b.id()).join(), `${name}: Die Flüche gelten wieder`);
  }
  // Wer beim Zusehen die Welt verließ, steht wieder draußen und spielt mit
  ok(await until(() => hans.dimension.id === OVER, 200) && !watching(hans) && hans.getGameMode() === "Survival" && near(hans.location, front("B"), 6), `Hans steht wieder vor dem Schlund (${hans.dimension.id} ${short(hans.location)}, ${hans.getGameMode()})`);
  say(`alle da, seit dem Ende der alten Fassung ${passed()} Ticks`);

  // ---------------------------------------------------------------------------------------------- Dora: Truhen, Beute, neue Räume, der Weg heim und wieder hinein
  const chests = was.dungeons.A.chests, box = ([x, y, z]) => A.dimension.getBlock({ x, y, z })?.getComponent("minecraft:inventory")?.container;
  equal(chests.filter(chest => short(inside(box(chest) ?? { size: 0 })) !== short(chest[3])).map(c => c.slice(0, 3)), [], `${chests.length} Truhen mit demselben Inhalt`);
  const opened = chests.find(c => c.slice(0, 3).join() === was.dora.opened.join()), others = chests.filter(c => c !== opened && c[3].some(Boolean)), at = c => A.dimension.getBlock({ x: c[0], y: c[1], z: c[2] }), sum = c => inside(box(c)).reduce((n, w) => n + (+/\*(\d+)/.exec(w)?.[1] || 0), 0);
  open(dora, at(others[0]), undefined, fn => fn());
  equal(inside(box(others[0])), others[0][3], "eine Truhe von früher, zum ersten Mal geöffnet: genau, was darin lag");
  setStats(dora, "probe", { luck: 4000 });
  const before = [sum(opened), sum(others[1])];
  open(dora, at(opened), undefined, fn => fn());
  open(dora, at(others[1]), undefined, fn => fn());
  setStats(dora, "probe");
  ok(sum(opened) === before[0], `Die damals geöffnete gibt nicht noch einmal (${before[0]} -> ${sum(opened)})`);
  ok(sum(others[1]) > before[1], `Eine ungeöffnete nimmt jetzt das Glück an (${before[1]} -> ${sum(others[1])})`);
  const loot = bag(dora).getItem(5);
  ok(loot && marked(loot) && word(loot) === was.dora.took, `Die Beute in der Tasche trägt ihr Zeichen (${word(loot)})`);
  equal(Object.values(carried(dora)).filter(text => text.startsWith(CHART.slice(OWN.length))).length, 1, "eine Karte, keine zweite");
  // neue Räume schließen an die alten an
  const rooms = A.plan.rooms(), old = new Set(was.dungeons.A.built), fresh = rooms.find(room => room.floor === 0 && !A.built(room) && [...doorsOf(A.plan, A.index, room)].some(({ link, other }) => link === Link.ARCH && other && old.has(other.id)));
  if (ok(fresh, "kein Raum mehr zu bauen")) {
    await prepareRoom(A, fresh);
    await wait(5);
    const passages = [...doorsOf(A.plan, A.index, fresh)].filter(({ link, other }) => link === Link.ARCH && other && old.has(other.id)), shut = passages.filter(({ cells }) => cells.some(c => A.dimension.getBlock(c)?.typeId === VEIL) || !cells.some(c => A.dimension.getBlock(c)?.isAir));
    ok(A.built(fresh) && passages.length && !shut.length, `Der neue Raum ${fresh.id} schließt an die alten an (${passages.length} Durchgänge, ${shut.length} zu)`);
    dora.teleport(middle(A, fresh));
    ok(await until(() => A.awake(fresh), 80), "und erwacht, sobald sie ihn betritt");
  }
  // hinaus durch das helle Tor
  const exits = room => {
    const { x0, x1, y0, y1, z0, z1 } = boxOf(A.index, room);
    return [...A.dimension.getBlocks(new BlockVolume({ x: x0, y: y0, z: z0 }, { x: x1, y: y1, z: z1 }), { includeTypes: [`${OWN}dungeon_exit`] }, true).getBlockLocationIterator()];
  }, start = A.plan.entry(0), [gate] = exits(start).sort((a, b) => a.y - b.y);
  if (ok(gate, "kein helles Tor in der Ankunft")) {
    dora.teleport({ x: gate.x + 0.5, y: gate.y, z: gate.z + 0.5 });
    ok(await until(() => dora.dimension.id === OVER, 300), "Das helle Tor führt nicht hinaus");
    await wait(20);
    ok(near(dora.location, front("A"), 2.5), `Dora steht vor ihrem Schlund (${short(dora.location)} statt ${short(front("A"))})`);
    ok(bag(dora).getItem(5) && !marked(bag(dora).getItem(5)), "Die Beute gehört ihr");
    equal([A.returnOf(dora) ?? null, Object.values(carried(dora)).some(text => text.startsWith(CHART.slice(OWN.length)))], [null, false], "Rückweg und Karte sind verbraucht");
  }
  const hound = world.getEntity(was.hund?.[0] ?? "");
  ok(hound?.isValid && owns(dora, hound) && hound.nameTag === "Bruno" && near(hound.location, front("A"), 24), `Bruno wartet vor dem Schlund (${short(hound?.location)})`);
  equal(companionsOf(dora).map(([id, c]) => [id, c.t, c.n]), was.gefaehrten, "Doras Gefährten");
  const many = allDungeons().length;
  await wait(45);
  dora.teleport({ x: spotOf("A").x + 0.5, y: spotOf("A").y, z: spotOf("A").z + 0.3 });
  ok(await until(() => A.contains(dora), 400), "Sie kommt wieder hinein");
  await wait(20);
  equal([allDungeons().length, dungeonOf(dora)?.index, dungeonOf(dora)?.mastery], [many, A.index, 2], "und zwar in denselben Dungeon, auf Stufe 2");
  escape(dora);
  await until(() => dora.dimension.id === OVER, 300);
  await wait(45);

  // ---------------------------------------------------------------------------------------------- Der offene Schlund: Vor ihm steht Stufe 3 fest, hinein ging noch niemand
  dora.teleport({ x: spotOf("C").x + 0.5, y: spotOf("C").y, z: spotOf("C").z + 0.3 });
  ok(await until(() => byGate({ d: OVER, ...spotOf("C") })?.contains(dora), 600), "Durch den offenen Schlund geht es nicht hinein");
  const C = byGate({ d: OVER, ...spotOf("C") });
  equal([C?.theme.id(), C?.mastery, C?.own.length], [was.gates.C[1], 3, 5], "Art, Stufe und fünf Flüche");
  await wait(20);
  escape(dora);
  ok(await until(() => dora.dimension.id === OVER, 300) && near(dora.location, front("C"), 2.5), `und wieder heraus (${dora.dimension.id} ${short(dora.location)})`);

  // ---------------------------------------------------------------------------------------------- Manuel wartet vor dem fünften und würfelt noch
  const root = rootOf(dimension, spotOf("E")), manuels = () => dimension.getEntities({ type: `${OWN}dungeon_master`, location: spotOf("E"), maxDistance: 16 });
  attend(root);
  await wait(5);
  equal(manuels().map(e => e.id), was.manuel, "Manuel wartet noch, und nur einer");
  if (manuels()[0]) {
    const [manuel] = manuels();
    dora.teleport({ x: manuel.location.x + 1.5, y: manuel.location.y, z: manuel.location.z });
    await wait(5);
    answers(dora, [2, true]);
    await table(manuel, dora);
    ok(choice(root) > 0, `Man kann bei ihm wählen (Stufe ${choice(root)})`);
  }

  // ---------------------------------------------------------------------------------------------- Emil und Frida: der Wächter
  const warden = guardians(B, 0);
  equal(warden.map(e => [e.id, e.typeId]), [[was.paar.id, was.paar.type]], "derselbe Wächter, und nur einer");
  equal([B.party.map(p => p.name).sort(), B.open(0)], [["Emil", "Frida"], false], "beide sind noch zusammen darin");
  ok(await until(() => B.locked(0), 200), "Das Gitter ist zu");
  if (warden[0]) {
    const boss = bossOf(warden[0]), life = warden[0].getComponent("minecraft:health");
    ok(boss && !["sleep", "slumber"].includes(boss.state), `Er kämpft weiter (${boss?.state}, ${life.currentValue} von ${life.effectiveMax}, damals ${was.paar.share.toFixed(2)})`);
    const blows = await slay(warden[0], emil, 90);
    ok(await until(() => B.open(0), 200), `Er fällt (${blows} Hiebe), und der Weg hinab ist frei`);
    ok(!B.locked(0) && await until(() => B.built(B.plan.entry(1)), 600), "die nächste Ebene entsteht");
    await wait(20);
    for (const me of [emil, frida]) me.teleport(entryOf(B, 1));
    await wait(40);
    ok([emil, frida].every(me => B.contains(me) && B.floorOf(me.location) === 1 && me.dimension.getBlockBelow(me.location, { maxDistance: 6 })), `beide stehen auf der zweiten Ebene (${[emil, frida].map(me => B.floorOf(me.location))})`);
  }
  for (const me of [emil, frida]) escape(me);
  ok(await until(() => [emil, frida].every(me => me.dimension.id === OVER), 300), "beide kommen heim");
  await wait(20);
  ok([emil, frida].every(me => near(me.location, front("B"), 3)), `vor ihren Schlund (${short([emil, frida].map(me => me.location))})`);

  // ---------------------------------------------------------------------------------------------- Gerd: Die Frist läuft weiter, und am Ende stürzt alles ein
  const clock = clockOf(D);
  ok(D.data.doom === was.gerd.doom && clock?.kind === "won" && clock.left > 0 && clock.left <= was.gerd.doom - was.zeit, `Die Frist läuft weiter (${short(clock)}, Ende ${D.data.doom}, damals ${was.gerd.doom})`);
  gerd.removeEffect("resistance");
  D.data.doom = gameTime() + 60;
  ok(await until(() => D.collapsed, 200), "Er stürzt nicht ein");
  await wait(20);
  system.sendScriptEvent("kawprobe:do", JSON.stringify({ name: "Gerd", action: "respawn" }));
  ok(await until(() => gerd.isValid && gerd.dimension.id === OVER && gerd.getComponent("minecraft:health").currentValue > 0, 300), `Gerd erwacht nicht draußen (${gerd.dimension.id})`);
  await wait(30);
  ok(near(gerd.location, front("D"), 3), `Gerd steht vor seinem Schlund (${short(gerd.location)})`);
  ok(await until(() => D.buried && !door("D").length, 200), `Der Schlund ist nicht verschüttet (${door("D").length} Blöcke offen)`);

  for (const id of area) world.tickingAreaManager.removeTickingArea(id);
  system.clearRun(sweeper);
  dimension.runCommand("tickingarea remove nachlass");
  say("fertig");
}, { seconds: 300 });
