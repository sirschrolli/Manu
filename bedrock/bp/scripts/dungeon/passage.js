// Durch den Schlund und wieder heim. Hinein: Der Dungeon entsteht beim ersten Mal, und wer ankommt, steht in fertigen Räumen. Hinaus: vor den Schlund,
// durch den man kam – mit der Beute, die einem dann gehört. Wer im Dungeon stirbt, verliert sie ganz und vom Mitgebrachten die Hälfte.
import { EntityDamageCause, EquipmentSlot, ItemStack, system, world } from "@minecraft/server";
import { answer, emit } from "../core/bus.js";
import { everyone } from "../core/everyone.js";
import { hand } from "../core/coins.js";
import { alive, doom } from "../core/combat.js";
import { onDamage } from "../core/damage.js";
import { epitaph } from "../core/epitaph.js";
import { particle, sound } from "../core/fx.js";
import { dismount, lightly, offShoulders } from "../core/riding.js";
import { stat } from "../core/stats.js";
import { actionbar, t, title } from "../core/text.js";
import { every, guard, later, report, soon, stop, wait } from "../core/time.js";
import { DungeonBane } from "./generated/bane.js";
import { DungeonRealm } from "./generated/plan.js";
import { isFirm } from "../world/ground.js";
import { NotNow } from "../world/load.js";
import { homeward as toBed } from "../worlds/arrive.js";
import { lost, own, purge } from "./belongings.js";
import { prepare } from "./construction.js";
import { hash } from "./java.js";
import { marked, unmark } from "./loot.js";
import { planOf } from "./plans.js";
import { entryOf, onStray } from "./realm.js";
import { byGate, byIndex, create, dungeonOf, plays } from "./record.js";
import { DungeonTheme } from "./theme.js";
import { say, word } from "./words.js";

const GATE = "kingdomsatwar:dungeon_gate", EXIT = "kingdomsatwar:dungeon_exit";
const TOTEM = "minecraft:totem_of_undying";
/** So viele Totems nahm er eben aus der Hand (Sterblichkeit): Auch wenn er den Todesbildschirm mit der Welt verlässt, bekommt er sie zurück. */
const OWED = "kaw:kaltes_totem";
const COOL = 40;
/** Wann jemand zuletzt durch einen Schlund ging (damit er nicht gleich wieder hindurchfällt) und wer gerade unterwegs ist. */
const passed = new Map(), travelling = new Set();
export const cool = player => passed.set(player.id, system.currentTick);
const cooling = player => system.currentTick - (passed.get(player.id) ?? -COOL) < COOL;
world.afterEvents.playerLeave.subscribe(({ playerId }) => {
  passed.delete(playerId);
  travelling.delete(playerId);
  outside.delete(playerId);
});

const entering = [], leaving = [], arrivals = [];
/** Darf er hinein (sonst ein Text, warum nicht)? fn(player, gate, dungeon) */
export const onEnter = fn => entering.push(fn);
/** Darf er hinaus (sonst ein Text, warum nicht)? fn(player, dungeon) */
export const onLeave = fn => leaving.push(fn);
/** Er ist angekommen: fn(player, dungeon) */
export const onArrive = fn => arrivals.push(fn);
const gone = [];
/** Er ist hinaus (heim, gestorben, fort): fn(player, dungeon) */
export const onGone = fn => gone.push(fn);
export const depart = (player, dungeon) => gone.forEach(fn => fn(player, dungeon));

/** Am Tor zurückgewiesen: eine Zeile und ein Stoß zurück. */
export function refuse(player, message) {
  cool(player);
  actionbar(player, "§c", message);
  const v = player.getVelocity(), look = player.getViewDirection(), moving = Math.hypot(v.x, v.z) > 0.12, d = moving ? v : look, far = Math.hypot(d.x, d.z) || 1;
  player.applyKnockback({ x: (-d.x / far) * 0.9, z: (-d.z / far) * 0.9 }, 0.25);
  sound(player.dimension, "SHIELD_BLOCK", player.location, { volume: 0.6, pitch: 0.6 });
}

