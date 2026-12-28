// Wahrsagerin und Kristallkugel, Geisterdorf mit Glocke, die Spur der Expedition, Kalender und Spielleiter-Menü.
import { ItemStack, world } from "@minecraft/server";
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
import { forgetTrail, note, NOTE, pitch, trail, trailOf } from "../events/expedition/index.js";
import { draw, TELLER } from "../events/fortune.js";
import { GHOST, heardAll, ROLES, rung } from "../events/ghosts.js";
import { spoken } from "../events/words.js";
import { chestOf, chestWanted, clock, life, listen, rewind, tap } from "./lib/ereignisse.js";
import { answers, probe } from "./lib/probe.js";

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
  equal([coins(me), count(me, `kingdomsatwar:tarot_${card.id}`), hasPose(teller, "reading"), marked(me, "kaw:evT")], [27, 1, true, undefined], "bezahlt, Andenken, sie hält die Karte hoch (offen liegt sie auf dem Tuch, nicht noch einmal groß im Bild)");
  await wait(16);
  ok(card.effect ? suffers(me, card.effect) : me.getTotalXp() >= 30, `die Karte wirkt: ${card.id}`);
  ok(["adventure/tarot", `adventure/full_deck/${card.id}`].every(id => heard.includes(id)) && heard.includes("adventure/cursed_card") === !card.blessing, `Fortschritte: ${heard}`);
  await visit();
  equal(coins(me), 27, "nur einmal am Tag");
  // Pech geht vom Glück ab
  world.setAbsoluteTime(world.getAbsoluteTime() + DAY);
  clear(me);
  const plain = luck(me);
  equal(draw(me, teller, "moon")?.id, "moon", "am nächsten Tag wieder");
  await wait(16);
  equal([luck(me) - plain, marked(me, "kaw:evT")], [-1, "moon"], "der Mond bringt Pech; ohne Tuch steht er groß im Bild");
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
  await wait(40);
  equal([hasPose(teller, "reading"), marked(me, "kaw:evT")], [false, undefined], "danach ist alles wie vorher");
  await rewind(before, wait);
}, { seconds: 40 });

// Im Gewitter ist es auch am Tag dunkel genug (er steht so fern, dass er noch nichts erzählt)
probe("Geist im Gewitter", async ({ equal, player, dimension, at, wait }) => {
  await player({ at: { x: at.x - 13.5, y: at.y, z: at.z - 13.5 } });
  const before = world.getAbsoluteTime();
  await clock(6000, wait);
  const ghost = dimension.spawnEntity(GHOST, { x: at.x + 6.5, y: at.y, z: at.z + 6.5 }), seen = [], shown = () => ghost.getProperty("kingdomsatwar:shown");
  await wait(12);
  seen.push(shown());
  for (const [weather, want] of [["Thunder", 1], ["Clear", 0]]) {
    dimension.setWeather(weather, 2400);
    for (let i = 0; i < 24 && shown() !== want; i++) await wait(5);
    seen.push(shown());
  }
  equal(seen, [0, 1, 0], "bei Tag, im Gewitter, wieder klar");
  ghost.remove();
  await rewind(before, wait);
});

probe("Geisterdorf", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player();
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
  // (simulierte Spieler lösen `playerInteractWithBlock` nicht aus, darum hier von Hand)
  equal([rung(dimension, bell), state(), heardAll(me)], [false, [1, 1, 1, 1, 1], false], "zu früh geläutet");
  const far = () => Math.max(...ghosts.map((g, i) => (g.isValid ? Math.hypot(g.location.x - spots[i].x, g.location.z - spots[i].z) : 0)));
  for (let i = 0; i < 20 && !heardAll(me); i++) await wait(10);
  ok(heardAll(me) && heard.includes("adventure/ghost_stories"), "alle fünf Geschichten gehört");
  ok(far() < 2.6, `schweben ${far().toFixed(1)} Blöcke weit fort`);
  equal(rung(dimension, bell), true, "die Glocke läutet");
  await wait(5);
  equal([heard.includes("adventure/ghost_rest"), ghosts[4].getProperty("kingdomsatwar:farewell")], [true, 1], "sie finden Ruhe");
  await wait(85);
  equal([state(), me.getTotalXp() - xp], [["fort", "fort", "fort", "fort", "fort"], 60], "vergangen");
  await rewind(before, wait);
}, { seconds: 40 });

