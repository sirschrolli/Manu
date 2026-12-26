// Flüche und Segen für Gruppen: Sie wirken nur, solange mindestens zwei im Dungeon mitspielen.
import { system, world } from "@minecraft/server";
import { ask, emit, on } from "../../core/bus.js";
import { alive, culprit, heal, hurt, push } from "../../core/combat.js";
import { afterDamage, onDamage } from "../../core/damage.js";
import { give, left, might } from "../../core/effects.js";
import { line, particle, sound } from "../../core/fx.js";
import { setStats } from "../../core/stats.js";
import { t, title } from "../../core/text.js";
import { guard, later } from "../../core/time.js";
import { xpOf, xpOfBoss } from "../../craft/gear.js";
import { bane, together, under, visitOf } from "../banes.js";
import { publish } from "../../hero/names.js";
import { DungeonBane } from "../generated/bane.js";
import { onFallen } from "../lairs.js";
import { DungeonPlan_Kind as Kind } from "../generated/plan.js";
import { marked } from "../loot.js";
import { shade } from "../mirror/fight.js";
import { noteOf, plain, summon } from "../mobs.js";
import { forfeit, onArrive, onDying, onGone, onLeave, slotsOf } from "../passage.js";
import { dungeonOf } from "../record.js";
import { creature, spotIn } from "../spots.js";
import { TAG } from "../tags.js";
import { hint, say, word } from "../words.js";
import { facingSpot } from "./haunts.js";
import { rewind, trace } from "./magic.js";
import { roleOf, unequal } from "./roles.js";

const far = (a, b) => Math.hypot(a.location.x - b.location.x, a.location.y - b.location.y, a.location.z - b.location.z);
const up = (entity, y = 1) => ({ ...entity.location, y: entity.location.y + y });
const matesOf = (dungeon, player) => dungeon.party.filter(other => other.id !== player.id);
const pick = list => list[Math.floor(Math.random() * list.length)];
const all = (party, color, key, ...args) => party.forEach(player => say(player, color, key, ...args));
/** Gerufene Gebeine geben keine Erfahrung (mobs/beasts/dungeon/crypt.js). */
const SUMMONED = "kaw_bone_summon";
/** Was sich ein Gruppenfluch je Dungeon merkt (bis alle fort sind). */
const memos = new Map();
const memoOf = dungeon => memos.get(dungeon.index) ?? memos.set(dungeon.index, {}).get(dungeon.index);
onGone((player, dungeon) => {
  setStats(player, "dungeon_gruppe");
  if (dungeon && !matesOf(dungeon, player).length) memos.delete(dungeon.index);
});
const now = () => system.currentTick;

// ------------------------------------------------------------------------------------------------ Abstand
together("INVISIBLE_CHAIN", (dungeon, party) => {
  for (const player of party) {
    const near = matesOf(dungeon, player).sort((a, b) => far(a, player) - far(b, player))[0];
    if (!near || far(near, player) <= 16) continue;
    const d = { x: near.location.x - player.location.x, z: near.location.z - player.location.z }, long = Math.hypot(d.x, d.z) || 1;
    player.applyKnockback({ x: (d.x / long) * 1.6, z: (d.z / long) * 1.6 }, near.location.y > player.location.y + 1 ? 0.5 : 0.2);
    particle(player.dimension, "soul", up(player), { count: 4, spread: 0.2 });
    if (now() % 40 >= 10) continue;
    hurt(player, 2, undefined, "magic");
    hint(player, "§c", "chain", near.name);
  }
});
together("LONELY_PATHS", (dungeon, party) => {
  for (const player of party) {
    if (!matesOf(dungeon, player).some(mate => far(mate, player) < 5)) continue;
    player.addEffect("slowness", 40, { amplifier: 1, showParticles: false });
    player.addEffect("weakness", 40, { showParticles: false });
    if (now() % 60 < 10) hint(player, "§7", "lonely");
  }
});
/** Je zwei hängen an einer Kette von höchstens sechs Blöcken (bleibt einer übrig, hängt er am ersten). */
const CHAIN = 6;
together("CHAINED", (dungeon, party) => {
  const list = [...party].sort((a, b) => (a.id < b.id ? -1 : 1));
  for (let k = 0; k < list.length; k += 2) {
    const a = list[k], b = list[k + 1] ?? list[0], long = far(a, b);
    if (a === b) continue;
    line(dungeon.dimension, "minecraft:basic_smoke_particle", up(a, 0.9), up(b, 0.9), Math.max(0.6, long / 20));
    if (long > 16) {
      b.teleport(a.location, { keepVelocity: false });
      sound(dungeon.dimension, "CHAIN_BREAK", a.location, { volume: 0.8, pitch: 0.8 });
      hint(b, "§7", "chained", a.name);
    } else if (long > CHAIN) {
      const pull = Math.min(1.4, (long - CHAIN) * 0.35), d = { x: (b.location.x - a.location.x) / long, z: (b.location.z - a.location.z) / long };
      a.applyKnockback({ x: d.x * pull, z: d.z * pull }, 0.1);
      b.applyKnockback({ x: -d.x * pull, z: -d.z * pull }, 0.1);
      if (long > CHAIN + 1) sound(dungeon.dimension, "CHAIN_HIT", a.location, { volume: 0.5, pitch: 0.8 });
    }
  }
});

