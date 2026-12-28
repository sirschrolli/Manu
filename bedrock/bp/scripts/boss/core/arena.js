// Kampfwelten: Ein Boss zieht seine Gegner in eine eigene, leere Welt, gekämpft wird dort, danach kehren alle an ihren Platz zurück – auch nach einem
// Absturz. Mehrere Kämpfe zugleich liegen weit auseinander. (ArenaFights, BossArenas, MageArena in Java)
//
//   const fight = await startArena({
//     world: "arcane_sphere", stage: "fire",       welche Welt (data/arenas.js) und welche gebaute Bühne – oder
//     island: { radius: 31, below: 18, above: 32 },  ein Abbild des Horts um `focus` (island.js: jagged, taper, salt, origin)
//     dimension, focus,                             wo der Hort liegt (Boden der Mitte)
//     lair: { … },                                  was in `arena_over` zurückkommt (muss sich speichern lassen)
//     loot: ort,                                    wohin Beute und Reste kommen (sonst `focus`)
//     players,                                      wen er mitnimmt (sonst alle am Hort, die kämpfen können)
//     boss(dimension, center, fight) { return summonBoss("kingdomsatwar:…", dimension, center, { awaken: true }); },
//     leaving(fight) { … },                         gleich gehen sie: Hier räumt der Hort fort, was nicht zurückbleiben darf (sind sie erst drüben, ist er bald entladen)
//     prepare(dimension, center) { … },             Aufbauten, ehe die Kämpfer kommen
//   });
//
// Danach läuft alles von selbst: Wer in die Tiefe stürzt, wird verletzt zurückgeworfen; fällt der Boss, geht es fünf Sekunden später mit der Beute
// heim; steht niemand mehr, hat der Boss gewonnen. Am Ende: `emit("arena_over", { id, world, lair, won, players, boss })`.
import { system, world } from "@minecraft/server";
import { ARENAS, STAGES } from "../../data/arenas.js";
import { emit, on } from "../../core/bus.js";
import { gameTime } from "../../core/clock.js";
import { hand } from "../../core/coins.js";
import { everyone } from "../../core/everyone.js";
import { hurt } from "../../core/combat.js";
import { sound } from "../../core/fx.js";
import { ownerId } from "../../core/owner.js";
import { arriving } from "../../core/screen.js";
import { book } from "../../core/store.js";
import { actionbar, t, tell } from "../../core/text.js";
import { every, guard, later, report } from "../../core/time.js";
import { flat } from "../../core/vec.js";
import { thrownGear } from "../../items/shots.js";
import { isFirm } from "../../world/ground.js";
import { dismount, lightly, offShoulders } from "../../core/riding.js";
import { NotNow } from "../../world/load.js";
import { homeward } from "../../worlds/arrive.js";
import { veiled } from "../../worlds/curtain.js";
import { withArea, work } from "./area.js";
import { allBosses, bossOf, watchStrays } from "./define.js";
import { fighter } from "./foes.js";
import { burst } from "./fx.js";
import { copyIsland } from "./island.js";
import { clearItem, leave } from "./keep.js";
import { yawOf } from "./space.js";

const OWN = "kingdomsatwar:";
/** So lange nach dem Sieg bleibt Zeit, sich umzusehen; so viele Sekunden darf der Boss fehlen; so weit um die Spieler kommen ihre Soldaten mit. */
const RETURN_DELAY = 100, MISSING = 120, TROOPS = 24, FALL_DAMAGE = 6;
/** So lange (Ticks) wartet ein Kampf an seinem Anfang auf Geräte, die noch laden. */
const COMING = 1200;
/** Länger (Ticks) steht niemand im Dunkeln, auch wenn das Land der Kampfwelt so lange nicht kommt: Dann sieht er wieder, wo er ist, und wird erst geholt, wenn es da ist. */
const DARKEST = 2400;
const log = book("kaw:arenas", () => ({ next: 1, fights: [], stranded: [], built: {} }));
const busy = new Set();
/** Wen gerade ein Hort zu sich zieht: Spieler -> welcher. Zwei Horte zugleich, und er käme in beide Kämpfe – der erste stünde dann ohne Gegner da. */
const drawn = new Map();

