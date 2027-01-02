// Die Rüstung zuletzt, wie in Java: Was ein Fluch, ein Ring oder ein Talent an einem Hieb ändert, muss danach noch durch die Rüstung (harte Hiebe gehen weiter hindurch als sanfte).
// Bei Spielern mit getragener und dazugegebener Rüstung, Schutzzaubern, Widerstandskraft und verbeultem Blech; bei Wesen mit angewachsener und dazugelegter.
import { EnchantmentTypes, ItemStack, world } from "@minecraft/server";
import { gauge, through } from "../core/armor.js";
import { hurt } from "../core/combat.js";
import { onDamage } from "../core/damage.js";
import { clear, give } from "../core/effects.js";
import { setStats } from "../core/stats.js";
import { enchant } from "../craft/enchant.js";
import { refit, thunder } from "../craft/gear.js";
import { image } from "../dungeon/mirror/fight.js";
import { fightOf } from "../mobs/fight.js";
import { difficulty } from "../mobs/strike.js";
import { probe } from "./lib/probe.js";

const say = (...parts) => console.warn(`[KAW] MESSUNG ${parts.map(p => (typeof p === "string" ? p : JSON.stringify(p))).join(" ")}`);
const round = v => Math.round(v * 1000) / 1000, SLOTS = [["Head", "helmet"], ["Chest", "chestplate"], ["Legs", "leggings"], ["Feet", "boots"]];

probe("ruestung_spieler", async ({ ok, player, wait }) => {
  const { me } = await player(), life = me.getComponent("minecraft:health"), worn = me.getComponent("minecraft:equippable");
  let raw = 0, factor = 1;
  onDamage("Probe: was das Spiel meldet", 1, hit => void (hit.target.id === me.id && (raw = hit.plate?.was ?? hit.amount)));
  onDamage("Probe: eine Regel des Getroffenen", 140, hit => void (hit.target.id === me.id && (hit.amount *= factor)));
  const dress = (metal, level) => SLOTS.forEach(([slot, piece]) => {
    const stack = metal && new ItemStack(`minecraft:${metal}_${piece}`);
    if (level) stack.getComponent("minecraft:enchantable").addEnchantment({ type: EnchantmentTypes.get("protection"), level });
    worn.setEquipment(slot, stack || undefined);
    refit(me);                                                              // (was ein Script anlegt, fällt sonst erst nach fünf Sekunden auf)
  });
  const cases = [
    { name: "ohne Rüstung", armor: 0, hard: 0, factor: 1.5 },
    { name: "Eisen", metal: "iron", armor: 15, hard: 0, factor: 1 },
    { name: "Eisen, Fluch der dünnen Haut", metal: "iron", armor: 15, hard: 0, factor: 1.5 },
    { name: "Diamant, Fluch der dünnen Haut", metal: "diamond", armor: 20, hard: 8, factor: 1.5 },
    { name: "Diamant, ein Drittel weniger", metal: "diamond", armor: 20, hard: 8, factor: 0.67 },
    { name: "Eisen und fünf Punkte dazu", metal: "iron", armor: 20, hard: 2, stats: { armor: 5, toughness: 2 }, factor: 1.5 },
    { name: "Eisen mit Schutz zwei", metal: "iron", level: 2, armor: 15, hard: 0, factor: 1.5, kept: 1 - 0.04 * 8 * 1.15 },       // (Schutz wirkt in der Mod 1,15-mal so stark)
    { name: "Eisen mit Widerstandskraft", metal: "iron", armor: 15, hard: 0, factor: 1.5, resist: 0, kept: 0.8 },
    { name: "Eisen, zweimal verbeult", metal: "iron", armor: 7, hard: 0, dents: 1, factor: 1 },
    { name: "nackt, acht Punkte von uns", armor: 8, hard: 0, stats: { armor: 8 }, factor: 0.5 },
  ];
  for (const { name, metal, level, armor, hard, stats, resist, dents, factor: times, kept = 1 } of cases) {
    factor = 1;
    dress(metal, level);
    setStats(me, "probe", stats);
    if (resist !== undefined) me.addEffect("resistance", 400, { amplifier: resist });
    if (dents !== undefined) give(me, "dented_armor", 400, dents, { quiet: true });
    await wait(12);
    factor = times;
    for (const base of [3, 11]) {
      life.resetToMaxValue();
      const before = life.currentValue;
      hurt(me, base, undefined);
      const lost = before - life.currentValue, full = base * times, due = full * through(full, armor, hard) * kept;
      say(name, base, "das Spiel meldet", round(raw), "kostet", round(lost), "Java", round(due));
      ok(Math.abs(lost - due) <= 0.03 * due + 0.02, `${name}, ${base} Schaden: ${round(lost)} statt ${round(due)}`);
      await wait(12);
    }
    me.removeEffect("resistance");
    clear(me, "dented_armor");
  }
  factor = 1;
  dress();
  setStats(me, "probe");
}, { seconds: 60 });

