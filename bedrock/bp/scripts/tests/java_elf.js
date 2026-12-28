// Was Java 1.1 außerhalb der Wunschliste bekam (Abgleich vom 28.12.2026): Papageien bleiben daheim, geworfene Waffen sind Einzelstücke, ein Geliehener bleibt, was er ist, wer aus dem
// Heerbann heimgeht, gibt zurück, was ihm sein Herr gab, der Odem schont Gefangene, und die Chronik sagt, dass es auch gemeinsam geht.
import { ItemStack, world } from "@minecraft/server";
import { arenaWorld, endArena, startArena } from "../boss/core/index.js";
import { stateOf } from "../companions/dragon/data.js";
import { gameTime } from "../core/clock.js";
import { clearAnswers, decides } from "../core/menu.js";
import { mountBelow, offShoulders } from "../core/riding.js";
import { thrownGear } from "../items/shots.js";
import { PARTS } from "../story/chapters.js";
import { goals } from "../story/chronicle.js";
import { resetPlayer, resetWorld } from "../story/state.js";
import { invited } from "../story/steps.js";
import { gearOf } from "../war/army/gear.js";
import { lend, recall } from "../war/army/loans.js";
import { dismiss, raise } from "../war/army/men.js";
import { menOf } from "../war/army/roster.js";
import { promotions } from "../war/army/types.js";
import { openTraining, promote } from "../war/army/windows.js";
import { travel } from "../worlds/arrive.js";
import { bag, enchanted, fill, items, life, sweepUp, watch } from "./lib/hero.js";
import { probe } from "./lib/probe.js";

const n = v => Math.round(v * 10) / 10;
const where = e => (e?.isValid ? `${e.dimension.id.split(":")[1]} ${Object.values(e.location).map(n)}` : "fort");
const say = (...x) => console.warn("[KAW] ELF:", ...x.map(v => (typeof v === "string" ? v : JSON.stringify(v))));
const magicOf = stack => stack?.getComponent("minecraft:enchantable")?.getEnchantments().map(({ type, level }) => `${type.id.replace("minecraft:", "")} ${level}`).join() ?? "";
/** Alle Stücke dieser Art, die einer trägt oder die um ihn liegen: „Name / Verzauberungen“ */
const pieces = (me, id, radius = 12) => [...Array(bag(me).size).keys()].map(i => bag(me).getItem(i)).concat(items(me.dimension, me.location, radius)).filter(stack => stack?.typeId === id).map(stack => `${stack.nameTag ?? "?"} / ${magicOf(stack)}`);

/** Ein zahmer Papagei auf seiner Schulter: { bird, on, how } */
async function perched(me, wait) {
  const bird = me.dimension.spawnEntity("minecraft:parrot", me.location, { initialPersistence: true });
  bird.getComponent("minecraft:tameable")?.tame(me);
  await wait(4);
  const on = () => bird.isValid && mountBelow(bird)?.id === me.id;
  const seat = me.getComponent("minecraft:rideable"), let_ = seat?.addRider(bird);
  await wait(4);
  let how = on() ? "gesetzt" : "";
  for (let i = 0; i < 30 && !on(); i++) {                                // (sonst setzt er sich von selbst, wenn sein Herr ihn berührt)
    bird.teleport(me.location);
    await wait(10);
    if (on()) how = "von selbst";
  }
  say("Papagei", { "Sitz am Spieler": !!seat, addRider: let_ ?? null, sitzt: on(), how });
  return { bird, on: on() };
}