// ------------------------------------------------------------------------------------------------ Geteiltes
/** Damit geteilter Schaden und geteilte Heilung nicht wieder geteilt werden. */
let sharing = false;
const shared = fn => {
  sharing = true;
  try {
    fn();
  } finally {
    sharing = false;
  }
};
afterDamage("Blutsbande", hit => {
  if (sharing || hit.target.typeId !== "minecraft:player" || hit.amount <= 0 || !under(hit.target, DungeonBane.BLOOD_BOND)) return;
  const { target, amount } = hit;
  shared(() => matesOf(visitOf(target).dungeon, target).forEach(mate => hurt(mate, amount / 2, undefined, "magic", { quiet: true })));
});
world.afterEvents.entityHeal.subscribe(guard("Lebensband", ({ healedEntity: player, healing }) => {
  if (sharing || player?.typeId !== "minecraft:player" || !(healing > 0) || !under(player, DungeonBane.LIFE_BOND)) return;
  shared(() => matesOf(visitOf(player).dungeon, player).forEach(mate => {
    const life = mate.getComponent("minecraft:health");
    if (far(mate, player) <= 16 && life.currentValue < life.effectiveMax) heal(mate, healing / 2);
  }));
}));
const FIRE = "kaw:angesteckt";
together("SHARED_SUFFERING", (dungeon, party) => {
  for (const player of party) for (const mate of matesOf(dungeon, player)) {
    if (far(mate, player) >= 4) continue;
    // (was übersprang, ist schwach und kurz – es springt nicht weiter)
    for (const id of ["poison", "slowness"]) {
      const effect = player.getEffect(id);
      if (!effect || effect.duration <= 100 || mate.getEffect(id)) continue;
      mate.addEffect(id, 100);
      particle(mate.dimension, "witch", up(mate), { count: 6, spread: 0.3 });
    }
    const memo = visitOf(mate)?.memo;
    if (player.getComponent("minecraft:onfire") && !mate.getComponent("minecraft:onfire") && memo && now() > (memo[FIRE] ?? 0) && now() > (visitOf(player)?.memo[FIRE] ?? 0)) {
      mate.setOnFire(3, true);
      memo[FIRE] = now() + 100;
    }
  }
});
together("SHARED_HUNGER", (dungeon, party) => {
  const hunger = party.map(player => player.getComponent("minecraft:player.hunger")), drops = party.map((player, i) => Math.max(0, (visitOf(player)?.memo.food ?? hunger[i].currentValue) - hunger[i].currentValue)), total = drops.reduce((a, b) => a + b, 0);
  party.forEach((player, i) => {
    const more = total - drops[i];
    if (more > 0) hunger[i].setCurrentValue(Math.max(0, hunger[i].currentValue - more));
    const visit = visitOf(player);
    if (visit) visit.memo.food = Math.max(0, hunger[i].currentValue - 0);
  });
});
together("SHARED_LOOP", (dungeon, party) => {
  const memo = memoOf(dungeon);
  for (const player of party) trace(visitOf(player)?.memo ?? {}, player);
  memo.leaps ??= now() + 2400;
  if (now() < memo.leaps) return;
  memo.leaps = now() + 2400;
  for (const player of party) if (visitOf(player)) rewind(player, visitOf(player).memo, "shared_loop");
});
/**
 * Die Erfahrungskugeln eines Gegners (`xp` legt das Spiel selbst hin): Ein Champion gibt dreimal so viel, unter dem Segen der Weisheit gibt jeder doppelt so
 * viel, und geteilte Erfahrung bekommen alle – und die Hälfte mehr.
 */