/** Ist das eine Kampfwelt? */
export const arenaWorld = dimension => {
  const name = dimension.id.replace(OWN, "");
  return name in ARENAS ? name : undefined;
};
export const fights = () => log.data.fights;
/** Der Kampf, in dem dieser Spieler steckt. */
export const fightOf = player => log.data.fights.find(f => f.fighters.some(e => e.id === player.id));
export const fightAt = lair => log.data.fights.find(f => JSON.stringify(f.lair) === JSON.stringify(lair));
/** Der Boss eines Kampfs. */
export const bossIn = fight => allBosses().find(boss => boss.entity.id === fight.boss);
const place = fight => world.getDimension(OWN + fight.world);

// ------------------------------------------------------------------------------------------------------------ Bauen
function build(dimension, name, center, stage) {
  const { tiles } = STAGES[`${name}/${stage}`];
  return work((function* () {
    for (let i = 0; i < tiles.length; i++) {
      const [x, y, z] = tiles[i];
      try {
        world.structureManager.place(`kaw:arena/${name}_${stage}_${i}`, dimension, { x: center.x + x, y: center.y + y, z: center.z + z });
      } catch (error) {
        report(`Bühne ${name}/${stage}`, error);
      }
      yield;
    }
  })(), "Bühne bauen");
}

const stages = name => Object.keys(STAGES).filter(key => key.startsWith(`${name}/`)).map(key => key.slice(name.length + 1));

/** Baut die Bühne an ihrem Platz, falls sie dort nicht schon steht. */
async function ready(fight, { stage, island, dimension, focus, prepare }) {
  const to = place(fight), { center, world: name } = fight, rules = ARENAS[name];
  await withArea(to, center, Math.min(rules.reach, 72), async () => {
    clearOut(fight);
    if (stage !== undefined) {
      const key = `${name}#${center.x},${center.z}`, box = STAGES[`${name}/${stage}`]?.box;
      if (!box) throw new Error(`Bühne ${name}/${stage} gibt es nicht`);
      if (log.data.built[key] !== stage) {
        // weite Bühnen reichen über das geladene Gebiet hinaus: Der Rest entsteht, sobald die Kämpfer dort sind
        await build(to, name, center, stage);
        log.data.built[key] = stage;
        log.touch();
      }
    } else if (island) {
      const origin = island.origin ?? focus;
      const target = { x: center.x + origin.x - focus.x, y: center.y + origin.y - focus.y, z: center.z + origin.z - focus.z };
      await withArea(dimension, origin, island.radius, () => copyIsland(dimension, whole(origin), to, whole(target), island));
    }
    await prepare?.(to, center);
  });
}
const whole = p => ({ x: Math.floor(p.x), y: Math.floor(p.y), z: Math.floor(p.z) });

const DANGER = /^minecraft:(magma|.*campfire|cactus|pointed_dripstone|sweet_berry_bush|powder_snow|web|.*fire|.*lava|.*water)$/;
/** Ein Platz zum Stehen in dieser Säule nahe der Höhe `y`. */
export function standing(dimension, x, y, z, up = 6, down = 8) {
  try {
    for (let dy = up; dy >= -down; dy--) {
      const floor = dimension.getBlock({ x, y: y + dy - 1, z });
      if (!floor || floor.isAir || floor.isLiquid || DANGER.test(floor.typeId)) continue;
      const feet = floor.above(), head = feet?.above();
      if (feet && head && free(feet) && free(head)) return { x: Math.floor(x) + 0.5, y: y + dy, z: Math.floor(z) + 0.5 };
    }
  } catch {
    // nicht geladen
  }
  return undefined;
}
const free = block => !isFirm(block) && !block.isLiquid && !DANGER.test(block.typeId);

