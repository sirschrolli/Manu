// Wahrsagerin und Kristallkugel, Geisterdorf mit Glocke, die Spur der Expedition, Kalender und Spielleiter-Menü.
import { BlockVolume, ItemStack, world } from "@minecraft/server";
import { TAROT } from "../data/events.js";
import { openAdmin } from "../core/admin.js";
import { hasPose } from "../core/body.js";
import { ask, emit } from "../core/bus.js";
import { count, hand, total as coins } from "../core/coins.js";
import { clear, level, luck } from "../core/effects.js";
import { openHub } from "../core/hub.js";
import { marked } from "../core/screen.js";
import { underSky } from "../core/sky.js";
import { isBloodMoon } from "../events/bloodmoon.js";
import { season } from "../events/calendar.js";
import { DAY } from "../events/clock.js";
import { advance, note, NOTE, trail, trailOf } from "../events/expedition/index.js";
import { draw, TELLER } from "../events/fortune.js";
import { GHOST, heardAll, ROLES } from "../events/ghosts.js";
import { withLoaded } from "../world/load.js";
import { listen, tap } from "./ereignisse_himmel.js";
import { spoken } from "../events/words.js";
import { answers, probe } from "./lib/probe.js";

const clock = async (t, wait) => {
  world.setAbsoluteTime(Math.floor(world.getAbsoluteTime() / DAY) * DAY + t);
  await wait(3);
};
const life = entity => entity.getComponent("minecraft:health");
const suffers = (me, effect) => (["luck", "unluck"].includes(effect) ? level(me, effect) > 0 : !!me.getEffect(effect));

probe("Wahrsagerin", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const before = world.getAbsoluteTime(), heard = listen("feat");
  await clock(3000, wait);
  const teller = dimension.spawnEntity(TELLER, { x: at.x + 2.5, y: at.y, z: at.z + 0.5 });
  await wait(12);
  const visit = async () => {
    answers(me, [1]);
    await tap(act, teller);
    await wait(6);
  };
  await visit();
  equal(ask("tarot", { player: me }), undefined, "ohne Münzen legt sie keine Karten");
  hand(me, new ItemStack("kingdomsatwar:silver_coin", 6));
  await visit();
  const card = TAROT.find(c => c.id === ask("tarot", { player: me }));
  if (!ok(card, "zieht keine Karte")) return;
  equal([coins(me), count(me, `kingdomsatwar:tarot_${card.id}`), hasPose(teller, "reading"), marked(me, "kaw:evT")], [27, 1, true, "back"], "bezahlt, Andenken, sie hält die Karte hoch");
  await wait(16);
  equal([marked(me, "kaw:evT"), card.effect ? suffers(me, card.effect) : me.getTotalXp() >= 30], [card.id, true], `die Karte wirkt: ${card.id}`);
  ok(["adventure/tarot", `adventure/full_deck/${card.id}`].every(id => heard.includes(id)) && heard.includes("adventure/cursed_card") === !card.blessing, `Fortschritte: ${heard}`);
  await visit();
  equal(coins(me), 27, "nur einmal am Tag");
  // Pech geht vom Glück ab
  world.setAbsoluteTime(world.getAbsoluteTime() + DAY);
  clear(me);
  const plain = luck(me);
  equal(draw(me, teller, "moon")?.id, "moon", "am nächsten Tag wieder");
  await wait(16);
  equal(luck(me) - plain, -1, "der Mond bringt Pech");
  // wer sie schlägt
  clear(me);
  for (const effect of me.getEffects()) me.removeEffect(effect.typeId);
  await wait(45);
  await act("attack", teller.id);
  await wait(4);
  ok(["slowness", "weakness", "hunger", "mining_fatigue", "unluck"].some(effect => suffers(me, effect)), "kein Fluch");
  equal(life(teller).currentValue, life(teller).effectiveMax, "sie lässt sich nicht verletzen");
  // die Kristallkugel
  const ball = { x: at.x - 2, y: at.y, z: at.z };
  dimension.setBlockType(ball, "kingdomsatwar:crystal_ball");
  await act("interactBlock", ball, "Up");
  await wait(20);
  equal([hasPose(teller, "reading"), marked(me, "kaw:evT")], [false, "aus"], "danach ist alles wie vorher");
  world.setAbsoluteTime(before);
}, { seconds: 40 });

