// Der Umzug: Erst haben Anna und Bert mit der früheren Fassung in dieser Welt gelebt (tools/strecke/nachlass/hinterlassen.js), jetzt liegt die neue darüber.
// Nichts darf fehlen, und alles muss noch tun, was es soll. Gestartet wird das mit tools/umzug.sh.
import { ItemStack, ItemTypes, system, world } from "@minecraft/server";
import { ask } from "../../core/bus.js";
import { gameTime } from "../../core/clock.js";
import { openHub } from "../../core/hub.js";
import { clearAnswers, decides } from "../../core/menu.js";
import { stat } from "../../core/stats.js";
import { allBosses, bossOf } from "../../boss/core/index.js";
import { canIncubate } from "../../companions/dragon/egg.js";
import { flightsOf } from "../../companions/pigeon/ledger.js";
import { petOf } from "../../companions/pets.js";
import { sendHome } from "../../dungeon/passage.js";
import { dungeonOf } from "../../dungeon/record.js";
import { slay } from "../lib/dungeon.js";
import { towns } from "../../town/state.js";
import { citizensOf } from "../../town/citizens.js";
import { sum } from "../../town/storage.js";
import { openTown } from "../../town/windows.js";
import { setting as soundSetting } from "../../ambience/settings.js";
import { call, companionsOf, openCompanions, owns } from "../../companions/bond.js";
import { stateOf } from "../../companions/dragon/data.js";
import { command } from "../../companions/dragon/index.js";
import { magicOf, runeOf } from "../../craft/pieces.js";
import { days, season } from "../../events/calendar.js";
import { isVampire } from "../../events/vampire/state.js";
import { goal, isMap } from "../../finds/maps.js";
import { BAG, contents, takeFish, totalOf } from "../../fishing/bag.js";
import { logOf } from "../../fishing/log.js";
import { image } from "../../gear/creator.js";
import { chosen, known as knownAbilities, use } from "../../hero/abilities.js";
import { finish, openPack } from "../../hero/backpack.js";
import { openHero } from "../../hero/menu_window.js";
import { setting as heroSetting } from "../../hero/settings.js";
import { hero, levelOf } from "../../hero/state.js";
import { openTree } from "../../hero/tree_window.js";
import { worn } from "../../hero/worn.js";
import { openWorn } from "../../hero/worn_window.js";
import { openProgress } from "../../progress/menu.js";
import { done } from "../../progress/store.js";
import { log as chainLog } from "../../story/chains.js";
import { BOOK, openBosses, openChapters, openChronicle, openPlaces } from "../../story/chronicle.js";
import { openGroup, partyOf } from "../../story/group.js";
import { log as questLog } from "../../story/quests.js";
import { current } from "../../story/state.js";
import { compassOf, known as stones, openCompass } from "../../story/waystones.js";
import { follow } from "../../war/army/orders.js";
import { bodyOfMan } from "../../war/army/men.js";
import { menOf } from "../../war/army/roster.js";
import { openArmy } from "../../war/army/windows.js";
import { gangs } from "../../war/bounty/gangs.js";
import { FAMILIES } from "../../data/combat.js";
import { fightOf } from "../../mobs/fight.js";
import { fullLife, share } from "../../war/fighter.js";
import { standing } from "../../war/realm/diplomacy.js";
import { openMap } from "../../war/realm/map.js";
import { greatRealms } from "../../war/realm/realms.js";
import { warriorsOf } from "../../war/realm/warriors.js";
import { placeById } from "../../world/places.js";
import { probe } from "../lib/probe.js";
import { bare, carried, compare, left, people, swap, word } from "../lib/nachlass.js";
import "../lib/takt.js";

