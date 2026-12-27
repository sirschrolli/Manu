// Die Plätze der Hüter: Hüterstein, Hexenkessel, Seelenglocke, Sternengelege, Uhrwerkherz, Rabenbanner, Flammenaltar, Leerenthron, Orgelpult und Schlangenaltar. Kommt jemand auf
// achtundvierzig Blöcke heran, steht der Hüter dort und schläft (er weckt sich selbst, wenn jemand nah genug ist); wer noch weiter weg ist, bekommt eine Ahnung. Ist er besiegt,
// bleibt der Platz still – bis jemand die richtige Gabe bringt. Was der Block selbst weiß, steht in seinem Zustand „kaw:phase“: schläft, wach, besiegt.
//
// Zahlen wie in Java (KeeperStoneBlockEntity, WitchCauldronBlockEntity, SoulBellBlockEntity, WeaverNestBlockEntity, ClockHeartBlockEntity, RavenBannerBlockEntity).
import { Difficulty, EquipmentSlot, GameMode, world } from "@minecraft/server";
import { on } from "../../core/bus.js";
import { gameTime } from "../../core/clock.js";
import { block } from "../../core/components.js";
import { everyone } from "../../core/everyone.js";
import { book } from "../../core/store.js";
import { actionbar, t } from "../../core/text.js";
import { dist } from "../../core/vec.js";
import { allBosses, bodyPoint, fighter, fx, groundY, summonBoss, yawOf } from "../core/index.js";

const OWN = "kingdomsatwar:", SPAWN = 48, AGAIN = 900;
const voice = (boss, kind) => `${OWN}entity.${boss}.${kind}`;
/** Je Platz: wer dort schläft und wo (vom Block aus), womit man ihn zurückruft, ab wann man etwas ahnt, Farbe, Klang der Ahnung, `rise`: Klang des Erwachens,
 *  `tear`: wie der Platz klingt und stiebt, wenn sein Hüter fällt ([Klang, laut, hoch, Funken]; ohne: nur Rauch), `over`: was über den Block hinausragt (`dress`). */
