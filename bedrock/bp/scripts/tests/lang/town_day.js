// Ein ganzer Tag in einer Siedlung mit sechzehn Bürgern, am Stück und vierfach gerafft (sechs Minuten): Arbeiten alle, bleibt niemand hängen, wird das
// Haus fertig, sagt der Baumeister beim nächsten, was fehlt – und liegen nachts alle im Bett und sind am Morgen wieder bei der Arbeit?
// Läuft nur, wenn man sie nennt: --proben town_day
import { system, world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { bloodMoonDay, eclipseDay } from "../../events/clock.js";
import { isFeastDay } from "../../events/festival.js";
import { around } from "../lib/umgebung.js";
import { endTown, newTown, raise, storage } from "../lib/siedlung.js";
import { course, tally, trouble, walking } from "../../core/walk.js";
import { bodyOf } from "../../core/mind.js";
import { dist } from "../../core/vec.js";
import { citizensOf, idleReason, spawnCitizen, workHours } from "../../town/citizens.js";
import { rescues } from "../../town/catchup.js";
import { tally as builders } from "../../town/jobs/builder.js";
import { cropsOf, withAge } from "../../town/jobs/farmer.js";
import { grow } from "../../town/jobs/lumberjack.js";
import { bounds, inside as within } from "../../town/plans.js";
import { startSite } from "../../town/sites.js";
import { signed } from "../../town/signs.js";
import { P, clock, today } from "../../town/state.js";
import { containerAt, countItem, houseChest, pantry, stock, takeItem } from "../../town/storage.js";
import { lack, workOf } from "../../town/work.js";

const FAST = 4, DAY = 24000;
const PEOPLE = ["builder", "builder", "farmer", "farmer", "farmer", "lumberjack", "lumberjack", "miner", "miner", "miner", "miner", "smith", "merchant", "merchant", "innkeeper", "glassblower"];
const HOUSES = [["field", 0], ["field", 1], ["field", 3], ["lumber_hut", 1], ["townhouse", 0], ["mine", 1], ["mine", 1], ["townhouse", 1], ["smithy", 1], ["market", 1], ["tavern", 1], ["lumber_hut", 3], ["glassworks", 1], ["townhouse", 0]];

const round = p => `${p.x.toFixed(1)} ${p.y.toFixed(1)} ${p.z.toFixed(1)}`;
const say = text => console.warn(`[KAW] ${text}`);

probe("town_day", async ({ ok, player, dimension, at, wait }) => {
  const errors = [], shout = console.error;
  console.error = (...words) => void (errors.push(words.join(" ").slice(0, 300)), shout(...words));
  // (zwei gewöhnliche Tage: Eine Sonnenfinsternis stellt die Uhr auf Mitternacht, an Festtagen ruht die Arbeit)
  let eve = 10;
  while ([1, 2].some(n => isFeastDay(eve + n) || bloodMoonDay(eve + n) || eclipseDay(eve + n))) eve++;
  world.setAbsoluteTime(DAY * eve + 23400);
  const { me } = await player({ mode: "Creative", at: { x: at.x + 0.5, y: at.y + 12, z: at.z + 0.5 } });
  await wait(100);
  for (let y = at.y - 6; y < at.y; y++) dimension.runCommand(`fill ${at.x - 40} ${y} ${at.z - 40} ${at.x + 40} ${y} ${at.z + 40} ${y === at.y - 1 ? "grass_block" : "stone"}`);
  const town = newTown(me, dimension, { x: at.x, y: at.y, z: at.z }, "Tagwerk");
  storage(town, dimension, { x: at.x, y: at.y, z: at.z + 2 }, [...Array(6).fill(["oak_planks", 64]), ["oak_planks", 40], ...Array(6).fill(["cobblestone", 64]), ["raw_iron", 4], ["coal", 32], ["bread", 64], ["bread", 64], ["bread", 64]]);
  storage(town, dimension, { x: at.x + 1, y: at.y, z: at.z + 2 }, []);
  const place = [-27, -9, 9, 27];
  for (let i = 0; i < HOUSES.length; i++) {
    const [type, d] = HOUSES[i];
    const b = await raise(town, { type, d, r: i % 4, at: [at.x + place[i % 4], at.y, at.z + place[Math.floor(i / 4)]] }, wait);
    if (type === "field") for (const c of cropsOf(b)) {
      const block = dimension.getBlock(c);
      if (block?.typeId === c.piece.id && Math.random() < 0.7) block.setPermutation(withAge(block.permutation, 7));
    }
  }
  ok(town.buildings.length === HOUSES.length, `Nur ${town.buildings.length} Gebäude stehen`);
  // zwei Baustellen: für das erste Haus reicht das Lager, für das zweite nicht
  const plots = [{ type: "house", d: 8, r: 0, at: [at.x + 9, at.y, at.z + 27] }, { type: "house", d: 3, r: 0, at: [at.x + 27, at.y, at.z + 27] }];
  // (Fällen darf ein Holzfäller nur, was höchstens 24 Blöcke von seiner Hütte und auf niemandes Grund steht, so auch in Java. Von zwölf irgendwo gewachsenen Eichen sind das im Mittel drei und manchmal
  // keine, siehe siedlung_baeume.js: Darum stehen die ersten sechs dort, wo er sie holen kann. Sonst entschiede der Würfel, ob diese Probe grün ist)
  const huts = town.buildings.filter(b => b.type === "lumber_hut"), handy = p => huts.some(hut => Math.max(Math.abs(p.x - hut.at[0]), Math.abs(p.z - hut.at[2])) <= 24) && !town.buildings.concat(plots).some(b => within(bounds(b), p, 1));
  let trees = 0;
  for (let i = 0; i < 400 && trees < 12; i++) {
    const p = { x: at.x + Math.round(Math.random() * 70 - 35), y: at.y, z: at.z + Math.round(Math.random() * 70 - 35) };
    if ((trees >= 6 || handy(p)) && !town.buildings.some(b => Math.hypot(b.at[0] - p.x, b.at[2] - p.z) < 8) && Math.hypot(p.x - at.x, p.z - at.z) > 6 && grow(dimension, p, "minecraft:oak_sapling")) trees++;
  }
  const [first] = plots.map(b => startSite(town, b));
  for (let i = 0; i < 220; i++) workOf(town, first).apply(i, false);      // ein angefangenes Haus: Es soll noch am selben Tag fertig werden
  for (const id of PEOPLE) {
    const p = spawnCitizen(town, id);
    if (p) p.fed = today();
    await wait(2);
  }
  await wait(40);
  const crew = () => citizensOf(town);
  say(`Tag ${today()}: ${town.people.length} Leute, ${town.people.filter(p => p.bed).length} mit Bett, ${town.people.filter(p => p.work).length} mit Werkstatt, ${trees} Bäume, braucht ${workOf(town, first).demand()}, Lager ${stock(town)}`);
  ok(town.people.filter(p => p.bed).length === 16, "Nicht jeder hat ein Bett");
  const before = { logs: countItem(town, "minecraft:oak_log"), food: pantry(town), coal: countItem(town, "minecraft:coal"), iron: countItem(town, "minecraft:iron_ingot") };

  // ---- der Tag: jede halbe Sekunde nachsehen
  const seen = new Map(), hung = [], idle = {}, busy = {}, start = system.currentTick, from = today();
  const mark = { bed: 0, late: 0, up: 0, awake: [] };
  let lacked = false, finished = 0, tick = 0;
  const phases = {}, steps = workOf(town, first).total, built = { ...builders };
  // was dazukommt, zählt – auch wenn der Baumeister es gleich verbaut
  const WATCHED = { logs: "minecraft:oak_log", coal: "minecraft:coal", stone: "minecraft:cobblestone" }, last = {}, brought = { logs: 0, coal: 0, stone: 0 };
  const tallyUp = () => {
    for (const [what, id] of Object.entries(WATCHED)) {
      const n = countItem(town, id);
      if (n > (last[what] ?? n)) brought[what] += n - last[what];
      last[what] = n;
    }
  };
  const block = p => dimension.getBlock(p)?.typeId.replace("minecraft:", "");
  const near = p => { const box = town.buildings.concat(town.sites).find(b => Math.hypot(b.at[0] - p.x, b.at[2] - p.z) < 11); return box ? `${box.type}/${box.d} r${box.r} an ${(p.x - box.at[0]).toFixed(1)} ${(p.y - box.at[1]).toFixed(1)} ${(p.z - box.at[2]).toFixed(1)}` : round(p); };
  trouble.tell = (walk, what) => {
    const body = bodyOf(walk.entity), p = walk.from ?? walk.entity.location;
    say(`Mühe um ${clock()}: ${body?.me?.job} (${body?.doing}) ${what}; stand bei ${near(p)} auf ${block({ ...p, y: p.y - 0.2 })}/${block(p)}, Ziel ${near(walk.to)} ${block(walk.to)}, Reichweite ${walk.reach}, erreichbar ${walk.reached}, Punkt ${walk.index}/${walk.points?.length}, seit ${system.currentTick - walk.since}`);
  };
  rescues.tell = (_, work, builders) => say(`Angeschoben (${builders.map(b => b.phase)}) um ${clock()} bei ${work.site.n}+${work.done.size}/${work.total}: Front ${work.front.slice(0, 3).map(f => `${f.i}@${near(f)} ${work.piece(f.i)?.id} m${f.m} hängt ${f.hangs}`)}; ${builders.map(b => `${b.doing} ${b.idle ?? ""} bei ${near(b.entity.location)} auf ${block({ ...b.entity.location, y: b.entity.location.y - 0.2 })} mit ${b.me.mat}, geht ${walking(b.entity)} nach ${course(b.entity) && near(course(b.entity).to)}, hat ${[...work.taken].filter(([, who]) => who === b.id).map(([i]) => i)}`).join(" | ")}`);
  const timer = system.runInterval(() => world.setAbsoluteTime(world.getAbsoluteTime() + FAST), 1);
  const check = () => {
    for (const body of crew()) {
      const p = { ...body.entity.location }, w = seen.get(body.id) ?? { at: p, still: 0 };
      seen.set(body.id, w);
      if (!walking(body.entity) || dist(p, w.at) > 0.4) w.at = p, w.still = 0;
      else if (++w.still === 16) {
        const c = course(body.entity);
        hung.push(`${body.me.name} (${body.me.job}, ${body.doing}) um ${clock()} bei ${round(p)} auf ${dimension.getBlock({ ...p, y: p.y - 0.2 })?.typeId}, Ziel ${c && round(c.to)}, Punkt ${c?.index}/${c?.points?.length} (${c?.points?.[c.index] && round(c.points[c.index])}), sucht ${!!c?.pending}, ${around(body.entity)}`);
      }
      if (!workHours(body.me)) continue;
      if (body.me.job === "builder" && !finished) phases[body.phase ?? body.doing] = (phases[body.phase ?? body.doing] ?? 0) + 1;
      const why = idleReason(town, body.me, body), job = body.me.job;
      if (why) (idle[job] ??= {})[why] = (idle[job][why] ?? 0) + 1;
      busy[job] = (busy[job] ?? 0) + 1;
    }
  };
  try {
    // (wird das erste Haus erst abends fertig, zeigt sich am zweiten erst am Vormittag darauf, was fehlt)
    while (world.getAbsoluteTime() < DAY * (from + 2) + (lacked ? 3000 : 8000) && system.currentTick - start < 9000) {
      await wait(10);
      tick++;
      check();
      tallyUp();
      const time = world.getAbsoluteTime() - DAY * (from + 1);
      if (town.buildings.length > HOUSES.length && !finished) {
        finished = clock();
        say(`Haus fertig um ${finished}, nach ${system.currentTick - start} Ticks`);
        // (was jetzt noch da ist, nimmt jemand heraus: Waren Holzfäller und Bergleute fleißig, fehlte dem Baumeister beim zweiten Haus sonst nichts)
        for (const id of ["minecraft:oak_planks", "minecraft:oak_log", "minecraft:cobblestone"]) takeItem(town, id, countItem(town, id));
      }
      if (!lacked && town.sites[0] !== first && town.sites[0]?.wait !== undefined) {
        lacked = true;
        await wait(10);
        const builders = crew().filter(b => b.me.job === "builder");
        say(`Baumeister wartet um ${clock()}: fehlt ${lack(town, town.sites[0])}, über dem Banner ${signed(`lack ${town.id}`)}, über ihm ${builders.map(b => signed(`lack ${b.id}`))}`);
        ok(signed(`lack ${town.id}`) && builders.some(b => signed(`lack ${b.id}`)), "Niemand sieht, was dem Baumeister fehlt");
        // jemand bringt es: Dann geht es weiter
        tallyUp();
        storage(town, dimension, { x: at.x + 2, y: at.y, z: at.z + 2 }, [["iron_ingot", 64], ["cobblestone", 64], ["cobblestone", 64], ["cobblestone", 64], ["cobblestone", 64], ["oak_planks", 64], ["oak_planks", 64], ["oak_planks", 64]]);
        for (const [what, id] of Object.entries(WATCHED)) last[what] = countItem(town, id);
      }
      const lying = crew().filter(b => b.resting === 1).length;
      if (time > 13500 && time < 13600) mark.bed = Math.max(mark.bed, lying);
      if (time > 15500 && time < 23000 && !mark.late) {
        mark.late = lying;
        mark.awake = crew().filter(b => b.resting !== 1).map(b => `${b.me.name} (${b.me.job}, ${b.doing}) bei ${round(b.entity.location)}, Bett ${b.me.bed}`);
        for (const b of crew()) if (b.resting === 1 && dist(b.entity.location, P(b.me.bed)) > 2.5) mark.awake.push(`${b.me.name} liegt nicht im eigenen Bett`);
      }
      if (tick % 60 === 0) say(`${time}: ${crew().map(b => `${b.me.job.slice(0, 5)} ${b.doing?.replace(/^arbeit .*/, "arbeitet")}${b.idle ? `(${b.idle})` : ""}`).join(", ")}`.slice(0, 700));
    }
  } finally {
    system.clearRun(timer);
    trouble.tell = rescues.tell = undefined;
    console.error = shout;
  }
  const working = crew().filter(b => b.doing?.startsWith("arbeit")).length;
  const after = { logs: countItem(town, "minecraft:oak_log"), food: pantry(town), coal: countItem(town, "minecraft:coal"), iron: countItem(town, "minecraft:iron_ingot") };
  say(`im Bett um 13500: ${mark.bed}, um 15500: ${mark.late}; am nächsten Vormittag arbeiten ${working}; Lager vorher ${JSON.stringify(before)}, nachher ${JSON.stringify(after)}`);
  say(`Müßig (halbe Sekunden): ${JSON.stringify(idle)} von ${JSON.stringify(busy)}`);
  say(`Baumeister am ersten Haus (${steps} Schritte, halbe Sekunden je Tätigkeit): ${JSON.stringify(phases)}, ${JSON.stringify(Object.fromEntries(Object.entries(builders).map(([k, n]) => [k, n - built[k]])))}`);
  say(`Gehen: ${JSON.stringify(tally)}, Baustelle angeschoben ${rescues.count}-mal, Gebäude ${town.buildings.length}, Baustellen ${town.sites.length}`);
  for (const line of hung.slice(0, 20)) say(`hängt: ${line}`);
  ok(!hung.length, `${hung.length}-mal blieb jemand acht Sekunden lang hängen`);
  ok(mark.late === 16, `Um 15500 liegen nur ${mark.late} von 16 im Bett: ${mark.awake.slice(0, 5).join("; ")}`);
  ok(working >= 15, `Am nächsten Morgen arbeiten nur ${working}`);
  ok(finished > 0, `Das Haus wurde nicht fertig (${workOf(town, first).fraction})`);
  // (für das erste Haus reicht das Lager: Trägt der eine Baumeister alles bei sich, teilen sie, statt zu behaupten, es fehle etwas)
  ok(!phases["wartet auf Baustoffe"], `Ein Baumeister wartete ${(phases["wartet auf Baustoffe"] ?? 0) / 2} s auf Baustoffe, obwohl genug da war`);
  ok(lacked, "Der Baumeister hat beim zweiten Haus nichts vermisst");
  ok(town.people.length === 16, `${16 - town.people.length} Leute sind verschwunden`);
  say(`Dazugekommen: ${JSON.stringify(brought)}`);
  const inside = type => town.buildings.filter(b => b.type === type).map(b => houseChest(town, b)).filter(Boolean).map(p => containerAt(dimension, p))
    .reduce((n, box) => n + [...Array(box.size).keys()].reduce((m, i) => m + (box.getItem(i)?.amount ?? 0), 0), 0), wood = inside("lumber_hut");
  ok(brought.logs + wood > 10, `Die Holzfäller haben nur ${brought.logs} Stämme ins Lager gebracht, in ihren Truhen liegen ${wood} Stück`);
  ok(after.food > before.food - 16 * 6 * 2, "Die Bauern haben nichts gebracht");
  const dug = inside("mine");
  ok(brought.stone + brought.coal + dug > 20, `Die Bergleute haben nur ${brought.stone} Bruchstein und ${brought.coal} Kohle ins Lager gebracht, in ihrer Truhe liegen ${dug} Stück`);
  ok(!errors.length, `Fehler: ${errors.slice(0, 3).join(" | ")}`);
  endTown(town);
}, { seconds: 540 });