/** Freie Plätze rund um die Mitte, weit genug auseinander. */
export function spots(dimension, center, [min, max], count) {
  const found = [];
  for (let r = min; r <= max && found.length < Math.max(24, count); r += 1.5) {
    const steps = Math.max(8, Math.round(r * Math.PI));
    for (let i = 0; i < steps; i++) {
      const a = Math.PI / 2 + (i + (r - min) * 0.37) * 2 * Math.PI / steps;
      const at = standing(dimension, Math.floor(center.x + Math.cos(a) * r), Math.floor(center.y), Math.floor(center.z + Math.sin(a) * r));
      if (at && found.every(p => flat(p, at) > 1.5)) found.push(at);
    }
  }
  if (!found.length) return Array.from({ length: count }, () => ({ x: center.x + 0.5, y: center.y + 1, z: center.z + 0.5 }));
  return Array.from({ length: count }, (_, i) => found[Math.floor(i * found.length / count) % found.length]);
}

// ------------------------------------------------------------------------------------------------------------ Hineinziehen
/** Wer am Hort steht und mitkommt. */
export function challengers(dimension, focus, [radius, tall]) {
  return dimension.getPlayers().filter(p => fighter(p) && !fightOf(p) && flat(p.location, focus) <= radius && Math.abs(p.location.y - focus.y) < tall);
}
function troops(players) {
  const ids = new Set(players.map(p => p.id)), found = new Map();
  for (const player of players) {
    for (const e of player.dimension.getEntities({ families: ["kaw_soldier"], location: player.location, maxDistance: TROOPS })) {
      if (ids.has(ownerId(e))) found.set(e.id, e);
    }
  }
  return [...found.values()];
}
const texts = fight => (fight.world === "arcane_sphere" ? "message.kingdomsatwar.arena" : `message.kingdomsatwar.boss_arena.${fight.world}`);

function veil(player, hold = 1) {
  try {
    player.camera.fade({ fadeColor: { red: 0.1, green: 0.03, blue: 0.2 }, fadeTime: { fadeInTime: 0.4, holdTime: hold, fadeOutTime: 0.8 } });
  } catch {
    // ohne Verdunkelung geht es auch
  }
}

function enter(fight, entity, at, isPlayer) {
  if (!entity.isValid) return;                           // während des Aufbaus gegangen oder gefallen
  dismount(entity);                                      // (sonst zöge ihn das Reittier zurück, und er stünde nicht auf der Bühne: Der Kampf wäre nach einem Augenblick wieder aus)
  const to = place(fight), { x, y, z } = entity.location;
  fight.fighters = fight.fighters.filter(f => f.id !== entity.id);
  fight.fighters.push({ id: entity.id, name: isPlayer ? entity.name : undefined, player: isPlayer, dimension: entity.dimension.id, x, y, z, yaw: entity.getRotation().y });
  burst(entity.dimension, "shadow", { x, y: y + 1, z }, { n: 24, radius: 0.5, speed: 1.5, color: 0xc060ff });
  entity.teleport(at, { dimension: to, rotation: { x: 0, y: yawOf({ x: fight.center.x + 0.5 - at.x, z: fight.center.z + 0.5 - at.z }) } });
}