// Mit einem Papagei auf der Schulter lässt das Spiel niemanden in eine andere Welt: `teleport` wirft, auch noch in dem Tick, in dem er absteigt. Und der Weg durch unsere Tore geht trotzdem
probe("elf_schulter", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player(), nether = world.getDimension("minecraft:nether"), areas = world.tickingAreaManager, area = "kaw_probe_schulter", there = { x: 200.5, y: 70, z: 200.5 };
  const start = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, go = (spot, options) => {
    try {
      me.teleport(spot, options);
      return "geht";
    } catch (error) {
      return `wirft (${error?.message ?? error})`.slice(0, 120);
    }
  };
  await areas.createTickingArea(area, { dimension: nether, from: { x: 184, y: 0, z: 184 }, to: { x: 216, y: 0, z: 216 } });
  nether.runCommand("fill 192 70 192 208 76 208 air");
  nether.runCommand("fill 192 69 192 208 69 208 obsidian");
  const { bird, on } = await perched(me, wait), { id } = bird, stays = (bird = world.getEntity(id)) => bird?.isValid && bird.dimension.id === dimension.id && Math.hypot(bird.location.x - at.x, bird.location.z - at.z) < 24;
  try {
    if (!on) return say("er setzt sich hier nicht auf die Schulter: nicht messbar");
    const loaded = go(there, { dimension: nether });
    if (me.dimension.id === dimension.id) me.getComponent("minecraft:rideable").ejectRiders();
    const sameTick = go(there, { dimension: nether });
    await wait(10);
    say("mit ihm auf der Schulter:", loaded, "– im selben Tick abgestiegen:", sameTick, "– sein Herr", where(me), "der Papagei", where(world.getEntity(id)));
    // … so geht es: erst mit dem Baustein selbst, dann durch unser eigenes Tor in die Schattenwelt (jedes Mal ein frischer Papagei: Der alte lässt sich mit dem Aufsitzen Zeit)
    for (const [name, leave, world_] of [["nach offShoulders", async () => (await offShoulders(me), go(there, { dimension: nether })), nether.id],
      ["durch unser Tor", async () => ((await travel(me, "shadow", { x: 300, y: 64, z: 300 })) ? "geht" : "nicht angekommen"), "kingdomsatwar:shadow_world"]]) {
      me.teleport(start, { dimension });
      await wait(20);
      for (const old of dimension.getEntities({ type: "minecraft:parrot" })) old.remove();
      const next = await perched(me, wait);
      if (!ok(next.on, `${name}: er setzt sich nicht`)) continue;
      const how = await leave();
      await wait(20);
      const left = world.getEntity(next.bird.id);
      say(`${name}:`, how, "sein Herr", where(me), "der Papagei", where(left));
      ok(how === "geht" && me.dimension.id === world_ && stays(left), `${name}: ${how}, sein Herr ${where(me)}, der Papagei ${where(left)}`);
    }
  } finally {
    await offShoulders(me);
    me.teleport(start, { dimension });
    await wait(10);
    for (const old of dimension.getEntities({ type: "minecraft:parrot" })) old.remove();
    areas.removeTickingArea(area);
  }
}, { seconds: 120 });

/** Er wirft, was er in der Hand hält, dorthin, wohin er schaut. */
async function hurl(me, act, stack, wait) {
  bag(me).clearAll();
  bag(me).setItem(0, stack);
  me.selectedSlotIndex = 0;
  await wait(4);
  await act("use", 0);
  await wait(24);
  await act("stopUse");
  await wait(2);
  return !bag(me).getItem(0);
}
const heirlooms = () => Object.fromEntries([enchanted("minecraft:trident", "impaling", 3), new ItemStack("kingdomsatwar:javelin"), new ItemStack("kingdomsatwar:throwing_knife")].map((stack, i) => {
  stack.nameTag = `Erbstück ${i}`;
  return [stack.typeId, stack];
}));