export function reward(killer, xp, dimension, at, champion = false) {
  if (!(xp > 0) || killer?.typeId !== "minecraft:player" || !killer.isValid || !(champion || visitOf(killer))) return;
  const all = xp * (champion ? 3 : 1) * (under(killer, DungeonBane.WISDOM) ? 2 : 1), mates = under(killer, DungeonBane.SHARED_EXPERIENCE) ? matesOf(visitOf(killer).dungeon, killer) : [];
  if (mates.length) {
    const each = Math.round(all * 1.5);
    for (const player of [killer, ...mates]) {
      const amount = player === killer ? each - xp : each;
      player.addExperience(amount);
      emit("xp_given", { player, amount });
    }
  } else if (all > xp) dimension.spawnXp({ x: at.x, y: at.y + 0.5, z: at.z }, all - xp);
}
world.afterEvents.entityDie.subscribe(guard("Erfahrung im Dungeon", ({ deadEntity: dead, damageSource }) => {
  // (Wächter und Endgegner zählen unten: Ihre Erfahrung legt das Gerüst der Bosse hin)
  if (dead.isValid && !dead.hasTag(SUMMONED) && !dead.hasTag(TAG.boss)) reward(culprit(damageSource), xpOf(dead), dead.dimension, dead.location, dead.hasTag(TAG.champion));
}));
on("boss_defeated", ({ id, killer, dimension, at }) => at && reward(killer, xpOfBoss(id), dimension, at));

// ------------------------------------------------------------------------------------------------ Rollen
const told = new Set();
const once = (player, key, fn) => {
  const id = `${player.id} ${key}`;
  if (told.has(id)) return;
  told.add(id);
  fn();
};
onGone(player => [...told].forEach(id => id.startsWith(`${player.id} `) && told.delete(id)));
together("THE_CHOSEN", (dungeon, party) => {
  for (const player of party) {
    const floor = Math.max(0, dungeon.floorOf(player.location)), one = roleOf(dungeon, "THE_CHOSEN", floor);
    once(player, `auserwählt ${floor} ${one.id}`, () => say(player, "§6", "the_chosen", one.name));
  }
});
for (const role of ["KEY_BEARER", "PACK_MULE"]) together(role, (dungeon, party) => {
  const one = roleOf(dungeon, role);
  for (const player of party) {
    once(player, `${role} ${one.id}`, () => say(player, "§6", role.toLowerCase(), one.name));
    if (role === "PACK_MULE") setStats(player, "dungeon_gruppe", player.id === one.id ? { speed: -0.12 } : undefined);
  }
}, (dungeon, party) => party.forEach(player => setStats(player, "dungeon_gruppe")));
together("UNEQUAL_POWERS", (dungeon, party) => {
  for (const player of party) {
    const floor = Math.max(0, dungeon.floorOf(player.location)), roles = unequal(dungeon, floor);
    setStats(player, "dungeon_gruppe", player.id === roles?.[0].id ? { melee: 0.3 } : player.id === roles?.[1].id ? { melee: -0.3 } : undefined);
    if (roles) once(player, `kräfte ${floor} ${roles.map(r => r.id)}`, () => say(player, "§6", "unequal_powers", roles[0].name, roles[1].name));
  }
}, (dungeon, party) => party.forEach(player => setStats(player, "dungeon_gruppe")));

