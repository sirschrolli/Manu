// Steht es in der Beschreibung, muss es auch geschehen: alles, was Waffen und Rüstungen sonst noch versprechen (die großen Künste prüfen gear.js,
// gear_schutz.js, gear_speere.js und gear_werkzeug.js).
import { world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { level } from "../core/effects.js";
import { stat } from "../core/stats.js";
import { seenShare } from "../core/unseen.js";
import { provoked } from "../gear/sets.js";
import { probe } from "./lib/probe.js";
import { burns, life, luck, round, stage } from "./lib/fight.js";

const say = (...parts) => console.warn(`[KAW] MESSUNG ${parts.map(p => (typeof p === "string" ? p : JSON.stringify(p))).join(" ")}`);

probe("gear_worte_waffen", async ({ ok, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait });
  await s.reset();
  world.setTimeOfDay(6000);
  const hit = async target => {
    await s.face(target);
    const before = life(target);
    await act("attack", target.id);
    await wait(2);
    return round(before - life(target));
  };
  // Wucht: die Trollkeule schleudert weiter als ein Schwert
  const flight = async name => {
    const cow = await s.dummy(2.4);
    await s.hold(name);
    await hit(cow);
    await wait(14);
    const far = cow.location.z - s.home.z;
    await s.reset();
    return round(far);
  };
  const sword = await flight("steel_sword"), club = await flight("troll_club");
  say("geschleudert: Schwert", sword, "Keule", club);
  ok(club > sword + 1, `Trollkeule schleudert nicht weiter: ${club} gegen ${sword}`);
  // Gift und Brand mit jedem Hieb; Vergiftete trifft es härter
  for (const name of ["venom_fang", "serpent_fang"]) {
    const cow = await s.dummy(2.4);
    await s.hold(name);
    const first = await hit(cow), sick = !!cow.getEffect("poison");
    await wait(12);
    cow.teleport(s.spot(2.4), { keepVelocity: false });
    const second = await hit(cow);
    say(name, first, second, sick);
    // (Ein Gifttick kurz davor zählt wie in Java vom Hieb ab. Das Gift des Schlangenzahns tickt so schnell, dass fast jeder Hieb danach fällt: 7 × 1,25 − 1)
    ok(sick && second > (name === "serpent_fang" ? 7.7 : first + 0.5), `${name}: vergiftet ${sick}, ${first} dann ${second}`);
    await s.reset();
  }
  let cow = await s.dummy(2.4);
  await s.hold("soul_scythe");
  await hit(cow);
  ok(!!cow.getEffect("weakness") && burns(cow) > 10, "Seelensense: schwächt und brennt");
  await s.reset();
  cow = await s.dummy(4.2);
  await s.hold("flame_whip");
  const whip = await hit(cow);
  ok(whip > 0 && burns(cow) > 10, `Flammenpeitsche: reicht weit und brennt (${whip})`);
  await s.reset();
  // Klauenklinge: jeder Sieg versetzt in einen Blutrausch
  let husk = await s.dummy(2.2, 0, "minecraft:husk");
  await s.hold("claw_blade");
  await s.face(husk);
  husk.getComponent("minecraft:health").setCurrentValue(1);
  await act("attack", husk.id);
  await wait(3);
  ok(!!me.getEffect("speed") && !!me.getEffect("strength"), "Klauenklinge: kein Blutrausch");
  await s.reset();
  // Frostspeer: Der dritte Treffer friert ein
  cow = await s.dummy(2.6);
  await s.hold("frost_spear");
  for (let i = 0; i < 3; i++) {
    cow.teleport(s.spot(2.6), { keepVelocity: false });
    cow.removeEffect("slowness");
    await hit(cow);
    await wait(20);
  }
  ok(cow.getEffect("slowness")?.amplifier === 5 && !!cow.getEffect("mining_fatigue"), `Frostspeer friert nicht ein: ${cow.getEffect("slowness")?.amplifier}`);
  await s.reset();
  // Bannhammer: Der dritte Treffer reißt das Ziel dorthin zurück, wo es eben noch stand
  cow = await s.dummy(2.4);
  await s.hold("bannhammer");
  await wait(26);
  me.setDynamicProperty("kaw:n_bannhammer", 2);
  cow.teleport(s.spot(2.2, 1.6), { keepVelocity: false });
  await s.face(cow);
  await act("attack", cow.id);
  await wait(1);
  const side = round(cow.location.x - s.home.x);
  say("Ruckler: seitlich", side);
  ok(Math.abs(side) < 1.2, `Bannhammer: kein Ruckler (${side})`);
  await s.reset();
  // Stimmgabel: durch Stein, aber nicht durch Wolle
  const wall = async block => {
    dimension.runCommand(`fill ${at.x - 1} ${at.y} ${at.z + 4} ${at.x + 1} ${at.y + 2} ${at.z + 4} ${block}`);
    cow = await s.dummy(8);
    me.startItemCooldown("kaw_tuning_fork", 0);
    await s.hold("tuning_fork");
    await s.face(cow);
    const before = life(cow);
    await act("use", 0);
    await act("stopUse");
    await wait(4);
    const lost = round(before - life(cow));
    cow.remove();
    return lost;
  };
  const stone = await wall("stone");
  await wait(8);
  const wool = await wall("white_wool");
  dimension.runCommand(`fill ${at.x - 1} ${at.y} ${at.z + 4} ${at.x + 1} ${at.y + 2} ${at.z + 4} air`);
  say("Stimmgabel durch Stein", stone, "durch Wolle", wool);
  ok(stone > 6 && wool === 0, `Stimmgabel: Stein ${stone}, Wolle ${wool}`);
  await s.reset();
  // Kartendeck: Der fünfte Wurf ist ein Ass (fünf Karten)
  const cards = [];
  let thrown = 0;
  world.afterEvents.entitySpawn.subscribe(({ entity }) => entity?.isValid && entity.typeId === "kingdomsatwar:magic_card" && thrown++);
  await s.hold("mystic_deck");
  for (let i = 0; i < 5; i++) {
    thrown = 0;
    me.startItemCooldown("kaw_mystic_deck", 0);
    await act("use", 0);
    await act("stopUse");
    await wait(12);
    cards.push(thrown);
  }
  say("Karten je Wurf", cards);
  ok(cards.filter(n => n === 5).length === 1 && cards.filter(n => n === 3).length === 4, `Kartendeck: ${cards}`);
  await s.reset();
  // Regen: Wurzelknüppel heilt sich, Gezeitenanker trifft härter und ist schneller wieder da (in Wüste, Savanne und Tafelland regnet es nie: Dann gibt es hier nichts zu prüfen)
  if (/desert|mesa|savanna/.test(dimension.getBiome(s.home)?.id ?? "")) return void s.reset();
  dimension.setWeather("Rain", 2000);
  await wait(30);
  const root = await s.hold("bog_club");
  root.getComponent("minecraft:durability").damage = 50;
  s.bag.setItem(0, root);
  await wait(125);
  ok([48, 49].includes(s.damageOf()), `Wurzelknüppel im Regen: Abnutzung ${s.damageOf()} statt 48 oder 49`);          // alle fünf Sekunden ein Punkt
  cow = await s.dummy(8);
  await s.hold("tide_anchor");
  await s.face(cow);
  const before = life(cow);
  await act("use", 0);
  await act("stopUse");
  const rest = s.cooldown("tide_anchor");
  await wait(6);
  say("Gezeitenanker im Regen", round(before - life(cow)), "Rest", rest);
  ok(before - life(cow) > 4.5 && rest < 72, `Gezeitenanker im Regen: ${round(before - life(cow))}, Rest ${rest}`);
  dimension.setWeather("Clear");
  await s.reset();
}, { seconds: 120 });

