// Was übersteht das Ende einer Sitzung? Der Server hält dreimal an und startet mit derselben Welt neu (tools/bds.sh): mitten in der Blutmondnacht mit einem
// brennenden Wald, mitten in der Finsternis, mitten im Lichterfest mit einem schlafenden Vampir. Jedes Mal muss alles genau dort weitergehen.
// Läuft nur, wenn man sie nennt: --proben ereignisse_neustart
import { ItemStack, world } from "@minecraft/server";
import { answer } from "../../core/bus.js";
import { bloodMoonDay, clockAhead, day, eclipseDay, time } from "../../events/clock.js";
import { isBloodMoon } from "../../events/bloodmoon.js";
import { nextStart, season } from "../../events/calendar.js";
import { isEclipse } from "../../events/eclipse.js";
import { forgetTrail, trail, trailOf } from "../../events/expedition/index.js";
import { running } from "../../events/frame.js";
import { checkSeason } from "../../events/seasons.js";
import { occupiedBy, partsOf } from "../../events/vampire/coffin.js";
import { lay, VAMPIRE, wake } from "../../events/vampire/mob.js";
import { fogOf } from "../../events/veil.js";
import { snowfall } from "../../events/weather.js";
import { blazes, flames, forgetBlazes, forgetShelter, strikeAt } from "../../events/wildfire.js";
import { feast, jump, listen } from "../lib/ereignisse.js";
import { probe } from "../lib/probe.js";

const ROUND = "kaw:probe_neustart", BAD = "kaw:probe_neustart_schlecht", SNOW = "kaw:probe_neustart_schnee", TRAIL = { x: 420, y: 70, z: -380 };
// (gleich beim Laden: Das erste Nachsehen kommt vor der Probe)
const heard = listen("blood_moon", "eclipse", "festival");
answer("festival_places", () => (world.getDynamicProperty(ROUND) !== undefined && running("festival") ? [{ x: 0, y: 120, z: 0, name: "Probedorf" }] : []));
const first = (test, from = 1) => {
  for (let d = from; ; d++) if (test(d)) return d;
};