// ------------------------------------------------------------------------------------------------ Der Verräter, Bruderzwist, Schwarzer Peter
const findMate = (party, id) => party.find(player => player.id === id);
together("TRAITOR", (dungeon, party) => {
  if (dungeon.data.traitor) return;
  const one = pick(party);
  dungeon.data.traitor = one.id;
  dungeon.save();
  title(one, { rawtext: [{ text: "§4" }, t("title.kingdomsatwar.dungeon.traitor")] }, { rawtext: [{ text: "§7" }, t("title.kingdomsatwar.dungeon.traitor.sub")] }, { fadeIn: 10, stay: 70, fadeOut: 20 });
  for (const player of party) if (player !== one) say(player, "§4", "traitor_among");
});
// Wer es war, erfährt man erst, wenn der Endgegner fällt
onFallen((dungeon, floor, last) => {
  if (!last || !dungeon.has(DungeonBane.TRAITOR) || !dungeon.data.traitor) return;
  const name = world.getAllPlayers().find(player => player.id === dungeon.data.traitor)?.name ?? "?";
  for (const player of dungeon.people) say(player, "§4", "traitor_was", name);
});
const PETER = 1200;
function handOver(dungeon, party, to, from) {
  Object.assign(memoOf(dungeon), { peter: to.id, since: now(), from: from?.id });
  sound(dungeon.dimension, "SOUL_ESCAPE", to.location, { volume: 1.2, pitch: 0.8 });
  all(party, "§5", "peter", to.name);
}
/** Wer den Schwarzen Peter gerade hat (Kennung). */
export const carrierOf = dungeon => memos.get(dungeon.index)?.peter;
together("BLACK_PETER", (dungeon, party) => {
  const memo = memoOf(dungeon), carrier = findMate(party, memo.peter);
  if (!carrier) return handOver(dungeon, party, pick(party));
  const held = now() - memo.since;
  particle(dungeon.dimension, "soul_fire_flame", up(carrier, 1.1), { count: 3, spread: 0.25, speed: 0.01 });
  if (held >= PETER) {
    for (const [id, amplifier] of [["wither", 1], ["slowness", 2], ["weakness", 1], ["darkness", 0]]) carrier.addEffect(id, 200, { amplifier });
    sound(dungeon.dimension, "WITHER_SPAWN", carrier.location, { volume: 0.6, pitch: 1.4 });
    all(party, "§5", "peter_struck", carrier.name);
    return handOver(dungeon, party, pick(matesOf(dungeon, carrier)));
  }
  if (held % 200 < 10 && held > 0) hint(carrier, "§5", "peter_left", Math.round((PETER - held) / 20));
  return undefined;
});
const betrays = (dungeon, attacker) => under(attacker, DungeonBane.TRAITOR) && dungeon.data.traitor === attacker.id;
// Der Verräter heilt sich um das, was er den Gefährten antut
afterDamage("Verräter", ({ target, attacker, amount }) => {
  if (sharing || !(amount > 0) || target.typeId !== "minecraft:player" || attacker?.typeId !== "minecraft:player" || attacker.id === target.id) return;
  const dungeon = visitOf(attacker)?.dungeon;
  if (dungeon?.party.some(player => player.id === target.id) && betrays(dungeon, attacker)) heal(attacker, amount);
});
/** Einer schlägt einen Gefährten: Der Schwarze Peter springt über, im Bruderzwist tut es doppelt weh. */
onDamage("Gefährten", 38, hit => {
  const { attacker, target } = hit;
  if (target.typeId !== "minecraft:player" || attacker?.typeId !== "minecraft:player" || attacker.id === target.id) return;
  const visit = visitOf(attacker), party = visit?.dungeon.party;
  if (!party?.some(player => player.id === target.id)) return;
  if (under(attacker, DungeonBane.STRIFE)) hit.amount *= 2;
});
/** Wer eben zuschlug (Kennung -> Tick): Ein Hieb zählt nur einmal, gleich, wie das Spiel ihn meldet. */
const struck = new Map();
/** Er schlägt nach einem Gefährten, ob der Hieb ihm nun etwas tut oder nicht. */
function meet(attacker, target) {
  if (attacker?.typeId !== "minecraft:player" || target?.typeId !== "minecraft:player" || struck.get(attacker.id) === now()) return;
  const visit = visitOf(attacker), { dungeon } = visit ?? {}, party = dungeon?.party ?? [];
  if (!party.some(player => player.id === target.id) || !party.some(player => player.id === attacker.id)) return;
  struck.set(attacker.id, now());
  const memo = memoOf(dungeon), strife = under(attacker, DungeonBane.STRIFE), forced = strife || betrays(dungeon, attacker);
  if (under(attacker, DungeonBane.BLACK_PETER) && memo.peter === attacker.id && memo.from !== target.id) handOver(dungeon, party, target, attacker);
  // (wo Spieler einander sonst nichts tun können, zählt der Schlag als Wucht)
  if (!forced || world.gameRules.pvp) return;
  const blow = (ask("weapon_damage", { player: attacker, stack: attacker.getComponent("minecraft:equippable").getEquipment("Mainhand") }, 1) + might(attacker)) * (strife ? 2 : 1);
  if (blow < 0.5 || !hurt(target, blow, undefined, "contact")) return;
  push(target, attacker.location, 0.4, 0.2);
  if (under(attacker, DungeonBane.TRAITOR)) heal(attacker, blow);
}
world.afterEvents.entityHitEntity.subscribe(guard("Gefährten", ({ damagingEntity, hitEntity }) => meet(damagingEntity, hitEntity)));
// (Ist „Friendly Fire“ aus, meldet das Spiel den Hieb nicht, nur dass er ausholt: Dann trifft er, wen er dabei vor sich sieht)
world.afterEvents.playerSwingStart.subscribe(guard("Gefährten", ({ player, swingSource }) => {
  if (swingSource !== "Attack" || world.gameRules.pvp || !visitOf(player)) return;
  meet(player, player.getEntitiesFromViewDirection({ maxDistance: 3.5 })[0]?.entity);
}));
world.afterEvents.playerLeave.subscribe(({ playerId }) => struck.delete(playerId));