probe("gear_worte_ruestung", async ({ ok, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait });
  await s.reset();
  world.setTimeOfDay(6000);
  const PARTS = [["Head", "helmet"], ["Chest", "chestplate"], ["Legs", "leggings"], ["Feet", "boots"]];
  const set = name => PARTS.forEach(([slot, part]) => s.put(slot, name && `${name}_${part}`));
  const max = () => me.getComponent("minecraft:health").effectiveMax;
  const full = () => me.getComponent("minecraft:health").setCurrentValue(max());
  const hurt = async (amount, options) => {
    me.removeEffect("resistance");
    full();
    await wait(11);
    const before = life(me);
    me.applyDamage(amount, options);
    await wait(2);
    return round(before - life(me));
  };
  const bare = await hurt(6, { cause: "fall" });
  s.put("Feet", "abyssite_boots");
  const soft = await hurt(6, { cause: "fall" });
  ok(bare > 3 && soft === 0, `Abyssitstiefel: Sturz ${soft} (barfuß ${bare})`);
  s.put("Feet", "ice_dragon_scale_boots");
  ok(await hurt(3, { cause: "freezing" }) === 0, "Eisschuppen: Frost tut weh");
  s.put("Feet", "werewolf_pelt_boots");
  ok(await hurt(3, { cause: "freezing" }) === 0, "Pelzstiefel: Frost tut weh");
  s.put("Feet");
  // Lauscher: Schallschlag, Dunkelheit
  set("listener");
  const boom = await hurt(10, { cause: "sonicBoom" });
  ok(boom > 0 && boom < 4, `Lauscher: Schallschlag ${boom} statt höchstens 2 bis 3`);
  me.addEffect("darkness", 400);
  ok(!me.getEffect("darkness"), "Lauscherhelm: Dunkelheit kommt an");
  s.put("Head");
  me.addEffect("darkness", 400);
  ok(!!me.getEffect("darkness"), "Ohne Helm keine Dunkelheit");
  set("listener");
  await wait(16);
  ok(!me.getEffect("darkness"), "Lauscherhelm: alte Dunkelheit bleibt");
  s.put("Head", "creator_halo");
  me.addEffect("darkness", 100);
  me.addEffect("blindness", 100);
  ok(!me.getEffect("darkness") && !me.getEffect("blindness"), "Heiligenschein: Blindheit oder Dunkelheit kommt an");
  // Leerwandler: Enderperlen tun nicht weh
  const pearl = async () => {
    me.removeEffect("resistance");
    me.teleport(s.home, { rotation: { x: 0, y: 0 } });
    full();
    await s.hold("minecraft:ender_pearl", 2);
    await s.face(s.spot(7, 0, 0));
    const before = life(me);
    await act("use", 0);
    await wait(30);
    return round(before - life(me));
  };
  set();
  const normal = await pearl();
  s.put("Feet", "voidwalker_boots");
  await wait(20);
  const padded = await pearl();
  say("Enderperle: barfuß", normal, "mit Stiefeln", padded);
  ok(padded === 0, `Leerwandlerstiefel: Enderperle ${padded}`);
  await s.reset();
  // Endermen bleiben ruhig (angestarrt wird im Leeren niemand wütend; darum ein Hieb, den wir ihn vergessen lassen)
  set("voidwalker");
  // (Endermänner springen, wohin sie wollen, auch in Land, das nicht geladen ist, und im Regen jeder: Dann zählt der Versuch nicht)
  dimension.setWeather("Clear", 6000);
  let angry, calm;
  for (let i = 0; i < 10 && calm === undefined; i++) {
    const man = dimension.spawnEntity("minecraft:enderman", s.spot(5));
    await wait(4);
    if (man.isValid) man.applyDamage(1, { cause: "entityAttack", damagingEntity: me });
    await wait(8);
    if (!man.isValid) continue;
    angry = man.target?.id === me.id;
    provoked.delete(man.id);
    // (wieder zornig, diesmal nur, weil wir ihn ansehen)
    await s.face(man.getHeadLocation());
    if (man.isValid) man.triggerEvent("minecraft:become_angry");
    await wait(14);
    if (man.isValid) calm = man.target?.id !== me.id;
  }
  say("Enderman wütend", angry, "danach ruhig", calm);
  ok(calm, `Leerwandler: ${calm === undefined ? "Kein Enderman blieb lange genug" : "Der Enderman bleibt wütend"}`);
  await s.reset();
  // Glutwurm: Wer dich trifft, fängt Feuer; Zeitwächter: gerät ins Stocken
  set("ember_scale");
  // (der Angreifer ist eine Kuh: Ein Wüstenzombie schlüge zwischendurch selbst zu, und dann zählte unser Treffer nicht)
  let foe = await s.dummy(2.5);
  await hurt(2, { cause: "entityAttack", damagingEntity: foe });
  ok(burns(foe) > 20, "Glutwurmschuppen: Der Angreifer brennt nicht");
  foe.remove();
  set("timewarden");
  foe = await s.dummy(2.5);
  await luck(0.35, () => hurt(2, { cause: "entityAttack", damagingEntity: foe }));
  ok(!foe.getEffect("mining_fatigue"), "Zeitwächter: Der Angreifer stockt immer");
  await wait(14);
  await luck(0.3, () => hurt(2, { cause: "entityAttack", damagingEntity: foe }));
  ok(!!foe.getEffect("mining_fatigue"), "Zeitwächter: Der Angreifer stockt bei drei von zehn Hieben nicht");
  await s.reset();
  // Dämmer: Monster bemerken ihn später (wen sie jagen, sagt das Spiel beim Probenspieler nicht – darum zählt, ob der Troll näher kommt)
  const spotted = async () => {
    me.removeEffect("resistance");
    full();
    const troll = dimension.spawnEntity("kingdomsatwar:cave_troll", s.spot(13.5));
    let nearest = 99;
    for (let i = 0; i < 22 && nearest > 5; i++) {
      await wait(10);
      if (troll.isValid) nearest = Math.min(nearest, Math.hypot(troll.location.x - me.location.x, troll.location.z - me.location.z));
    }
    if (troll.isValid) troll.remove();
    return round(nearest);
  };
  const open = await spotted();
  await s.reset();
  s.put("Head", "dusk_hood");
  s.put("Chest", "dusk_cloak");
  s.put("Legs", "dusk_leggings");
  await wait(12);
  const three = seenShare(me);
  s.put("Feet", "dusk_boots");
  await act("sneak", true);
  await wait(14);
  const hidden = await spotted();
  say("Troll kommt bis auf", open, "im Dämmer geduckt bis auf", hidden, "Anteil", round(three * 100), round(seenShare(me) * 100), me.getTags().filter(t => t.startsWith("kaw_dim")));
  ok(open < 10.5 && hidden > open + 1.5 && Math.abs(three - 0.614) < 0.01, `Dämmer: offen kommt er bis ${open}, geduckt bis ${hidden}`);
  await act("sneak", false);
  set();
  await wait(14);
  ok(seenShare(me) === 1 && !me.getTags().some(t => t.startsWith("kaw_dim")), "Dämmer: Merkmale bleiben");
  await s.reset();
  // Fallen im Dungeon, Glück, lange Hand
  set("dungeon_warden");
  ok(ask("trap_factor", { player: me }) === 0, `Dungeonwächter: Fallen ${ask("trap_factor", { player: me })}`);
  set();
  s.put("Head", "gemstone_crown");
  ok(stat(me, "luck") === 2, `Königskrone: Glück ${stat(me, "luck")}`);
  s.put("Head");
  s.put("Offhand", "crab_claw");
  ok(stat(me, "reach") === 1, `Krebsschere: Reichweite ${stat(me, "reach")}`);
  s.put("Offhand");
  // Schöpfer: Heiligenschein und Ringe
  s.put("Head", "creator_halo");
  s.put("Legs", "creator_rings");
  me.addEffect("blindness", 400);
  me.getComponent("minecraft:health").setCurrentValue(10);
  await wait(70);
  ok(!me.getEffect("blindness") && life(me) > 10, `Heiligenschein: Segen (Leben ${life(me)}, blind ${me.getEffect("blindness")?.duration ?? 0})`);
  const husk = await s.dummy(4, 0, "minecraft:husk");          // erst jetzt: Ein Wüstenzombie wirft auch aus vier Blöcken mit Sand
  await wait(4);
  const had = life(husk);
  await wait(60);
  say("Heiligenschein: Leben", life(me), "Wüstenzombie", round(had - life(husk)), burns(husk), "leuchtet", level(husk, "glowing"), "Tempo", stat(me, "speed"), "Stufe", stat(me, "step"));
  ok(had - life(husk) >= 2 && burns(husk) > 0, "Heiligenschein: Untote brennen nicht");
  ok(level(husk, "glowing") > 0 && Math.abs(stat(me, "speed") - 0.12) < 0.01 && stat(me, "step") > 0.3, "Augenringe");
  // Nachtsicht nur, wo es dunkel ist (core/dark.js): am hellen Tag bliche sie den Himmel aus
  const hour = world.getTimeOfDay();
  world.setTimeOfDay(6000);
  await wait(50);
  ok(!me.getEffect("night_vision"), "Heiligenschein: Nachtsicht am hellen Tag");
  world.setTimeOfDay(18000);
  await wait(50);
  ok(!!me.getEffect("night_vision"), "Heiligenschein: nachts keine Nachtsicht");
  world.setTimeOfDay(hour);
  await s.reset();
  s.put("Head");
  s.put("Legs");
  // Sanft fallen: Splitterkrone, Sternenlanze
  const drop = async () => {
    me.teleport({ ...s.home, y: at.y + 30 }, { keepVelocity: false });
    await wait(24);
    const slow = !!me.getEffect("slow_falling");
    me.teleport(s.home);
    await wait(4);
    for (const e of me.getEffects()) if (e.typeId.endsWith("slow_falling")) me.removeEffect("slow_falling");
    return slow;
  };
  ok(!(await drop()), "ohne alles fällt er normal");
  s.put("Head", "shattered_crown");
  ok(await drop(), "Splitterkrone: fällt nicht sanft");
  s.put("Head");
  await s.hold("star_lance");
  await wait(12);
  ok(await drop(), "Sternenlanze: fällt nicht sanft");
  await s.reset();
  // Sternwandler: Der Sturz ins Nichts endet auf dem letzten festen Boden
  set("starwalker");
  await wait(26);
  me.teleport({ x: at.x + 0.5, y: dimension.heightRange.min - 6, z: at.z + 0.5 });
  await wait(8);
  say("Sternwandler: zurück auf", round(me.location.y), "statt", at.y);
  ok(Math.abs(me.location.y - at.y) < 3, `Sternwandler: bleibt bei ${round(me.location.y)}`);
  set();
  await s.reset();
  // In anderen Welten: Nachtstahlhelm in der Schattenwelt, Glutspeer im Nether
  const visit = async (id, prepare, effect) => {
    prepare();
    me.addEffect("slow_falling", 200);
    me.teleport({ x: 0.5, y: id === "minecraft:nether" ? 100 : 200, z: 0.5 }, { dimension: world.getDimension(id) });
    for (let i = 0; i < 30 && !me.getEffect(effect); i++) await wait(5);
    const has = !!me.getEffect(effect);
    me.teleport(s.home, { dimension });
    for (let i = 0; i < 20 && me.dimension.id !== dimension.id; i++) await wait(5);
    await wait(10);
    return has;
  };
  ok(await visit("kingdomsatwar:shadow_world", () => s.put("Head", "nightsteel_helmet"), "night_vision"), "Nachtstahlhelm: sieht in der Schattenwelt nichts");
  s.put("Head");
  await s.hold("glut_spear");
  ok(await visit("minecraft:nether", () => {}, "fire_resistance"), "Glutspeer: schützt im Nether nicht vor Feuer");
  await s.reset();
}, { seconds: 150 });