/** Zieht die Gegner in die Kampfwelt und lässt den Boss dort erwachen. Gibt den Kampf zurück – oder nichts, wenn niemand (mehr) da ist. */
export async function startArena(options) {
  const { world: name, stage, dimension, focus, lair, loot = focus, boss, pulled } = options, rules = ARENAS[name];
  const key = JSON.stringify(lair ?? focus);
  if (!rules || busy.has(key) || (lair !== undefined && fightAt(lair))) return undefined;
  const who = () => (options.players ?? challengers(dimension, focus, options.pull ?? rules.pull)).filter(p => fighter(p) && !fightOf(p) && p.dimension.id === dimension.id && (drawn.get(p.id) ?? key) === key);
  if (!who().length) return undefined;
  busy.add(key);
  try {
    const row = stage === undefined ? 0 : Math.max(0, stages(name).indexOf(String(stage)));
    let slot = 0;
    while (log.data.fights.some(f => f.world === name && f.slot === slot && f.row === row)) slot++;
    const fight = { id: log.data.next++, world: name, slot, row, center: { x: slot * rules.space, y: rules.floor ?? options.floor ?? 100, z: row * rules.space }, lair, stage, from: { dimension: dimension.id, ...whole(focus) },
      loot: { x: loot.x, y: loot.y, z: loot.z }, fighters: [], boss: undefined, won: 0, missing: 0, building: true };
    log.data.fights.push(fight);
    log.touch();
    // bis sie dort stehen, bleibt es dunkel (die Bühne entsteht vielleicht erst), mit dem Namen der Welt darin
    const waiting = new Set();
    let arrived;
    const there = Promise.race([new Promise(done => (arrived = done)), system.waitTicks(DARKEST).then(() => waiting.clear())]);
    try {
      for (const player of who()) {
        waiting.add(player.id);
        drawn.set(player.id, key);
        veiled(player, there, { to: name, after: 8, rest: 0.6 }).catch(error => report("Schleier zur Kampfwelt", error));
        sound(dimension, "PORTAL_TRIGGER", player.location, { volume: 0.7, pitch: 1.3 });
      }
      await ready(fight, options);
      const to = place(fight);
      let players = [];
      await withArea(to, fight.center, 32, async () => {
        await Promise.all(who().map(offShoulders));            // (Papageien bleiben daheim: Solange einer auf der Schulter sitzt, lässt das Spiel niemanden hinüber)
        players = who();
        if (!players.length) return;
        const men = troops(players);
        const at = options.spots?.(to, fight.center, players.length + men.length) ?? spots(to, fight.center, options.spawn ?? rules.spawn, players.length + men.length);
        clearOut(fight);                                       // (Wesen laden erst ein paar Ticks nach den Blöcken: Was `ready` noch nicht sah, geht jetzt)
        options.leaving?.(fight);
        Object.assign(fight, { left: true, since: gameTime() });
        players.forEach((player, i) => {
          enter(fight, player, at[i], true);
          if (!waiting.has(player.id)) veil(player, 0.6);
          tell(player, "§d", pulled ?? t(`${texts(fight)}.pulled`));
          tell(player, "§7", t("message.kingdomsatwar.arena.rules"));
        });
        men.forEach((soldier, i) => enter(fight, soldier, at[players.length + i], false));
        arrived();
        log.save();
        // der Boss erwacht erst, wenn sie die neue Welt vor sich sehen (ihre Geräte laden sie noch)
        for (let i = 0; i < 10 && (i < 4 || players.some(player => player.isValid && arriving(player))); i++) await system.waitTicks(5);
        banish(fight);
        const foe = await boss?.(to, { x: fight.center.x + 0.5, y: fight.center.y + 1, z: fight.center.z + 0.5 }, fight);
        fight.boss = foe?.entity?.id;
        sound(to, "PORTAL_TRAVEL", fight.center, { volume: 0.6, pitch: 1.3 });
      });
      if (!players.length) {                                  // alle fort: Dann ruht er weiter
        await finish(fight, false);
        return undefined;
      }
      fight.building = false;
      log.touch();
      emit("arena_started", { id: fight.id, world: name, lair, players, fight });
      return fight;
    } catch (error) {
      // (auf einem schwachen Realm kam das Land der Kampfwelt nicht: Alle bleiben, wo sie sind, und der Hort ruht einen Augenblick)
      if (error instanceof NotNow) for (const player of who()) tell(player, "§7", t("kaw.reise.lost"));
      else report(`Kampfwelt ${name}`, error);
      await finish(fight, false);
      return undefined;
    } finally {
      arrived();
    }
  } finally {
    busy.delete(key);
    for (const [id, own] of drawn) if (own === key) drawn.delete(id);
  }
}

/** Wer später an den Hort kommt (oder nach seinem Tod zurückkehrt), folgt den anderen. */
export async function joinArena(fight, player) {
  if (!fight || fight.won || fight.building || fight.ending || !fighter(player) || inside(player, fight)) return false;
  const other = fightOf(player);
  if (other && other !== fight || drawn.has(player.id)) return false;
  const to = place(fight);
  await withArea(to, fight.center, 24, async () => {
    if (player.isValid) await offShoulders(player);
    // (jede halbe Sekunde wird gefragt, wer noch dort steht: Vielleicht ist er inzwischen schon hier)
    if (!player.isValid || fight.ending || !fighter(player) || inside(player, fight)) return;
    veil(player, 0.6);
    enter(fight, player, spots(to, fight.center, ARENAS[fight.world].spawn, 1)[0], true);
    tell(player, "§d", t(`${texts(fight)}.pulled`));
    tell(player, "§7", t("message.kingdomsatwar.arena.rules"));
    log.save();
    await system.waitTicks(20);
  }).catch(error => {
    if (!(error instanceof NotNow)) throw error;              // (gerade lädt dort nichts: Gleich fragt der Hort noch einmal)
  });
  return true;
}