/** In `into` Sekunden dunkel, `hold` Sekunden lang, dann wieder hell. Wer schon im Dunkeln steht, bekommt `into` 0: Sonst blitzt beim Erneuern auf, was er gerade verlässt. */
const dark = (player, hold, into = 0.5) => player.camera.fade({ fadeColor: { red: 0, green: 0, blue: 0 }, fadeTime: { fadeInTime: into, holdTime: hold, fadeOutTime: 1 } });

/** Der Schlund an dieser Stelle: { d, x, y, z, axis, theme } – oder undefined. */
export function gateAt(player) {
  const { x, y, z } = player.location, at = { x: Math.floor(x), y: Math.floor(y + 0.1), z: Math.floor(z) }, block = player.dimension.getBlock(at);
  return block?.typeId === GATE ? { d: player.dimension.id, ...at, axis: block.permutation.getState("kaw:axis"), theme: block.permutation.getState("kaw:theme") } : undefined;
}
/** Wo jemand zuletzt NEBEN einem Schlund stand. Nachgesehen wird nur alle vier Ticks: Wer rennt, ist dann schon über dessen Mitte hinaus, und es sähe aus, als käme er von hinten. */
const outside = new Map();
/** Passt hier ein Mensch hin? */
const roomy = (dimension, { x, y, z }) => [0.1, 1.1].every(up => !isFirm(dimension.getBlock({ x, y: y + up, z })));
/** Auf welcher Seite der Fläche dieses Schlunds ein Ort liegt (−1 oder 1), und zwei Schritte vor ihm auf einer Seite; `at`: wo man quer dazu steht. */
const sideOf = ({ x, z, axis }, at) => ((axis === "x" ? at.z - z : at.x - x) < 0.5 ? -1 : 1);
const stepOut = ({ d, x, y, z, axis }, at, side) =>
  axis === "x" ? { d, x: at.x, y, z: z + 0.5 + side * 2.2, yaw: side < 0 ? 180 : 0 } : { d, x: x + 0.5 + side * 2.2, y, z: at.z, yaw: side < 0 ? 90 : -90 };
/** Vor den Schlund, auf die Seite, von der man kam – passt dort niemand hin, auf die andere: Hinter den Schlünden der Bauwerke ist Fels. */
function backOf(player, gate) {
  const side = sideOf(gate, outside.get(player.id) ?? player.location), [here, there] = [side, -side].map(way => stepOut(gate, player.location, way));
  return !roomy(player.dimension, here) && roomy(player.dimension, there) ? there : here;
}
/** Steckt er nach der Heimkehr im Fels (der Rückweg stammt aus einer früheren Fassung, oder dort baute jemand)? Dann auf die andere Seite seines Schlunds. */
async function unstick(player, back, gate) {
  for (let i = 0; i < 60 && gate?.d === back.d; i++) {
    await wait(4);
    if (!player.isValid) return;
    const { dimension, location: at } = player;
    if (dimension.id !== back.d || !dimension.isChunkLoaded(at)) continue;
    const there = stepOut(gate, back, -sideOf(gate, back));
    if (Math.hypot(at.x - back.x, at.z - back.z) < 1.5 && !roomy(dimension, back) && roomy(dimension, there)) player.teleport(there, { rotation: { x: 0, y: there.yaw }, keepVelocity: false });
    return;
  }
}

/** Durch den Schlund. */
export async function enter(player, gate) {
  if (travelling.has(player.id) || cooling(player)) return;
  let dungeon = byGate(gate);
  for (const fn of entering) {
    const why = fn(player, gate, dungeon);
    if (why) return refuse(player, why);
  }
  dungeon ??= create({ gate: { d: gate.d, x: gate.x, y: gate.y, z: gate.z, axis: gate.axis }, theme: DungeonTheme.byId(gate.theme) ?? DungeonTheme.CRYPT,
    seed: hash(`${world.seed} ${gate.d} ${gate.x} ${gate.y} ${gate.z}`), group: everyone().length > 1, blessing: stat(player, "blessing") });      // Segensglück (Talent)
  await travel(player, dungeon, backOf(player, gate));
}