const SHRINES = {
  keeper_stone: { boss: "stone_keeper", home: [0, 0, -4], gift: `${OWN}moonstone`, warn: 30, color: 0xa8d4ff, sound: [voice("stone_keeper", "ambient"), 1.4, 0.7], look: "frost" },
  witch_cauldron: { boss: "sea_witch", home: [0, 3, 0], floats: true, gift: `${OWN}pearl`, warn: 26, color: 0x7af0c8, sound: [voice("sea_witch", "ambient"), 1.2, 0.8], look: "water" },
  soul_bell: { boss: "soul_shepherd", home: [0, -5, 1], gift: `${OWN}soul_crystal`, warn: 30, color: 0x7ae8dc, sound: [voice("soul_shepherd", "bell"), 1.2, 0.7], look: "fire" },
  weaver_nest: { boss: "star_weaver", home: [0, 0, 0], gift: `${OWN}sky_iron_ingot`, warn: 30, color: 0xb8d4ff, sound: [voice("star_weaver", "ambient"), 1, 0.8], look: "star" },
  clock_heart: { boss: "hour_warden", home: [0, 1, 0], yaw: 0, gift: `${OWN}chronit`, warn: 32, color: 0xffc86a, sound: [voice("hour_warden", "ambient"), 1.4, 0.8], look: "glow" },
  raven_banner: { boss: "robber_knight", over: "raven_flag", home: [2, 0, 2], turned: true, gift: "minecraft:banner", data: 0, warn: 34, color: 0xe4c254, sound: ["HORSE_ANGRY", 2, 0.7], look: "dust", rise: [voice("robber_knight", "horn"), 3, 0.9],
    tear: [`${OWN}block.raven_banner.tear`, 2, 0.9, "dust"], phases: ["guarded", "awake", "fallen"], texts: ["hint", "awake", "fallen"] },
  // Priesterin und König: vor ihrem Altar oder Thron, je nachdem, wohin er blickt (`back`: Sie wendet sich ihm zu)
  flame_altar: { boss: "ignara", home: [0, 0.6, 2], turned: true, back: true, gift: `${OWN}fire_opal`, warn: 34, color: 0xff9a3a, sound: [voice("ignara", "pray"), 1.6, 1], look: "flame", phases: ["praying", "awake", "defeated"],
    rise: [`${OWN}block.flame_altar.ignite`, 2.5, 1], tear: ["FIRE_EXTINGUISH", 2, 0.6, "smoke"] },
  void_throne: { boss: "phasmor", home: [0, 0, 5], turned: true, gift: `${OWN}phasit`, warn: 34, color: 0x3fe6cc, sound: [voice("phasmor", "guard"), 1.6, 0.9], look: "glow", phases: ["guarded", "awake", "defeated"],
    rise: [`${OWN}block.void_throne.kindle`, 2.5, 1], tear: [`${OWN}block.void_throne.kindle`, 2, 0.5, "smoke"] },
  organ_desk: { boss: "sordin", home: [0, 0, 1], turned: true, back: true, gift: `${OWN}echo_crystal`, warn: 36, color: 0x29dfeb, sound: [voice("sordin", "organ"), 1.6, 0.9], look: "glow", phases: ["guarded", "awake", "silenced"],
    texts: ["hint", "awake", "silenced"], rise: [`${OWN}block.organ_desk.kindle`, 2.5, 1], tear: [`${OWN}block.organ_desk.kindle`, 2, 0.5, "smoke"] },
  serpent_altar: { boss: "quetzara", home: [0, 0, 1.4], turned: true, gift: "minecraft:gold_block", warn: 24, color: 0x3fd98a, sound: [voice("quetzara", "hiss"), 2.5, 0.8], look: "leaf", phases: ["sleeping", "awake", "fallen"],
    texts: ["hint", "awake", "fallen"], rise: [`${OWN}block.serpent_altar.offer`, 2, 1], tear: [`${OWN}block.serpent_altar.shatter`, 2, 1, "glow"] },
};
const PHASES = ["sleeping", "awake", "defeated"], TEXTS = ["hint", "awake", "defeated"];
const SLEEPS = 0, AWAKE = 1, BEATEN = 2, STATE = "kaw:phase";
const YAW = { south: 0, west: 90, north: 180, east: -90 };

const nameOf = core => core.typeId.slice(OWN.length);
const keyOf = core => `${core.dimension.id}|${core.location.x},${core.location.y},${core.location.z}`;
const phaseOf = core => (SHRINES[nameOf(core)].phases ?? PHASES).indexOf(core.permutation.getState(STATE));
function setPhase(core, phase) {
  const next = (SHRINES[nameOf(core)].phases ?? PHASES)[phase];
  if (core.permutation.getState(STATE) !== next) core.setPermutation(core.permutation.withState(STATE, next));
  dress(core);
}
/** Was kein Block fasst (über dreißig Bildpunkte), steht als Wesen ohne Verstand auf ihm: beim Rabenbanner Querholz, Knauf und Tuch – zerrissen, wenn sein Herr fiel. */
function dress(core) {
  const { over } = SHRINES[nameOf(core)] ?? {}, { dimension, location: { x, y, z } } = core;
  if (!over) return;
  const at = { x: x + 0.5, y, z: z + 0.5 }, [old, ...twins] = dimension.getEntities({ type: OWN + over, location: at, maxDistance: 0.7 }), stage = phaseOf(core) === BEATEN ? 1 : 0;
  for (const twin of twins) twin.remove();
  const flag = old ?? dimension.spawnEntity(OWN + over, at, { initialRotation: YAW[core.permutation.getState("minecraft:cardinal_direction")] ?? 0 });
  if (flag.getProperty("kingdomsatwar:stage") !== stage) flag.setProperty("kingdomsatwar:stage", stage);
}
/** Der Block ist fort, gleich wodurch: Was auf ihm stand, geht mit. */
function undress({ block: core, dimension, brokenBlockPermutation: { type } }) {
  const over = SHRINES[type.id.slice(OWN.length)]?.over, { x, y, z } = core.location;
  if (over && core.typeId !== type.id) for (const e of dimension.getEntities({ type: OWN + over, location: { x: x + 0.5, y, z: z + 0.5 }, maxDistance: 0.7 })) e.remove();
}
const say = (core, player, text, color) => actionbar(player, color, t(`block.kingdomsatwar.${nameOf(core)}.${text}`));
const peaceful = () => world.getDifficulty() === Difficulty.Peaceful;