/**
 * Wechselt mitten im Kampf die Bühne: Alle (Kämpfer, Boss, Diener) stehen danach an derselben Stelle der neuen – mit `gather` die Kämpfer an ihrem Rand, den
 * Blick zur Mitte (wo eben noch Boden war, steht dort vielleicht eine Säule). `veil: false`: ohne Verdunkelung (der Boss hüllt selbst alles ein).
 */
export async function changeStage(fight, stage, { gather = false, veil: dim = true } = {}) {
  const { center, world: name } = fight, rules = ARENAS[name], row = stages(name).indexOf(String(stage));
  if (row < 0 || row === fight.row) return false;
  const next = { x: center.x, y: center.y, z: row * rules.space };
  const old = { ...fight, center };
  await ready({ ...fight, center: next }, { stage });
  await withArea(place(fight), next, 32, async () => {
    const dz = next.z - center.z;
    fight.row = row;
    fight.stage = stage;
    fight.center = next;
    const boss = bossIn(fight);
    if (boss?.home) boss.home = { ...boss.home, z: boss.home.z + dz };
    const own = new Set(fight.fighters.map(f => f.id)), all = [...place(fight).getPlayers().filter(p => inside(p, old)), ...leftovers(old)].filter(e => e.isValid);
    const free = gather ? spots(place(fight), next, rules.spawn, all.filter(e => own.has(e.id)).length) : [];
    for (const e of all) {
      if (dim && e.typeId === "minecraft:player") veil(e, 0.4);
      const l = e.location, at = own.has(e.id) && free.pop();
      if (at) {
        e.teleport(at, { rotation: { x: 0, y: yawOf({ x: next.x + 0.5 - at.x, z: next.z + 0.5 - at.z }) } });
        e.clearVelocity?.();
      } else e.teleport({ x: l.x, y: l.y, z: l.z + dz });
      const boss = bossOf(e);
      if (boss) boss.pos = e.location;
    }
    log.save();
    await system.waitTicks(20);
  });
  return true;
}

/**
 * Hält den Kampfplatz geladen, solange gekämpft wird. Die Welt tickt nur ein paar Chunks um jeden Spieler: Auf weiten Bühnen erstarrte ein Boss sonst, sobald
 * er auf der anderen Seite ist (auf dem Handy oft schon nach 64 Blöcken). Es bleibt immer Platz für andere Gebiete; reicht er nicht, geht es auch ohne.
 */
const HOLD = 56, SPARE = 110, held = new Map();
const areaOf = fight => `kaw_kampfplatz_${fight.id}`;
function hold(fight, on = true) {
  const manager = world.tickingAreaManager, name = areaOf(fight), { x, z } = fight.center, mark = `${x},${z}`;
  if (on && held.get(fight.id) === mark && manager.hasTickingArea(name)) return;
  try {
    if (manager.hasTickingArea(name)) manager.removeTickingArea(name);
    held.delete(fight.id);
    if (!on) return;
    const r = Math.min(ARENAS[fight.world].reach, HOLD), options = { dimension: place(fight), from: { x: x - r, y: 0, z: z - r }, to: { x: x + r, y: 0, z: z + r } };
    if (!manager.hasCapacity(options) || manager.chunkCount + (r / 8 + 1) ** 2 + SPARE > manager.maxChunkCount) return;
    held.set(fight.id, mark);
    manager.createTickingArea(name, options).catch(() => held.delete(fight.id));
  } catch (error) {
    report("Kampfplatz laden", error);
  }
}