/** So lange (Ticks) wartet jemand höchstens im Dunkeln darauf, dass der Dungeon steht; dann steht er wieder vor dem Schlund und versucht es gleich noch einmal. */
const PATIENCE = 1200;
/** Bringt jemanden in die Ankunft eines Dungeons. `back`: wohin er heimkehrt. */
export async function travel(player, dungeon, back, { patience = PATIENCE } = {}) {
  if (travelling.has(player.id)) return;
  travelling.add(player.id);
  let there = false, gaveUp = false;
  // Es bleibt dunkel, bis er dort steht: Auf einem langsamen Realm ist der erste Raum nicht in vier Sekunden fertig
  dark(player, 10);
  let veil = every(40, () => player.isValid && dark(player, 10, 0), "Dunkel im Schlund");
  const lift = hold => {
    if (veil === undefined) return;
    stop(veil);
    veil = undefined;
    if (player.isValid) dark(player, hold, 0);
  };
  try {
    sound(player.dimension, "PORTAL_TRIGGER", player.location, { volume: 0.6, pitch: 0.6 });
    const trip = prepare(dungeon, 0, async () => {
      if (gaveUp || !player.isValid || !alive(player)) return;
      there = true;
      dungeon.remember(player, back);
      const to = entryOf(dungeon, 0);
      await offShoulders(player);
      if (!player.isValid) return;
      dismount(player);                                                      // (saß er im Dunkeln noch auf)
      player.teleport(to, { dimension: dungeon.dimension, rotation: { x: 0, y: 0 }, keepVelocity: false });
      cool(player);
      for (let i = 0; i < 100 && player.isValid && !dungeon.contains(player); i += 2) await wait(2);
      await wait(10);
      if (!player.isValid || !dungeon.contains(player)) return;
      lift(0.2);
      arrive(player, dungeon);
    });
    await Promise.race([trip, wait(patience).then(() => {
      if (there) return trip;
      gaveUp = true;                                  // (kommt das Land später doch noch, reißt es ihn nicht mit)
      throw new NotNow(`Dungeon ${dungeon.index}: nach ${patience} Ticks noch nicht da`);
    })]);
  } catch (error) {
    // Zu viel ist gerade geladen: Er bleibt, wo er ist, und versucht es gleich noch einmal
    if (!(error instanceof NotNow)) report("Durch den Schlund", error);
    if (player.isValid && !dungeon.contains(player)) refuse(player, t("kaw.dungeon.crowded"));
  } finally {
    lift(0);
    travelling.delete(player.id);
  }
}
// (wer im Dunkeln auf den Dungeon wartet, sieht nicht, was nach ihm schlägt)
onDamage("Im Schlund", 290, hit => {
  if (travelling.has(hit.target.id)) hit.cancel = true;
});
function arrive(player, dungeon) {
  const at = player.location, plan = planOf(dungeon.seed);
  sound(dungeon.dimension, "AMBIENT_CAVE", at, { volume: 1.2, pitch: 0.7 });
  particle(dungeon.dimension, "reverse_portal", { ...at, y: at.y + 1 }, { count: 30, spread: { x: 0.4, y: 0.8, z: 0.4 }, speed: 0.05 });
  // Welcher Fluch oder Segen gilt, verrät niemand – nur eine Ahnung; hat Manuel gewürfelt, steht seine Stufe da
  const sub = dungeon.mastery ? ["§d", t(`title.kingdomsatwar.dungeon.mastery.${dungeon.mastery}`)] : dungeon.own.length ? ["§7§o", t("title.kingdomsatwar.dungeon.something")] : [""];
  title(player, { rawtext: [{ text: "§6" }, dungeon.name] }, { rawtext: sub.map(s => (typeof s === "string" ? { text: s } : s)) }, { fadeIn: 15, stay: 80, fadeOut: 25 });
  actionbar(player, "§e", word("layout", t(`dungeon.kingdomsatwar.shape.${plan.shape.id()}`), plan.floors));
  emit("dungeon_entered", { player, theme: dungeon.theme.id(), tier: dungeon.mastery });
  emit("feat", { player, id: "adventure/dungeon" });
  for (const fn of arrivals) fn(player, dungeon);
}