probe("Geisterdorf", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const before = world.getAbsoluteTime(), heard = listen("feat"), xp = me.getTotalXp();
  await clock(6000, wait);
  const spots = ROLES.map((_, i) => ({ id: GHOST, x: at.x + 0.5 + Math.cos(i * 1.257) * 2.5, y: at.y, z: at.z + 0.5 + Math.sin(i * 1.257) * 2.5 }));
  const ghosts = spots.map(({ id, ...spot }) => {
    const entity = dimension.spawnEntity(id, spot);
    emit("person_placed", { entity, place: { kind: "ghost_village", people: () => spots }, occasion: "bewohner", details: {} });
    return entity;
  });
  const state = () => ghosts.map(g => (g.isValid ? g.getProperty("kingdomsatwar:shown") : "fort"));
  await wait(12);
  equal([state(), ghosts.map(g => g.getProperty("kingdomsatwar:look"))], [[0, 0, 0, 0, 0], [0, 1, 2, 3, 4]], "bei Tag sind sie nicht zu sehen");
  await clock(18000, wait);
  ok(underSky(me), "core/sky.js: um Mitternacht unter freiem Himmel");
  await wait(12);
  equal([state(), ghosts[0].nameTag], [[1, 1, 1, 1, 1], `§b§o${spoken("entity.kingdomsatwar.village_ghost.mayor", me)}`], "nachts gehen sie um");
  const bell = { x: at.x + 5, y: at.y, z: at.z };
  dimension.setBlockType(bell, "minecraft:bell");
  const ring = async () => {
    await act("lookAt", { x: bell.x + 0.5, y: bell.y + 0.5, z: bell.z + 0.5 });
    // eine Glocke klingt nur von zwei Seiten
    for (const side of ["West", "North"]) await act("interactBlock", bell, side);
    await wait(5);
  };
  let rings = 0;
  world.afterEvents.playerInteractWithBlock.subscribe(({ block }) => block.typeId === "minecraft:bell" && rings++);
  await ring();
  ok(rings > 0, "die Glocke lässt sich nicht läuten");
  equal([state(), heardAll(me)], [[1, 1, 1, 1, 1], false], "zu früh geläutet");
  const far = () => Math.max(...ghosts.map((g, i) => (g.isValid ? Math.hypot(g.location.x - spots[i].x, g.location.z - spots[i].z) : 0)));
  for (let i = 0; i < 20 && !heardAll(me); i++) await wait(10);
  ok(heardAll(me) && heard.includes("adventure/ghost_stories"), "alle fünf Geschichten gehört");
  ok(far() < 2.6, `schweben ${far().toFixed(1)} Blöcke weit fort`);
  await ring();
  equal([heard.includes("adventure/ghost_rest"), ghosts[4].getProperty("kingdomsatwar:farewell")], [true, 1], "sie finden Ruhe");
  await wait(85);
  equal([state(), me.getTotalXp() - xp], [["fort", "fort", "fort", "fort", "fort"], 60], "vergangen");
  world.setAbsoluteTime(before);
}, { seconds: 40 });

probe("Expedition", async ({ ok, equal, player, dimension, wait }) => {
  const { me, act } = await player();
  const origin = { x: 420, y: 70, z: -380 }, key = trailOf(origin), bag = me.getComponent("minecraft:inventory").container;
  bag.setItem(0, note(key, 1));
  me.selectedSlotIndex = 0;
  await act("use", 0);
  await wait(3);
  equal([bag.getItem(0)?.typeId, bag.getItem(0)?.nameTag], [NOTE, `§r§6${spoken("item.kingdomsatwar.map.expedition.2", me)}`], "das Blatt ist jetzt eine Karte");
  let from = origin;
  for (let leg = 1; leg <= 3; leg++) {
    const start = Date.now(), camp = await advance(key, leg);
    if (!ok(camp, `kein Platz für Lager ${leg + 1}`)) return;
    const far = Math.hypot(camp.x - from.x, camp.z - from.z);
    ok(far >= 150 && far <= 240, `Lager ${leg + 1} liegt ${far.toFixed(0)} Blöcke weiter`);
    const found = await withLoaded(dimension, { x0: camp.x - 12, z0: camp.z - 12, x1: camp.x + 12, z1: camp.z + 12 }, () => {
      const box = new BlockVolume({ x: camp.x - 10, y: camp.y, z: camp.z - 10 }, { x: camp.x + 10, y: camp.y + 1, z: camp.z + 10 });
      const [chest] = [...dimension.getBlocks(box, { includeTypes: ["minecraft:chest"] }, true).getBlockLocationIterator()], inside = dimension.getBlock(chest)?.getComponent("minecraft:inventory")?.container;
      const paper = inside?.getItem(13), pages = inside?.getItem(11);
      return [paper?.getDynamicProperty("kaw:leg"), pages?.getComponent("minecraft:book")?.pageCount, pages?.getComponent("minecraft:book")?.isSigned, pages?.nameTag, 27 - (inside?.emptySlotsCount ?? 27) > (leg < 3 ? 2 : 1), dimension.getBlock({ ...camp, y: camp.y - 1 })?.isAir];
    }, "expedition_probe");
    equal(found, [leg < 3 ? leg + 1 : undefined, leg < 3 ? 2 : 3, true, `§r§f${spoken(`book.kingdomsatwar.expedition.${leg + 1}.title`, me)}`, true, false], `Truhe in Lager ${leg + 1}`);
    console.warn(`[KAW] Lager ${leg + 1} nach ${((Date.now() - start) / 1000).toFixed(1)} s bei ${camp.x} ${camp.y} ${camp.z}`);
    from = camp;
  }
  for (let i = 0; i < 12 && !me.locatorBar.count; i++) await wait(5);
  equal(me.locatorBar.count, 1, "Stern auf der Ortungsleiste");
  bag.setItem(0);
  await wait(25);
  equal([me.locatorBar.count, trail(key).camps.length], [0, 4], "ohne Karte kein Stern");
}, { seconds: 90 });

probe("Kalender und Spielleiter", async ({ equal, player, wait }) => {
  const { me } = await player({ mode: "Creative" });
  const before = world.getAbsoluteTime();
  answers(me, ["kaw.events.almanac.menu", "season.kingdomsatwar.winter", "gui.back"]);
  await openHub(me);
  answers(me, ["kaw.events.admin.title", "kaw.events.admin.blood_moon"]);
  await openAdmin(me);
  await wait(3);
  equal(isBloodMoon(), true, "Blutmond gerufen");
  answers(me, ["kaw.events.admin.title", "kaw.events.admin.blood_moon"]);
  await openAdmin(me);
  await wait(3);
  equal(isBloodMoon(), false, "und wieder fort");
  answers(me, ["kaw.events.admin.title", "season.kingdomsatwar.autumn"]);
  await openAdmin(me);
  await wait(3);
  equal(season(), "autumn", "Jahreszeit gesetzt");
  world.setAbsoluteTime(before);
}, { seconds: 20 });
