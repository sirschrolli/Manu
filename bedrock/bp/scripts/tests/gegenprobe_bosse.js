// Gegenprobe der Kapitel von be_bosse (docs/abdeckung/gegenprobe_be_bosse.md): die Tabellen der README – Zorn, Phasen, Himmelswacht – gegen die Bosse, wie sie
// angemeldet sind, und was dabei gefehlt hatte: die Zugaben des Bannpfeils, Annis „Fliegen ist nicht erlaubt“, das Siegel unter einer Decke, der Zorn nach dem
// Laden, die Anzeige der Deckung, das Raunen der Magier, der Abstand beim Rückruck, die Beute des ersten Siegs, die Himmelswacht von Wither und Enderdrache.
import { BlockVolume, EffectTypes, ItemStack, world } from "@minecraft/server";
import { level } from "../core/effects.js";
import { hold, watchTexts } from "../core/text.js";
import { flat } from "../core/vec.js";
import { Boss, definitionOf, summonBoss } from "../boss/core/index.js";
import { guestOf } from "../boss/welten/gaeste.js";
import { FIRST_KILLS } from "../data/loot.js";
import { coldness } from "../mobs/frost.js";
import { stage, steel } from "./lib/boss.js";
import { probe } from "./lib/probe.js";

const OWN = "kingdomsatwar:";
/** README „Der Zorn der Bosse“: Element und die beiden Zornangriffe. */
const FURY = `fire_dragon_boss fire sectors lines|ice_dragon_boss ice beams sectors|lightning_dragon_boss lightning beams rain|nature_dragon_boss nature lines pull|earth_dragon_boss earth waves lines
water_dragon_boss water pull waves|shadow_dragon_boss shadow beams rain|fire_mage fire rain waves|ice_mage ice sectors beams|lightning_mage lightning beams rain|nature_mage nature lines pull|earth_mage earth waves lines
water_mage water pull sectors|phasmor void pull sectors|quetzara poison sectors beams|stone_keeper earth rain lines|sordin sound waves beams|glutschmied fire rain waves|ignara fire beams pull|moth_queen light rain sectors
shattered_king void lines rain|reef_colossus water lines sectors|anni_troll earth rain waves|asteria light beams pull|miss_mystik light sectors beams|soul_shepherd shadow lines pull|star_weaver light lines rain
world_eater void pull waves|hour_warden steel beams sectors|kraken water beams rain|sea_witch water rain pull|robber_knight steel rain lines|ventor wind beams pull|schrolli light rain sectors`.split(/[|\n]/).map(line => line.split(" "));
/** README „Die Bossleisten“: Phasen (wo nichts steht: bei der Hälfte). */
const PHASES = { dragon_boss: [0.6, 0.3], mage: [0.66, 0.33], reef_colossus: [0.66, 0.4], kraken: [0.67, 0.34], miss_mystik: [0.6, 0.3], shattered_king: [0.5, 0.25], world_eater: [0.66, 0.5, 0.33], schrolli: [0.7, 0.4] };
/** Himmelswacht (README und SkyTheme): Stufe, was der Treffer anhängt [Zustand, Stufe ab 0], ob er zum Boss hinreißt. */
const SKY = {
  fire_dragon_boss: [1, []], ice_dragon_boss: [1, [["slowness", 1]]], lightning_dragon_boss: [1, [["weakness", 0]]], nature_dragon_boss: [1, [["poison", 1]]], earth_dragon_boss: [1, [["slowness", 2]]],
  water_dragon_boss: [1, [["slowness", 0]]], shadow_dragon_boss: [1, [["darkness", 0]]], reef_colossus: [1, [["slowness", 1]]], kraken: [1, [["slowness", 1]]], sea_witch: [1, [["slowness", 1]]], moth_queen: [1, [["slowness", 3]]],
  stone_keeper: [1, [["slowness", 2], ["mining_fatigue", 1]]], soul_shepherd: [1, [["wither", 0]]], miss_mystik: [2, [["blindness", 0]]], glutschmied: [2, [], true], ignara: [2, [], true], asteria: [2, [["glowing", 0]], true],
  star_weaver: [2, [["glowing", 0]], true], anni_troll: [2, []], shattered_king: [2, [["wither", 1]]], hour_warden: [2, [["slowness", 3], ["mining_fatigue", 1]], true], robber_knight: [2, [["slowness", 1], ["mining_fatigue", 0]], true],
  phasmor: [2, [["slowness", 2]], true], sordin: [2, [["nausea", 0]], true], ventor: [2, [["nausea", 0], ["slowness", 0]], true], quetzara: [2, [["poison", 1], ["slowness", 1]], true], world_eater: [3, [], true],
  schrolli: [3, [["weakness", 1], ["glowing", 0]]],
};
const read = [];
/** Stufe eines Zustands ab 1 (eigene und die von Minecraft), 0: keiner. */
const strength = (e, id) => level(e, id) || (EffectTypes.get(id) ? (e.getEffect(id)?.amplifier ?? -1) + 1 : 0);