// ------------------------------------------------------------------------------------------------ Heim
/** Vor den Schlund, durch den er kam – ohne gemerkten Rückweg an sein Bett oder den Anfang der Welt. */
export function sendHome(player, dungeon) {
  const back = dungeon?.returnOf(player);
  cool(player);
  if (back) {
    lightly(player, () => {
      dismount(player);
      player.teleport({ x: back.x, y: back.y, z: back.z }, { dimension: world.getDimension(back.d), rotation: { x: 0, y: back.yaw }, keepVelocity: false });
      // (steht er noch darin, vergisst der Dungeon den Rückweg erst, wenn er draußen ist, siehe unten: Der Wechsel der Welt dauert ein paar Ticks, und versetzt ihn
      // darin noch etwas anderes, bleibt er hier – dann soll ihn das Tor beim nächsten Mal doch wieder vor seinen Schlund bringen)
      if (!dungeon.contains(player)) dungeon.forget(player);
      unstick(player, back, dungeon.data.gate).catch(error => report("Vor dem Schlund", error));
    });
    return;
  }
  // (dort ist vielleicht gerade niemand: Das Land wird erst geladen, damit er auf festem Grund ankommt)
  const { id } = player;
  travelling.add(id);
  toBed(player).catch(error => {
    if (!(error instanceof NotNow)) report("Heimweg", error);
    if (player.isValid && dungeonOf(player)) refuse(player, t("kaw.dungeon.crowded"));
  }).finally(() => travelling.delete(id));
}
// Draußen, auf welchem Weg auch immer: Jetzt braucht er ihn nicht mehr (ein eingestürzter Dungeon verlässt das Buch erst, wenn niemand mehr heimzukehren hat)
world.afterEvents.playerDimensionChange.subscribe(guard("Heimgekehrt", ({ player, fromDimension, fromLocation }) => {
  const theme = DungeonTheme.of(fromDimension.id), dungeon = theme && byIndex(DungeonRealm.index(fromLocation.x));
  if (dungeon?.theme === theme && dungeon.returnOf(player) && !dungeon.contains(player)) dungeon.forget(player);
}));
const claiming = [];
/** Er kehrt mit seiner Beute heim, gleich gehört sie ihm: fn(player, dungeon) */
export const onClaim = fn => claiming.push(fn);
/** Hinaus mit allem, was er trägt. */
export function exit(player, dungeon) {
  for (const fn of claiming) fn(player, dungeon);
  if (dungeon) depart(player, dungeon);
  if (claim(player)) emit("feat", { player, id: "adventure/dungeon_loot" });
  player.playSound("portal.travel", { volume: 0.3, pitch: 1.6 });
  dark(player, 0.6);
  sendHome(player, dungeon);
}
/** Durch das helle Tor. */
export function leave(player) {
  if (cooling(player) || travelling.has(player.id)) return;
  const dungeon = dungeonOf(player);
  if (dungeon && plays(player)) {
    for (const fn of leaving) {
      const why = fn(player, dungeon);
      if (why) return refuse(player, why);
    }
  }
  exit(player, dungeon);
}
/** Schriftrolle der Heimkehr: sofort hinaus, mit aller Beute, auch wenn das Tor es verböte. */
export function escape(player) {
  const dungeon = dungeonOf(player);
  if (!dungeon) return false;
  exit(player, dungeon);
  return true;
}
onStray(player => {
  if (cooling(player) || travelling.has(player.id)) return;
  actionbar(player, "§6", word("renewed"));
  exit(player, undefined);
});