// ------------------------------------------------------------------------------------------------------------ Jeden Tick
/** Steht das Wesen in der Arena dieses Kampfs? */
export const inside = (entity, fight) => entity.dimension.id === OWN + fight.world && flat(entity.location, fight.center) < ARENAS[fight.world].reach + 24 && Math.abs(entity.location.y - fight.center.y) < 160;
const online = fight => everyone().filter(p => p.isValid && fight.fighters.some(f => f.id === p.id));
const stand = fight => online(fight).filter(p => inside(p, fight) && fighter(p));
const leftovers = fight => place(fight).getEntities({ location: fight.center, maxDistance: ARENAS[fight.world].reach + 60 }).filter(e => e.typeId !== "minecraft:player");
/** Kein Boss bleibt an diesem Kampfplatz: weder der eines früheren Kampfs, noch der, gegen den sie eben verloren haben. */
function banish(fight) {
  for (const own of allBosses()) if (inside(own.entity, fight)) own.leave();
}
/** Gehört das jemandem – ein Drache, ein Hund, den er zu sich rief? Dann räumt es niemand weg: Es geht mit den anderen heim, dorthin, wo sein Herr stand (sonst an den Hort). */
function takeAlong(fight, e) {
  if (fight.fighters.some(f => f.id === e.id)) return true;
  const lord = e.isValid && !bossOf(e) && e.typeId !== `${OWN}mirror_image` && e.getComponent("minecraft:health") && ownerId(e);
  if (!lord) return false;
  const { dimension, x, y, z, yaw = 0 } = fight.fighters.find(f => f.id === lord) ?? fight.from;
  fight.fighters.push({ id: e.id, dimension, x, y, z, yaw });
  log.touch();
  return true;
}
/** Räumt weg, was an diesem Kampfplatz noch von einem früheren Kampf steht, liegt und fliegt. */
function clearOut(fight) {
  banish(fight);
  for (const e of leftovers(fight)) if (e.isValid && !takeAlong(fight, e)) clearItem(e);
}
// Ein Boss, der in einer Kampfwelt aus dem Speicher kommt und zu keinem Kampf gehört, ist übrig: Er stand in einer Ecke, die schon entladen war, als sein Kampf verloren ging, und wäre
// beim nächsten der zweite (bis 1.0.9 kam das vor)
watchStrays(boss => !!arenaWorld(boss.dimension) && !boss.called && !log.data.fights.some(f => f.boss === boss.entity.id));

function rescue(fight, entity) {
  const to = place(fight), at = spots(to, fight.center, ARENAS[fight.world].spawn, 1)[0];
  dismount(entity);
  entity.teleport(at, { dimension: to });
  entity.clearVelocity?.();
  hurt(entity, FALL_DAMAGE, undefined, "magic");
  burst(to, "shadow", { ...at, y: at.y + 1 }, { n: 20, radius: 0.5, speed: 1.5, color: 0xc060ff });
  sound(to, "ENDERMAN_TELEPORT", at, { volume: 1, pitch: 0.7 });
  if (entity.typeId === "minecraft:player") actionbar(entity, "§d", t(fight.world === "arcane_sphere" ? "message.kingdomsatwar.arena.rescued" : "message.kingdomsatwar.boss_arena.rescued"));
}

every(5, () => {
  for (const fight of log.data.fights) {
    if (fight.building || fight.ending) continue;
    const { fall } = ARENAS[fight.world], players = stand(fight);
    if (system.currentTick % 100 < 5) hold(fight);
    for (const player of players) if (player.location.y < fight.center.y - fall) rescue(fight, player);
    // auch ihre Soldaten schleudert die Welt zurück
    for (const { id, player } of fight.fighters) {
      const soldier = player ? undefined : world.getEntity(id);
      if (soldier?.isValid && inside(soldier, fight) && soldier.location.y < fight.center.y - fall) rescue(fight, soldier);
    }
    if (fight.won) {
      if (gameTime() - fight.won >= RETURN_DELAY) finish(fight, true);
      continue;
    }
    // nach einem Neustart ist noch niemand da – erst wenn einer angemeldet war oder die Zeit um ist, zählt es als Niederlage
    if (!players.length) {
      // (wessen Gerät die Kampfwelt eben erst lädt, der ist noch unterwegs)
      if (gameTime() - (fight.since ?? 0) < COMING && online(fight).some(arriving)) continue;
      // der letzte Kämpfer fiel, während der Boss schon starb: Das ist ein Sieg, darum stirbt er in Ruhe zu Ende (`hold` hält die Welt geladen)
      if (bossIn(fight)?.state === "dying") continue;
      fight.empty = (fight.empty ?? 0) + 5;
      if (online(fight).length || fight.empty > 1200) finish(fight, false);
      continue;
    }
    fight.empty = 0;
    if (system.currentTick % 20 < 5) {
      const boss = bossIn(fight);
      fight.missing = boss ? 0 : fight.missing + 1;
      if (fight.missing > MISSING) finish(fight, false);
    }
  }
}, "Kampfwelten");

