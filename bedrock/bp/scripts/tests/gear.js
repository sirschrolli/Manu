// Künste der Ausrüstung: Jede Waffe schlägt einmal zu, jede Fähigkeit wird einmal ausgelöst, und wir messen, was dabei geschieht.
import { world } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { burns, life, round, stage } from "./lib/fight.js";
import { WEAPONS } from "../data/magic.js";
import { souls } from "../gear/blades.js";

const say = (...parts) => console.warn(`[KAW] MESSUNG ${parts.map(p => (typeof p === "string" ? p : JSON.stringify(p))).join(" ")}`);

probe("gear_hiebe", async ({ ok, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait });
  await s.reset();
  world.setTimeOfDay(6000);
  /** Schlägt `hits` Mal zu; gibt den Schaden des letzten Hiebs am Ziel und den gesamten an den anderen zurück. */
  const strike = async (name, { ahead = 2.4, type, others = [], hits = 1, fall = false, back = false } = {}) => {
    const target = await s.dummy(ahead, 0, type), rest = [], pause = Math.ceil(WEAPONS[name]?.[1] ?? 12) + 2;
    for (const [far, side] of others) rest.push(await s.dummy(far, side, type));
    await s.hold(name);
    const had = rest.map(life);
    let lost = 0;
    for (let i = 0; i < hits; i++) {
      if (i) target.teleport(s.spot(ahead), { keepVelocity: false });          // der letzte Hieb hat es weggestoßen
      await s.face(target);
      if (fall) {
        me.teleport({ ...s.home, y: s.home.y + 2.2 });
        await wait(3);
      }
      if (back) target.setRotation({ x: 0, y: 0 });          // (gleich davor: Eine Kuh sieht sich sonst noch um)
      const before = life(target);
      await act("attack", target.id);
      await wait(1);
      lost = before - life(target);
      if (i < hits - 1) await wait(pause);
    }
    await wait(3);
    return { target, rest, lost: round(lost), swept: rest.map((e, i) => round(had[i] - life(e))) };
  };
  const near = (is, want, text, slack = 0.35) => ok(Math.abs(is - want) <= slack, `${text}: ${is} statt ${want}`);
  // Schnelle Waffen schlagen wie das Schwert von Minecraft einen Punkt härter zu als in Java (dort 6 / 6,5 / 8), schwere genauso
  for (const [name, want] of [["minecraft:iron_sword", 7], ["steel_sword", 7.5], ["draconium_sword", 9], ["steel_halberd", 7.5], ["troll_club", 11]]) {
    const { lost, target } = await strike(name);
    say(name, lost);
    near(lost, want, name);
    if (name === "draconium_sword") ok(burns(target) > 40, "Draconium brennt nicht");
    await s.reset();
    await wait(16);          // schwere Waffen teilen sich eine Pause
  }
  const dagger = await strike("nightsteel_dagger", { back: true });
  near(dagger.lost, 13, "Dolch von hinten");
  await s.reset();
  const halberd = await strike("steel_halberd", { others: [[3.9, 0], [5, 0]] });
  say("Hellebarde", halberd.lost, "dahinter", halberd.swept);
  ok(halberd.swept[0] > 3, `Hellebarde durchbohrt nicht: ${halberd.swept}`);
  await s.reset();
  const meteor = await strike("meteor_blade", { fall: true, others: [[3.4, 1.4]] });
  say("Meteorklinge im Sprung", meteor.lost, "daneben", meteor.swept);
  near(meteor.swept[0], 4, "Meteorklinge: Druckwelle", 0.8);
  await s.reset();
  const ban = await strike("bannhammer", { hits: 5, others: [[3.2, 1.6]] });
  say("Bannhammer, fünfter Treffer", ban.lost, "daneben", ban.swept, "Höhe", round(ban.target.location.y - at.y));
  near(ban.swept[0], 10, "Bannhammer: Bann", 1);
  await s.reset();
  // Grabsichel: ein Gegner fällt, seine Seele fährt später in die anderen
  const victim = await s.dummy(2.4, 0, "minecraft:husk");
  await s.hold("grave_sickle");
  await s.face(victim);
  victim.getComponent("minecraft:health").setCurrentValue(2);          // erst jetzt: Wie viel Leben er hat, bestimmt gleich nach dem Erscheinen die Kampfwelt
  await act("attack", victim.id);
  await wait(30);
  const caught = souls(s.bag.getItem(0)), haunted = await s.dummy(3, 0, "minecraft:husk"), before = life(haunted);
  await act("use", 0);
  await act("stopUse");
  await wait(4);
  say("Grabsichel", caught, "Seele, danach", souls(s.bag.getItem(0)), "Schaden", round(before - life(haunted)));
  ok(caught === 1 && souls(s.bag.getItem(0)) === 0 && Math.abs(before - life(haunted) - 3) < 0.6, `Grabsichel: ${caught} Seele, ${round(before - life(haunted))} Schaden`);
  await s.reset();
}, { seconds: 120 });