// ------------------------------------------------------------------------------------------------ Tausch, Zeichen, Heerschar, Spiegelbande
const SWAP = 3600, MARK = 2400;
together("SOUL_SWAP", (dungeon, party) => {
  const memo = memoOf(dungeon);
  memo.swap ??= now() + SWAP;
  const left_ = memo.swap - now();
  if (left_ > 0) {
    if (left_ <= 100 && left_ > 90) all(party, "§d", "soul_swap_soon");
    return;
  }
  memo.swap = now() + SWAP;
  const a = pick(party), b = pick(matesOf(dungeon, a)), [pa, pb] = [a.location, b.location], [ra, rb] = [a.getRotation(), b.getRotation()];
  a.teleport(pb, { rotation: rb, keepVelocity: false });
  b.teleport(pa, { rotation: ra, keepVelocity: false });
  for (const at of [pa, pb]) {
    particle(dungeon.dimension, "reverse_portal", { ...at, y: at.y + 1 }, { count: 30, spread: { x: 0.3, y: 0.6, z: 0.3 }, speed: 0.05 });
    sound(dungeon.dimension, "ENDERMAN_TELEPORT", at, { pitch: 0.6 });
  }
  all(party, "§d", "soul_swap", a.name, b.name);
});
together("THE_MARK", (dungeon, party) => {
  const memo = memoOf(dungeon);
  let target = findMate(party, memo.mark);
  if (!target || now() - memo.marked >= MARK) {
    target = pick(target ? matesOf(dungeon, target) : party);
    Object.assign(memo, { mark: target.id, marked: now() });
    all(party, "§6", "marked", target.name);
    sound(dungeon.dimension, "BELL_BLOCK", target.location, { pitch: 0.5 });
  }
  if (left(target, "glowing") < 60) give(target, "glowing", 120, 0, { quiet: true });
  // (Bedrock lässt einem Wesen sein Ziel nicht vorschreiben: Ein Hauch von einem Treffer macht den Gezeichneten zu dem, der es ärgerte)
  for (const foe of dungeon.dimension.getEntities({ location: target.location, maxDistance: 24, tags: [TAG.mob], excludeTags: [TAG.boss, TAG.phantom] })) {
    if (foe.target?.id === target.id || (memo.lured?.get(foe.id) ?? 0) > now()) continue;
    (memo.lured ??= new Map()).set(foe.id, now() + 200);
    foe.applyDamage(0.01, { cause: "entityAttack", damagingEntity: target });
  }
});
world.afterEvents.entityDie.subscribe(guard("Heerschar", ({ deadEntity: dead }) => {
  if (!dead.isValid || !dead.hasTag(TAG.mob) || dead.hasTag(TAG.extra) || dead.hasTag(TAG.boss)) return;
  const dungeon = dungeonOf(dead), note = noteOf(dead), size = dungeon?.party.length ?? 0;
  if (size < 2 || !note?.spec || !dungeon.has(DungeonBane.HOST_PER_HEAD)) return;
  const chance = 0.5 * (size - 1), count = Math.floor(chance) + (Math.random() < chance % 1 ? 1 : 0), at = dead.location, room = dungeon.plan.rooms()[note.room];
  for (let k = 0; k < count; k++) later(20 + k * 10, () => summon(dungeon, room, { ...plain(note.spec), at, yaw: Math.random() * 360 }, { extra: true }), "Nachschub");
  if (count) particle(dead.dimension, "large_smoke", up(dead), { count: 12, spread: { x: 0.3, y: 0.5, z: 0.3 }, speed: 0.02 });
}));
bane("HOST_PER_HEAD", { strike({ dungeon }, hit) {
  const size = dungeon.party.length;
  if (size > 1 && noteOf(hit.target)) hit.amount /= 1 + 0.3 * (size - 1);
} });
together("MIRROR_GANG", (dungeon, party) => {
  const memo = memoOf(dungeon);
  for (const player of party) {
    const room = dungeon.roomAt(player.location), halls = (memo.halls ??= new Set());
    if (room?.kind !== Kind.HALL || halls.has(room)) continue;
    halls.add(room);
    party.forEach((owner, k) => {
      const at = facingSpot(dungeon, room, player, 1.6 * (k - (party.length - 1) / 2));
      if (at) shade(dungeon, owner, at);
    });
    party.forEach(mate => hint(mate, "§5", "mirror_gang"));
  }
});