// (Die Suche nach den Plätzen dauert, denn dafür lädt die Welt weit weg: tests/lang/ereignisse_weg.js)
probe("Expedition", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player({ at: { x: at.x + 14.5, y: at.y, z: at.z + 14.5 } });
  const heard = listen("feat"), key = trailOf({ x: 420, y: 70, z: -380 }), bag = me.getComponent("minecraft:inventory").container, { camps } = trail(key);
  // die drei Lager auf einer Wiese
  for (const n of [2, 3, 4]) {
    dimension.runCommand(`fill ${at.x - 16} ${at.y - 3} ${at.z - 16} ${at.x + 16} ${at.y - 1} ${at.z + 16} grass_block`);
    dimension.runCommand(`fill ${at.x - 16} ${at.y} ${at.z - 16} ${at.x + 16} ${at.y + 12} ${at.z + 16} air`);
    const camp = await pitch(dimension, { x: at.x, z: at.z }, n, key);
    if (!ok(camp?.y === at.y, `kein Platz für Lager ${n}: ${JSON.stringify(camp)}`)) return;
    equal(chestOf(dimension, camp), chestWanted(n, me), `Truhe in Lager ${n}`);
    camps[n - 1] = n < 4 ? { x: camp.x + 200 * (n - 1), y: camp.y, z: camp.z } : camp;
  }
  // das Blatt wird zur Karte und zeigt, wo es langgeht. Auf der Leiste stehen auch die Sterne anderer Themen (der zum ersten Dorf kommt, wann er will): Hier zählt nur der rote.
  const red = ({ color }) => color.red > 0.8 && color.green < 0.3 && color.blue < 0.3;
  const stars = () => me.locatorBar.getAllWaypoints().filter(red).map(star => star.getDimensionLocation()).map(({ x, z }) => [x, z]);
  equal(stars(), [], "noch kein Stern der Expedition");
  bag.setItem(0, note(key, 1));
  me.selectedSlotIndex = 0;
  await act("use", 0);
  await wait(3);
  equal([bag.getItem(0)?.typeId, bag.getItem(0)?.nameTag], [NOTE, `§r§6${spoken("item.kingdomsatwar.map.expedition.2", me)}`], "das Blatt ist jetzt eine Karte");
  for (let i = 0; i < 12 && !stars().length; i++) await wait(3);
  equal(stars(), [[camps[1].x + 0.5, camps[1].z + 0.5]], "der Stern auf der Ortungsleiste zeigt zum nächsten Lager");
  bag.setItem(0);
  me.teleport({ x: at.x + 4.5, y: at.y + 2, z: at.z + 4.5 });
  await wait(22);
  equal([stars(), heard.includes("adventure/last_diary")], [[], true], "ohne Karte kein Stern; am letzten Lager liegt sein letztes Tagebuch");
  forgetTrail(key);
  dimension.runCommand(`fill ${at.x - 16} ${at.y - 3} ${at.z - 16} ${at.x + 16} ${at.y - 2} ${at.z + 16} air`);
}, { seconds: 30 });

probe("Kalender und Spielleiter", async ({ equal, player, wait }) => {
  const { me } = await player({ mode: "Creative" });
  const before = world.getAbsoluteTime();
  answers(me, ["kaw.hub.books", "kaw.events.almanac.menu", "season.kingdomsatwar.winter", "gui.back"]);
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
  await rewind(before, wait);
}, { seconds: 20 });