every(4, () => {
  for (const player of everyone()) {
    if (!player.isValid || travelling.has(player.id) || cooling(player)) continue;
    const { x, y, z } = player.location;
    let block;
    try {
      block = player.dimension.getBlock({ x, y: y + 0.1, z });
    } catch {
      continue;          // unter der Welt
    }
    if (block?.typeId === EXIT) leave(player);
    else if (block?.typeId === GATE) {
      const gate = gateAt(player);
      if (gate) enter(player, gate);
    } else outside.set(player.id, { x, z });
  }
}, "Schlünde");

// ------------------------------------------------------------------------------------------------ Beute und Tod
const WORN = [EquipmentSlot.Head, EquipmentSlot.Chest, EquipmentSlot.Legs, EquipmentSlot.Feet, EquipmentSlot.Offhand];
/** Alle Plätze: Gepäck und was er trägt. */
export function* slotsOf(player) {
  const { container } = player.getComponent("minecraft:inventory"), worn = player.getComponent("minecraft:equippable");
  for (let i = 0; i < container.size; i++) yield container.getSlot(i);
  for (const slot of WORN) yield worn.getEquipmentSlot(slot);
}
/** Lebend hinaus: Die Beute gehört ihm. Gibt zurück, ob er welche trug. */
export function claim(player) {
  // (auch was er am Leib trägt und was im Rucksack steckt)
  let any = own(player);
  for (const slot of slotsOf(player)) if (slot.hasItem() && unmark(slot)) any = true;
  return any;
}
/** Die Beute ist fort (Sanduhr, Seelenpfand); was er mitbrachte, bleibt. */
export function forfeit(player) {
  let any = purge(player, graves);
  for (const slot of slotsOf(player)) {
    if (!slot.hasItem() || !marked(slot) || rests(slot)) continue;
    slot.setItem(undefined);
    any = true;
  }
  return any;
}
let graves = () => false;
/** Trägt dieser Gegenstand Grabesruhe (er bleibt dem Toten ganz)? Wer es weiß, sagt es hier. */
export const onGrave = fn => (graves = fn);
const rests = slot => graves(slot.getItem()) || slot.lockMode === "inventory";       // (Gebundenes, die Chronik, bleibt immer bei ihm)

/** Die Abrechnung beim Tod. Was bleibt, trägt „bleibt beim Tod“ und liegt danach noch an seinem Platz. */
function settle(player, dungeon) {
  const mercy = dungeon.has(DungeonBane.MERCY), greedy = dungeon.has(DungeonBane.GREEDY_DEATH);
  purge(player, graves);
  for (const slot of slotsOf(player)) {
    if (!slot.hasItem()) continue;
    if (!rests(slot)) {
      if (marked(slot) || greedy || (!mercy && slot.amount === 1 && Math.random() < 0.5)) {
        lost(slot.getItem());
        slot.setItem(undefined);
        continue;
      }
      if (!mercy && slot.amount > 1) slot.amount -= Math.floor(slot.amount / 2);
    }
    slot.keepOnDeath = true;
  }
}
/** Wer gerade stirbt (dann hält ihn nichts mehr auf) und wer nach dem Erwachen vor den Schlund gehört. */
const dying = new Set(), homeward = new Map();
const before = [], returning = [];
/** Kurz bevor abgerechnet wird: fn(player, dungeon) */
export const onDying = fn => before.push(fn);
/** Wer im Dungeon starb, ist wieder erwacht und steht vor dem Schlund: fn(player, dungeon) */
export const onReturn = fn => returning.push(fn);