probe("elf_kampfwelt", async ({ ok, equal, player, dimension, at, wait }) => {
  if (!world.structureManager.get("kaw:arena/arcane_sphere_fire_0")) return say("übersprungen: Die Bühnen fehlen im Paket");
  const { me, act } = await player(), { bird, on } = await perched(me, wait), nest = { ...me.location };
  const fight = await startArena({ world: "arcane_sphere", stage: "fire", dimension, focus: at, lair: { probe: "java_elf" }, players: [me] });
  if (!ok(fight && arenaWorld(me.dimension), "kein Kampf")) return;
  await wait(20);
  if (on) ok(bird.isValid && bird.dimension.id === dimension.id && Math.hypot(bird.location.x - nest.x, bird.location.z - nest.z) < 16, `der Papagei blieb nicht daheim: ${where(bird)}`);
  // Alles, was er hat, wirft er in den Boden der Bühne – und niemand hebt es auf
  const thrown = {};
  for (const [id, stack] of Object.entries(heirlooms())) {
    const { x, y, z } = me.location;
    me.teleport({ x, y, z }, { rotation: { x: 20, y: 0 } });
    await act("lookAt", { x: x + (id.length % 3) * 3 - 3, y, z: z + 7 });
    await wait(2);
    thrown[id] = await hurl(me, act, stack, wait);
    await wait(10);
  }
  const stuck = me.dimension.getEntities({ location: me.location, maxDistance: 60 }).map(e => [e.typeId, thrownGear(e)?.nameTag]).filter(([id, name]) => name || /thrown/.test(id));
  say("geworfen", thrown, "steckt drüben", stuck);
  bag(me).clearAll();
  // dazu Beute, die am Boden liegt – und ein Pfeil, der bleibt, wo er ist
  const { x, y, z } = me.location;
  me.dimension.spawnItem(new ItemStack("minecraft:diamond", 3), { x: x + 5, y: y + 0.5, z: z + 5 });
  me.dimension.spawnEntity("minecraft:arrow", { x: x + 6, y: y + 0.5, z: z + 6 });
  await wait(4);
  await endArena(fight, true);
  for (let i = 0; i < 200 && me.dimension.id !== dimension.id; i++) await wait(1);
  await wait(30);
  const home = Object.fromEntries([...Object.keys(thrown), "minecraft:diamond", "minecraft:arrow"].map(id => [id, pieces(me, id, 16)]));
  say("daheim", home);
  equal(home["minecraft:trident"], ["Erbstück 0 / impaling 3"], "der Dreizack, genau einmal, mit Name und Verzauberung");
  equal(home["kingdomsatwar:javelin"], ["Erbstück 1 / "], "der Wurfspeer, genau einmal");
  equal(home["kingdomsatwar:throwing_knife"].length <= 1 && home["kingdomsatwar:throwing_knife"].every(name => name === "Erbstück 2 / "), true, "das Wurfmesser höchstens einmal (es kann beim Aufprall zerbrechen)");
  equal([home["minecraft:diamond"].length, home["minecraft:arrow"].length], [1, 0], "die Beute genau einmal, kein Pfeil");
  if (bird.isValid) bird.remove();
  sweepUp(dimension, at);
}, { seconds: 90 });

probe("elf_spiegelschild", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), { me: friend, act: throws } = await player({ name: "Werfer", at: { x: at.x + 0.5, y: at.y, z: at.z - 6.5 } }), back = {};
  try {
    for (const [id, type] of [["minecraft:trident", "minecraft:thrown_trident"], ["kingdomsatwar:javelin", "kingdomsatwar:thrown_javelin"]]) {
      me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
      friend.teleport({ x: at.x + 0.5, y: at.y, z: at.z - 6.5 });
      bag(me).clearAll();
      me.getComponent("minecraft:equippable").setEquipment("Offhand", new ItemStack("kingdomsatwar:mirror_shield"));
      fill(me);
      fill(friend);
      await wait(6);
      await act("lookAtEntity", friend.id);
      await act("sneak", true);
      await wait(16);
      // (er zielt auf die Brust: Wer hinter dem Schild kauert, ist nur anderthalb Blöcke hoch, und ein Wurf auf Augenhöhe geht manchmal knapp darüber hinweg)
      await throws("lookAt", { x: at.x + 0.5, y: at.y + 0.9, z: at.z + 0.5 });
      await wait(2);
      const gone = await hurl(friend, throws, heirlooms()[id], wait), way = [];
      for (let i = 0; i < 30; i++) {
        const [shot] = dimension.getEntities({ type, location: at, maxDistance: 40 });
        if (shot && i % 2 === 0) way.push([i, n(shot.location.z - at.z), n(shot.location.y - at.y)]);
        await wait(1);
      }
      await act("sneak", false);
      say(id, "geworfen", gone, "Weg [Tick, z, y]", way, "Träger verlor", n(20 - life(me)), "Werfer", n(20 - life(friend)));
      ok(life(me) >= 20, `${id}: der Schild deckt nicht (${n(life(me))})`);
      const [shot] = dimension.getEntities({ type, location: at, maxDistance: 40 });
      ok(shot, `${id}: das Geschoss ist fort`);
      ok(way.length > 3 && way.at(-1)[1] < way[1][1] - 0.5 || shot && shot.location.z < at.z - 0.8, `${id}: es flog nicht zurück`);
      // Sein Werfer holt es sich – so, wie es war
      for (let i = 0; i < 4 && !pieces(friend, id, 1).length; i++) {
        const [lies] = dimension.getEntities({ type, location: at, maxDistance: 40 });
        if (lies) friend.teleport(lies.location);
        await wait(16);
      }
      back[id] = pieces(friend, id, 24);
      for (const e of dimension.getEntities({ type, location: at, maxDistance: 40 })) e.remove();
      sweepUp(dimension, at);
    }
    say("wieder da", back);
    equal(back["minecraft:trident"], ["Erbstück 0 / impaling 3"], "der Dreizack des Freundes");
    equal(back["kingdomsatwar:javelin"], ["Erbstück 1 / "], "der Wurfspeer des Freundes");
  } finally {
    me.getComponent("minecraft:equippable").setEquipment("Offhand", undefined);
    sweepUp(dimension, at);
  }
}, { seconds: 60 });