probe("Ereignisse: Neustart", async ({ ok, equal, player, dimension, at, wait }) => {
  const round = world.getDynamicProperty(ROUND) ?? 0, bad = JSON.parse(world.getDynamicProperty(BAD) ?? "[]"), start = [...heard];
  const check = (is, wanted, text) => {
    const good = JSON.stringify(is) === JSON.stringify(wanted);
    console.warn(`[KAW] BEFUND ${good ? "gut" : "SCHLECHT"}: ${text}${good ? "" : `: ${JSON.stringify(is)} statt ${JSON.stringify(wanted)}`}`);
    if (!good) bad.push(text);
  };
  const again = async () => {
    world.setDynamicProperty(ROUND, round + 1);
    world.setDynamicProperty(BAD, JSON.stringify(bad));
    await wait(110);                                  // so lange kann es dauern, bis alles auf der Platte ist
    world.setDynamicProperty(SNOW, snowfall()?.left);
    console.warn("[KAW] NEUSTART");
    await wait(4000);
  };
  // (Baum und Sarg stehen neben der Platte der Proben: Die wird vor jeder Runde neu gelegt)
  const yard = { x: at.x + 26, y: at.y, z: at.z };
  const fill = (dx0, y0, dz0, dx1, y1, dz1, what) => dimension.runCommand(`fill ${yard.x + dx0} ${yard.y + y0} ${yard.z + dz0} ${yard.x + dx1} ${yard.y + y1} ${yard.z + dz1} ${what}`);
  for (let i = 0; i < 60 && ![[-8, -8], [8, -8], [-8, 8], [8, 8]].every(([dx, dz]) => dimension.getBlock({ x: yard.x + dx, y: yard.y, z: yard.z + dz })); i++) await wait(5);
  const here = type => dimension.getEntities({ type: `kingdomsatwar:festival_${type}` }).length;
  const { me, act } = await player();

  if (round === 0) {
    await jump(first(bloodMoonDay), 15000, wait);
    trailOf(TRAIL);
    fill(-8, -1, -8, 8, -1, 8, "stone");
    fill(-8, 0, -8, 8, 12, 8, "air");
    fill(-4, 2, -4, 4, 6, 4, `oak_leaves ["persistent_bit"=false,"update_bit"=false]`);
    fill(0, 0, 0, 0, 5, 0, "oak_log");
    fill(-2, -1, -2, 2, -1, 2, "grass_block");
    forgetShelter();
    strikeAt(dimension, { x: yard.x + 1, y: yard.y + 6, z: yard.z + 1 });
    await wait(20);
    check([isBloodMoon(), blazes().length, flames() > 0], [true, 1, true], "Blutmond und Waldbrand beginnen");
    return again();
  }
  if (round === 1) {
    check([isBloodMoon(), start.filter(h => h.startsWith("blood_moon"))], [true, ["blood_moon:start:resumed"]], "der Blutmond scheint weiter, ohne neuen Titel");
    await wait(25);
    check(fogOf(me), "blood_moon", "wer dazukommt, sieht ihn");
    const burning = flames();
    check([blazes().length, burning > 0], [1, true], `der Wald brennt weiter (${burning} Flammen)`);
    check(trail(trailOf(TRAIL))?.camps.length, 1, "die Spur der Expedition");
    forgetBlazes();
    forgetTrail(trailOf(TRAIL));
    fill(-8, 0, -8, 8, 12, 8, "air");
    await jump(first(eclipseDay), 4405, wait, 24);
    check([isEclipse(), clockAhead()], [true, 13000], "Finsternis");
    return again();
  }
  if (round === 2) {
    const d = first(eclipseDay);
    check([isEclipse(), clockAhead(), day(), Math.floor(time() / 200), start.filter(h => h.startsWith("eclipse"))], [true, 13000, d, 22, ["eclipse:start:resumed"]], "die Finsternis dauert an, die wahre Zeit ist bekannt");
    await jump(d, 5605 + 13000, wait, 8);
    check([isEclipse(), clockAhead(), Math.floor(world.getTimeOfDay() / 100)], [false, 0, 56], "danach steht die Uhr richtig");
    // Winter: Lichterfest; im Sarg schläft einer
    await jump(nextStart("winter"), 2000, wait);
    checkSeason();
    await jump(feast("lights"), 2000, wait);
    checkSeason();
    fill(-8, -1, -8, 8, -1, 8, "stone");
    const spot = { x: yard.x, y: yard.y, z: yard.z };
    me.teleport({ x: spot.x - 0.5, y: spot.y, z: spot.z - 1.5 });
    await wait(5);
    me.getComponent("minecraft:inventory").container.setItem(0, new ItemStack("kingdomsatwar:coffin"));
    await act("useOnBlock", 0, { ...spot, y: at.y - 1 }, "Up");
    await wait(4);
    const parts = partsOf(dimension.getBlock(spot)), guest = dimension.spawnEntity(VAMPIRE, { x: spot.x + 4.5, y: spot.y, z: spot.z + 4.5 });
    guest.nameTag = "Vlad";
    await wait(2);
    lay(guest, { coffin: `${parts.head.x},${parts.head.y},${parts.head.z}` });
    check([running("festival")?.id, here("pole"), here("garland"), season(), snowfall()?.left > 20000, [...occupiedBy.values()]], ["lights", 8, 8, "winter", true, ["Vlad"]], "Lichterfest im Schnee, ein Vampir im Sarg");
    await wait(500);                                  // (es schneit eine Weile: Nach dem Neustart darf es nicht von vorn beginnen)
    return again();
  }
  check([running("festival")?.id, start.filter(h => h.startsWith("festival") && !h.includes("square"))], ["lights", ["festival:start:resumed"]], "das Fest geht weiter");
  await wait(25);
  check([here("pole"), here("garland"), snowfall()?.left > 20000, season()], [8, 8, true, "winter"], "Masten stehen noch, keiner doppelt; es schneit weiter");
  const left = snowfall()?.left, before = world.getDynamicProperty(SNOW);
  check(left <= before, true, `der Schneefall beginnt nicht von vorn (vorher noch ${before} Ticks, jetzt ${left})`);
  const [[key, name] = []] = [...occupiedBy], head = key && Object.fromEntries(key.split(",").map((v, i) => ["xyz"[i], Number(v)]));
  const lid = () => dimension.getBlock(head)?.permutation.getState("kaw:occupied"), closed = head && lid(), woken = key && wake(key, me);
  check([name, closed, woken?.nameTag, head && lid()], ["Vlad", true, "Vlad", false], "der Vampir schläft noch in seinem Sarg, ein Hieb weckt ihn");
  woken?.remove();
  await jump(day(), 17510, wait);
  check([here("pole"), here("garland"), running("festival") ?? null], [0, 0, null], "danach ist der Schmuck fort");
  fill(-8, -1, -8, 8, 12, 8, "air");
  equal(bad, [], "Befunde aus allen Runden (siehe BEFUND)");
  ok(round === 3, `Runde ${round}`);
  for (const id of [ROUND, BAD, SNOW]) world.setDynamicProperty(id, undefined);
}, { seconds: 120 });