const MOD = "kingdomsatwar:", BASE = { x: 1400, y: 120, z: 1400 }, YARD = { x: 1450, y: 120, z: 1400 }, RING = { x: 1400, y: 120, z: 1660 };
const began = Date.now();
const say = text => console.warn(`[KAW] UMZUG ${((Date.now() - began) / 1000).toFixed(0)} s: ${text}`);
const short = value => JSON.stringify(value)?.slice(0, 160);
const bag = player => player.getComponent("minecraft:inventory").container;
const gear = player => player.getComponent("minecraft:equippable");
const items = box => Array.from({ length: box.size }, (_, i) => word(box.getItem(i)) ?? "");

/** Alles, was in den Eigenschaften steht, nach Buch: Name -> Wert (als JSON gelesen, wenn es welches ist) */
function books(raw) {
  const out = {};
  for (const [key, value] of Object.entries(raw)) {
    const [name, piece] = key.split("#");
    if (typeof value !== "string") out[key] = value;
    else (out[name] ??= [])[Number(piece ?? 0)] = value;
  }
  for (const name in out) {
    if (!Array.isArray(out[name])) continue;
    const text = swap(out[name].join(""));
    try {
      out[name] = JSON.parse(text);
    } catch {
      out[name] = text;
    }
  }
  return out;
}