const sword = () => {
  const stack = enchanted("minecraft:netherite_sword", "sharpness", 4);
  stack.nameTag = "Erbschwert";
  return stack;
};
const GOT = ["Erbschwert / sharpness 4"];

probe("elf_heer", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), { me: lender } = await player({ name: "Verleiher", at: { x: at.x + 6.5, y: at.y, z: at.z + 0.5 } });
  try {
    // ---- Geliehen: Ausbilden zu einer anderen Art geht nicht, und das Rüstzeug bleibt, wo es hingehört
    const f = raise(lender, "swordsman", dimension, { x: at.x + 3, y: at.y, z: at.z + 3 }), [type] = promotions("swordsman");
    await wait(10);
    f.me.w = gearOf(sword());
    me.setGameMode("Creative");                                            // (die Ausbildung kostet ihn nichts)
    lend(lender, me, [f]);
    await wait(6);
    equal([promote(me, f, type), f.me.t, f.me.w?.name, pieces(me, "minecraft:netherite_sword")], ["max_rank", "swordsman", "Erbschwert", []], "ein Geliehener bleibt, was er ist");
    // … und der Tisch bietet es gar nicht erst an
    const table = { x: at.x + 1, y: at.y, z: at.z + 1 };
    dimension.setBlockType(table, "kingdomsatwar:recruitment_table");
    const offered = async player => {
      const seen = [];
      decides(player, window => void seen.push(JSON.stringify(window)));
      await openTraining(player, table, f);
      clearAnswers();
      return seen.join();
    };
    const lentWindow = await offered(me);
    recall(lender, me.id);
    await wait(6);
    lender.teleport({ x: at.x + 2.5, y: at.y, z: at.z + 0.5 });
    lender.setGameMode("Creative");
    await wait(4);
    const ownWindow = await offered(lender);
    equal([lentWindow.length > 0 && !lentWindow.includes("kaw.war.train"), ownWindow.includes("kaw.war.train")], [true, true], `der Tisch bietet es nur seinem Herrn an: ${lentWindow.slice(0, 200)}`);
    equal([promote(lender, f, type), pieces(lender, "minecraft:netherite_sword")], ["promoted", GOT], "wieder bei seinem Herrn: ausgebildet, das Schwert kam zurück");
    dimension.setBlockType(table, "minecraft:air");
    for (const one of menOf(lender.id)) dismiss(one);
    // ---- Heerbann: Ist sein Tag um, gibt er zurück, was sein Herr ihm gab; ist der nicht da, legt er es hin
    me.setGameMode("Survival");
    bag(me).clearAll();
    sweepUp(dimension, at);
    const farmer = raise(me, "spearman", dimension, { x: at.x - 3, y: at.y, z: at.z + 3 }, { more: { lv: gameTime() + 60 } });
    farmer.me.w = gearOf(sword());
    for (let i = 0; i < 40 && farmer.entity.isValid; i++) await wait(10);
    await wait(4);
    equal([farmer.entity.isValid, pieces(me, "minecraft:netherite_sword")], [false, GOT], "heimgegangen, das Schwert ist wieder bei seinem Herrn");
    bag(me).clearAll();
    sweepUp(dimension, at);
    const stray = raise(me, "spearman", dimension, { x: at.x - 5, y: at.y, z: at.z - 5 }, { more: { lv: gameTime() + 60 } });
    stray.me.w = gearOf(sword());
    stray.me.o = "-471147114711";                                          // (sein Herr ist nicht da)
    for (let i = 0; i < 40 && stray.entity.isValid; i++) await wait(10);
    await wait(4);
    const lies = items(dimension, { x: at.x - 5, y: at.y, z: at.z - 5 }, 12).filter(stack => stack?.typeId === "minecraft:netherite_sword").map(stack => stack.nameTag);
    equal([stray.entity.isValid, lies], [false, ["Erbschwert"]], "sein Herr ist nicht da: Es liegt am Boden");
  } finally {
    for (const lord of [me, lender]) for (const one of menOf(lord.id)) dismiss(one);
    sweepUp(dimension, at);
  }
}, { seconds: 90 });