/** Besiegt, während der Block nicht geladen war: Das holt er nach, sobald er es ist. */
const beaten = book("kaw:schreine", () => ({}));
const missing = new Map(), warned = new Map();

/** Sein Platz: { at, yaw } – bei Banner, Altar und Thron (`turned`) je nachdem, wohin sie blicken: [links, hoch, davor]. */
export function homeOf(core) {
  const shrine = SHRINES[nameOf(core)], { x, y, z } = core.location, [a, b, c] = shrine.home;
  const middle = { x: x + 0.5, y, z: z + 0.5 };
  if (shrine.turned) {
    const yaw = YAW[core.permutation.getState("minecraft:cardinal_direction")] ?? 0, at = bodyPoint(middle, yaw, a, 0, c);
    return { at: { ...at, y: (groundY(core.dimension, { ...at, y: y + 0.5 }, 1, 6) ?? y) + b }, yaw: shrine.back ? yaw + 180 : yaw };
  }
  const at = { x: middle.x + a, y: y + b, z: middle.z + c };
  if (!shrine.floats && b <= 0 && (a || c)) at.y = groundY(core.dimension, { ...at, y: at.y + 1.2 }, 0.5, 5) ?? at.y;
  return { at, yaw: shrine.yaw ?? (a || c ? yawOf({ x: middle.x - at.x, z: middle.z - at.z }) : Math.random() * 360) };
}

function place(core, awake, target) {
  const shrine = SHRINES[nameOf(core)], { at, yaw } = homeOf(core);
  const boss = summonBoss(OWN + shrine.boss, core.dimension, at, { home: at, yaw, lair: keyOf(core), awaken: awake, target });
  if (!boss) return undefined;
  setPhase(core, awake ? AWAKE : SLEEPS);
  if (awake && shrine.rise) fx.sound(core.dimension, shrine.rise[0], at, shrine.rise[1], shrine.rise[2]);
  return boss;
}

/** Jede Sekunde, solange der Platz geladen ist. */
export function watch(core) {
  const id = keyOf(core), shrine = SHRINES[nameOf(core)], { dimension, location } = core;
  if (!shrine) return;
  dress(core);
  if (beaten.data[id]) {
    delete beaten.data[id];
    beaten.touch();
    setPhase(core, BEATEN);
  }
  const middle = { x: location.x + 0.5, y: location.y + 0.5, z: location.z + 0.5 }, all = allBosses().filter(b => b.lair === id), [boss, ...twins] = all.filter(b => b.state !== "dying");
  if (phaseOf(core) === BEATEN) {
    // (wer jetzt noch zu ihm gehört, lag im Speicher, als er besiegt wurde: So blieb bis 1.0.9 manchmal einer zurück)
    for (const left of [boss, ...twins]) left?.leave();
    return;
  }
  for (const twin of twins) twin.leave();
  if (all.some(b => b.state === "dying")) return void missing.delete(id);      // (gleich ist der Platz besiegt)
  const near = everyone().filter(p => p.isValid && p.dimension.id === dimension.id && dist(p.location, middle) < SPAWN && p.getGameMode() !== GameMode.Spectator);
  if (!boss) {
    if (!near.length || peaceful()) return void missing.delete(id);
    // erst beim dritten Mal: Womöglich ist er nur noch nicht geladen
    const times = (missing.get(id) ?? 0) + 1;
    missing.set(id, times);
    if (times >= 3) missing.delete(id), place(core, false);
    return;
  }
  missing.delete(id);
  setPhase(core, boss.state === "sleep" ? SLEEPS : AWAKE);
  if (near.length) fx.burst(dimension, shrine.look, { ...middle, y: middle.y + 0.6 }, { n: boss.state === "sleep" ? 3 : 8, radius: 0.4, speed: 0.6, lift: 0.8, size: 0.2, ticks: 24, color: shrine.color });
  if (boss.state !== "sleep") return;
  const now = gameTime();
  for (const player of near) {
    const mark = `${player.id}|${id}`;
    if (!fighter(player) || dist(player.location, middle) > shrine.warn || now - (warned.get(mark) ?? -AGAIN) < AGAIN) continue;
    warned.set(mark, now);
    say(core, player, "warning", fx.chatColor(shrine.color));
    fx.sound(dimension, shrine.sound[0], middle, shrine.sound[1], shrine.sound[2]);
  }
}

