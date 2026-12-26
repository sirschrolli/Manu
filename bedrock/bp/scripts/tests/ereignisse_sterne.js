// Sternbilder und Fernrohr, die Wilde Jagd.
import { ItemStack, world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { CONSTELLATIONS } from "../data/events.js";
import { level } from "../core/effects.js";
import { marked } from "../core/screen.js";
import { DAY } from "../events/clock.js";
import { ARTS } from "../events/hunt/arts.js";
import { allHunts, startHunt } from "../events/hunt/index.js";
import { storm } from "../events/hunt/hunt.js";
import { forceStars, openChart, schedule, starDirection, starsOf, tonight } from "../events/stars.js";
import { jump, life, listen, rewind } from "./lib/ereignisse.js";
import { pretendDevice } from "../core/device.js";
import { decides } from "../core/menu.js";
import { PAGES } from "../data/windows.js";
import { answers, probe } from "./lib/probe.js";

probe("Sternbilder", async ({ ok, equal, player, wait }) => {
  const { me, act } = await player();
  const before = world.getAbsoluteTime();
  // der Kalender: in achtzehn Nächten jedes genau einmal
  const seen = [], counts = [];
  for (let n = 36; n < 54; n++) {
    seen.push(...schedule(n));
    counts.push(schedule(n).length);
  }
  equal([new Set(seen).size, seen.length, counts.filter(c => c === 2).length, counts.filter(c => !c).length], [18, 18, 5, 5], "Himmelskalender");
  const heard = listen("feat");
  await jump(40, 18000, wait);
  forceStars(["dragon", "ship"]);
  equal(tonight().map(i => CONSTELLATIONS[i].id), ["dragon", "ship"], "heute Nacht");
  me.getComponent("minecraft:inventory").container.setItem(0, new ItemStack("minecraft:spyglass"));
  const look = async id => {
    const dir = starDirection(CONSTELLATIONS.findIndex(c => c.id === id)), eye = me.getHeadLocation();
    ok(dir.y > 0.3, `${id} steht zu tief: ${dir.y}`);
    await act("lookAt", { x: eye.x + dir.x * 50, y: eye.y + dir.y * 50, z: eye.z + dir.z * 50 });
    await wait(5);
    await act("use", 0);
    await wait(18);
    const [head, code] = marked(me, "kaw:blick") ?? [];
    ok(/^k[12]0x0[1-9]/.test(head) && code?.startsWith("§"), `${id}: Tafel im Fernrohr, der Faden füllt sich (${head})`);
    await wait(37);
    equal(marked(me, "kaw:blick")?.[0], "k20x0000", `${id}: der Faden ist voll, nun kennt er es`);
    await act("stopUse");
    await wait(2);
    equal(marked(me, "kaw:blick"), undefined, `${id}: abgesetzt`);
  };
  await look("dragon");
  equal(starsOf(me), { found: ["dragon"], night: 40, blessing: "dragon" }, "gefunden und gesegnet");
  ok((me.getEffect("fire_resistance")?.duration ?? 0) > 5000, `Segen bis zum Morgen: ${me.getEffect("fire_resistance")?.duration}`);
  await look("ship");
  ok(!me.getEffect("water_breathing"), "zweiter Segen in derselben Nacht");
  equal(heard, ["adventure/constellation", "adventure/all_constellations/dragon", "adventure/constellation", "adventure/all_constellations/ship", "adventure/star_hour"], "Fortschritte");
  // die Sternkarte: gezeichnet der Himmel mit allen achtzehn, am Handy die Liste
  const pages = [];
  decides(me, window => void pages.push([window.page, window.buttons.length]));
  await openChart(me);
  pretendDevice(me, "Touch");
  answers(me, [0, 0]);
  await openChart(me);
  decides(me, window => void pages.push([window.page, window.buttons.length]));
  await openChart(me);
  pretendDevice(me);
  equal([pages[0], pages[1][0] !== PAGES.sky, pages[1][1] > 3], [[PAGES.sky, 0], true, true], "Sternkarte: am Bildschirm der Himmel (nur zum Ansehen), am Handy eine Liste");
  forceStars();
  await rewind(before, wait);
}, { seconds: 25 });

probe("Wilde Jagd", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const before = world.getAbsoluteTime();
  await jump(20, 18000, wait);
  const heard = listen("wild_hunt", "feat");
  storm.forced = true;
  // geduckt: Sie zieht vorüber
  await act("sneak", true);
  let hunt = startHunt(me);
  ok(hunt, "keine Jagd");
  await wait(5);
  equal([hunt.riders.length, hunt.hounds.length, hunt.phase], [2, 3, "ride"], "Gefolge");
  const from = { ...hunt.lord.at };
  await wait(20);
  const gone = Math.hypot(hunt.lord.at.x - from.x, hunt.lord.at.z - from.z);
  ok(gone > 11 && gone < 18, `reitet ${gone.toFixed(1)} Blöcke in 20 Ticks`);
  for (let i = 0; i < 60 && hunt.phase === "ride"; i++) await wait(4);
  equal([hunt.phase, hunt.awake], ["leave", false], "übersieht, wer sich duckt");
  ok(heard.includes("adventure/lie_low"), `Lohn fürs Ducken: ${heard}`);
  // aufrecht: Die nächste wittert ihn (die erste verweht derweil)
  await act("sneak", false);
  hunt = startHunt(me);
  for (let i = 0; i < 40 && hunt.phase === "ride"; i++) await wait(4);
  equal([hunt.phase, hunt.awake, hunt.prey?.id === me.id], ["hunt", true, true], "gewittert");
  me.addEffect("resistance", 600, { amplifier: 1, showParticles: false });
  const lost = [];
  for (const name of ["charge", "bolt", "horn"]) {
    life(me).resetToMaxValue();
    hunt.art = undefined;
    // (der Sturmritt reicht gut zwanzig Blöcke weit: von nahem muss er treffen)
    if (name === "charge") hunt.lord.entity.teleport({ x: me.location.x + 10, y: me.location.y + 5, z: me.location.z });
    await wait(1);
    hunt.begin(name);
    const packs = hunt.hounds.length, hp = life(me).currentValue;
    for (let i = 0; i < 60 && hunt.art; i++) await wait(1);
    lost.push(`${name} ${(hp - life(me).currentValue).toFixed(1)}`);
    if (name === "horn") equal(hunt.hounds.length, packs + 2, "zwei Hunde mehr");
    else ok(hp - life(me).currentValue > 2, `${name} trifft den Stehenden nicht: ${lost.at(-1)}`);
  }
  console.warn(`[KAW] Wilde Jagd: ${lost.join(", ")}`);
  // Rage und Griff
  life(me).resetToMaxValue();
  life(hunt.lord.entity).setCurrentValue(80);
  await wait(3);
  ok(hunt.enraged, "keine Rage");
  hunt.art = undefined;
  // (auch der Sturzflug zum Griff reicht nur gut fünfzehn Blöcke weit)
  hunt.lord.entity.teleport({ x: me.location.x + 6, y: me.location.y + 5, z: me.location.z });
  await wait(1);
  hunt.begin("snatch");
  let high = me.location.y;
  for (let i = 0; i < 60 && hunt.art; i++) {
    await wait(1);
    high = Math.max(high, me.location.y);
  }
  ok(high > at.y + 4, `reißt ihn nur auf ${(high - at.y).toFixed(1)} Blöcke Höhe`);
  // er fällt: Alles zerstiebt
  life(me).resetToMaxValue();
  hunt.lord.entity.applyDamage(900, { cause: "entityAttack", damagingEntity: me });
  for (let i = 0; i < 16 && allHunts().length; i++) await wait(5);
  equal([allHunts().length, heard.at(-1), dimension.getEntities({ families: ["undead"], location: at, maxDistance: 90 }).length], [0, "wild_hunt:end", 0], "Ende: alle verweht");
  storm.forced = undefined;
  await rewind(before, wait);
  void ask, ARTS, DAY, level;
}, { seconds: 60 });