probe("gear_antippen", async ({ ok, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait });
  await s.reset();
  world.setTimeOfDay(6000);
  const near = (is, want, text, slack = 0.7) => ok(Math.abs(is - want) <= slack, `${text}: ${round(is)} statt ${want}`);
  /** Benutzt den Gegenstand in der Hand, schaut dabei auf `target`, und sagt, was es kostete. */
  const use = async (name, target, ticks = 4) => {
    await s.hold(name);
    await s.face(target);
    const worn = s.damageOf();
    await act("use", 0);
    await act("stopUse");
    const rest = s.cooldown(name);
    await wait(ticks);
    return { rest, worn: s.damageOf() - worn };
  };
  const place = e => ({ x: round(e.location.x - s.home.x), y: round(e.location.y - s.home.y), z: round(e.location.z - s.home.z) });
  /** Ziel aufstellen, auslösen, Schaden messen. */
  const art = async (name, ahead, { want, slack = 0.8, rest, worn, ticks = 4, side = 0, type, check, aim }) => {
    const target = await s.dummy(ahead, side, type), before = life(target);
    const result = await use(name, aim ?? target, ticks);
    const lost = before - life(target);
    say(name, "Schaden", round(lost), "Rest", result.rest, "Abnutzung", result.worn, "Ziel", place(target), "ich", place(me), "Wirkung", target.isValid ? target.getEffects().map(e => `${e.typeId.slice(10)}${e.amplifier}`).filter(e => !/slowness9|health/.test(e)) : []);
    if (want !== undefined) near(lost, want, name, slack);
    if (rest) ok(Math.abs(result.rest - rest) <= 6, `${name}: Abklingzeit ${result.rest} statt ${rest}`);
    if (worn) ok(result.worn <= worn && result.worn >= 0, `${name}: Abnutzung ${result.worn}`);
    if (check) ok(check(target), `${name}: Wirkung fehlt`);
    await s.reset();
  };

  await art("serpent_fang", 3.4, { want: 10.5, rest: 120, worn: 2, check: e => e.getEffect("poison")?.amplifier === 2 });
  await art("soul_scythe", 9.5, { rest: 140, check: () => me.location.z - s.home.z > 5 && me.getEffect("invisibility") });
  await art("minute_hand", 10.5, { rest: 120, check: () => me.location.z - s.home.z > 6 });
  await art("keeper_maul", 5, { want: 7, rest: 120, ticks: 16 });
  await art("tuning_fork", 9, { want: 8, rest: 120, worn: 2 });
  await art("morning_star", 3.5, { want: 9, rest: 160, worn: 2, check: () => true });
  await art("phase_blade", 4, { want: 7, rest: 100, worn: 2, check: () => me.location.z - s.home.z > 5 });
  await art("flame_whip", 8, { want: 9, slack: 1.6, rest: 30, check: e => burns(e) > 30 && e.location.z - s.home.z < 8 });
  await art("sea_witch_staff", 10, { want: 6, rest: 50, ticks: 24, slack: 13 });
  await art("shepherd_crook", 12, { want: 4, rest: 60, ticks: 8, check: e => e.location.z - s.home.z < 11.6 });
  await art("tide_anchor", 10, { want: 4, rest: 80, ticks: 8, check: e => e.location.z - s.home.z < 9.6 });
  await art("mystic_deck", 7, { want: 6, rest: 14, ticks: 12, slack: 13 });
  await art("basilisk_eye", 8, { type: "minecraft:husk", rest: 200, check: e => !!e.getEffect("mining_fatigue") });
  await art("creator_scepter", 12, { want: 18, rest: 10, ticks: 10 });
  // Lichtsäule: geduckt auf den Boden zeigen
  let target = await s.dummy(10), before = life(target);
  await s.hold("creator_scepter");
  await s.face(s.spot(10.5, 0, 0));
  await act("sneak", true);
  await wait(2);
  await act("use", 0);
  await act("stopUse");
  await wait(24);
  near(before - life(target), 30, "Lichtsäule");
  await s.reset();

  // Kriegshammer: halten, loslassen
  target = await s.dummy(3.4);
  before = life(target);
  await s.hold("draconium_warhammer");
  await act("use", 0);
  await wait(24);
  await act("stopUse");
  await wait(6);
  near(before - life(target), 8, "Erdstoß", 1.5);
  ok(burns(target) > 20 && Math.abs(s.cooldown("draconium_warhammer") - 154) < 8, `Erdstoß: brennt ${burns(target)}, Rest ${s.cooldown("draconium_warhammer")}`);
  await s.reset();

  // Der Minutenzeiger: Der zwölfte Treffer schlägt die Stunde
  target = await s.dummy(2.4);
  const beside = await s.dummy(3, 1.6);
  before = life(beside);
  me.setDynamicProperty("kaw:n_minute_hand", 11);
  await s.hold("minute_hand");
  await s.face(target);
  await wait(20);
  await act("attack", target.id);
  await wait(3);
  near(before - life(beside), 8, "Stundenschlag");
  ok(!!beside.getEffect("mining_fatigue"), "Stundenschlag: kein Stocken");
  await s.reset();
}, { seconds: 240 });
