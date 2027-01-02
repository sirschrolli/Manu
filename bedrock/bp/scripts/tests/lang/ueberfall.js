// Nachts kommen drei Banditen in eine schlafende Siedlung: Finden sie in die Häuser? Bleiben die Türen zu? Wer überlebt?
// Läuft nur, wenn man sie nennt: --proben ueberfall (etwa 5 Minuten)
import { world } from "@minecraft/server";
import { bodyOf } from "../../core/mind.js";
import { citizensOf, spawnCitizen } from "../../town/citizens.js";
import { alarm } from "../../town/life.js";
import { bounds, inside } from "../../town/plans.js";
import { clock, today } from "../../town/state.js";
import { probe } from "../lib/probe.js";
import { endTown, newTown, raise, storage } from "../lib/siedlung.js";

const say = text => console.warn(`[KAW] ${text}`), round = p => `${p.x.toFixed(0)} ${p.y.toFixed(0)} ${p.z.toFixed(0)}`;

probe("ueberfall", async ({ ok, player, dimension, at, wait }) => {
  world.setTimeOfDay(11000);
  const { me } = await player({ mode: "Creative", at: { x: at.x + 0.5, y: at.y + 12, z: at.z + 0.5 } });
  dimension.runCommand(`fill ${at.x - 36} ${at.y - 1} ${at.z - 36} ${at.x + 36} ${at.y - 1} ${at.z + 36} grass_block`);
  const town = newTown(me, dimension, { ...at }, "Schlafdorf");
  storage(town, dimension, { x: at.x, y: at.y, z: at.z + 2 }, [["bread", 64]]);
  const homes = [];
  for (const [type, d, x, z] of [["house", 8, -14, -12], ["house", 3, 14, -12], ["townhouse", 0, -14, 12], ["smithy", 1, 14, 12]]) homes.push(await raise(town, { type, d, r: 0, at: [at.x + x, at.y, at.z + z] }, wait));
  for (const job of ["builder", "smith", "builder", "builder", "builder", "builder"]) {
    const p = spawnCitizen(town, job);
    if (p) p.fed = today();
    await wait(2);
  }
  const all = town.people.length;
  world.setTimeOfDay(12600);
  for (let i = 0; i < 120 && citizensOf(town).some(b => b.resting !== 1 && b.me.bed); i++) await wait(20);
  const doors = homes.flatMap(b => {
    const box = bounds(b), found = [];
    for (let x = box.x0; x <= box.x1; x++) for (let y = box.y0; y <= box.y1; y++) for (let z = box.z0; z <= box.z1; z++) if (/door$/.test(dimension.getBlock({ x, y, z })?.typeId ?? "") && !/trapdoor/.test(dimension.getBlock({ x, y, z }).typeId)) found.push({ x, y, z });
    return found;
  }), open = () => doors.filter(p => (dimension.getBlock(p)?.permutation.getState("open_bit") ?? dimension.getBlock(p)?.permutation.getState("kaw:open")) === true).length;
  say(`Um ${clock()} schlafen ${citizensOf(town).filter(b => b.resting === 1).length} von ${all}, ${doors.length} Türhälften, ${open()} offen`);
  const gang = [["bandit", 24, 0], ["bandit", -24, 4], ["bandit_archer", 2, -26]].map(([id, x, z]) => dimension.spawnEntity(`kingdomsatwar:${id}`, { x: at.x + x, y: at.y, z: at.z + z }));
  const heard = [], hurts = world.afterEvents.entityHurt.subscribe(({ hurtEntity, damage, damageSource: { cause, damagingEntity } }) => {
    if (hurtEntity.typeId !== "kingdomsatwar:citizen") return;
    const body = bodyOf(hurtEntity), b = homes.find(home => inside(bounds(home), hurtEntity.location)), foe = damagingEntity?.isValid && damagingEntity;
    heard.push(`${clock()}: ${body?.me?.name} (${body?.doing}, ruht ${body?.resting}, ${b ? `im ${b.type}` : "draußen"}) ${damage.toFixed(0)} ${cause} von ${foe ? `${foe.typeId.slice(14)} ${homes.some(home => inside(bounds(home), foe.location)) ? "im Haus" : "draußen"} bei ${round(foe.location)}` : "?"}, Tür offen ${open()}`);
  });
  let rang = 0, within = 0, most = 0;
  for (let i = 0; i < 200; i++) {
    await wait(20);
    if (alarm(town)) rang++;
    most = Math.max(most, open());
    if (gang.some(g => g.isValid && homes.some(home => inside(bounds(home), g.location, -1)))) within++;
    if (i % 40 === 39) say(`${clock()}: ${citizensOf(town).map(b => `${b.doing}/${b.resting}`).join(" ")}; Banditen ${gang.map(g => (g.isValid ? round(g.location) : "tot")).join(" | ")}, Türen offen ${open()}`);
  }
  world.afterEvents.entityHurt.unsubscribe(hurts);
  say(`Nach 200 s: ${town.people.length} von ${all} leben, Alarm ${rang} s, Banditen in Häusern ${within} s, höchstens ${most} Türhälften offen`);
  for (const line of heard.slice(0, 24)) say(line);
  ok(town.people.length === all, `${all - town.people.length} von ${all} sind tot`);
  for (const g of gang) if (g.isValid) g.remove();
  endTown(town);
}, { seconds: 330 });