// ------------------------------------------------------------------------------------------------ Fremde Gesichter, Misstrauen
bane("STRANGE_FACES", { tick: ({ player }) => void (player.nameTag !== "" && (player.nameTag = "")), leave: ({ player }) => publish(player) });
/** Für ein paar Sekunden steht dort, wo ein Gefährte steht, ein Gegner. (In Java sieht es nur einer; hier sehen es alle – das Misstrauen gilt dann jedem.) */
together("DISTRUST", (dungeon, party) => {
  const memo = memoOf(dungeon);
  if (memo.mask || Math.random() * 180 >= 1) return;
  const mate = pick(party), mask = dungeon.dimension.spawnEntity(creature("zombie"), mate.location, { initialRotation: mate.getRotation().y }), until = now() + 80 + Math.floor(Math.random() * 40);
  mask.addTag("kaw_shadow_behind");
  mate.addEffect("invisibility", 130, { showParticles: false });
  memo.mask = mask;
  const run = system.runInterval(() => {
    if (mask.isValid && mate.isValid && alive(mate) && now() < until) return void mask.teleport(mate.location, { rotation: mate.getRotation() });
    system.clearRun(run);
    memo.mask = undefined;
    if (mask.isValid) mask.remove();
    if (mate.isValid) mate.removeEffect("invisibility");
  }, 1);
});