/** Hält er die Gabe? (Bei Bannern steht die Farbe im Datenwert, den Scripts nicht lesen können: schwarz ist 0.) */
const brings = (player, stack, { gift, data }) => stack?.typeId === gift
  && (data === undefined || player.runCommand(`testfor @s[hasitem={item=${gift},data=${data},location=slot.weapon.mainhand}]`).successCount > 0);

/** Jemand berührt den Platz: Er sagt, wie es um seinen Hüter steht – und wer die Gabe bringt, ruft ihn zurück. */
export function touch(core, player) {
  const shrine = SHRINES[nameOf(core)], phase = phaseOf(core), hand = player.getComponent("minecraft:equippable"), stack = hand?.getEquipment(EquipmentSlot.Mainhand);
  if (phase !== BEATEN || !brings(player, stack, shrine)) return say(core, player, (shrine.texts ?? TEXTS)[phase], phase === BEATEN ? "§7" : fx.chatColor(shrine.color));
  if (peaceful()) return say(core, player, "peaceful", "§7");
  if (allBosses().some(b => b.lair === keyOf(core)) || !place(core, true, fighter(player) ? player : undefined)) return undefined;
  if (player.getGameMode() !== GameMode.Creative) {
    const left = stack.amount - 1;
    if (left > 0) stack.amount = left;
    hand.setEquipment(EquipmentSlot.Mainhand, left > 0 ? stack : undefined);
  }
  fx.burst(core.dimension, shrine.look, { x: core.location.x + 0.5, y: core.location.y + 1.2, z: core.location.z + 0.5 }, { n: 40, radius: 0.5, speed: 3, color: shrine.color });
  return undefined;
}

block("kingdomsatwar:shrine", {
  onTick: ({ block: core }) => watch(core),
  onPlayerInteract: ({ block: core, player }) => player && touch(core, player),
  onBreak: undress,
});

on("boss_defeated", ({ lair }) => {
  const [, dimension, x, y, z] = typeof lair === "string" ? /^(.+)\|(-?\d+),(-?\d+),(-?\d+)$/.exec(lair) ?? [] : [];
  if (!dimension) return;
  let core;
  try {
    core = world.getDimension(dimension).getBlock({ x: +x, y: +y, z: +z });
  } catch {
    core = undefined;
  }
  if (core && !SHRINES[nameOf(core)]) return;               // der Platz ist fort
  if (core) {
    setPhase(core, BEATEN);
    const { color, tear: [id, volume, pitch, look = "smoke"] = [] } = SHRINES[nameOf(core)], at = { x: core.location.x + 0.5, y: core.location.y + 1.1, z: core.location.z + 0.5 };
    if (id) fx.sound(core.dimension, id, at, volume, pitch);
    fx.burst(core.dimension, look, at, { n: 34, radius: 0.5, speed: 2, lift: look === "smoke" ? 1 : -1, size: 0.4, ticks: 30, color: look === "smoke" ? undefined : color });
  } else {
    beaten.data[lair] = 1;
    beaten.touch();
  }
});