on("boss_defeated", ({ boss }) => {
  const fight = log.data.fights.find(f => f.boss === boss.id);
  if (!fight || fight.won) return;
  fight.won = gameTime();
  log.touch();
});
on("boss_transformed", ({ from, to }) => {
  const fight = log.data.fights.find(f => f.boss === from.id);
  if (!fight) return;
  fight.boss = to.id;
  log.touch();
});

// ------------------------------------------------------------------------------------------------------------ Ende
const sendHome = (player, entry) => lightly(player, () => {
  dismount(player);
  player.clearVelocity?.();
  player.teleport({ x: entry.x, y: entry.y, z: entry.z }, { dimension: world.getDimension(entry.dimension), rotation: { x: 0, y: entry.yaw } });
});

/** Beendet einen Kampf: Sieg (alle samt Beute zurück) oder Niederlage (der Boss verschwindet, der Hort ruht wieder). */
export async function finish(fight, won) {
  if (fight.ending) return;
  fight.ending = true;
  const to = place(fight), home = world.getDimension(fight.from.dimension);
  try {
    const came = stand(fight), boss = bossIn(fight);
    if (!won) banish(fight);                                   // sofort, solange der ganze Kampfplatz noch geladen ist
    let begun = false;
    // was hier liegt, kommt mit: erst die Gegend daheim laden, dann übergeben
    const end = async () => {
      begun = true;
      for (const e of leftovers(fight)) takeAlong(fight, e);
      emit("arena_over", { id: fight.id, world: fight.world, lair: fight.lair, won, players: came, boss: boss?.entity, fight });
      const rest = won ? leftovers(fight) : [], orbs = rest.filter(e => e.typeId === "minecraft:xp_orb");
      /** Was gerade da liegt – auch geworfene Waffen, die noch irgendwo stecken: Sie sind Einzelstücke und vergingen sonst mit der Arena. */
      const lying = () => leftovers(fight).map(e => ({ e, at: { ...e.location }, stack: e.typeId === "minecraft:item" ? e.getComponent("minecraft:item")?.itemStack : thrownGear(e) })).filter(({ stack }) => stack);
      const found = won ? lying() : [];
      let handing;
      /** Beute und Kämpfer kehren heim, genau einmal. `near`: Die Gegend dort ist geladen. */
      const handOver = near => (handing ??= (async () => {
        const about = () => ({ x: fight.loot.x + Math.random() * 2 - 1, y: fight.loot.y + 0.4, z: fight.loot.z + Math.random() * 2 - 1 });
        // (noch einmal nachgesehen: Was einer aufhob, während die Gegend daheim lud, hat er schon. Nur was inzwischen im Ungeladenen liegt, zählt so, wie es eben noch dalag)
        const here = won ? lying() : [], goods = [...here, ...found.filter(({ e, at }) => !e.isValid && !to.isChunkLoaded(at))].map(({ stack }) => stack);
        for (const { e } of here) clearItem(e);
        if (near) {
          for (const stack of goods) leave(home, stack, about());
          // die Kugeln kommen selbst mit: Wie viel eine wert ist, verrät das Spiel nicht
          for (const orb of orbs) if (orb.isValid) orb.teleport(about(), { dimension: home });
        } else {
          // daheim lädt gerade nichts: Dann bekommt es einer der Sieger in die Hand
          const lucky = came.find(player => player.isValid);
          if (lucky) for (const stack of goods) hand(lucky, stack);
        }
        for (const player of stand(fight)) {
          veil(player, 0.6);
          tell(player, won ? "§6" : "§5", t(`${texts(fight)}.${won ? "victory" : "defeat"}`));
        }
        for (const entry of fight.fighters) {
          const entity = entry.player ? everyone().find(p => p.id === entry.id) : world.getEntity(entry.id);
          if (!entity?.isValid) {
            if (entry.player) log.data.stranded = [...log.data.stranded.filter(e => e.id !== entry.id), entry];
          } else if (inside(entity, fight) && (!entry.player || entity.getComponent("minecraft:health")?.currentValue > 0)) sendHome(entity, entry);
        }
        await system.waitTicks(2);
      })());
      // Daheim war seit dem Aufbruch niemand: Erst lädt die Gegend, dann kommen sie an – und stehen nicht im Nichts. Dauert es zu lange, geht es auch so.
      if (rest.length || came.length || fight.fighters.some(entry => !entry.player && world.getEntity(entry.id)?.isValid)) {
        const wide = Math.max(24, Math.ceil(flat(fight.loot, fight.from)) + 8);
        const area = withArea(home, fight.from, wide, () => handOver(true)).catch(error => {
          if (handing || !(error instanceof NotNow)) throw error;
        });
        await (came.length ? Promise.race([area, system.waitTicks(found.length ? 200 : 60)]) : area);
      }
      await handOver(false);
      for (const e of leftovers(fight)) {
        const own = bossOf(e);
        if (own) own.leave();
        // (wer jemandem gehört und jetzt nicht heimkam, wartet hier: Der nächste Kampf nimmt ihn mit)
        else if (e.isValid && !fight.fighters.some(f => f.id === e.id)) clearItem(e);
      }
    };
    // (meist hält ihn `hold` noch geladen)
    if (held.get(fight.id) === `${fight.center.x},${fight.center.z}` && world.tickingAreaManager.hasTickingArea(areaOf(fight))) await end();
    else await withArea(to, fight.center, 32, end).catch(error => {
      if (begun || !(error instanceof NotNow)) throw error;
      return end();                                            // die Gegend kam nicht – wer noch dort steht, hält sie ja selbst geladen: Niemand bleibt zurück
    });
  } catch (error) {
    report("Kampfwelt beenden", error);
  }
  hold(fight, false);
  log.data.fights = log.data.fights.filter(f => f !== fight);
  log.touch();
  log.save();
}