// ------------------------------------------------------------------------------------------------ Tod und Heimkehr
onDying((player, dungeon) => {
  const mates = matesOf(dungeon, player), has = name => dungeon.has(DungeonBane[name]);
  if (!mates.length) return;
  if (has("SHARED_FATE")) {
    shared(() => mates.forEach(mate => hurt(mate, mate.getComponent("minecraft:health").currentValue / 2, undefined, "magic", { quiet: true })));
    all(mates, "§4", "shared_fate", player.name);
  }
  // Gefallene Schatten: Aus dem Gefallenen erhebt sich sein Schatten, mit allem, was er trug
  if (has("FALLEN_SHADOWS")) shade(dungeon, player, player.location);
  if (has("TRAITOR") && dungeon.data.traitor) {
    const traitor = findMate(mates, dungeon.data.traitor);
    // (der Verräter erbt, was der Gefallene aus den Truhen holte)
    if (traitor) for (const slot of slotsOf(player)) {
      if (!slot.hasItem() || !marked(slot)) continue;
      const rest = traitor.getComponent("minecraft:inventory").container.addItem(slot.getItem());
      slot.setItem(undefined);
      if (rest) traitor.dimension.spawnItem(rest, traitor.location);
    }
  }
  if (has("SOUL_PLEDGE")) for (const mate of mates) {
    forfeit(mate);
    say(mate, "§4", "soul_pledge", player.name);
    sound(mate.dimension, "SOUL_ESCAPE", mate.location, { pitch: 0.5 });
  }
});
const AWAY = new Set([Kind.CHAMBER, Kind.GUARD, Kind.HALL, Kind.PASSAGE, Kind.SHRINE]);
onArrive((player, dungeon) => {
  if (!dungeon.has(DungeonBane.SEPARATE_WAYS)) return;
  const taken = new Set(matesOf(dungeon, player).map(mate => dungeon.roomAt(mate.location)));
  if (!taken.size) return;
  const room = pick(dungeon.plan.rooms().filter(r => r.floor === 0 && !taken.has(r) && dungeon.built(r) && AWAY.has(r.kind))), spot = room && spotIn(dungeon, room);
  if (!spot) return;
  player.teleport(spot, { keepVelocity: false });
  hint(player, "§3", "separate_ways");
});
/** Hinaus: Kein Zurück (bis der Endgegner fällt), Rückweg versperrt (bis zum ersten Wächter), Nur gemeinsam (alle am Tor). */
onLeave((player, dungeon) => {
  const { data, party } = dungeon;
  if (dungeon.has(DungeonBane.NO_RETURN) && !data.slain) return word("no_return");
  if (dungeon.has(DungeonBane.NO_WAY_BACK) && !data.open) return word("no_way_back");
  if (!dungeon.has(DungeonBane.ONLY_TOGETHER) || party.length < 2) return undefined;
  const here = party.filter(mate => far(mate, player) <= 8).length;
  return here < party.length ? word("only_together", here, party.length) : undefined;
});
/**
 * Gemeinsame Heimkehr (Schriftrolle der Heimkehr): Wer mitkommt – alle anderen, wenn sie in zehn Blöcken stehen. Steht einer weiter fort, geht niemand
 * (undefined, die Schriftrolle bleibt). Ohne den Fluch: niemand mit.
 */
export function homecoming(player) {
  const dungeon = dungeonOf(player), mates = dungeon?.has(DungeonBane.SHARED_HOMECOMING) ? matesOf(dungeon, player) : [];
  const missing = mates.filter(mate => far(mate, player) > 10);
  if (missing.length) return void hint(player, "§c", "homecoming_missing", missing.map(mate => mate.name).join(", "));
  for (const mate of mates) say(mate, "§6", "homecoming_along", player.name);
  return mates;
}