probe("Umzug von der alten Fassung", async ({ ok: count, player, dimension, wait }) => {
  // (Was schlecht ist, steht sofort im Protokoll: Bricht der Lauf ab, weiß man es trotzdem)
  const ok = (good, text) => (good || console.error(`[KAW] UMZUG SCHLECHT ${text}`), count(good, text));
  const equal = (is, wanted, text) => ok(JSON.stringify(is) === JSON.stringify(wanted), `${text}: ${JSON.stringify(is)} statt ${JSON.stringify(wanted)}`);
  const heirs = people(), was = left("soll");
  if (!ok(heirs.Anna && was, "Hier hat noch niemand gespielt (nur mit tools/umzug.sh)")) return;
  for (let i = 0; i < 200; i++) {
    if ([[-48, -48], [48, 48], [-48, 48], [60, -40], [0, 0]].every(([x, z]) => dimension.getBlock({ x: BASE.x + x, y: 119, z: BASE.z + z }))) break;
    await wait(10);
  }
  const before = books(left("welt")), at = { x: YARD.x + 0.5, y: 120, z: YARD.z + 0.5 };
  say(`das Land ist da, erwartet werden ${Object.values(heirs).map(heir => `${heir.old} als ${heir.id}`).join(", ")}`);
  // die Krieger von vor 2.0 kämpfen auf die neue Art, mit so viel Leben wie zuvor (gleich zu Anfang: Später hätten sie sich erholt)
  if (was.krieger) {
    const men = warriorsOf(greatRealms()[0].id, f => f.entity.location.z < YARD.z - 25), tell = list => list.map(([role, part]) => `${role} ${part}`).sort();
    say(`Krieger: ${men.map(f => `${f.role.id} ${Math.round(share(f) * 100)} % von ${fullLife(f)}`).join(", ")}`);
    equal(tell(men.map(f => [f.role.id, Math.round(share(f) * 100)])), tell(was.krieger), "die Krieger der Reiche");
    ok(men.every(f => f.man || f.brain), "jeder kämpft auf die neue Art");
  }
  const { me: anna, act } = await player({ name: "Anna", at, id: heirs.Anna.id });
  equal(anna.id, heirs.Anna.id, "Anna kommt mit ihrer Kennung");
  await world.tickingAreaManager.createTickingArea("umzug_ring", { dimension, from: { x: RING.x - 32, y: 0, z: RING.z - 32 }, to: { x: RING.x + 32, y: 0, z: RING.z + 32 } });
  const { me: bert } = await player({ name: "Bert", at: { x: RING.x + 6.5, y: 120, z: RING.z + 0.5 }, id: heirs.Bert.id });
  equal(bert.id, heirs.Bert.id, "Bert kommt mit seiner Kennung");
  // Bis 1.0.12 hatte jede Jahreszeit acht Tage, jetzt sind es 32 – die laufende geht an derselben Stelle weiter
  equal([season(), days()], [before["kaw:events"]?.memory?.season?.last, 32], "die Jahreszeit springt nicht");
  for (const me of [anna, bert]) me.addEffect("resistance", 1000000, { amplifier: 255, showParticles: false });
  await wait(100);

  say(`beide sind da (${anna.id}, ${bert.id})`);

  // ---------------------------------------------------------------------------------------------- Gepäck
  for (const [me, heir] of [[anna, heirs.Anna], [bert, heirs.Bert]]) {
    ok(heir.back, `${me.name} hat sein Gepäck wieder`);
    ok(!heir.lost?.length, `${me.name} fehlt aus den Fässern: ${heir.lost?.join(", ")}`);
    const now = carried(me);
    for (const [slot, what] of Object.entries(heir.words)) if (now[slot] !== what) ok(false, `${me.name} Platz ${slot}: ${now[slot]} statt ${what}`);
    const more = Object.keys(now).filter(slot => !heir.words[slot] && !now[slot].startsWith("~paper"));      // (Berts Brief kommt vielleicht schon an)
    ok(!more.length, `${me.name} hat etwas Neues bekommen: ${more.map(slot => `${slot} ${now[slot]}`).join(", ")}`);
  }
  equal(items(bag(anna)).filter(text => text.startsWith(BOOK.slice(MOD.length))).length, 1, "eine Chronik, keine zweite");

  // ---------------------------------------------------------------------------------------------- Bert steht noch mitten im Kampf
  if (ok(was.boss, "ein Boss war wach")) {
    const [id, type] = was.boss, body = world.getEntity(id);
    if (ok(body?.isValid && body.typeId === type, `der Boss ist noch da (${body?.typeId})`)) {
      const boss = bossOf(body);
      ok(boss && !["sleep", "slumber"].includes(boss.state), `und kämpft weiter (${boss?.state})`);
      say(`Boss: ${allBosses().length} geladen, Leben ${body.getComponent("minecraft:health")?.currentValue}, Bert ${short(bert.location)}`);
      const blows = await slay(body, bert);
      await wait(200);
      ok(!body.isValid, `er lässt sich besiegen (${blows} Hiebe)`);
      bert.teleport({ ...at, z: at.z + 3 });
    }
  }
  world.tickingAreaManager.removeTickingArea("umzug_ring");

  // ---------------------------------------------------------------------------------------------- Held
  equal([levelOf(anna), levelOf(bert)], was.stufe, "Heldenstufen");
  equal([Object.keys(hero(anna).skills).length, Object.keys(hero(bert).skills).length], was.talente.slice(2), "gelernte Talente");
  equal(knownAbilities(anna), was.faehigkeit, "Fähigkeiten");
  ok(chosen(anna), "eine Fähigkeit ist gewählt");
  equal(Object.fromEntries(Object.entries(worn(anna)).map(([place, frozen]) => [place, frozen.id])), was.zubehoer, "Zubehör auf allen Plätzen");
  equal(Object.keys(worn(anna)).length, 11, "elf Plätze voll");
  ok(stat(anna, "health") > 0, `das Zubehör wirkt (Leben +${stat(anna, "health")})`);
  ok(image(anna), "die Ausrüstung des Schöpfers wirkt zusammen");
  equal([heroSetting(anna, "hearts"), heroSetting(anna, "aura"), heroSetting(anna, "trigger"), heroSetting(anna, "pat"), heroSetting(anna, "plain")], [false, false, "sneak_jump", false, true], "Einstellungen des Helden");
  equal([soundSetting(anna, "biomes"), soundSetting(anna, "battle"), soundSetting(anna, "particles")], [30, false, "few"], "Einstellungen der Klänge");
  const own = openPack(anna);
  if (ok(own?.entity, "der Rucksack geht auf")) {
    await wait(10);
    equal(items(own.entity.getComponent("minecraft:inventory").container), was.rucksack, "Inhalt des Rucksacks");
    const sword = own.entity.getComponent("minecraft:inventory").container.getItem(0);
    equal(sword?.getComponent("minecraft:enchantable")?.getEnchantment("sharpness")?.level, 5, "das Schwert darin ist noch verzaubert");
    finish(own);
    await wait(10);
  }
  const mine = Array.from({ length: bag(anna).size }, (_, i) => bag(anna).getItem(i)).filter(Boolean);
  equal(magicOf(mine.find(s => s.nameTag === "Blutdurst")), { lifesteal: 3 }, "eigene Verzauberung am Schwert");
  equal(runeOf(mine.find(s => s.typeId === "minecraft:netherite_axe")), "kenaz", "Rune in der Axt");

  // ---------------------------------------------------------------------------------------------- Geschichte, Aufträge, Reiche, Funde
  say("Geschichte, Aufträge, Reiche, Funde");
  equal(current(anna)?.id, was.kapitel, "Kapitel der Geschichte");
  equal(questLog(anna).active.map(quest => quest.id), was.auftraege, "laufende Aufträge");
  equal({ active: chainLog(anna).active, chapter: chainLog(anna).chapter }, was.kette, "die Kette der Aufträge");
  equal(greatRealms().map(realm => [realm.id, standing(realm, anna.id)]), was.reiche, "Stand bei den Reichen");

  equal([gangs()[0]?.id, gangs().length], was.kopfgeld, "gesuchte Banden");
  equal(partyOf(anna)?.members.map(m => m.name), was.gruppe, "die Gruppe");
  ok(isVampire(bert) && !isVampire(anna), "Bert ist noch ein Vampir");
  ok(done(anna).size >= was.fortschritte[0], `Fortschritte: ${done(anna).size} statt ${was.fortschritte[0]}`);
  equal([Object.keys(logOf(anna).fish).length, logOf(anna).total], [was.fische.arten, was.fische.gesamt], "Fischbuch");
  equal(contents(mine.find(s => s.typeId === BAG)), was.fische.beutel, "Fischbeutel");
  equal(stones(compassOf(anna)).list, was.wegsteine, "Wegsteine im Kompass");
  const maps = Object.fromEntries(mine.filter(s => isMap(s.typeId)).map(s => [s.typeId.slice(MOD.length), goal(s)]));
  for (const [kind, [x, z, id]] of Object.entries(was.karten)) {
    const to = maps[kind], place = id && placeById(id);
    ok(to && (to.x === x && to.z === z || to.place?.standing && Math.hypot(to.x - x, to.z - z) < 64), `Karte ${kind} führt noch nach ${x} ${z} (${to?.x} ${to?.z} ${to?.id})`);
    if (id) ok(place && place.x === to?.x && place.z === to?.z, `und dort ist der Ort noch vorgemerkt (${kind} ${id}: ${place ? `${place.kind} ${place.x} ${place.z}` : "nichts"})`);
  }

  // ---------------------------------------------------------------------------------------------- Gefährten und Soldaten
  say("Gefährten und Soldaten");
  equal(companionsOf(anna).map(([id, c]) => [id, c.t, c.n]), was.gefaehrten.anna, "Annas Gefährten");
  equal(companionsOf(bert).map(([id, c]) => [id, c.t, c.n]), was.gefaehrten.bert, "Berts Gefährten");
  for (const [id, type, name] of [...was.gefaehrten.anna, ...was.gefaehrten.bert]) {
    const body = world.getEntity(id);
    if (!body) say(`${name} (${type}) ist nicht geladen`);
    else if (!type.endsWith("horse")) ok(owns(anna, body) || owns(bert, body), `${name} kennt seinen Herrn`);
  }
  const dragon = world.getEntity(was.gefaehrten.anna[0][0]);
  if (ok(dragon, "der Drache ist da")) {
    const state = stateOf(dragon);
    equal([state.saved.stage, state.saved.mode, dragon.nameTag], [4, 1, "Glut"], "Drache: Stufe, Befehl, Name");
    command(state, 2, anna);
    await wait(40);
    equal(state.saved.mode, 2, "er hört auf einen neuen Befehl");
  }
  equal([menOf(anna.id).map(me => [me.n, me.t, me.name, me.r]), menOf(bert.id).map(me => [me.n, me.t, me.name, me.r])], was.soldaten, "die Stammrolle");
  const bodies = menOf(anna.id).map(bodyOfMan);
  equal(bodies.filter(Boolean).length, 6, "alle sechs Soldaten stehen da");
  follow(anna, bodies.filter(Boolean));
  await wait(40);
  ok(menOf(anna.id).every(me => me.m !== undefined), "sie haben ihren Befehl");

  // ---------------------------------------------------------------------------------------------- Siedlung
  say("Siedlung");
  const town = towns()[0], old = Object.values(before["kaw:towns"].towns)[0];
  if (ok(town && towns().length === 1, `eine Siedlung, nicht ${towns().length}`)) {
    equal([town.owner, town.name, town.people.length], [anna.id, old.name, old.people.length], "Siedlung: Herrin, Name, Leute");
    ok(town.buildings.length >= was.gebaeude, `Gebäude: ${town.buildings.length}, es waren ${was.gebaeude}`);
    const folk = citizensOf(town);
    equal(folk.length, town.people.length, "jeder Bürger hat genau einen Leib");
    equal(town.people.map(p => [p.id, p.name, p.job]).sort(), old.people.map(p => [p.id, p.name, p.job]).sort(), "dieselben Leute in denselben Berufen");
    const site = town.sites[0], from = site && [site.part ?? 0, site.n], stock = sum(town);
    say(`Baustelle ${short(old.sites[0])} -> ${short(site)}, Lager ${short([...stock.items].slice(0, 12))}`);
    await wait(1200);
    const later = town.sites[0];
    const kinds = list => list.map(b => b.type).sort().join(" ");
    equal(kinds([...town.buildings, ...town.sites]), kinds([...old.buildings, ...old.sites]), "kein Haus und keine Baustelle ging verloren");
    say(`nach einer Minute ${town.buildings.length} Gebäude (es waren ${old.buildings.length}) und die Baustellen ${short(town.sites.map(({ type, n }) => [type, n]))}`);
    ok(!later || later !== site || JSON.stringify([later.part ?? 0, later.n]) !== JSON.stringify(from), `der Bau geht weiter (${short(from)} -> ${short(later && [later.part ?? 0, later.n])}, ${town.buildings.length} Gebäude)`);
  }

  // ---------------------------------------------------------------------------------------------- Mitten in etwas: Ei, Brief, Dungeon, Boss
  say("Mitten in etwas");
  const priest = world.getEntity(was.priester ?? "");
  if (ok(priest?.isValid, "der Priester ist noch da")) {
    ok(/^§6\S+ \S+$/.test(priest.nameTag), `er heißt jetzt auch so („${priest.nameTag}“)`);
    priest.applyDamage(1000, { cause: "entityAttack", damagingEntity: bert });
    await wait(5);
    ok(priest.isValid && priest.getComponent("minecraft:health").currentValue === 20, "und niemand kann ihm mehr etwas anhaben");
  }
  if (was.zombies) {
    const herd = was.zombies.map(([id, share, most], i) => ({ mob: world.getEntity(id), share, most, i })), life = mob => mob.getComponent("minecraft:health"), short$ = n => Math.round(n * 100) / 100;
    if (ok(herd.every(({ mob }) => mob?.isValid), `alle Zombies sind noch da (${herd.map(({ mob }) => !!mob?.isValid)})`)) {
      const now = herd.map(({ mob, share, most }) => [mob.nameTag, short$(share), most, "->", short$(life(mob).currentValue / life(mob).effectiveMax), life(mob).effectiveMax, fightOf(mob)?.style.move,
        mob.getProperty("kingdomsatwar:look") ?? null]);
      say(`Zombies ${JSON.stringify(now)}`);
      equal(herd.map(({ mob }) => mob.nameTag), herd.map(({ i }) => `Rest ${i}`), "Zombies: ihre Namen");
      ok(herd.every(({ mob, most, i }) => life(mob).effectiveMax >= most * (i === 5 ? 0.99 : 1.9)), "Zombies: doppelt so viel Leben (das Kind: so viel wie eben)");
      ok(herd.every(({ mob, share }) => Math.abs(life(mob).currentValue / life(mob).effectiveMax - share) < 0.12), "Zombies: Wer verwundet war, ist es zum selben Anteil");
      ok(herd.every(({ mob }) => FAMILIES.UNTOTE.pool.includes(fightOf(mob)?.style.move)), "Zombies: Jeder kann eine ihrer eigenen Attacken");
      ok(herd[0].mob.runCommand("testfor @s[hasitem={item=iron_helmet,location=slot.armor.head}]").successCount === 1, "Zombies: der Helm sitzt noch");
    }
  }
  const egg = dimension.getBlock({ x: YARD.x + 9, y: 120, z: YARD.z - 6 });
  ok(egg?.typeId === `${MOD}fire_dragon_egg` && canIncubate(egg), `das Drachenei brütet noch (${egg?.typeId})`);
  for (let i = 0; i < 100 && !Object.values(carried(bert)).some(text => text.startsWith("~paper")); i++) {
    const [flight] = flightsOf(anna), bird = flight && world.getEntity(flight.e), state = bird && petOf(bird);
    if (i % 10 === 9) say(`Brief: Abschnitt ${flight?.stage}, fällig vor ${gameTime() - (flight?.due ?? 0)}, Taube ${short(bird?.location)}, in der Luft ${state?.air}, Auftrag ${short(state?.errand)}`);
    await wait(20);
  }
  ok(Object.values(carried(bert)).some(text => text.startsWith("~paper")), `der Brief kommt an (${short(flightsOf(anna))}, ${short(carried(bert))})`);
  if (ok(was.dungeon, "Carl war in einem Dungeon")) {
    const place = was.dungeon.at, there = world.getDimension(place.dimension), low = n => Math.floor(n) - 24;
    await world.tickingAreaManager.createTickingArea("umzug_dungeon", { dimension: there, from: { x: low(place.x), y: 0, z: low(place.z) }, to: { x: low(place.x) + 48, y: 0, z: low(place.z) + 48 } });
    // (Die Ungeheuer von vorhin sind noch da. Vier Blöcke hinter ihm steht das Tor hinaus: Ein Stoß, und er wäre schon daheim, ehe hier jemand nachsieht)
    const calm = () => there.getEntities({ location: place, maxDistance: 40, families: ["monster"] }).forEach(mob => mob.remove()), calming = system.runInterval(calm, 5);
    const { me: carl } = await player({ name: "Carl", at: place, id: heirs.Carl.id });
    equal(carl.id, heirs.Carl.id, "Carl kommt mit seiner Kennung");
    carl.addEffect("resistance", 1000000, { amplifier: 255, showParticles: false });
    await wait(60);
    const dungeon = dungeonOf(carl);
    equal([dungeon?.index, dungeon?.seed, carl.dimension.id], [was.dungeon.n, was.dungeon.seed, place.dimension], "Carl ist noch in demselben Dungeon");
    const floor = there.getBlockBelow(carl.location, { maxDistance: 8, includeLiquidBlocks: false });
    ok(Math.abs(carl.location.y - place.y) < 6 && floor, `und hat festen Boden unter sich (${short(carl.location)} statt ${short(place)}, ${floor?.typeId})`);
    if (dungeon) {
      const back = dungeon.returnOf(carl), trail = [];
      ok(back && Math.hypot(back.x - YARD.x, back.z - YARD.z) < 16, `er weiß noch, woher er kam (${short(back)})`);
      sendHome(carl, dungeon);
      for (let i = 0; i < 40 && carl.dimension.id !== "minecraft:overworld"; i++) {
        if (i % 8 === 0) trail.push([carl.dimension.id.split(":")[1], Math.round(carl.location.x), Math.round(carl.location.y), Math.round(carl.location.z)]);
        await wait(10);
      }
      await wait(20);
      ok(carl.dimension.id === "minecraft:overworld" && Math.hypot(carl.location.x - YARD.x, carl.location.z - YARD.z) < 16, `er findet heim (${carl.dimension.id} ${short(carl.location)}, unterwegs ${short(trail)})`);
    }
    system.clearRun(calming);
    world.tickingAreaManager.removeTickingArea("umzug_dungeon");
  }

  // ---------------------------------------------------------------------------------------------- Fenster: jedes geht auf, keines wirft
  say("Fenster");
  const seen = [];
  for (const [name, open] of Object.entries({
    Hauptmenü: openHub, Held: openHero, Talentbaum: openTree, Zubehör: openWorn, Chronik: openChronicle, Kapitel: openChapters, Orte: openPlaces, Bosse: openBosses, Fortschritte: openProgress,
    Gefährten: openCompanions, Heer: openArmy, Reichskarte: openMap, Gruppe: openGroup, Kompass: openCompass, Siedlung: me => openTown(me, town),
  })) {
    let shown = 0;
    decides(anna, () => (shown++, undefined));
    try {
      await Promise.race([open(anna), wait(60)]);
    } catch (error) {
      ok(false, `Fenster ${name}: ${error}\n${error?.stack ?? ""}`);
    }
    await wait(4);
    if (ok(shown > 0, `Fenster ${name} geht auf`)) seen.push(name);
  }
  clearAnswers();
  say(`Fenster: ${seen.join(", ")}`);

  // ---------------------------------------------------------------------------------------------- Von jedem Ding eins
  say("Von jedem Ding eins");
  let there = 0;
  const gone = [];
  for (const [x, y, z, names] of left("dinge") ?? []) {
    const box = dimension.getBlock({ x, y, z })?.getComponent("minecraft:inventory")?.container;
    names.forEach((name, slot) => {
      if (!name) return;
      const is = box?.getItem(slot)?.typeId;
      if (is === MOD + name.replace(/^item\./, "")) there++;                 // („item.barley“ ist beim Laden wieder „barley“, das macht das Spiel)
      else gone.push(`${name} (${is ?? "nichts"})`);
    });
  }
  ok(there > 1000 && !gone.length, `${there} Gegenstände sind noch da, ${gone.length} nicht: ${gone.slice(0, 20).join(", ")}`);
  say(`Gegenstände: ${there} da, ${gone.length} fehlen`);
  // Ein Ei, das nicht mehr im Kreativmenü steht (tools/kaw/entity_minds.py: OLD_EGGS), tut noch, was es immer tat
  const [ex, ey, ez, eggs] = left("dinge").find(([, , , names]) => names.includes("moon_moth_spawn_egg")), nest = dimension.getBlock({ x: ex, y: ey, z: ez }).getComponent("minecraft:inventory").container;
  // (gezählt wird, was schlüpft, nicht was eine Sekunde später noch lebt: Annas Soldaten und Tiere stehen daneben)
  const moths = [], hatching = world.afterEvents.entitySpawn.subscribe(({ entity }) => entity.isValid && entity.typeId === `${MOD}moon_moth` && moths.push(entity));
  anna.selectedSlotIndex = 2;
  bag(anna).addItem(bag(anna).getItem(2) ?? new ItemStack("minecraft:stick"));
  bag(anna).setItem(2, nest.getItem(eggs.indexOf("moon_moth_spawn_egg")));
  await act("useOnBlock", 2, { x: YARD.x + 2, y: 119, z: YARD.z + 2 }, "Up");
  await wait(20);
  world.afterEvents.entitySpawn.unsubscribe(hatching);
  ok(moths.length === 1, `aus dem alten Ei schlüpft ein Mondfalter (${moths.length}, in der Hand ${word(bag(anna).getItem(2))}, Anna bei ${short(anna.location)})`);
  moths.forEach(moth => moth.isValid && moth.remove());

  // ---------------------------------------------------------------------------------------------- Benutzen: Fähigkeit, Fisch, Kompass, Karte, Zepter
  say("Benutzen");
  ok(use(anna), "die gewählte Fähigkeit lässt sich einsetzen");
  const bagged = () => totalOf(contents(Array.from({ length: bag(anna).size }, (_, i) => bag(anna).getItem(i)).find(s => s?.typeId === BAG))), fishes = bagged();
  ok(takeFish(anna, 0, 1) && bagged() === fishes - 1, `ein Fisch lässt sich aus dem Beutel nehmen (${fishes} -> ${bagged()})`);
  for (const what of ["map_dungeon", "waystone_compass", "chronicle", "creator_scepter"]) {
    const slot = items(bag(anna)).findIndex(text => text.startsWith(what));
    if (!ok(slot >= 0, `${what} ist in der Tasche`)) continue;
    let shown = 0;
    decides(anna, () => (shown++, undefined));
    anna.selectedSlotIndex = 2;
    if (slot !== 2) bag(anna).swapItems(slot, 2, bag(anna));
    await act("use", 2);
    await wait(25);
    if (what !== "creator_scepter") ok(shown > 0, `${what} geht beim Benutzen auf`);
  }
  clearAnswers();

  // ---------------------------------------------------------------------------------------------- Die Bücher Wort für Wort
  say("Die Bücher Wort für Wort");
  await wait(100);
  const raw = {};
  for (const id of world.getDynamicPropertyIds()) if (!id.startsWith("kaw:nachlass")) raw[id] = bare(id.split("#")[0]) !== undefined && id.includes("#") ? "" : bare(id) ?? world.getDynamicProperty(id);
  const now = books(raw), lost = [], changed = {};
  for (const [name, value] of Object.entries(before)) {
    compare(value, now[name], {
      lost: (path, what) => lost.push(`${name} ${path}: ${short(what)}`),
      changed: (path, a, b) => (changed[name] ??= []).push(`${path}: ${short(a)} -> ${short(b)}`),
    });
  }
  say(`Bücher: ${Object.keys(before).length} vorher, ${Object.keys(now).length} jetzt, ${lost.length} Angaben fehlen`);
  for (const line of lost.slice(0, 60)) say(`FEHLT ${line}`);
  for (const [name, list] of Object.entries(changed)) say(`ANDERS ${name} (${list.length}): ${list.slice(0, 5).join(" | ").slice(0, 420)}`);
  for (const [me, heir] of [[anna, heirs.Anna], [bert, heirs.Bert]]) {
    const old = books(heir.props), is = books(Object.fromEntries(me.getDynamicPropertyIds().map(id => [id, me.getDynamicProperty(id)])));
    for (const [name, value] of Object.entries(old)) {
      const gone = [], other = [];
      compare(value, is[name], { lost: (path, what) => gone.push(`${path}: ${short(what)}`), changed: (path, a, b) => other.push(`${path}: ${short(a)} -> ${short(b)}`) });
      if (gone.length) say(`${me.name} FEHLT ${name} (${gone.length}): ${gone.slice(0, 6).join(" | ").slice(0, 420)}`);
      if (other.length) say(`${me.name} ANDERS ${name} (${other.length}): ${other.slice(0, 5).join(" | ").slice(0, 420)}`);
    }
  }
}, { seconds: 480 });