/** Spieler gegen Spieler: Was den Hieb härter macht, ob fest oder als Anteil, zählt vor der Rüstung des anderen. Und ein Donnerschlag trifft für sich, gleich nach dem Hieb. */
probe("ruestung_duell", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player(), { me: other } = await player({ at: { x: at.x + 4.5, y: at.y, z: at.z + 0.5 } }), life = other.getComponent("minecraft:health");
  SLOTS.forEach(([slot, piece]) => other.getComponent("minecraft:equippable").setEquipment(slot, new ItemStack(`minecraft:diamond_${piece}`)));
  refit(other);
  for (const [name, stats, change] of [["ohne Zuschlag", undefined, v => v], ["ein halber Zuschlag", { damage: 0.5 }, v => v * 1.5], ["drei Punkte Angriff, dann doppelt", { attack: 3, melee: 1 }, v => (v + 3) * 2]]) {
    setStats(me, "probe", stats);
    for (const base of [4, 10]) {
      await wait(14);
      life.resetToMaxValue();
      const before = life.currentValue, full = change(base), due = full * through(full, 20, 8);
      other.applyDamage(base, { cause: "entityAttack", damagingEntity: me });
      const lost = before - life.currentValue;
      say("Spieler gegen Diamant,", name, base, "kostet", round(lost), "Java", round(due));
      ok(Math.abs(lost - due) <= 0.03 * due + 0.02, `Spieler gegen Diamant, ${name}, ${base} Schaden: ${round(lost)} statt ${round(due)}`);
    }
  }
  setStats(me, "probe");
  const cow = dimension.spawnEntity("minecraft:cow", { x: at.x + 4.5, y: at.y, z: at.z - 4.5 });
  for (const [name, target, armor, hard] of [["ein Spieler in Diamant", other, 20, 8], ["eine Kuh", cow, 0, 0]]) {
    await wait(14);
    const heart = target.getComponent("minecraft:health");
    heart.resetToMaxValue();
    target.applyDamage(3, { cause: "entityAttack", damagingEntity: me });
    const before = heart.currentValue;
    for (let i = 0; i < 300 && heart.currentValue === before; i++) thunder(target, me, 2);
    const lost = before - heart.currentValue, due = 4 * through(4, armor, hard);
    say("Donnerschlag zwei,", name, "kostet", round(lost), "Java", round(due));
    ok(Math.abs(lost - due) <= 0.03 * due + 0.02, `Donnerschlag gegen ${name}: ${round(lost)} statt ${round(due)}`);
  }
  cow.remove();
}, { seconds: 40 });

/**
 * Rüstungsbrecher: Je Stufe hält die Rüstung zwölf von hundert des Schadens weniger ab – die angewachsene eines Wesens ebenso wie die getragene eines Spielers. Und ein Spiegelbild trifft
 * so hart wie sein Gegenstand, nach Schwierigkeit und Härte, aber durch die Rüstung hindurch.
 */