probe("gegenprobe_bosse", async ({ ok, equal, player, dimension, wait }) => {
  // ------------------------------------------------------------------------------------------------ Tabellen
  for (const [id, element, ...attacks] of FURY) {
    const def = definitionOf(OWN + id);
    if (!ok(def, `${id} ist nicht angemeldet`)) continue;
    equal([def.fury?.element, ...(def.fury?.attacks ?? [])], [element, ...attacks], `Zorn von ${id}`);
    const kind = Object.keys(PHASES).find(end => id.endsWith(end));
    equal(def.phases, PHASES[kind] ?? [0.5], `Phasen von ${id}`);
    if (SKY[id]) equal(def.sky?.tier, SKY[id][0], `Himmelswacht von ${id}: Stufe`);
  }
  equal([...FIRST_KILLS].sort(), ["earth_mage", "fire_mage", "ice_mage", "lightning_mage", "nature_mage", "schrolli", "water_mage"], "sichere Zugabe beim ersten Sieg");

  // ------------------------------------------------------------------------------------------------ Der Bannpfeil trifft
  const place = await stage(dimension, { x: 300, size: 40 }), { at } = place;
  const { me, act } = await player({ at: { x: at.x + 14, y: at.y, z: at.z } });
  const body = steel(me);
  watchTexts((who, kind, text) => who.id === me.id && read.push(`${kind} ${JSON.stringify(text)}`));
  const heard = key => read.some(line => line.includes(key));
  const rows = [];
  for (const [id, [, ills, pulls]] of Object.entries(SKY)) {
    const boss = summonBoss(OWN + id, dimension, at, { home: at, awaken: false });
    if (!ok(boss, `${id} erscheint nicht`)) continue;
    boss.awaken = () => {};                                 // (er soll nur dastehen)
    const up = id === "anni_troll" ? { x: at.x + 1.5, y: at.y + 18, z: at.z } : { x: at.x + 14, y: at.y, z: at.z };
    me.teleport(up);
    await wait(3);
    body.heal();
    read.length = 0;
    let drawn = 0;
    const fling = boss.fling.bind(boss);
    boss.fling = (who, v) => (who.id === me.id && v.x < -0.3 && drawn++, fling(who, v));
    hold(me, 0);                                            // (der Erzähler, falls er gerade spricht, hielte die Zeile sonst zurück)
    boss.sky.bolt = { target: me, dir: { x: 0, y: -1, z: 0 } };
    boss.sky.strike(me);
    await wait(2);
    const got = ills.map(([ill]) => strength(me, ill) - 1), frozen = coldness(me) > 1;
    equal(frozen, id === "ice_dragon_boss", `Bannpfeil von ${id}: durchgefroren`);
    // (Kälte bremst noch dazu: Dann steht hier vielleicht schon die Stufe, die beides zusammen ausmacht)
    if (frozen) ok(got[0] >= ills[0][1], `Bannpfeil von ${id}: ${ills[0][0]} ${got[0]}`);
    else equal(got, ills.map(([, wanted]) => wanted), `Bannpfeil von ${id}: ${ills.map(([ill]) => ill)}`);
    ok(level(me, "flight_ban") > 0, `Bannpfeil von ${id}: kein Flugbann`);
    if (pulls !== undefined) ok(drawn > 0, `Bannpfeil von ${id}: reißt nicht zu ihm hin`);
    if (id === "anni_troll") {
      const d = flat(me.location, boss.pos);
      ok(Math.abs(me.location.y - at.y) < 0.6 && d > boss.body.width * 0.5 + 5, `Anni stellt den Flieger nicht auf den Boden neben sich (${d.toFixed(1)}, ${me.location.y.toFixed(1)})`);
      ok(heard("sky_ward.no_fly") && !heard("sky_ward.banned"), `Annis Spruch fehlt: ${read.slice(0, 3)}`);
    } else ok(heard("sky_ward.banned"), `Bannpfeil von ${id}: keine Meldung`);
    rows.push(`${id} ${got}${drawn ? " Ruck" : ""}`);
    boss.leave();
    body.heal();
    await wait(1);
    while (coldness(me) > 0) await wait(10);
  }
  console.warn(`[KAW] Bannpfeile: ${rows.join(" | ")}`);

  // ------------------------------------------------------------------------------------------------ Anni: Siegel, Zorn nach dem Laden, Rückruck
  const anni = summonBoss(`${OWN}anni_troll`, dimension, at, { home: at });
  for (let i = 0; i < 60 && !anni.fighting; i++) await wait(5);
  ok(anni.fighting, "Anni erwacht nicht");
  const still = () => Object.assign(anni, { idle: 1e6 }) && anni.fury.hold(1e6);
  still();
  const free = anni.sky.anchor(), x = Math.floor(at.x), z = Math.floor(at.z), roof = Math.ceil(anni.pos.y + anni.body.height) + 1;
  dimension.fillBlocks(new BlockVolume({ x: x - 6, y: roof, z: z - 6 }, { x: x + 6, y: roof, z: z + 6 }), "minecraft:stone");
  anni.place(at);
  await wait(20);
  const low = anni.sky.anchor();
  ok(free.y > anni.pos.y + anni.body.height + 1 && low.y < roof && low.y > anni.pos.y + anni.body.height, `das Siegel weicht der Decke nicht aus (frei ${free.y.toFixed(1)}, Decke ${roof}, darunter ${low.y.toFixed(1)})`);
  dimension.fillBlocks(new BlockVolume({ x: x - 6, y: roof, z: z - 6 }, { x: x + 6, y: roof, z: z + 6 }), "minecraft:air");

  anni.save();
  const loaded = share => {
    anni.health.setCurrentValue(anni.health.effectiveMax * share);
    const again = new Boss(anni.entity, anni.def);
    ok(again.load(), "Anni lässt sich nicht laden");
    return again.fury.enraged;
  };
  equal([loaded(0.9), loaded(0.45)], [false, true], "nach dem Laden im Zorn (heil, unter halber Kraft)");
  anni.health.resetToMaxValue();

  // Er steht auf der Marke, wenn er alle zurückreißt: Dann muss er zur Seite springen
  const mark = { x: at.x + 1.2, y: at.y, z: at.z };
  still();
  anni.stop();
  anni.place(at, 0);
  me.teleport(mark);
  await wait(3);
  body.heal();
  ok(anni.force("rollback", me), "Rückruck lässt sich nicht auslösen");
  for (let i = 0; i < 40 && anni.t < 12; i++) await wait(1);
  me.teleport({ x: at.x + 16, y: at.y, z: at.z });
  let back;
  for (let i = 0; i < 70 && back === undefined; i++) {
    await wait(1);
    if (flat(me.location, mark) < 3) back = flat(me.location, anni.pos);
  }
  ok(back > 4, `der Rückruck setzt den Spieler in den Boss (${back?.toFixed(1)} Blöcke)`);
  console.warn(`[KAW] Rückruck: ${back?.toFixed(1)} Blöcke von Anni`);

  // … und der Ring am Boden liegt, wo der Hammer landet: vor ihm, hinter ihm und auch, wenn er die Marke nicht erreicht
  let blow;
  const around = anni.around.bind(anni), beside = [];
  anni.around = (center, ...more) => {
    if (anni.attack?.name === "rollback" && anni.t === 62) blow = { ...center };
    return around(center, ...more);
  };
  for (const [far, yaw] of [[8, 180], [11.5, 90], [20, 0]]) {
    still();
    if (anni.attack) anni.endAttack();
    anni.stop();
    anni.place(at, yaw);
    me.teleport({ x: at.x + far, y: at.y, z: at.z });
    await wait(4);
    body.heal();
    blow = undefined;
    ok(anni.force("rollback", me), `Rückruck bei ${far} Blöcken lässt sich nicht auslösen`);
    for (let i = 0; i < 40 && anni.t < 12; i++) await wait(1);
    me.teleport({ x: at.x + far, y: at.y, z: at.z + 14 });
    body.take();
    for (let i = 0; i < 90 && !blow; i++) await wait(1);
    await wait(2);
    const { blow: ring, lunge } = anni.run, off = ring && blow ? flat(ring, blow) : 99;
    beside.push(off.toFixed(2));
    ok(off < 0.4, `Rückruck, Marke bei ${far}: Der Hammer landet ${off.toFixed(2)} Blöcke neben dem Ring`);
    equal(body.take().length, blow && flat(lunge, blow) < 3.2 ? 2 : 1, `Rückruck, Marke bei ${far}: Treffer (Ruck, Hammer)`);
  }
  delete anni.around;
  console.warn(`[KAW] Rückruck: Hammer neben dem Ring ${beside.join(" / ")} Blöcke`);

  // ------------------------------------------------------------------------------------------------ Vernichtung: Deckt mich die Mauer?
  const nova = async spot => {
    if (anni.attack) anni.endAttack();
    still();
    anni.dazed = 1e6;
    anni.place(at, -90);
    me.teleport({ x: at.x + spot, y: at.y, z: at.z });
    await wait(4);
    body.heal();
    body.take();
    read.length = 0;
    anni.fury.stop();
    anni.fury.start("nova_");
    for (let i = 0; i < 90 && anni.fury.current; i++) {
      hold(me, 0);                                          // (der Erzähler des Spielbeginns spricht, wann er will)
      await wait(1);
    }
    await wait(5);
    return { hurt: body.take().length, covered: heard("kaw.fury.covered"), open: heard("kaw.fury.open") };
  };
  equal(await nova(8.5), { hurt: 1, covered: false, open: true }, "Vernichtung ohne Deckung");
  const wall = new BlockVolume({ x: x + 6, y: at.y, z: z - 5 }, { x: x + 6, y: at.y + 6, z: z + 5 });
  dimension.fillBlocks(wall, "minecraft:obsidian");
  equal(await nova(8.5), { hurt: 0, covered: true, open: false }, "Vernichtung hinter einer Mauer");
  dimension.fillBlocks(wall, "minecraft:air");
  anni.leave();

  // ------------------------------------------------------------------------------------------------ Drachen: Das Glühen weiß, was er tut (1 holt aus, 2 volle Kraft, 3 stirbt, 4 erwacht)
  const dragon = summonBoss(`${OWN}earth_dragon_boss`, dimension, at, { home: at }), glow = () => dragon.entity.getProperty("kingdomsatwar:glut"), glows = [];
  me.teleport({ x: at.x + 20, y: at.y, z: at.z });
  await wait(3);
  glows.push(glow());
  for (let i = 0; i < 80 && !dragon.fighting; i++) await wait(5);
  dragon.idle = 1e6;
  dragon.fury.hold(1e6);
  if (dragon.attack) dragon.endAttack();
  await wait(2);
  glows.push(glow());
  ok(dragon.force("breath", me) || dragon.force("sand_breath", me), "Odem lässt sich nicht auslösen");
  await wait(4);
  glows.push(glow());
  dragon.endAttack();
  dragon.armor(true);
  await wait(3);
  glows.push(glow());
  dragon.armor(false);
  dragon.idle = 1e6;
  await wait(3);
  glows.push(glow());
  dragon.tough = 1;
  dragon.lastStand = true;
  dragon.entity.applyDamage(1e6, { cause: "entityAttack", damagingEntity: me });
  await wait(4);
  glows.push(dragon.state === "dying" ? glow() : dragon.state);
  equal(glows, [4, 0, 1, 2, 0, 3], "Glühen des Drachen: erwacht, ruhig, holt aus, Kristallpanzer, ruhig, stirbt");
  dragon.leave();
  body.heal();

  // ------------------------------------------------------------------------------------------------ Ein Magier raunt, solange er meditiert: Das macht das Spiel, das Script schweigt
  const mage = summonBoss(`${OWN}fire_mage`, dimension, at, { home: at, awaken: false }), said = [];
  mage.busy = true;                                       // (er zieht heute niemanden in seine Welt)
  mage.say = kind => said.push(kind);
  me.teleport({ x: at.x + 14, y: at.y, z: at.z });
  await wait(230);
  ok(!said.length && mage.state === "sleep", `der meditierende Magier raunt doppelt, auch noch aus dem Script (${said}, ${mage.state})`);
  mage.leave();

  // ------------------------------------------------------------------------------------------------ Aschenkönig und Sternenfresser wachen über den Himmel: ein Gleitflug
  const griefing = world.gameRules.mobGriefing, worn = me.getComponent("minecraft:equippable");
  world.gameRules.mobGriefing = false;                    // (sonst sprengt der eine den Platz und der andere frisst ihn)
  for (const [type, tier, ill] of [["wither", 1, "wither"], ["ender_dragon", 2, "glowing"]]) {
    const beast = dimension.spawnEntity(`minecraft:${type}`, { x: at.x, y: at.y + 2, z: at.z }), guest = guestOf(beast);
    me.teleport({ x: at.x + 14, y: at.y, z: at.z });
    let since = 0;
    for (; since < 400 && !guest.fighting; since += 10) {
      await wait(10);
      body.heal();
    }
    ok(guest.fighting, `${type} wacht nach ${since} Ticks nicht`);
    worn.setEquipment("Chest", new ItemStack("minecraft:elytra"));
    me.teleport({ x: at.x - 38, y: at.y + 60, z: at.z }, { rotation: { x: 0, y: -90 } });      // (er lädt keine Chunks: der Flug muss über dem Platz bleiben)
    await wait(4);
    body.heal();
    read.length = 0;
    hold(me, 0);
    await act("glide", true);
    const glides = me.isGliding, from = me.location;
    let t = 0, marked, hit;
    for (; t < 220 && !hit; t++) {
      hold(me, 0);
      if (type === "ender_dragon") beast.teleport({ x: at.x, y: at.y + 20, z: at.z });      // (er zöge sonst um die Mitte der Welt)
      await wait(1);
      if (!marked && heard("sky_ward.marked")) marked = t;
      if (level(me, "flight_ban")) hit = t;
    }
    ok(glides && marked >= 38, `${type}: kein Siegel (gleitet ${glides}, nach ${marked} Ticks)`);
    ok(hit > marked && strength(me, ill) === 1 && guest.sky.theme.tier === tier && heard("sky_ward.banned"), `${type}: Bannpfeil trifft nicht (nach ${hit} Ticks, ${ill} ${strength(me, ill)})`);
    const to = me.location;
    console.warn(`[KAW] ${type} wacht nach ${since} Ticks, Siegel nach ${marked}, Treffer nach ${hit}, geflogen ${flat(from, to).toFixed(0)} weit, ${(from.y - to.y).toFixed(0)} tief`);
    beast.remove();
    worn.setEquipment("Chest", undefined);
    me.teleport({ x: at.x + 14, y: at.y, z: at.z });
    for (let i = 0; i < 30 && level(me, "flight_ban"); i++) await wait(10);
    ok(!level(me, "flight_ban"), "der Flugbann endet nicht");
    body.heal();
  }
  world.gameRules.mobGriefing = griefing;
  watchTexts(undefined);
  await wait(2);
  place.clean();
}, { seconds: 360 });
