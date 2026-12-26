// Schreibt mit, was ein Spieler hört: Jeder Klang, der bei ihm ankommt, steht mit Zeit, Abstand und Lautstärke im Protokoll („KLANGBILD“), dazu, wer ringsum
// von selbst ruft und wer getroffen wird (das spielt das Gerät). Daraus rechnet tools/klangbild.py, was zugleich klingt und wie laut es wird.
import { Dimension, Player, system, world } from "@minecraft/server";
import { allBosses } from "../../boss/core/index.js";
import { playing } from "../../ambience/music.js";
import { soundId } from "../../core/sounds.js";
import { stage, steel } from "./boss.js";
import { quiet } from "./messung.js";

let ear, scene = "", start = 0, notes = [];
const round = value => Math.round(value * 100) / 100, short = id => id.replace(/^(kingdomsatwar|minecraft):/, "");
const away = at => {
  const head = ear.getHeadLocation();
  return round(Math.hypot(at.x - head.x, at.y - head.y, at.z - head.z));
};
const note = (...what) => void (scene && ear?.isValid && notes.push([system.currentTick - start, ...what]));
const look = entity => entity.getProperty?.("kingdomsatwar:look") ?? 0;

const { playSound } = Dimension.prototype;
Dimension.prototype.playSound = function (id, at, options) {
  if (scene && ear?.isValid && this.id === ear.dimension.id) {
    const volume = options?.volume ?? 1, d = away(at);
    if (d <= 16 * Math.max(1, volume)) note("s", id, d, round(volume), round(options?.pitch ?? 1));
  }
  return playSound.call(this, id, at, options);
};
for (const method of ["playSound", "playMusic", "queueMusic", "stopMusic"]) {
  const real = Player.prototype[method];
  Player.prototype[method] = function (...args) {
    const [id = "", options] = args;
    if (scene && this.id === ear?.id) note(method === "playSound" ? "p" : method, id, options?.location ? away(options.location) : 0, round(options?.volume ?? 1), round(options?.pitch ?? 1), options?.loopCount ?? 0);
    return real.apply(this, args);
  };
}
world.afterEvents.entityHurt.subscribe(({ hurtEntity, damage }) => damage > 0 && hurtEntity.isValid && hurtEntity.typeId !== "minecraft:player" && hurtEntity.dimension.id === ear?.dimension.id
  && note("h", short(hurtEntity.typeId), look(hurtEntity), away(hurtEntity.location)));
world.afterEvents.entityDie.subscribe(({ deadEntity }) => deadEntity.isValid && deadEntity.typeId !== "minecraft:player" && note("d", short(deadEntity.typeId), look(deadEntity), away(deadEntity.location)));

/** Schreibt mit, solange `ticks` Ticks vergehen; `each` läuft jede Sekunde. */
export async function record(name, me, wait, ticks, each) {
  const flush = () => {
    for (let i = 0; i < notes.length; i += 40) console.warn(`[KAW] KLANGBILD ${name} ${JSON.stringify(notes.slice(i, i + 40))}`);
    notes = [];
  };
  [ear, scene, start] = [me, name, system.currentTick];
  console.warn(`[KAW] KLANGBILD ${name} BEGINN`);
  if (playing(me)) note("playMusic", soundId(playing(me)), 0, 1, 1, 0);                       // (läuft schon)
  for (let t = 0; t < ticks; t += 20) {
    each?.(t / 20);
    if (t % 60 === 0) {
      for (const entity of me.dimension.getEntities({ location: me.location, maxDistance: 96, excludeTypes: ["minecraft:player", "minecraft:item"] })) {
        note("e", entity.id.slice(-5), short(entity.typeId), look(entity), away(entity.location));
      }
    }
    await wait(20);
    if (t % 100 === 0) flush();
  }
  flush();
  scene = "";
  console.warn(`[KAW] KLANGBILD ${name} ENDE`);
}

/** Ein Ring hoch in der Luft; `each(sekunde)` hält den Spieler darin am Leben, `gone()` räumt auf. */
export async function ring(me, dimension, wait) {
  quiet(0, 400);
  const place = await stage(dimension, { x: 0, y: 230, z: 400, size: 34 }), { at } = place;
  me.setGameMode("Survival");
  const body = steel(me), back = () => {
    body.heal();
    if (Math.hypot(me.location.x - at.x, me.location.z - at.z) > 14 || Math.abs(me.location.y - at.y) > 14) me.teleport({ x: at.x + 7, y: at.y, z: at.z });
  };
  me.teleport({ x: at.x + 7, y: at.y, z: at.z });
  await wait(80);
  return { ...place, back, gone: () => dimension.getEntities({ location: at, maxDistance: 60, excludeTypes: ["minecraft:player"] }).forEach(e => e.remove()) };
}
/** Diese Bosse nacheinander, jeder in seiner wildesten Stufe. */
export async function fights(names, me, dimension, wait, { at, back, gone }, ticks = 400) {
  for (const name of names) {
    let boss;
    try {
      const e = dimension.spawnEntity(`kingdomsatwar:${name}`, at);
      await wait(5);
      boss = allBosses().find(b => b.entity.id === e.id);
    } catch {
      // den gibt es nur mit seinem Ort
    }
    if (!boss) {
      console.warn(`[KAW] KLANGBILD ${name} fehlt`);
      gone();
      continue;
    }
    if (boss.state === "sleep") boss.awaken();
    for (let i = 0; i < 60 && !boss.fighting; i++) await wait(5);
    boss.phase = (boss.def.phases ?? [0.6, 0.3]).length + 1;
    await record(name, me, wait, ticks, back);
    if (boss.valid) boss.leave();
    gone();
    await wait(60);                                                      // (die Musik verklingt)
  }
}