probe("ruestung_brecher", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player(), { me: other } = await player({ at: { x: at.x + 4.5, y: at.y, z: at.z + 0.5 } }), hand = me.getComponent("minecraft:equippable");
  let fixed;
  world.setTimeOfDay(18000);                                                // (in der Sonne versteinert der Höhlentroll und verliert jede Sekunde drei Punkte: In das Fenster danach dringt kein Hieb)
  onDamage("Probe: genau zwölf", 99, hit => void (hit.target.id === fixed && gauge(hit, 12)));
  const troll = dimension.spawnEntity("kingdomsatwar:cave_troll", { x: at.x + 6.5, y: at.y, z: at.z + 6.5 });
  troll.setDynamicProperty("kaw:dungeon", JSON.stringify({ room: 0, armor: 10 }));
  troll.addEffect("slowness", 600, { amplifier: 200, showParticles: false });
  SLOTS.forEach(([slot, piece]) => other.getComponent("minecraft:equippable").setEquipment(slot, new ItemStack(`minecraft:iron_${piece}`)));
  await wait(12);
  fightOf(troll)?.setStyle({ temper: null, move: null, tempo: 1 });
  for (const [name, target, armor] of [["Höhlentroll", troll, 16], ["Spieler in Eisen", other, 15]]) {
    for (const level of [0, 1, 3]) {
      hand.setEquipment("Mainhand", level ? enchant(new ItemStack("minecraft:iron_axe"), "armor_breaker", level) : new ItemStack("minecraft:iron_axe"));
      const life = target.getComponent("minecraft:health");
      life.resetToMaxValue();
      await wait(14);
      const before = life.currentValue;
      fixed = target.id;
      target.applyDamage(5, { cause: "entityAttack", damagingEntity: me });
      fixed = undefined;
      const lost = before - life.currentValue, due = 12 * (1 - Math.max(0, 1 - through(12, armor, 0) - 0.12 * level));
      say(name, "Rüstungsbrecher", level, "kostet", round(lost), "Java", round(due));
      ok(Math.abs(lost - due) <= 0.03 * due + 0.02, `${name}, Rüstungsbrecher ${level}: ${round(lost)} statt ${round(due)}`);
    }
  }
  troll.remove();
  // Ein Spiegelbild mit einem Diamantschwert gegen Eisen und gegen nichts
  const twin = image(dimension, { x: at.x + 6.5, y: at.y, z: at.z - 6.5 }, me, new ItemStack("minecraft:diamond_sword")), life = other.getComponent("minecraft:health");
  twin.addEffect("slowness", 600, { amplifier: 200, showParticles: false });
  for (const armor of [15, 0]) {
    if (!armor) SLOTS.forEach(([slot]) => other.getComponent("minecraft:equippable").setEquipment(slot));
    life.resetToMaxValue();
    await wait(14);
    fightOf(twin)?.setStyle({ temper: null, move: null, tempo: 1 });
    const before = life.currentValue, full = difficulty(twin.getDynamicProperty("kaw:schaden")) * 1.5, due = full * through(full, armor, 0);
    other.applyDamage(1, { cause: "entityAttack", damagingEntity: twin });
    const lost = before - life.currentValue;
    say("Spiegelbild gegen Rüstung", armor, "kostet", round(lost), "Java", round(due));
    ok(Math.abs(lost - due) <= 0.03 * due + 0.02, `Spiegelbild gegen Rüstung ${armor}: ${round(lost)} statt ${round(due)}`);
  }
  twin.remove();
  hand.setEquipment("Mainhand");
  world.setTimeOfDay(6000);
}, { seconds: 60 });

probe("ruestung_wesen", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player();
  me.addEffect("resistance", 2400, { amplifier: 9, showParticles: false });
  world.setTimeOfDay(18000);                                                // (in der Sonne verliert der Troll jede Sekunde drei Punkte: So viel fehlte dem Hieb gleich danach)
  // Höhlentroll: sechs Punkte; als Champion eines Dungeons vier dazu, unter „Gepanzerte Feinde“ zehn, verbeult vier weniger
  for (const [name, more, dents, armor, kept = 1] of [["Höhlentroll", 0, undefined, 6], ["… als Champion", 4, undefined, 10], ["… gepanzert", 10, undefined, 16], ["… gepanzert und verbeult", 10, 0, 12],
    ["… gepanzert, mit Widerstandskraft", 10, undefined, 16, 0.6]]) {
    const foe = dimension.spawnEntity("kingdomsatwar:cave_troll", { x: at.x + 6.5, y: at.y, z: at.z + 6.5 });
    if (more) foe.setDynamicProperty("kaw:dungeon", JSON.stringify({ room: 0, armor: more }));
    if (kept < 1) foe.addEffect("resistance", 600, { amplifier: 1, showParticles: false });
    foe.addEffect("slowness", 600, { amplifier: 200, showParticles: false });
    await wait(6);
    fightOf(foe)?.setStyle({ temper: null, move: null, tempo: 1 });
    if (dents !== undefined) give(foe, "dented_armor", 400, dents, { quiet: true });
    const life = foe.getComponent("minecraft:health"), costs = [];
    for (const [amount, cause] of [[3, "entityAttack"], [12, "entityAttack"], [12, "magic"]]) {
      const before = life.currentValue;
      hurt(foe, amount, me, cause);
      costs.push([round(before - life.currentValue), round((cause === "magic" ? amount : amount * through(amount, armor, 0)) * kept)]);
      await wait(12);
    }
    say(name, "[kostet, Java] von drei, zwölf und zwölf durch Zauber", costs);
    ok(costs.every(([is, due]) => Math.abs(is - due) <= 0.03 * due + 0.02), `${name}: ${JSON.stringify(costs)}`);
    foe.remove();
    await wait(2);
  }
  world.setTimeOfDay(6000);
}, { seconds: 30 });