/** Schickt ihn an seinen Schlafplatz, sonst an den Anfang der Welt, auf festen Boden. */
export const toSpawn = player => void homeward(player).catch(error => report("Heimweg", error));

// Wer abgemeldet war, als sein Kampf endete, kehrt beim Anmelden zurück; wer ohne Kampf in einer Kampfwelt steht, auch
world.afterEvents.playerSpawn.subscribe(guard("Kampfwelt: Anmeldung", ({ player, initialSpawn }) => {
  if (!initialSpawn || !arenaWorld(player.dimension) || fightOf(player)) return;
  const entry = log.data.stranded.find(e => e.id === player.id);
  log.data.stranded = log.data.stranded.filter(e => e.id !== player.id);
  log.touch();
  system.runTimeout(() => {
    if (!player.isValid || !arenaWorld(player.dimension)) return;
    if (!entry) return toSpawn(player);
    // (erst lädt die Gegend daheim, höchstens fünf Sekunden lang)
    let gone = false;
    const go = () => void (!gone && (gone = true) && player.isValid && arenaWorld(player.dimension) && sendHome(player, entry));
    withArea(world.getDimension(entry.dimension), entry, 16, async () => go()).catch(go);
    system.runTimeout(guard("Kampfwelt: Anmeldung", go), 100);
  }, 5);
}));

// Ein Kampf, der beim Ausschalten mitten im Aufbau war, hat nie begonnen
world.afterEvents.worldLoad.subscribe(guard("Kampfwelten laden", () => {
  for (const fight of [...log.data.fights]) {
    fight.ending = false;
    if (!fight.building) continue;
    for (const entry of fight.fighters) if (entry.player) log.data.stranded.push(entry);
    log.data.fights = log.data.fights.filter(f => f !== fight);
    log.touch();
    // sein Boss hatte den Hort schon verlassen: Der Hort muss erfahren, dass nichts daraus wurde
    if (fight.left) later(60, () => emit("arena_over", { id: fight.id, world: fight.world, lair: fight.lair, won: false, players: [], fight }), "Kampf ohne Anfang");
  }
}));