probe("elf_chronik", async ({ equal, player, at }) => {
  const { me } = await player(), [kingdom, crown] = ["kingdom", "crown"].map(id => PARTS.find(part => part.id === id));
  resetWorld();                                                          // (eine andere Probe ist mit der Geschichte vielleicht schon weiter)
  resetPlayer(me);
  const told = () => [JSON.stringify(goals(me, kingdom)).includes("hint.rule_together"), JSON.stringify(goals(me, crown)).includes("hint.friend_crowned")];
  const alone = world.getAllPlayers().length === 1;
  if (alone) equal(told(), [false, false], "allein: kein Wort von Freunden");
  // (hat aus einer anderen Probe schon jemand eine Siedlung, lädt ihn der nächste Schritt mit Namen dorthin ein, statt dass der allgemeine Hinweis dasteht)
  await player({ name: "Mitleser", at: { x: at.x + 3.5, y: at.y, z: at.z + 0.5 } });
  const named = invited(me);
  equal([...told(), JSON.stringify(goals(me, kingdom)).includes("kaw.step.town.friend")], [!named, true, named], "zu zweit, noch ohne Siedlung: Es geht auch gemeinsam");
}, { seconds: 20 });

probe("elf_odem", async ({ ok, equal, player, dimension, at, wait }) => {
  // Ohne Reiter zielt der Drache selbst: Ein Gefangener neben seinem Gegner bleibt heil
  const { me } = await player(), dragon = dimension.spawnEntity("kingdomsatwar:fire_dragon", { x: at.x + 0.5, y: at.y, z: at.z - 6 }, { initialPersistence: true });
  await wait(6);
  const state = stateOf(dragon);
  if (!ok(state, "kein Drache")) return;
  dragon.setProperty("kingdomsatwar:stage", 4);
  state.saved.stage = 4;
  state.saved.owner = me.id;
  await wait(4);
  const spots = [{ x: at.x + 0.5, y: at.y, z: at.z + 4 }, { x: at.x + 1.8, y: at.y, z: at.z + 4 }], [foe, captive] = spots.map(spot => dimension.spawnEntity("minecraft:camel", spot, { initialPersistence: true }));      // (sie wehren sich nicht)
  for (const e of [foe, captive]) for (const [id, amplifier] of [["slowness", 10], ["fire_resistance", 0], ["health_boost", 20], ["regeneration", 3]]) e.addEffect(id, 600, { amplifier, showParticles: false });
  captive.setDynamicProperty("kaw:captive", "probe");
  await wait(20);
  const { startBreath, tickBreath } = await import("../companions/dragon/breath.js"), meter = watch();
  for (let i = 0; i < 80; i++) {
    if (i % 40 === 0) {
      dragon.teleport({ x: at.x + 0.5, y: at.y, z: at.z - 6 }, { rotation: { x: 0, y: 0 } });
      Object.assign(state, { breath: 0, cooldown: 0 });
      startBreath(state, { x: 0, y: 0, z: 1 });
    }
    tickBreath(state, undefined, foe);
    await wait(1);
  }
  meter.stop();
  const hits = [foe, captive].map(e => meter.of(e).length);
  say("Odem", { "Treffer am Gegner": hits[0], "am Gefangenen daneben": hits[1], Stufe: state.saved.stage });
  equal([hits[0] > 0, hits[1]], [true, 0], "der Odem trifft den Gegner und schont den Gefangenen");
  for (const e of [foe, captive, dragon]) if (e.isValid) e.remove();
}, { seconds: 40 });