// (story/downed.js: Dem hilft jetzt niemand mehr auf)
answer("dies_soon", ({ player }) => dying.has(player?.id) || undefined);
// (nach allem, was ihn noch retten kann: Totems, das Licht der Unsterblichkeit, ein Gefährte, der ihm aufhilft)
onDamage("Tod im Dungeon", 298.5, hit => {
  const player = hit.target;
  if (player.typeId !== "minecraft:player" || hit.amount < hit.health || dying.has(player.id)) return;
  const dungeon = dungeonOf(player);
  if (!dungeon || !plays(player)) return;
  // (ein Totem rettet ihn, das macht das Spiel selbst)
  const worn = player.getComponent("minecraft:equippable");
  const hands = [EquipmentSlot.Mainhand, EquipmentSlot.Offhand].filter(slot => worn.getEquipment(slot)?.typeId === TOTEM), cold = dungeon.has(DungeonBane.MORTALITY);
  if (hands.length && !cold) return;
  hit.cancel = true;
  dying.add(player.id);
  const { attacker, cause } = hit, death = doom();
  soon(() => {
    if (!player.isValid) return void dying.delete(player.id);
    for (const fn of before) fn(player, dungeon);
    settle(player, dungeon);
    depart(player, dungeon);
    // (Sterblichkeit: Das Totem bleibt kalt – damit das Spiel es nicht doch entzündet, nimmt er es erst beim Erwachen wieder in die Hand)
    const spared = hands.map(slot => [slot, worn.getEquipment(slot)]).filter(([, stack]) => stack?.typeId === TOTEM);
    for (const [slot] of spared) worn.setEquipment(slot, undefined);
    if (spared.length) player.setDynamicProperty(OWED, spared.length);
    homeward.set(player.id, { dungeon, back: dungeon.returnOf(player), spared });
    player.applyDamage(1e6, attacker?.isValid ? { cause, damagingEntity: attacker } : { cause: cause === EntityDamageCause.none ? EntityDamageCause.override : cause });
    if (alive(player)) player.kill();
    dying.delete(player.id);
    epitaph(player, death, attacker);
  }, "Tod im Dungeon");
});
// Ein Befehl („/kill“) fragt niemanden: Dann liegt sein Gepäck, wo er starb – aber er erwacht vor dem Schlund wie jeder andere
world.afterEvents.entityDie.subscribe(guard("Tod im Dungeon", ({ deadEntity: player }) => {
  if (player.typeId !== "minecraft:player" || !player.isValid || homeward.has(player.id)) return;
  const dungeon = dungeonOf(player);
  if (!dungeon || !plays(player)) return;
  depart(player, dungeon);
  homeward.set(player.id, { dungeon, back: dungeon.returnOf(player) });
}));
world.afterEvents.playerSpawn.subscribe(guard("Erwachen", ({ player, initialSpawn }) => {
  // (was von sich aus bleibt – Grabesruhe –, behält sein Zeichen)
  for (const slot of slotsOf(player)) if (slot.hasItem() && slot.keepOnDeath && !rests(slot)) slot.keepOnDeath = false;
  // (ging er noch auf dem Todesbildschirm, kommt er erst jetzt wieder auf die Beine)
  if (initialSpawn) later(10, () => player.isValid && alive(player) && awaken(player), "Erwachen");
  else awaken(player);
}));
/** Wer im Dungeon starb, steht wieder vor dem Schlund. */
export function awaken(player) {
  const home = homeward.get(player.id), owed = player.getDynamicProperty(OWED);
  if (owed) player.setDynamicProperty(OWED, undefined);
  if (!home) return void (owed && hand(player, new ItemStack(TOTEM, owed)));       // die Welt war inzwischen zu
  homeward.delete(player.id);
  for (const [slot, stack] of home.spared ?? []) player.getComponent("minecraft:equippable").setEquipment(slot, stack);
  if (home.back) home.dungeon.remember(player, home.back);
  sendHome(player, home.dungeon);
  say(player, "§c", [...slotsOf(player)].some(slot => slot.hasItem()) ? "died" : "died_empty");
  for (const fn of returning) {
    try {
      Promise.resolve(fn(player, home.dungeon)).catch(error => report("Nach dem Tod im Dungeon", error));
    } catch (error) {
      report("Nach dem Tod im Dungeon", error);
    }
  }
}
